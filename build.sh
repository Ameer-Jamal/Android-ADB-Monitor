#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
umask 077
: "${ANDROID_JAR:?Set ANDROID_JAR to a platform android.jar (API 34+)}"
: "${D8_JAR:?Set D8_JAR to d8.jar or r8.jar}"
mkdir -p build/deps
for a in api provider shared aidl;do
    f="build/deps/$a.aar"
    if [[ ! -s "$f" ]];then
      curl -fsSL "https://repo.maven.apache.org/maven2/dev/rikka/shizuku/$a/13.1.5/$a-13.1.5.aar" -o "$f"
    fi
done
(cd build/deps && sha256sum -c ../../dependencies.sha256)
for a in api provider shared aidl;do unzip -p "build/deps/$a.aar" classes.jar >"build/deps/$a.jar";done
out=$(mktemp -d "$PWD/build/run.XXXXXXXX")
trap 'rm -r -- "$out"' EXIT
mkdir -p "$out/classes" "$out/dex" "$out/gen"
src=app/src/main
sed 's/<manifest /<manifest package="dev.ameer.debugmonitor" /' "$src/AndroidManifest.xml" >"$out/AndroidManifest.xml"
aapt2 compile --dir "$src/res" -o "$out/res.zip"
aapt2 link -I "$ANDROID_JAR" --min-sdk-version 30 --target-sdk-version 35 --version-code 2 --version-name 1.0.1 --java "$out/gen" --manifest "$out/AndroidManifest.xml" -A "$src/assets" -o "$out/base.apk" "$out/res.zip"
javac --release 8 -cp "$ANDROID_JAR:build/deps/*" -d "$out/classes" "$out/gen"/dev/ameer/debugmonitor/R.java "$src"/java/dev/ameer/debugmonitor/*.java
java -cp "$D8_JAR" com.android.tools.r8.D8 --min-api 30 --lib "$ANDROID_JAR" --output "$out/dex" "$out"/classes/dev/ameer/debugmonitor/*.class build/deps/*.jar
zip -q -j "$out/base.apk" "$out/dex/classes.dex"
zipalign -f 4 "$out/base.apk" build/unsigned.apk
if [[ -n "${DM_KEYSTORE:-}" ]];then
    apksigner sign --ks "$DM_KEYSTORE" --ks-pass "file:${DM_PASS_FILE:?}" --out build/DebugMonitor.apk build/unsigned.apk
    apksigner verify build/DebugMonitor.apk
fi
