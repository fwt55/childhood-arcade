"""Isolated debugging APK: current candidate assets/native libs unchanged; never overwrites releases."""
from pathlib import Path
import hashlib,json,subprocess,zipfile,shutil,os,sys,xml.etree.ElementTree as ET
abi=sys.argv[1] if len(sys.argv)>1 else "arm64"
assert abi in {"arm32","arm64"}
package="org.childhood.arcade.fullqa32" if abi=="arm32" else "org.childhood.arcade.fullqa"
r=Path(__file__).resolve().parents[1];work=Path('/tmp/v22-full-games-qa32' if abi=='arm32' else '/tmp/v22-full-games-qa');work.mkdir(exist_ok=True);out=r.parent/('电脑测试证据/32位Android复验-20261203' if abi=='arm32' else '电脑测试证据/全游戏复验-20261203');out.mkdir(parents=True,exist_ok=True)
jdk=Path('/Users/caodaxia/.local/share/rea-analysis-tools/jdk-21.0.12.1+1/Contents/Home/bin');tools=Path('/Users/caodaxia/Documents/Codex/2026-11-03/ni-sh/work/toolchain/build-tools/android-15');android=tools.parents[1]/'platform/android-35/android.jar'
def run(args):subprocess.run(list(map(str,args)),check=True,env=dict(os.environ,JAVA_HOME=str(jdk.parent)))
release=r.parent/('交付/Release附件/childhood-arcade-2.2.0-'+abi+'.apk');sha=lambda b:hashlib.sha256(b).hexdigest()
src=work/'src';src.mkdir(exist_ok=True)
for p in (r/'app/src/main/java/org/childhood/arcade').glob('*.java'):
 s=p.read_text()
 if p.name=='MainActivity.java':s=s.replace('WebView.setWebContentsDebuggingEnabled(false);','WebView.setWebContentsDebuggingEnabled(true);')
 (src/p.name).write_text(s)
ET.register_namespace('android','http://schemas.android.com/apk/res/android');tree=ET.parse(r/'app/src/main/AndroidManifest.xml');manifest=tree.getroot();manifest.set('package',package);ns='{http://schemas.android.com/apk/res/android}';app=manifest.find('application');app.set(ns+'debuggable','true');app.set(ns+'label','童年游戏厅 全游戏隔离测试')
for provider in app.findall('provider'):provider.set(ns+'authorities',provider.get(ns+'authorities').replace('org.childhood.arcade.',package+'.'))
tree.write(work/'AndroidManifest.xml',encoding='utf-8',xml_declaration=True)
classes=work/'classes';dex=work/'dex';classes.mkdir(exist_ok=True);dex.mkdir(exist_ok=True)
run([tools/'aapt2','compile','--dir',r/'app/src/main/res','-o',work/'resources.zip']);run([tools/'aapt2','link','-o',work/'base.apk','-I',android,'--manifest',work/'AndroidManifest.xml',work/'resources.zip','--auto-add-overlay'])
run([jdk/'javac','-encoding','UTF-8','-source','8','-target','8','-bootclasspath',android,'-cp',r/'app/libs/jna-5.13.0.jar','-d',classes,*sorted(src.glob('*.java'))]);run([jdk/'jar','cf',work/'classes.jar','-C',classes,'.']);run([tools/'d8','--lib',android,'--min-api','21','--output',dex,work/'classes.jar',r/'app/libs/jna-5.13.0.jar'])
shutil.copyfile(work/'base.apk',work/'unsigned.apk')
with zipfile.ZipFile(release) as origin,zipfile.ZipFile(work/'unsigned.apk','a',zipfile.ZIP_DEFLATED) as z:
 for name in origin.namelist():
  if name.startswith(('assets/','lib/')):z.writestr(name,origin.read(name))
 z.write(dex/'classes.dex','classes.dex')
run([tools/'zipalign','-f','-p','4',work/'unsigned.apk',work/'aligned.apk'])
key=work/'qa-only.keystore'
if not key.exists():run([jdk/'keytool','-genkeypair','-keystore',key,'-storepass','arcade-qa-only','-keypass','arcade-qa-only','-alias','qa','-keyalg','RSA','-keysize','2048','-validity','30','-dname','CN=Isolated Local QA'])
apk=work/('arcade-fullqa-'+abi+'.apk');run([jdk/'java','-jar',tools/'lib/apksigner.jar','sign','--ks',key,'--ks-pass','pass:arcade-qa-only','--out',apk,work/'aligned.apk'])
with zipfile.ZipFile(release) as a,zipfile.ZipFile(apk) as b:
 names=[n for n in a.namelist() if n.startswith(('assets/','lib/'))];assert all(a.read(n)==b.read(n) for n in names)
(out/'隔离APK差异核对.json').write_text(json.dumps({'candidateSha256':sha(release.read_bytes()),'qaSha256':sha(apk.read_bytes()),'qaPackage':package,'identicalAssetsAndNativeEntries':len(names),'differences':['package and provider authorities','debuggable and WebView debugging','test-only label and signing key'],'productionModified':False},ensure_ascii=False,indent=2)+'\n')
print(apk)
