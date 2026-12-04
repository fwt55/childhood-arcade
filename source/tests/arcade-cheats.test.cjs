const test=require('node:test'),assert=require('node:assert/strict'),fs=require('node:fs'),path=require('node:path');
const assets=path.resolve(__dirname,'../app/src/main/assets'),M=require(assets+'/cheats-model.js');
test('arcade multi-choice selection encodes choices and rejects unrelated raw codes',()=>{
 const profile={schema:1,system:'arcade',entries:[{id:'weapon',title:'选择武器',options:[{label:'关闭'},{label:'小刀'},{label:'火箭炮'}]}]};
 M.recipe(profile,'cps1');assert.deepEqual(M.plan(profile,{weapon:2}),['A:weapon:2']);assert.deepEqual(M.plan(profile,{}),[]);
 assert.throws(()=>M.plan(profile,{weapon:3}));assert.throws(()=>M.plan(profile,{weapon:1.5}));assert.throws(()=>M.validate('arcade',['0:FFB2E1:64']));
});
test('all compiled native tables have disabled defaults, executable tuples and distinct driver IDs',()=>{
 const folder=assets+'/cheats/arcade-native';let count=0;
 for(const file of fs.readdirSync(folder).filter(x=>x.endsWith('.json')&&x!=='provenance.json')){
  const profile=JSON.parse(fs.readFileSync(folder+'/'+file));M.recipe(profile,'arcade');assert.equal(profile.id,file.slice(0,-5));
  for(const row of profile.entries){assert.equal(row.options[0].writes.length,0);for(const option of row.options)for(const [cpu,address,value] of option.writes){assert(cpu>=0&&cpu<=7);assert(address>0&&address<=0xffffffff);assert(value>=0&&value<=255);}}
  const ini=fs.readFileSync(folder+'/'+file.replace('.json','.ini'),'utf8');assert(!/^include /m.test(ini));assert(!/^default [1-9]/m.test(ini));count++;
 }
 assert(count>3000);
});
