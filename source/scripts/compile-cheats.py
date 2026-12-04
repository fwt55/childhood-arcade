"""Compile an offline, checksum-indexed subset of libretro-database; never match by display title.

Usage: python3 scripts/compile-cheats.py /path/to/pinned/libretro-database
The upstream checkout and revision are retained outside the APK; attribution ships with the data.
"""
import collections, hashlib, json, re, shutil, subprocess, sys
from pathlib import Path

root = Path(__file__).resolve().parents[1]
upstream = Path(sys.argv[1]).resolve()
out = root / 'app/src/main/assets/cheats'
out.mkdir(exist_ok=True)
for old in out.glob('*.json'):
    if re.fullmatch(r'(?:nes|gba|md|sfc)-[a-f0-9]{20}\.json',old.name):old.unlink()
systems = {'nes':'Nintendo - Nintendo Entertainment System', 'gba':'Nintendo - Game Boy Advance',
           'md':'Sega - Mega Drive - Genesis', 'sfc':'Nintendo - Super Nintendo Entertainment System'}
revision = (upstream/'REVISION').read_text().strip() if (upstream/'REVISION').is_file() else subprocess.check_output(['git','-C',str(upstream),'rev-parse','HEAD'], text=True).strip()
catalog = json.loads((root / 'release-catalog.json').read_text())
report = {'upstream':revision, 'platforms':{}, 'games':[]}
def write(path, value):
    path.write_text(json.dumps(value, ensure_ascii=False, separators=(',',':'))+'\n')

def codes(system, code):
    parts = re.split(r'\s*\+\s*', code.upper().strip())
    if system == 'gba':
        tokens = re.split(r'[+\s]+', code.upper().strip())
        if len(tokens)%2 or not tokens: return None
        if any(not re.fullmatch('[A-F0-9]{8}', tokens[i]) or not re.fullmatch('[A-F0-9]{4}(?:[A-F0-9]{4})?',tokens[i+1]) for i in range(0,len(tokens),2)): return None
        return [' '.join(tokens[i:i+2]) for i in range(0,len(tokens),2)]
    pattern = {'nes':r'(?:[APZLGITYEOXUKSVN]{6}|[APZLGITYEOXUKSVN]{8}|[A-F0-9]{4}(?:\?[A-F0-9]{2})?:[A-F0-9]{2})',
               'md':r'(?:[A-F0-9]{6}:[A-F0-9]{4}|[A-Z0-9]{4}-[A-Z0-9]{4})',
               'sfc':r'(?:[A-F0-9]{8}|[A-F0-9]{4}-[A-F0-9]{4})'}[system]
    return parts if parts and all(re.fullmatch(pattern, p) for p in parts) else None

def title(text):
    exact = {'Infinite Lives':'无限生命','Infinite lives':'无限生命','Infinite Health':'无限体力',
             'Infinite HP':'无限生命值','Infinite MP':'无限魔法值','Infinite PP':'无限技能点',
             'Infinite Time':'无限时间','Unlimited Time':'无限时间','Unlimited Lives':'无限生命',
             'Unlimited Energy':'无限能量','Unlimited Money':'无限金币','Infinite Money':'无限金币',
             'Invincibility':'无敌','Invincible':'无敌','Totally Invincible':'无敌',
             'Unlimited Health':'无限体力','Unlimited Super Bar':'无限能量槽','Invincibility (You Go Through Everything)':'无敌（可穿过物体）','Invincible Except To Pirahna Plants And Pits':'无敌（食人花和深坑除外）','Infinite Life P1':'1P 无限生命值','Infinite Life P2':'2P 无限生命值','Infinite Vitality':'无限体力','Infinite Energy':'无限能量','Invincibility (Disable Hit Detection)':'无敌（不受攻击判定）','Invincibility - Both Players (Blinking)':'双人无敌（闪烁）','God Mode':'无敌模式','Always Big':'保持大个子','Always Have Fireball':'保持火球能力',
             'Quick Level Gain':'快速升级','Max Money':'金币最大值','Infinite Continues':'无限续关'}
    if text in exact: return exact[text]
    m = re.fullmatch(r'(Infinite Lives|Infinite Health|Totally Invincible) (P[12])',text)
    return (m[2]+' '+exact[m[1]]) if m else text

