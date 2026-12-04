"""Resume a desktop test from a persistent core state, with per-input evidence."""
import hashlib
import json
import os
from pathlib import Path
import subprocess
import sys
import shutil
from datetime import datetime, timezone

ROOT = Path(__file__).resolve().parents[4]
PACK = ROOT / '新版本发布/04-游戏资源包v2.0'
CACHE = ROOT / '.cache/arcade-cores'
OUT = PACK / '测试证据/电脑复验-20261118'
GAMES = {
    'emerald': ('mgba-build/mgba_libretro.dylib', ROOT / '新版本发布/03-后续更新讨论/游戏版本资源调研/隔离调试/gba-test/emerald-manyou.gba'),
    'rocket': ('mgba-build/mgba_libretro.dylib', PACK / '待验证/pokemon-team-rocket-cn-candidate.gba'),
    'firered': ('mgba-build/mgba_libretro.dylib', PACK / '待验证/pokemon-firered-cn-candidate.gba'),
    'rumble': ('snes9x-plus/snes9x2005_plus_libretro.dylib', PACK / '待验证/contra3-rumble.sfc'),
    'raiden': ('snes9x-plus/snes9x2005_plus_libretro.dylib', PACK / '待验证/raiden-trad-sfc.sfc'),
    'hardcorps': ('picodrive/picodrive_libretro.dylib', PACK / '待验证/contra-hardcorps-infinite.md'),
    'plus': ('fceumm/fceumm_libretro.dylib', PACK / '待验证/smb-plus-v2.nes'),
    'dx': ('fceumm/fceumm_libretro.dylib', PACK / '待验证/smb-dx-4.6.nes'),
    'usa2': ('fceumm/fceumm_libretro.dylib', PACK / '待验证/mario-usa-minus2-v1.4.nes'),
    'red': ('fceumm/fceumm_libretro.dylib', PACK / '待验证/contra-revenge-red-falcon.nes'),
    'green': ('fceumm/fceumm_libretro.dylib', PACK / '待验证/contra-green-falcon-TEST.nes'),
    'gray': ('fceumm/fceumm_libretro.dylib', PACK / '待验证/battle-city-grayscale-domain-2-cn.nes'),
    'tank4': ('fceumm/fceumm_libretro.dylib', PACK / '待验证/battle-city-mario-4p.nes'),
}

def main():
    game, tag, *steps = sys.argv[1:]
    core, rom = GAMES[game]
    state = OUT / (game + '-checkpoint.state')
    battery = OUT / (game + '-checkpoint.srm')
    has_battery = game in ('emerald', 'firered', 'rocket')
    if steps and steps[0] == '--fresh':
        steps.pop(0)
        previous = []
    else:
        previous = ['load:' + str(state)] if state.exists() else []
        # mGBA's serialized CPU state does not contain its Flash save memory.
        # Keep the two together when the CLI starts a new emulator process.
        if has_battery and battery.exists():
            previous.insert(0, 'battery-load:' + str(battery))
    prefix = OUT / tag
    if (OUT / (tag + '.json')).exists():
        raise SystemExit('证据标签已存在，请用新标签，避免覆盖旧测试')
    resumed = {str(p): hashlib.sha256(p.read_bytes()).hexdigest()
               for p in (state, battery) if p.exists() and previous}
    persist = ['save:' + str(state)]
    if has_battery:
        persist.append('battery-save:' + str(battery))
    argv = [str(CACHE / 'desktop-libretro-qa'), str(CACHE / core), str(rom), str(prefix), *previous, *steps, *persist]
    env = dict(os.environ)
    if game == 'tank4':
        env['QA_FOUR_SCORE'] = '1'
    if core.startswith('fceumm/'):
        env.setdefault('fceumm_sndquality', 'High')
    result = subprocess.run(argv, capture_output=True, text=True, env=env)
    (OUT / (tag + '-run.log')).write_text(result.stdout + result.stderr)
    if result.returncode:
        print(result.stdout, result.stderr)
        raise SystemExit(result.returncode)
    rows = []
    for line in result.stdout.splitlines():
        if not line.startswith('{'): continue
        row = json.loads(line)
        if 'screenshot' not in row:
            rows.append(row)
            continue
        ppm = Path(row['screenshot'])
        png = ppm.with_suffix('.png')
        subprocess.run(['sips', '-s', 'format', 'png', str(ppm), '--out', str(png)], check=True, capture_output=True)
        row['screenshot'] = str(png)
        ppm.unlink()
        rows.append(row)
    artifacts = {}
    for p in (state, battery) if has_battery else (state,):
        if p.exists():
            snapshot = OUT / (tag + '-end' + p.suffix)
            shutil.copy2(p, snapshot)
            artifacts[str(snapshot)] = hashlib.sha256(snapshot.read_bytes()).hexdigest()
    report = {'game':game, 'capturedAt':datetime.now(timezone.utc).isoformat(), 'romSha256':hashlib.sha256(rom.read_bytes()).hexdigest(), 'coreSha256':hashlib.sha256((CACHE/core).read_bytes()).hexdigest(), 'resumedArtifacts':resumed, 'savedArtifacts':artifacts, 'steps': steps, 'results':rows, 'televisionTested':False, 'fourScoreConfigured': game == 'tank4', 'coreOptions': {'fceumm_sndquality':env.get('fceumm_sndquality')} if core.startswith('fceumm/') else {}}
    (OUT / (tag + '.json')).write_text(json.dumps(report, ensure_ascii=False, indent=2))
    for row in rows: print(json.dumps(row, ensure_ascii=False))

if __name__ == '__main__': main()
