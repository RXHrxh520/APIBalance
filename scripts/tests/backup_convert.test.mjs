/*
 * 备份升级工具的本地测试（Node 端跑，不联网、不依赖 Android）
 * Copyright (C) 2026 软小寒
 *
 * 用法：node scripts/tests/backup_convert.test.mjs
 *
 * 覆盖：v1（CBC）/ v2（GCM）/ v3（旧 GCM+AAD）/ 外层 zip → v4（RXHBK4），
 * 旧 keys.txt / extra.txt 重排为唯一 data.txt，旧签名 APIBAL01 → 新签名 APIBAL02，
 * 白名单过滤、错误口令拒绝、nonce 不复用、AAD 绑定与已是最新格式提示。
 */
import { createRequire } from 'node:module';
import { pbkdf2Sync, randomBytes, createHmac, createCipheriv, createDecipheriv, createHash } from 'node:crypto';
import { deflateRawSync } from 'node:zlib';
import path from 'node:path';

const require = createRequire(import.meta.url);
const root = path.resolve(import.meta.dirname, '../..');
const conv = require(path.join(root, 'docs/assets/js/backup-convert.js'));

const CERT = conv.constants.CERT_SHA256;
const PWD = 'RxH-test-2026';
const LEGACY_SIG = 'APIBAL01';
const V4_SIG = 'APIBAL02';

let failed = 0;
function ok(cond, name) {
  if (cond) console.log('  ✓ ' + name);
  else { console.log('  ✗ ' + name); failed++; }
}
function utf8(s) { return Buffer.from(s, 'utf8'); }
function b64(s) { return Buffer.from(s, typeof s === 'string' ? 'utf8' : undefined).toString('base64'); }

function signKey(password, salt) {
  const pwdKey = pbkdf2Sync(utf8(password), utf8(salt), 10000, 32, 'sha256');
  return createHmac('sha256', pwdKey).update(utf8('APIBalance/' + CERT)).digest();
}

function legacySigned(body, password) {
  const tag = createHmac('sha256', signKey(password, 'APIBalance-backup-sign-v2')).update(body).digest();
  return Buffer.concat([body, tag, utf8(LEGACY_SIG)]);
}

function sha(b) { return createHash('sha256').update(b).digest('hex'); }

/** 最小 zip 写入器，只写一个条目 */
function zipOne(name, data, deflate) {
  const nameBuf = utf8(name);
  const payload = deflate ? deflateRawSync(data) : data;
  const method = deflate ? 8 : 0;
  const crc = crc32(data);
  const local = Buffer.alloc(30);
  local.writeUInt32LE(0x04034b50, 0);
  local.writeUInt16LE(20, 4);
  local.writeUInt16LE(0, 6);
  local.writeUInt16LE(method, 8);
  local.writeUInt32LE(0, 10);
  local.writeUInt32LE(crc, 14);
  local.writeUInt32LE(payload.length, 18);
  local.writeUInt32LE(data.length, 22);
  local.writeUInt16LE(nameBuf.length, 26);
  local.writeUInt16LE(0, 28);
  const body = Buffer.concat([local, nameBuf, payload]);
  const cd = Buffer.alloc(46);
  cd.writeUInt32LE(0x02014b50, 0);
  cd.writeUInt16LE(20, 4);
  cd.writeUInt16LE(20, 6);
  cd.writeUInt16LE(0, 8);
  cd.writeUInt16LE(method, 10);
  cd.writeUInt32LE(0, 12);
  cd.writeUInt32LE(crc, 16);
  cd.writeUInt32LE(payload.length, 20);
  cd.writeUInt32LE(data.length, 24);
  cd.writeUInt16LE(nameBuf.length, 28);
  cd.writeUInt16LE(0, 30);
  cd.writeUInt16LE(0, 32);
  cd.writeUInt16LE(0, 36);
  cd.writeUInt32LE(0, 38);
  cd.writeUInt32LE(0, 42);
  const cdBuf = Buffer.concat([cd, nameBuf]);
  const eocd = Buffer.alloc(22);
  eocd.writeUInt32LE(0x06054b50, 0);
  eocd.writeUInt16LE(1, 8);
  eocd.writeUInt16LE(1, 10);
  eocd.writeUInt32LE(cdBuf.length, 12);
  eocd.writeUInt32LE(body.length, 16);
  return Buffer.concat([body, cdBuf, eocd]);
}

