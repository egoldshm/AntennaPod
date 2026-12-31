#!/bin/bash
mkdir -p emulator-output
adb logcat -c
./gradlew :app:connectedPlayDebugAndroidTest \
    -Pandroid.testInstrumentationRunnerArguments.class=de.test.antennapod.ui.PersonalQueuesTest,de.test.antennapod.ui.QueueFragmentTest
result=$?
adb logcat -d > emulator-output/logcat.txt
for name in $(adb shell ls /data/local/tmp | tr -d '\r' | grep png); do
    adb pull "/data/local/tmp/$name" emulator-output/
done
exit $result
