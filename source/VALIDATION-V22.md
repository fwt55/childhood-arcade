# Version 2.2.0 / build 230

Release preparation completed locally on 2026-12-04. GitHub publication is owned by the user.

ARM32 Android 6 TV: 226 catalog versions completed automatic gameplay-flow regression; 49 temporarily missing versions imported through real USB batches and removed afterwards. All original installed game identities retained. Three unlisted-ROM identities passed import/play/UI deletion/save retention/reimport/restore. Four original snapshots restored and continued. Actual remote, single-pad 4-second guide, two players and audio were accepted by the user.

Final native display code additionally passed nine core-family TV filter/state checks and six native-platform ARM64 Android emulator cases plus old JSNES compatibility. Optional xBRZ on two heavy Metal Slug 3 variants displays about 43-44 fps on the tested old TV; original mode remains near 60. Other sampled native filter cases were near 60. No claim of full human playthrough or every cheat effect verification.

This source-only archive excludes ROM payloads, native binary libraries and signing secrets. Includes native/xbrz GPLv3 source/license and the build helper. Build the additive display library with scripts/build-xbrz.py --ndk PATH, using the documented origin/ABI metadata for the existing cores, then scripts/build-v22.py with explicit SDK/JDK/signing-config arguments. Display processing uses a separate framebuffer copy and does not modify emulation/save memory.
