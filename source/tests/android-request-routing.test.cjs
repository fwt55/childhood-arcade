const test=require('node:test'),assert=require('node:assert/strict'),fs=require('node:fs'),path=require('node:path');
test('USB access callbacks have their own request codes and cannot trigger legacy backup or picker callbacks',()=>{
 const dir=path.join(__dirname,'../app/src/main/java/org/childhood/arcade'),used=new Map();
 for(const owner of ['MainActivity','LegacyPackPicker','LegacyBackupExporter','LegacyBackupPicker','UsbPackageBrowser']){
  const text=fs.readFileSync(path.join(dir,owner+'.java'),'utf8');
  let count=0;
  for(const declaration of text.matchAll(/static final int ([^;]+);/g)){
   for(const entry of declaration[1].matchAll(/(\w+)\s*=\s*(\d+)/g)){
    const code=Number(entry[2]),name=owner+'.'+entry[1];
    assert(!used.has(code),name+' collides with '+used.get(code));
    used.set(code,name);count++;
   }
  }
  assert(count>0,'No request codes checked in '+owner);
 }
 const updates=fs.readFileSync(path.join(dir,'HallUpdates.java'),'utf8');
 for(const call of updates.matchAll(/startActivityForResult\([^;]+?,\s*(\d+)\)/g))assert(!used.has(Number(call[1])),'Update installation callback collision');
});
