"""Provision only the new, isolated local QA app; keep production/user files untouched."""
from pathlib import Path
import json,subprocess,zipfile,tarfile,io,sys
abi=sys.argv[1] if len(sys.argv)>1 else "arm64"
assert abi in {"arm32","arm64"}
r=Path(__file__).resolve().parents[1];o=r.parent/'电脑测试证据/全游戏复验-20261203';rows=json.loads((o/'游戏资源校验.json').read_text())['games'];adb='/Users/caodaxia/Documents/Codex/2026-11-03/ni-sh/work/toolchain/platform-tools/platform-tools/adb';base=[adb,'-s','emulator-5582' if abi=='arm32' else 'emulator-5580'];package='org.childhood.arcade.fullqa32' if abi=='arm32' else 'org.childhood.arcade.fullqa'
if abi=='arm32':o=r.parent/'电脑测试证据/32位Android复验-20261203'
subprocess.run(base+['shell','am','force-stop',package],check=True)
with zipfile.ZipFile(r.parent/('交付/Release附件/childhood-arcade-2.2.0-'+abi+'.apk')) as z:embedded=set(n[7:] for n in z.namelist() if n.startswith('assets/roms/'))
files={};games=[];index=[]
for row in rows:
 if row['path'] in embedded:continue
 system=row.get('system','nes');kind=system if system in {'nes','gba','md','sfc'} else 'arcade';canonical=('roms/' if kind=='nes' else kind+'/roms/')+Path(row['path']).name
 files[canonical]=row['fixture'];g={k:v for k,v in row.items() if k!='fixture'};g['path']=canonical;games.append(g);index.append({'path':canonical,'existing':canonical,'sha256':row['hash'],'bytes':row['bytes']})
 if row.get('bios'):files[str(Path(canonical).parent/row['bios'])]=str(r/'app/src/main/assets/arcade/roms'/row['bios'])
data=json.dumps({'games':games,'files':index,'retained':[],'version':'2.2.0','addedHashes':[x['hash'] for x in games]},ensure_ascii=False).encode()
log=(o/'隔离资源传输.log').open('wb')
subprocess.run(base+['shell','run-as',package,'mkdir','-p','files'],check=True)
q=subprocess.Popen(base+['shell','-T','run-as',package,'tar','xf','-']+([] if abi=='arm32' else ['--no-same-owner'])+['-C','files'],stdin=subprocess.PIPE,stdout=log,stderr=subprocess.STDOUT)
with tarfile.open(fileobj=q.stdin,mode='w|') as t:
 for name,source in files.items():t.add(source,arcname=name,recursive=False)
 f=tarfile.TarInfo('resource-index.json');f.size=len(data);f.mode=0o600;t.addfile(f,io.BytesIO(data))
q.stdin.close();code=q.wait(timeout=600 if abi=="arm32" else 180);log.close();assert code==0,(code,(o/'隔离资源传输.log').read_text()[-1200:])
(o/'隔离资源布置.json').write_text(json.dumps({'package':package,'embedded':len(embedded),'externalGames':len(games),'files':len(files),'productionDataModified':False},ensure_ascii=False,indent=2))
print('provisioned',len(games),'external games')
subprocess.run(base+['shell','am','start','-n',package+'/org.childhood.arcade.MainActivity'],check=True)
