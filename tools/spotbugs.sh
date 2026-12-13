#!/bin/sh
# Static bug scan of the compiled launcher (run ./build.sh first). Needs SpotBugs 4.8+ in ../spotbugs.
cd "$(dirname "$0")/.." || exit 1
java -jar ../spotbugs/spotbugs-4.8.6/lib/spotbugs.jar -textui -effort:max -low \
  -auxclasspath ../tools/ap/android-34/android.jar \
  -exclude tools/spotbugs-exclude.xml build/classes
