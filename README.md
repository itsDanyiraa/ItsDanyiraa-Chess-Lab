# ItsDanyiraa Chess Lab (milestone 1)

## Build and install (no computer tools needed)
1. Unzip, then in your GitHub repository choose Add file > Upload files and drag in everything.
2. Hidden folders are often skipped. If `.github/workflows/android.yml` is missing, choose Add file > Create new file, type that path and paste the contents.
3. Open Actions > Android debug APK > Run workflow (or wait for the push build).
4. Open the finished run, download `ChessLab-debug-apk` under Artifacts, and unzip it.
5. Tap `app-debug.apk` on the phone and allow installs from that app. Samsung Auto Blocker (Settings > Security and privacy) may need to be off temporarily.

Each CI run signs with a new debug key, so uninstall the old version before installing a new one.

## Version 0.2
Check and checkmate warnings, last-move highlight, vibration (Off/Low/High), resign, auto-save.
The debug signing key is now fixed in `app/debug.keystore`. It is public in this repository, so only install APKs you built yourself.
Uninstall 0.1 once before installing 0.2.

## Status
Done: two players on one phone, tap-to-move, legal moves, castling, en passant, promotion,
draw detection, undo/redo, restart, flip, move list.

Remaining milestones:
2. Stockfish (GPLv3) built from source in CI, UCI controller, play as White/Black, difficulty, evaluation bar
3. Room database, saved games, PGN import/export, settings, stable signing key
4. Game review, training from mistakes, puzzles, progress
5. Home screen, drag-and-drop, piece themes, sound, tablet layout

## Licences
chesslib (Apache-2.0): https://github.com/bhlangonijr/chesslib
AndroidX / Jetpack Compose and Kotlin (Apache-2.0). JUnit 4 (EPL-1.0, tests only).

## Version 0.3: Chery Tina
Play the bundled Stockfish 18 offline (64-bit ARM phones). Stockfish is GPLv3; source: https://github.com/official-stockfish/Stockfish/tree/sf_18
The licence text is packaged in the APK as `assets/stockfish-GPLv3.txt`.
Replace `app/src/main/res/drawable/chery_tina.xml` with your own `chery_tina.png` for the portrait.

## Licences
**Original project:** Copyright (c) 2027 ItsDanyiraa Studio. All Rights Reserved. The original source code, design,
artwork, branding and assets are proprietary, subject to third-party rights. No permission to copy, modify,
redistribute, sublicense or commercially exploit them is given without prior written permission. See [LICENSE](LICENSE).

**Third-party components** are not owned by ItsDanyiraa Studio and keep their own licences: Stockfish 18 is
GPL-3.0-or-later; the other shipped libraries are Apache-2.0. See THIRD-PARTY-NOTICES, LICENSES/ and STOCKFISH-SOURCE/.
When you share the APK, share the stockfish-corresponding-source file from the same build with it.
