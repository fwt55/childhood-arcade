const test=require('node:test'),assert=require('node:assert/strict'),fs=require('node:fs'),path=require('node:path'),vm=require('node:vm');
const assets=path.join(__dirname,'../app/src/main/assets'),lib=require('../app/src/main/assets/library.js');
const context={window:{}};vm.runInNewContext(fs.readFileSync(path.join(assets,'catalog.js'),'utf8'),context);
const catalog=context.window.GAME_CATALOG;
test('reported QH failure is fixed without editing the catalogue',()=>{
  for(const id of ['arcade-kof97','arcade-kof98']){
    const game=catalog.find(g=>g.id===id);assert(game);assert(!/qh/i.test(game.aliases));
    for(const q of ['QH','qh',' q h ','拳皇','KOF'])assert(lib.matches(game,q),id+': '+q);
  }
  assert(lib.matches(catalog.find(g=>g.id==='arcade-kof97'),'QH97'));
  assert(!lib.matches(catalog.find(g=>g.id==='arcade-kof98'),'QH97'));
});
test('Chinese titles work without any manually entered aliases',()=>{
  for(const [title,query] of [['超级玛丽','CJML'],['超级马里奥','CJMLA'],['魂斗罗','HDL'],['三国战纪','SGZJ'],['风云再起','FYZQ'],['塞尔达传说','SEDCS'],['恶魔城','EMC'],['宝可梦','BKM']]){
    assert(lib.matches({title},query),title+': '+query);
  }
});
test('imported and renamed titles use current metadata, not a stale cached index',()=>{
  const game={id:'user-fixture',title:'风云再起',aliases:'',imported:true};
  assert(lib.matches(game,'FYZQ'));game.title='拳皇2002';assert(lib.matches(game,'QH2002'));assert(!lib.matches(game,'FYZQ'));
});
test('traditional characters and common polyphonic initials are searchable',()=>{
  for(const [title,query] of [['拳皇傳說','QHCS'],['重裝機兵','CZJB'],['重装机兵','ZZJB'],['音樂世界','YYSJ'],['快乐世界','KLSJ'],['長空超少年','CKCSN']])assert(lib.matches({title},query),title+': '+query);
});
test('Chinese aliases get initials and existing English/version matching survives',()=>{
  const game={title:'其他名字',aliases:'Super Mario,超级马里奥',version:'特别版 2026'};
  for(const q of ['super mario','CJMLA','特别版','2026','其他'])assert(lib.matches(game,q),q);
  assert(!lib.matches(game,'拳皇'));assert(!lib.matches(game,'QH'));assert(lib.matches(game,''));
});
test('unknown characters and alias delimiters do not join unrelated initials',()=>{
  assert(!lib.matches({title:'拳😀皇'},'QH'));assert(!lib.matches({title:'拳',aliases:'皇'},'QH'));
  assert(lib.matches({title:'拳皇-97'},'QH97'));assert(!lib.matches({title:'拳皇'},'QHH'));
});
test('cache eviction preserves results for large imported libraries',()=>{
  for(let i=0;i<1200;i++)assert(lib.matches({title:'用户游戏'+i},'YHYX'+i));
  assert(lib.matches({title:'拳皇97'},'QH97'));
});
test('generated dictionary covers all Chinese title characters in the current catalogue',()=>{
  const groups=require('../app/src/main/assets/pinyin-initials-data.js');const chars=new Set(Object.values(groups).join(''));
  for(const game of catalog)for(const ch of game.title)if(/[\u3400-\u4dbf\u4e00-\u9fff]/.test(ch))assert(chars.has(ch),game.title+': '+ch);
});
test('new runtime files parse as ES5 and load before the library in Android HTML',()=>{
  const acorn=require('/Users/caodaxia/.codex/video-toolchain/renderers/node_modules/acorn');
  for(const name of ['pinyin-initials-data.js','pinyin-search.js','library.js'])acorn.parse(fs.readFileSync(path.join(assets,name),'utf8'),{ecmaVersion:5});
  const html=fs.readFileSync(path.join(assets,'index.html'),'utf8');
  assert(html.indexOf('pinyin-initials-data.js')<html.indexOf('pinyin-search.js'));assert(html.indexOf('pinyin-search.js')<html.indexOf('library.js'));
});
test('browser global scripts execute in HTML order without Node or network dependencies',()=>{
  const browser={};browser.window=browser;const ctx=vm.createContext(browser);
  const html=fs.readFileSync(path.join(assets,'index.html'),'utf8');
  const scripts=Array.from(html.matchAll(/<script src="([^"]+)"/g),m=>m[1].split('?')[0]);
  for(const name of scripts.filter(name=>['catalog.js','pinyin-initials-data.js','pinyin-search.js','library.js'].includes(name)))vm.runInContext(fs.readFileSync(path.join(assets,name),'utf8'),ctx,{filename:name});
  assert(browser.ArcadeLib);assert(browser.ArcadePinyin);
  const rows=browser.GAME_CATALOG.filter(g=>browser.ArcadeLib.matches(g,'QH'));
  assert(rows.some(g=>g.id==='arcade-kof97'));assert(rows.some(g=>g.id==='arcade-kof98'));
  assert(browser.ArcadeLib.matches({title:'用户导入的風雲再起'},'FYZQ'));
});
test('full initials cross Roman numerals, decimals and quotation marks',()=>{
  for(const [title,queries] of [
    ['吞食天地Ⅱ：赤壁之战',['TSTDCBZZ','TSTD2CBZZ','TSTDⅡCBZZ']],
    ['宝可梦 究极绿宝石5.5：失落之古遗',['BKMJJLBS55SLZGY','BKMJJLBS5.5SLZGY']],
    ['合金弹头 3 改版“6”',['HJDT3GB6']],
    ['吞食天地Ⅱ：诸葛孔明传',['TSTDZGKMC','TSTD2ZGKMC']],
    ['街头霸王Ⅱ：冠军版',['JTBWGJB','JTBW2GJB','街头霸王2冠军版']],
    ['超级街头霸王Ⅱ SFC',['CJJTBWSFC','CJJTBW2SFC']],
    ['超级街头霸王Ⅱ MD',['CJJTBWMD','CJJTBW2MD']]
  ])for(const q of queries)for(const value of [q,q.toLowerCase(),q.split('').join(' ')])assert(lib.matches({title},value),title+': '+value);
  assert(!lib.matches({title:'拳皇98'},'QH97'));
  assert(!lib.matches({title:'吞食天地Ⅱ'},'TSTD3'));
});
test('hall corrects the four old-pack aliases without mutating any game metadata',()=>{
  const expected={'v2-mslug2t':['mslug2t','2'],'v2-mslugdg':['mslugdg','1'],'v2-mslug2dg':['mslug2dg','2'],'v2-mslug5dg':['mslug5dg','5']};
  for(const [id,[driver,number]] of Object.entries(expected)){
    const game=catalog.find(g=>g.id===id),before=JSON.stringify(game);Object.freeze(game);
    assert(lib.matches(game,'合金弹头'+number));assert(lib.matches(game,driver));assert(lib.matches(game,'HJDT'+number));
    for(const q of ['合金弹头3','HJDT3','mslug3','mslug3 街机 合金弹头3'])assert(!lib.matches(game,q),id+': '+q);
    assert.equal(JSON.stringify(game),before);
    // Imported copies can have different IDs; ROM hash remains authoritative.
    const imported={...game,id:'user-imported',imported:true};assert(!lib.matches(imported,'合金弹头3'));assert(lib.matches(imported,'HJDT'+number));
    // Do not replace legitimate custom aliases or another ROM with a similar title.
    assert.equal(lib.searchAliases({...game,aliases:'我的别名'}),'我的别名');
    assert.equal(lib.searchAliases({...game,hash:'0'.repeat(64)}),game.aliases);
    assert(lib.matches({...game,aliases:game.aliases+',我的别名'},'我的别名'));
  }
  assert(lib.matches(catalog.find(g=>g.id==='arcade-mslug3'),'合金弹头3'));
});
