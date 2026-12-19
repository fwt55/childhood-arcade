const fs=require('node:fs'),path=require('node:path'),assert=require('node:assert/strict');
const puppeteer=require('/Users/caodaxia/.codex/video-toolchain/renderers/node_modules/puppeteer-core');
const root=path.resolve(__dirname,'..'),assets=path.join(root,'app/src/main/assets'),evidence=path.resolve(root,'../电脑测试证据/搜索首字母');
fs.mkdirSync(evidence,{recursive:true});
(async()=>{
  // Serve local bytes through interception; no listening socket or external network.
  const base='http://arcade-v23.test';
  const browser=await puppeteer.launch({executablePath:'/Applications/Google Chrome.app/Contents/MacOS/Google Chrome',headless:true,pipe:true});
  try{
    const page=await browser.newPage(),errors=[],external=[],checks=[];
    await page.setViewport({width:1280,height:720});
    page.on('pageerror',e=>errors.push(e.message));
    await page.setRequestInterception(true);page.on('request',async req=>{
      try {
        if(!req.url().startsWith(base+'/')){external.push(req.url());return req.abort();}
        const pathname=decodeURIComponent(new URL(req.url()).pathname),file=path.resolve(assets,'.'+(pathname==='/'?'/index.html':pathname));
        if(!file.startsWith(assets+path.sep))return req.respond({status:403});
        let stat;try{stat=fs.statSync(file);}catch(e){return req.respond({status:404});}
        if(!stat.isFile())return req.respond({status:404});
        const types={'.js':'text/javascript','.html':'text/html','.css':'text/css','.png':'image/png','.svg':'image/svg+xml','.json':'application/json','.wasm':'application/wasm'};
        return req.respond({status:200,contentType:types[path.extname(file)]||'application/octet-stream',body:req.method()==='HEAD'?'':fs.readFileSync(file)});
      }catch(err){errors.push(err.message);try{await req.abort();}catch(ignore){}}
    });
    await page.goto(base);await page.waitForFunction(()=>window.Arcade&&['welcome','home'].indexOf(Arcade.getState().page)>=0,{timeout:60000});
    const click=async(action,arg)=>page.$eval('[data-action="'+action+'"]'+(arg===undefined?'':'[data-arg="'+arg+'"]'),el=>el.click());
    if(await page.evaluate(()=>Arcade.getState().page==='welcome'))await click('welcome-done');
    await click('search');
    async function query(value){await page.$eval('#query',(el,value)=>{el.value=value;el.dispatchEvent(new Event('input',{bubbles:true}));},value);return page.$$eval('[data-action="detail"]',els=>els.map(el=>({id:el.dataset.arg,title:el.innerText})));}
    for(const value of ['QH','qh',' q h ','QH97','97','拳皇','KOF']){
      const rows=await query(value);assert(rows.some(row=>row.id==='arcade-kof97'),value+': actual search page missing KOF97');
      if(value==='QH97')assert(!rows.some(row=>row.id==='arcade-kof98'));
      checks.push({query:value,results:rows.map(row=>row.id)});
    }
    await query('QH');await page.screenshot({path:path.join(evidence,'QH-拳皇搜索-1280.png')});
    for(const [value,id] of [['CJ','mario'],['HDL','contra'],['SGZJ','arcade-kov']]){
      const rows=await query(value);assert(rows.some(row=>row.id===id),value);checks.push({query:value,results:rows.map(row=>row.id)});
    }
    assert.equal((await query('ZZZZZZZZZZ')).length,0);await click('clear-all');assert((await page.$$('[data-action="detail"]')).length>0);
    // Exercise the TV's on-screen letter keyboard rather than only filling the input.
    await query('');await click('type','Q');await click('type','H');assert((await page.$$eval('[data-action="detail"]',els=>els.map(el=>el.dataset.arg))).includes('arcade-kof97'));
    await click('delete-char');assert.equal(await page.$eval('#query',el=>el.value),'Q');
    checks.push('on-screen Q/H keys, delete, empty-state and clear-all work');
    await page.reload();await page.waitForFunction(()=>window.Arcade&&Arcade.getState().page==='home',{timeout:60000});await click('search');assert((await query('QH')).some(row=>row.id==='arcade-kof97'));
    // Existing game-library rename/save path must refresh the search index immediately.
    await click('settings');await click('v2-go','resources');await click('v2-go','library22');
    await page.waitForFunction(()=>document.querySelector('[data-action="lib22-edit"]'),{timeout:60000});
    const marioHash=await page.evaluate(()=>window.GAME_CATALOG.find(g=>g.id==='mario').hash);
    // Sort/name pagination is avoided by entering via the existing delegated edit action.
    await page.evaluate(hash=>Arcade.library22.action('lib22-edit',hash),marioHash);
    await page.waitForSelector('#library22-title');await page.$eval('#library22-title',el=>el.value='测试风云再起');await click('lib22-save');
    await page.waitForFunction(()=>document.body.innerText.indexOf('游戏资料已保存')>=0);
    await click('search');assert((await query('CSFYZQ')).some(row=>row.id==='mario'));
    checks.push('renaming via library editor immediately enables new title initials');
    await page.reload();await page.waitForFunction(()=>window.Arcade&&Arcade.getState().page==='home',{timeout:60000});await click('search');assert((await query('CSFYZQ')).some(row=>row.id==='mario'));
    checks.push('renamed title initials survive reload; isolated browser profile only');
    assert.deepEqual(errors,[]);assert.deepEqual(external,[]);
    const result={passed:true,scope:'desktop browser, actual 226-version source catalogue; not television/Android WebView',checks,pageErrors:errors,externalRequests:external};
    fs.writeFileSync(path.join(evidence,'browser-results.json'),JSON.stringify(result,null,2));console.log(JSON.stringify(result));
  }finally{await browser.close();}
})().catch(err=>{console.error(err);process.exitCode=1;});
