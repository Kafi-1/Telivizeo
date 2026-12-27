#!/usr/bin/env bash
set -euo pipefail

APK_SRC="${1:-TelevizoPremium.apk}"
OUT="TelevizoPremium-API19.apk"
WORK="$(pwd)/.build"
TOOLS="$(pwd)/.tools"

rm -rf "$WORK"
mkdir -p "$WORK" "$TOOLS"

# --- download tools ---
[ -f "$TOOLS/baksmali.jar" ] || curl -sSL -o "$TOOLS/baksmali.jar" https://repo1.maven.org/maven2/org/smali/baksmali/2.5.2/baksmali-2.5.2.jar
[ -f "$TOOLS/smali.jar" ]    || curl -sSL -o "$TOOLS/smali.jar"    https://repo1.maven.org/maven2/org/smali/smali/2.5.2/smali-2.5.2.jar
[ -f "$TOOLS/r8.jar" ]       || curl -sSL -o "$TOOLS/r8.jar"       https://dl.google.com/dl/android/maven2/com/android/tools/r8/8.2.42/r8-8.2.42.jar
[ -f "$TOOLS/multidex.aar" ] || curl -sSL -o "$TOOLS/multidex.aar" https://dl.google.com/dl/android/maven2/androidx/multidex/multidex/2.0.1/multidex-2.0.1.aar

# --- unpack input apk ---
mkdir -p "$WORK/apk"
unzip -q "$APK_SRC" -d "$WORK/apk"

# --- 1) patch manifest: minSdk 21 -> 19 ---
node scripts/patch_manifest.js "$WORK/apk/AndroidManifest.xml"

# --- 2) disassemble dex ---
mkdir -p "$WORK/smali1" "$WORK/smali2"
java -jar "$TOOLS/baksmali.jar" d "$WORK/apk/classes.dex"  -o "$WORK/smali1"
java -jar "$TOOLS/baksmali.jar" d "$WORK/apk/classes2.dex" -o "$WORK/smali2"

# --- 3) build androidx.multidex dex -> smali ---
mkdir -p "$WORK/md"
unzip -q -o "$TOOLS/multidex.aar" classes.jar -d "$WORK/md"
mkdir -p "$WORK/md/dex"
java -cp "$TOOLS/r8.jar" com.android.tools.r8.D8 --min-api 19 --output "$WORK/md/dex" "$WORK/md/classes.jar"
ls -la "$WORK/md/dex"
mkdir -p "$WORK/smali_md"
java -jar "$TOOLS/baksmali.jar" d "$WORK/md/dex/classes.dex" -o "$WORK/smali_md"
cp -r "$WORK/smali_md/"* "$WORK/smali1/"

# --- 4) move MyApplication into main dex + extend MultiDexApplication ---
MV="$WORK/smali2/com/ottplay/ottplay/MyApplication.smali"
if [ ! -f "$MV" ]; then
  echo "ERROR: MyApplication.smali not found at $MV"
  exit 1
fi
cp "$MV" "$WORK/smali1/com/ottplay/ottplay/MyApplication.smali"
rm "$MV"
sed -i 's#^\.super Landroid/app/Application;#.super Landroidx/multidex/MultiDexApplication;#' "$WORK/smali1/com/ottplay/ottplay/MyApplication.smali"
grep -n '^\.super' "$WORK/smali1/com/ottplay/ottplay/MyApplication.smali"

# --- 5) reassemble dex ---
java -jar "$TOOLS/smali.jar" a "$WORK/smali1" -o "$WORK/apk/classes.dex"
java -jar "$TOOLS/smali.jar" a "$WORK/smali2" -o "$WORK/apk/classes2.dex"

# --- 6) repack without old signatures ---
rm -rf "$WORK/apk/META-INF"
( cd "$WORK/apk" && zip -q -r -X "$WORK/unsigned.apk" . )

# --- 7) sign v1 (Android 4.4 compatible) ---
keytool -genkeypair -keystore "$WORK/debug.keystore" -storepass android -alias androiddebugkey -keypass android -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=Android Debug,O=Android,C=US" >/dev/null 2>&1
jarsigner -sigalg SHA256withRSA -digestalg SHA-256 -keystore "$WORK/debug.keystore" -storepass android -keypass android "$WORK/unsigned.apk" androiddebugkey
mv "$WORK/unsigned.apk" "$OUT"
ls -la "$OUT"
echo "DONE: $OUT"
