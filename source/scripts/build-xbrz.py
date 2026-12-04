"""Build the additive display-only xBRZ library for both supported ABIs; keep emulator cores untouched."""
from pathlib import Path
import argparse,subprocess,json,hashlib
p=argparse.ArgumentParser();p.add_argument('--ndk',required=True);a=p.parse_args();r=Path(__file__).resolve().parents[1];d=r/'native/xbrz';bin=Path(a.ndk)/'toolchains/llvm/prebuilt/darwin-x86_64/bin';results={}
for abi,target in [('armeabi-v7a','armv7a-linux-androideabi21'),('arm64-v8a','aarch64-linux-android21')]:
 out=r/'app/src/main/jniLibs'/abi/'libarcade_xbrz.so'
 subprocess.run([str(bin/(target+'-clang++')),'-std=c++17','-O3','-DNDEBUG','-fPIC','-shared','-static-libstdc++','-fvisibility=hidden','-Wl,-z,max-page-size=16384',str(d/'arcade_xbrz.cpp'),str(d/'xbrz.cpp'),'-o',str(out)],check=True)
 results[abi]={'file':out.name,'bytes':out.stat().st_size,'sha256':hashlib.sha256(out.read_bytes()).hexdigest()}
(d/'BUILD.json').write_text(json.dumps(results,indent=2));lock=json.loads((r/'native-abi-lock.json').read_text())
for abi,row in results.items():lock['abiLibraries'][abi][row['file']]=row['sha256']
(r/'native-abi-lock.json').write_text(json.dumps(lock,indent=2)+'\n');print(json.dumps(results))
