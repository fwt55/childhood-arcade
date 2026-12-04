"""Refresh the existing source-only handoff; never includes ROMs, native binaries or signing material."""
from pathlib import Path
import zipfile
r=Path(__file__).resolve().parents[1];p=r.parent/'交付/v2.2-含街机金手指-源码与数据候选.zip';temp=p.with_suffix('.refresh.zip')
with zipfile.ZipFile(p) as old:
 names=set(old.namelist())
 for folder in ['app/src/main/java','tests','scripts','native']:
  names.update(str(f.relative_to(r)) for f in (r/folder).rglob('*') if f.is_file() and f.suffix in {'.java','.cjs','.js','.py','.c','.cpp','.h','.inc','.md','.json'})
 for f in (r/'app/src/main/assets/video').rglob('*'):
  if f.is_file(): names.add(str(f.relative_to(r)))
 names.update(['native/xbrz/License.txt','native/xbrz/Changelog.txt'])
 names.update('app/src/main/assets/'+f for f in ['video-filter.js','video-filter-source.js'])
 with zipfile.ZipFile(temp,'w',zipfile.ZIP_DEFLATED) as z:
  for n in sorted(names):
   f=r/n
   if f.is_file():z.write(f,n)
  z.writestr('TESTING-V22.md','v2.2.0 build230 local candidate, not published. Includes xBRZ display option; see sibling computer test evidence / xBRZ接入-20261203 for new checks and full-game 20261203 report for per-version results and scope. ROM payloads, native binary libraries, signing material and private keys are excluded. The delivered signed APKs include unchanged embedded NES and native binaries.\n')
  assert z.testzip() is None
p.unlink();temp.rename(p);print('Updated source-only archive:',p.stat().st_size,'bytes')
