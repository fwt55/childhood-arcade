# v2.3.0 source release

This archive contains current hall source, scripts, tests, UI assets and license notices. It excludes game ROMs, native library binaries, signing material, local saves, pairing links and test-device identifiers. It is a source handoff, not a self-contained signed build environment. Supply the pinned libraries/Java dependencies and toolchains required by scripts/build-v23.py separately; use your own signing configuration. Some development test scripts retain workstation-specific paths.

The new FBNeo source archive is pinned and included under third_party/. Local compiler adjustments are visible in scripts/build-modern-arcade.py. Native identities and hashes are recorded in native-abi-lock.json and origin files. Existing core notices remain with their source files.

The previous ARM32 signed baseline completed 26 scoped hall feature checks on the target television. This four-player increment was checked on the computer and has not been retested on the television. ARM64 was built and signed; it was not run on ARM64 television hardware. Resource pack basic cycles passed 72/72 on the prior ARM32 build with identical native libraries; the current build also completed hall feature tests and 9 modern arcade/basic old-core checks during an isolated performance experiment. These are scoped checks, not full playthroughs or a guarantee of zero bugs.

The performance experiment was not adopted. Some newer arcade games can run below full speed on weaker televisions. The project owner accepted playable performance as the release criterion; this is accepted behavior, not an unresolved release task.
