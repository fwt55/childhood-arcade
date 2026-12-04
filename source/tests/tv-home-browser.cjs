// Run with node tests/tv-home-browser.cjs from source/ with the game fixtures installed.
const assert = require('node:assert/strict');
const { spawn } = require('node:child_process');
const { existsSync } = require('node:fs');
const path = require('node:path');
const { once } = require('node:events');
const { chromium } = require('playwright');

async function main() {
  const assets = path.join(__dirname, '../app/src/main/assets');
  const server = spawn('python3', ['-u', '-m', 'http.server', '0', '--bind', '127.0.0.1', '--directory', assets],
    { stdio: ['ignore','pipe','ignore'] });
  let browser;
  try {
    const [message] = await once(server.stdout, 'data');
    const port = /port (\d+)/.exec(message.toString())[1];
    browser = await chromium.launch({ executablePath: process.env.CHROMIUM_PATH ||
      (existsSync('/usr/bin/chromium') ? '/usr/bin/chromium' : undefined) });
    const page = await browser.newPage({ viewport: {width:1280,height:720} });
    const errors = [];
    page.on('pageerror', error => errors.push(error.message));
    const home = page.locator('#tv-home');
    const press = key => page.keyboard.press(key);
    await page.goto('http://127.0.0.1:' + port + '/#keys=q-HDL');
    await home.getByRole('heading', {name:'搜索「HDL」'}).waitFor();
    assert.equal(await home.locator('.tv-caption').first().textContent(), '魂斗罗');
    await press('ArrowRight');
    await press('y');
    await home.getByText('已加入收藏').waitFor();
    await page.keyboard.down('Enter');
    await home.getByRole('dialog', {name:'魂斗罗'}).waitFor();
    await page.keyboard.up('Enter');
    await home.getByRole('button', {name:'选择版本'}).click();
    assert.ok(await home.locator('.tv-option').count() > 1);
    await press('Escape');
    await press('Escape');
    await press('Escape'); // Results → keyboard.
    await press('Escape'); // Keyboard → previous category.
    await home.getByRole('heading', {name:'全部游戏'}).waitFor();
    await press('ArrowRight');
    for (let i=0; i<6; i++) await press('ArrowRight');
    await home.locator('.tv-letter.on').waitFor();
    await press('ArrowDown');
    await home.locator('.tv-flash').waitFor();
    await press('Enter');
    await home.locator('.tv-card.on').waitFor();
    await press('v');
    await home.locator('.tv-stage.dense').waitFor();
    await home.locator('.tv-nav').filter({hasText:'我的收藏'}).click();
    assert.deepEqual(await home.locator('.tv-caption').allTextContents(), ['魂斗罗']);

    await home.getByRole('button', {name:'设置',exact:true}).click();
    await home.getByRole('button', {name:'手柄与系统设置'}).click();
    await page.locator('.v2-home').getByRole('button', {name:'手柄设置',exact:true}).click();
    await page.getByRole('button', {name:'进入通用设置'}).click();
    await page.getByRole('button', {name:'保存通用设置'}).waitFor();
    for (let i=0; i<3; i++) await press('Escape');

    await home.getByRole('button', {name:'设置',exact:true}).click();
    await home.getByRole('button', {name:'切换到经典首页'}).click();
    await page.getByRole('button', {name:'电视首页'}).click();
    await home.locator('.tv-card').first().waitFor();
    await page.setViewportSize({width:900,height:1000});
    await page.waitForFunction(() => {
      const box = document.querySelector('.tv-stage').getBoundingClientRect();
      return Math.abs(box.width - innerWidth) < 1 && Math.abs(box.width / box.height - 16/9) < 0.001;
    });
    // Import a minimal NES cartridge and exercise the normal home → detail → game path.
    const rom = Buffer.alloc(16 + 16384 + 8192);
    Buffer.from([0x4e, 0x45, 0x53, 0x1a, 1, 1]).copy(rom);
    Buffer.from([0x78, 0x4c, 0x01, 0x80]).copy(rom, 16);
    for (const offset of [0x3ffa, 0x3ffc, 0x3ffe]) rom.writeUInt16LE(0x8000, 16 + offset);
    await page.locator('#import-files').setInputFiles({name:'Detail Test.nes',mimeType:'application/octet-stream',buffer:rom});
    await page.waitForFunction(() => document.querySelector('.tv-pop').textContent.includes('已新增 1 个游戏'));
    await home.getByRole('button', {name:'搜索',exact:true}).click();
    await page.keyboard.type('DETAILTEST');
    await home.getByRole('button', {name:'Detail Test',exact:true}).click();
    const preview = page.getByRole('button', {name:'开始游戏：Detail Test'});
    await preview.waitFor();
    await page.waitForFunction(() => document.activeElement && document.activeElement.dataset.focus === 'preview:');
    assert.equal(await page.locator('header [data-action="search"], header [data-action="settings"]').count(), 0);
    await press('Enter');
    await page.waitForFunction(() => Arcade.getState().page === 'playing');
    await press('Escape');
    await page.getByRole('button', {name:'当前游戏按键设置'}).click();
    await page.getByRole('button', {name:'保存当前游戏设置'}).waitFor();
    await page.getByRole('button', {name:'返回暂停菜单',exact:true}).click();
    await page.getByRole('dialog', {name:'游戏已暂停'}).waitFor();
    assert.deepEqual(errors, []);
    console.log('TV home browser checks passed');
  } finally {
    server.kill();
    if (browser) await browser.close();
  }
}
main().catch(error => { console.error(error); process.exitCode = 1; });
