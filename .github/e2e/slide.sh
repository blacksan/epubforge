#!/usr/bin/env bash
# Page animation: films opening a page, going back and opening the reader, and prints small stills into the log.
set -u
OUT=e2e-out; mkdir -p "$OUT"; PKG=com.epubforge; STEP=0; FAILED=0
. "$(dirname "$0")/lib.sh"
pip install --quiet pillow 2>/dev/null || true
command -v ffmpeg >/dev/null || sudo apt-get install -y -qq ffmpeg >/dev/null
adb install -r app/build/outputs/apk/debug/app-debug.apk
A shell pm grant $PKG android.permission.POST_NOTIFICATIONS || true
A shell settings put global hide_error_dialogs 1
A shell settings put secure immersive_mode_confirmations confirmed
# Slowed down five times: the emulator draws too few frames to judge 0.4 s.
for k in window_animation_scale transition_animation_scale animator_duration_scale; do A shell settings put global $k 5; done
A shell am start -n $PKG/.ui.MainActivity >/dev/null; sleep 6
A push "$SITE_DIR/keepers-log.epub" /data/local/tmp/k.epub >/dev/null
A shell run-as $PKG cp /data/local/tmp/k.epub files/k.epub
A shell am broadcast -n $PKG/.DebugHooks -a com.epubforge.debug.IMPORT --es file k.epub >/dev/null; sleep 6
film() { # name, command: six stills from the moment something moves
  adb shell screenrecord --size 540x1200 --time-limit 6 /sdcard/f.mp4 & local rec=$!
  sleep 1.5; eval "$2"; wait $rec; A pull /sdcard/f.mp4 "$OUT/$1.mp4" >/dev/null
  rm -rf /tmp/fr; mkdir /tmp/fr; ffmpeg -loglevel error -i "$OUT/$1.mp4" -vf fps=5,scale=150:-1 /tmp/fr/%03d.png
  python3 - "$1" <<'PY'
import base64, glob, io, sys
from PIL import Image, ImageChops, ImageStat
fr = [Image.open(f).convert("RGB") for f in sorted(glob.glob("/tmp/fr/*.png"))]
s = next((i for i in range(1, len(fr)) if ImageStat.Stat(ImageChops.difference(fr[i-1], fr[i]).convert("L")).mean[0] > 1.5), 1)
pick = fr[max(0, s-1):s+11:2][:6]
w, h = pick[0].size; sheet = Image.new("RGB", (w*len(pick) + 4*len(pick), h))
for i, f in enumerate(pick): sheet.paste(f, (i*(w+4), 0))
b = io.BytesIO(); sheet.save(b, "JPEG", quality=55); d = base64.b64encode(b.getvalue()).decode()
print(f"[e2e] film {sys.argv[1]}: {len(fr)} frames, moves from {s}")
for i in range(0, len(d), 4000): print(f"[pic] {sys.argv[1]} {d[i:i+4000]}")
PY
}
at() { find_node "$1" "${2:-first}"; }
B=$(at "The Keeper.s Log"); film open "adb shell input tap $B"
expect_text() { if find_node "$2" >/dev/null; then log "PASS $1"; else log "FAIL $1"; FAILED=1; fi; }
expect_text "book page open" "Start reading|Resume.*"
R=$(at "Start reading|Resume.*"); film reader "adb shell input tap $R"
sleep 3; film reader_back "adb shell input keyevent KEYCODE_BACK"
expect_text "back from the reader" "Start reading|Resume.*"
film back "adb shell input keyevent KEYCODE_BACK"
expect_text "back in the library" "Search"
M=$(at "More" last); film tab "adb shell input tap $M"
expect_text "tab switch" "Backup and sync"
A logcat -d -b crash | head -20 | while read -r l; do log "crash: ${l:0:200}"; done
[ -n "$(A logcat -d -b crash | grep epubforge)" ] && FAILED=1
log "slide test done, failed=$FAILED"
exit $FAILED
