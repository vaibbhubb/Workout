#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")/.."
base="$(pwd)"
output="$base/dist/Workout-1.5.1-preview.apk"
sdk="$(realpath "${ANDROID_HOME:-../.money-build-tools/sdk}")"
test -f "$base/.signing/workout.jks"
stage="$(mktemp -d "$base/build/preview.XXXXXX")"
trap 'rm -rf "$stage"' EXIT
cp -r app tools "$stage/"
ln -s "$base/.signing" "$stage/.signing"
mkdir -p "$stage/build/toolchain"
if [[ -f build/toolchain/ecj.jar ]];then ln -s "$base/build/toolchain/ecj.jar" "$stage/build/toolchain/ecj.jar";fi
cp tests/preview/FixtureActivity.java "$stage/app/src/in/vaibbhubb/workout/"
python - "$stage" <<'PY'
from pathlib import Path
import sys
base=Path(sys.argv[1])
m=base/'app/AndroidManifest.xml'
s=m.read_text().replace('package="in.vaibbhubb.workout"','package="in.vaibbhubb.workout.preview"')
s=s.replace('android:name=".WorkoutApp"','android:name="in.vaibbhubb.workout.WorkoutApp"')
s=s.replace('android:name=".MainActivity"','android:name="in.vaibbhubb.workout.FixtureActivity"')
s=s.replace('android:name=".CaptureProvider"','android:name="in.vaibbhubb.workout.CaptureProvider"')
s=s.replace('in.vaibbhubb.workout.capture','in.vaibbhubb.workout.preview.capture')
s=s.replace('android:label="Workout"','android:label="Workout · Sample data"')
s=s.replace('    <uses-permission android:name="android.permission.INTERNET" />\n','')
m.write_text(s)
j=base/'app/src/in/vaibbhubb/workout'
p=j/'MainActivity.java'
p.write_text(p.read_text().replace('package in.vaibbhubb.workout;','package in.vaibbhubb.workout;\nimport in.vaibbhubb.workout.preview.R;'))
p=j/'CaptureProvider.java'
p.write_text(p.read_text().replace('in.vaibbhubb.workout.capture','in.vaibbhubb.workout.preview.capture'))
PY
(cd "$stage"; ANDROID_HOME="$sdk" ./tools/build-apk.sh)
cp "$stage/dist/Workout.apk" "$output"
"$sdk/build-tools/36.0.0/aapt" dump badging "$output" | grep -E 'preview|FixtureActivity'
