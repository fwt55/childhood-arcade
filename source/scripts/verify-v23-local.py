"""Verify local unsigned v2.3 builds against production sources and v2.2 payloads."""
from pathlib import Path
import hashlib,json,subprocess,zipfile
root=Path(__file__).resolve().parents[1];base=root.parent
sdk=Path('/Users/caodaxia/Documents/Codex/2026-11-03/ni-sh/work/toolchain/build-tools/android-15')
sha=lambda b:hashlib.sha256(b).hexdigest()
results=[]
for abi in ['arm32','arm64']:
 apk=root/('build-'+abi)/('childhood-arcade-2.3.0-'+abi+'-unsigned.apk')
 old=base.parent/'10-v2.2-游戏库管理/交付/GitHub-v2.2.0-正式发布包/Release附件'/('childhood-arcade-2.2.0-'+abi+'.apk')
 subprocess.run([str(sdk/'zipalign'),'-c','-p','4',str(apk)],check=True,capture_output=True)
 badging=subprocess.run([str(sdk/'aapt2'),'dump','badging',str(apk)],check=True,capture_output=True,text=True).stdout
 assert "name='org.childhood.arcade'" in badging and "versionCode='240'" in badging and "versionName='2.3.0'" in badging and "minSdkVersion:'21'" in badging
 with zipfile.ZipFile(apk) as z,zipfile.ZipFile(old) as previous:
  assert z.testzip() is None
  assets=[n for n in z.namelist() if n.startswith('assets/') and not n.endswith('/')]
  for n in assets:
   if n=='assets/catalog.js':continue
   assert z.read(n)==(root/'app/src/main'/n).read_bytes(),n
  assert z.read('assets/catalog.js')==previous.read('assets/catalog.js')
  for n in ['pinyin-search.js','pinyin-initials-data.js','library.js','v2-model.js','v2-ui.js','app.js']:assert 'assets/'+n in assets
  libs={n:sha(z.read(n)) for n in z.namelist() if n.startswith('lib/') and n.endswith('.so')}
  oldlibs={n:sha(previous.read(n)) for n in previous.namelist() if n.startswith('lib/') and n.endswith('.so')}
  assert libs==oldlibs and len(libs)==13
  roms={n:sha(z.read(n)) for n in assets if n.startswith('assets/roms/') and n.endswith('.nes')}
  oldroms={n:sha(previous.read(n)) for n in previous.namelist() if n.startswith('assets/roms/') and n.endswith('.nes')}
  assert roms==oldroms and len(roms)==140
  assert z.read('assets/release-channels.json')==previous.read('assets/release-channels.json')
 results.append(dict(abi=abi,file=str(apk.relative_to(base)),bytes=apk.stat().st_size,sha256=sha(apk.read_bytes()),packagedAssetsMatchSource=len(assets),nativeLibrariesUnchanged=len(libs),embeddedROMsUnchanged=len(roms),zipAndAlignmentPassed=True,manifestVerified=True,signed=False,installable=False))
out=base/'电脑测试证据/接续核验-20261208';out.mkdir(exist_ok=True)
(out/'APK构建核验.json').write_text(json.dumps(dict(results=results,androidTested=False,televisionTested=False,published=False),ensure_ascii=False,indent=2)+'\n')
print(json.dumps(results,ensure_ascii=False,indent=2))
