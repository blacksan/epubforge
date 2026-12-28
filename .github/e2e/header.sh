#!/usr/bin/env bash
# The floating header slides away when scrolling down, returns on a small scroll up, and the bottom bar stays.
set -u
OUT=e2e-out; mkdir -p "$OUT"; PKG=com.epubforge; STEP=0; FAILED=0
. "$(dirname "$0")/lib.sh"
adb install -r app/build/outputs/apk/debug/app-debug.apk
A shell pm grant $PKG android.permission.POST_NOTIFICATIONS || true
A shell settings put global hide_error_dialogs 1
read W H < <(adb shell wm size | grep -oE '[0-9]+x[0-9]+' | tail -1 | tr 'x' ' ')
A shell am start -n $PKG/.ui.MainActivity >/dev/null; sleep 6
# 18 different books (same EPUB, different zip comment) so the library scrolls.
pip install --quiet pillow 2>/dev/null || true
python3 - "$SITE_DIR/keepers-log.epub" <<'PY'
import shutil, sys, zipfile
for i in range(18):
    shutil.copy(sys.argv[1], f"/tmp/b{i}.epub")
    with zipfile.ZipFile(f"/tmp/b{i}.epub", "a") as z: z.comment = f"copy {i}".encode()
PY
for i in $(seq 0 17); do
  A push /tmp/b$i.epub /data/local/tmp/b$i.epub >/dev/null
  A shell run-as $PKG cp /data/local/tmp/b$i.epub files/b$i.epub
  A shell am broadcast -n $PKG/.DebugHooks -a com.epubforge.debug.IMPORT --es file b$i.epub >/dev/null; sleep 2
done
sleep 3
down() { A shell input swipe $((W/2)) $((H*70/100)) $((W/2)) $((H*35/100)) 400; sleep 2; }
up() { A shell input swipe $((W/2)) $((H*45/100)) $((W/2)) $((H*62/100)) 400; sleep 2; }
expect() { # name, shown|hidden, regex, first|last
  local got=hidden; find_node "$3" "${4:-first}" >/dev/null && got=shown
  if [ $got = "$2" ]; then log "PASS $1"; else log "FAIL $1: '$3' is $got"; FAILED=1; fi
}
pic() { # small screenshot into the job log
  shot "$1"
  python3 - "$(ls -t $OUT/*_"$1".png | head -1)" "$1" <<'PY'
import base64, io, sys
from PIL import Image
im = Image.open(sys.argv[1]).convert("RGB"); im.thumbnail((300, 700)); b = io.BytesIO(); im.save(b, "JPEG", quality=55)
d = base64.b64encode(b.getvalue()).decode()
for i in range(0, len(d), 4000): print(f"[pic] {sys.argv[2]} {d[i:i+4000]}")
PY
}
check() { # name, header node
  expect "$1 at top" shown "$2"
  down; down; expect "$1 after scrolling down" hidden "$2"; pic "$1_down"
  up; expect "$1 after a small scroll up" shown "$2"; pic "$1_up"
}
check library "Search"
down; down; expect "bottom bar stays" shown "More"
A shell input swipe $((W/2)) $((H*40/100)) $((W/2)) $((H*90/100)) 100; sleep 2; A shell input swipe $((W/2)) $((H*40/100)) $((W/2)) $((H*90/100)) 100; sleep 2
tap "Search"; sleep 1; A shell input text Keeper; sleep 1; A shell input keyevent KEYCODE_BACK; sleep 2
down; down; expect "search field stays" shown "Close search|Clear"; pic search
tap "Close search"; sleep 1
tap "More" last; sleep 2; tap "Settings"; sleep 2; check settings "Back"
tap "Back"; sleep 2; tap "Backup and sync"; sleep 2; check backup "Back"
A logcat -d -b crash | head -20 | while read -r l; do log "crash: ${l:0:200}"; done
log "header test done, failed=$FAILED"
exit $FAILED
