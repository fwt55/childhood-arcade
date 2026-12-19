from pathlib import Path
import subprocess,json,os
R=Path('/Users/caodaxia/Documents/ChatGPT/自媒体工程');P=R/'新版本发布/12-游戏资源包3.0/第三批-中文街机';E=R/'新版本发布/11-v2.3-体验优化/电脑测试证据/新旧街机核心自动选择';D=E/'desktop-switch';D.mkdir(exist_ok=True);old=R/'新版本发布/10-v2.2-游戏库管理/金手指开发/街机追加/fba-baseline.dylib';new=P/'测试证据/FBNeo桌面对照核心/fbneo-test-only.dylib';oldrom=P/'测试证据/新核心兼容旧街机/isolated-roms';newrom=P/'候选原件';source=(P/'测试证据/arcade-qa.c').read_text();source=source.replace('int main(int argc,char **argv){','static int run_game(int argc,char **argv){',1).replace('retro_unload_game();retro_deinit();free(rom);return 0;','retro_unload_game();retro_deinit();free(rom);dlclose(core);return 0;')
jobs=[]
for cycle in range(3):
 for c,rom,k in [(old,oldrom/'dino.zip','old-dino'),(new,newrom/'kov2.zip','new-kov2'),(old,oldrom/'kof97.zip','old-kof97'),(new,newrom/'theglad.zip','new-theglad'),(old,oldrom/'mslug3.zip','old-mslug3'),(new,newrom/'martmast.zip','new-martmast')]:jobs.append([str(c),str(rom),str(D/f'{cycle}-{k}')])
q=lambda s:json.dumps(s,ensure_ascii=False)
source+='\nint main(void){\n'
for i,(c,rom,out) in enumerate(jobs):
 source+='for(unsigned i=0;i<optionCount;i++){free(options[i].key);free(options[i].value);}optionCount=mapCount=width=height=format=frames=0;audioNonzero=audioSamples=0;memset(buttons,0,sizeof(buttons));\n'
 args=['qa',c,rom,out,'0/-/0/1200','0/2/15/60','0/3/15/180','0/8/15/180','verify-state']
 source+=' {char *args[]={'+','.join(q(s) for s in args)+'}; int rc=run_game('+str(len(args))+',args);if(rc)return rc;printf("SWITCH_OK '+str(i)+'\\n");fflush(stdout);}\n'
source+='return 0; }\n';(D/'switch-sequence.c').write_text(source)
subprocess.run(['clang','-O2','-I',str(R/'.cache/arcade-cores/mgba/src/platform/libretro'),str(D/'switch-sequence.c'),'-o',str(D/'switch-sequence')],check=True)
env=os.environ.copy();env['fbneo-neogeo-mode']='MVS'
for k in ['kov2','theglad','martmast']:env['fbneo-dipswitch-'+k+'-Region_(Fake)']='China'
r=subprocess.run([str(D/'switch-sequence')],cwd=newrom,env=env,capture_output=True,text=True,timeout=160);(D/'run.log').write_text(r.stdout+r.stderr);probes=[]
for line in r.stdout.splitlines():
 try:
  v=json.loads(line)
  if v.get('stateProbe'):probes.append(v)
 except:pass
passed=r.returncode==0 and r.stdout.count('SWITCH_OK ')==18 and len(probes)==18 and all(v['identicalImage'] for v in probes)
result=dict(passed=passed,exit=r.returncode,sessions=18,completed=r.stdout.count('SWITCH_OK '),stateReplayChecks=len(probes),allStateReplaysMatched=all(v['identicalImage'] for v in probes),scope='同一电脑进程反复加载、保存恢复、退出、卸载旧FBA/新FBNeo；非Android运行验收')
(D/'summary.json').write_text(json.dumps(result,ensure_ascii=False,indent=2)+'\n');print(json.dumps(result,ensure_ascii=False,indent=2));assert passed
