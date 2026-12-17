#!/usr/bin/env bash
# Installs the published APK, taps the reader's play button, and waits for the app's own
# media session to say PLAYING. Writes the evidence to out/ either way.
set -uo pipefail

APK_URL="${APK_URL:-https://github.com/mugloomco-jpg/quran-app/releases/download/v1.0.9/mushafi-1.0.9.apk}"
mkdir -p out

curl -sSL "$APK_URL" -o out/published.apk
ls -l out/published.apk | tee out/apk.txt
sha256sum out/published.apk | tee -a out/apk.txt

adb install -r out/published.apk > out/install.txt 2>&1
cat out/install.txt
grep -q Success out/install.txt || { echo "install failed" >&2; exit 1; }
adb shell pm grant com.ahmed.quran android.permission.POST_NOTIFICATIONS >/dev/null 2>&1 || true
adb shell wm size 1233x2673 >/dev/null 2>&1
adb shell wm density 480 >/dev/null 2>&1
sleep 5

shot() { adb shell screencap -p /sdcard/s.png >/dev/null 2>&1; adb pull /sdcard/s.png "out/$1" >/dev/null 2>&1; }
dump() { adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1; adb pull /sdcard/ui.xml out/ui.xml >/dev/null 2>&1; }

tap_text() {
  dump
  local c
  c=$(python3 scripts/find_node.py "$1" out/ui.xml 2>/dev/null)
  if [ -n "$c" ]; then adb shell input tap $c; echo "tap $1 at $c" >> out/notes.txt; return 0; fi
  echo "no node for: $1" >> out/notes.txt
  return 1
}

tap_desc() {
  dump
  local c
  c=$(python3 scripts/find_desc.py "$1" 0 out/ui.xml 2>/dev/null)
  if [ -n "$c" ]; then adb shell input tap $c; echo "tap [$1] at $c" >> out/notes.txt; return 0; fi
  echo "no node described: $1" >> out/notes.txt
  return 1
}

# The reader hides its bar; its buttons are icons with content descriptions.
ensure_chrome() {
  local i
  for i in 1 2 3; do
    dump
    if grep -q 'content-desc="تشغيل التلاوة"' out/ui.xml; then return 0; fi
    adb shell input tap 616 1400
    sleep 2
  done
  return 1
}

adb shell am start -n com.ahmed.quran/.MainActivity >/dev/null 2>&1
sleep 10
tap_text "المصحف"
sleep 9
ensure_chrome
shot reader-before.png

tap_desc "تشغيل التلاوة"
sleep 5
shot reader-after-tap.png

playing=0
i=0
while [ $i -lt 24 ]; do
  adb shell dumpsys media_session > out/media-session.txt 2>&1
  if grep -q "com.ahmed.quran" out/media-session.txt && grep -q "state=PLAYING" out/media-session.txt; then
    playing=1
    break
  fi
  sleep 10
  i=$((i + 1))
done
echo "samples=$i playing=$playing" >> out/notes.txt
ensure_chrome
shot reader-final.png
grep -A8 "com.ahmed.quran" out/media-session.txt | grep -E "state=|description=" | head -8 >> out/notes.txt
if [ "$playing" = "0" ]; then
  adb logcat -d > out/logcat.txt 2>&1 || true
  grep -E "com\.ahmed\.quran|MushafiAudio|ExoPlayer|Media3|Download" out/logcat.txt | tail -80 > out/playback-log.txt || true
fi

adb logcat -d | grep -E "FATAL EXCEPTION|AndroidRuntime.*com.ahmed.quran" > out/crash.txt 2>/dev/null || true
if [ -s out/crash.txt ]; then cat out/crash.txt; exit 1; fi
echo "no crash" > out/crash-ok.txt
