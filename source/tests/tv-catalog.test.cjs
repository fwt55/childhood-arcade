const { test } = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const vm = require('node:vm');
const assets = path.join(__dirname, '../app/src/main/assets');
const window = {};
for (const file of ['tv-initials.js', 'tv-catalog.js']) {
  vm.runInNewContext(fs.readFileSync(path.join(assets,file),'utf8'), { window, ArcadeLib: require(path.join(assets,'library.js')) });
}
const game = (title, aliases='', system='nes') => ({title,aliases,system,genre:'动作',players:'单人游戏'});
test('TV catalog groups identical names across platforms and indexes Chinese, Latin and Roman numerals', () => {
  const families = window.TVCatalog.families([game('魂斗罗'),game('魂斗罗','','sfc'),game('恐龙快打'),game('勇者Ⅱ'),game('Rock III'),game('㐀','QZ'),game('1942')]);
  const find = name => families.find(f => f.name === name);
  assert.equal(find('魂斗罗').versions.length,2);
  assert.deepEqual([...find('魂斗罗').platforms],['FC','SFC']);
  assert.equal(find('魂斗罗').key,'HDL');
  assert.equal(find('恐龙快打').key,'KLKD');
  assert.equal(find('勇者Ⅱ').key,'YZ2');
  assert.equal(find('Rock III').key,'ROCK3');
  assert.equal(find('㐀').key,'QZ');
  assert.equal(families.at(-1).letter,'#');
});
test('TV search ranks the title prefix, then title substring, then aliases from any version', () => {
  const families=window.TVCatalog.families([game('ABC'),game('XABC'),game('OTHER'),game('OTHER','ABC')]);
  assert.deepEqual(Array.from(window.TVCatalog.search(families,'AB'),f=>f.name),['ABC','XABC','OTHER']);
});
