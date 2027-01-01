#!/bin/bash
mkdir -p emulator-output
adb logcat -c
./gradlew :app:connectedPlayDebugAndroidTest \
    -Pandroid.testInstrumentationRunnerArguments.class=de.test.antennapod.ui.PersonalQueuesTest,de.test.antennapod.ui.EmptyHomeTest,de.test.antennapod.ui.SearchScopeTest,de.test.antennapod.ui.NavigationDrawerTest,de.test.antennapod.ui.BottomNavigationTest,de.test.antennapod.ui.QueueFragmentTest
result=$?
adb shell rm -f "/data/local/tmp/*.png"
adb shell wm size 1080x2400
adb shell wm density 420
./gradlew :app:connectedPlayDebugAndroidTest \
    -Pandroid.testInstrumentationRunnerArguments.class=de.test.antennapod.ui.ScreenshotsTest,de.test.antennapod.ui.HebrewTranscriptScreenTest \
    || echo "::warning::Taking screenshots did not finish"
adb logcat -d > emulator-output/logcat.txt
for name in $(adb shell ls /data/local/tmp | tr -d '\r' | grep png); do
    adb pull "/data/local/tmp/$name" emulator-output/
done
grep -E "FATAL EXCEPTION|AndroidRuntime" emulator-output/logcat.txt | head -60
grep -A40 "<failure" -r app/build/outputs/androidTest-results | head -80
exit $result
