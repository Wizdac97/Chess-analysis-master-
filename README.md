# Offline Chess Review (Android + Local Stockfish)

An offline Android chess game review and real-time analysis application inspired by Chess.com Game Review, built with Kotlin, Jetpack Compose, a pure-Kotlin chess rules & SEE engine, an external-site PGN parser, and local Stockfish UCI packaging.

## Features

- **Chess.com-Style Move Classification (Real-Time & Full-Game Review)**:
  - **Brilliant (`!!`)**: Verified via Static Exchange Evaluation (SEE) + hanging-material analysis when sacrificing material while maintaining sound/winning play.
  - **Great (`!`)**: Critical "only move" detection using MultiPV (`pv1` vs `pv2` expected-points gap).
  - **Best (`★`)**, **Excellent (`✓`)**, **Good (`✓`)**, **Book (`📖`)**, **Inaccuracy (`?!`)**, **Mistake (`?`)**, **Miss (`✕`)**, and **Blunder (`??`)** using logistic Expected Points / Win Probability loss and Stockfish WDL.
  - Per-side **Accuracy %** calculation and classification count breakdown.
- **Real-Time Analysis & Interactive Board**:
  - Animated evaluation bar, evaluation sparkline graph across plies, live best-move and secondary PV arrows, destination-square classification badges, and crisp vector-drawn pieces.
  - Tap-to-move and drag-and-drop piece interaction, custom sideline exploration from any ply, and an optional **Play vs Stockfish** mode.
- **External PGN Parser & Android Share Integration**:
  - Parses PGN exports and share payloads from Chess.com, Lichess, and standard `.pgn` files (`[%clk ...]`, `[%eval ...]`, nested `(...)` variations, `$N` NAGs, inline `!!`/`??`/`!?`, custom `[FEN]`, and multi-game PGN streams).
  - Registers Android `ACTION_SEND` and `ACTION_VIEW` intent filters plus clipboard paste and `.pgn` file picker.
- **Local Stockfish Packaging (Public Release Drop-In)**:
  - `engines/` accepts Stockfish in its publicly distributed forms (`.tar.gz`, `.tgz`, `.tar`, `.zip`, or raw ELF executables).
  - The Gradle `prepareStockfishEngine` task streams the archive, inspects ELF headers (`e_machine`) to identify target ABIs (`arm64-v8a`, `armeabi-v7a`, `x86_64`, `x86`), and stages `libstockfish.so` into `jniLibs` with `useLegacyPackaging = true` and `android:extractNativeLibs="true"` so Android 10–15+ can execute Stockfish directly from `nativeLibraryDir`.

## Packaging a New Stockfish Release

1. Download the official Android release from [Stockfish Downloads](https://stockfishchess.org/download/) or [official-stockfish/Stockfish Releases](https://github.com/official-stockfish/Stockfish/releases) (e.g., `stockfish-android-arm64-universal.tar.gz`, `stockfish-android-armv7-neon.tar.gz`).
2. Place the archive (or extracted executable) inside the `engines/` folder.
3. Build the Android APK (`./gradlew assembleDebug` or `gradle assembleDebug`).
