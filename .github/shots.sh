#!/bin/bash
# Runs on the CI emulator: installs the keyboard, types with it by tapping its keys,
# and keeps screenshots, the typed text (ui-*.xml) and the key positions in shots/.
set -x
PKG=app.jubal.ktavkedem
IME=$PKG/.KedemIme
mkdir -p shots
exec > >(tee shots/run.log) 2>&1

shot() { sleep "${2:-1.5}"; adb exec-out screencap -p > "shots/$1.png"; }
geom() { sleep 1; adb logcat -d -s KedemGeom:I > shots/geom.txt; }
# Tap the key with this id, using its newest logged position.
tap() {
  local line x y
  line=$(grep " id=$1 " shots/geom.txt | tail -1)
  x=$(echo "$line" | sed -n 's/.* x=\([0-9]*\).*/\1/p')
  y=$(echo "$line" | sed -n 's/.* y=\([0-9]*\).*/\1/p')
  if [ -z "$x" ] || [ -z "$y" ]; then echo "key $1 not found" | tee -a shots/missing.txt; return; fi
  adb shell input tap "$x" "$y"
  sleep 0.35
}
hold() {
  local line x y
  line=$(grep " id=$1 " shots/geom.txt | tail -1)
  x=$(echo "$line" | sed -n 's/.* x=\([0-9]*\).*/\1/p')
  y=$(echo "$line" | sed -n 's/.* y=\([0-9]*\).*/\1/p')
  [ -n "$x" ] || return
  adb shell input swipe "$x" "$y" "$x" "$y" 3000 &
  sleep 1.6
  adb exec-out screencap -p > "shots/$2.png"
  wait
  sleep 0.3
}
dump() { adb shell uiautomator dump /sdcard/ui.xml >/dev/null && adb pull /sdcard/ui.xml "shots/$1.xml" >/dev/null; }
# The CI emulator sometimes shows "Pixel Launcher isn't responding", which hides the keyboard: answer "Wait".
clear_dialogs() {
  adb shell am broadcast -a android.intent.action.CLOSE_SYSTEM_DIALOGS >/dev/null 2>&1
  adb shell uiautomator dump /sdcard/d.xml >/dev/null 2>&1 || return
  local b
  b=$(adb shell cat /sdcard/d.xml | grep -o 'text="Wait"[^>]*bounds="\[[0-9]*,[0-9]*\]\[[0-9]*,[0-9]*\]"' | grep -o '\[[0-9]*,[0-9]*\]\[[0-9]*,[0-9]*\]' | head -1)
  if [ -n "$b" ]; then
    set -- $(echo "$b" | sed 's/\[\([0-9]*\),\([0-9]*\)\]\[\([0-9]*\),\([0-9]*\)\]/\1 \2 \3 \4/')
    adb shell input tap $(( ($1 + $3) / 2 )) $(( ($2 + $4) / 2 ))
    echo "closed a not-responding dialog"
    sleep 1
  fi
}
demo() {
  clear_dialogs
  adb shell am start -n $PKG/.MainActivity --ez demo true --es script "$1" "${@:2}"
  sleep 4
  clear_dialogs
  sleep 1
}

adb shell settings put global hide_error_dialogs 1
adb install -r app.apk || exit 1
# A freshly installed keyboard can take a moment to be known to Android: retry until it is the current one.
for i in $(seq 1 10); do
  adb shell ime enable $IME
  adb shell ime set $IME
  cur=$(adb shell settings get secure default_input_method | tr -d '\r')
  echo "current keyboard: $cur"
  [ "$cur" = "$IME" ] && break
  sleep 3
done
# Turn on both languages (input method subtypes), as a user does in Android's language screen.
enable_langs() {
  local cur
  cur=$(adb shell settings get secure enabled_input_methods | tr -d '\r')
  cur=$(echo "$cur" | tr ':' '\n' | grep -v "^$PKG/" | paste -sd: -)
  # Quoted for the phone's shell too: ";" separates the subtypes in this setting.
  adb shell "settings put secure enabled_input_methods '$IME;1363148801;1363148802${cur:+:$cur}'"
  sleep 1
}
enable_langs
adb shell ime list -s > shots/ime.txt
adb shell settings get secure enabled_input_methods >> shots/ime.txt
adb shell settings get secure default_input_method >> shots/ime.txt

