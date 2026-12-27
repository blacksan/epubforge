# Helpers shared by the emulator scripts. Expects OUT, PKG and STEP.
log() { echo "[e2e] $*" | tee -a "$OUT/steps.txt"; }
A() { timeout 25 adb "$@"; }
shot() { STEP=$((STEP+1)); A exec-out screencap -p > "$OUT/$(printf %02d $STEP)_$1.png"; log "screenshot $1"; }
dump() {
  rm -f "$OUT/ui.xml"
  A shell rm -f /sdcard/ui.xml >/dev/null 2>&1
  local i
  for i in 1 2 3; do
    timeout 20 adb shell uiautomator dump /sdcard/ui.xml > "$OUT/dump.log" 2>&1
    A pull /sdcard/ui.xml "$OUT/ui.xml" >/dev/null 2>&1 && [ -s "$OUT/ui.xml" ] && return 0
    echo "dump attempt $i failed: $(tr -d '\r' < "$OUT/dump.log" | tail -1)" >> "$OUT/dump_errors.txt"
    sleep 1
  done
}

# Find a node by text or content-desc (regex) and print "x y" of its centre.
find_node() {
  dump
  python3 - "$1" "$OUT/ui.xml" "${2:-first}" <<'PY'
import re, sys, xml.etree.ElementTree as ET
pat = re.compile(sys.argv[1])
hits = []
try:
    root = ET.parse(sys.argv[2]).getroot()
except Exception:
    sys.exit(1)
for n in root.iter("node"):
    for attr in ("text", "content-desc"):
        v = n.get(attr) or ""
        if v and pat.fullmatch(v):
            x1, y1, x2, y2 = map(int, re.findall(r"\d+", n.get("bounds")))
            hits.append(((x1 + x2) // 2, (y1 + y2) // 2))
if not hits:
    sys.exit(1)
x, y = hits[-1] if sys.argv[3] == "last" else hits[0]
print(x, y)
PY
}

tap() {
  local xy
  if xy=$(find_node "$1" "${2:-first}"); then A shell input tap $xy; log "tap '$1' at $xy"; sleep 1.5; return 0; fi
  log "NOT FOUND: '$1'"; return 1
}

dismiss_anr() {
  if find_node ".*isn't responding" >/dev/null; then log "system 'isn't responding' dialog: tapping Wait"; tap "Wait"; sleep 2; fi
}
diagnose() { # print what's on screen and recent app errors into the job log
  log "focus: $(A shell dumpsys window | grep -m1 -E 'mCurrentFocus' | tr -d '\r')"
  log "dump errors: $(tail -2 "$OUT/dump_errors.txt" 2>/dev/null | tr '\n' ' ')"
  A logcat -d -v brief '*:E' | grep -iE 'epubforge|AndroidRuntime|FATAL' | tail -15 | while read -r l; do log "logcat: ${l:0:220}"; done
  [ -f "$OUT/ui.xml" ] && log "screen texts: $(grep -oE 'text="[^"]+"' "$OUT/ui.xml" | head -12 | tr '\n' ' ' | cut -c1-400)"
}
wait_for() { # regex, seconds
  local end=$((SECONDS + $2))
  while [ $SECONDS -lt $end ]; do
    if find_node "$1" >/dev/null; then log "found '$1' after $(( $2 - (end - SECONDS) ))s"; return 0; fi
    if find_node "Verify you're human|Verification needed" >/dev/null; then log "VERIFICATION PAGE SHOWN"; shot verification; fi
    dismiss_anr
    sleep 3
  done
  log "TIMEOUT waiting for '$1'"
  diagnose
  return 1
}