/** 多条目 zip（旧备份明文是 keys.txt + extra.txt） */
function zipMany(entries, deflate) {
  const locals = [];
  const centrals = [];
  let offset = 0;
  for (const e of entries) {
    const nameBuf = utf8(e.name);
    const data = Buffer.isBuffer(e.data) ? e.data : utf8(e.data);
    const payload = deflate ? deflateRawSync(data) : data;
    const method = deflate ? 8 : 0;
    const crc = crc32(data);
    const local = Buffer.alloc(30);
    local.writeUInt32LE(0x04034b50, 0);
    local.writeUInt16LE(20, 4);
    local.writeUInt16LE(0x0800, 6);
    local.writeUInt16LE(method, 8);
    local.writeUInt32LE(crc, 14);
    local.writeUInt32LE(payload.length, 18);
    local.writeUInt32LE(data.length, 22);
    local.writeUInt16LE(nameBuf.length, 26);
    const cd = Buffer.alloc(46);
    cd.writeUInt32LE(0x02014b50, 0);
    cd.writeUInt16LE(20, 4);
    cd.writeUInt16LE(20, 6);
    cd.writeUInt16LE(0x0800, 8);
    cd.writeUInt16LE(method, 10);
    cd.writeUInt32LE(crc, 16);
    cd.writeUInt32LE(payload.length, 20);
    cd.writeUInt32LE(data.length, 24);
    cd.writeUInt16LE(nameBuf.length, 28);
    cd.writeUInt32LE(offset, 42);
    locals.push(local, nameBuf, payload);
    centrals.push(cd, nameBuf);
    offset += local.length + nameBuf.length + payload.length;
  }
  const localBuf = Buffer.concat(locals);
  const cdBuf = Buffer.concat(centrals);
  const eocd = Buffer.alloc(22);
  eocd.writeUInt32LE(0x06054b50, 0);
  eocd.writeUInt16LE(entries.length, 8);
  eocd.writeUInt16LE(entries.length, 10);
  eocd.writeUInt32LE(cdBuf.length, 12);
  eocd.writeUInt32LE(localBuf.length, 16);
  return Buffer.concat([localBuf, cdBuf, eocd]);
}

const CRC_TABLE = (() => {
  const t = new Uint32Array(256);
  for (let i = 0; i < 256; i++) {
    let c = i;
    for (let k = 0; k < 8; k++) c = c & 1 ? 0xedb88320 ^ (c >>> 1) : c >>> 1;
    t[i] = c >>> 0;
  }
  return t;
})();
function crc32(buf) {
  let c = 0xffffffff;
  for (const b of buf) c = CRC_TABLE[(c ^ b) & 0xff] ^ (c >>> 8);
  return (c ^ 0xffffffff) >>> 0;
}

function v1Blob(plain, password) {
  const salt = randomBytes(16);
  const iv = randomBytes(16);
  const key = pbkdf2Sync(utf8(password), salt, 2000, 32, 'sha1');
  const c = createCipheriv('aes-256-cbc', key, iv);
  const enc = Buffer.concat([c.update(plain), c.final()]);
  return Buffer.concat([salt, iv, enc]);
}

function v2Blob(plain, password) {
  const salt = randomBytes(16);
  const iv = randomBytes(12);
  const key = pbkdf2Sync(utf8(password), salt, conv.constants.V2_ITER, 32, 'sha256');
  const c = createCipheriv('aes-256-gcm', key, iv);
  const enc = Buffer.concat([c.update(plain), c.final(), c.getAuthTag()]);
  return Buffer.concat([utf8('RXHBK2'), salt, iv, enc]);
}

function v3Blob(plain, password) {
  const salt = randomBytes(16);
  const nonce = randomBytes(12);
  const iter = 600000;
  const aad = Buffer.concat([
    utf8('RXHBK3'), Buffer.from([3, 1]),
    Buffer.from([(iter >>> 24) & 0xff, (iter >>> 16) & 0xff, (iter >>> 8) & 0xff, iter & 0xff]),
    salt
  ]);
  const key = pbkdf2Sync(utf8(password), salt, iter, 32, 'sha256');
  const c = createCipheriv('aes-256-gcm', key, nonce);
  c.setAAD(aad);
  const enc = Buffer.concat([c.update(plain), c.final(), c.getAuthTag()]);
  return Buffer.concat([utf8('RXHBK3'), salt, nonce, enc]);
}

