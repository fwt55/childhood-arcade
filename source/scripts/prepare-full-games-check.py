"""Resolve every frozen catalog ROM by checksum into a read-only test fixture map."""
from pathlib import Path
import hashlib,json,collections
r=Path(__file__).resolve().parents[1];out=r.parent/'电脑测试证据/全游戏复验-20261203';out.mkdir(parents=True,exist_ok=True)
catalog=json.loads((r/'release-catalog.json').read_text());assets=r/'app/src/main/assets';sources={};want={g['hash']:g for g in catalog};by_size=collections.defaultdict(list)
for g in catalog:
 p=assets/g['path']
 if p.is_file():
  assert hashlib.sha256(p.read_bytes()).hexdigest()==g['hash'],g['id'];sources[g['hash']]=str(p)
 else:by_size[g['bytes']].append(g)
search=r.parent.parent/'04-游戏资源包v2.0/待验证'
for p in search.rglob('*'):
 if p.is_file() and p.suffix.lower() in {'.nes','.gba','.md','.sfc','.zip'} and p.stat().st_size in by_size:
  digest=hashlib.sha256(p.read_bytes()).hexdigest()
  if digest in want:sources[digest]=str(p)
rows=[dict(g,fixture=sources.get(g['hash'])) for g in catalog]
(out/'游戏资源校验.json').write_text(json.dumps({'total':len(rows),'found':sum(bool(x['fixture']) for x in rows),'games':rows,'writesToProductionResources':False},ensure_ascii=False,indent=2)+'\n')
print(json.dumps({'total':len(rows),'found':sum(bool(x['fixture']) for x in rows),'missing':[x['id'] for x in rows if not x['fixture']]},ensure_ascii=False))
