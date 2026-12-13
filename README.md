# Brilliant Analyser (Offline Android Chess Review + Stockfish)

An offline Android chess game review, live MultiPV analysis, and screenshot board scanner built with Kotlin, Jetpack Compose, a pure-Kotlin chess rules & SEE engine, an external-site PGN parser, and local Stockfish UCI packaging.

## Features

- **Chess.com-Style Move Classification & Tactical Coach**:
  - **Brilliant (`!!`)**, **Great (`!`)**, **Best (`★`)**, **Excellent (`✓`)**, **Good (`✓`)**, **Book (`📖`)**, **Inaccuracy (`?!`)**, **Mistake (`?`)**, **Miss (`✕`)**, and **Blunder (`??`)** backed by Stockfish WDL probabilities (with logistic centipawn fallback) and Static Exchange Evaluation (SEE).
  - Deterministic PV-backed tactical & positional coach explanations (forks, pins, skewers, discovered attacks, removing/overloading defenders, back-rank mates, passed pawns, king safety).
  - Per-side **Accuracy %**, phase accuracy breakdown, interactive evaluation graph, key moments list, and animated PV demonstration ("Show").
- **Real-Time MultiPV Analysis & Configurable Engine**:
  - Animated evaluation bar, live MultiPV candidate lines panel (1–3 lines with eval, depth, WDL bar, and tap-to-play), best/secondary PV arrows, and optional **Infinite Live Analysis**.
  - Configurable **Search Depth (d10–d20)**, **Threads**, **Hash (MB)**, **MultiPV**, and **Play vs Stockfish** strength (`UCI_Elo` / `UCI_LimitStrength`), persisted locally.
  - Full game move history (`position fen ... moves ...`) sent to Stockfish for accurate threefold-repetition awareness.
- **Offline 2D Screenshot Board Scanner**:
  - Auto-detects 8×8 boards in Chess.com / Lichess / 2D screenshots, with manual square crop, 64-square template recognition, interactive position editor, and strict FEN legality validation.
- **Chess.com & Lichess Game Sync (Free Public API)**:
  - Connects public Chess.com and Lichess usernames (no login or paid plan required) to sync recent played games directly into the offline Saved Games library with automatic deduplication, perspective auto-flip, and cached Stockfish review preservation.
  - Also supports pasting or sharing Lichess & Chess.com game URLs directly into the app.
- **PGN Import, Export, Share & Offline Saved Games**:
  - Imports PGN text/files via clipboard, Storage Access Framework, and Android `ACTION_SEND` / `ACTION_VIEW` intents (Chess.com, Lichess, multi-game PGNs, nested variations, `[%clk]`, `[%eval]`, NAGs).
  - One-tap **Copy FEN**, **Copy PGN**, **Share PGN**, and **Share Game Report**.
  - Offline Saved Games library with search, source filters (All / Online / PGN / Scans), and **cached Game Review persistence** so reopening reviewed games restores accuracy & classifications instantly.
- **Luxury Appearance & Procedural Audio**:
  - 7 procedural board finishes, 5 sculpted vector piece sets, physics move animations, expressive coach avatar, and 4 synthesized PCM soundscapes.

## Packaging a Stockfish Release

1. Download official Android builds from [Stockfish Downloads](https://stockfishchess.org/download/) or [official-stockfish/Stockfish Releases](https://github.com/official-stockfish/Stockfish/releases) (e.g., `stockfish-android-arm64-universal.tar.gz`, `stockfish-android-armv7-neon.tar.gz`).
2. Drop the archives (or raw ELF binaries) into `engines/`.
3. Build with the committed Gradle wrapper:
   ```bash
   ./gradlew testDebugUnitTest
   ./gradlew assembleDebug
   ```
4. For Play Store release builds (with R8 shrinking, v1+v2+v3 signing, & strict Stockfish verification):
   ```bash
   ./gradlew bundleRelease -PSTRICT_STOCKFISH=true -PVERSION_CODE=10108 -PVERSION_NAME=1.1.8
   ```
   Optional signing environment variables for release artifacts: `KEYSTORE_PATH`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`.

## Installing from GitHub Releases & Play Protect Verification

- **Recommended APK:** Download `brilliant-analyser-vX.Y.Z-arm64-v8a.apk` for modern 64-bit Android devices (`armeabi-v7a` for 32-bit devices, or `universal` for all ABIs) and verify the file hash against `SHA256SUMS.txt`.
- **Official Release Signing Certificate (SHA-256):**
  `64:B0:10:AE:68:F5:20:68:4F:99:2F:31:C3:0A:53:D3:06:62:86:84:4C:32:57:D5:41:D8:84:5D:21:99:3E:14`
- **Google Play Protect ("unrecognized developer") on first sideload:**
  When sideloading an open-source APK outside Google Play for the first time with a new signing certificate, Play Protect may display *"Play Protect hasn't seen an app from this developer before"*. Verify the SHA-256 checksum on the GitHub Release page, then tap **More details → Install anyway**. Because releases are signed with a persistent release keystore (APK Signature Scheme v1 + v2 + v3), subsequent updates install directly in-place without uninstalling or losing saved games. If upgrading from an older debug-signed build (`v1.0.x`–`v1.1.1`), uninstall the debug-signed copy once first.
- **Zero-prompt install options:**
  - **ADB (development/personal devices):** `adb install -r brilliant-analyser-vX.Y.Z-arm64-v8a.apk`
  - **Google Developer Registration:** Register the package name and signing key via Google's **Android Developer Console** (free Limited Distribution for up to 50 authorized devices, or Full Distribution) or distribute via **Google Play Console** (Internal Testing / Production).

## License & Stockfish Attribution (GPLv3)

This project is licensed under the **GNU General Public License v3.0 (GPL-3.0)** — see [LICENSE](LICENSE).

Release builds package unmodified official Android binaries of **Stockfish** (Copyright © 2004–2026 The Stockfish developers), licensed under **GPL-3.0**:
- Upstream repository: https://github.com/official-stockfish/Stockfish
- Packaged release: `sf_19` (Stockfish 19, commit `edb0d9db6731067ec50ce619ff372b463bc4dd5d`)
- Full license text and attribution notices are bundled inside the APK (`assets/licenses/GPL-3.0.txt`, `assets/licenses/STOCKFISH_NOTICE.txt`) and accessible in-app via **Settings → Open-Source Licenses (GPLv3)**.
