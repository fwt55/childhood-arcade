"""Compile FBNeo native cheat tables for the current arcade adapters, without guessing clone aliases."""
from pathlib import Path
import hashlib,json,re,shutil,sys,zipfile
root=Path(__file__).resolve().parents[1]
source=Path(sys.argv[1]).resolve()
folder=source/'cheats'
out=root/'app/src/main/assets/cheats/arcade-native';out.mkdir(exist_ok=True)
def encode(path,value):path.write_text(json.dumps(value,ensure_ascii=False,separators=(',',':'))+'\n')
def title(text):
    replacements={'Infinite Time':'无限时间','Infinite Credits':'无限投币','Infinite Lives':'无限生命','Infinite Energy':'无限体力','Infinite Health':'无限体力','Invincibility':'无敌','Infinite Ammo':'无限弹药','Infinite Bombs':'无限炸弹','Select Character':'选择角色','Select Starting Stage':'选择起始关卡','Select Starting Episode':'选择起始关卡','Select Weapon':'选择武器','Infinite Boss Time':'无限BOSS时间','Infinite Character Select Time':'无限选人时间'}
    for old,new in replacements.items():
        if text.startswith(old):return new+text[len(old):].replace('PL1','1P').replace('PL2','2P').replace('PL3','3P').replace('PL4','4P')
    return text
def parse(driver,stack=()):
    if driver in stack or len(stack)>8:raise ValueError('include cycle')
    text=(folder/(driver+'.ini')).read_text(errors='strict').replace('\ufeff','')
    entries=[];row=None
    def finish():
        if row and row['options']:
            row['options'].sort(key=lambda v:v['index'])
            if row['options'][0]['index']!=0 or row['options'][0]['writes']:raise ValueError('missing safe disabled choice')
            if any(v['index']!=i for i,v in enumerate(row['options'])):raise ValueError('noncontiguous choices')
            if len(row['options'])>1:
                row['id']=hashlib.sha256((row['original']+json.dumps(row['options'])).encode()).hexdigest()[:16]
                entries.append(dict(row))
    for line in text.splitlines():
        line=line.strip()
        if not line or line.startswith(('//','#',';')):continue
        match=re.fullmatch(r'include\s+"([a-zA-Z0-9_-]+)(?:\.ini)?"',line)
        if match:finish();row=None;entries.extend(parse(match[1],stack+(driver,)));continue
        match=re.fullmatch(r'cheat\s+"(.*)"',line)
        if match:finish();name=match[1].strip();row={'title':title(name),'original':name,'options':[]} if name else None;continue
        if re.fullmatch(r'default\s+\d+',line):continue  # Every app session starts disabled.
        match=re.fullmatch(r'(\d+)\s+"([^"]*)"\s*(.*)',line)
        if not match or row is None:
            if row is None and match:continue
            raise ValueError('unknown line: '+line[:120])
        values=match[3].strip()
        if values and not values.startswith(','):raise ValueError('invalid tuple')
        nums=[int(x.strip(),0) for x in values[1:].split(',')] if values else []
        if len(nums)%3:raise ValueError('incomplete tuple')
        writes=[]
        for i in range(0,len(nums),3):
            cpu,address,value=nums[i:i+3]
            if not 0<=cpu<8 or not 0<address<=0xffffffff or not 0<=value<=255:raise ValueError('unsupported CPU/write width')
            writes.append([cpu,address,value])
        if len(writes)>1024:raise ValueError('too many writes')
        label={'Disabled':'关闭','Enabled':'开启'}.get(match[2],match[2])
        row['options'].append({'index':int(match[1]),'label':label,'writes':writes})
    finish()
    seen=set();result=[]
    for row in entries:
        if row['id'] not in seen:seen.add(row['id']);result.append(row)
    return result
success={};failures=[]
for file in sorted(folder.glob('*.ini')):
    if not re.fullmatch('[a-z0-9_-]{1,60}',file.stem):continue
    try:
        entries=parse(file.stem)
        if not entries:continue
        profile={'schema':1,'system':'arcade','adapter':'fba-cpu-v1','id':file.stem,'name':file.stem,'entries':entries}
        encode(out/(file.stem+'.json'),profile)
        # Only store source tables proven to have safe disabled options and bounded writes.
        native=[]
        for row in entries:
            native.extend(['cheat '+json.dumps(row['original'].replace('"',"'"),ensure_ascii=False),'default 0'])
            for choice in row['options']:
                label={'关闭':'Disabled','开启':'Enabled'}.get(choice['label'],choice['label'])
                values=''.join(', %d, 0x%X, 0x%02X'%tuple(w) for w in choice['writes'])
                native.append(str(choice['index'])+' '+json.dumps(label,ensure_ascii=False)+values)
            native.append('')
        (out/(file.stem+'.ini')).write_text('\n'.join(native)+'\n')
        success[file.stem]=len(entries)
    except Exception as e:failures.append({'driver':file.stem,'reason':str(e)})
catalog=json.loads((root/'release-catalog.json').read_text());inventory=[]
for game in catalog:
    if game.get('system','nes') in ['nes','gba','md','sfc']:continue
    driver=game.get('driver',Path(game['path']).stem)
    inventory.append({'id':game['id'],'driver':driver,'hash':game['hash'],'entries':success.get(driver,0),'hasExactNativeTable':driver in success})
report={'source':'https://github.com/finalburnneo/FBNeo-cheats','compiledDrivers':len(success),'failedProfiles':failures,'catalog':inventory,'note':'No original-to-hack fallback. Parsed tables still require core and effect validation.'}
evidence=root.parent/'金手指开发/街机追加';encode(evidence/'街机数据编译核对.json',report)
archive=Path('/tmp/arcade-cheat-research/FBNeo-cheats.zip')
revision=zipfile.ZipFile(archive).comment.decode() if archive.is_file() else None
encode(out/'provenance.json',{'source':report['source'],'revision':revision,'archiveSha256':hashlib.sha256(archive.read_bytes()).hexdigest() if archive.is_file() else None,'changes':'Parsed native choices; default disabled; translated common labels; quotes in native titles normalized; no clone guessing. See original source archive and repository README.'})
(out/'NOTICE.txt').write_text('Street arcade cheat data: finalburnneo/FBNeo-cheats and its contributors.\nhttps://github.com/finalburnneo/FBNeo-cheats\nChanges: bounded write/choice data, disabled defaults, common Chinese labels.\nOriginal data archive retained in development evidence. Redistribution terms require review before publishing.\n')
if archive.is_file() and not (evidence/'FBNeo-cheats-source.zip').exists():shutil.copy2(archive,evidence/'FBNeo-cheats-source.zip')
print(json.dumps({'profiles':len(success),'catalogMatched':sum(x['hasExactNativeTable'] for x in inventory),'catalogTotal':len(inventory),'failed':len(failures)},ensure_ascii=False))
