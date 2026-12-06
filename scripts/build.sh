#!/usr/bin/env bash
# Builds the Java DD APK without Gradle: fetch -> aapt2 -> javac -> d8 -> zipalign -> apksigner.
#
# Required environment:
#   JAVA_HOME      a JDK 17
#   ANDROID_JAR    e.g. $ANDROID_HOME/platforms/android-35/android.jar
#   BUILD_TOOLS    e.g. $ANDROID_HOME/build-tools/34.0.0
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
: "${JAVA_HOME:?set JAVA_HOME to a JDK 17}"
: "${ANDROID_JAR:?set ANDROID_JAR to android.jar}"
: "${BUILD_TOOLS:?set BUILD_TOOLS to a build-tools directory}"

DEPS="${DEPS:-$ROOT/deps}"
BUILD="$ROOT/build"
OUT="${OUT:-$ROOT/java-dd-1.0.apk}"
KEYSTORE="${KEYSTORE:-$ROOT/keystore/java-dd.jks}"
KS_PASS="${KS_PASS:-javadd-signing}"
MIN_SDK=26
TARGET_SDK=35

export PATH="$JAVA_HOME/bin:$PATH"
for tool in zip unzip patch keytool; do
  command -v "$tool" >/dev/null || { echo "error: '$tool' is required" >&2; exit 1; }
done

echo "[0/7] fetching engine source and dependencies"
bash "$ROOT/scripts/fetch-engine.sh"
bash "$ROOT/scripts/fetch-deps.sh"

rm -rf "$BUILD"
mkdir -p "$BUILD"/{classes-engine,classes-app,gen,res,dex} "$(dirname "$KEYSTORE")"

# The launcher icon is generated (the repo carries no binary assets).
if [ ! -f "$ROOT/app/res/mipmap-xxhdpi/ic_launcher.png" ]; then
  mkdir -p "$BUILD/icongen" "$ROOT/app/res/mipmap-xxhdpi"
  javac -d "$BUILD/icongen" "$ROOT/tools/IconGen.java"
  java -cp "$BUILD/icongen" IconGen "$ROOT/app/res/mipmap-xxhdpi/ic_launcher.png"
fi

# assets/transformers.txt is derived from the engine sources.
bash "$ROOT/scripts/gen-catalog.sh"

JARS=()
while IFS= read -r jar; do JARS+=("$jar"); done < <(find "$DEPS" -name '*.jar' ! -name 'javavm.jar' | sort)
DEPS_CP="$(printf '%s:' "${JARS[@]}")"

# java.* comes from the JDK (android.jar has no LambdaMetafactory stub), android.* from android.jar.
echo "[1/7] compiling engine"
javac -nowarn -source 8 -target 8 \
  -classpath "$DEPS_CP$DEPS/javavm.jar:$ANDROID_JAR" -d "$BUILD/classes-engine" \
  $(find "$ROOT/engine/src/main/java" -name '*.java')

echo "[2/7] compiling resources"
"$BUILD_TOOLS/aapt2" compile --dir "$ROOT/app/res" -o "$BUILD/res/resources.zip"

echo "[3/7] linking resources"
"$BUILD_TOOLS/aapt2" link -o "$BUILD/base.apk" \
  -I "$ANDROID_JAR" \
  --manifest "$ROOT/app/AndroidManifest.xml" \
  -A "$ROOT/app/assets" \
  --java "$BUILD/gen" \
  --min-sdk-version "$MIN_SDK" --target-sdk-version "$TARGET_SDK" \
  "$BUILD/res/resources.zip"

echo "[4/7] compiling app"
javac -nowarn -source 8 -target 8 \
  -classpath "$BUILD/classes-engine:$DEPS_CP:$ANDROID_JAR" -d "$BUILD/classes-app" \
  $(find "$ROOT/app/src" "$BUILD/gen" -name '*.java')

echo "[5/7] dexing"
# javavm ships shaded copies of ASM/guava/commons/jzlib; keep its own classes only,
# because the app provides those libraries at the versions the engine expects.
mkdir -p "$BUILD/javavm"
unzip -q "$DEPS/javavm.jar" -d "$BUILD/javavm"
rm -rf "$BUILD/javavm/org/objectweb" "$BUILD/javavm/com/google" \
       "$BUILD/javavm/org/apache" "$BUILD/javavm/com/jcraft" "$BUILD/javavm/META-INF"
(cd "$BUILD/javavm" && zip -qr "$BUILD/javavm-stripped.jar" .)

# d8 in build-tools 34 only takes jars, not class directories.
(cd "$BUILD/classes-engine" && zip -qr "$BUILD/engine.jar" .)
(cd "$BUILD/classes-app" && zip -qr "$BUILD/app.jar" .)

"$BUILD_TOOLS/d8" --min-api "$MIN_SDK" --lib "$ANDROID_JAR" --output "$BUILD/dex" \
  "$BUILD/engine.jar" "$BUILD/app.jar" "$BUILD/javavm-stripped.jar" "${JARS[@]}"

echo "[6/7] packaging"
cp "$BUILD/base.apk" "$BUILD/unaligned.apk"
(cd "$BUILD/dex" && zip -q -j "$BUILD/unaligned.apk" classes*.dex)
"$BUILD_TOOLS/zipalign" -f -p 4 "$BUILD/unaligned.apk" "$BUILD/aligned.apk"

echo "[7/7] signing"
if [ ! -f "$KEYSTORE" ]; then
  keytool -genkeypair -keystore "$KEYSTORE" -alias java-dd \
    -storepass "$KS_PASS" -keypass "$KS_PASS" \
    -keyalg RSA -keysize 2048 -validity 10000 \
    -dname "CN=Java DD, O=Java DD" >/dev/null 2>&1
fi
"$BUILD_TOOLS/apksigner" sign \
  --ks "$KEYSTORE" --ks-pass "pass:$KS_PASS" --key-pass "pass:$KS_PASS" \
  --min-sdk-version "$MIN_SDK" --out "$OUT" "$BUILD/aligned.apk"
"$BUILD_TOOLS/apksigner" verify --print-certs "$OUT"

echo
echo "built: $OUT"
