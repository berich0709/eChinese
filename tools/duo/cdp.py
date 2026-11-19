# -*- coding: utf-8 -*-
"""
多邻国网页体验用的小工具（Chrome 调试协议，端口 9333）。只读页面、截图、按文字点击，不保存任何账号信息。
用法：
  python3 tools/duo/cdp.py shot <名字>          截图到 /tmp/duo/<名字>.png
  python3 tools/duo/cdp.py text                  列出页面上可见的按钮 / 文字
  python3 tools/duo/cdp.py click <文字>          点击包含该文字的第一个可见元素
  python3 tools/duo/cdp.py url                   当前地址
"""
import base64
import json
import os
import sys
import urllib.request

import websocket

PORT = 9333


def page_ws():
    # 本机可能配了 HTTP 代理，调试端口必须直连
    opener = urllib.request.build_opener(urllib.request.ProxyHandler({}))
    tabs = json.load(opener.open(f"http://127.0.0.1:{PORT}/json"))
    page = next(t for t in tabs if t.get("type") == "page" and "duolingo" in t.get("url", ""))
    return page["webSocketDebuggerUrl"]


class Cdp:
    def __init__(self):
        self.ws = websocket.create_connection(page_ws(), timeout=30, http_proxy_host=None, suppress_origin=True)
        self.n = 0

    def call(self, method, **params):
        self.n += 1
        self.ws.send(json.dumps({"id": self.n, "method": method, "params": params}))
        while True:
            msg = json.loads(self.ws.recv())
            if msg.get("id") == self.n:
                return msg.get("result", {})

    def js(self, expr):
        r = self.call("Runtime.evaluate", expression=expr, returnByValue=True, awaitPromise=True)
        return r.get("result", {}).get("value")


def main():
    cmd = sys.argv[1]
    c = Cdp()
    if cmd == "shot":
        os.makedirs("/tmp/duo", exist_ok=True)
        data = c.call("Page.captureScreenshot", format="png")["data"]
        path = f"/tmp/duo/{sys.argv[2]}.png"
        open(path, "wb").write(base64.b64decode(data))
        print(path)
    elif cmd == "xy":
        x, y = float(sys.argv[2]), float(sys.argv[3])
        for t in ("mousePressed", "mouseReleased"):
            c.call("Input.dispatchMouseEvent", type=t, x=x, y=y, button="left", clickCount=1)
        print("clicked", x, y)
    elif cmd == "key":
        # 按键：Enter 等；文字输入用 type
        k = sys.argv[2]
        for t in ("keyDown", "keyUp"):
            c.call("Input.dispatchKeyEvent", type=t, key=k, code=k, windowsVirtualKeyCode={"Enter": 13}.get(k, 0))
        print("key", k)
    elif cmd == "type":
        c.call("Input.insertText", text=sys.argv[2])
        print("typed", sys.argv[2])
    elif cmd == "test":
        # 按 data-test 点击（多邻国的按钮都有 data-test）
        sel = json.dumps(f'[data-test="{sys.argv[2]}"]')
        print(c.js(f"(() => {{ const e = document.querySelector({sel}); if (!e) return 'NOT FOUND'; e.click(); return 'clicked'; }})()"))
    elif cmd == "url":
        print(c.js("location.href"))
    elif cmd == "text":
        print(c.js("""
          [...document.querySelectorAll('button, a, [role=button], h1, h2, h3, [data-test]')]
            .filter(e => e.offsetParent !== null && (e.innerText||'').trim())
            .slice(0, 80)
            .map(e => (e.getAttribute('data-test')||e.tagName) + ' | ' + e.innerText.trim().replace(/\\s+/g,' ').slice(0,60))
            .join('\\n')
        """))
    elif cmd == "click":
        want = json.dumps(sys.argv[2])
        print(c.js(f"""
          (() => {{
            const w = {want};
            const els = [...document.querySelectorAll('button, a, [role=button], [data-test], label, span, div')]
              .filter(e => e.offsetParent !== null && (e.innerText||'').trim() === w);
            const el = els[0] || [...document.querySelectorAll('button, a, [role=button], [data-test]')]
              .find(e => e.offsetParent !== null && (e.innerText||'').includes(w));
            if (!el) return 'NOT FOUND ' + w;
            el.scrollIntoView({{block: 'center'}}); el.click(); return 'clicked ' + w;
          }})()
        """))
    else:
        print(__doc__)


if __name__ == "__main__":
    main()
