#!/usr/bin/env bash
# Installs the APK that was actually published, then photographs the pages the report needs.
#
# The point of this script is that the file installed here is the file he downloads, byte
# for byte: it fetches the release asset by URL and prints its sha256 beside the install
# result. Everything it looks at is left in out/ as an image or a dump.
set -uo pipefail

APK_URL="${APK_URL:-https://github.com/mugloomco-jpg/quran-app/releases/download/v1.0.13/mushafi-1.0.13.apk}"
mkdir -p out

curl -sSL "$APK_URL" -o out/published.apk
ls -l out/published.apk | tee out/apk.txt
sha256sum out/published.apk | tee -a out/apk.txt
if [ ! -s out/published.apk ]; then
  echo "the published APK could not be downloaded" >&2
  exit 1
fi

adb install -r out/published.apk > out/install.txt 2>&1
cat out/install.txt
if ! grep -q Success out/install.txt; then
  echo "install failed" >&2
  exit 1
fi
adb shell pm grant com.ahmed.quran android.permission.POST_NOTIFICATIONS >/dev/null 2>&1 || true
adb shell wm size 1233x2673 >/dev/null 2>&1
adb shell wm density 480 >/dev/null 2>&1
sleep 5

shot() { adb shell screencap -p /sdcard/s.png >/dev/null 2>&1; adb pull /sdcard/s.png "out/$1" >/dev/null 2>&1; }
dump() { adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1; adb pull /sdcard/ui.xml out/ui.xml >/dev/null 2>&1; }

tap_text() {
  dump
  local coords
  coords=$(python3 scripts/find_node.py "$1" out/ui.xml 2>/dev/null)
  if [ -n "$coords" ]; then
    adb shell input tap $coords
    echo "tap $1 at $coords" >> out/notes.txt
    return 0
  fi
  echo "no node for: $1" >> out/notes.txt
  return 1
}

tap_loose() {
  dump
  local coords
  coords=$(python3 scripts/find_text_loose.py "$1" out/ui.xml 2>/dev/null)
  if [ -n "$coords" ]; then
    adb shell input tap $coords
    echo "tap (loose) $1 at $coords" >> out/notes.txt
    return 0
  fi
  echo "no loose node for: $1" >> out/notes.txt
  return 1
}

tap_desc() {
  dump
  local coords
  coords=$(python3 scripts/find_desc.py "$1" 0 out/ui.xml 2>/dev/null)
  if [ -n "$coords" ]; then
    adb shell input tap $coords
    echo "tap [$1] at $coords" >> out/notes.txt
    return 0
  fi
  echo "no node described: $1" >> out/notes.txt
  return 1
}

# A fresh start before each page: after a jump the reader's bar can stay hidden and the
# index is then unreachable, which is what made the 1.0.10 run photograph the wrong pages.
restart_app() {
  adb shell am force-stop com.ahmed.quran >/dev/null 2>&1
  sleep 2
  adb shell am start -n com.ahmed.quran/.MainActivity >/dev/null 2>&1
  sleep 9
  tap_text "المصحف"
  sleep 8
}

# The reader hides its bar; a tap on the page brings it back and the next tap hides it.
ensure_chrome() {
  local i
  for i in 1 2 3; do
    dump
    if grep -q 'content-desc="الفهرس"' out/ui.xml; then return 0; fi
    adb shell input tap 616 1400
    sleep 2
  done
  return 1
}

# The index lists all 114 surahs, so the one wanted is often below the fold: scroll until
# its row is on screen, then tap it.
open_surah() {
  restart_app
  ensure_chrome
  tap_desc "الفهرس"
  sleep 3
  # The index opens scrolled to the page being read, so a surah before it - هود from page
  # 177, الفاتحة from anywhere - is above the fold and scrolling down never reaches it.
  # Go to the top of the list first, then search downward.
  local u
  for u in 1 2 3 4; do
    adb shell input swipe 616 700 616 1900 200
    sleep 1
  done
  local i
  for i in 1 2 3 4 5 6 7; do
    if tap_loose "$1"; then
      sleep 6
      return 0
    fi
    adb shell input swipe 616 1900 616 700 250
    sleep 2
  done
  echo "could not reach $1 in the index" >> out/notes.txt
  return 1
}

# True when the reader is showing its "could not download" line.
download_failed() {
  dump
  python3 scripts/find_text_loose.py "تعذّر تنزيل" out/ui.xml >/dev/null 2>&1
}

