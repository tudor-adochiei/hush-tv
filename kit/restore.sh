#!/usr/bin/env bash
# REVERSE of the 6 Dec 2026 cleanup of the TCL Smart TV Pro (G08, Android 14, AU02).
# Re-enables every package that was disabled (work/tcl-g08-115/debloat.txt, 38 packages) and gives Home
# back to the stock Google TV launcher (launcherx). Before-state backup: backup/tcl-g08-au14-20261205/.
#
# Before running: on the TV, Settings > System > Developer options > turn Network debugging (or
# Wireless debugging) back on, as it was switched off at the end of the cleanup. Accept the
# "Allow debugging?" prompt on the TV.
#
# Run from the repo root:   work/tcl-g08-115/restore.sh
# Also remove the new launcher:   UNINSTALL_LAUNCHER=1 work/tcl-g08-115/restore.sh
set -e
cd "$(dirname "$0")/../.."
export TV_HOST=${TV_HOST:?Set TV_HOST to the IP address of your TV, e.g. TV_HOST=192.168.1.50}
T="tools/venv/bin/python tools/tv.py"

# 1. Undo each batch in reverse order. tools/restore.sh reads the state recorded in ~/.cleanyourtv/ before
#    each batch, and the first call also re-enables launcherx and makes it Home again.
FAIL=0
for b in batch6-owner batch5a-wizard batch4b batch4 batch3 batch2 batch1; do
  tools/restore.sh "work/tcl-g08-115/$b.txt" com.google.android.apps.tv.launcherx || FAIL=1
done
[ "$FAIL" = 0 ] || {
  echo "tools/restore.sh did not finish; re-enabling each package directly." >&2
  for p in $(grep -oE '^[a-z][A-Za-z0-9_.]+' work/tcl-g08-115/debloat.txt); do
    $T "pm enable --user 0 $p" || true
  done
  $T "cmd package set-home-activity --user 0 com.google.android.apps.tv.launcherx/.home.HomeActivity" || true
}

# 1b. Lift the background restriction put on the Google TV launcher (it stays enabled for its panel).
$T "cmd appops set com.google.android.apps.tv.launcherx RUN_ANY_IN_BACKGROUND allow" || true

# 2. Optional: remove the new launcher entirely (this also removes its key helper).
if [ "${UNINSTALL_LAUNCHER:-0}" = 1 ]; then
  $T "pm uninstall com.gathin.tvhome" || true   # our own app, not a system package
fi

# 2b. Google TV's Ambient mode screensaver back (the launcher's clock was set in its place).
$T "settings put secure screensaver_components com.google.android.apps.tv.dreamx/.service.Backdrop" || true

# 3. Remove the "Now Playing" notch (our own small app in work/tcl-g08-115/notch/, not a system package).
$T "cmd notification disallow_listener tv.notch.nowplaying/tv.notch.nowplaying.NotchListener" || true
$T "settings put secure enabled_accessibility_services \$(settings get secure enabled_accessibility_services | sed 's#:*tv.notch.nowplaying/.NotchService##')" || true
$T "pm uninstall tv.notch.nowplaying" || true

echo
echo "Disabled packages now (Prime Video was already off before the cleanup and stays off):"
$T "pm list packages -d --user 0"
echo
echo "Not reversed on purpose:"
echo " - com.mediatek.backgrounddetection was found disabled and turned back ON (it is needed for deep standby, #4499)."
echo "   To disable it again: $T 'pm disable-user --user 0 com.mediatek.backgrounddetection'"
echo " - The setup wizard's old saved Wi-Fi network (not the one in use) was forgotten; rejoin it in Settings if needed."
echo " - Unused user 10 was not touched."
