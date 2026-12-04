const fs=require('node:fs'),path=require('node:path'),assert=require('node:assert/strict'),{execFileSync}=require('node:child_process');
const adb=process.env.ARCADE_ADB||'adb',serial=process.env.ARCADE_SERIAL||'emulator-5556',port=19223;
if(!serial.startsWith('emulator-'))throw new Error('此自动测试只允许明确指定的本地模拟器，不操作真实电视');
const out=path.resolve(__dirname,'../build/qa');fs.mkdirSync(out,{recursive:true});
function shell(args,buffer){return execFileSync(adb,['-s',serial,...args],{encoding:buffer?null:'utf8',maxBuffer:8*1024*1024});}
function delay(ms){return new Promise(r=>setTimeout(r,ms));}
(async()=>{let ws;
try{
 const pid=shell(['shell','pidof','org.childhood.arcade']).trim();assert(/^\d+$/.test(pid));shell(['forward','tcp:'+port,'localabstract:webview_devtools_remote_'+pid]);
 const targets=await (await fetch('http://127.0.0.1:'+port+'/json/list')).json();const target=targets.find(x=>(x.url==='file:///android_asset/index.html'||x.url==='https://appassets.androidplatform.net/assets/index.html'));assert(target);
 ws=new WebSocket(target.webSocketDebuggerUrl);await new Promise((resolve,reject)=>{ws.onopen=resolve;ws.onerror=reject;});let seq=0;const pending=new Map();ws.onmessage=e=>{const msg=JSON.parse(e.data);if(pending.has(msg.id)){const {resolve,reject}=pending.get(msg.id);pending.delete(msg.id);msg.error?reject(new Error(JSON.stringify(msg.error))):resolve(msg.result);}};
 function call(method,params){return new Promise((resolve,reject)=>{const id=++seq;pending.set(id,{resolve,reject});ws.send(JSON.stringify({id,method,params}));});}
 async function evaluate(expression){const r=await call('Runtime.evaluate',{expression,returnByValue:true,awaitPromise:true,userGesture:true});if(r.exceptionDetails)throw new Error(r.exceptionDetails.text+': '+JSON.stringify(r.exceptionDetails.exception));return r.result.value;}
 async function wait(expression){const start=Date.now();while(Date.now()-start<20000){if(await evaluate(expression))return;await delay(150);}throw new Error('等待条件超时：'+expression+'; state='+JSON.stringify(await evaluate('Arcade.getState()')));}
 async function click(action,arg){await evaluate('document.querySelector('+JSON.stringify('[data-action="'+action+'"]'+(arg===undefined?'':'[data-arg="'+arg+'"]'))+').click()');}
 async function shot(name){await delay(180);fs.writeFileSync(path.join(out,name),shell(['exec-out','screencap','-p'],true));}
 await wait('window.Arcade && Arcade.getState().page!=="loading"');let s=await evaluate('Arcade.getState()');if(s.page==='welcome')await click('welcome-done');else if(s.page!=='home'){await evaluate('location.reload()');await wait('window.Arcade&&Arcade.getState().page==="home"');}
 const environment=await evaluate('({userAgent:navigator.userAgent,viewport:[innerWidth,innerHeight],bridge:!!window.NativeArcade})');assert(environment.bridge);const checks=[];
 for(const id of ['chipdale','chipdale2','snowbros','tmnt2','superc','kuniofight']){
  await evaluate('location.reload()');await wait('window.Arcade&&Arcade.getState().page==="home"');
  await click('detail',id);await click('start');await wait('Arcade.getState().page==="playing"&&Arcade.getState().frames>120');
  await evaluate('Arcade.nativeKey(108,true,401,true,false)');await delay(120);await evaluate('Arcade.nativeKey(108,false,401,true,false)');await wait('Arcade.getState().frames>240');
  await evaluate('Arcade.nativeKey(96,true,401,true,false);Arcade.nativeKey(97,true,402,true,false)');
  assert.equal(await evaluate('Arcade.engine.nes.controllers[1].state[0]'),65);assert.equal(await evaluate('Arcade.engine.nes.controllers[2].state[1]'),65);
  await evaluate('Arcade.nativeKey(96,false,401,true,false);Arcade.nativeKey(97,false,402,true,false)');
  await wait('(function(){var d=document.getElementById("screen").getContext("2d").getImageData(0,0,256,240).data,s={};for(var i=0;i<d.length;i+=4)s[d[i]+","+d[i+1]+","+d[i+2]]=1;return Object.keys(s).length>3;})()');
  const video=await evaluate('(function(){var d=document.getElementById("screen").getContext("2d").getImageData(0,0,256,240).data,s={};for(var i=0;i<d.length;i+=4)s[d[i]+","+d[i+1]+","+d[i+2]]=1;return Object.keys(s).length;})()');assert(video>3,id+' has rendered colors');
  await evaluate('Arcade.lifecyclePause()');await wait('Arcade.getState().paused');
  const restore=await evaluate('(function(){var e=Arcade.engine,s=e.snapshot(),pc=e.nes.cpu.REG_PC,ram=JSON.stringify(Array.from(e.nes.cpu.mem));e.nes.frame();e.restore(s);return {pc:e.nes.cpu.REG_PC===pc,ram:JSON.stringify(Array.from(e.nes.cpu.mem))===ram};})()');assert(restore.pc&&restore.ram);
  await shot('android-new-'+id+'.png');console.log('Android new game passed',id);checks.push({id,frames:await evaluate('Arcade.getState().frames'),colors:video,cpuRamRestore:true,twoPlayerInputRegisters:true});
 }
 const result={passed:true,environment,checks,targetTelevisionTested:false,physicalControllerTested:false,humanAudioListening:false};
 fs.writeFileSync(path.join(out,'android-expansion-results.json'),JSON.stringify(result,null,2));console.log(JSON.stringify(result,null,2));
}catch(e){console.error(e);process.exitCode=1;}finally{if(ws)ws.close();}
})();
