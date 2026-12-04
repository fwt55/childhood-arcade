"""Compile production Java and run file discovery/import transactions on desktop JVM."""
from pathlib import Path
import argparse,subprocess,json
p=argparse.ArgumentParser();p.add_argument('--jdk',required=True);p.add_argument('--android-jar',required=True);p.add_argument('--runtime',required=True);a=p.parse_args()
r=Path(__file__).resolve().parents[1];out=r/'build-usb-host';out.mkdir(exist_ok=True);e=r.parent/'电脑测试证据';jdk=Path(a.jdk)
checks=['PackFileScannerCheck','HallResourcesCheck','UsbImportCheck','UsbBundleCheck','HallPublishedPackCheck']
sources=[*sorted((r/'app/src/main/java/org/childhood/arcade').glob('*.java')),*[r/'tests'/(name+'.java') for name in checks]]
cmd=[jdk/'bin/javac','-encoding','UTF-8','-source','8','-target','8','-bootclasspath',a.android_jar,'-cp',r/'app/libs/jna-5.13.0.jar','-d',out,*sources]
q=subprocess.run([str(x) for x in cmd],capture_output=True,text=True);(e/'usb-java-compile.log').write_text(q.stdout+q.stderr);q.check_returncode()
for name in checks[:-1]:
 q=subprocess.run([str(jdk/'bin/java'),'-cp',str(out)+':'+a.runtime,'org.childhood.arcade.'+name],capture_output=True,text=True);(e/(name+'.log')).write_text(q.stdout+q.stderr);print(name,q.returncode,q.stdout.strip());q.check_returncode()
