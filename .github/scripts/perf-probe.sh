#!/usr/bin/env bash
# SPDX-License-Identifier: Apache-2.0
# Powered by SCARY · Open source · https://github.com/diamondrubinny/Scary
# Copyright 2026 diamondrubinny. See the LICENSE and NOTICE files.
# What SCARY costs a weak TV in its first minutes: memory, processor, frames and freezes, sampled from a cold start.
# For the owner's report that the TV stops answering (1 Dec 2026). Prints everything to the job's log.
# Run again on 2 Dec with the background held still on a slow TV (core FramePace): the drawing thread should rest.
set -u
PKG=io.github.diamondrubinny.scary
ACT=$PKG/.MainActivity
adb wait-for-device
adb install -r dist/scary.apk
adb logcat -c
adb shell am start -n "$ACT" > /dev/null
echo "== samples every 10 s for 4 minutes: seconds | app PSS (KB) | app CPU % | free memory (KB) | load"
for i in $(seq 1 24); do
  sleep 10
  pid=$(adb shell pidof $PKG | tr -d '\r')
  pss=$(adb shell dumpsys meminfo $PKG | tr -d '\r' | awk '/TOTAL PSS:|^ *TOTAL /{print $3 == "" ? $2 : $2; exit}')
  cpu=$(adb shell top -b -n 1 -p "$pid" 2>/dev/null | tr -d '\r' | awk -v p="$pid" '$1==p {print $9}')
  free=$(adb shell cat /proc/meminfo | tr -d '\r' | awk '/MemAvailable/ {print $2}')
  load=$(adb shell cat /proc/loadavg | tr -d '\r' | cut -d' ' -f1-3)
  echo "$((i*10)) | ${pss:-?} | ${cpu:-?} | ${free:-?} | $load"
done
echo "== meminfo at the end"
adb shell dumpsys meminfo $PKG | tr -d '\r' | sed -n '1,40p'
echo "== frames"
adb shell dumpsys gfxinfo $PKG | tr -d '\r' | grep -E "Total frames|Janky|percentile|Number Slow|Number Frozen" | head -12
echo "== SCARY's own record of freezes and start-up (Settings › About › Diagnostics)"
adb shell run-as $PKG cat shared_prefs/health_log.xml 2>/dev/null | tr -d '\r' | head -40
echo "== threads by CPU at the end"
adb shell top -b -H -n 1 -p "$(adb shell pidof $PKG | tr -d '\r')" | tr -d '\r' | head -25
echo "== log: freezes, garbage collection, skipped frames, memory killer"
adb logcat -d | tr -d '\r' | grep -E "Choreographer|Skipped [0-9]+ frames|am_anr|ANR in|lowmemorykiller|lmkd|OutOfMemory|GC freed|Background concurrent|FeedRepository|CatalogRepository|ScaryKeys|Watchdog" | tail -80
echo "== GC count"
adb logcat -d | tr -d '\r' | grep -c "GC freed"
