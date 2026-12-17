#!/usr/bin/env bash
# Drives the signed release APK through the app's own UI on a booted emulator:
# opens it, opens a mushaf page, starts a recitation from the audio screen, then
# locks the screen and reads the notification shade and the media session before,
# during and after the lock. Every step leaves a screenshot or a dump in out/.
#
# Run by .github/workflows/release-audio.yml inside the emulator runner, as ONE
# shell: the runner gives each line of a workflow script its own shell, so shell
# variables and functions only survive inside a file like this one.
set -u

mkdir -p out

./gradlew :app:assembleRelease --no-daemon --stacktrace > out/gradle-release.log 2>&1
BUILD=$?
tail -5 out/gradle-release.log
if [ "$BUILD" -ne 0 ]; then
  echo "release build failed" > out/BUILD-FAILED.txt
  exit 1
fi

APK=app/build/outputs/apk/release/app-release.apk
ls -l "$APK" | tee out/apk.txt
sha256sum "$APK" | tee -a out/apk.txt

adb install -r "$APK" > out/install.txt 2>&1
cat out/install.txt
adb shell pm grant com.ahmed.quran android.permission.POST_NOTIFICATIONS
adb shell wm size 1233x2673
adb shell wm density 480
adb shell svc wifi enable
adb shell settings put global window_animation_scale 0
adb shell settings put global transition_animation_scale 0
adb shell settings put global animator_duration_scale 0
sleep 5

dump_ui() {
  adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1 || true
  adb pull /sdcard/ui.xml out/ui.xml >/dev/null 2>&1 || true
}

shot() {
  adb shell screencap -p /sdcard/s.png
  adb pull /sdcard/s.png "out/$1" >/dev/null 2>&1
}

tap_text() {
  dump_ui
  local coords
  coords=$(python3 scripts/find_node.py "$1" out/ui.xml || true)
  if [ -n "$coords" ]; then
    echo "tap $1 at $coords" | tee -a out/notes.txt
    adb shell input tap $coords
    return 0
  fi
  echo "no node for: $1" | tee -a out/notes.txt
  return 1
}

tap_desc() {
  dump_ui
  local coords
  coords=$(python3 scripts/find_desc.py "$1" "${2:-0}" out/ui.xml || true)
  if [ -n "$coords" ]; then
    echo "tap [$1] at $coords" | tee -a out/notes.txt
    adb shell input tap $coords
    return 0
  fi
  echo "no button described: $1" | tee -a out/notes.txt
  return 1
}

tap_nth() {
  dump_ui
  local coords
  coords=$(python3 scripts/find_nth.py "$1" "$2" out/ui.xml || true)
  if [ -n "$coords" ]; then
    echo "tap $2 of $1 at $coords" | tee -a out/notes.txt
    adb shell input tap $coords
    return 0
  fi
  echo "no node $2 for: $1" | tee -a out/notes.txt
  return 1
}

# 1. it installs and opens
adb shell am start -W -n com.ahmed.quran/.MainActivity > out/launch.txt 2>&1
cat out/launch.txt
sleep 12
shot release-home.png

# 2. a page renders
tap_text "المصحف" && sleep 12 && shot release-mushaf.png
dump_ui && cp out/ui.xml out/ui-mushaf.xml
adb shell input keyevent 4
sleep 4

# 3. the recitation screen: download Al-Fatiha, then start it
tap_text "التلاوة" && sleep 8 && shot release-audio.png
dump_ui && cp out/ui.xml out/ui-audio.xml
# Al-Fatiha is seven ayahs and finishes inside the lock, which leaves the later reads
# showing a clean end rather than a running player. Al-Baqarah is downloaded as well and
# played instead, so the recitation is still going when the screen goes off and when it
# is read again well after the lock.
tap_nth "تحميل" 0
sleep 4
tap_nth "تحميل" 1
for i in $(seq 1 60); do
  sleep 5
  dump_ui
  ready=$(python3 scripts/find_desc.py "تشغيل" 1 out/ui.xml || true)
  if [ -n "$ready" ]; then
    echo "both surahs downloaded after $((i * 5))s" | tee -a out/notes.txt
    break
  fi
  one=$(python3 scripts/find_desc.py "تشغيل" 0 out/ui.xml || true)
  if [ -z "$one" ]; then
    echo "still downloading at $((i * 5))s" | tee -a out/notes.txt
  fi
done
dump_ui && cp out/ui.xml out/ui-after-download.xml
shot release-audio-downloaded.png
# The second surah row's play button (Al-Baqarah). The top bar's label
# "لم يبدأ التشغيل" also holds the word تشغيل and is not clickable, so the button is
# found by its exact description.
tap_desc "تشغيل" 1
sleep 18
shot release-playing.png

# 4. what the system shows while it plays
adb shell dumpsys notification --noredact > out/notif-playing.txt
adb shell dumpsys media_session > out/media-playing.txt
adb shell dumpsys activity services com.ahmed.quran > out/service-playing.txt
echo "--- our media session while playing ---" | tee -a out/notes.txt
grep -A14 "com.ahmed.quran" out/media-playing.txt | head -40 | tee -a out/notes.txt
echo "--- notification while playing ---" | tee -a out/notes.txt
grep -A12 "pkg=com.ahmed.quran" out/notif-playing.txt | head -30 | tee -a out/notes.txt

# 5. lock the screen and read the same things twice
adb shell input keyevent 26
sleep 25
shot release-locked.png
adb shell dumpsys notification --noredact > out/notif-locked.txt
adb shell dumpsys media_session > out/media-locked-1.txt
adb shell dumpsys activity services com.ahmed.quran > out/service-locked.txt
sleep 30
adb shell dumpsys media_session > out/media-locked-2.txt
adb shell dumpsys notification --noredact > out/notif-locked-2.txt
echo "--- our media session while locked, first ---" | tee -a out/notes.txt
grep -A14 "com.ahmed.quran" out/media-locked-1.txt | head -30 | tee -a out/notes.txt
echo "--- our media session while locked, 15s later ---" | tee -a out/notes.txt
grep -A14 "com.ahmed.quran" out/media-locked-2.txt | head -30 | tee -a out/notes.txt
echo "--- notification while locked ---" | tee -a out/notes.txt
grep -A12 "pkg=com.ahmed.quran" out/notif-locked-2.txt | head -30 | tee -a out/notes.txt

# 6. unlock and see whether the recitation is still there
adb shell input keyevent 26
sleep 4
adb shell input keyevent 82
sleep 6
shot release-after-unlock.png
adb shell dumpsys media_session > out/media-after-unlock.txt
adb shell dumpsys audio > out/audio-after-unlock.txt
echo "--- our media session after unlock ---" | tee -a out/notes.txt
grep -A14 "com.ahmed.quran" out/media-after-unlock.txt | head -30 | tee -a out/notes.txt

adb logcat -d > out/logcat.txt
echo "--- crashes ---" | tee -a out/notes.txt
grep -cE "FATAL EXCEPTION" out/logcat.txt | tee -a out/notes.txt
grep -E "FATAL EXCEPTION|AndroidRuntime.*com.ahmed.quran|QuranPlaybackService|MediaSession" out/logcat.txt | tail -40 | tee -a out/notes.txt
exit 0
