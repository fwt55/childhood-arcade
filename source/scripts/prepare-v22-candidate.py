"""Collect and verify local signed candidates. Never uploads or installs anything."""
from pathlib import Path
import hashlib,json,re,shutil,subprocess,zipfile

root=Path(__file__).resolve().parents[1];base=root.parent;evidence=base/'电脑测试证据'
delivery=base/'交付/Release附件';delivery.mkdir(parents=True,exist_ok=True)
previous=base.parent/'09-v2.1-U盘开发/交付/Release附件'
jdk=Path('/Users/caodaxia/.local/share/rea-analysis-tools/jdk-21.0.12.1+1/Contents/Home/bin')
tools=Path('/Users/caodaxia/Documents/Codex/2026-11-03/ni-sh/work/toolchain/build-tools/android-15')
release=json.loads((base.parent/'09-v2.1-U盘开发/交付/2.1修订替换包/3-最后上传更新清单/release.json').read_text())
release.update(version='2.2.0',versionCode=230,tag='v2.2.0',changes=['启动不自动联网检查，手动检查在后台运行','只显示已安装游戏，支持单个/批量删除并默认保留存档','统一导入游戏：自动扫描U盘多层目录，ZIP优先显示，支持普通合集、嵌套ZIP及散装游戏文件','按当前支持格式识别游戏，不限制来源或预设名单；支持编辑名称、封面、分类和查看占用','设备可设为仅控制大厅，不占玩家；首次引导可单手柄完成，测试页长按START4秒返回','保留原有内置红白机，老用户覆盖升级无需补装；内置卡片可移除和恢复，导入资源可删除腾空间'])
release['changes'].append('暂停菜单新增离线金手指：支持红白机、街机、GBA、MD、SFC，匹配当前游戏版本后按需开启；未匹配版本可正常游玩')
release['changes'].append('画面与声音新增画质滤镜：可选原始画面或xBRZ圆滑画面，默认原始并记住选择；保留等比显示和黑边，移除游戏右上角暂停浮钮')
release['changes'].append('首页自动焦点优先定位游戏卡片，避免焦点恢复或丢失后误选搜索；保留主动搜索操作')
def digest(data):return hashlib.sha256(data).hexdigest()
def signer(file):
    result=subprocess.run([str(jdk/'java'),'-jar',str(tools/'lib/apksigner.jar'),'verify','--print-certs',str(file)],capture_output=True,text=True,check=True)
    return re.search(r'Signer #1 certificate SHA-256 digest: ([a-f0-9]+)',result.stdout).group(1)
results=[]
for abi,key in [('arm32','apk32'),('arm64','apk64')]:
    candidate=root/('build-'+abi)/('childhood-arcade-2.2.0-'+abi+'.apk');target=delivery/candidate.name;old=previous/('childhood-arcade-2.1.0-'+abi+'.apk');shutil.copy2(candidate,target)
    assert signer(target)==signer(old)
    with zipfile.ZipFile(old) as oldzip,zipfile.ZipFile(target) as newzip:
        def libs(archive):return {name:digest(archive.read(name)) for name in archive.namelist() if name.startswith('lib/') and name.endswith('.so')}
        oldlibs,newlibs=libs(oldzip),libs(newzip)
        assert len(oldlibs)==11 and all(newlibs.get(name)==sha for name,sha in oldlibs.items())
        assert {name.rsplit('/',1)[-1] for name in set(newlibs)-set(oldlibs)}=={'libarcadecheats.so'} and len(newlibs)==12
        assert oldzip.read('assets/catalog.js')==newzip.read('assets/catalog.js')
        assert oldzip.read('assets/release-channels.json')==newzip.read('assets/release-channels.json')
        embedded=lambda archive:{name:digest(archive.read(name)) for name in archive.namelist() if name.startswith('assets/roms/') and name.endswith('.nes')}
        assert embedded(oldzip)==embedded(newzip) and len(embedded(newzip))==140
        assert 'assets/starter-pack.js' not in newzip.namelist()
        for name in ['app.js','native-nes.js','v2-services.js','v2-ui.js','library22.js','library.js','v2-model.js','input-guide.js','index.html','style.css','video-filter.js','video-filter-source.js','video/xbrz.glsl','video/xbrz-vertex.glsl','video/provenance.json','v2.css','cheats-model.js','cheats-engine.js','cheats-ui.js','cheats.css']:
            assert newzip.read('assets/'+name)==(root/'app/src/main/assets'/name).read_bytes()
        for file in (root/'app/src/main/assets/cheats').rglob('*'):
            if file.is_file():assert newzip.read('assets/cheats/'+str(file.relative_to(root/'app/src/main/assets/cheats')))==file.read_bytes()
    info=subprocess.run([str(tools/'aapt2'),'dump','badging',str(target)],capture_output=True,text=True,check=True).stdout
    assert "name='org.childhood.arcade'" in info and "versionName='2.2.0'" in info and "versionCode='230'" in info
    item={'filename':target.name,'sha256':digest(target.read_bytes()),'bytes':target.stat().st_size};release[key]=item
    results.append(dict(item,abi=abi,sameSigner=True,nativeLibrariesUnchanged=11,additiveArcadeLibrary=1,catalogAndSaveIdentitiesUnchanged=True,embeddedRomsPreserved=140,packagedSourceMatches=True))
release['apk']=dict(release['apk32'])
# Do not add a single-architecture channels.app entry: published clients select apk32/apk64.
release['channels'].pop('app',None)
release.pop('starter_pack',None)
manifest=base/'交付/待发布更新清单/release.json';manifest.parent.mkdir(parents=True,exist_ok=True);manifest.write_text(json.dumps(release,ensure_ascii=False,indent=2)+'\n')
(delivery/'SHA256SUMS.txt').write_text(''.join(digest(file.read_bytes())+'  '+file.name+'\n' for file in sorted(delivery.iterdir()) if file.suffix in ['.apk','.zip']))
(evidence/'v2.2-APK兼容核验.json').write_text(json.dumps({'passed':True,'version':'2.2.0','versionCode':230,'results':results,'published':False,'televisionInstalled':False},ensure_ascii=False,indent=2)+'\n')
print(json.dumps({'passed':True,'candidates':results,'published':False,'televisionInstalled':False},ensure_ascii=False))
