#!/usr/bin/env bash
# Back-swipe test with gesture navigation: from a page, and with a menu open (the swipe's first touch closes the
# menu while the same finger goes on to swipe back). Fails if the app dies or leaves for the home screen.
set -u
OUT=e2e-out; mkdir -p "$OUT"; PKG=com.epubforge; STEP=0; FAILED=0
. "$(dirname "$0")/lib.sh"

adb logcat -c
adb logcat -v time > "$OUT/logcat.txt" 2>&1 &
LOGCAT=$!
adb install -r app/build/outputs/apk/debug/app-debug.apk
A shell pm grant $PKG android.permission.POST_NOTIFICATIONS || true
A shell settings put global hide_error_dialogs 1
A shell settings put secure immersive_mode_confirmations confirmed
A shell cmd overlay enable-exclusive --category com.android.internal.systemui.navbar.gestural; sleep 5
log "API $(A shell getprop ro.build.version.sdk | tr -d '\r'), navigation_mode=$(A shell settings get secure navigation_mode | tr -d '\r')"
read W H < <(adb shell wm size | grep -oE '[0-9]+x[0-9]+' | tail -1 | tr 'x' ' ')

A shell am start -n $PKG/.ui.MainActivity >/dev/null; sleep 6
for f in keepers-log.epub; do
  A push "$SITE_DIR/$f" /data/local/tmp/$f >/dev/null
  A shell run-as $PKG cp /data/local/tmp/$f files/$f
  A shell am broadcast -n $PKG/.DebugHooks -a com.epubforge.debug.IMPORT --es file $f >/dev/null; sleep 6
done

swipe_back() { # a slow swipe in from the right edge, held before letting go; everything in one shell so it's one gesture
  local y=$((H / 2)) x=$((W - 1))
  A shell "input motionevent DOWN $x $y; input motionevent MOVE $((x-40)) $y; input motionevent MOVE $((x-120)) $y; input motionevent MOVE $((x-220)) $y; input motionevent MOVE $((x-320)) $y; sleep 1; input motionevent UP $((x-320)) $y"
  sleep 2
}
quick_back() { A shell input swipe $((W - 1)) $((H / 2)) $((W - 400)) $((H / 2)) 150; sleep 2; }

verdict() { # name, text expected on screen afterwards
  local pid focus; pid=$(A shell pidof $PKG | tr -d '\r')
  focus=$(A shell dumpsys window | grep -m1 mCurrentFocus | tr -d '\r')
  shot "$1"
  if [ "$pid" != "$PID" ]; then log "FAIL $1: APP DIED (pid $PID -> ${pid:-none})"; FAILED=1
  elif [ -z "$2" ]; then log "PASS $1 (alive; focus ${focus##* })"
  elif ! echo "$focus" | grep -q "$PKG"; then log "FAIL $1: app left the screen: $focus"; FAILED=1
  elif ! find_node "$2" >/dev/null; then log "FAIL $1: '$2' not on screen"; FAILED=1
  else log "PASS $1"; fi
  A logcat -d -b crash -v brief | head -45 | while read -r l; do log "crash: ${l:0:230}"; done
  A logcat -c
}
fresh() { # start at the library with a known process
  A shell am force-stop $PKG; sleep 1
  A shell am start -n $PKG/.ui.MainActivity >/dev/null; sleep 6
  PID=$(A shell pidof $PKG | tr -d '\r'); A logcat -c
}
BOOK="The Keeper.s Log.*"

fresh; tap "$BOOK"; sleep 2;               swipe_back; verdict page_slow "Library"
fresh; tap "$BOOK"; sleep 2;               quick_back; verdict page_quick "Library"
for n in 1 2 3 4; do
  fresh; tap "$BOOK"; sleep 2; tap "More"; swipe_back; verdict book_menu_slow_$n "Library|Remove from library|More"
done
for n in 1 2 3; do
  fresh; tap "Sort and display";           swipe_back; verdict sort_menu_slow_$n ""
done
for n in 1 2; do
  fresh
  if tap "Add story"; then swipe_back; verdict add_sheet_slow_$n ""; else log "FAIL add_sheet_slow_$n: button not found"; FAILED=1; fi
done
fresh; tap "$BOOK"; sleep 2; tap "More"; tap "Remove from library"; swipe_back; verdict remove_dialog_slow "Library|More|Cancel"
fresh; tap "$BOOK"; sleep 2; tap "More";   quick_back; verdict book_menu_quick "Library|Remove from library|More"
fresh; tap "$BOOK"; sleep 2; tap "More";   A shell input keyevent KEYCODE_BACK; sleep 2; verdict book_menu_key "More"
fresh; tap "Sort and display";             A shell input keyevent KEYCODE_BACK; sleep 2; verdict sort_menu_key "Library"
A shell dumpsys activity exit-info $PKG | grep -E "reason=|description=" | head -12 | while read -r l; do log "exit: ${l:0:200}"; done
kill $LOGCAT
log "back test done, failed=$FAILED"
exit $FAILED
