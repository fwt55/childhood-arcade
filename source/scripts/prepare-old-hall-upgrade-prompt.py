"""Prepare isolated source overlays; never mutate the original 2.0/2.1/2.2 trees or installed APKs."""
from pathlib import Path
import json,hashlib
root=Path(__file__).resolve().parents[1]
out=root.parent/'旧大厅升级提示源码补丁'
out.mkdir(exist_ok=True)
current=(root/'app/src/main/assets/app.js').read_text()
helper=current[current.index('function showArcadeUpgradeIfNeeded('):current.index('function startGame(')]
versions={'2.0':'05-大厅v2.0开发','2.1':'09-v2.1-U盘开发','2.2':'10-v2.2-游戏库管理'}
rows=[]
for version,folder in versions.items():
    source=root.parents[1]/folder/'工程/app/src/main/assets/app.js'
    data=source.read_bytes();text=data.decode()
    marker='function startGame(slot){'
    assert text.count(marker)==1 and 'function showArcadeUpgradeIfNeeded(' not in text
    patched=text.replace(marker,helper+marker+'\n if(showArcadeUpgradeIfNeeded(state.current))return Promise.resolve();',1)
    target=out/version/'工程/app/src/main/assets/app.js'
    target.parent.mkdir(parents=True,exist_ok=True);target.write_text(patched)
    assert source.read_bytes()==data
    rows.append(dict(version=version,sourceSha256=hashlib.sha256(data).hexdigest(),
                     patchSha256=hashlib.sha256(patched.encode()).hexdigest(),originalSourceUnchanged=True))
(out/'补丁核对.json').write_text(json.dumps(rows,ensure_ascii=False,indent=2)+'\n')
(out/'README.txt').write_text('''旧大厅启动前升级提示：源码覆盖补丁

按版本将工程/app/src/main/assets/app.js合入对应的旧大厅源代码，重建后随正常大厅更新安装。原2.0/2.1/2.2工程未被本脚本修改，没有安装或发布任何APK。

只在用户选择需要新街机内核的游戏时弹出提示：该游戏需要街机模拟器新内核，请升级到v2.3或更新版本。提供“查看大厅更新”和“返回游戏详情”。其他游戏、整包导入不受影响。新大厅报告已有相应支持时不弹框。

重要事实：已经安装的原版2.2不会因为导入资源包而执行这段新代码。弹窗需要该源码随一次大厅更新生效；资源包仅能让原版游戏详情显示升级说明，不能替换旧APK代码。不得把本补丁描述成原2.2无须更新即可新增弹窗。
''')
print(json.dumps(rows,ensure_ascii=False,indent=2))
