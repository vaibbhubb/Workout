#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")/.."
sdk="${ANDROID_HOME:-../.money-build-tools/sdk}"
bt="$sdk/build-tools/36.0.0"
android="$sdk/platforms/android-36.1/android.jar"
test -f "$android"
for p in aapt2 d8 zipalign apksigner; do test -x "$bt/$p"; done
umask 077
mkdir -p build/{gen,classes,dex} dist .signing
if [[ ! -f .signing/workout.jks ]]; then
    [[ ! -f .signing/pass ]]
    openssl rand -hex 24 > .signing/pass
    keytool -genkeypair -keystore .signing/workout.jks -storetype PKCS12 \
      -storepass:file .signing/pass -keypass:file .signing/pass -alias workout-personal \
      -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=Workout Personal" >/dev/null
fi
"$bt/aapt2" compile --dir app/res -o build/resources.zip
"$bt/aapt2" link -I "$android" --manifest app/AndroidManifest.xml \
  --java build/gen build/resources.zip -A app/assets -o build/workout-res.apk
find app/src build/gen -name '*.java' > build/sources.txt
if command -v javac >/dev/null; then
  javac -encoding UTF-8 -proc:none -source 8 -target 8 -bootclasspath "$android:$bt/core-lambda-stubs.jar" -d build/classes @build/sources.txt
else
  mkdir -p build/toolchain
  ecj=build/toolchain/ecj.jar
  if [[ ! -f "$ecj" ]]; then
    curl -fLsS https://repo.maven.apache.org/maven2/org/eclipse/jdt/ecj/3.40.0/ecj-3.40.0.jar -o "$ecj"
  fi
  echo "05cc22a24e7982970f63a405fc6c820bc80b806f27f3c5a6236fc475f8f7152b  $ecj" | sha256sum -c
  java -jar "$ecj" -1.8 -encoding UTF-8 -proc:none -bootclasspath "$android:$bt/core-lambda-stubs.jar" -d build/classes @build/sources.txt
fi
find build/classes -name '*.class' > build/classes.txt
"$bt/d8" --release --min-api 26 --lib "$android" --output build/dex @build/classes.txt
cp build/workout-res.apk build/workout-unaligned.apk
(cd build/dex && zip -q -u ../workout-unaligned.apk classes.dex)
"$bt/zipalign" -p -f 4 build/workout-unaligned.apk build/workout-aligned.apk
"$bt/apksigner" sign --ks .signing/workout.jks --ks-type PKCS12 --ks-key-alias workout-personal \
 --ks-pass file:.signing/pass --out dist/Workout.apk build/workout-aligned.apk
"$bt/apksigner" verify --verbose dist/Workout.apk
"$bt/zipalign" -c -p 4 dist/Workout.apk
