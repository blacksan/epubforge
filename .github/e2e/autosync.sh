#!/usr/bin/env bash
# Sync without touching the sync screen: opening the app fetches what another phone read, leaving it sends
# what was read here. The "other phone" is this script editing library.json on the WebDAV server.
set -u
OUT=e2e-out; mkdir -p "$OUT"; PKG=com.epubforge; STEP=0; FAILED=0
. "$(dirname "$0")/lib.sh"
LIB="$DAV_ROOT/EpubForge/library.json"
adb install -r app/build/outputs/apk/debug/app-debug.apk
A shell pm grant $PKG android.permission.POST_NOTIFICATIONS || true
A shell settings put global hide_error_dialogs 1
A shell settings put secure immersive_mode_confirmations confirmed
read W H < <(adb shell wm size | grep -oE '[0-9]+x[0-9]+' | tail -1 | tr 'x' ' ')
pass() { log "PASS $1"; }
fail() { log "FAIL $1"; FAILED=1; shot "fail"; log "texts: $(grep -oE '(text|content-desc)="[^"]+"' "$OUT/ui.xml" | head -20 | tr '\n' ' ' | cut -c1-500)"; }
other_phone() { # fraction: the other phone reads the book up to here, now (by the emulator's clock)
  python3 - "$LIB" "$1" "$(A shell date +%s | tr -d '\r')" <<'PY'
import json, sys
f, frac, now = sys.argv[1], float(sys.argv[2]), int(sys.argv[3]) * 1000
d = json.load(open(f)); c = d["chapters"][0]
c.update(progress=frac, lastReadAt=now, updatedAt=now)
d["history"] = [dict(storyId=c["storyId"], chapterUrl=c["url"], chapterTitle="Part 2", readAt=now)]
json.dump(d, open(f, "w"))
PY
}
stored() { python3 -c 'import json,sys; print(json.load(open(sys.argv[1]))["chapters"][0]["progress"])' "$LIB"; }
percent() { dump; grep -oE 'text="[0-9]+%"' "$OUT/ui.xml" | tail -1 | tr -dc 0-9; }
near() { python3 -c 'import sys; a,b,t=map(float,sys.argv[1:]); sys.exit(0 if abs(a-b)<=t else 1)' "${1:-999}" "$2" "$3"; }
home() { A shell input keyevent KEYCODE_HOME; }
front() { A shell am start -n $PKG/.ui.MainActivity -a android.intent.action.MAIN -c android.intent.category.LAUNCHER -f 0x10200000 >/dev/null; }
# Back through the recent apps screen: the icon would return to the library and close the reader.
recents() { A shell input keyevent KEYCODE_APP_SWITCH; sleep 2; A shell input tap $((W / 2)) $((H * 45 / 100)); }
next() { A shell input tap $((W * 9 / 10)) $((H / 2)); sleep 1.5; }

A shell am start -n $PKG/.ui.MainActivity >/dev/null; sleep 6
A push "$SITE_DIR/keepers-log.epub" /data/local/tmp/k.epub >/dev/null
A shell run-as $PKG cp /data/local/tmp/k.epub files/k.epub
A shell am broadcast -n $PKG/.DebugHooks -a com.epubforge.debug.IMPORT --es file k.epub >/dev/null; sleep 4
connect_webdav first
[ -f "$LIB" ] && pass "library on the server" || fail "library on the server"

# 1. Cold start: the other phone read to 40 %.
home; sleep 3; A shell am force-stop $PKG; other_phone 0.4; A logcat -c; front; sleep 9
log "library screen after opening: $(A logcat -d -s EpubForgeSync:* | grep -c 'sync done') sync(s)"
to_tabs; tap "Library" last; sleep 2; tap "The Keeper.s Log"; sleep 3; tap "Start reading|Resume.*"; sleep 8
P=$(percent); log "reader opens at ${P:-?}%"; near "$P" 40 8 && pass "cold start fetches the other phone's place" || fail "cold start fetches the other phone's place"

# 2. The reader stays open in the background while the other phone reads on.
home; sleep 14; S=$(stored); near "$S" 0.4 0.0001 && pass "opening a book without turning a page saves nothing ($S)" || fail "opening a book without turning a page saves nothing ($S)"
other_phone 0.8; recents; sleep 7
P=$(percent); log "reader came back at ${P:-?}%"; near "$P" 80 8 && pass "open reader moves to the other phone's place" || fail "open reader moves to the other phone's place"; shot moved
home; sleep 10; S=$(stored); near "$S" 0.8 0.0001 && pass "the other phone's place is not overwritten ($S)" || fail "the other phone's place is not overwritten ($S)"

# 3. Reading here is sent as soon as the app is left.
recents; sleep 6; next; next; next; P=$(percent); home
for i in $(seq 1 30); do S=$(stored); near "$S" 0.8 0.0001 || break; sleep 1; done
log "after three pages: ${P:-?}% here, $S on the server after ${i}s"
near "$S" "$(python3 -c "print(${P:-0}/100)")" 0.02 && ! near "$S" 0.8 0.0001 && [ "$i" -le 15 ] && pass "leaving the app sends the place" || fail "leaving the app sends the place"

# 4. A slow server, and a page is turned before it answers: the reader asks.
sleep 11; other_phone 0.3; pkill -STOP -f wsgidav; recents; sleep 3; next; pkill -CONT -f wsgidav
A logcat -d -s EpubForgeSync:* | tail -6 | while read -r l; do log "before asking: ${l:0:160}"; done
wait_for "Go there" 20 && pass "asks when both phones moved" || fail "asks when both phones moved"; shot asks
tap "Go there"; sleep 4; P=$(percent); near "$P" 30 8 && pass "Go there" || fail "Go there (${P:-?}%)"

# 5. Nothing new: opening the app doesn't upload the library again.
home; sleep 14; B=$(stat -c %Y "$LIB"); A logcat -c; recents; sleep 7; home; sleep 5
N=$(A logcat -d -s EpubForgeSync:* | grep -c 'sync done'); [ "$N" -ge 1 ] && [ "$B" = "$(stat -c %Y "$LIB")" ] && pass "unchanged library isn't uploaded again ($N sync)" || fail "unchanged library isn't uploaded again ($N sync)"

# 6. Opened offline, then the connection returns.
A shell svc wifi disable; A shell svc data disable; sleep 4; other_phone 0.6; recents; sleep 4
A shell svc wifi enable; A shell svc data enable; sleep 25
P=$(percent); near "$P" 60 8 && pass "catches up when back online" || fail "catches up when back online (${P:-?}%)"

A logcat -d -s EpubForgeSync:* | tail -12 | while read -r l; do log "sync log: ${l:0:200}"; done
A logcat -d -b crash | head -20 | while read -r l; do log "crash: ${l:0:200}"; done
[ -n "$(A logcat -d -b crash | grep epubforge)" ] && FAILED=1
log "autosync test done, failed=$FAILED"
exit $FAILED
