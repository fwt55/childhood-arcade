const assert = require('node:assert/strict');
const { test } = require('node:test');
const model = require('../app/src/main/assets/v2-model.js');

const game = (system, hash) => ({ system, hash: hash.repeat(64) });

test('controller modes follow the game platform, including older FC entries', () => {
  assert.equal(model.controllerMode(game(undefined, 'a')), 'fc');
  assert.equal(model.controllerMode(game('nes', 'b')), 'fc');
  for (const system of ['neogeo', 'cps1', 'cps2', 'konami', 'pgm', 'sega', 'irem']) {
    assert.equal(model.controllerMode(game(system, 'c')), 'arcade');
  }
  for (const system of ['gba', 'md', 'sfc']) {
    assert.equal(model.controllerMode(game(system, 'd')), 'console');
  }
  assert.equal(model.modeOutputs('fc').includes(8), false);
  assert.equal(model.modeOutputs('console').includes(11), true);
});

test('games share mappings per mode and per player, with a shared lobby menu', () => {
  const config = model.defaults();
  config.menu.confirm = 9;
  config.modes.fc = { 1: { bindings: { 1: 0 }, turbo: [{ trigger: 8, output: 1, hz: 10 }], pause: 10 } };
  config.modes.arcade = { 2: { bindings: { 3: 2, 2: 3 }, combos: [{ trigger: 14, outputs: [0, 1] }], pause: 20 } };
  config.modes.console = { 1: { bindings: { 10: 11, 11: 10 }, axes: { 16: 2, 18: 0 }, pause: 20 } };
  const restored = model.migrate(JSON.parse(JSON.stringify(config))).config;
  assert.deepEqual(restored, config);

  const fc = model.effective(restored, game('nes', 'a'), 1);
  assert.deepEqual(fc, model.effective(restored, game(undefined, 'b'), 1));
  assert.deepEqual(fc.turbo, [{ trigger: 8, output: 1, hz: 10 }]);
  assert.deepEqual(fc.menu, { confirm: 9, back: 1, pause: 10 });
  assert.deepEqual(model.effective(restored, game('nes', 'a'), 2).bindings, {});
  const arcade = model.effective(restored, game('cps1', 'c'), 2);
  assert.deepEqual(arcade, model.effective(restored, game('neogeo', 'd'), 2));
  assert.deepEqual(arcade.combos, [{ trigger: 14, outputs: [0, 1] }]);
  assert.deepEqual(model.effective(restored, game('cps1', 'c'), 1).bindings, {});
  const consoleMapping = model.effective(restored, game('gba', 'e'), 1);
  assert.deepEqual(consoleMapping, model.effective(restored, game('sfc', 'f'), 1));
  assert.deepEqual(model.axisTargets(consoleMapping, 2), [6, 7]);
  assert.equal(model.effective(restored, game('gba', 'e'), 2).menu.confirm, 9);

  const events = [];
  const router = new model.Router((...event) => events.push(event));
  router.input(2, 3, true, arcade);
  router.input(2, 3, false, arcade);
  assert.deepEqual(events, [[2, 2, true], [2, 2, false]]);
});

test('old mappings remain active until that player saves a mode, even when saving defaults', () => {
  const config = model.defaults();
  delete config.modes;
  const first = game('nes', 'a');
  const second = game('nes', 'b');
  config.global[1] = { bindings: { 3: 2 } };
  config.games[first.hash] = {
    1: { bindings: { 0: 1 }, menu: { confirm: 0, back: 1, pause: 9 } },
    2: { bindings: { 1: 0 } },
  };
  assert.equal(model.validConfig(config), config);
  const { config: migrated, recovered } = model.migrate(config);
  assert.deepEqual(recovered, []);
  assert.equal(model.effective(migrated, first, 1).menu.pause, 9);
  assert.deepEqual(model.effective(migrated, second, 1).bindings, { 3: 2 });

  migrated.modes.fc = { 1: { pause: 20 } };
  assert.deepEqual(model.effective(migrated, first, 1).bindings, {});
  assert.deepEqual(model.effective(migrated, second, 1).bindings, {});
  assert.deepEqual(model.effective(migrated, first, 2).bindings, { 1: 0 });
  assert.deepEqual(model.effective(migrated, game('sfc', 'c'), 1).bindings, { 3: 2 });
  assert.deepEqual(migrated.games, config.games);
});

test('backup validation rejects malformed modes and recovery keeps valid players', () => {
  const config = model.defaults();
  config.modes.arcade = { 1: { pause: 18 }, 2: { pause: 20 } };
  config.modes.unknown = { 1: { pause: 20 } };
  assert.throws(() => model.validConfig(config), /暂停键无效/);
  const result = model.migrate(config);
  assert.deepEqual(result.recovered, ['modes:arcade:1', 'modes:unknown']);
  assert.deepEqual(result.config.modes, { arcade: { 2: { pause: 20 } } });
});
