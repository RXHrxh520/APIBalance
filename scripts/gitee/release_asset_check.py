"""Gitee Go 流水线脚本：检查最新 Release 是否三件套齐全

三件套：APK、源码包（zip 或 tar.gz）、SHA256SUMS。
只依赖 Python 标准库。默认只报告，传 --strict 时缺件退出 1。
"""

import json
import os
import sys
import urllib.request

STRICT = '--strict' in sys.argv
REPO = os.environ.get('GITEE_REPO', 'RXHrxh520/APIBalance')
TOKEN = os.environ.get('GITEE_TOKEN', '')
API = 'https://gitee.com/api/v5/repos/' + REPO + '/releases'

q = API + '?per_page=1' + ('&access_token=' + TOKEN if TOKEN else '')
try:
    rels = json.loads(urllib.request.urlopen(
        urllib.request.Request(q, headers={'User-Agent': 'ci'}), timeout=30).read())
except Exception as e:
    print('拉取发布列表失败:', e)
    sys.exit(0)

if not rels:
    print('仓库还没有发布')
    sys.exit(0)

rel = rels[0]
names = [asset['name'] for asset in rel.get('assets', [])]
print('最新发布:', rel['tag_name'])
for n in names:
    print('  -', n)

missing = []
if not any(n.lower().endswith('.apk') for n in names):
    missing.append('APK')
if not any(n.lower().endswith(('.zip', '.tar.gz', '.tgz')) for n in names):
    missing.append('源码包')
if not any('sha256' in n.lower() for n in names):
    missing.append('SHA256SUMS')

if missing:
    print('缺少:', ', '.join(missing))
else:
    print('三件套齐全')

sys.exit(1 if (STRICT and missing) else 0)
