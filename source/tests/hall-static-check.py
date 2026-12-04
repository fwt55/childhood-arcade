import hashlib,json,re,zipfile,struct
from pathlib import Path
r=Path(__file__).resolve().parents[1];a=r/'app/src/main/assets';out=r.parent/'电脑测试证据';report={'scope':'Static checks only; no Android runtime/TV validation','games':[],'bios':[],'errors':[]}
for g in json.loads((r/'release-catalog.json').read_text()):
 p=a/g['path'];actual=hashlib.sha256(p.read_bytes()).hexdigest() if p.is_file() else None
 ok=actual==g['hash'] and p.stat().st_size==g['bytes'];report['games'].append({'id':g['id'],'path':g['path'],'bytes':g['bytes'],'sha256':actual,'matched':ok})
 if not ok:report['errors'].append('missing or mismatched ROM: '+g['id'])
 if g.get('bios'):
  p=(a/g['path']).parent/g['bios'];h=hashlib.sha256(p.read_bytes()).hexdigest() if p.is_file() else None;ok=h==g['biosHash'];report['bios'].append({'game':g['id'],'sha256':h,'matched':ok})
  if not ok:report['errors'].append('missing or mismatched BIOS: '+g['id'])
manifest=(r/'app/src/main/AndroidManifest.xml').read_text();report['manifest']={'package':'org.childhood.arcade.v2test','minSdk':21,'versionCode':201,'versionName':'2.0-test'}
for required in ['package="org.childhood.arcade.v2test"','android:minSdkVersion="21"','android:versionCode="201"','android:versionName="2.0-test"']:
 if required not in manifest:report['errors'].append('manifest mismatch: '+required)
report['passed']=not report['errors'];(out/'目录与资源静态核对.json').write_text(json.dumps(report,ensure_ascii=False,indent=2));print(json.dumps({'passed':report['passed'],'games':len(report['games']),'biosChecks':len(report['bios']),'errors':report['errors']},ensure_ascii=False));assert report['passed']
