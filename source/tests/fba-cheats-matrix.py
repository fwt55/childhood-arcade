"""Per-ROM isolated desktop proof for every local FBA game with a native cheat table."""
from pathlib import Path
import ctypes as C,importlib.util,json,subprocess,sys,traceback,faulthandler
faulthandler.enable()
root=Path(__file__).resolve().parents[1];out=root.parent/'金手指开发/街机追加'
special={'mslugdg','mslug2dg','mslug3v','sf2ce','ssf2','mslug5w','mslug3lw','mslug5dg','mslug3g'}
if len(sys.argv)==1:
    inventory=json.loads((out/'街机版本清单.json').read_text());results=[]
    for game in inventory:
        if not game['local'] or game['driver'] in special:continue
        result=subprocess.run([sys.executable,__file__,game['driver'],game['path']],capture_output=True,text=True,timeout=150)
        record=out/('matrix-'+game['driver']+'.json')
        data=json.loads(record.read_text()) if record.exists() else {'driver':game['driver'],'passed':False,'error':result.stderr[-1800:]}
        data['processExit']=result.returncode;(out/('matrix-'+game['driver']+'.log')).write_text(result.stdout+result.stderr);results.append(data);print(game['driver'],result.returncode,data.get('snapshotByteExact'),flush=True)
    (out/'fba-desktop-matrix.json').write_text(json.dumps({'results':results,'allPassed':all(x.get('passed') for x in results),'scope':'Pinned-source desktop baseline and additive variant; Android old-state runtime acceptance remains separate'},indent=2))
    sys.exit(0 if all(x.get('passed') for x in results) else 1)
driver,relative=sys.argv[1:];sys.argv=sys.argv[:1]
spec=importlib.util.spec_from_file_location('fba_host',root/'tests/fba-cheats-host.py');module=importlib.util.module_from_spec(spec);spec.loader.exec_module(module)
module.rom=root/'app/src/main/assets'/relative
try:
    print('baseline load',flush=True);legacy=module.Host(out/'fba-baseline.dylib');print('baseline run',flush=True);legacy.run(120);state=legacy.save();legacy.restore(state);control=legacy.save();legacy.close()
    print('patched load',flush=True);core=module.Host(out/'fba-cheats-experimental.dylib');core.restore(state);exact=core.save()==control
    assert exact,'Patched restore differs from the baseline self-restore control'
    report={'driver':driver,'stateBytes':len(state),'snapshotByteExactToLegacyControl':exact,'legacySelfRestoreChangedBytes':sum(a!=b for a,b in zip(state,control)),'cheatTable':False}
    table=root/'app/src/main/assets/cheats/arcade-native'/(driver+'.json')
    if table.exists():
        profile=json.loads(table.read_text());rows=[row for row in profile['entries'] if row['options'][1]['writes']]
        row=next((row for row in rows if 'Lives' in row['original'] or 'Energy' in row['original'] or 'Health' in row['original']),rows[0])
        writes=row['options'][1]['writes'];cpu,address,value=writes[0];commands='\n'.join('%X:%X:%X'%tuple(w) for w in writes).encode()
        apply=core.lib.retro_arcade_cheats_v1;apply.argtypes=[C.c_char_p];apply.restype=C.c_int
        once=core.lib.retro_arcade_cheats_once_v1;once.argtypes=[C.c_char_p];once.restype=C.c_int
        peek=core.lib.retro_arcade_cheats_peek_v1;peek.argtypes=[C.c_uint,C.c_uint];peek.restype=C.c_int
        print('write',row['original'],writes[0],flush=True);assert once(commands)==0;assert peek(cpu,address)==value
        assert apply(commands)==0;observed=[]
        for _ in range(10):core.run(1);observed.append(peek(cpu,address))
        assert apply(b'')==0;assert core.lib.retro_arcade_cheats_count_v1()==0
        core.restore(state);assert core.save()==control
        report.update(cheatTable=True,project=row['original'],expectedByte=value,frameValues=observed,continuousValueObserved=value in observed,disabledThenRestoreByteExact=True)
    new=core.save();core.close();back=module.Host(out/'fba-baseline.dylib');back.restore(new);back.run(10);back.close()
    report.update(passed=True,patchedToLegacy=True)
except Exception as e:report={'driver':driver,'passed':False,'error':repr(e),'trace':traceback.format_exc()}
(out/('matrix-'+driver+'.json')).write_text(json.dumps(report,indent=2)+'\n')
print(json.dumps(report));sys.exit(0 if report['passed'] else 1)
