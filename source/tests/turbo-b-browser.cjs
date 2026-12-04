const puppeteer=require('/Users/caodaxia/.codex/video-toolchain/renderers/node_modules/puppeteer-core'),assert=require('node:assert/strict'),fs=require('node:fs'),path=require('node:path');
const out=path.resolve(__dirname,'../../电脑测试证据/连发B回归');fs.mkdirSync(out,{recursive:true});
(async()=>{
 const browser=await puppeteer.launch({executablePath:'/Applications/Google Chrome.app/Contents/MacOS/Google Chrome',headless:true,args:['--autoplay-policy=no-user-gesture-required']}),checks=[],errors=[];
 let page;
 try{
  for(const transport of ['native','browser']){
   const context=await browser.createBrowserContext();page=await context.newPage();await page.setViewport({width:1280,height:720});page.on('pageerror',e=>errors.push(e.message));
   await page.setRequestInterception(true);page.on('request',r=>r.url().startsWith('http://127.0.0.1:18772')?r.continue():r.abort());
   await page.evaluateOnNewDocument(transport=>{window.transport=transport;window.pads=transport==='browser'?[0,1].map(index=>({id:'Turbo Pad '+index,index,buttons:Array.from({length:17},()=>({pressed:false})),axes:[0,0,0,0]})):[];Object.defineProperty(navigator,'getGamepads',{value:()=>pads});},transport);
   const click=async(a,v)=>{const q='[data-action="'+a+'"]'+(v===undefined?'':'[data-arg="'+v+'"]');await page.waitForSelector(q);await page.$eval(q,e=>e.click());await page.waitForFunction(()=>!Arcade.getState().busy);};
   const key=async(code,down,player=1)=>{await page.evaluate((code,down,player)=>{if(transport==='native')Arcade.nativeKey(code,down,player===1?11:12,true,false);else pads[player-1].buttons[{96:0,97:1,99:2,103:5,19:12}[code]].pressed=down;},code,down,player);await new Promise(r=>setTimeout(r,45));};
   const tap=async(code,player=1)=>{await key(code,true,player);await key(code,false,player);};
   await page.goto('http://127.0.0.1:18772');await click('welcome-done');
   if(transport==='native')await page.evaluate(()=>{Arcade.nativeRegister(11,1,'Turbo Native 1');Arcade.nativeRegister(12,2,'Turbo Native 2');});
   await click('detail','contra');await click('start');await page.waitForFunction(()=>Arcade.getState().page==='playing');await page.keyboard.press('Escape');await click('v2-game');await click('v21-view','extras');await click('v21-turbo','new');
   await tap(97,2);assert(await page.$('[data-action=v21-turbo-trigger]'),'2P must not dismiss or capture 1P modal');
   await tap(19);assert(await page.$('[data-action=v21-turbo-trigger]'),'direction navigates without becoming trigger');
   await tap(97);assert((await page.$eval('[data-action=v21-turbo-trigger]',e=>e.textContent)).includes('：B'),'B must be captured immediately instead of returning');
   await tap(96);assert(await page.$('[data-action=v21-turbo-done]'),'A chooses output without confirming another control');await tap(97,2);assert(await page.$('[data-action=v21-turbo-done]'),'other player cannot return from output selection');await tap(97);assert(await page.$('[data-action=v21-turbo-output][data-arg="1"].active'),'B selects repeated B instead of returning');const colors=await page.$$eval('[data-action=v21-turbo-output]',els=>els.map(el=>({active:el.classList.contains('active'),background:getComputedStyle(el).backgroundColor})));assert.notEqual(colors.find(x=>x.active).background,colors.find(x=>!x.active).background,'selected game output stays highlighted in root modal');await page.screenshot({path:path.join(out,transport+'-实体B选择重复游戏B.png')});await click('v21-turbo-done');assert.equal(await page.$('[data-action=v21-turbo-trigger]'),null,'B trigger is allowed despite menu back assignment');
   await click('v2-save');assert.deepEqual(await page.evaluate(()=>Arcade.hall.mapping(1).turbo),[{trigger:1,output:1,hz:10}]);assert.equal(await page.evaluate(()=>Arcade.hall.config().menu.back),1);assert.deepEqual(await page.evaluate(()=>Arcade.hall.mapping(2).turbo),[]);
   await page.screenshot({path:path.join(out,transport+'-B射击连发已保存.png')});
   await page.keyboard.press('Escape');await click('resume');await key(97,true);
   const samples=await page.evaluate(()=>new Promise(resolve=>{const values=[],timer=setInterval(()=>values.push(Arcade.engine.nes.controllers[1].state[1]),10);setTimeout(()=>{clearInterval(timer);resolve(values);},350);}));assert(samples.includes(65)&&samples.includes(64));
   await key(97,false);await page.waitForFunction(()=>Arcade.engine.nes.controllers[1].state[1]===64);
   await key(97,true);await page.keyboard.press('Escape');assert.equal(await page.evaluate(()=>Arcade.engine.nes.controllers[1].state[1]),64);await key(97,false);await click('v2-game');await click('v21-view','extras');
   await click('v21-turbo','0');await click('v21-turbo-trigger');await tap(96);await click('v21-turbo-done');await click('v2-save');assert.equal(await page.evaluate(()=>Arcade.hall.mapping(1).turbo[0].trigger),0,'A confirm is also allowed as in-game trigger');
   await click('v21-turbo','0');await click('v21-turbo-trigger');await tap(99);await tap(97);await click('v21-turbo-done');await click('v2-save');assert.deepEqual(await page.evaluate(()=>Arcade.hall.mapping(1).turbo),[{trigger:8,output:1,hz:10}]);await click('v21-turbo','0');await click('v21-turbo-trigger');await tap(97);await tap(97);await click('v21-turbo-done');await click('v2-save');
   await click('v21-turbo','new');await click('v21-turbo-trigger');await tap(97);await click('v21-turbo-done');assert(await page.$('[data-action=v21-turbo-trigger]'),'duplicate trigger still rejected');await click('v21-turbo-cancel');
   await page.reload();await page.waitForFunction(()=>Arcade.getState().page==='home');await click('detail','contra');await click('start');await page.waitForFunction(()=>Arcade.getState().page==='playing');assert.equal(await page.evaluate(()=>Arcade.hall.mapping(1).turbo[0].trigger),1);await page.keyboard.press('Escape');await click('v2-game');await tap(97);assert(await page.evaluate(()=>Arcade.getState().paused),'B still returns from settings outside capture');
   checks.push(transport+': direct B capture, physical A/B output selection without menu actions, X-to-B mapping, 2P isolation, direction navigation, A/B trigger save, unchanged menu, actual NES pulses, release/pause stop, duplicate protection and reload');
   await context.close();
  }
  assert.deepEqual(errors,[]);fs.writeFileSync(path.join(out,'results.json'),JSON.stringify({passed:true,checks,errors,television:false,physicalController:false},null,2));console.log(JSON.stringify({passed:true,checks}));
 }catch(e){if(page&&!page.isClosed()){console.log(await page.evaluate(()=>({state:Arcade.getState(),text:document.body.innerText.slice(-1200)})));await page.screenshot({path:path.join(out,'failure.png')});}throw e;}finally{await browser.close();}
})().catch(e=>{console.error(e);process.exit(1);});
