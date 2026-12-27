#!/usr/bin/env bash
set -euo pipefail

APK_SRC="${1:-TelevizoPremium.apk}"
OUT="TelevizoPremium-API19.apk"
WORK="$(pwd)/.build"
TOOLS="$(pwd)/.tools"

rm -rf "$WORK"
mkdir -p "$WORK" "$TOOLS"

dl() { [ -f "$TOOLS/$1" ] || curl -sSL -o "$TOOLS/$1" "$2"; }
dl baksmali.jar    https://repo1.maven.org/maven2/org/smali/baksmali/2.5.2/baksmali-2.5.2.jar
dl smali.jar       https://repo1.maven.org/maven2/org/smali/smali/2.5.2/smali-2.5.2.jar
dl dexlib2.jar     https://repo1.maven.org/maven2/org/smali/dexlib2/2.5.2/dexlib2-2.5.2.jar
dl util.jar        https://repo1.maven.org/maven2/org/smali/util/2.5.2/util-2.5.2.jar
dl guava.jar       https://repo1.maven.org/maven2/com/google/guava/guava/27.1-android/guava-27.1-android.jar
dl jcommander.jar  https://repo1.maven.org/maven2/com/beust/jcommander/1.64/jcommander-1.64.jar
dl failureaccess.jar https://repo1.maven.org/maven2/com/google/guava/failureaccess/1.0.1/failureaccess-1.0.1.jar
dl jsr305.jar      https://repo1.maven.org/maven2/com/google/code/findbugs/jsr305/3.0.2/jsr305-3.0.2.jar
dl antlr-runtime.jar https://repo1.maven.org/maven2/org/antlr/antlr-runtime/3.5.2/antlr-runtime-3.5.2.jar
dl r8.jar          https://dl.google.com/dl/android/maven2/com/android/tools/r8/8.2.42/r8-8.2.42.jar
dl multidex.aar    https://dl.google.com/dl/android/maven2/androidx/multidex/multidex/2.0.1/multidex-2.0.1.aar
dl android19.jar   https://raw.githubusercontent.com/Sable/android-platforms/master/android-19/android.jar

DEPS="$TOOLS/dexlib2.jar:$TOOLS/util.jar:$TOOLS/guava.jar:$TOOLS/jcommander.jar:$TOOLS/failureaccess.jar:$TOOLS/jsr305.jar:$TOOLS/antlr-runtime.jar"

# --- unpack input apk ---
mkdir -p "$WORK/apk"
unzip -q "$APK_SRC" -d "$WORK/apk"

# --- 1) patch manifest: minSdk 21 -> 19 ---
node scripts/patch_manifest.js "$WORK/apk/AndroidManifest.xml"

# --- 2) disassemble dex ---
mkdir -p "$WORK/smali1" "$WORK/smali2"
java -cp "$TOOLS/baksmali.jar:$DEPS" org.jf.baksmali.Main d "$WORK/apk/classes.dex"  -o "$WORK/smali1"
java -cp "$TOOLS/baksmali.jar:$DEPS" org.jf.baksmali.Main d "$WORK/apk/classes2.dex" -o "$WORK/smali2"

# --- 3) build androidx.multidex dex -> smali ---
mkdir -p "$WORK/md"
unzip -q -o "$TOOLS/multidex.aar" classes.jar -d "$WORK/md"
mkdir -p "$WORK/md/dex"
java -cp "$TOOLS/r8.jar" com.android.tools.r8.D8 --min-api 19 --output "$WORK/md/dex" "$WORK/md/classes.jar"
ls -la "$WORK/md/dex"
mkdir -p "$WORK/smali_md"
java -cp "$TOOLS/baksmali.jar:$DEPS" org.jf.baksmali.Main d "$WORK/md/dex/classes.dex" -o "$WORK/smali_md"
cp -r "$WORK/smali_md/"* "$WORK/smali1/"

# --- 3b) build crash logger (tvz.CrashLog) into main dex ---
mkdir -p "$WORK/crashcls" "$WORK/crash_dex" "$WORK/smali_crash"
javac --release 8 -nowarn -cp "$TOOLS/android19.jar" -d "$WORK/crashcls" scripts/CrashLog.java
jar cf "$WORK/crash.jar" -C "$WORK/crashcls" .
java -cp "$TOOLS/r8.jar" com.android.tools.r8.D8 --min-api 19 --output "$WORK/crash_dex" "$WORK/crash.jar"
java -cp "$TOOLS/baksmali.jar:$DEPS" org.jf.baksmali.Main d "$WORK/crash_dex/classes.dex" -o "$WORK/smali_crash"
cp -r "$WORK/smali_crash/"* "$WORK/smali1/"

# --- 4) move MyApplication into main dex + extend MultiDexApplication ---
MV="$WORK/smali2/com/ottplay/ottplay/MyApplication.smali"
if [ ! -f "$MV" ]; then
  echo "ERROR: MyApplication.smali not found at $MV"
  exit 1
fi
mkdir -p "$WORK/smali1/com/ottplay/ottplay"
cp "$MV" "$WORK/smali1/com/ottplay/ottplay/MyApplication.smali"
rm "$MV"
sed -i 's#^\.super Landroid/app/Application;#.super Landroidx/multidex/MultiDexApplication;#' "$WORK/smali1/com/ottplay/ottplay/MyApplication.smali"
grep -n '^\.super' "$WORK/smali1/com/ottplay/ottplay/MyApplication.smali"
sed -i 's#^\.method public onCreate()V#.method public onCreateOrig()V#' "$WORK/smali1/com/ottplay/ottplay/MyApplication.smali"
grep -q '^\.method public onCreateOrig()V' "$WORK/smali1/com/ottplay/ottplay/MyApplication.smali" || { echo "ERROR: onCreate rename failed"; exit 1; }
cat scripts/attach_patch.smali >> "$WORK/smali1/com/ottplay/ottplay/MyApplication.smali"
cat scripts/oncreate_wrapper.smali >> "$WORK/smali1/com/ottplay/ottplay/MyApplication.smali"

# --- 5) reassemble dex ---
java -cp "$TOOLS/smali.jar:$DEPS" org.jf.smali.Main a "$WORK/smali1" -o "$WORK/apk/classes.dex"
java -cp "$TOOLS/smali.jar:$DEPS" org.jf.smali.Main a "$WORK/smali2" -o "$WORK/apk/classes2.dex"

# --- 6) repack without old signatures ---
rm -rf "$WORK/apk/META-INF"
( cd "$WORK/apk" && zip -q -r -X "$WORK/unsigned.apk" . )

# --- 7) sign v1 (Android 4.4 compatible) ---
keytool -genkeypair -keystore "$WORK/debug.keystore" -storepass android -alias androiddebugkey -keypass android -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=Android Debug,O=Android,C=US" >/dev/null 2>&1
jarsigner -sigalg SHA256withRSA -digestalg SHA-256 -keystore "$WORK/debug.keystore" -storepass android -keypass android "$WORK/unsigned.apk" androiddebugkey
mv "$WORK/unsigned.apk" "$OUT"
ls -la "$OUT"
echo "DONE: $OUT"
