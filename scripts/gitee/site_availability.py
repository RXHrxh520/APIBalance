"""Gitee Go 流水线脚本：巡检文档站与仓库可用性

只依赖 Python 标准库。默认只报告，传 --strict 时有异常退出 1。
"""

import sys
import urllib.request

STRICT = '--strict' in sys.argv

# 原来的 rxh.im / rxh.im/docs 已经停用（当前文档站在 GitHub Pages 上）。
SITES = [
    'https://rxhrxh520.github.io/APIBalance/',
    'https://rxhrxh520.github.io/APIBalance/faq.html',
    'https://gitee.com/RXHrxh520/APIBalance',
]

fail = 0
for u in SITES:
    try:
        r = urllib.request.urlopen(
            urllib.request.Request(u, headers={'User-Agent': 'ci'}), timeout=20)
        print(f'[OK  {r.getcode()}] {u}')
    except Exception as e:
        fail += 1
        print(f'[ERR     ] {u}  {e}')

print('异常站点:', fail)
sys.exit(1 if (STRICT and fail) else 0)
