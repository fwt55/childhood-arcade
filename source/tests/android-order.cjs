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
 const environment=await evaluate('({userAgent:navigator.userAgent,viewport:[innerWidth,innerHeight],bridge:!!window.NativeArcade})');assert(environment.bridge);
 const before=await evaluate('(async function(){var keys=await Arcade.store.keys(),slots={};for(var i=0;i<keys.length;i++)if(keys[i].indexOf("slot:")===0)slots[keys[i]]=await Arcade.store.get(keys[i]);return {prefs:await Arcade.store.get("prefs"),slots:slots};})()');
 const initial=await evaluate('Array.from(document.querySelectorAll(".grid [data-action=detail]")).map(function(el){return el.getAttribute("data-arg");})');assert.equal(initial.length,129);assert.deepEqual(initial.slice(0,8),['contra','mario','battlecity','chipdale','chipdale2','snowbros','tmnt2','superc']);
 await click('organize');await wait('Arcade.getState().page==="organize"');assert.equal(await evaluate('document.querySelectorAll(".order-card").length'),129);
 // Let Android commit the newly focused WebView layout before OS-level key injection.
 await delay(400);
 shell(['shell','input','keyevent','23']);await wait('!!document.querySelector(".is-moving")');shell(['shell','input','keyevent','22']);await wait('document.querySelector(".order-card").getAttribute("data-arg")==="mario"');shell(['shell','input','keyevent','23']);await wait('!document.querySelector(".is-moving")');await shot('android-organize.png');await click('order-save');await wait('Arcade.getState().page==="home"&&!Arcade.getState().busy');
 const saved=await evaluate('Arcade.store.get("prefs")');assert.equal(saved.homeOrder[0],'mario');assert.equal(saved.homeOrder.length,129);for(const k of Object.keys(before.prefs))if(k!=='homeOrder')assert.deepEqual(saved[k],before.prefs[k]);
 const disk=JSON.parse(shell(['exec-out','run-as','org.childhood.arcade','cat','files/store/prefs.json']));assert.deepEqual(disk.homeOrder,saved.homeOrder);
 await evaluate('location.reload()');await wait('window.Arcade&&Arcade.getState().page==="home"');assert.equal(await evaluate('document.querySelector(".grid [data-action=detail]").getAttribute("data-arg")'),'mario');
 await click('organize');await click('order-select','snowbros');await click('order-top');shell(['shell','input','keyevent','4']);await wait('Arcade.getState().dialog==="放弃这次整理？"');await evaluate('Array.from(document.querySelectorAll("button")).find(function(el){return el.textContent==="放弃更改";}).click()');await wait('Arcade.getState().page==="home"');assert.deepEqual((await evaluate('Arcade.store.get("prefs")')).homeOrder,saved.homeOrder);
 const after=await evaluate('(async function(){var keys=await Arcade.store.keys(),slots={};for(var i=0;i<keys.length;i++)if(keys[i].indexOf("slot:")===0)slots[keys[i]]=await Arcade.store.get(keys[i]);return slots;})()');assert.deepEqual(after,before.slots);await shot('android-custom-home.png');
 const result={passed:true,environment,android:shell(['shell','getprop','ro.build.version.release']).trim(),checks:['129 grouped TV games use classic priority','Android D-pad center picks and drops; D-pad right moves a family','Native AtomicFile writes the custom order','Reload restores saved order','Android Back prompts before discarding edits','Cancelling leaves saved order, settings and all existing slots unchanged'],targetTelevisionTested:false,physicalControllerTested:false};
 fs.writeFileSync(path.join(out,'android-order-results.json'),JSON.stringify(result,null,2));console.log(JSON.stringify(result,null,2));
}catch(e){console.error(e);process.exitCode=1;}finally{if(ws)ws.close();}
})();