/** 独立实现 v4 解密，不借用被测代码的 encrypt，防止自证 */
function openV4(blob, password) {
  const salt = blob.subarray(6, 22);
  const nonce = blob.subarray(22, 34);
  const tag = blob.subarray(blob.length - 16);
  const ct = blob.subarray(34, blob.length - 16);
  const iter = 600000;
  const aad = Buffer.concat([
    utf8('RXHBK4'), Buffer.from([4, 1]),
    Buffer.from([(iter >>> 24) & 0xff, (iter >>> 16) & 0xff, (iter >>> 8) & 0xff, iter & 0xff]),
    salt
  ]);
  const key = pbkdf2Sync(utf8(password), salt, iter, 32, 'sha256');
  const d = createDecipheriv('aes-256-gcm', key, nonce);
  d.setAAD(aad);
  d.setAuthTag(tag);
  return Buffer.concat([d.update(ct), d.final()]);
}

function verifyV4Signed(plain, password) {
  const tail = 32 + 8;
  if (plain.subarray(plain.length - 8).toString('utf8') !== V4_SIG) throw new Error('missing APIBAL02');
  const body = plain.subarray(0, plain.length - tail);
  const expect = createHmac('sha256', signKey(password, 'APIBalance-backup-sign-v3')).update(body).digest();
  const got = plain.subarray(plain.length - tail, plain.length - 8);
  if (!expect.equals(got)) throw new Error('bad v4 hmac');
  return body;
}

/** 读取 v4 明文 zip 里唯一 stored 的 data.txt */
function readV4Data(zipBuf) {
  if (zipBuf.readUInt32LE(0) !== 0x04034b50) throw new Error('bad local header');
  if (zipBuf.readUInt16LE(8) !== 0) throw new Error('expected stored entry');
  const size = zipBuf.readUInt32LE(18);
  const nameLen = zipBuf.readUInt16LE(26);
  const extraLen = zipBuf.readUInt16LE(28);
  const name = zipBuf.subarray(30, 30 + nameLen).toString('utf8');
  if (name !== 'data.txt') throw new Error('expected data.txt, got ' + name);
  return zipBuf.subarray(30 + nameLen + extraLen, 30 + nameLen + extraLen + size).toString('utf8');
}

function checkV4Bytes(blob, password, label) {
  ok(blob[0] === 0x52 && blob.subarray(0, 6).toString('utf8') === 'RXHBK4', label + ' 输出带 RXHBK4 头');
  const plain = openV4(blob, password);
  const zip = verifyV4Signed(plain, password);
  const data = readV4Data(zip);
  ok(data.startsWith('# APIBalance backup data v4\n'), label + ' 明文含 v4 数据头');
  ok(!data.includes('keys.txt') && !data.includes('extra.txt'), label + ' 不再生成旧 keys.txt/extra.txt');
  ok(data.includes('P\t0\t' + b64('sk-main') + '\n'), label + ' 主 Key 转为 P 记录');
  ok(data.includes('P\t3\t' + b64('sk-legacy') + '\n'), label + ' 旧 pid+Key 行转为 P 记录');
  ok(data.includes('A\t0\t' + b64('account-a') + '\t' + b64('sk-account') + '\n'), label + ' 多账户转为 A 记录');
  ok(data.includes('D\tbalance_history\thistory\t' + b64('[{"ts":1}]') + '\n'), label + ' 历史数据保留');
  ok(data.includes('S\tsettings\tnickname\ts\t' + b64('小寒') + '\n'), label + ' 昵称偏好保留');
  ok(data.includes('S\ttheme\tstyle_index\ti\t' + b64('2') + '\n'), label + ' 主题偏好保留');
  const cLine = data.split('\n').find((l) => l.startsWith('C\t5\t'));
  ok(!!cLine && JSON.parse(Buffer.from(cLine.split('\t')[2], 'base64').toString('utf8')).id === 5,
    label + ' 自定义服务商 JSON 补齐 id');
  return data;
}

