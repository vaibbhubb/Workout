#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")/.."
sdk="${ANDROID_HOME:-../.money-build-tools/sdk}"
bt="$sdk/build-tools/36.0.0"
mkdir -p build/tests
if command -v javac >/dev/null; then
  javac -encoding UTF-8 -d build/tests app/src/in/vaibbhubb/workout/{InputValues,EndpointConfig}.java tests/LogicChecks.java
else
  java -jar build/toolchain/ecj.jar -11 -encoding UTF-8 -d build/tests app/src/in/vaibbhubb/workout/{InputValues,EndpointConfig}.java tests/LogicChecks.java
fi
java -cp build/tests in.vaibbhubb.workout.LogicChecks
"$bt/apksigner" verify dist/Workout.apk
"$bt/zipalign" -c -p 4 dist/Workout.apk
"$bt/aapt" dump badging dist/Workout.apk | grep -E "name='in.vaibbhubb.workout'|application-label:'Workout'|launchable-activity"
"$bt/aapt" dump xmltree dist/Workout.apk AndroidManifest.xml > build/manifest.txt
python - <<'PY'
import json, pathlib, zipfile
from PIL import Image
import re
with zipfile.ZipFile("dist/Workout.apk") as apk:
    assert apk.testzip() is None
    paths=set(apk.namelist())
    assert 'classes.dex' in paths
    routine=json.loads(apk.read('assets/routine.json'))
    assert len(routine)==6
    assert sum(len(d['exercises']) for d in routine.values())==28
    for day in routine.values():
        assert day['finisher']['items']
        for e in day['exercises']:
            img=e['img'];key=img[0] if isinstance(img,list) else 'hinge'
            for n in (0,1): assert f'assets/guides/{key}-{n}.jpg' in paths
    assert len([p for p in paths if p.startswith('assets/guides/')])==54
    videos=json.loads(apk.read('assets/videos.json'))
    exercises={e['name'] for d in routine.values() for e in d['exercises']}
    assert len(exercises)==27 and exercises<=videos.keys()
    assert all(re.fullmatch('[A-Za-z0-9_-]{11}',videos[name]) for name in exercises)
    assert 'assets/free-exercise-db-license.txt' in paths
    assert not [x for x in paths if '.jks' in x or 'pass' in x or 'environment' in x]
for img in pathlib.Path('app/assets/guides').glob('*.jpg'):
    with Image.open(img) as src:
        assert src.width<=440 and src.height<=350
text=pathlib.Path("build/manifest.txt").read_text()
assert 'android.permission.INTERNET' in text
assert 'android:allowBackup' in text and 'android:usesCleartextTraffic' in text
assert not any(p in text for p in ['android.permission.CAMERA','android.permission.READ_MEDIA_IMAGES','android.permission.READ_EXTERNAL_STORAGE','android.permission.ACCESS_FINE_LOCATION'])
print("Manifest, APK structure, offline routine, exercise assets and permission checks passed")
PY
jsonjar=build/toolchain/json.jar
mkdir -p build/toolchain
if [[ ! -f "$jsonjar" ]]; then
    curl -fLsS https://repo.maven.apache.org/maven2/org/json/json/20250517/json-20250517.jar -o "$jsonjar"
fi
echo "3ea61b2a06e31edf1c91134fe9106b0ebb16628be169f3db75bc7a2b06b45796  $jsonjar" | sha256sum -c
if command -v javac >/dev/null; then
  javac -encoding UTF-8 -classpath "$jsonjar" -d build/tests app/src/in/vaibbhubb/workout/{InputValues,SyncRecords,ProgressMetrics,DailyTrends,SessionPlan,SessionCatalog,DailyExerciseChoices,TrainingCards,PhotoConsent,EndpointConfig}.java tests/SyncChecks.java tests/PhotoConsentChecks.java
else
  java -jar build/toolchain/ecj.jar -11 -encoding UTF-8 -classpath "$jsonjar" -d build/tests app/src/in/vaibbhubb/workout/{InputValues,SyncRecords,ProgressMetrics,DailyTrends,SessionPlan,SessionCatalog,DailyExerciseChoices,TrainingCards,PhotoConsent,EndpointConfig}.java tests/SyncChecks.java tests/PhotoConsentChecks.java
fi
java -cp "build/tests:$jsonjar" in.vaibbhubb.workout.SyncChecks

! unzip -Z1 dist/Workout.apk | grep -i "fixture\|synthetic"
java -cp "build/tests:$jsonjar" in.vaibbhubb.workout.PhotoConsentChecks
python3 tests/check-triggers.py
