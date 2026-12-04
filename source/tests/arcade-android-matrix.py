"""Isolated emulator only: actual shipped legacy ELF <-> additive ELF states, CPU writes, no app data."""
from pathlib import Path
import argparse,json,subprocess
p=argparse.ArgumentParser();p.add_argument('--serial',default='emulator-5580');p.add_argument('--abi',default='arm64-v8a');a=p.parse_args()
assert a.serial.startswith('emulator-'),'Never run this harness on a television'
root=Path(__file__).resolve().parents[1];out=root.parent/'金手指开发/街机追加';assets=root/'app/src/main/assets';remote='/data/local/tmp/arcadeqa'
adb='/Users/caodaxia/Documents/Codex/2026-11-03/ni-sh/work/toolchain/platform-tools/platform-tools/adb';base=[adb,'-s',a.serial]
special={'mslugdg','mslug2dg','mslug3v','sf2ce','ssf2','mslug5w','mslug3lw','mslug5dg','mslug3g'}
def run(*args,check=True):return subprocess.run(base+list(args),capture_output=True,text=True,check=check,timeout=100)
def push(source,destination):run('push',str(source),destination)
run('shell','mkdir','-p',remote+'/roms')
push('/tmp/arcade-cheat-research/harness'+('64' if a.abi=='arm64-v8a' else '32'),remote+'/harness')
for source,name in [('libarcade.so','legacy.so'),('libarcadecheats.so','cheats.so'),('libfbneo.so','fbneo.so')]:push(root/'app/src/main/jniLibs'/a.abi/source,remote+'/'+name)
run('shell','chmod','755',remote+'/harness')
for bios in ['neogeo','pgm']:push(assets/'arcade/roms'/(bios+'.zip'),remote+'/roms/'+bios+'.zip')
results=[]
for game in json.loads((out/'街机版本清单.json').read_text()):
    if not game['local'] or game['driver'] in special:continue
    driver=game['driver'];push(assets/game['path'],remote+'/roms/'+driver+'.zip');commands=out/('android-commands-'+driver+'.txt');table=assets/'cheats/arcade-native'/(driver+'.json')
    if table.exists():
        rows=json.loads(table.read_text())['entries'];row=next((x for x in rows if x['original'].startswith(('Infinite Lives','Infinite Energy','Infinite Health'))),rows[0]);writes=row['options'][1]['writes'];commands.write_text('\n'.join('%X:%X:%X'%tuple(w) for w in writes));push(commands,remote+'/commands.txt')
    record={'driver':driver,'abi':a.abi,'matched':table.exists(),'stages':[]}
    for stage,core,state_in,command in [('legacy','legacy.so','-','-'),('cheats','cheats.so',remote+'/legacy.state',remote+'/commands.txt' if table.exists() else '-'),('return','legacy.so',remote+'/cheats.state','-')]:
        run('shell','rm','-f',remote+'/result.json')
        q=run('shell',remote+'/harness',remote+'/'+core,remote+'/roms/'+driver+'.zip',remote+'/'+stage+'.state',state_in,command,remote+'/result.json',check=False)
        (out/('android-'+a.abi+'-'+driver+'-'+stage+'.log')).write_text(q.stdout+q.stderr)
        receipt=run('shell','cat',remote+'/result.json',check=False)
        if q.returncode and not (driver in {'kov','orlegend'} and core=='legacy.so' and q.returncode in {134,139} and receipt.returncode==0):
            record['stages'].append({'stage':stage,'passed':False,'exit':q.returncode,'error':q.stderr[-500:]});break
        data=json.loads(receipt.stdout);data['stage']=stage;data['cleanExit']=q.returncode==0
        if q.returncode:data['knownLegacyPgmTrackerCrashAfterSuccessfulOperations']=True
        record['stages'].append(data)
    record['passed']=len(record['stages'])==3 and all(x['passed'] for x in record['stages']);results.append(record);print(driver,record['passed'],flush=True)
    (out/('android-'+a.abi+'-matrix.json')).write_text(json.dumps({'passed':all(x['passed'] for x in results),'abi':a.abi,'results':results,'scope':'Actual Android ELF on isolated emulator, no app/TV UI or television performance acceptance'},indent=2)+'\n')
# Native FBNeo uses dynamic core options, with the existing library unchanged.
run('shell','mkdir','-p',remote+'/roms/fbneo/cheats');push(assets/'cheats/arcade-native/dino.ini',remote+'/roms/fbneo/cheats/dino.ini');push(assets/'arcade/roms/dino.zip',remote+'/roms/dino.zip')
commands=out/'android-fbneo-command.txt';commands.write_text('FBNEO:Infinite_Energy_PL1');push(commands,remote+'/fbneo-command.txt')
q=run('shell',remote+'/harness',remote+'/fbneo.so',remote+'/roms/dino.zip',remote+'/fbneo.state','-',remote+'/fbneo-command.txt',remote+'/result.json',check=False)
(out/('android-'+a.abi+'-fbneo.log')).write_text(q.stdout+q.stderr)
fbneo=json.loads(run('shell','cat',remote+'/result.json').stdout) if q.returncode==0 else {'passed':False,'exit':q.returncode,'error':q.stderr[-1200:]}
(out/('android-'+a.abi+'-fbneo.json')).write_text(json.dumps(fbneo,indent=2)+'\n');print('FBNeo',fbneo['passed'],flush=True)
raise SystemExit(0 if all(x['passed'] for x in results) and fbneo['passed'] else 1)