# The app's screens
clear_dialogs
adb shell am start -n $PKG/.MainActivity
sleep 3
clear_dialogs
shot 01-app 1
# The settings pages, as in Gboard
for pg in languages prefs theme lang:paleo lang:ugaritic letters numbers help about; do
  adb shell am start -n $PKG/.MainActivity --es page "$pg"
  shot "02-page-${pg/:/-}" 1.5
done
adb shell input keyevent KEYCODE_BACK
shot 02-page-back-to-home 1

# Paleo-Hebrew: type שלום·עליכם
adb logcat -c
demo paleo
geom
shot 10-paleo 0.5
for k in cp10914 cp1090B cp10905 cp1090C cp1091F cp1090F cp1090B cp10909 cp1090A cp1090C; do tap $k; done
shot 11-paleo-typed
dump ui-1-paleo
tap del
dump ui-2-after-backspace
tap cp1090C
hold cp10900 12-paleo-preview
tap del
tap sym
geom
shot 13-paleo-symbols
tap cp1091B
tap cp1091A
tap more
geom
shot 14-paleo-more
tap abc
geom
tap space

# Ugaritic: with its tab in the toolbar (Android is told too: it is our Ugaritic subtype)
tap tab-ugaritic
sleep 1
adb shell dumpsys input_method | grep -i -E "mCurrentSubtype|mCurMethodId" > shots/subtype-after-globe.txt
geom
shot 20-ugaritic
for k in cp1038C cp1038D cp1038E; do tap $k; done
shot 21-ugaritic-typed
dump ui-3-ugaritic
hold cp10383 22-ugaritic-preview
tap del
tap sym
geom
shot 23-ugaritic-symbols
tap cp12419
tap words
geom
shot 24-ugaritic-words
tap cp10398
tap sym
geom
tap more
geom
shot 26-ugaritic-more
tap abc
geom

geom
dump ui-4-numbers

# The tabs, as before
tap tab-paleo
geom
shot 27-tab-paleo
tap tab-ugaritic
geom
shot 28-tab-ugaritic
adb shell dumpsys input_method | grep -i -E "mCurrentSubtype" > shots/subtype-after-tab.txt

# Android's list of input methods (long-press on the space bar): each language on its own line
hold space 29-system-picker
shot 29b-system-picker-open 1
adb shell input keyevent KEYCODE_BACK
sleep 1

# Gboard's classic colours (phones before Android 12), light
demo paleo --ez dynamic false
shot 25-classic-light-paleo
demo paleo --ez dynamic true

# Dark mode
adb shell cmd uimode night yes
sleep 2
demo ugaritic
geom
shot 30-dark-ugaritic
tap tab-paleo
shot 31-dark-paleo
demo paleo --ez dynamic false
shot 33-classic-dark-paleo
demo paleo --ez dynamic true
adb shell input keyevent KEYCODE_BACK
adb shell am start -n $PKG/.MainActivity
shot 32-dark-app 3
adb shell am start -n $PKG/.MainActivity --es page languages
shot 32b-dark-languages 1.5
adb shell am start -n $PKG/.MainActivity --es page prefs
shot 32c-dark-prefs 1.5
adb shell cmd uimode night no
sleep 2

# A small keypad phone (3.5", 640x960, like the Qin F22 Pro)
adb shell wm size 640x960
adb shell wm density 320
sleep 3
adb shell am force-stop $PKG
adb shell ime enable $IME
enable_langs
adb shell ime set $IME
demo paleo --ez dynamic false
geom
shot 40-small-paleo
tap tab-ugaritic
shot 41-small-ugaritic
adb shell input keyevent KEYCODE_BACK
adb shell am start -n $PKG/.MainActivity
shot 42-small-app 3
adb shell wm size reset
adb shell wm density reset

# Only Phoenician turned on: one tab
adb shell "settings put secure enabled_input_methods '$IME;1363148801:$(adb shell settings get secure enabled_input_methods | tr -d '\r' | tr ':' '\n' | grep -v "^$PKG/" | paste -sd: -)'"
sleep 1
demo paleo
shot 37-only-phoenician
enable_langs