async function main() {
  console.log('备份升级工具 · v4 本地互操作测试');

  const custom = { name: '自建站', url: 'https://example.test/v1', auth: 0, currency: 'CNY', path: '', mode: 0 };
  const oldKeys = [
    'C\t5\t' + b64(JSON.stringify(custom)),
    'P\t0\t' + b64('sk-main'),
    'A\t0\t' + b64('account-a') + '\t' + b64('sk-account'),
    '3\t' + b64('sk-legacy')
  ].join('\n') + '\n';
  const oldExtra = [
    '# APIBalance extras v1',
    'D\tbalance_history\thistory\t' + b64('[{"ts":1}]'),
    'S\tsettings\tnickname\ts\t' + b64('小寒'),
    'S\ttheme\tstyle_index\ti\t' + b64('2')
  ].join('\n') + '\n';
  const oldZip = zipMany([
    { name: 'keys.txt', data: oldKeys },
    { name: 'extra.txt', data: oldExtra },
    { name: 'databases/balance.db', data: Buffer.from('ignored legacy database') }
  ], true);
  const plainBody = legacySigned(oldZip, PWD);
  const legacyInput = v1Blob(plainBody, PWD);

  console.log('\n[v1 → v4]');
  const r1 = await conv.convert(legacyInput, PWD);
  ok(r1.from === 'v1' && r1.to === 'v4', '识别 v1 并输出 v4');
  checkV4Bytes(Buffer.from(r1.bytes), PWD, 'v1');

  console.log('\n[v2 + 外层 zip → v4]');
  const wrapped = zipOne('backup.enc', v2Blob(plainBody, PWD), true);
  const r2 = await conv.convert(wrapped, PWD);
  ok(r2.from === 'v2' && r2.wrapper === 'zip' && r2.to === 'v4', '识别 zip 里的 v2 并输出 v4');
  checkV4Bytes(Buffer.from(r2.bytes), PWD, 'v2');

  console.log('\n[v3 → v4]');
  const r3 = await conv.convert(v3Blob(plainBody, PWD), PWD);
  ok(r3.from === 'v3' && r3.to === 'v4', '识别 v3 并输出 v4');
  checkV4Bytes(Buffer.from(r3.bytes), PWD, 'v3');

  console.log('\n[负向用例]');
  let thrown = null;
  try { await conv.convert(legacyInput, 'wrong-pass'); } catch (e) { thrown = e; }
  ok(!!thrown && /口令/.test(thrown.message), '错误口令被拒绝（v1 靠 HMAC 兜底）');
  thrown = null;
  try { await conv.convert(v2Blob(plainBody, PWD), 'wrong-pass'); } catch (e) { thrown = e; }
  ok(!!thrown, '错误口令被拒绝（v2 靠 GCM tag）');
  thrown = null;
  try { await conv.convert(v3Blob(plainBody, PWD), 'wrong-pass'); } catch (e) { thrown = e; }
  ok(!!thrown, '错误口令被拒绝（v3 靠 GCM tag）');

  thrown = null;
  try { await conv.convert(Buffer.from(r1.bytes), PWD); } catch (e) { thrown = e; }
  ok(!!thrown && /已经是新版 v4/.test(thrown.message), '已是 v4 会提示不需要转换');

  const badExtraZip = zipMany([
    { name: 'keys.txt', data: oldKeys },
    { name: 'extra.txt', data: 'S\tsettings\tlock_enabled\ti\t' + b64('1') + '\n' }
  ], true);
  thrown = null;
  try { await conv.convert(v1Blob(legacySigned(badExtraZip, PWD), PWD), PWD); } catch (e) { thrown = e; }
  ok(!!thrown && /白名单|不支持/.test(thrown.message), '旧 extra 含安全开关会被拒绝');

  // AAD 绑定：改一位 salt，解不开
  const tampered = Buffer.from(r1.bytes);
  tampered[7] ^= 0x01;
  thrown = null;
  try { openV4(tampered, PWD); } catch (e) { thrown = e; }
  ok(!!thrown, 'salt 被改 → AAD/GCM 立刻失败');

  // nonce 不复用
  const a = await conv.convert(legacyInput, PWD);
  const b = await conv.convert(legacyInput, PWD);
  ok(Buffer.from(a.bytes.subarray(22, 34)).equals(Buffer.from(b.bytes.subarray(22, 34))) === false, '两次转换 nonce 不同');
  ok(Buffer.from(a.bytes.subarray(6, 22)).equals(Buffer.from(b.bytes.subarray(6, 22))) === false, '两次转换 salt 不同');

  console.log('\n结果：' + (failed === 0 ? '全部通过' : failed + ' 项失败'));
  process.exit(failed === 0 ? 0 : 1);
}

main().catch((e) => { console.error(e); process.exit(1); });
