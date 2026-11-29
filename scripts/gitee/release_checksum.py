"""Gitee Go 流水线脚本：为 Gitee Release 附件生成 SHA256SUMS

只依赖 Python 标准库。默认只在本地写出 SHA256SUMS.txt 并打印；
加 --upload 且配置 GITEE_TOKEN 时，会作为附件上传（已存在则跳过）。
"""

import hashlib
import json
import mimetypes
import os
import pathlib
import sys
import urllib.request
import uuid

REPO = os.environ.get('GITEE_REPO', 'RXHrxh520/APIBalance')
TOKEN = os.environ.get('GITEE_TOKEN', '')
API = 'https://gitee.com/api/v5/repos/' + REPO + '/releases'
UPLOAD = '--upload' in sys.argv
OUT = pathlib.Path('SHA256SUMS.txt')


def get(u):
    req = urllib.request.Request(u, headers={'User-Agent': 'ci'})
    return urllib.request.urlopen(req, timeout=30).read()


def upload_asset(release_id, path):
    boundary = '----rxh' + uuid.uuid4().hex
    body = []
    body.append(('--' + boundary).encode())
    body.append(b'Content-Disposition: form-data; name="access_token"')
    body.append(b'')
    body.append(TOKEN.encode())
    body.append(('--' + boundary).encode())
    body.append(('Content-Disposition: form-data; name="file"; filename="%s"' % path.name).encode())
    body.append(('Content-Type: %s' % (mimetypes.guess_type(path.name)[0] or 'application/octet-stream')).encode())
    body.append(b'')
    body.append(path.read_bytes())
    body.append(('--' + boundary + '--').encode())
    payload = b'\r\n'.join(body)
    req = urllib.request.Request(
        API + '/%s/attach_files' % release_id, data=payload, method='POST',
        headers={'Content-Type': 'multipart/form-data; boundary=' + boundary,
                 'User-Agent': 'ci'})
    urllib.request.urlopen(req, timeout=60).read()


try:
    rels = json.loads(get(API + ('?access_token=' + TOKEN + '&per_page=1' if TOKEN else '?per_page=1')))
except Exception as e:
    print('拉取发布列表失败:', e)
    sys.exit(0)

if not rels:
    print('仓库还没有发布')
    sys.exit(0)

rel = rels[0]
tag = rel['tag_name']
assets = rel.get('assets', [])
print('目标发布:', tag, '附件', len(assets), '个')

has_sum = any(a['name'] == OUT.name for a in assets)
if has_sum:
    print('已存在 SHA256SUMS.txt，跳过')
    sys.exit(0)

lines = []
for a in assets:
    name = a['name']
    if name.startswith('SHA256'):
        continue
    try:
        data = get(a['browser_download_url'])
    except Exception as e:
        print('下载失败', name, e)
        continue
    lines.append(hashlib.sha256(data).hexdigest() + '  ' + name)
    print('  ' + lines[-1])

if not lines:
    print('没有可比对的附件')
    sys.exit(0)

OUT.write_text('\n'.join(lines) + '\n', encoding='utf-8')
print('已写出', OUT)

if UPLOAD:
    if not TOKEN:
        print('未配置 GITEE_TOKEN，只生成本地文件，不上传')
        sys.exit(0)
    try:
        upload_asset(rel['id'], OUT)
        print('已上传 SHA256SUMS.txt')
    except Exception as e:
        print('上传失败:', e)
        sys.exit(1 if '--strict' in sys.argv else 0)
