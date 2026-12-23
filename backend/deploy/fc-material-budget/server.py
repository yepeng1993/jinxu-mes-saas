"""本地联调入口：以 WSGI 服务器暴露与阿里云 FC 完全一致的 handler，供后端 CloudAgent 调用。

用法：python3 server.py            # 默认 0.0.0.0:9000
      PORT=9001 python3 server.py
"""
import os
from wsgiref.simple_server import make_server

from handler import handler

if __name__ == "__main__":
    port = int(os.environ.get("PORT", "9000"))
    with make_server("0.0.0.0", port, handler) as httpd:
        print(f"fc-material-budget listening on 0.0.0.0:{port}")
        httpd.serve_forever()
