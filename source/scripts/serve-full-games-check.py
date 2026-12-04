from pathlib import Path
from http.server import ThreadingHTTPServer,SimpleHTTPRequestHandler
from urllib.parse import unquote,urlsplit
import json
r=Path(__file__).resolve().parents[1];assets=r/'app/src/main/assets';report=json.loads((r.parent/'电脑测试证据/全游戏复验-20261203/游戏资源校验.json').read_text());fixtures={'/'+g['path']:g['fixture'] for g in report['games'] if g['fixture']}
class Handler(SimpleHTTPRequestHandler):
 def __init__(self,*args,**kwargs):super().__init__(*args,directory=str(assets),**kwargs)
 def translate_path(self,path):return fixtures.get(unquote(urlsplit(path).path)) or super().translate_path(path)
 def log_message(self,*args):pass
ThreadingHTTPServer(('127.0.0.1',18783),Handler).serve_forever()
