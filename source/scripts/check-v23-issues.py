"""Compile production Java and run isolated host regressions for v2.3 issue fixes."""
from pathlib import Path
import subprocess,json,os
R=Path(__file__).resolve().parents[1];E=R.parent/'用户反馈排查/Issue-17-3-8修复-20261208';out=E/'java-classes';out.mkdir(exist_ok=True)
jdk=Path('/Users/caodaxia/.local/share/rea-analysis-tools/jdk-21.0.12.1+1/Contents/Home/bin');android=Path('/Users/caodaxia/Documents/Codex/2026-11-03/ni-sh/work/toolchain/platform/android-35/android.jar');rt=R.parents[1]/'10-v2.2-游戏库管理/电脑测试证据/host-runtime';jna=R/'app/libs/jna-5.13.0.jar';stubs=android.parents[2]/'build-tools/android-15/core-lambda-stubs.jar'
checks=['ArcadeCorePolicyCheck','BackupImportFileCheck','PixelFrameCheck','ArcadeCheatProfilesCheck','CheatCodesCheck','UnifiedArchiveCheck','DeepGameScanCheck','EmbeddedLibraryCheck','LooseGameFormatCheck','LibraryManagementCheck','HallResourcesCheck','UsbImportCheck','UsbBundleCheck','PackFileScannerCheck','UpdateInstallPolicyCheck','ControllerCompatibilityCheck','ControllerDirectionsCheck','CoreOptionDefaultsCheck','GbaSaveMemoryCheck']
sources=[*sorted((R/'app/src/main/java/org/childhood/arcade').glob('*.java')),*sorted((rt/'src').rglob('*.java')),*[R/'tests'/(n+'.java') for n in checks]]
env=dict(os.environ,LANG='en_US.UTF-8',LC_ALL='en_US.UTF-8')
q=subprocess.run([str(jdk/'javac'),'-encoding','UTF-8','-source','8','-target','8','-bootclasspath',str(android),'-cp',str(jna)+':'+str(stubs),'-d',str(out),*map(str,sources)],capture_output=True,text=True,env=env);(E/'java-compile.log').write_text(q.stdout+q.stderr);print('Java compile exit',q.returncode)
if q.returncode:print(q.stderr[-3000:]);raise SystemExit(q.returncode)
cp=':'.join(map(str,[out,rt/'json-20240303.jar',android,jna]));results=[]
for name in checks:
 q=subprocess.run([str(jdk/'java'),'-Dfile.encoding=UTF-8','-cp',cp,('org.childhood.arcade.' if 'package org.childhood.arcade;' in (R/'tests'/(name+'.java')).read_text() else '')+name],capture_output=True,text=True,env=env);(E/(name+'.log')).write_text(q.stdout+q.stderr);results.append({'name':name,'passed':q.returncode==0});print(name,q.returncode,(q.stdout+q.stderr)[-200:] if q.returncode else '')
(E/'java-results.json').write_text(json.dumps(results,indent=2));assert all(x['passed'] for x in results)
