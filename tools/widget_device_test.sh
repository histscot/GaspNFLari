set -x
P=com.gaspari.gridiron.nfl
mkdir -p shots
adb install -r android/app/build/outputs/apk/debug/app-debug.apk
adb install -r android/app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
# 1. the real app, on a real Android WebView, must hand data to the widget
adb logcat -c
adb shell am start -W -n $P/.MainActivity
sleep 25
adb shell run-as $P cat shared_prefs/gridiron_widget.xml > shots/prefs.xml
adb exec-out screencap -p > shots/app.png
adb logcat -d | grep -iE "widget|Capacitor/Console|AndroidRuntime" | tail -60 > shots/app-log.txt
# 2. every widget state must inflate and draw
adb shell am instrument -w -e class $P.WidgetRenderTest $P.test/androidx.test.runner.AndroidJUnitRunner | tee shots/instrument.txt
adb pull /sdcard/Android/data/$P/files shots/render
adb logcat -d -s WIDGETTEST | tee shots/sizes.txt
adb shell wm density; adb shell wm size
grep -q "^OK (2 tests)" shots/instrument.txt && grep -q 'name="data"' shots/prefs.xml
