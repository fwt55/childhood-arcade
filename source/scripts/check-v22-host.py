from pathlib import Path
import subprocess,json
r=Path(__file__).resolve().parents[1];e=r.parent/'电脑测试证据';rt=e/'host-runtime';out=r/'build-host-check';out.mkdir(exist_ok=True)
jdk=Path('/Users/caodaxia/.local/share/rea-analysis-tools/jdk-21.0.12.1+1/Contents/Home/bin');android=Path('/Users/caodaxia/Documents/Codex/2026-11-03/ni-sh/work/toolchain/platform/android-35/android.jar');lambda_stubs=android.parents[2]/'build-tools/android-15/core-lambda-stubs.jar'
checks=['PixelFrameCheck','ArcadeCheatProfilesCheck','CheatCodesCheck','UnifiedArchiveCheck','DeepGameScanCheck','EmbeddedLibraryCheck','LooseGameFormatCheck','LibraryManagementCheck','HallResourcesCheck','UsbImportCheck','UsbBundleCheck','PackFileScannerCheck','UpdateInstallPolicyCheck','ControllerCompatibilityCheck','ControllerDirectionsCheck','CoreOptionDefaultsCheck','GbaSaveMemoryCheck']
sources=[*list((r/'app/src/main/java/org/childhood/arcade').glob('*.java')),*list((rt/'src').rglob('*.java')),*[r/'tests'/(n+'.java') for n in checks]]
q=subprocess.run([str(jdk/'javac'),'-encoding','UTF-8','-source','8','-target','8','-bootclasspath',str(android),'-cp',str(r/'app/libs/jna-5.13.0.jar')+':'+str(lambda_stubs),'-d',str(out),*map(str,sources)],capture_output=True,text=True);(e/'java-compile.log').write_text(q.stdout+q.stderr);print('production Java compilation',q.returncode)
if q.returncode:print(q.stdout+q.stderr);raise SystemExit(q.returncode)
cp=':'.join(map(str,[out,rt/'json-20240303.jar',android,r/'app/libs/jna-5.13.0.jar']))
results=[]
for name in checks:
 q=subprocess.run([str(jdk/'java'),'-cp',cp,('org.childhood.arcade.' if 'package org.childhood.arcade;' in (r/'tests'/(name+'.java')).read_text() else '')+name],capture_output=True,text=True);(e/(name+'.log')).write_text(q.stdout+q.stderr);print(name,q.returncode,(q.stdout+q.stderr).strip()[-1800:]);results.append({'name':name,'passed':q.returncode==0})
 if q.returncode:raise SystemExit(q.returncode)
(e/'host-checks.json').write_text(json.dumps({'passed':True,'checks':results,'runtime':'Desktop JVM with Android AtomicFile/Base64 adapters; not TV validation'},indent=2))
