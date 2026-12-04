"""Apply the experimental additive cheat bridge to the pinned FBA2012 source checkout.

No installed .so is replaced. Usage: python3 scripts/patch-fba-cheats.py /path/to/svn-current/trunk
"""
from pathlib import Path
import shutil,sys,re
root=Path(__file__).resolve().parents[1]
target=Path(sys.argv[1]).resolve()
shutil.copyfile(root/'native/fba-cheats/hall_cheats.inc',target/'src/burn/hall_cheats.inc')
p=target/'src/burn/cheat.cpp';s=p.read_text()
if '#include "hall_cheats.inc"' not in s:
    anchor='static cpu_core_config *cheat_subptr;'
    assert s.count(anchor)==1
    s=s.replace(anchor,anchor+'\n\n#include "hall_cheats.inc"')
    s=s.replace('INT32 CheatApply()\n{','INT32 CheatApply()\n{\n\tHallArcadeCheatApply();')
    s=s.replace('void CheatExit()\n{','void CheatExit()\n{\n\tretro_arcade_cheats_v1("");')
    p.write_text(s)
p=target/'src/burner/libretro/libretro.cpp';s=p.read_text()
old='void retro_cheat_reset(void)\n{\n}'
if old in s:
    s=s.replace(old,'extern "C" int retro_arcade_cheats_v1(const char*);\nvoid retro_cheat_reset(void)\n{\n   retro_arcade_cheats_v1("");\n}')
if 'retro_arcade_cheats_driver_v1' not in s:
    s=s.replace('extern \"C\" int retro_arcade_cheats_v1(const char*);','extern \"C\" int retro_arcade_cheats_v1(const char*);\nextern \"C\" const char* retro_arcade_cheats_driver_v1(){return driver_inited?BurnDrvGetTextA(DRV_NAME):\"\";}')
p.write_text(s)
# A library may stay mapped between games (for example through JNA). Never reuse
# the previous driver's serialized length, and never copy beyond the supplied buffer.
if 'hall_state_remaining' not in s:
    s=s.replace('static unsigned state_size;','static unsigned state_size;\nstatic size_t hall_state_remaining;\nstatic bool hall_state_failed;')
    s=s.replace('   memcpy(write_state_ptr, pba->Data, pba->nLen);','   if (pba->nLen < 0 || (size_t)pba->nLen > hall_state_remaining) { hall_state_failed = true; return 1; }\n   hall_state_remaining -= pba->nLen;\n   memcpy(write_state_ptr, pba->Data, pba->nLen);')
    s=s.replace('   memcpy(pba->Data, read_state_ptr, pba->nLen);','   if (pba->nLen < 0 || (size_t)pba->nLen > hall_state_remaining) { hall_state_failed = true; return 1; }\n   hall_state_remaining -= pba->nLen;\n   memcpy(pba->Data, read_state_ptr, pba->nLen);')
    s=s.replace('size_t retro_serialize_size()\n{','size_t retro_serialize_size()\n{\n   if (!driver_inited) return 0;')
    for function in ['retro_serialize','retro_unserialize']:
        pattern=r'bool '+function+r'\([^\n]*\)\n\{.*?\n\}'
        match=re.search(pattern,s,re.S);assert match,function
        block=match[0].replace('   BurnAcb =','   hall_state_remaining = size; hall_state_failed = false;\n   BurnAcb =',1).replace('   return true;','   return !hall_state_failed && hall_state_remaining == 0;')
        s=s[:match.start()]+block+s[match.end():]
    pattern=r'(bool retro_load_game\([^\n]*\)\n\{)';s,count=re.subn(pattern,r'\1\n   state_size = 0;',s);assert count==1
    s=s.replace('void retro_unload_game(void)\n{','void retro_unload_game(void)\n{\n   state_size = 0;')
    p.write_text(s)
# PGM's raw realloc bypasses the core's allocation tracker. A moved allocation leaves
# a stale pointer for BurnExitMemoryManager, causing a second free on game exit.
# Copy the same first 4 MiB through tracked allocations; no ROM bytes or state layout change.
p=target/'src/burn/drv/pgm/pgm_run.cpp';s=p.read_text()
old='PGMTileROM = (UINT8*)realloc(PGMTileROM, 0x400000);'
new='''// Hall: keep the allocation tracker in sync when shrinking the decoded tiles.
    UINT8 *hallTileCopy = (UINT8*)BurnMalloc(0x400000);
    if (hallTileCopy) {
        memcpy(hallTileCopy, PGMTileROM, 0x400000);
        BurnFree(PGMTileROM);
        PGMTileROM = hallTileCopy;
    }'''
if old in s:s=s.replace(old,new);p.write_text(s)
p=target/'src/burn/drv/neogeo/neo_run.cpp';s=p.read_text()
# These display-only bytes were scanned only while loading, never while saving.
# The legacy state has no bytes for them: leave the display state unchanged instead
# of reading two bytes past the state buffer. Serialized game-state layout stays intact.
old='\t\t\tSCAN_VAR(nLEDLatch);\n\t\t\tSCAN_VAR(nLED[3]);'
if old in s:s=s.replace(old,'\t\t\t// Hall: legacy states do not contain write-only MVS LED fields.');p.write_text(s)
print('FBA cheat adapter, PGM allocation and state-length lifecycle patched; state layout unchanged')
