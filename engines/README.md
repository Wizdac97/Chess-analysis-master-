# Local Stockfish Engine Packaging

Drop the latest official Stockfish Android release in its **publicly available form** directly into this `engines/` directory.

Supported drop-in formats:
- Official compressed archives (`.tar.gz`, `.tgz`, `.tar`, `.zip`), for example:
  - `stockfish-android-arm64-universal.tar.gz` (64-bit ARM — modern Android devices)
  - `stockfish-android-armv7-neon.tar.gz` (32-bit ARM — older Android devices)
- Extracted raw Stockfish ELF executables (e.g. `stockfish-android-arm64-universal`, `stockfish`, `libstockfish.so`), optionally inside ABI subfolders (`engines/arm64-v8a/`, `engines/armeabi-v7a/`, `engines/x86_64/`, `engines/x86/`).

During the Gradle build, `prepareStockfishEngine` streams the archive or binary, identifies each ELF executable's target Android ABI from its ELF machine header (`EM_AARCH64` -> `arm64-v8a`, `EM_ARM` -> `armeabi-v7a`, `EM_X86_64` -> `x86_64`, `EM_386` -> `x86`), and packages it as `jniLibs/<abi>/libstockfish.so` with `useLegacyPackaging = true` (`android:extractNativeLibs="true"`) so Android 10–15+ can execute Stockfish directly from `applicationInfo.nativeLibraryDir`.

Download official builds from:
- https://stockfishchess.org/download/
- https://github.com/official-stockfish/Stockfish/releases
