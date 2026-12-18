#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
build=android/build
jar="$build/toolchain/json.jar"
mkdir -p "$build/toolchain" "$build/check"
if [[ ! -f "$jar" ]]; then
  curl -fsSL https://repo.maven.apache.org/maven2/org/json/json/20250517/json-20250517.jar -o "$jar"
fi
echo "3ea61b2a06e31edf1c91134fe9106b0ebb16628be169f3db75bc7a2b06b45796  $jar" | sha256sum -c
compiler=(javac)
if ! command -v javac >/dev/null; then
  echo "05cc22a24e7982970f63a405fc6c820bc80b806f27f3c5a6236fc475f8f7152b  $build/toolchain/ecj.jar" | sha256sum -c
  compiler=(java -jar "$build/toolchain/ecj.jar" -11)
fi
"${compiler[@]}" -encoding UTF-8 -cp "$jar" -d "$build/check" android/app/src/in/vaibbhubb/workout/{InputValues,SyncRecords,ProgressMetrics,DailyTrends,SessionPlan,SessionCatalog,DailyExerciseChoices,TrainingCards,PhotoConsent,EndpointConfig}.java android/tests/*.java
export WORKOUT_TEST_CLASSES="$PWD/$build/check:$PWD/$jar"
for test in LogicChecks SyncChecks PhotoConsentChecks; do
  java -cp "$WORKOUT_TEST_CLASSES" in.vaibbhubb.workout."$test"
done
node --test cloud/tests/*.test.mjs
python3 android/tests/check-triggers.py