# The globe goes through every language on the phone in turn, as in other keyboards (Android's own
# list: each press the next one; typing makes a language the latest). Type in Ugaritic, then in
# Phoenician: the globe then goes Phoenician -> Ugaritic -> the next keyboard (English).
adb shell ime set $IME
demo ugaritic
geom
tap cp1038C
tap tab-paleo
sleep 1
geom
tap cp10900
: > shots/globe-sequence.txt
for n in 1 2 3; do
  tap globe
  sleep 2
  echo "press $n: $(adb shell settings get secure default_input_method | tr -d '\r') subtype=$(adb shell settings get secure selected_input_method_subtype | tr -d '\r')" >> shots/globe-sequence.txt
  shot "35-globe-$n"
  cur=$(adb shell settings get secure default_input_method | tr -d '\r')
  [ "$cur" = "$IME" ] || break
  geom
done
adb shell dumpsys input_method | grep -i -A12 "SwitchingController\|mUsageHistory" > shots/globe-rotation.txt
adb shell ime set $IME

# Size check: Gboard and this keyboard on several screen sizes, to compare key heights.
GBOARD=$(adb shell ime list -s | tr -d '\r' | grep -m1 "inputmethod.latin")
size_pair() {
  adb shell wm size "$2"
  adb shell wm density "$3"
  sleep 3
  if [ -n "$GBOARD" ]; then
    adb shell ime enable "$GBOARD"
    adb shell ime set "$GBOARD"
    demo paleo --ez dynamic false
    shot "size-$1-gboard" 1
    adb shell dumpsys window InputMethod > "shots/size-$1-gboard.txt"
  fi
  adb shell ime enable $IME
  adb shell ime set $IME
  demo paleo --ez dynamic false
  geom
  cp shots/geom.txt "shots/size-$1-geom.txt"
  shot "size-$1-ours" 1
  adb shell dumpsys window InputMethod > "shots/size-$1-ours.txt"
}
size_pair pixel5 1080x2340 440
size_pair qin-f22-pro 640x960 320
size_pair qin-f22 480x640 240
size_pair small 720x1280 320
size_pair tall 1080x2400 400
size_pair wide 1440x2560 560
adb shell wm size reset
adb shell wm density reset
adb shell settings put system accelerometer_rotation 0
adb shell settings put system user_rotation 1
sleep 3
if [ -n "$GBOARD" ]; then
  adb shell ime set "$GBOARD"; demo paleo; shot size-landscape-gboard 1
fi
adb shell ime set $IME; demo paleo; geom; cp shots/geom.txt shots/size-landscape-geom.txt; shot size-landscape-ours 1
adb shell settings put system user_rotation 0

# The input method list on a phone in Hebrew (best effort: needs a root emulator image)
adb shell input keyevent KEYCODE_BACK
if adb root >/dev/null 2>&1; then
  sleep 3
  adb wait-for-device
  adb shell setprop persist.sys.locale he-IL
  adb shell stop
  adb shell start
  for i in $(seq 1 60); do [ "$(adb shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')" = "1" ] && break; sleep 3; done
  sleep 8
  # No language chosen by hand ("system languages", as after installing): on a phone in Hebrew both
  # Phoenician and Ugaritic are on by themselves.
  others=$(adb shell settings get secure enabled_input_methods | tr -d '\r' | tr ':' '\n' | grep -v "^$PKG/" | paste -sd: -)
  adb shell "settings put secure enabled_input_methods '$IME${others:+:$others}'"
  sleep 1
  adb shell ime set $IME
  adb shell am start -n $PKG/.MainActivity --es page languages
  shot 48-hebrew-languages-default 2
  adb shell input keyevent KEYCODE_BACK
  demo paleo
  geom
  shot 49-hebrew-keyboard
  hold space 50-picker-hebrew
  shot 51-picker-hebrew-open 1
  adb shell input keyevent KEYCODE_BACK
fi

adb logcat -d -s KedemNames:I > shots/names.txt
adb logcat -d -s KedemTiming:I > shots/timing.txt
adb logcat -d -s AndroidRuntime:E > shots/crashes.txt
exit 0
