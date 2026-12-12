#!/usr/bin/env bash
set -euo pipefail
bt=${BT:-$ANDROID_HOME/build-tools/36.0.0}
sdk=${SDK_JAR:-$ANDROID_HOME/platforms/android-36/android.jar}
out=$(mktemp -d)
mkdir "$out/classes"
"$bt/aapt2" compile --dir res -o "$out/res.zip"
"$bt/aapt2" link -I "$sdk" --manifest AndroidManifest.xml --java "$out" -o "$out/base.apk" "$out/res.zip"
java -m jdk.compiler/com.sun.tools.javac.Main -source 11 -target 11 -Xlint:-options -encoding UTF-8 -cp "$sdk" -d "$out/classes" src/*.java "$out/app/svs/pettracker/R.java"
"$bt/d8" --min-api 30 --lib "$sdk" --output "$out" "$out"/classes/app/svs/pettracker/*.class
(cd "$out" && zip -q -0 base.apk classes.dex)
"$bt/zipalign" -f 4 "$out/base.apk" "$out/aligned.apk"
key=${KEYSTORE:-$HOME/.android/svs.jks}
mkdir -p "$(dirname "$key")"
if [[ ! -f "$key" ]]; then
  keytool -genkeypair -keystore "$key" -alias svs -keyalg RSA -keysize 3072 -validity 10000 -storepass android -dname "CN=SvS Pet Tracker"
fi
"$bt/apksigner" sign --ks "$key" --ks-pass pass:android --out SvS-Pet-Tracker.apk "$out/aligned.apk"
"$bt/apksigner" verify --verbose SvS-Pet-Tracker.apk
