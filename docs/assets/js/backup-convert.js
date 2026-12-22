/*
 * APIBalance 备份升级工具（纯浏览器端）
 * Copyright (C) 2026 软小寒
 * SPDX-License-Identifier: BSD-3-Clause
 *
 * 这个文件只做一件事：把旧版（v1/v2/v3）备份包解出来，整理成新版单一数据格式（data.txt），
 * 再用 App 当前使用的 v4 参数重新签名和加密。所有运算都在浏览器 WebCrypto 里完成，
 * 没有任何网络请求，没有上传接口。
 *
 * 支持的输入：
 *   v1  旧 CBC 格式：salt(16) || iv(16) || AES-CBC/PKCS5(明文)
 *   v2  过渡 GCM 格式：RXHBK2(6) || salt(16) || iv(12) || AES-GCM(明文)
 *   v3  上一版格式：RXHBK3(6) || salt(16) || nonce(12) || AES-GCM(明文)
 *   外层还允许套一层 zip（内含 backup.enc）
 *
 * 输出（与 App 的 BackupActivity / BackupData 一致）：
 *   v4  RXHBK4(6) || salt(16) || nonce(12) || AES-GCM(明文)
 *       -- PBKDF2-HMAC-SHA256 600000 次，256 位密钥
 *       -- 12 字节随机 nonce（每次重新生成，绝不复用）
 *       -- GCM tag 128 位
 *       -- AAD = magic || version || kdfId || 迭代次数(4,大端) || salt(16)
 *       明文 = zip(只含 data.txt) || HMAC-SHA256(32) || "APIBAL02"
 *       data.txt 头部 = "# APIBalance backup data v4"，旧 keys.txt 的旧行会转成 P 记录，
 *       extra.txt 只保留 App 白名单内的 D/S 记录，不再生成 keys.txt/extra.txt。
 */
