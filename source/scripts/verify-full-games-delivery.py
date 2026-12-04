from pathlib import Path
import json,hashlib,zipfile,subprocess
r=Path(__file__).resolve().parents[1];out=r.parent/'电脑测试证据/全游戏复验-20261203';report=json.loads((r.parent/'电脑测试证据/v2.2-APK兼容核验.json').read_text());receipts=[]
for v in report['results']:
 p=r.parent/'交付/Release附件'/v['filename'];assert p.stat().st_size==v['bytes'];assert hashlib.sha256(p.read_bytes()).hexdigest()==v['sha256']
 with zipfile.ZipFile(p) as z:
  assert z.testzip() is None
  assert 'assets/starter-pack.js' not in z.namelist();assert z.read('assets/input-guide.js')==(r/'app/src/main/assets/input-guide.js').read_bytes()
 aapt='/Users/caodaxia/Documents/Codex/2026-11-03/ni-sh/work/toolchain/build-tools/android-15/aapt2'
 manifest=subprocess.check_output([aapt,'dump','xmltree',str(p),'--file','AndroidManifest.xml'],text=True)
 assert 'debuggable(0x0101000f)=false' in manifest
 assert 'org.childhood.arcade.fullqa' not in manifest
 receipts.append({'filename':v['filename'],'sha256':v['sha256'],'bytes':v['bytes'],'zipIntegrity':True,'releaseManifest':True})
source=r.parent/'交付/v2.2-含街机金手指-源码与数据候选.zip'
with zipfile.ZipFile(source) as z:
 assert z.testzip() is None
 for prefix in ['app/src/main/java','scripts','tests']:
  for p in (r/prefix).rglob('*'):
   if p.is_file() and p.suffix in {'.java','.py','.cjs'}:assert z.read(str(p.relative_to(r)))==p.read_bytes(),p
(out/'交付文件最终核对.json').write_text(json.dumps({'apks':receipts,'sourceArchive':{'sha256':hashlib.sha256(source.read_bytes()).hexdigest(),'bytes':source.stat().st_size,'sourceMatches':True},'published':False},ensure_ascii=False,indent=2)+'\n')
print('Both APK hashes and ZIP integrity match; release manifest and current source verified')