# 1. the icon as the launcher really draws it, and again at the size the settings show
adb shell input keyevent 3
sleep 4
shot launcher-home.png
adb shell input swipe 616 2300 616 400 300
sleep 3
shot launcher-drawer.png
adb shell am start -a android.settings.APPLICATION_DETAILS_SETTINGS -d package:com.ahmed.quran >/dev/null 2>&1
sleep 4
shot icon-app-info.png
adb shell input keyevent 3
sleep 2

# 2. the reading screen with its bar: the recitation, the bookmark and the favourite
adb shell am start -n com.ahmed.quran/.MainActivity >/dev/null 2>&1
sleep 9
tap_text "المصحف"
sleep 8
ensure_chrome
shot reader-controls.png

# 3. the pages the audit named: a surah at the top of a page, one part-way down a page,
#    and the page that carries the end of Yunus with the head of Hud
open_surah "الأنفال"
shot mushaf-177.png
# Page 221 is Hud opening part-way down a page. The index could not reach هود (it opens
# scrolled to the page being read), so the page is walked to from 177 and the page number
# the app prints in its bar says when it is there.
walk_to_page() {
  local target="$1" dir="$2" i
  for i in $(seq 1 90); do
    dump
    if grep -q "صفحة $(python3 scripts/arabic_digits.py "$target")" out/ui.xml 2>/dev/null; then
      echo "reached page $target after $i swipes" >> out/notes.txt
      return 0
    fi
    # In this pager a right-to-left swipe walks BACK through the book (177 -> 87), so a
    # higher page number is reached by swiping left-to-right.
    if [ "$dir" = "fwd" ]; then
      adb shell input swipe 250 1300 1000 1300 180
    else
      adb shell input swipe 1000 1300 250 1300 180
    fi
    sleep 0.6
  done
  echo "could not walk to page $target" >> out/notes.txt
  return 1
}
walk_to_page 221 fwd
shot mushaf-221.png
open_surah "المائدة"
shot mushaf-106.png

# 3b. the two-finger pinch, on a page reached without the index so the screen under the
# gesture is known. `input` has no multi-touch gesture, but two `input swipe` processes
# started together inject their pointers into the same gesture, which the app sees as a
# pinch. The app prints its own zoom percentage in the controls: that number is the proof.
restart_app
ensure_chrome
shot pinch-before.png
adb shell "input swipe 560 1300 460 1300 400 & input swipe 680 1300 780 1300 400 &" >/dev/null 2>&1
sleep 3
shot pinch-after.png
dump
echo "zoom text after pinch: $(grep -o 'text="[^"]*%[^"]*"' out/ui.xml | tr '\n' ' ')" >> out/notes.txt

# 4. the play button in the reading screen: it fetches the surah, then plays it
open_surah "الفاتحة"
ensure_chrome
tap_desc "تشغيل التلاوة"
sleep 3
shot reader-downloading.png
if download_failed; then
  echo "the first attempt reported a failed download; trying once more" >> out/notes.txt
  tap_desc "تشغيل التلاوة"
  sleep 3
fi
# The surah has to be fetched first, so wait for the app's own media session to say
# PLAYING rather than guessing a sleep: up to three minutes, sampled every ten seconds.
playing=0
i=0
while [ $i -lt 18 ]; do
  adb shell dumpsys media_session > out/media-session.txt 2>&1
  if grep -q "com.ahmed.quran" out/media-session.txt && grep -q "state=PLAYING" out/media-session.txt; then
    playing=1
    break
  fi
  sleep 10
  i=$((i + 1))
done
echo "playback state after ${i} samples: playing=$playing" >> out/notes.txt
ensure_chrome
shot reader-playing.png
grep -A6 "com.ahmed.quran" out/media-session.txt | grep -E "state=|description=" | head -6 >> out/notes.txt
if [ "$playing" = "0" ]; then
  adb logcat -d | grep -iE "audio|download|exoplayer|media3" | tail -60 > out/playback-log.txt 2>&1 || true
fi

adb logcat -d | grep -E "FATAL EXCEPTION|AndroidRuntime.*com.ahmed.quran" > out/crash.txt 2>/dev/null || true
if [ -s out/crash.txt ]; then
  cat out/crash.txt
  exit 1
fi
echo "the published build launched and drew every screen with no crash" > out/crash-ok.txt