(function (global) {
  'use strict';

  // 官方签名指纹，App 里 EnvChecker.OFFICIAL_CERT_SHA256 同一个常量（构建文档也已公开）
  var CERT_SHA256 = '08:8E:E5:FA:C5:2E:7F:9A:8B:89:7D:6E:D9:E9:9E:E2:22:B1:F8:46:18:4D:74:19:22:DE:A6:6D:DA:BB:92:9A';
  var LEGACY_SIGN_SALT = 'APIBalance-backup-sign-v2';
  var SIGN_SALT = 'APIBalance-backup-sign-v3';
  var SIGN_ITER = 10000;
  var SIGN_PREFIX = 'APIBalance/';

  var V2_MAGIC = 'RXHBK2';
  var V3_MAGIC = 'RXHBK3';
  var V4_MAGIC = 'RXHBK4';
  var LEGACY_SIG_MAGIC = 'APIBAL01';
  var SIG_MAGIC = 'APIBAL02';

  var V2_ITER = 210000;            // 旧 v2 的参数，只能照原样读
  var V3_ITER = 600000;            // 旧 v3 参数
  var V4_ITER = 600000;            // v4 保持高强度
  var KDF_ID = 1;                  // 1 = PBKDF2-HMAC-SHA256
  var V3_VERSION = 3;
  var V4_VERSION = 4;
  var TAG_BITS = 128;

  var DATA_ENTRY = 'data.txt';
  var DATA_HEADER = '# APIBalance backup data v4';
  var PROVIDER_MAX = 32;
  var MAX_ENTRY_BYTES = 32 * 1024 * 1024;
  var MAX_TOTAL_BYTES = 64 * 1024 * 1024;

  // 与 App 的 BackupData 白名单逐项一致
  var ALLOWED_PREFS = {
    'settings/nickname': 's',
    'settings/avatar_uri': 's',
    'settings/language': 'i',
    'settings/display_currency': 'i',
    'settings/font_size': 'i',
    'settings/settings_nav_position': 'i',
    'settings/kimi_region': 'i',
    'theme/style_index': 'i',
    'theme/color_index': 'i'
  };
  var ALLOWED_JSON = {
    'balance_history/history': 1,
    'token_usage/usage': 1
  };

  function utf8(s) {
    return new TextEncoder().encode(s);
  }

  function utf8Decode(bytes) {
    return new TextDecoder().decode(bytes);
  }

  function concat() {
    var total = 0, i, a;
    for (i = 0; i < arguments.length; i++) total += arguments[i].length;
    var out = new Uint8Array(total);
    var off = 0;
    for (i = 0; i < arguments.length; i++) {
      a = arguments[i];
      out.set(a, off);
      off += a.length;
    }
    return out;
  }

  function startsWith(bytes, ascii) {
    if (!bytes || bytes.length < ascii.length) return false;
    for (var i = 0; i < ascii.length; i++) {
      if (bytes[i] !== ascii.charCodeAt(i)) return false;
    }
    return true;
  }

  function endsWith(bytes, ascii) {
    if (!bytes || bytes.length < ascii.length) return false;
    var off = bytes.length - ascii.length;
    for (var i = 0; i < ascii.length; i++) {
      if (bytes[off + i] !== ascii.charCodeAt(i)) return false;
    }
    return true;
  }

  function writeIteration(v) {
    return new Uint8Array([(v >>> 24) & 0xff, (v >>> 16) & 0xff, (v >>> 8) & 0xff, v & 0xff]);
  }

  /** AAD 绑定格式元数据：换版本、换 KDF、换迭代次数、换 salt 都会让解密直接失败。 */
  function aadFor(salt, magic, version, iterations) {
    return concat(utf8(magic), new Uint8Array([version, KDF_ID]), writeIteration(iterations), salt);
  }

  function subtle() {
    var c = global.crypto || (global.msCrypto);
    if (!c || !c.subtle) throw new Error('这个浏览器不支持 WebCrypto，没法在本地解密');
    return c.subtle;
  }

  function randomBytes(n) {
    var b = new Uint8Array(n);
    var c = global.crypto;
    if (!c || !c.getRandomValues) throw new Error('这个浏览器不支持安全随机数');
    c.getRandomValues(b);
    return b;
  }

  async function pbkdf2(password, salt, iterations, hash, bits) {
    var key = await subtle().importKey('raw', utf8(password), 'PBKDF2', false, ['deriveBits']);
    var buf = await subtle().deriveBits(
      { name: 'PBKDF2', salt: salt, iterations: iterations, hash: hash }, key, bits);
    return new Uint8Array(buf);
  }

  async function aesKey(raw) {
    return subtle().importKey('raw', raw, { name: 'AES-GCM' }, false, ['encrypt', 'decrypt']);
  }

  // ---------- Base64（不依赖 btoa/atob，浏览器与 Node 测试一致） ----------
  var B64_CHARS = 'ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/';
  var B64_LOOKUP = (function () {
    var t = {};
    for (var i = 0; i < B64_CHARS.length; i++) t[B64_CHARS.charAt(i)] = i;
    return t;
  })();

  function b64Encode(bytes) {
    var out = [];
    for (var i = 0; i < bytes.length; i += 3) {
      var a = bytes[i], b = i + 1 < bytes.length ? bytes[i + 1] : 0, c = i + 2 < bytes.length ? bytes[i + 2] : 0;
      out.push(B64_CHARS.charAt(a >>> 2));
      out.push(B64_CHARS.charAt(((a & 3) << 4) | (b >>> 4)));
      out.push(i + 1 < bytes.length ? B64_CHARS.charAt(((b & 15) << 2) | (c >>> 6)) : '=');
      out.push(i + 2 < bytes.length ? B64_CHARS.charAt(c & 63) : '=');
    }
    return out.join('');
  }

  function b64Decode(text) {
    if (typeof text !== 'string' || (text.length & 3) !== 0 || !/^[A-Za-z0-9+/]*={0,2}$/.test(text)) {
      throw new Error('旧备份里的 Base64 数据损坏');
    }
    var len = text.length;
    var pad = text.endsWith('==') ? 2 : text.endsWith('=') ? 1 : 0;
    var out = new Uint8Array((len / 4) * 3 - pad);
    var pos = 0;
    for (var i = 0; i < len; i += 4) {
      var a = B64_LOOKUP[text.charAt(i)], b = B64_LOOKUP[text.charAt(i + 1)];
      var c = text.charAt(i + 2) === '=' ? 0 : B64_LOOKUP[text.charAt(i + 2)];
      var d = text.charAt(i + 3) === '=' ? 0 : B64_LOOKUP[text.charAt(i + 3)];
      var n = (a << 18) | (b << 12) | (c << 6) | d;
      if (pos < out.length) out[pos++] = (n >>> 16) & 255;
      if (pos < out.length) out[pos++] = (n >>> 8) & 255;
      if (pos < out.length) out[pos++] = n & 255;
    }
    return out;
  }

  function validB64(s, allowEmpty) {
    if (typeof s !== 'string') return false;
    if (s === '') return !!allowEmpty;
    return (s.length & 3) === 0 && /^[A-Za-z0-9+/]*={0,2}$/.test(s);
  }

  // ---------- 签名（和 App 完全一致；旧版用旧 salt + APIBAL01，新版用新 salt + APIBAL02） ----------
  async function signKey(password, salt) {
    var pwdKey = await pbkdf2(password, utf8(salt), SIGN_ITER, 'SHA-256', 256);
    var macKey = await subtle().importKey('raw', pwdKey, { name: 'HMAC', hash: 'SHA-256' }, false, ['sign']);
    var derived = await subtle().sign('HMAC', macKey, utf8(SIGN_PREFIX + CERT_SHA256));
    return subtle().importKey('raw', new Uint8Array(derived), { name: 'HMAC', hash: 'SHA-256' }, false, ['sign']);
  }

  async function hmacTag(body, password, salt) {
    var key = await signKey(password, salt);
    var tag = await subtle().sign('HMAC', key, body);
    return new Uint8Array(tag);
  }

  async function signV4(body, password) {
    var tag = await hmacTag(body, password, SIGN_SALT);
    return concat(body, tag, utf8(SIG_MAGIC));
  }

  async function verifyLegacy(plain, password) {
    var sigLen = LEGACY_SIG_MAGIC.length;
    var tail = 32 + sigLen;
    if (plain.length <= tail + 64) throw new Error('文件结构不完整');
    if (!endsWith(plain, LEGACY_SIG_MAGIC)) throw new Error('没有旧版签名标记，不是本应用的备份');
    var body = plain.subarray(0, plain.length - tail);
    var expect = await hmacTag(body, password, LEGACY_SIGN_SALT);
    var got = plain.subarray(plain.length - tail, plain.length - tail + 32);
    var diff = 0;
    for (var i = 0; i < 32; i++) diff |= expect[i] ^ got[i];
    if (diff !== 0) throw new Error('口令错误或文件被修改过');
    return body;
  }

  // ---------- zip 读取（外层 backup.enc 和旧明文 zip 共用） ----------
  function findEocd(bytes) {
    for (var i = bytes.length - 22; i >= 0 && i >= bytes.length - 22 - 65535; i--) {
      if (bytes[i] === 0x50 && bytes[i + 1] === 0x4b && bytes[i + 2] === 0x05 && bytes[i + 3] === 0x06) {
        return i;
      }
    }
    return -1;
  }

  async function unzipEntries(bytes, wanted) {
    var eocd = findEocd(bytes);
    if (eocd < 0) throw new Error('zip 结构不认识');
    var dv = new DataView(bytes.buffer, bytes.byteOffset, bytes.byteLength);
    var count = dv.getUint16(eocd + 10, true);
    var cdSize = dv.getUint32(eocd + 12, true);
    var cdOff = dv.getUint32(eocd + 16, true);
    if (count < 1 || count > 256) throw new Error('zip 条目数异常');
    if (cdOff + cdSize > eocd) throw new Error('zip 目录越界');
    var out = [];
    var off = cdOff;
    var total = 0;
    for (var n = 0; n < count; n++) {
      if (off + 46 > eocd || dv.getUint32(off, true) !== 0x02014b50) throw new Error('zip 目录结构不认识');
      var flags = dv.getUint16(off + 8, true);
      if (flags & 1) throw new Error('不支持加密的 zip 条目');
      var method = dv.getUint16(off + 10, true);
      var csize = dv.getUint32(off + 20, true);
      var usize = dv.getUint32(off + 24, true);
      var nameLen = dv.getUint16(off + 28, true);
      var extraLen = dv.getUint16(off + 30, true);
      var commentLen = dv.getUint16(off + 32, true);
      var localOff = dv.getUint32(off + 42, true);
      if (off + 46 + nameLen + extraLen + commentLen > eocd) throw new Error('zip 目录越界');
      var name = utf8Decode(bytes.subarray(off + 46, off + 46 + nameLen));
      var needed = !wanted || Object.prototype.hasOwnProperty.call(wanted, name);
      if (!needed) {
        off += 46 + nameLen + extraLen + commentLen;
        continue;
      }
      if (usize > MAX_ENTRY_BYTES || csize > MAX_ENTRY_BYTES) throw new Error('zip 条目太大');
      total += usize;
      if (total > MAX_TOTAL_BYTES) throw new Error('zip 解压后太大');
      if (localOff + 30 > bytes.length || dv.getUint32(localOff, true) !== 0x04034b50) throw new Error('zip 本地头损坏');
      var lNameLen = dv.getUint16(localOff + 26, true);
      var lExtraLen = dv.getUint16(localOff + 28, true);
      var dataOff = localOff + 30 + lNameLen + lExtraLen;
      if (dataOff + csize > bytes.length) throw new Error('zip 数据越界');
      var raw = bytes.subarray(dataOff, dataOff + csize);
      var data;
      if (method === 0) {
        data = new Uint8Array(raw);
      } else if (method === 8) {
        if (typeof DecompressionStream === 'undefined') {
          throw new Error('这个浏览器不支持本地解压 zip，请把文件解压后用里面的 backup.enc');
        }
        var stream = new DecompressionStream('deflate-raw');
        var blob = new Response(new Blob([raw]).stream().pipeThrough(stream));
        data = new Uint8Array(await blob.arrayBuffer());
      } else {
        throw new Error('zip 用了不支持的压缩方式');
      }
      if (data.length !== usize) throw new Error('zip 解压长度不对');
      out.push({ name: name, data: data });
      off += 46 + nameLen + extraLen + commentLen;
    }
    return out;
  }

  async function unzipSingle(bytes) {
    var entries = await unzipEntries(bytes);
    if (entries.length !== 1 || entries[0].name !== 'backup.enc') {
      throw new Error('外层 zip 里必须只有一个 backup.enc');
    }
    return entries[0].data;
  }

  // ---------- zip 写入（只写一个 stored 的 data.txt，Android ZipInputStream 可直接读） ----------
  var CRC_TABLE = (function () {
    var t = new Uint32Array(256);
    for (var i = 0; i < 256; i++) {
      var c = i;
      for (var k = 0; k < 8; k++) c = (c & 1) ? (0xedb88320 ^ (c >>> 1)) : (c >>> 1);
      t[i] = c >>> 0;
    }
    return t;
  })();

  function crc32(bytes) {
    var c = 0xffffffff;
    for (var i = 0; i < bytes.length; i++) c = CRC_TABLE[(c ^ bytes[i]) & 0xff] ^ (c >>> 8);
    return (c ^ 0xffffffff) >>> 0;
  }

  function zipStore(entries) {
    var chunks = [], central = [], offset = 0;
    for (var i = 0; i < entries.length; i++) {
      var name = utf8(entries[i].name);
      var data = entries[i].data;
      var crc = crc32(data);
      var local = new Uint8Array(30 + name.length);
      var ldv = new DataView(local.buffer);
      ldv.setUint32(0, 0x04034b50, true);
      ldv.setUint16(4, 20, true);
      ldv.setUint16(6, 0x0800, true); // UTF-8 文件名
      ldv.setUint16(8, 0, true);      // stored
      ldv.setUint32(14, crc, true);
      ldv.setUint32(18, data.length, true);
      ldv.setUint32(22, data.length, true);
      ldv.setUint16(26, name.length, true);
      local.set(name, 30);
      var cd = new Uint8Array(46 + name.length);
      var cdv = new DataView(cd.buffer);
      cdv.setUint32(0, 0x02014b50, true);
      cdv.setUint16(4, 20, true);
      cdv.setUint16(6, 20, true);
      cdv.setUint16(8, 0x0800, true);
      cdv.setUint16(10, 0, true);
      cdv.setUint32(16, crc, true);
      cdv.setUint32(20, data.length, true);
      cdv.setUint32(24, data.length, true);
      cdv.setUint16(28, name.length, true);
      cdv.setUint32(42, offset, true);
      cd.set(name, 46);
      chunks.push(local, data);
      central.push(cd);
      offset += local.length + data.length;
    }
    var cdSize = 0;
    for (var j = 0; j < central.length; j++) cdSize += central[j].length;
    var eocd = new Uint8Array(22);
    var edv = new DataView(eocd.buffer);
    edv.setUint32(0, 0x06054b50, true);
    edv.setUint16(8, entries.length, true);
    edv.setUint16(10, entries.length, true);
    edv.setUint32(12, cdSize, true);
    edv.setUint32(16, offset, true);
    var out = chunks.slice();
    for (var k = 0; k < central.length; k++) out.push(central[k]);
    out.push(eocd);
    return concat.apply(null, out);
  }

  // ---------- 旧明文 zip → 新 v4 data.txt ----------
  function isCustomId(id) {
    return id === 5 || (id >= 100 && id <= 199);
  }

  function isProviderRange(id) {
    return (id >= 0 && id <= PROVIDER_MAX) || isCustomId(id);
  }

  function parseIntStrict(s) {
    if (typeof s !== 'string' || !/^\d{1,3}$/.test(s)) throw new Error('旧备份里的服务商编号无效');
    return parseInt(s, 10);
  }

  async function convertOldZipToV4Data(zipBytes) {
    var entries = await unzipEntries(zipBytes, { 'keys.txt': 1, 'extra.txt': 1 });
    var map = {};
    for (var i = 0; i < entries.length; i++) {
      var name = entries[i].name.replace(/\\/g, '/');
      if (Object.prototype.hasOwnProperty.call(map, name)) throw new Error('旧备份 zip 含重复条目');
      map[name] = entries[i].data;
    }
    if (!map['keys.txt'] && !map['extra.txt']) {
      throw new Error('旧备份里没有可转换的 keys.txt 或 extra.txt');
    }

    var lines = [DATA_HEADER];
    var customIds = {}, mainKeys = {}, accounts = {}, dataKeys = {}, prefKeys = {};

    if (map['keys.txt']) {
      var keys = utf8Decode(map['keys.txt']).replace(/\r/g, '');
      var kl = keys.split('\n');
      for (var a = 0; a < kl.length; a++) {
        var line = kl[a];
        if (!line.trim()) continue;
        var p = line.split('\t');
        if (p[0] === 'C' && p.length >= 3) {
          var cid = parseIntStrict(p[1]);
          if (!isCustomId(cid) || customIds[cid]) throw new Error('旧备份 keys.txt 的自定义服务商记录无效');
          if (!validB64(p[2], false)) throw new Error('旧备份 keys.txt 的自定义配置损坏');
          var obj;
          try {
            obj = JSON.parse(utf8Decode(b64Decode(p[2])));
          } catch (e) {
            throw new Error('旧备份 keys.txt 的自定义配置损坏');
          }
          if (!obj || typeof obj !== 'object' || Array.isArray(obj)) throw new Error('旧备份 keys.txt 的自定义配置损坏');
          obj.id = cid; // 旧版 JSON 可能没有 id，补齐成 App v4 要求的 id
          customIds[cid] = 1;
          lines.push('C\t' + cid + '\t' + b64Encode(utf8(JSON.stringify(obj))));
        } else if (p[0] === 'P' && p.length >= 3) {
          var pid = parseIntStrict(p[1]);
          if (!isProviderRange(pid) || mainKeys[pid]) throw new Error('旧备份 keys.txt 的主 Key 记录无效');
          if (!validB64(p[2], false)) throw new Error('旧备份 keys.txt 的主 Key 损坏');
          mainKeys[pid] = 1;
          lines.push('P\t' + pid + '\t' + p[2]);
        } else if (p[0] === 'A' && p.length >= 4) {
          var aid = parseIntStrict(p[1]);
          if (!isProviderRange(aid)) throw new Error('旧备份 keys.txt 的账户记录无效');
          if (!validB64(p[2], false) || !validB64(p[3], false)) throw new Error('旧备份 keys.txt 的账户数据损坏');
          var ak = aid + '\t' + p[2];
          if (accounts[ak]) throw new Error('旧备份 keys.txt 含重复账户');
          accounts[ak] = 1;
          lines.push('A\t' + aid + '\t' + p[2] + '\t' + p[3]);
        } else if (p.length >= 2 && /^\d{1,3}$/.test(p[0])) {
          // 很老的 keys.txt 行：pid<TAB>Base64(Key)，转成 v4 的 P 记录
          var lid = parseIntStrict(p[0]);
          if (!isProviderRange(lid) || mainKeys[lid]) throw new Error('旧备份 keys.txt 的旧 Key 记录无效');
          if (!validB64(p[1], false)) throw new Error('旧备份 keys.txt 的旧 Key 损坏');
          mainKeys[lid] = 1;
          lines.push('P\t' + lid + '\t' + p[1]);
        } else {
          throw new Error('旧备份 keys.txt 含无法识别的记录');
        }
      }
    }

    for (var pk in mainKeys) {
      if (isCustomId(parseInt(pk, 10)) && !customIds[pk]) throw new Error('旧备份里的自定义服务商 Key 缺少配置');
    }
    for (var ak2 in accounts) {
      var apid = parseInt(ak2.split('\t')[0], 10);
      if (isCustomId(apid) && !customIds[apid]) throw new Error('旧备份里的自定义服务商账户缺少配置');
    }

    if (map['extra.txt']) {
      var extra = utf8Decode(map['extra.txt']).replace(/\r/g, '');
      var el = extra.split('\n');
      for (var b = 0; b < el.length; b++) {
        var x = el[b];
        if (!x.trim() || x.charAt(0) === '#') continue;
        var q = x.split('\t');
        if (q[0] === 'D' && q.length >= 4) {
          var dk = q[1] + '/' + q[2];
          if (!ALLOWED_JSON[dk] || dataKeys[dk] || !validB64(q[3], false)) {
            throw new Error('旧备份 extra.txt 含不支持或损坏的数据记录');
          }
          try {
            if (!Array.isArray(JSON.parse(utf8Decode(b64Decode(q[3]))))) throw new Error('not array');
          } catch (e) {
            throw new Error('旧备份 extra.txt 的 JSON 数据损坏');
          }
          dataKeys[dk] = 1;
          lines.push('D\t' + q[1] + '\t' + q[2] + '\t' + q[3]);
        } else if (q[0] === 'S' && q.length >= 5) {
          var sk = q[1] + '/' + q[2];
          var expected = ALLOWED_PREFS[sk];
          if (!expected || expected !== q[3] || prefKeys[sk] || !validB64(q[4], q[3] === 's')) {
            throw new Error('旧备份 extra.txt 含不支持或损坏的偏好记录');
          }
          if (q[3] === 'i' && !/^-?\d+$/.test(utf8Decode(b64Decode(q[4])).trim())) {
            throw new Error('旧备份 extra.txt 的整数偏好损坏');
          }
          prefKeys[sk] = 1;
          lines.push('S\t' + q[1] + '\t' + q[2] + '\t' + q[3] + '\t' + q[4]);
        } else {
          throw new Error('旧备份 extra.txt 含无法识别的记录');
        }
      }
    }

    var data = utf8(lines.join('\n') + '\n');
    if (data.length > 16 * 1024 * 1024) throw new Error('转换后的数据超过 App 备份大小上限');
    return zipStore([{ name: DATA_ENTRY, data: data }]);
  }

  // ---------- 旧格式解密 + v4 加密 ----------
  async function decryptV1(blob, password) {
    if (blob.length < 33) throw new Error('文件太短');
    var salt = blob.subarray(0, 16);
    var iv = blob.subarray(16, 32);
    var enc = blob.subarray(32);
    var raw = await pbkdf2(password, salt, 2000, 'SHA-1', 256); // 旧格式只能是 SHA-1 2000 次
    var key = await subtle().importKey('raw', raw, { name: 'AES-CBC' }, false, ['decrypt']);
    return new Uint8Array(await subtle().decrypt({ name: 'AES-CBC', iv: iv }, key, enc));
  }

  async function decryptV2(blob, password) {
    var off = V2_MAGIC.length;
    if (blob.length < off + 16 + 12 + 16) throw new Error('文件太短');
    var salt = blob.subarray(off, off + 16);
    var iv = blob.subarray(off + 16, off + 28);
    var enc = blob.subarray(off + 28);
    var raw = await pbkdf2(password, salt, V2_ITER, 'SHA-256', 256);
    var key = await aesKey(raw);
    return new Uint8Array(await subtle().decrypt(
      { name: 'AES-GCM', iv: iv, tagLength: TAG_BITS }, key, enc));
  }

  async function decryptV3(blob, password) {
    var off = V3_MAGIC.length;
    if (blob.length < off + 16 + 12 + 16) throw new Error('文件太短');
    var salt = blob.subarray(off, off + 16);
    var nonce = blob.subarray(off + 16, off + 28);
    var enc = blob.subarray(off + 28);
    var raw = await pbkdf2(password, salt, V3_ITER, 'SHA-256', 256);
    var key = await aesKey(raw);
    return new Uint8Array(await subtle().decrypt(
      { name: 'AES-GCM', iv: nonce,
        additionalData: aadFor(salt, V3_MAGIC, V3_VERSION, V3_ITER), tagLength: TAG_BITS }, key, enc));
  }

  async function encryptV4(plain, password) {
    var salt = randomBytes(16);
    var nonce = randomBytes(12); // 每次都新取，绝不复用
    var raw = await pbkdf2(password, salt, V4_ITER, 'SHA-256', 256);
    var key = await aesKey(raw);
    var enc = new Uint8Array(await subtle().encrypt(
      { name: 'AES-GCM', iv: nonce,
        additionalData: aadFor(salt, V4_MAGIC, V4_VERSION, V4_ITER), tagLength: TAG_BITS }, key, plain));
    return concat(utf8(V4_MAGIC), salt, nonce, enc);
  }

  // ---------- 对外流程 ----------
  function sniff(blob) {
    if (startsWith(blob, V4_MAGIC)) return 'v4';
    if (blob.length > 4 && blob[0] === 0x50 && blob[1] === 0x4b) return 'zip';
    if (startsWith(blob, V3_MAGIC)) return 'v3';
    if (startsWith(blob, V2_MAGIC)) return 'v2';
    return 'v1';
  }

  async function convert(inputBytes, password) {
    if (!password || password.length < 4) throw new Error('口令太短');
    var blob = inputBytes;
    var wrapper = 'bin';
    if (sniff(blob) === 'zip') {
      blob = await unzipSingle(blob);
      wrapper = 'zip';
    }
    var from = sniff(blob);
    if (from === 'v4') throw new Error('这个文件已经是新版 v4 格式，不需要转换，直接在 App 里恢复即可');
    if (from === 'zip') throw new Error('zip 里不是备份数据');

    var plain;
    try {
      if (from === 'v1') plain = await decryptV1(blob, password);
      else if (from === 'v2') plain = await decryptV2(blob, password);
      else plain = await decryptV3(blob, password);
    } catch (e) {
      if (e && /不支持|WebCrypto/.test(String(e.message || ''))) throw e;
      // 解密层失败一律归成一句话，不区分“填充错”还是“tag 错”，避免泄露细节
      throw new Error('口令错误或文件损坏');
    }

    var oldZip = await verifyLegacy(plain, password);
    var newZip = await convertOldZipToV4Data(oldZip);
    var signed = await signV4(newZip, password);
    var out = await encryptV4(signed, password);
    return {
      from: from,
      fromName: { v1: '旧版 CBC 格式（v1）', v2: '过渡 GCM 格式（v2）', v3: '上一版格式（v3）' }[from],
      to: 'v4',
      wrapper: wrapper,
      bytes: out,
      plainBytes: newZip.length
    };
  }

  async function convertIfNeeded(inputBytes, password) {
    if (sniff(inputBytes) === 'v4') throw new Error('这个文件已经是新版 v4 格式，不需要转换，直接在 App 里恢复即可');
    var res = await convert(inputBytes, password);
    return { converted: true, result: res };
  }

  var api = {
    convert: convert,
    convertIfNeeded: convertIfNeeded,
    sniff: sniff,
    aadFor: function (salt) { return aadFor(salt, V4_MAGIC, V4_VERSION, V4_ITER); },
    constants: {
      V4_ITER: V4_ITER, V3_ITER: V3_ITER, V2_ITER: V2_ITER,
      KDF_ID: KDF_ID, V3_VERSION: V3_VERSION, V4_VERSION: V4_VERSION,
      V4_MAGIC: V4_MAGIC, V3_MAGIC: V3_MAGIC, V2_MAGIC: V2_MAGIC,
      SIG_MAGIC: SIG_MAGIC, LEGACY_SIG_MAGIC: LEGACY_SIG_MAGIC, CERT_SHA256: CERT_SHA256,
      SIGN_SALT: SIGN_SALT, LEGACY_SIGN_SALT: LEGACY_SIGN_SALT,
      DATA_ENTRY: DATA_ENTRY, DATA_HEADER: DATA_HEADER
    }
  };

  if (typeof module !== 'undefined' && module.exports) module.exports = api;
  else global.BackupConvert = api;
})(typeof globalThis !== 'undefined' ? globalThis : this);
