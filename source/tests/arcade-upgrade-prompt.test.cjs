const fs=require('fs'),path=require('path'),vm=require('vm'),test=require('node:test'),assert=require('node:assert/strict');
const root=path.resolve(__dirname,'..'),source=fs.readFileSync(path.join(root,'app/src/main/assets/app.js'),'utf8');
const snippet=source.slice(source.indexOf('function showArcadeUpgradeIfNeeded('),source.indexOf('function startGame('));
const start=source.slice(source.indexOf('function startGame('),source.indexOf('\nfunction ',source.indexOf('function startGame(')+10));
const Lib=require(path.join(root,'app/src/main/assets/library.js'));
const manifest=JSON.parse(fs.readFileSync(path.resolve(root,'../../12-游戏资源包3.0/交付/纯新增街机联调候选-36款/manifest.json')));
function setup(native){const events=[],state={page:'detail',current:null,prefs:{recent:[]}},scope={ArcadeLib:Lib,native,state,Promise,
 dialog:(title,body,buttons)=>events.push({title,body,buttons}),render:key=>events.push({render:key}),
 hall:{action:(name,arg)=>events.push({action:name,arg})},clearLaunchWatch:()=>{throw Error('launch side effect before guard');}};
 vm.createContext(scope);vm.runInContext(snippet+'\n'+start,scope);return {scope,events,state};}
test('old bridge gets upgrade dialog for all nine arcade games before touching engine or progress',async()=>{
 const x=setup({});let count=0;
 for(const g of manifest.games.filter(g=>g.system==='pgm')){x.state.current=g;await x.scope.startGame();const e=x.events.pop();assert.equal(e.title,'需要更新游戏大厅');assert.match(e.body,/新内核/);assert.match(e.body,/v2\.3/);assert.match(e.body,/其他游戏可继续使用/);assert.equal(x.state.page,'detail');assert.equal(x.state.prefs.recent.length,0);count++;}
 assert.equal(count,9);
});
test('other 27 games stay playable without the new arcade capability',()=>{const x=setup({});let count=0;for(const g of manifest.games.filter(g=>g.system!=='pgm')){assert.equal(x.scope.showArcadeUpgradeIfNeeded(g),false);count++;}assert.equal(count,27);assert.equal(x.events.length,0);});
test('existing 32 arcade versions are not mistaken for new-core games',()=>{const x=setup({}),catalog=JSON.parse(fs.readFileSync(path.join(root,'release-catalog.json')));let count=0;for(const g of catalog.filter(g=>Lib.isArcade(g))){assert.equal(x.scope.showArcadeUpgradeIfNeeded(g),false,g.id);count++;}assert.equal(count,32);assert.equal(x.events.length,0);});
test('previously imported reviewed ROMs still get the warning if old metadata lacks the capability field',()=>{const x=setup({}),g={...manifest.games.find(g=>g.system==='pgm')};delete g.nativeEngineId;delete g.requiredArcadeCapability;assert.equal(x.scope.showArcadeUpgradeIfNeeded(g),true);});
test('available capability does not ask a version question or show a core selector',()=>{const x=setup({supportsArcadeCapability:key=>key==='fbneo-modern-v1'});for(const g of manifest.games)assert.equal(x.scope.showArcadeUpgradeIfNeeded(g),false);assert.equal(x.events.length,0);});
test('capability failure is recoverable and the update action opens the existing update page',()=>{const x=setup({supportsArcadeCapability:()=>{throw Error('bridge unavailable')}});assert.equal(x.scope.showArcadeUpgradeIfNeeded(manifest.games.find(g=>g.system==='pgm')),true);const e=x.events[0];assert.equal(e.buttons[0].text,'查看大厅更新');e.buttons[0].fn();assert.equal(x.state.page,'settings');assert.equal(x.events[1].action,'v2-go');assert.equal(x.events[1].arg,'updates');});
