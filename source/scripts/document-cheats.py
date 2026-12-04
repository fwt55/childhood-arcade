"""Collect the local cheat implementation's handoff and gallery; does not publish or install."""
from pathlib import Path
import json, zipfile, html

root=Path(__file__).resolve().parents[1]
base=root.parent
out=base/'金手指开发'
report=json.loads((out/'数据库覆盖核对.json').read_text())
catalog=json.loads((root/'release-catalog.json').read_text())
matched=sum(x['recipe'] is not None for x in report['games'])
rows=['# 金手指接入范围与验证','','2026-12-03。目录共'+str(len(catalog))+'个版本；“本地版本”指电脑存在文件，不代表电视已安装。数据匹配和作弊效果验证分别记录。','','| 平台 | 可复用配方 | 本地版本 | 精确匹配 |','|---|---:|---:|---:|']
for system,x in report['platforms'].items():
    rows.append(f"| {system.upper()} | {x['recipes']+(1 if system=='nes' else 0)} | {x['localFiles']} | {x['localMatches']} |")
rows += ['',f'上述四平台本地共匹配到{matched}个版本。汉化版或改版无数据时不强套原版；用户导入同样按文件特征匹配。固定数据版本：`'+report['upstream']+'`。',
    '', '街机已接通：原FBNeo二进制使用原生金手指→核心选项通道；FBA2012基于原固定提交追加CPU写入桥，新增libarcadecheats.so，原11个内核/原生组件逐个哈希保留。两种架构均已生成。3418份原生驱动配方编译通过；当前32个街机版本中24个有专用表，8个改版无表，不强套原版。按当前内核识别的实际驱动匹配，不按游戏类型猜测。',
    '', 'NES/GBA/MD/SFC匹配按完整SHA256，或No-Intro具体ROM SHA1；NES无trainer时可去掉16字节头，SFC可去掉512字节复制头。不按显示名称、类型或GBA短ID套用。已知版本直接查索引，未知电视版本首次按需计算SHA1并缓存。不在启动时扫描全库，不联网。',
    '', '统一页面：暂停→金手指→选择→应用并继续。常用/全部两组、每页5项，应用和返回固定可见。默认关闭，仅当前游玩生效；四平台必要启用码自动配合，最多64条执行代码；街机最多64个已选项目，FBA合计写入最多1024字节地址。多值项目支持左右调整或确认循环。返回确认放弃未应用改动。关闭后的恢复行为因内核和项目而异，需要还原时读取修改前的存档。',
    '', '数据仅使用核心处理格式，不把RetroArch直接内存脚本当核心代码。GBA每版本保留一组来源；含多个相互替代启用码的来源暂不自动使用，避免错误组合。NES/SFC兼容来源去重合并。',
    '', '电脑验证：99项Node、17组Java、9组当前2.2浏览器回归。真实JSNES验证魂斗罗双人生命保持及关闭、超级玛丽Game Genie CPU读取替换/取消/读档后保持。真实WASM快照：GBA龙珠生命值0→1279，SFC马力欧生命数0→99，MD火枪英雄生命值0→999；街机恐龙快打体力0→100、选第4关对应值0→3，关闭并读取旧快照恢复原值。尚未逐条人工通关验证全部代码，不代表电视已通过。',
    '', 'Android原生：独立arm64模拟器对23个FBA版本逐一运行旧内核→新增内核→旧内核存档互读，其中22个有表并检验CPU写入/清除，1个无表继续正常游玩。另在未改变的FBNeo内核上检验恐龙快打及两个街霸版本的核心选项→体力内存字段。两个街霸ROM取已有来源目录并核对目录SHA256，仅用于隔离测试，未补入APK或修改资源包。32位只完成构建/ELF/导出接口与完整性检查，尚未在32位Android运行；电视整体未验。详见街机追加目录的JSON和日志。',
    '', '同时定位旧FBA的PGM贴图realloc绕过内存追踪，退出时会重复释放；新增内核改为相同4MiB内容的受追踪分配，存档布局不变。三国战纪/西游释厄传的新内核已实测正常退出；旧内核对照仍保留退出错误，原样记录而非计作无错误通过。',
    '', '全目录复验：226个版本已在电脑真实JSNES/WASM和Android64原生环境逐一完成启动、出帧、输入、暂停、存档/读档、金手指匹配入口与退出检查；117个版本有表并尝试代表项目应用/清除，109个无表显示空态。另追加NES保存内存区金手指、FBA跨游戏存档长度缓存、NeoGeo读取越界和原生缩略图颜色修复。普通ZIP全量删除后导回回归见电脑测试证据/全游戏复验-20261203/全游戏测试报告.md。并非逐款通关或逐条代码效果验收。',
    '', '第三方数据原始cht、4份DAT、LICENSE、README和REVISION已打包在本目录“第三方数据源码-libretro-'+report['upstream'][:12]+'.zip”。解压后运行工程scripts/compile-cheats.py <解压目录>可重建。应用附带CC BY-SA4.0许可、来源、修改说明；软件与资源说明页面注明来源。',
    '', '街机数据来自finalburnneo/FBNeo-cheats，固定归档提交c72c882746580b38d8e93da27bbc41999024c08f，原始ZIP及SHA256已保存。该来源与CC BY-SA的Libretro Database分开记录；发布前需核清其再分发条款，本轮未发布。',
    '', '双架构APK沿用原签名；140内置NES、目录/存档身份、原11个原生库、更新地址保留，额外增加1个街机金手指内核。旧四平台候选备份在“街机追加/追加街机前候选包”，仅供回退；最新候选在交付目录。即时存档只允许同架构的旧FBA与新增FBA内核互读，仍检查当前ROM哈希、长度及SHA256，并保留失败回滚。',
    '', '电视检查：已绑定目标连接超时；用户明确选择本轮先保留电脑测试候选。没有安装电视，没有发布GitHub。']
