// Persistent desktop gameplay evidence. Reconnects to a dedicated local Chrome.
const fs = require('node:fs');
const path = require('node:path');
const puppeteer = require('/Users/caodaxia/.codex/video-toolchain/renderers/node_modules/puppeteer-core');
const output = path.resolve(__dirname, '../../测试证据/电脑复验-20261118');
fs.mkdirSync(output, { recursive: true });
async function connect(suffix) {
  const browser = await puppeteer.connect({ browserURL: 'http://127.0.0.1:19227', defaultViewport: null });
  const url = 'http://127.0.0.1:18761' + suffix;
  let page = (await browser.pages()).find(p => p.url() === url);
  if (!page) { page = await browser.newPage(); await page.goto(url); }
  await page.bringToFront();
  await page.waitForFunction(() => window.ArcadePlayer && ArcadePlayer.stats().ready, { timeout: 120000 });
  await page.click('canvas', { position: { x: 30, y: 30 } });
  await page.evaluate(async () => { const audio = ArcadePlayer.audio?.(); if (audio?.state === 'suspended') await audio.resume(); });
  return { browser, page };
}
async function capture(page, tag) {
  // Force Chromium to finish presenting an occluded WebGL canvas before sampling.
  await page.screenshot({ path: path.join(output, tag + '-page.png') });
  const result = await page.evaluate(() => {
    const runningStats = ArcadePlayer.stats();
    const canvas = document.getElementById('game');
    if (!canvas.width || !canvas.height || canvas.width > 4096 || canvas.height > 4096) throw new Error('Invalid test canvas dimensions: ' + canvas.width + 'x' + canvas.height);
    ArcadePlayer.pause();
    return { stats: ArcadePlayer.stats(), runningStats, canvas: [canvas.width, canvas.height], image: ArcadePlayer.image(), state: Array.from(ArcadePlayer.snapshot()), battery: Array.from(ArcadePlayer.battery?.() || []) };
  });
  fs.writeFileSync(path.join(output, tag + '.png'), Buffer.from(result.image.split(',')[1], 'base64'));
  fs.writeFileSync(path.join(output, tag + '.state'), Buffer.from(result.state));
  if (result.battery.length) fs.writeFileSync(path.join(output, tag + '.srm'), Buffer.from(result.battery));
  delete result.image; delete result.state; delete result.battery;
  result.url = page.url(); result.capturedAt = new Date().toISOString();
  fs.writeFileSync(path.join(output, tag + '.json'), JSON.stringify(result, null, 2));
  return result;
}
async function step(page, spec) {
  const [keys, hold, after] = spec.split(':');
  const tokens = keys === '-' ? [] : keys.split(',');
  const parse = k => k.includes('.') ? k.split('.').map(Number) : [0, Number(k)];
  const parsed = tokens.filter(k => !k.startsWith('~')).map(parse);
  const pulsed = tokens.filter(k => k.startsWith('~')).map(k => parse(k.slice(1)));
  await page.evaluate(list => { ArcadePlayer.resume(); for (const [p,k] of list) ArcadePlayer.input(p,k,true); }, parsed);
  const end = Date.now() + Number(hold || 100);
  if (pulsed.length) {
    while (Date.now() < end) {
      await page.evaluate(list => { for (const [p,k] of list) ArcadePlayer.input(p,k,true); }, pulsed);
      await new Promise(r => setTimeout(r, 75));
      await page.evaluate(list => { for (const [p,k] of list) ArcadePlayer.input(p,k,false); }, pulsed);
      await new Promise(r => setTimeout(r, 75));
    }
  } else await new Promise(r => setTimeout(r, Number(hold || 100)));
  await page.evaluate(list => { for (const [p,k] of list) ArcadePlayer.input(p,k,false); }, [...parsed, ...pulsed]);
  await new Promise(r => setTimeout(r, Number(after || 0)));
}
module.exports = { connect, capture, step, output };
if (require.main === module) (async () => {
  const [suffix, tag, ...steps] = process.argv.slice(2);
  if (!suffix || !tag || /[\\/]/.test(tag)) throw new Error('需要测试页与不含路径的唯一证据标签');
  if (fs.readdirSync(output).some(name => name.startsWith(tag + '-') && name.endsWith('.json'))) throw new Error('证据标签已存在，拒绝覆盖：' + tag);
  const lock = path.join(output, '.web-test.lock');
  try { fs.writeFileSync(lock, String(process.pid), {flag:'wx'}); } catch (error) {
    if (error.code !== 'EEXIST') throw error;
    const prior = Number(fs.readFileSync(lock, 'utf8'));
    let alive = true; try { process.kill(prior, 0); } catch (e) { if (e.code === 'ESRCH') alive = false; }
    if (alive) throw new Error('已有浏览器测试运行，避免抢焦点停帧：' + prior);
    fs.unlinkSync(lock); fs.writeFileSync(lock, String(process.pid), {flag:'wx'});
  }
  process.on('exit', () => { try { if (fs.readFileSync(lock,'utf8') === String(process.pid)) fs.unlinkSync(lock); } catch {} });
  const { page } = await connect(suffix);
  if (steps[0]?.startsWith('@')) {
    const state = fs.readFileSync(path.join(output, steps.shift().slice(1) + '.state'));
    await page.evaluate(async bytes => { ArcadePlayer.pause(); await ArcadePlayer.restore(new Uint8Array(bytes)); }, [...state]);
  }
  if (!steps.length) steps.push('-:1:0');
  for (let i=0; i<steps.length; i++) {
    const before = await page.evaluate(() => ArcadePlayer.stats());
    await step(page, steps[i]);
    const label = tag + '-' + String(i).padStart(2, '0');
    const result = await capture(page, label);
    result.action = steps[i];
    result.framesBefore = before.frames;
    result.actualFrames = result.stats.frames - before.frames;
    fs.writeFileSync(path.join(output, label + '.json'), JSON.stringify(result, null, 2));
    if (result.actualFrames <= 0) throw new Error('本步未推进模拟帧，已保存现场，不能记为有效游玩：' + label);
    result.inputStep = steps[i];
    result.stateSha256 = require('node:crypto').createHash('sha256').update(fs.readFileSync(path.join(output, label + '.state'))).digest('hex');
    fs.writeFileSync(path.join(output, label + '.json'), JSON.stringify(result, null, 2));
    console.log(JSON.stringify({ tag: label, frames: result.stats.frames, fatal: result.stats.fatal, audio: result.stats.audio, screenshot: path.join(output, label + '.png') }));
  }
})().then(() => process.exit(0), e => { console.error(e); process.exit(1); });
