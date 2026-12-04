const test=require('node:test'),assert=require('node:assert/strict'),lib=require('../app/src/main/assets/library.js');
const hash='b'.repeat(64),engine='picodrive-ejs-123456abcdef';
function record(){const bytes=Buffer.from([0,255,12,0,79]);return {schema:1,format:'md-sram-base64',hash,engine,bytes:bytes.length,sha256:lib.sha256(bytes),data:bytes.toString('base64')}}
test('MD battery survives validated backup and cannot be relabelled as GBA',()=>{
 const value=record(),backup={schema:1,app:'childhood-arcade',entries:[{key:'battery:'+hash,value}]};
 assert.deepEqual([...lib.validateBattery(value,hash,engine)],[0,255,12,0,79]);
 assert.equal(lib.validateBackup(JSON.parse(JSON.stringify(backup))).entries[0].value.data,value.data);
 for(const changed of [{format:'gba-sram-base64'},{engine:'mgba-ejs-123456abcdef'},{sha256:'0'.repeat(64)},{bytes:1048577}])assert.throws(()=>lib.validateBattery({...value,...changed},hash));
 assert.throws(()=>lib.validateBattery(value,'a'.repeat(64),engine));
 assert.throws(()=>lib.validateBattery(value,hash,'picodrive-native-123456abcdef'));
});
