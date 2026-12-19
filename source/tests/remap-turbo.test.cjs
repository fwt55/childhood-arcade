const test=require('node:test'),assert=require('node:assert/strict'),fs=require('node:fs'),vm=require('node:vm'),path=require('node:path');
const M=require('../app/src/main/assets/v2-model.js'),hash='a'.repeat(64),flush=()=>new Promise(r=>setImmediate(r));
function setup(){
  let dialog=null,failSave=false,saves=0;const errors=[],state={page:'playing',paused:true,busy:false,current:{hash,system:'nes',title:'测试'},prefs:{}};
  const inactive={action:()=>false,guard:()=>false,back:()=>false,active:()=>false,render:()=>'',axis:()=>false};
  const context={HallModel:M,createControllerGuide:()=>inactive,createUsbLibrary:()=>inactive,setTimeout:()=>0,clearTimeout:()=>{},
    document:{getElementById:()=>null,activeElement:null,documentElement:{setAttribute:()=>{},classList:{remove:()=>{}}}}};
  vm.createContext(context);vm.runInContext(fs.readFileSync(path.join(__dirname,'../app/src/main/assets/v2-ui.js'),'utf8'),context);
  const hall=context.createHallV2({state,controllers:()=>['test-pad'],store:{set:async()=>{if(failSave)throw Error('disk full');saves++;}},
    btn:(t,a,v)=>'<button data-action="'+a+'" data-arg="'+v+'">'+t+'</button>',esc:String,title:()=>'',render:()=>{},
    engine:{pause:()=>{},releaseAll:()=>{}},smoothing:()=>{},toast:()=>{},error:(title,e)=>errors.push(String(e)),
    dialog:(title,body,buttons)=>{dialog={title,buttons};}});
  function begin(game,player=1){hall.begin(game);if(player!==1)hall.action('v2-player',String(player));}
  async function swap(scope='game',player=1){
    begin(scope==='game',player);hall.action('v2-bind','1');hall.input(0,true,player);
    assert.equal(dialog.title,'按键已经占用，交换位置？');dialog.buttons[0].fn();hall.action('v2-save');await flush();
    if(scope==='global')begin(true,player);
    assert.equal(hall.mapping(player).bindings[0],1);assert.equal(hall.mapping(player).bindings[1],0);
  }
  async function add(trigger,player=1,output){
    hall.action('v21-view','extras');hall.action('v21-turbo','new');hall.input(trigger,true,player);
    if(output!==undefined)hall.action('v21-turbo-output',String(output));
    hall.action('v21-turbo-done');await flush();
  }
  return {hall,swap,add,begin,errors,state,saves:()=>saves,failSave:value=>{failSave=value;}};
}
for(const scope of ['game','global'])for(const player of [1,2])for(const trigger of [0,1]){
  test(scope+' A/B swap permits '+player+'P turbo on '+M.names[trigger]+' and deletion restores ordinary mapping',async()=>{
    const x=setup();await x.swap(scope,player);await x.add(trigger,player);
    let mapping=x.hall.mapping(player);assert.equal(mapping.turbo.length,1);assert.equal(mapping.turbo[0].output,trigger===0?1:0);
    assert.equal(mapping.bindings[0],1);assert.equal(mapping.bindings[1],0);assert.equal(x.hall.mapping(player===1?2:1).turbo.length,0);
    const cfg=JSON.parse(JSON.stringify(x.hall.config()));M.validConfig(cfg);const migrated=M.migrate(cfg);assert.equal(migrated.recovered.length,0);
    const restored=M.effective(migrated.config,hash,player);assert.equal(restored.turbo[0].trigger,trigger);
    const events=[],router=new M.Router((...e)=>events.push(e));router.input(player,trigger,true,restored,'pad');
    const start=router.turbo[player+':'+trigger+':pad'].start;router.tick(start+55);router.tick(start+105);
    router.input(player,trigger,false,restored,'pad');assert.deepEqual(events,[[player,1-trigger,true],[player,1-trigger,false],[player,1-trigger,true],[player,1-trigger,false]]);
    x.hall.action('v21-turbo-delete','0');x.hall.action('v2-save');await flush();mapping=x.hall.mapping(player);
    assert.equal(mapping.turbo.length,0);assert.equal(mapping.bindings[trigger],1-trigger);
    events.length=0;router.input(player,trigger,true,mapping,'pad');router.input(player,trigger,false,mapping,'pad');
    assert.deepEqual(events,[[player,1-trigger,true],[player,1-trigger,false]]);assert.deepEqual(x.errors,[]);
    if(scope==='global')assert.equal(x.hall.config().global[player].turbo.length,0);
  });
}
test('explicitly selected game output survives editing a turbo trigger after swapping',async()=>{
  const x=setup();await x.swap();await x.add(0,1,0);assert.equal(x.hall.mapping(1).turbo[0].output,0);
  x.hall.action('v21-turbo','0');x.hall.action('v21-turbo-trigger');x.hall.input(1,true,1);x.hall.action('v21-turbo-done');await flush();
  assert.equal(x.hall.mapping(1).turbo.length,1);assert.equal(x.hall.mapping(1).turbo[0].trigger,1);assert.equal(x.hall.mapping(1).turbo[0].output,0);
});
test('two swapped buttons can have separate turbo settings without sharing player or trigger state',async()=>{
  const x=setup();await x.swap();await x.add(0);await x.add(1);assert.equal(x.hall.mapping(1).turbo.length,2);M.validConfig(x.hall.config());
  const events=[],r=new M.Router((...e)=>events.push(e)),m=x.hall.mapping(1);
  r.input(1,0,true,m,'one');r.input(1,1,true,m,'one');r.input(2,0,true,{bindings:{0:1,1:0}},'two');r.release();
  assert.deepEqual(events,[[1,1,true],[1,0,true],[2,1,true],[1,1,false],[1,0,false],[2,1,false]]);assert.equal(Object.keys(r.turbo).length,0);
});
test('pause/disconnect release during the off phase stops every future turbo pulse',async()=>{
  const x=setup();await x.swap();await x.add(0);const e=[],r=new M.Router((...v)=>e.push(v)),m=x.hall.mapping(1);
  r.input(1,0,true,m,'pad');const start=r.turbo['1:0:pad'].start;r.tick(start+55);r.release();const n=e.length;r.tick(start+105);
  assert.equal(e.length,n);assert.deepEqual(r.sources,{});assert.deepEqual(r.held,{});assert.deepEqual(r.turbo,{});
});
test('cancel and failed save preserve ordinary swapped bindings without installing turbo',async()=>{
  const x=setup();await x.swap();const before=JSON.stringify(x.hall.mapping(1));
  x.hall.action('v21-turbo','new');x.hall.input(0,true,1);x.hall.action('v21-turbo-cancel');assert.equal(JSON.stringify(x.hall.mapping(1)),before);
  x.failSave(true);await x.add(0);assert.equal(JSON.stringify(x.hall.mapping(1)),before);assert(x.errors.some(e=>e.includes('disk full')));
});
test('duplicate turbo and combination triggers remain conflicts; ordinary+turbo is the sole newly allowed overlap',()=>{
  const cfg=M.defaults(),m={bindings:{0:1,1:0},turbo:[{trigger:0,output:1,hz:10}]};cfg.games[hash]={1:m};M.validConfig(cfg);
  m.turbo.push({trigger:0,output:0,hz:5});assert.throws(()=>M.validConfig(cfg),/冲突/);m.turbo.pop();
  m.combos=[{trigger:0,outputs:[0,1]}];assert.throws(()=>M.validConfig(cfg),/冲突/);
  m.combos=[{trigger:8,outputs:[0,1]}];m.turbo.push({trigger:8,output:1,hz:10});assert.throws(()=>M.validConfig(cfg),/冲突/);
  assert(!M.comboFree(0,m,'nes'));assert(!M.comboFree(1,m,'nes'));
});
test('UI still refuses a duplicate turbo trigger or the pause key',async()=>{
  const x=setup();await x.swap();await x.add(0);const before=JSON.stringify(x.hall.mapping(1));await x.add(0);
  assert.equal(JSON.stringify(x.hall.mapping(1)),before);assert(x.hall.render().includes('已用于暂停或其他快捷功能'));
  x.hall.action('v21-turbo-cancel');x.hall.config().games[hash][1].menu.pause=12;x.begin(true);
  x.hall.action('v21-turbo','new');x.hall.input(12,true,1);assert(x.hall.render().includes('暂停键不能用于连发'));
  x.hall.action('v21-turbo-done');await flush();assert.equal(x.hall.mapping(1).turbo.length,1);
});
test('swapped turbo reaches actual JSNES input, releases on pause, then restores normal mapping after deletion',async()=>{
  const Engine=require('../app/src/main/assets/engine.js'),lib=require('../app/src/main/assets/library.js');
  const rom=fs.readFileSync(process.env.ARCADE_TEST_ROM||path.join(__dirname,'../app/src/main/assets/roms/mario.nes'));
  const canvas={getContext:()=>({createImageData:()=>({data:new Uint8ClampedArray(61440*4)}),putImageData:()=>{}})},engine=new Engine(canvas);
  engine.load(rom.toString('binary'),lib.sha256(rom));engine.running=true;
  const x=setup();await x.swap();await x.add(0);const mapping=x.hall.mapping(1),r=new M.Router((p,b,down)=>engine.button(p,b,down));
  r.input(1,0,true,mapping,'pad');assert.equal(engine.nes.controllers[1].state[1],65);assert.equal(engine.nes.controllers[1].state[0],64);
  const start=r.turbo['1:0:pad'].start;r.tick(start+55);assert.equal(engine.nes.controllers[1].state[1],64);r.tick(start+105);assert.equal(engine.nes.controllers[1].state[1],65);
  r.release();engine.pause();assert.equal(engine.nes.controllers[1].state[1],64);r.tick(start+205);assert.equal(engine.nes.controllers[1].state[1],64);
  x.hall.action('v21-turbo-delete','0');x.hall.action('v2-save');await flush();engine.running=true;
  r.input(1,0,true,x.hall.mapping(1),'pad');assert.equal(engine.nes.controllers[1].state[1],65);assert.equal(Object.keys(r.turbo).length,0);
  r.input(1,0,false,x.hall.mapping(1),'pad');assert.equal(engine.nes.controllers[1].state[1],64);engine.pause();
});
