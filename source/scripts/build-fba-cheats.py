"""Rebuild only the additive FBA cheat variant; retain every existing shipped library.

python3 scripts/build-fba-cheats.py --ndk /path/to/android-ndk-r27d
"""
from pathlib import Path
from concurrent.futures import ThreadPoolExecutor
import argparse,hashlib,json,shutil,subprocess,tarfile,shlex,re

parser=argparse.ArgumentParser();parser.add_argument('--ndk',required=True);parser.add_argument('--jobs',type=int,default=4);args=parser.parse_args()
root=Path(__file__).resolve().parents[1];out=root.parent/'金手指开发/街机追加';ndk=Path(args.ndk).resolve();bin=ndk/'toolchains/llvm/prebuilt/darwin-x86_64/bin'
archive=root.parent.parent/'07-正式发布准备/候选构建输入-未发布/third_party/fbalpha2012-0ce31536.tar.gz'
archive_sha=hashlib.sha256(archive.read_bytes()).hexdigest()
def build(abi,target):
    folder=(Path('/tmp/arcade-cheat-research')/('android-build-'+abi)).resolve()
    if folder.exists():shutil.rmtree(folder)
    folder.mkdir()
    with tarfile.open(archive) as tar:
        for member in tar.getmembers():
            dest=(folder/member.name).resolve()
            if folder not in dest.parents or member.issym() or member.islnk():raise ValueError('unsafe source archive')
        tar.extractall(folder)
    source=next(folder.iterdir())/'svn-current/trunk'
    subprocess.run(['python3',str(root/'scripts/patch-fba-cheats.py'),str(source)],check=True,capture_output=True)
    with (out/('fba-'+abi+'-build.log')).open('w') as log:
        command=['make','-f','makefile.libretro','platform=unix','CC='+shlex.quote(str(bin/(target+'-clang'))),'CXX='+shlex.quote(str(bin/(target+'-clang++'))),'LDFLAGS=-static-libstdc++','-j'+str(args.jobs)]
        subprocess.run(command,cwd=source,stdout=log,stderr=subprocess.STDOUT,check=True)
    result=out/('libarcadecheats-'+abi+'.so');shutil.copyfile(source/'fbalpha2012_libretro.so',result)
    subprocess.run([str(bin/'llvm-strip'),'--strip-unneeded',str(result)],check=True)
    data=result.read_bytes();machine=int.from_bytes(data[18:20],'little');assert data[:4]==b'\x7fELF' and machine==(40 if abi=='armeabi-v7a' else 183)
    symbols=subprocess.check_output([str(bin/'llvm-nm'),'-D','--defined-only',str(result)],text=True)
    for name in ['retro_arcade_cheats_v1','retro_arcade_cheats_driver_v1','retro_serialize','retro_unserialize']:assert name in symbols
    deps=subprocess.check_output([str(bin/'llvm-readelf'),'-d',str(result)],text=True)
    assert 'libc++_shared.so' not in deps
    (out/('fba-'+abi+'-elf.txt')).write_text(deps+'\n'+symbols)
    return {'abi':abi,'file':str(result),'sha256':hashlib.sha256(data).hexdigest(),'bytes':len(data)}
with ThreadPoolExecutor(max_workers=2) as pool:results=list(pool.map(lambda item:build(*item),[('armeabi-v7a','armv7a-linux-androideabi21'),('arm64-v8a','aarch64-linux-android21')]))
# Only collect after both architectures succeeded. Original core hashes stay frozen.
lock_path=root/'native-abi-lock.json';lock=json.loads(lock_path.read_text())
for item in results:
    target=root/'app/src/main/jniLibs'/item['abi']/'libarcadecheats.so';shutil.copyfile(item['file'],target)
    lock['abiLibraries'][item['abi']]['libarcadecheats.so']=item['sha256']
lock['fbaCheatsSourceArchiveSha256']=archive_sha;lock['fbaCheatsSourceCommit']='0ce31536bef3162fe7e69ff5f555334ec4913cef';lock['fbaCheatsNdk']='27.3.13750724'
lock_path.write_text(json.dumps(lock,indent=2)+'\n')
ids={item['abi']:'fba2012-cheats-native-'+item['sha256'][:12] for item in results}
java=root/'app/src/main/java/org/childhood/arcade/ArcadeCheatBuild.java';text=java.read_text()
for name,abi in [('ARM32','armeabi-v7a'),('ARM64','arm64-v8a')]:text=re.sub(r'(static final String '+name+r'=)"[^"]+";',lambda m:m[1]+'"'+ids[abi]+'";',text)
java.write_text(text)
(out/'android-core-builds.json').write_text(json.dumps({'results':results,'sourceArchiveSha256':archive_sha,'originalCoresRetained':True,'androidRuntimeVerified':False},indent=2)+'\n')
print(json.dumps({'built':results,'originalCoresRetained':True}))
