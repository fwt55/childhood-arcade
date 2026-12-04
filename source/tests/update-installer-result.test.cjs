const test=require('node:test'),assert=require('node:assert/strict'),fs=require('fs'),path=require('path'),vm=require('vm');
const source=fs.readFileSync(path.join(__dirname,'../app/src/main/assets/v2-services.js'),'utf8');
function fixture(status,backup){
 const sandbox={document:{getElementById:()=>null},console,setTimeout,clearTimeout};vm.createContext(sandbox);vm.runInContext(source,sandbox);
 let completes=0,toasts=[];const store={get:async key=>key==='auto-backup'?backup:{saved:1}};
 const service=sandbox.createHallServices({store,native:{appUpdateStatus:()=>JSON.stringify(status),completeAppUpdate:()=>completes++,verifyImportedResources:()=> 'null'},toast:x=>toasts.push(x)});
 return {service,completed:()=>completes,toasts};
}
test('failed installer return preserves explicit system reason and does not claim user cancellation',async()=>{
 const f=fixture({phase:'failed',error:'系统没有可接收安装包的安装器；备份已保留'});await f.service.resumed();assert.match(f.service.operation().label,/系统没有可接收/);assert.equal(f.completed(),0);
 const old=fixture({phase:'cancelled'});await old.service.resumed();assert.doesNotMatch(old.service.operation().label,/已取消/);assert.match(old.service.operation().label,/重试已下载/);
});
test('installation is completed only after backup and original data checks',async()=>{
 const missing=fixture({phase:'installed'});await missing.service.resumed();assert.equal(missing.completed(),0);assert.match(missing.service.operation().label,/未找到自动备份/);
 const good=fixture({phase:'installed'},{entries:[{key:'prefs',value:{saved:1}}]});await good.service.resumed();assert.equal(good.completed(),1);
 const changed=fixture({phase:'installed'},{entries:[{key:'prefs',value:{saved:2}}]});await changed.service.resumed();assert.equal(changed.completed(),0);assert.match(changed.service.operation().label,/数据需要检查/);
});
