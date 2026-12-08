#!/usr/bin/env bash
# Emulator smoke walk for the Cosmica Android build (run by .github/workflows/android-smoke.yml).
# Taps by on-screen text (uiautomator dump), so layout changes don't break it.
set -u
PKG=com.compofelice.cosmica
OUT=${OUT:-shots}
mkdir -p "$OUT"
n=0

shot() { n=$((n+1)); adb exec-out screencap -p > "$OUT/$(printf %02d $n)-$1.png"; }

dump() { adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1; adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1; }

# tap_text "Label": taps the centre of the first node whose text or content-desc is Label. Returns 1 if absent.
tap_text() {
  dump
  local xy
  xy=$(python3 - "$1" <<'EOF'
import re, sys
label = sys.argv[1]
xml = open("/tmp/ui.xml", encoding="utf-8").read()
for node in re.findall(r"<node [^>]*>", xml):
    t = re.search(r' text="([^"]*)"', node); d = re.search(r' content-desc="([^"]*)"', node)
    if (t and t.group(1) == label) or (d and d.group(1) == label):
        b = re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', node)
        x1, y1, x2, y2 = map(int, b.groups())
        print((x1 + x2) // 2, (y1 + y2) // 2); break
EOF
)
  [ -n "$xy" ] || { echo "no '$1' on screen"; return 1; }
  echo "tap '$1' at $xy"; adb shell input tap $xy; sleep 2
}

alive() { adb shell pidof $PKG >/dev/null || { echo "::error::app died ($1)"; return 1; }; }

adb logcat -c
adb shell monkey -p $PKG -c android.intent.category.LAUNCHER 1 >/dev/null
sleep 12; shot launch
tap_text "Skip" || true
sleep 4; shot after-onboarding
dump; cp /tmp/ui.xml "$OUT/ui-after-onboarding.xml"

for tab in "Observatory" "Upgrades" "Big Bang" "Shop" "Settings" "Observatory"; do
  if ! tap_text "$tab"; then adb shell input keyevent KEYCODE_BACK; sleep 2; tap_text "$tab" || true; fi
  sleep 2; shot "tab-${tab// /_}"; alive "$tab" || exit 1
done

# Tap the orb a few times (centre of the upper half), then look again.
for i in $(seq 1 15); do adb shell input tap 540 900; done
sleep 2; shot after-taps
dump; cp /tmp/ui.xml "$OUT/ui-observatory.xml"

# v4.0.9 — small-phone pass: 360x640dp at 1.3x font, Observatory with the banner showing
# (banner-overlap check; compare the generator list against the ad in the shots / ui xml).
adb shell wm size 720x1280; adb shell wm density 320; adb shell settings put system font_scale 1.3
adb shell am force-stop $PKG; sleep 2
adb shell monkey -p $PKG -c android.intent.category.LAUNCHER 1 >/dev/null
sleep 20; tap_text "Claim" || true; sleep 2; tap_text "Observatory" || true; sleep 3; shot small-observatory
dump; cp /tmp/ui.xml "$OUT/ui-small-observatory.xml"
adb shell input swipe 360 1050 360 700 300; sleep 2; shot small-observatory-scrolled
alive "small" || exit 1
adb shell wm size reset; adb shell wm density reset; adb shell settings put system font_scale 1.0

adb logcat -d > "$OUT/logcat.txt"
alive "end" || { grep -A30 "FATAL EXCEPTION" "$OUT/logcat.txt" | head -80; exit 1; }
if grep -q "FATAL EXCEPTION" "$OUT/logcat.txt"; then echo "::error::crash"; grep -A30 "FATAL EXCEPTION" "$OUT/logcat.txt" | head -80; exit 1; fi
echo "smoke ok"
