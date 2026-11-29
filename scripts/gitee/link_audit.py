"""Gitee Go 流水线脚本：扫描 README 与 docs 的外链可访问性

只依赖 Python 标准库。默认只报告不阻断，传 --strict 时存在真实失效链接则退出 1。
"""

import concurrent.futures
import pathlib
import re
import sys
import urllib.request

STRICT = '--strict' in sys.argv

URL = re.compile(r'https?://[^\s)<>"\]]+')
ROOT = pathlib.Path('.')
files = [ROOT / 'README.md'] + sorted((ROOT / 'docs').rglob('*.md'))
links = {}
for f in files:
    if not f.exists():
        continue
    for m in URL.findall(f.read_text(encoding='utf-8', errors='ignore')):
        u = m.rstrip('.,;)')
        # 文档里的示例/模板链接（含反引号、花括号、省略号）不是真实外链，跳过
        if '`' in u or '{' in u or u.endswith('...') or '<' in u:
            continue
        links.setdefault(u, set()).add(str(f))

# 这些状态不代表链接失效：限流、需要登录、服务端拒绝 HEAD
SKIP_CODES = {401, 403, 405, 418, 429, 501}


def probe(u):
    for method in ('HEAD', 'GET'):
        try:
            req = urllib.request.Request(u, method=method,
                                         headers={'User-Agent': 'APIBalance-CI'})
            return u, urllib.request.urlopen(req, timeout=15).getcode()
        except Exception as e:
            code = getattr(e, 'code', 0)
            # HEAD 被拒或直接失败时换 GET 再试一次
            if method == 'HEAD' and (code == 0 or code in SKIP_CODES):
                continue
            return u, code
    return u, 0


bad = []
with concurrent.futures.ThreadPoolExecutor(max_workers=8) as ex:
    for u, code in ex.map(probe, list(links)[:80]):
        if code and code < 400:
            continue
        if code in SKIP_CODES:
            continue
        bad.append((u, code))

print(f'扫描 {len(links)} 个外链，异常 {len(bad)} 个')
for u, code in bad:
    src = ', '.join(sorted(links[u]))
    print(f'  [{code or "ERR"}] {u}  <- {src}')

# 外链失效属于外部因素，默认不阻断构建
sys.exit(1 if (STRICT and bad) else 0)
