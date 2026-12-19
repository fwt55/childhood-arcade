"""Build the additive pinned FBNeo core for both Android ABIs; keep old cores intact."""
from pathlib import Path
from concurrent.futures import ThreadPoolExecutor
import argparse, hashlib, json, shutil, subprocess, zipfile

parser = argparse.ArgumentParser()
parser.add_argument('--ndk', required=True)
parser.add_argument('--archive', required=True, type=Path)
parser.add_argument('--jobs', type=int, default=4)
parser.add_argument('--reuse-arm64', action='store_true', help='Reuse the already built, isolated ARM64 artifact; still verify ELF and symbols.')
args = parser.parse_args()
root = Path(__file__).resolve().parents[1]
out = root.parent / '电脑测试证据/新旧街机核心自动选择'
out.mkdir(parents=True, exist_ok=True)
archive = args.archive.resolve()
archive_hash = hashlib.sha256(archive.read_bytes()).hexdigest()
assert archive_hash == '9937fb11628960ac461c047729694ec228c9a4ddc989ac697a76be3570438c4f'
bin_dir = Path(args.ndk).resolve() / 'toolchains/llvm/prebuilt/darwin-x86_64/bin'
before = {str(f.relative_to(root)): hashlib.sha256(f.read_bytes()).hexdigest()
          for f in (root/'app/src/main/jniLibs').glob('*/*.so') if f.name != 'libfbneomodern.so'}
(out/'原核心哈希-构建前.json').write_text(json.dumps(before, indent=2)+'\n')

def build(item):
    abi, target, machine = item
    result=out/('libfbneomodern-'+abi+'.so')
    if args.reuse_arm64 and abi=='arm64-v8a' and result.is_file():
        data=result.read_bytes()
        assert data[:4]==b'\x7fELF' and int.from_bytes(data[18:20],'little')==machine
        symbols=subprocess.check_output([str(bin_dir/'llvm-nm'),'-D','--defined-only',str(result)],text=True)
        assert all(s in symbols for s in ['retro_init','retro_load_game','retro_run','retro_serialize','retro_unserialize','retro_unload_game','retro_deinit'])
        return dict(abi=abi,path=str(result),sha256=hashlib.sha256(data).hexdigest(),bytes=len(data))
    work = out / ('build-'+abi)
    # Only this script's isolated build directory may be replaced.
    if work.exists(): shutil.rmtree(work)
    work.mkdir()
    with zipfile.ZipFile(archive) as z:
        assert z.comment.decode() == 'bfea02edcf52112c6a24152b945aaf1bd992475d'
        for name in z.namelist():
            dest=(work/name).resolve()
            if work.resolve() not in dest.parents: raise ValueError('unsafe archive path')
        z.extractall(work)
    source = work/'FBNeo-master/src/burner/libretro'
    makefile=source/'Makefile'
    # This CPU is not used by the selected PGM games. Bound compilation of its generated interpreter.
    makefile.write_text(makefile.read_text()+'\n../../cpu/tms57002/tms57002.o: CXXFLAGS += -O0\n')
    command=['make','-j'+str(args.jobs),'platform=unix','CC='+str(bin_dir/(target+'-clang')),
             'CXX='+str(bin_dir/(target+'-clang++')),'CC_SYSTEM=clang','CXX_SYSTEM=clang++',
             'LDFLAGS=-static-libstdc++ -Wl,-z,max-page-size=16384']
    # Android ARM32 API 21 cannot use _FILE_OFFSET_BITS=64; every supported ROM is below 512 MiB.
    if abi=='armeabi-v7a': command.append('SUPPORT_LARGE_FILES=0')
    with (out/('build-'+abi+'.log')).open('w') as log:
        subprocess.run(command,cwd=source,stdout=log,stderr=subprocess.STDOUT,check=True)
    result=out/('libfbneomodern-'+abi+'.so')
    shutil.copyfile(source/'fbneo_libretro.so',result)
    subprocess.run([str(bin_dir/'llvm-strip'),'--strip-unneeded',str(result)],check=True)
    data=result.read_bytes()
    assert data[:4]==b'\x7fELF' and int.from_bytes(data[18:20],'little')==machine
    elf=subprocess.check_output([str(bin_dir/'llvm-readelf'),'-d','-l',str(result)],text=True)
    symbols=subprocess.check_output([str(bin_dir/'llvm-nm'),'-D','--defined-only',str(result)],text=True)
    for symbol in ['retro_init','retro_load_game','retro_run','retro_serialize','retro_unserialize','retro_unload_game','retro_deinit']:
        assert symbol in symbols
    assert 'libc++_shared.so' not in elf
    (out/('elf-'+abi+'.txt')).write_text(elf+'\n'+symbols)
    return dict(abi=abi,path=str(result),sha256=hashlib.sha256(data).hexdigest(),bytes=len(data))

with ThreadPoolExecutor(max_workers=2) as pool:
    results=list(pool.map(build,[('armeabi-v7a','armv7a-linux-androideabi21',40),
                                 ('arm64-v8a','aarch64-linux-android21',183)]))
lock_path=root/'native-abi-lock.json'
lock=json.loads(lock_path.read_text())
for result in results:
    shutil.copyfile(result['path'],root/'app/src/main/jniLibs'/result['abi']/'libfbneomodern.so')
    lock['abiLibraries'][result['abi']]['libfbneomodern.so']=result['sha256']
for name,digest in before.items(): assert hashlib.sha256((root/name).read_bytes()).hexdigest()==digest
lock['modernArcadeSourceCommit']='bfea02edcf52112c6a24152b945aaf1bd992475d'
lock['modernArcadeSourceArchiveSha256']=archive_hash
lock_path.write_text(json.dumps(lock,indent=2)+'\n')
ids={r['abi']:'fbneo-modern-native-'+r['sha256'][:12] for r in results}
java=root/'app/src/main/java/org/childhood/arcade/ModernArcadeBuild.java'
java.write_text('package org.childhood.arcade;\n\n/** Pinned additive core identities; no old state compatibility is inferred. */\nfinal class ModernArcadeBuild {\n'
               +' static final String ARM32="'+ids['armeabi-v7a']+'";\n'
               +' static final String ARM64="'+ids['arm64-v8a']+'";\n}\n')
report=dict(results=results,sourceCommit=lock['modernArcadeSourceCommit'],archiveSha256=archive_hash,
            minSdk=21,originalLibrariesPreserved=True,androidRuntimeVerified=False,
            compilerNote='TMS57002 interpreter at -O0; ARM32 SUPPORT_LARGE_FILES=0 for API 21 (ROMs below 512 MiB); remaining upstream flags unchanged')
(out/'双ABI核心构建.json').write_text(json.dumps(report,ensure_ascii=False,indent=2)+'\n')
vendor=root/'app/src/main/assets/vendor'
with zipfile.ZipFile(archive) as z:
    (vendor/'FBNEO-MODERN-LICENSE.txt').write_bytes(z.read('FBNeo-master/src/license.txt'))
(vendor/'FBNEO-MODERN-ORIGIN.json').write_text(json.dumps(dict(
    source='https://github.com/libretro/FBNeo/tree/'+report['sourceCommit'],
    commit=report['sourceCommit'],archiveSha256=archive_hash,
    modifications=report['compilerNote'],library='libfbneomodern.so'),indent=2)+'\n')
print(json.dumps(report,ensure_ascii=False,indent=2))
