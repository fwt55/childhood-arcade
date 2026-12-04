"""Prepare local candidate artifacts and a release manifest readable by published v2.0. No upload."""
from pathlib import Path
import hashlib,json,shutil
import xml.etree.ElementTree as ET
root=Path(__file__).resolve().parents[1];base=root.parent
old=json.loads((base/'线上源码基线/skills/childhood-arcade-tv/assets/release.json').read_text())
delivery=base/'交付';attachments=delivery/'Release附件';attachments.mkdir(parents=True,exist_ok=True)
release=dict(old);release.update(version='2.1.0',tag='v2.1.0',versionCode=int(ET.parse(root/'app/src/main/AndroidManifest.xml').getroot().attrib['{http://schemas.android.com/apk/res/android}versionCode']),minApi=21)
for abi,key in [('arm32','apk32'),('arm64','apk64')]:
    apk=root/('build-'+abi)/('childhood-arcade-2.1.0-'+abi+'.apk');target=attachments/apk.name;shutil.copy2(apk,target)
    release[key]={'filename':target.name,'sha256':hashlib.sha256(target.read_bytes()).hexdigest(),'bytes':target.stat().st_size}
release['apk']=dict(release['apk32'])
for key in ['game_pack','game_pack_v2']:
    release[key]=dict(old[key]);release[key]['tag']=old[key].get('tag',old['tag'])
pack=release['game_pack_v2']
release['channels']={'resources':{'schema':1,'kind':'resources','channel':'stable','version':old['version'],'minApi':21,'url':'https://github.com/TT-csk/childhood-arcade/releases/download/'+pack['tag']+'/'+pack['filename'],'sha256':pack['sha256'],'bytes':pack['bytes'],'changes':['沿用 v2.0 游戏资源包，本轮更新大厅手柄和U盘导入功能']}}
p=delivery/'仓库替换文件/skills/childhood-arcade-tv/assets/release.json';p.parent.mkdir(parents=True,exist_ok=True);p.write_text(json.dumps(release,ensure_ascii=False,indent=2)+'\n')
(attachments/'SHA256SUMS.txt').write_text(''.join(release[k]['sha256']+'  '+release[k]['filename']+'\n' for k in ['apk32','apk64']))
print('Local candidate manifest prepared; no online publication')
