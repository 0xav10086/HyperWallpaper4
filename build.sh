#!/usr/bin/env bash
set -euo pipefail

HERE="$(cd "$(dirname "$0")" && pwd)"
ROOT="$HERE/module"

# Tool locations can be overridden from the environment:
#   TOOLS=/path/to/tools ./build.sh
#   JAVA_HOME=/path/to/jdk ANDROID_JAR=/path/to/android.jar \
#   BUILD_TOOLS=/path/to/build-tools LIBXPOSED=/path/to/libxposed/classes.jar ./build.sh
TOOLS="${TOOLS:-$HOME/tools}"
JAVA_HOME="${JAVA_HOME:-$TOOLS/jdk-21.0.13.1+2}"
ANDROID_JAR="${ANDROID_JAR:-$TOOLS/platform36/android-36/android.jar}"
BUILD_TOOLS="${BUILD_TOOLS:-$TOOLS/android-16}"
LIBXPOSED="${LIBXPOSED:-$TOOLS/libxposed-api-102/classes.jar}"

for required in \
    "$JAVA_HOME/bin/javac" \
    "$ANDROID_JAR" \
    "$BUILD_TOOLS/d8" \
    "$BUILD_TOOLS/aapt2" \
    "$BUILD_TOOLS/zipalign" \
    "$BUILD_TOOLS/apksigner" \
    "$LIBXPOSED"; do
    if [ ! -e "$required" ]; then
        echo "missing build dependency: $required" >&2
        echo "set TOOLS / JAVA_HOME / ANDROID_JAR / BUILD_TOOLS / LIBXPOSED accordingly" >&2
        exit 1
    fi
done

export JAVA_HOME
export PATH="$JAVA_HOME/bin:$PATH"

cd "$ROOT"
rm -rf classes dexout apk unsigned.apk aligned.apk wallpaper4-poc.apk
mkdir -p classes dexout apk/META-INF/xposed

javac --release 17 \
    -classpath "$ANDROID_JAR:$LIBXPOSED" \
    -d classes \
    $(find src -name '*.java')

jar cf classes.jar -C classes .

"$BUILD_TOOLS/d8" --release --min-api 33 \
    --lib "$ANDROID_JAR" \
    --classpath "$LIBXPOSED" \
    --output dexout classes.jar

"$BUILD_TOOLS/aapt2" link -o unsigned.apk \
    -I "$ANDROID_JAR" \
    --manifest AndroidManifest.xml \
    --min-sdk-version 33 \
    --target-sdk-version 36 \
    --version-code 1 \
    --version-name 0.1

cp dexout/classes.dex apk/
cp resources/META-INF/xposed/* apk/META-INF/xposed/
(cd apk && zip -q -r ../unsigned.apk classes.dex META-INF)

"$BUILD_TOOLS/zipalign" -f 4 unsigned.apk aligned.apk

if [ ! -f debug.keystore ]; then
    keytool -genkeypair -keystore debug.keystore \
        -storepass android -keypass android \
        -alias androiddebugkey -keyalg RSA -keysize 2048 -validity 10000 \
        -dname "CN=Android Debug,O=Android,C=US" >/dev/null 2>&1
fi

"$BUILD_TOOLS/apksigner" sign \
    --ks debug.keystore \
    --ks-pass pass:android \
    --key-pass pass:android \
    --out wallpaper4-poc.apk aligned.apk

ls -lh wallpaper4-poc.apk
