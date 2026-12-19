// Exhaustive read-only search audit. Expected queries are independent phrase
// transliterations, stored alongside the evidence; application files are not edited.
const fs=require('node:fs'),path=require('node:path'),vm=require('node:vm');
const acorn=require('/Users/caodaxia/.codex/video-toolchain/renderers/node_modules/acorn');
const root=path.resolve(__dirname,'..'),assets=path.join(root,'app/src/main/assets');
const out=path.resolve(process.env.ARCADE_SEARCH_AUDIT_OUTPUT||path.resolve(root,'../电脑测试证据/搜索逐款核验'));
fs.mkdirSync(out,{recursive:true});
const oracle=JSON.parse(fs.readFileSync(path.resolve(root,'../电脑测试证据/搜索逐款核验/independent-queries.json'),'utf8'));
const lib=require('../app/src/main/assets/library.js');
const ctx={window:{}};vm.runInNewContext(fs.readFileSync(path.join(assets,'catalog.js'),'utf8'),ctx);
const games=ctx.window.GAME_CATALOG;
const old=require('../../../10-v2.2-游戏库管理/工程/app/src/main/assets/library.js');
// Execute the actual search filtering, family grouping, and sort functions from app.js.
const app=fs.readFileSync(path.join(assets,'app.js'),'utf8');
const functions=[];
function visit(node){if(!node||typeof node!=='object')return;if(node.type==='FunctionDeclaration'&&['familyId','uniqueGames','visibleGames'].includes(node.id.name))functions.push(node);for(const value of Object.values(node)){if(Array.isArray(value))value.forEach(visit);else if(value&&typeof value==='object')visit(value);}}
visit(acorn.parse(app,{ecmaVersion:2020}));
if(functions.length!==3)throw Error('Search integration functions were not found');
const ui={games,ArcadeLib:lib,state:{page:'search',tab:'全部',query:'',players:'全部',genre:'全部',prefs:{homeOrder:[]}}};
vm.createContext(ui);vm.runInContext(functions.map(n=>app.slice(n.start,n.end)).join('\n'),ui);
const cases=[],rows=[];
function search(game,kind,query,optional=false){
  const actual=games.filter(g=>lib.matches(g,query));ui.state.query=query;
  const grouped=ui.visibleGames();const family=game.group||game.id;
  const pass=actual.some(g=>g.id===game.id)&&grouped.some(g=>(g.group||g.id)===family);
  const result={id:game.id,title:game.title,kind,query,optional,pass,
    priorVersionFound:old.matches(game,query),matchedVersions:actual.map(g=>g.id),
    displayedFamilies:grouped.map(g=>({id:g.group||g.id,representative:g.id,title:g.title}))};
  cases.push(result);return result;
}
for(const expected of oracle.rows){
  const game=games.find(g=>g.id===expected.id);
  if(!game||game.title!==expected.title)throw Error('Oracle differs from current catalogue: '+expected.id);
  const tests=[search(game,'完整名称',game.title),search(game,'完整首字母',expected.initials),
    search(game,'小写首字母',expected.initials.toLowerCase()),search(game,'空格首字母',expected.initials.split('').join(' ')),
    search(game,'主体首字母',expected.baseInitials)];
  for(const token of expected.numericTokens)tests.push(search(game,'名称数字',token));
  for(const alias of String(lib.searchAliases?lib.searchAliases(game):game.aliases||'').split(/[,，;；|]/).map(s=>s.trim()).filter(Boolean))tests.push(search(game,'大厅有效别名',alias));
  if(expected.romanArabicInitials!==expected.initials)tests.push(search(game,'罗马数字替代',expected.romanArabicInitials,true));
  const failures=tests.filter(t=>!t.pass&&!t.optional),optional=tests.filter(t=>!t.pass&&t.optional);
  rows.push({id:game.id,title:game.title,system:game.system||'nes',family:game.group||game.id,
    initials:expected.initials,baseInitials:expected.baseInitials,
    checks:tests.length,requiredPassed:failures.length===0,failures:failures.map(t=>({kind:t.kind,query:t.query})),
    optionalFailures:optional.map(t=>({kind:t.kind,query:t.query}))});
}
const failures=cases.filter(c=>!c.pass&&!c.optional),affected=rows.filter(r=>!r.requiredPassed);
const regressions=cases.filter(c=>!c.optional&&c.priorVersionFound&&!c.pass);
// Independently flag the known copied-number aliases rather than accepting every match.
const titleQuery='合金弹头3',metalSlugHits=games.filter(g=>lib.matches(g,titleQuery));
const copiedNumberAliases=metalSlugHits.filter(g=>/^合金弹头\s*[125](?:\D|$)/.test(g.title)).map(g=>({id:g.id,title:g.title,aliases:g.aliases,query:titleQuery}));
const summary={scope:'all 226 catalogue versions; real matching/filter/group/sort functions; no rendering/television claim',
  versions:games.length,families:new Set(games.map(g=>g.group||g.id)).size,totalCases:cases.length,
  requiredCases:cases.filter(c=>!c.optional).length,requiredPassed:cases.filter(c=>!c.optional&&c.pass).length,
  requiredFailed:failures.length,versionsAllRequiredPassed:rows.length-affected.length,versionsWithFailures:affected.length,
  fullNamePassed:cases.filter(c=>c.kind==='完整名称'&&c.pass).length,
  baseInitialsPassed:cases.filter(c=>c.kind==='主体首字母'&&c.pass).length,
  fullInitialsPassed:cases.filter(c=>c.kind==='完整首字母'&&c.pass).length,
  oldSearchRegressions:regressions.length,optionalRomanFailures:cases.filter(c=>c.optional&&!c.pass).length,
  affected,copiedNumberAliases,intentionalAliasCorrections:games.filter(g=>lib.searchAliases&&lib.searchAliases(g)!==g.aliases).map(g=>({id:g.id,storedAliases:g.aliases,effectiveAliases:lib.searchAliases(g)})),renderedUIVerified:false,androidVerified:false,auditModifiesProductionFiles:false};
fs.writeFileSync(path.join(out,'all-results.json'),JSON.stringify({summary,rows,cases},null,2));
const escape=v=>'"'+String(v).replace(/"/g,'""')+'"';
const fields=['序号','游戏版本ID','名称','平台','完整首字母','主体首字母','检查次数','必测结果','失败查询','罗马数字替代缺口'];
const csv=[fields.map(escape).join(',')].concat(rows.map((r,i)=>[i+1,r.id,r.title,r.system,r.initials,r.baseInitials,r.checks,r.requiredPassed?'通过':'发现问题',r.failures.map(x=>x.kind+': '+x.query).join('；'),r.optionalFailures.map(x=>x.query).join('；')].map(escape).join(','))).join('\r\n');
fs.writeFileSync(path.join(out,'226版本搜索逐项检查.csv'),'\ufeff'+csv+'\r\n');
fs.writeFileSync(path.join(out,'summary.json'),JSON.stringify(summary,null,2));
console.log(JSON.stringify(summary,null,2));