(out/'接入范围与验证.md').write_text('\n'.join(rows)+'\n')
with zipfile.ZipFile(out/'追加金手指前-源文件快照.zip') as archive:
    changed=[name for name in archive.namelist() if (root/name).is_file() and archive.read(name)!=(root/name).read_bytes()]
    protected=[name for name in archive.namelist() if name.endswith(('input-guide.js','v2-model.js','library22.js','v2-ui.js','v2-services.js'))]
    assert all(archive.read(name)==(root/name).read_bytes() for name in protected)
(out/'源文件改动核对.json').write_text(json.dumps({'changedExistingFiles':changed,'protectedModulesUnchanged':protected,'matchedLocalVersions':matched},ensure_ascii=False,indent=2))
cards=[]
for title,name in [('超级玛丽·1920×1080','01-超级玛丽-金手指-1920.png'),('已开启·1280×720','02-超级玛丽-已选-1280.png'),('魂斗罗独立版本','03-魂斗罗-版本独立匹配-1280.png'),('用户改版无匹配','04-用户改版-无匹配-1280.png'),('GBA','05-gba-金手指-1280.png'),('MD','05-md-金手指-1280.png'),('SFC','05-sfc-金手指-1280.png')]:
    cards.append('<section><h2>'+title+'</h2><img src="../电脑测试证据/金手指/'+name+'" alt="'+html.escape(title)+'"></section>')
for title,name in [('街机·常用项目·1920×1080','街机-常用金手指-1920.png'),('街机·关卡选择·1280×720','街机-关卡选项-1280.png')]:
    cards.append('<section><h2>'+title+'</h2><img src="街机追加/'+name+'" alt="'+html.escape(title)+'"></section>')
(out/'画面确认.html').write_text('<!doctype html><meta charset="UTF-8"><title>童年游戏厅 v2.2 金手指画面</title><style>body{background:#f4ebd8;color:#8e1835;font:20px sans-serif;margin:32px}h1{font-size:32px}section{margin:32px 0}img{width:100%;max-width:1920px;border:2px solid #8e1835}p{color:#322018;line-height:1.6}</style><h1>v2.2 金手指画面确认</h1><p>当前代码运行截图，沿用大厅统一风格。电脑真实ROM与模拟器，不是电视实机。项目随游戏版本变化，未匹配版本不强套原版数据。</p>'+''.join(cards))
print(json.dumps({'matched':matched,'changedFiles':len(changed),'protectedModules':len(protected)},ensure_ascii=False))
