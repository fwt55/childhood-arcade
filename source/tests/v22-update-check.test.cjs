const {test}=require('node:test'),assert=require('node:assert/strict'),vm=require('node:vm'),fs=require('node:fs');
test('manual update check polls an asynchronous bridge without stalling timers',async()=>{
 let polls=0,begun=0,events=0;let context={Promise,JSON,Date,Error,setTimeout,clearTimeout,setInterval,clearInterval,document:{getElementById:()=>null},XMLHttpRequest:function(){this.open=()=>{};this.send=()=>{this.status=200;this.responseText=JSON.stringify({app:'https://example.test/release.json'});setTimeout(()=>this.onload(),0);};}};
 vm.createContext(context);vm.runInContext(fs.readFileSync(__dirname+'/../app/src/main/assets/v2-services.js','utf8'),context);
 const svc=context.createHallServices({native:{beginUpdateCheck:()=>{begun++;return '{"ticket":"one"}';},pollUpdateCheck:()=>++polls<4?'{"pending":true}':'{"result":{"schema":1,"kind":"app","version":"2.2.0"}}',cancelUpdateCheck:()=>{}},store:{},games:()=>[]});
 const timer=setInterval(()=>events++,10);const value=await svc.check('app');clearInterval(timer);assert.equal(value.version,'2.2.0');assert.equal(begun,1);assert(events>=20,'UI timers stalled');
});
