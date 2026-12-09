#!/usr/bin/env bash
# Counts missed vsyncs during gestures from SurfaceFlinger's per-layer present timestamps.
# Works for any rendering stack, since it only looks at buffers SurfaceFlinger presented.
# Usage: present_jank.sh <package> <activity> [gestures] [mode]
# mode: fling (Exercises list, default), pages (workout pager), values (weight chip swipes)
set -euo pipefail
PKG=$1; ACT=$2; N=${3:-8}; MODE=${4:-fling}
ADB="${ADB:-adb}${SERIAL:+ -s $SERIAL}"
$ADB shell am start -S -W -n "$PKG/$ACT" > /dev/null
sleep 2
$ADB shell dumpsys activity activities | grep -q "topResumedActivity=.*$PKG"
case $MODE in
    fling) $ADB shell input tap 870 2185 ;;
    values) $ADB shell input tap 300 360 ;;
esac
sleep 1
layer=$($ADB shell dumpsys SurfaceFlinger --list | grep -o "VRI-$PKG/[^ ]*#[0-9]*" | tail -1)
for i in $(seq "$N"); do
    case $MODE in
        fling) if (( i % 2 )); then $ADB shell input swipe 540 1800 540 500 120; else $ADB shell input swipe 540 500 540 1800 120; fi ;;
        pages) if (( i <= N / 2 )); then $ADB shell input swipe 180 1200 900 1200 150; else $ADB shell input swipe 900 1200 180 1200 150; fi ;;
        values) if (( i % 2 )); then $ADB shell input swipe 248 660 600 660 600; else $ADB shell input swipe 600 660 248 660 600; fi ;;
    esac
    sleep 1.4
    # Single quotes: the layer name contains "$_", which the device shell would expand.
    $ADB shell "dumpsys SurfaceFlinger --latency '$layer'"
done | python3 -c '
import sys
period = None; frames = []; total = missed = 0; worst = 0
def flush():
    global total, missed, worst
    pres = sorted(p for p in frames if 0 < p < 2**62)
    gaps = [b - a for a, b in zip(pres, pres[1:])]
    # Only gaps inside the animation count: an idle gap (> 50 ms) ends it.
    for g in gaps:
        if g > 50e6: continue
        total += 1
        if g > period * 1.5:
            missed += round(g / period) - 1
            worst = max(worst, g)
for line in sys.stdin:
    parts = line.split()
    if len(parts) == 1:
        if frames: flush(); frames.clear()
        period = int(parts[0])
    elif len(parts) == 3:
        frames.append(int(parts[1]))
if frames: flush()
print(f"period {period/1e6:.2f} ms, presented intervals {total}, missed vsyncs {missed} ({100*missed/max(total,1):.2f}%), worst gap {worst/1e6:.1f} ms")
'
