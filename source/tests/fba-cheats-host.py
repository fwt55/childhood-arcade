"""Run a real ROM through baseline and patched desktop FBA cores; never touches app saves."""
import ctypes as C, json, sys, tempfile
from pathlib import Path

root=Path(__file__).resolve().parents[1]
out=root.parent/'金手指开发/街机追加'
rom=root/'app/src/main/assets/arcade/roms/dino.zip'
if len(sys.argv)>1:rom=Path(sys.argv[1]).resolve()
savedir=Path('/tmp/arcade-cheat-research/isolated-host-save');savedir.mkdir(exist_ok=True)
directory=C.create_string_buffer(str(savedir).encode())
ENV=C.CFUNCTYPE(C.c_bool,C.c_uint,C.c_void_p)
VIDEO=C.CFUNCTYPE(None,C.c_void_p,C.c_uint,C.c_uint,C.c_size_t)
AUDIO=C.CFUNCTYPE(None,C.c_int16,C.c_int16)
BATCH=C.CFUNCTYPE(C.c_size_t,C.c_void_p,C.c_size_t)
POLL=C.CFUNCTYPE(None)
INPUT=C.CFUNCTYPE(C.c_int16,C.c_uint,C.c_uint,C.c_uint,C.c_uint)
class Game(C.Structure):_fields_=[('path',C.c_char_p),('data',C.c_void_p),('size',C.c_size_t),('meta',C.c_char_p)]

class Host:
    def __init__(self,path):
        self.lib=C.CDLL(str(path));self.frames=0;self.audio=0;self.variables={};self.buffers={};self.system=C.create_string_buffer(str(rom.parent).encode())
        self.savedir=C.create_string_buffer(tempfile.mkdtemp(prefix='fba-save-',dir='/tmp').encode())
        logger=Path('/tmp/arcade-cheat-research/logger.dylib');self.logger=C.CDLL(str(logger)) if logger.exists() else None
        def env(command,pointer):
            command &= 0xffff
            if command in (9,30,31):C.cast(pointer,C.POINTER(C.c_void_p))[0]=C.addressof(self.savedir if command==31 else self.system);return True
            if command==10:return True
            if command==27 and self.logger:C.cast(pointer,C.POINTER(C.c_void_p))[0]=C.cast(self.logger.hall_log,C.c_void_p).value;return True
            if command==16:
                values=C.cast(pointer,C.POINTER(C.c_char_p));i=0
                while values[i*2]:
                    key=values[i*2].decode();spec=values[i*2+1].decode();value=spec.split(';',1)[-1].strip().split('|')[0]
                    if 'neogeo' in key.lower() and 'MVS' in spec:value='MVS'
                    self.buffers[key]=C.create_string_buffer(value.encode());i+=1
                return True
            if command==15:
                slots=C.cast(pointer,C.POINTER(C.c_void_p));key=C.cast(slots[0],C.c_char_p).value.decode();value=self.buffers.get(key)
                if value:slots[1]=C.addressof(value);return True
                return False
            if command==17:C.cast(pointer,C.POINTER(C.c_bool))[0]=False;return True
            return command in (11,35,37)
        def video(*args):self.frames+=1
        def batch(data,n):self.audio+=n;return n
        self.callbacks=[ENV(env),VIDEO(video),AUDIO(lambda l,r:None),BATCH(batch),POLL(lambda:None),INPUT(lambda p,d,i,b:0)]
        for name,callback in zip(['retro_set_environment','retro_set_video_refresh','retro_set_audio_sample','retro_set_audio_sample_batch','retro_set_input_poll','retro_set_input_state'],self.callbacks):
            fn=getattr(self.lib,name);fn.argtypes=[type(callback)];fn(callback)
        self.lib.retro_init()
        self.lib.retro_load_game.argtypes=[C.POINTER(Game)];self.lib.retro_load_game.restype=C.c_bool
        info=Game(str(rom).encode(),None,0,None)
        if not self.lib.retro_load_game(C.byref(info)):raise RuntimeError('ROM rejected: '+rom.name)
        self.lib.retro_serialize_size.restype=C.c_size_t
        self.size=self.lib.retro_serialize_size()
        for name in ['retro_serialize','retro_unserialize']:
            fn=getattr(self.lib,name);fn.argtypes=[C.c_void_p,C.c_size_t];fn.restype=C.c_bool
    def run(self,n):
        for _ in range(n):self.lib.retro_run()
    def save(self):
        data=C.create_string_buffer(self.size)
        assert self.lib.retro_serialize(data,self.size)
        return data.raw
    def restore(self,data):
        assert len(data)==self.size
        buffer=C.create_string_buffer(data)
        assert self.lib.retro_unserialize(buffer,self.size)
    def close(self):self.lib.retro_unload_game();self.lib.retro_deinit()

if __name__=='__main__':
    baseline=Host(out/'fba-baseline.dylib');baseline.run(180);old=baseline.save();(out/'baseline-dino.state').write_bytes(old);baseline.close()
    source=Path('/tmp/arcade-cheat-research/fba-src/fbalpha2012-0ce31536bef3162fe7e69ff5f555334ec4913cef/svn-current/trunk/fbalpha2012_libretro.dylib')
    patched=Host(source);assert patched.size==len(old);patched.restore(old)
    api=patched.lib.retro_arcade_cheats_v1;api.argtypes=[C.c_char_p];api.restype=C.c_int
    once=patched.lib.retro_arcade_cheats_once_v1;once.argtypes=[C.c_char_p];once.restype=C.c_int
    peek=patched.lib.retro_arcade_cheats_peek_v1;peek.argtypes=[C.c_uint,C.c_uint];peek.restype=C.c_int
    address=0xffb2e1;before=peek(0,address)
    assert once(b'0:FFB2E1:64')==0;assert peek(0,address)==100
    assert api(b'0:FFB2E1:64')==0
    assert api(b'9:FFB2E1:64')==-2;assert patched.lib.retro_arcade_cheats_count_v1()==1
    assert api(b'0:FFB2E1:100')==-1;assert patched.lib.retro_arcade_cheats_count_v1()==1
    for _ in range(10):
        assert once(b'0:FFB2E1:01')==0
        patched.run(1)
        assert peek(0,address)==100
    assert api(b'')==0;assert patched.lib.retro_arcade_cheats_count_v1()==0
    assert once(b'0:FFB2E1:23')==0;patched.run(1);after_clear=peek(0,address);assert after_clear==35
    patched.restore(old);assert peek(0,address)==before
    new=patched.save();patched.run(30);patched.close()
    legacy=Host(out/'fba-baseline.dylib');legacy.restore(new);legacy.run(30);legacy.close()
    report={'passed':True,'rom':rom.name,'baselineStateBytes':len(old),'patchedStateBytes':len(new),'baselineToPatched':True,'patchedToBaseline':True,'initialHealthByte':before,'enabledHealthByte':100,'disabledHealthByte':after_clear,'malformedRequestPreservesPriorSelection':True,'framesProduced':patched.frames,'scope':'Desktop arm64 builds from pinned source; not the shipped Android binaries or TV acceptance'}
    (out/'fba-host-proof.json').write_text(json.dumps(report,indent=2)+'\n');print(json.dumps(report))
