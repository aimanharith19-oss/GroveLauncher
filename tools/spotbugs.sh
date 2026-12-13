#!/bin/sh
# Static bug scan of the compiled launcher (run ./build.sh first). Needs SpotBugs 4.8+ in ../spotbugs.
# No filter: every report is fixed in code. Only the aapt-generated R classes are left out of the scan.
cd "$(dirname "$0")/.." || exit 1
rm -rf build/scan && cp -r build/classes build/scan && find build/scan \( -name 'R.class' -o -name 'R$*.class' \) -delete
java -jar ../spotbugs/spotbugs-4.8.6/lib/spotbugs.jar -textui -effort:max -low \
  -auxclasspath ../tools/ap/android-34/android.jar build/scan
