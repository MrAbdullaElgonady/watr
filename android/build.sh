#!/bin/bash
# بناء APK لـ وتر من غير Gradle (aapt2 + javac + d8 + apksigner)
set -e
cd "$(dirname "$0")"
SDK="${ANDROID_SDK_ROOT:-${ANDROID_HOME:-$HOME/sdk}}"
BT="$(ls -d $SDK/build-tools/* 2>/dev/null | sort -V | tail -1)"
PLAT="$(ls -d $SDK/platforms/android-* 2>/dev/null | sort -V | tail -1)/android.jar"
if [ -z "$JAVA_HOME" ]; then JAVA_HOME="$(ls -d $SDK/jdk-17* 2>/dev/null | head -1)"; export JAVA_HOME; fi
export PATH="$JAVA_HOME/bin:$BT:$PATH"
VC="${VERSION_CODE:-1}"
VN="${VERSION_NAME:-1.0}"

if [ ! -d libs ] && [ -f ./fetch-libs.sh ]; then bash ./fetch-libs.sh; fi
rm -rf build out
mkdir -p build/res build/gen build/classes build/dex out app/src/main/assets
rm -rf app/src/main/assets/ui
cp -r ../ui app/src/main/assets/ui

aapt2 compile --dir app/src/main/res -o build/res/res.zip
LIBS_CP=""
EXTRA_PKGS=""
if [ -d libs ]; then
  LIBS_CP="$(ls libs/*.jar 2>/dev/null | tr '\n' ':')"
fi
if [ -d libs-res ] && [ -n "$(ls -A libs-res 2>/dev/null)" ]; then
  aapt2 compile --dir libs-res -o build/res/libres.zip
  EXTRA_PKGS="--extra-packages androidx.media3.exoplayer"
fi
aapt2 link -o build/unsigned.apk -I "$PLAT" \
  --manifest app/src/main/AndroidManifest.xml -R build/res/res.zip \
  $([ -f build/res/libres.zip ] && echo "-R build/res/libres.zip") $EXTRA_PKGS \
  --java build/gen --min-sdk-version 24 --target-sdk-version 34 \
  -A app/src/main/assets --version-code "$VC" --version-name "$VN" --auto-add-overlay

javac -nowarn -encoding UTF-8 -source 8 -target 8 -bootclasspath "$PLAT" -classpath "$PLAT:$LIBS_CP" \
  -d build/classes $(find build/gen app/src/main/java -name '*.java' ! -name 'Diag.java' ! -name 'Library.java' ! -name 'MediaServer.java')

d8 --lib "$PLAT" --release --min-api 24 --output build/dex $(find build/classes -name '*.class') $([ -d libs ] && ls libs/*.jar 2>/dev/null)

cp build/unsigned.apk build/unaligned.apk
(cd build && zip -q -j unaligned.apk dex/classes.dex)
zipalign -f 4 build/unaligned.apk build/aligned.apk

KS="${WATR_KEYSTORE:-app/watr.keystore}"
if [ ! -f "$KS" ]; then
  echo "signing keystore not found at $KS — set WATR_KEYSTORE or provide app/watr.keystore" >&2
  exit 1
fi

apksigner sign --ks "$KS" --ks-pass env:KEYSTORE_PASSWORD --key-pass env:KEY_PASSWORD \
  --ks-key-alias "${KEY_ALIAS:-watr}" --v1-signing-enabled true --v2-signing-enabled true \
  --out out/Watr.apk build/aligned.apk
apksigner verify --print-certs out/Watr.apk | head -4
ls -l out/Watr.apk
