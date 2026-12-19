"""Compile production Java, then check all old/new routing against actual catalog and review data."""
from pathlib import Path
import json,subprocess,os
root=Path(__file__).resolve().parents[1]
out=root.parent/'电脑测试证据/新旧街机核心自动选择'
classes=out/'java-classes';classes.mkdir(exist_ok=True)
jdk=Path('/Users/caodaxia/.local/share/rea-analysis-tools/jdk-21.0.12.1+1/Contents/Home/bin')
android=Path('/Users/caodaxia/Documents/Codex/2026-11-03/ni-sh/work/toolchain/platform/android-35/android.jar')
runtime=root.parents[1]/'10-v2.2-游戏库管理/电脑测试证据/host-runtime'
checks=['CoreVideoLayoutCheck','ArcadeLaunchRequirementCheck','ArcadeCoreSelectionCheck','ArcadeCorePolicyCheck','CoreOptionDefaultsCheck',
        'BackupImportFileCheck','PixelFrameCheck','ArcadeCheatProfilesCheck','CheatCodesCheck',
        'UnifiedArchiveCheck','DeepGameScanCheck','EmbeddedLibraryCheck','LooseGameFormatCheck',
        'LibraryManagementCheck','HallResourcesCheck','UsbImportCheck','UsbBundleCheck',
        'PackFileScannerCheck','UpdateInstallPolicyCheck','ControllerCompatibilityCheck',
        'ControllerDirectionsCheck','GbaSaveMemoryCheck']
sources=[*sorted((root/'app/src/main/java/org/childhood/arcade').glob('*.java')),
         *sorted((runtime/'src').rglob('*.java')),*[root/'tests'/(name+'.java') for name in checks]]
cp=str(root/'app/libs/jna-5.13.0.jar')+':'+str(android.parents[2]/'build-tools/android-15/core-lambda-stubs.jar')
q=subprocess.run([str(jdk/'javac'),'-encoding','UTF-8','-source','8','-target','8','-bootclasspath',str(android),'-cp',cp,'-d',str(classes),*map(str,sources)],capture_output=True,text=True)
(out/'java-compile.log').write_text(q.stdout+q.stderr)
q.check_returncode()
cp=':'.join(map(str,[classes,runtime/'json-20240303.jar',android,root/'app/libs/jna-5.13.0.jar']))
results=[]
for name in checks:
    package='org.childhood.arcade.' if 'package org.childhood.arcade;' in (root/'tests'/(name+'.java')).read_text() else ''
    args=[str(root/'release-catalog.json'),str(root.parents[1]/'12-游戏资源包3.0/第三批-中文街机/逐款中文与兼容核对.json')] if name=='ArcadeCoreSelectionCheck' else []
    q=subprocess.run([str(jdk/'java'),'-Dfile.encoding=UTF-8','-cp',cp,package+name,*args],capture_output=True,text=True)
    (out/(name+'.log')).write_text(q.stdout+q.stderr)
    results.append(dict(name=name,passed=q.returncode==0,output=q.stdout+q.stderr))
    print(name,q.returncode,(q.stdout+q.stderr)[-1000:])
(out/'java-results.json').write_text(json.dumps(results,ensure_ascii=False,indent=2)+'\n')
assert all(r['passed'] for r in results)
