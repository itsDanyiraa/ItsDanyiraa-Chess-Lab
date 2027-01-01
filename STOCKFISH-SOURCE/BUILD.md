# Stockfish 18 as shipped in CT Chess Lab
Binary: stockfish-android-armv8.tar from release sf_18 (SHA-256 checked in .github/workflows/android.yml). Unmodified.
Source: stockfish-sf_18-src.tar.gz here, from that same package. No patches.
Networks (too large for this repository): run `sh ../scripts/net.sh` inside `src`, or take them from the
"stockfish-corresponding-source" build artifact.
Build with the Android NDK: `cd src && make -j build ARCH=armv8 COMP=ndk`
