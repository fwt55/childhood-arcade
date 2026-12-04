"""Verify local update prerequisites; this does not install on Android or publish."""
from pathlib import Path
import subprocess,re,hashlib,json,zipfile
root=Path(__file__).resolve().parents[1];base=root.parent
oldroot=base.parent/'07-正式发布准备/v2.0-名称修正交付/Release附件'
release=json.loads((base/'交付/仓库替换文件/skills/childhood-arcade-tv/assets/release.json').read_text())
published=json.loads((base/'线上源码基线/skills/childhood-arcade-tv/assets/release.json').read_text())
jdk=Path('/Users/caodaxia/.local/share/rea-analysis-tools/jdk-21.0.12.1+1/Contents/Home');tools=Path('/Users/caodaxia/Documents/Codex/2026-11-03/ni-sh/work/toolchain/build-tools/android-15')
def digest(b):return hashlib.sha256(b).hexdigest()
def signer(p):
 r=subprocess.run([str(jdk/'bin/java'),'-jar',str(tools/'lib/apksigner.jar'),'verify','--verbose','--print-certs',str(p)],capture_output=True,text=True,check=True)
 return re.search(r'Signer #1 certificate SHA-256 digest: ([0-9a-f]+)',r.stdout).group(1)
def metadata(p):
 r=subprocess.run([str(tools/'aapt2'),'dump','badging',str(p)],capture_output=True,text=True,check=True).stdout
 return {k:re.search(pattern,r).group(1) for k,pattern in {'package':r"package: name='([^']+)'",'versionCode':r"versionCode='([^']+)'",'versionName':r"versionName='([^']+)'",'minSdk':r"minSdkVersion:'([^']+)'"}.items()}
results=[]
for abi,key,nativeabi in [('arm32','apk32','armeabi-v7a'),('arm64','apk64','arm64-v8a')]:
 old=oldroot/published[key]['filename'];new=base/'交付/Release附件'/release[key]['filename']
 assert digest(old.read_bytes())==published[key]['sha256']
 assert digest(new.read_bytes())==release[key]['sha256'] and new.stat().st_size==release[key]['bytes']
 a,b=metadata(old),metadata(new);assert a['package']==b['package']=='org.childhood.arcade';assert b['versionName']=='2.1.0' and int(b['versionCode'])>int(a['versionCode']);assert b['minSdk']=='21'
 cert=signer(new);assert cert==signer(old)
 with zipfile.ZipFile(old) as za,zipfile.ZipFile(new) as zb:
  oldlibs={p:digest(za.read(p)) for p in za.namelist() if p.startswith('lib/') and p.endswith('.so')};newlibs={p:digest(zb.read(p)) for p in zb.namelist() if p.startswith('lib/') and p.endswith('.so')};assert oldlibs==newlibs and len(newlibs)==11
  assert all(p.startswith('lib/'+nativeabi+'/') for p in newlibs)
  assert za.read('assets/catalog.js')==zb.read('assets/catalog.js')
  assert za.read('assets/release-channels.json')==zb.read('assets/release-channels.json')
  for name in ['app.js','usb-ui.js','input-guide.js','v2-model.js','v2-ui.js','v2-services.js','v2.css','style.css','brand-controller.svg','index.html']:assert zb.read('assets/'+name)==(root/'app/src/main/assets'/name).read_bytes()
 results.append({'abi':abi,'old':a,'candidate':b,'sha256':release[key]['sha256'],'bytes':release[key]['bytes'],'sameSigningCertificate':True,'certificateSha256':cert,'unchangedNativeLibraries':len(newlibs),'sameCatalogAndSaveIdentity':True,'sameUpdateChannelUrl':True,'packagedAssetsMatchCurrentSource':True})
report={'passed':True,'published':False,'androidInstalled':False,'results':results}
(base/'电脑测试证据/apk-update-compatibility.json').write_text(json.dumps(report,ensure_ascii=False,indent=2)+'\n');print(json.dumps(report,ensure_ascii=False,indent=2))
