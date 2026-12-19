"""Check the additive library, unchanged old payloads and reviewed UI change in both APKs."""
from pathlib import Path
import hashlib,json,zipfile,subprocess
root=Path(__file__).resolve().parents[1]
out=root.parent/'电脑测试证据/竖屏自动识别与升级提示'
tools=Path('/Users/caodaxia/Documents/Codex/2026-11-03/ni-sh/work/toolchain/build-tools/android-15')
lock=json.loads((root/'native-abi-lock.json').read_text())['abiLibraries']
digest=lambda b:hashlib.sha256(b).hexdigest()
results=[]
for abi,native in [('arm32','armeabi-v7a'),('arm64','arm64-v8a')]:
    apk=root/('build-'+abi)/('childhood-arcade-2.3.0-'+abi+'-unsigned.apk')
    previous=root.parent/'电脑测试证据/新旧街机核心自动选择/修改前'/apk.name
    subprocess.run([str(tools/'zipalign'),'-c','-p','4',str(apk)],check=True,capture_output=True)
    badge=subprocess.check_output([str(tools/'aapt2'),'dump','badging',str(apk)],text=True)
    assert "name='org.childhood.arcade'" in badge and "versionCode='240'" in badge and "minSdkVersion:'21'" in badge
    with zipfile.ZipFile(apk) as z,zipfile.ZipFile(previous) as old:
        assert z.testzip() is None
        libs={n:digest(z.read(n)) for n in z.namelist() if n.startswith('lib/') and n.endswith('.so')}
        oldlibs={n:digest(old.read(n)) for n in old.namelist() if n.startswith('lib/') and n.endswith('.so')}
        assert len(oldlibs)==13 and len(libs)==14
        assert all(libs.get(n)==h for n,h in oldlibs.items())
        modern='lib/'+native+'/libfbneomodern.so'
        assert set(libs)-set(oldlibs)=={modern} and libs[modern]==lock[native]['libfbneomodern.so']
        oldassets={n for n in old.namelist() if n.startswith('assets/') and not n.endswith('/')}
        assets={n for n in z.namelist() if n.startswith('assets/') and not n.endswith('/')}
        assert oldassets.issubset(assets) and all(z.read(n)==old.read(n) for n in oldassets if n!='assets/app.js')
        assert z.read('assets/app.js')==(root/'app/src/main/assets/app.js').read_bytes()
        assert z.read('assets/app.js')!=old.read('assets/app.js')
        assert assets-oldassets=={'assets/vendor/FBNEO-MODERN-LICENSE.txt','assets/vendor/FBNEO-MODERN-ORIGIN.json'}
        roms=[n for n in oldassets if n.startswith('assets/roms/') and n.endswith('.nes')]
        assert len(roms)==140
        assert not any(n.startswith('META-INF/') and n.endswith(('.RSA','.DSA','.EC')) for n in z.namelist())
    results.append(dict(abi=abi,apk=str(apk.relative_to(root)),bytes=apk.stat().st_size,
                        sha256=digest(apk.read_bytes()),oldLibrariesPreserved=13,addedLibraries=1,
                        oldAssetsUnchanged=len(oldassets)-1,changedAssets=['assets/app.js'],embeddedROMsPreserved=140,
                        oldCatalogueUnchanged=True,upgradePromptIncluded=True,signed=False,
                        installableCandidate=False,androidRuntimeTested=False,televisionTested=False))
(out/'APK构建核验.json').write_text(json.dumps(results,ensure_ascii=False,indent=2)+'\n')
print(json.dumps(results,ensure_ascii=False,indent=2))
