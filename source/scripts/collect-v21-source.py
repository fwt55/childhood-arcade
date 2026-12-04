"""Collect reviewable changes against the unchanged formal v2.0 workspace; no upload."""
from pathlib import Path
import difflib,json,hashlib,shutil
root=Path(__file__).resolve().parents[1];b=root.parent;old=b.parent/'07-正式发布准备/候选工程';dest=b/'交付/仓库替换文件';paths=[root/'app/src/main/AndroidManifest.xml',*sorted((root/'app/src/main/res').rglob('*.xml')),*sorted((root/'app/src/main/assets').glob('*.js')),*sorted((root/'app/src/main/assets').glob('*.css')),*sorted((root/'app/src/main/assets').glob('*.svg')),root/'app/src/main/assets/index.html',*sorted((root/'app/src/main/java/org/childhood/arcade').glob('*.java'))];changed=[];patch=[]
for src in paths:
 rel=src.relative_to(root);prior=old/rel
 if not prior.exists() or src.read_bytes()!=prior.read_bytes():
  target=dest/rel;target.parent.mkdir(parents=True,exist_ok=True);shutil.copy2(src,target);changed.append({'path':rel.as_posix(),'status':'modified' if prior.exists() else 'added','sha256':hashlib.sha256(src.read_bytes()).hexdigest()});patch.extend(difflib.unified_diff(prior.read_text().splitlines(True) if prior.exists() else [],src.read_text().splitlines(True),fromfile='a/'+rel.as_posix() if prior.exists() else '/dev/null',tofile='b/'+rel.as_posix()))
for name in ['build-v21.py','prepare-v21-candidate.py','verify-v21-candidate.py','check-usb-java.py','collect-v21-source.py']:
 target=dest/'scripts'/name;target.parent.mkdir(parents=True,exist_ok=True);shutil.copy2(root/'scripts'/name,target)
(b/'电脑测试证据/修改文件清单.json').write_text(json.dumps(changed,ensure_ascii=False,indent=2)+'\n');(b/'交付/v2.1手柄与U盘源码改动.patch').write_text(''.join(patch));print('Reviewable runtime files:',len(changed));print('\n'.join(x['path'] for x in changed))
