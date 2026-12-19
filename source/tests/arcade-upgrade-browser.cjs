const fs=require('fs'),path=require('path'),http=require('http'),assert=require('node:assert/strict'),{chromium}=require('playwright');
const version=process.env.UPGRADE_TEST_VERSION||'2.3',root=version==='2.2'?path.resolve(__dirname,'../../../10-v2.2-游戏库管理/工程/app/src/main/assets'):path.resolve(__dirname,'../app/src/main/assets'),out=path.resolve(__dirname,'../../电脑测试证据/竖屏自动识别与升级提示');
const manifest=JSON.parse(fs.readFileSync(path.resolve(__dirname,'../../../12-游戏资源包3.0/交付/纯新增街机联调候选-36款/manifest.json'))),catalogText=fs.readFileSync(path.join(root,'catalog.js'),'utf8'),catalog=JSON.parse(catalogText.slice(catalogText.indexOf('['),catalogText.lastIndexOf(']')+1)),mario=catalog.find(g=>g.id==='mario');
(async()=>{const server=http.createServer((req,res)=>{try{const f=path.resolve(root,'.'+decodeURIComponent(new URL(req.url,'http://local').pathname));if(!f.startsWith(root+path.sep)&&f!==root){res.writeHead(403);return res.end();}const target=f===root?path.join(root,'index.html'):f;const ext=path.extname(target);res.setHeader('Content-Type',({'.js':'text/javascript','.css':'text/css','.html':'text/html','.svg':'image/svg+xml','.png':'image/png','.ttf':'font/ttf','.json':'application/json'})[ext]||'application/octet-stream');res.end(fs.readFileSync(version==='2.2'&&path.basename(target)==='app.js'?path.resolve(__dirname,'../../旧大厅升级提示源码补丁/2.2/工程/app/src/main/assets/app.js'):target));}catch(e){res.writeHead(404);res.end();}});await new Promise(r=>server.listen(0,'127.0.0.1',r));const url='http://127.0.0.1:'+server.address().port;
const browser=await chromium.launch({executablePath:'/Applications/Google Chrome.app/Contents/MacOS/Google Chrome',headless:true});const page=await browser.newPage({viewport:{width:1280,height:720}});const errors=[],checks=[];page.on('pageerror',e=>errors.push(e.message));
try{
 await page.route('**/*',route=>route.request().url().startsWith(url)?route.continue():route.abort());
 await page.addInitScript(({mario,imported,version})=>{window.pickerCalls=0;window.batchCalls=0;window.prefsFixture={welcome:true,volume:70,favorites:['mario'],recent:[],scale:'original'};window.savedFixture={prefs:JSON.stringify(prefsFixture)};window.NativeArcade={platformInfo:()=>JSON.stringify({api:28,version:version+'.0',versionCode:240}),readStore:k=>savedFixture[k]||null,writeStore:(k,v)=>{savedFixture[k]=v;return true;},listStoreKeys:()=>JSON.stringify(Object.keys(savedFixture)),writeBatch:raw=>{batchCalls++;for(const e of JSON.parse(raw))savedFixture[e.key]=JSON.stringify(e.value);return true;},configureControllers:()=>{},resourceState:()=> '{}',importedGames:()=> JSON.stringify(imported),nativeNesAvailable:()=>false,appUpdateStatus:()=> '{"phase":"idle"}',beginLibraryJob:()=> '{"ticket":"snap"}',libraryJobStatus:()=>JSON.stringify({phase:'done',result:{games:[{...mario,embedded:true,installed:true,diskBytes:0,reclaimBytes:0},...imported.map(g=>({...g,installed:true,embedded:false,diskBytes:g.bytes,reclaimBytes:g.bytes}))],resourceBytes:0,sharedBytes:0,availableBytes:1000000000,metadata:{}}}),chooseBackupFile:()=>{pickerCalls++;return true;}};},{mario,imported:manifest.games,version});
 await page.goto(url+'/index.html');await page.waitForFunction(()=>window.Arcade&&Arcade.getState().page==='home');
 for(const viewport of [{width:1280,height:720},{width:1920,height:1080}]){
 await page.setViewportSize(viewport);
 await page.locator('[data-action="detail"][data-arg="p30-arcade-ddp2c-cn"]').click();
 await page.waitForFunction(()=>!Arcade.getState().busy);
 await page.locator('[data-action="start"]').first().click();
 await page.waitForFunction(()=>Arcade.getState().dialog==='需要更新游戏大厅');
 const buttons=page.locator('[data-action="dialog"]');assert.equal(await buttons.count(),2);
 for(const b of await buttons.all()){const r=await b.boundingBox();assert(r.x>=0&&r.y>=0&&r.x+r.width<=viewport.width&&r.y+r.height<=viewport.height);}
 await page.screenshot({path:path.join(out,'升级提示-'+version+'-'+viewport.width+'.png')});
 await buttons.nth(1).focus();await page.evaluate(()=>Arcade.keyboardEvent({key:'Enter',keyCode:13,preventDefault(){},repeat:false},true));
 await page.waitForFunction(()=>!Arcade.getState().dialog&&Arcade.getState().page==='detail');
 await page.locator('[data-action="start"]').first().click();
 await page.locator('[data-action="dialog"]').first().focus();await page.evaluate(()=>Arcade.keyboardEvent({key:'Enter',keyCode:13,preventDefault(){},repeat:false},true));
 await page.waitForFunction(()=>Arcade.getState().page==='settings'&&Arcade.getState().settingsSection==='updates');
 checks.push(viewport.width+' popup fits; remote Enter returns to detail and reaches updates');
 await page.goto(url+'/index.html');await page.waitForFunction(()=>window.Arcade&&Arcade.getState().page==='home');
 }
 assert.deepEqual(errors,[]);const result={passed:true,checks,errors,environment:'real Chromium renderer with simulated Android bridge; no native file selector, Android or TV verification'};fs.writeFileSync(path.join(out,'arcade-upgrade-browser-'+version+'.json'),JSON.stringify(result,null,2));console.log(JSON.stringify(result,null,2));
}catch(e){await page.screenshot({path:path.join(out,'arcade-upgrade-browser-failure.png')});console.error((await page.locator('body').innerText()).slice(0,1500));throw e;}finally{await browser.close();await new Promise(r=>server.close(r));}
})().catch(e=>{console.error(e);process.exitCode=1;});