for system, folder in systems.items():
    recipes, index = {}, {}
    for f in sorted((upstream/'cht'/folder).glob('*.cht')):
        name = re.sub(r' \((?:Game Genie|Action Replay|Pro Action Replay|Code Breaker|GameShark|Gameshark|Action Replay MAX)\)$','',f.stem,flags=re.I)
        fields = {}
        for line in f.read_text(errors='replace').splitlines():
            m = re.match(r'\s*cheat(\d+)_(\w+)\s*=\s*(.*?)\s*$',line)
            if m: fields.setdefault(int(m[1]),{})[m[2]] = m[3].strip('"')
        masters=[x for x in fields.values() if re.search(r'(must be on|master code|enable code)',x.get('desc',''),re.I)]
        # Alternative master codes and mixtures of device formats cannot safely be enabled together.
        # Prefer another source file for this exact version instead of guessing dependencies.
        if len(masters)>1:continue
        candidate={'schema':1,'system':system,'name':name,'entries':[],'sources':[f.relative_to(upstream).as_posix()]}
        required=codes(system,masters[0].get('code','')) if masters else []
        if masters and not required:continue
        for _, item in sorted(fields.items()):
            if item.get('handler','0') != '0': continue  # Direct-memory .cht is a different execution language.
            parts = codes(system,item.get('code',''))
            desc = item.get('desc','').strip()
            if not parts or not desc or len(parts)>64 or len(desc)>240: continue
            recipe=candidate
            if any(x['codes']==parts for x in recipe['entries']): continue
            key = hashlib.sha256(('|'.join(parts)).encode()).hexdigest()[:16]
            entry = {'id':key,'title':title(desc),'original':desc,'codes':parts}
            if re.search(r'(must be on|master code|enable code)',desc,re.I): entry['master']=True
            recipe['entries'].append(entry)
        if candidate['entries']:
            # One coherent code source per game version. Avoid mixing different GameShark/AR sets.
            priority=(f.stem!=name,len(candidate['entries'])>160,f.name)
            if name in recipes and system in ['nes','sfc'] and not masters and not any(x.get('master') for x in recipes[name]['entries']):
                seen={tuple(x['codes']) for x in recipes[name]['entries']}
                recipes[name]['entries'].extend(x for x in candidate['entries'] if tuple(x['codes']) not in seen)
                recipes[name]['sources'].extend(candidate['sources'])
            elif name not in recipes or priority<recipes[name]['_priority']:
                candidate['_priority']=priority;recipes[name]=candidate
    dat = (upstream/'metadat/no-intro'/(folder+'.dat')).read_text()
    for game in re.finditer(r'game \(\s*\n(.*?)\n\)',dat,re.S):
        block=game[1]
        for rom,sha in re.findall(r'rom \( name "([^"]+)"[^\n]*?sha1 ([A-Fa-f0-9]{40})',block):
            name = re.sub(r'\.(?:nes|unh|gba|md|bin|sfc|smc)$','',rom,flags=re.I)
            if name in recipes: index['sha1:'+sha.lower()] = name
    used = set(index.values())
    for name in used:
        recipe = recipes[name]
        recipe.pop('_priority',None)
        recipe['entries'].sort(key=lambda e:(not e.get('master',False), not bool(re.search(r'(无限|无敌|金币|体力|Infinite|Unlimited|Invincib|God Mode)',e['title'],re.I))))
        recipe['id'] = system+'-'+hashlib.sha256(name.encode()).hexdigest()[:20]
        write(out/(recipe['id']+'.json'),recipe)
    for key,name in list(index.items()):index[key]=recipes[name]['id']
    local = {}
    for g in catalog:
        if g.get('system','nes') != system: continue
        f=root/'app/src/main/assets'/g['path']
        if not f.is_file():continue
        data=f.read_bytes();keys=['sha1:'+hashlib.sha1(data).hexdigest()]
        if system=='nes' and data[:4]==b'NES\x1a' and not data[6]&4:
            keys.append('sha1:'+hashlib.sha1(data[16:]).hexdigest())
        if system=='sfc' and len(data)%1024==512:keys.append('sha1:'+hashlib.sha1(data[512:]).hexdigest())
        hit=next((index[k] for k in keys if k in index),None)
        if hit:index['sha256:'+g['hash']]=hit
        local[g['hash']]=hit
        report['games'].append({'id':g['id'],'title':g['title'],'system':system,'hash':g['hash'],'recipe':hit,'status':'checksum-matched-not-effect-verified' if hit else 'no-exact-match'})
    write(out/('index-'+system+'.json'),{'schema':1,'system':system,'revision':revision,'matches':index})
    report['platforms'][system]={'recipes':len(used),'fingerprints':len(index),'localFiles':len(local),'localMatches':sum(bool(x) for x in local.values())}

# A patched Contra is not identified as the unmodified US ROM. Only this separately tested
# pair of RAM codes is associated with the exact shipped SHA256, never with its title.
contra=next(g for g in catalog if g['id']=='contra')
custom={'schema':1,'system':'nes','id':'nes-hall-contra-30','name':'魂斗罗（大厅30命版）','sources':['cht/Nintendo - Nintendo Entertainment System/Contra (USA).cht'],
        'entries':[{'id':'contra-p1-lives','title':'1P 无限生命','original':'Infinite Lives P1','codes':['0032:09']},
                   {'id':'contra-p2-lives','title':'2P 无限生命','original':'Infinite Lives P2','codes':['0033:09']}]}
write(out/(custom['id']+'.json'),custom)
p=out/'index-nes.json';idx=json.loads(p.read_text());idx['matches']['sha256:'+contra['hash']]=custom['id'];write(p,idx)
report['platforms']['nes']['localMatches']+=1
report['platforms']['nes']['curatedRecipes']=1
for game in report['games']:
    if game['hash']==contra['hash']:game.update(recipe=custom['id'],status='exact-hash-curated-requires-effect-check')
shutil.copyfile(upstream/'LICENSE',out/'LICENSE-libretro-database.txt')
write(out/'provenance.json',{'project':'libretro/libretro-database','url':'https://github.com/libretro/libretro-database','revision':revision,'license':'CC-BY-SA-4.0','changes':'Core-handled format subset, exact-checksum index, selected Chinese labels, duplicate code removal; patched Contra RAM pair separately hash-bound. No ROMs included.'})
(out/'NOTICE.txt').write_text('金手指数据改编自 libretro/libretro-database 及其贡献者，CC BY-SA 4.0。\nhttps://github.com/libretro/libretro-database/tree/'+revision+'\n改动：筛选内核支持格式、去重、部分中文名称、建立精确校验索引；大厅魂斗罗30命版单独绑定。\n本目录数据及其改编遵循 CC BY-SA 4.0；完整许可见 LICENSE-libretro-database.txt。\n')
write(root.parent/'金手指开发/数据库覆盖核对.json',report)
print(json.dumps({'revision':revision,'platforms':report['platforms'],'assetBytes':sum(p.stat().st_size for p in out.glob('*'))},ensure_ascii=False))
