# 街机金手指兼容内核

原有 `libarcade.so` 和其他11个原生库集合保持原哈希；另生成 `libarcadecheats.so`。运行时原FBA游戏选用新增兼容内核，原FBNeo专用版本仍沿原路由。没有把街机统一迁往另一种核心。

源提交：libretro/fbalpha2012 `0ce31536bef3162fe7e69ff5f555334ec4913cef`；工程外原始归档在 `新版本发布/07-正式发布准备/候选构建输入-未发布/third_party/fbalpha2012-0ce31536.tar.gz`，SHA256 `6825b86c65887fc92ba02c07059d8225113bcca7764dab84ce21da18954c33af`。

追加内容：

- 注册的CPU地址读写桥、每帧应用与关闭清理；先验证完整命令，再替换生效列表，错误请求不破坏旧设置。
- 返回实际加载驱动名，配方按该驱动查询，最多64个选中项目及1024个字节写入。
- PGM贴图缩小缓冲区时，原生 `realloc` 绕过内存管理器，会遗留被释放的旧地址。使用受追踪的分配复制相同4MiB并释放旧块，避免退出时重复释放；不改变CPU、游戏数据和存档扫描布局。

编译：`python3 scripts/build-fba-cheats.py --ndk /path/to/android-ndk-r27d`。脚本分别构建两ABI，在两者均成功后才收集并更新哈希/身份。NDK r27d（27.3.13750724）、Android API21；不依赖额外libc++_shared。运行 `scripts/check-native-abis.py` 可核对全部12个库及架构。

数据：`python3 scripts/compile-arcade-cheats.py <FBNeo-cheats归档解压目录>`。来源提交、原始ZIP哈希和修改说明随assets/cheats/arcade-native/provenance.json记录；当前3418个驱动，默认关闭，不推断改版别名。街机数据的来源条款独立于四平台Libretro Database的CC BY-SA，公开分发前需另行核清。

验证：`tests/arcade-android-matrix.py` 只接受emulator-*目标。Android64位实测23个FBA目录版本的旧→新增→旧即时存档互读、22个匹配代表项目的写入/清除，以及新内核正常退出；原PGM对照的退出崩溃单独记录，未隐去。原FBNeo也已通过体力字段验证。当前32位完成构建、ELF及导出检查，尚未在32位Android运行；电视仍待验收。早期macOS跨动态库逐字节快照比较会受旧核心重载后的扫描字段影响，原始失败诊断留存，不将其当作Android互读结论。

状态文件仍绑定ROM哈希、同ABI兼容内核对、字节数及SHA256；读取失败保留回滚。本轮不改已有用户文件、不操作电视、不发布GitHub。
