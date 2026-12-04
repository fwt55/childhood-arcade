// Captures the real v2.2 UI with a simulated Android bridge. No TV or user data is touched.
const fs=require('fs'),path=require('path'),assert=require('node:assert/strict');
const puppeteer=require('/Users/caodaxia/.codex/video-toolchain/renderers/node_modules/puppeteer-core');
const root=path.resolve(__dirname,'..'),out=path.resolve(root,'../画面确认-2026-11-30');fs.mkdirSync(out,{recursive:true});
const source=fs.readFileSync(path.join(root,'app/src/main/assets/catalog.js'),'utf8'),catalog=JSON.parse(source.slice(source.indexOf('['),source.lastIndexOf(']')+1));
const entries=[],errors=[];
async function main(){
 const browser=await puppeteer.launch({executablePath:'/Applications/Google Chrome.app/Contents/MacOS/Google Chrome',headless:true});
 try{
  const page=await browser.newPage();await page.setViewport({width:1920,height:1080,deviceScaleFactor:1});page.on('pageerror',e=>errors.push(e.message));
  await page.setRequestInterception(true);page.on('request',r=>r.url().startsWith('http://127.0.0.1:18782')?r.continue():r.abort());
  await page.evaluateOnNewDocument(catalog=>{
   const picked=['mario','contra','arcade-kof97','arcade-dino','arcade-captcommr1','pokemon-firered'];
   const games=picked.map(id=>JSON.parse(JSON.stringify(catalog.find(g=>g.id===id)))).filter(Boolean).map(g=>Object.assign(g,{installed:true,embedded:!g.system||g.system==='nes',diskBytes:(!g.system||g.system==='nes')?0:g.bytes,reclaimBytes:(!g.system||g.system==='nes')?0:g.bytes}));
   const library={games,resourceBytes:games.reduce((n,g)=>n+g.diskBytes,0),sharedBytes:262144,availableBytes:1476395008,metadata:{}};
   const store={prefs:{welcome:true,volume:70,favorites:['mario'],recent:[]}};
   const files=[['童年FC合集.zip',9437184,'U盘 / 游戏 / 红白机 / 收藏'],['街机精选.zip',89128960,'U盘 / 下载 / 模拟器 / 街机'],['GBA汉化合集.zip',56623104,'U盘 / 游戏 / 掌机 / 汉化'],['SFC经典游戏.zip',33554432,'U盘 / 游戏 / 超级任天堂'],['星之卡比.nes',786432,'U盘 / 游戏 / 单个游戏'],['宝可梦 火红.gba',16777216,'U盘 / 游戏 / 单个游戏']].map((a,i)=>({id:'file-'+i,name:a[0],bytes:a[1],location:a[2],kind:a[0].endsWith('.zip')?'zip':'game'}));
   const results=[{name:'超级马里奥兄弟.nes',phase:'duplicate'},{name:'星之卡比.nes',phase:'done'},{name:'洛克人.nes',phase:'done'},{name:'宝可梦 火红.gba',phase:'done'},{name:'损坏的游戏.gba',phase:'failed',error:'GBA文件头校验失败'}];
   let operation='',payload={},revision=0,scanning=true,finish=false;
   window.review={finish:()=>finish=true,games,files};
   window.NativeArcade={platformInfo:()=>JSON.stringify({api:23,version:'2.2.0',versionCode:230}),appAbi:()=> 'armeabi-v7a',readStore:k=>store[k]===undefined?null:JSON.stringify(store[k]),writeStore:(k,v)=>{store[k]=JSON.parse(v);return true;},listStoreKeys:()=>JSON.stringify(Object.keys(store)),resourceState:()=> '{}',importedGames:()=> '[]',configureControllers:()=>{},controllerSnapshot:()=> '[]',nativeNesAvailable:()=>false,appUpdateStatus:()=> '{"phase":"idle"}',
    beginLibraryJob:(op,raw)=>{operation=op;payload=JSON.parse(raw);return '{"ticket":"review"}';},
    libraryJobStatus:()=>{let result=library;if(operation==='preview-delete')result={count:payload.hashes.length,reclaimBytes:games.filter(g=>payload.hashes.includes(g.hash)).reduce((n,g)=>n+g.reclaimBytes,0)};
     if(operation==='import'){if(!finish)return JSON.stringify({phase:'running',label:'2 / 5 · 正在识别并保存：星之卡比.nes · 读取与检查 12 MB',rows:results.slice(0,1)});result={library,rows:results,summary:{added:3,duplicates:1,failed:1}};}
     return JSON.stringify({phase:'done',result});},
    beginGamesScan:()=>{revision++;scanning=true;return '{"phase":"scanning"}';},gamesScanStatus:(page,filter)=>{const items=filter==='zip'?files.filter(f=>f.kind==='zip'):files;return JSON.stringify({phase:scanning?'scanning':'ready',revision,sources:[{id:'usb',name:'U盘'}],items,page:0,pages:1,total:items.length,allTotal:6,zipCount:4,examined:682,label:scanning?'正在扫描U盘，已找到6个文件':'扫描已停止，已找到6个文件'});},stopGamesScan:()=>{scanning=false;return '{}';}};
  },catalog);
  const click=async(action,arg)=>page.$eval('[data-action="'+action+'"]'+(arg===undefined?'':'[data-arg="'+arg+'"]'),e=>e.click());
  async function shot(file,title,note){await page.evaluate(()=>document.fonts.ready);await new Promise(r=>setTimeout(r,180));assert(await page.$eval('body',e=>e.scrollWidth<=innerWidth+2));await page.screenshot({path:path.join(out,file)});entries.push({file,title,note});}
  await page.goto('http://127.0.0.1:18782');await page.waitForFunction(()=>window.Arcade&&Arcade.getState().page==='home');
  await shot('01-大厅.png','01 大厅游戏列表','只展示实际安装的游戏；新装仍自带红白机。');
  await click('settings');await click('v2-go','resources');await shot('02-游戏资源入口.png','02 游戏资源入口','统一“导入游戏”，从这里进入管理和导入。');
  await click('v2-import');await page.waitForFunction(()=>document.querySelector('[data-action=lib22-file]'));await click('lib22-file','file-0');await click('lib22-file','file-2');
  await shot('03-U盘扫描与选择.png','03 U盘扫描与选择','多层目录中的ZIP直接列出，支持筛选、多选。');
  await click('lib22-import');await shot('04-导入确认.png','04 导入确认','普通ZIP合集和单个游戏走同一入口。');
  await click('dialog','0');await page.waitForFunction(()=>document.body.innerText.includes('正在识别并保存'));
  await shot('05-导入进行中.png','05 导入进行中','显示处理进度，可停止后续导入。');
  await page.evaluate(()=>review.finish());await page.waitForFunction(()=>document.body.innerText.includes('新增 3，重复 1，失败 1'));
  await new Promise(r=>setTimeout(r,3500));await page.$eval('.v2-panel',e=>e.scrollTop=e.scrollHeight);
  await shot('06-导入结果.png','06 导入结果（向下滚动）','逐项显示成功、重复、失败，已成功的游戏保留。');
  await click('lib22-mode','installed');await page.waitForFunction(()=>document.querySelector('.library22-row'));
  await page.$eval('.v2-panel',e=>e.scrollTop=0);await shot('07-游戏与空间管理.png','07 游戏与空间管理','选游戏删除、查看占用、编辑资料。');
  const hashes=await page.evaluate(()=>review.games.filter(g=>['arcade-kof97','arcade-dino'].includes(g.id)).map(g=>g.hash));for(const h of hashes)await click('lib22-select',h);
  await click('lib22-delete');await page.waitForFunction(()=>document.querySelector('#overlay .modal'));
  await shot('08-删除确认.png','08 删除确认','显示预计释放空间；默认保留存档。');
  await click('dialog','0');const edit=await page.evaluate(()=>review.games.find(g=>g.id==='pokemon-firered').hash);await click('lib22-edit',edit);await page.$eval('.v2-panel',e=>e.scrollTop=0);
  await shot('09-编辑游戏资料.png','09 编辑游戏资料','修改名称、分类和封面，平台由游戏文件识别。');
  await click('v2-go','updates');await page.$eval('.v2-panel',e=>e.scrollTop=0);
  await shot('10-手动检查更新.png','10 手动检查更新','仅点击时联网检查，启动大厅不自动检查。');
  assert.deepEqual(errors,[]);fs.writeFileSync(path.join(out,'capture.json'),JSON.stringify({source:'current v2.2 assets, simulated Android bridge with sample data',viewport:'1920x1080',television:false,entries,errors},null,2));
  const html='<!doctype html><html lang="zh-CN"><meta charset="utf-8"><title>童年游戏厅2.2 · 画面确认</title><style>*{box-sizing:border-box}body{margin:0;padding:32px;background:#f4ebd8;color:#562039;font:18px "PingFang SC",sans-serif}h1{margin:0;font-size:34px}header p{line-height:1.7;margin:10px 0 24px}.grid{display:grid;grid-template-columns:repeat(2,minmax(0,1fr));gap:24px}figure{margin:0;background:#fff9ed;border:1px solid #c7a37a;border-radius:10px;overflow:hidden}img{display:block;width:100%;height:auto}figcaption{padding:14px 18px}strong{font-size:22px}figcaption p{margin:6px 0 0;font-size:17px;line-height:1.5}a{color:inherit}footer{margin-top:24px;line-height:1.6}@media(max-width:800px){.grid{grid-template-columns:1fr}}</style><header><h1>童年游戏厅 2.2 · 改动画面确认</h1><p>当前代码运行截图 · 1920 × 1080 · 电脑预览，尚未在电视实机验收<br>游戏列表、容量、U盘路径与处理进度使用示例数据。点击图片可查看原尺寸。</p></header><div class="grid">'+entries.map(x=>'<figure><a href="'+x.file+'"><img src="'+x.file+'"></a><figcaption><strong>'+x.title+'</strong><p>'+x.note+'</p></figcaption></figure>').join('')+'</div><footer>沿用米黄／酒红／黄色卡带风格。本页仅用于画面确认，不执行安装、发布或用户文件操作。</footer></html>';
  fs.writeFileSync(path.join(out,'画面确认.html'),html);const gallery=await browser.newPage();await gallery.setViewport({width:1800,height:1200});await gallery.goto('file://'+path.join(out,'画面确认.html'));await gallery.evaluate(()=>document.fonts.ready);await gallery.screenshot({path:path.join(out,'画面总览.png'),fullPage:true});console.log(JSON.stringify({out,captured:entries.length,errors},null,2));
 }finally{await browser.close();}
}
main().catch(e=>{console.error(e);process.exit(1)});
