#!/usr/bin/env bash
# Rebuild and reinstall the launcher (after editing launcher/app/src/main/res/values/config.xml).
# Run from the repo root:  work/tcl-g08-115/install-launcher.sh
export TV_HOST=${TV_HOST:?Set TV_HOST to the IP address of your TV, e.g. TV_HOST=192.168.1.50}
HOME_KEY_SERVICE=1 RESTORE_KEY_SERVICES=1 launcher/build-and-install.sh

# build-and-install.sh disables the stock launcher once ours is Home. On this TV it has to stay on: the gear
# button's mini panel and the YouTube button go through it. stock_home_redirect keeps our Home in front.
T="tools/venv/bin/python tools/tv.py"
$T "pm enable com.google.android.apps.tv.launcherx"
$T "cmd appops set com.google.android.apps.tv.launcherx RUN_ANY_IN_BACKGROUND ignore"
$T "appops set tv.notch.nowplaying AUTO_START allow; appops set tv.notch.nowplaying GET_USAGE_STATS allow; appops write-settings"
# Romanian for the whole launcher, the clock screensaver included (the theme's "locale" reaches Home only).
# A reinstall keeps "ro" on record but the screensaver falls back to English until it is set again, so flip it.
$T "cmd locale set-app-locales com.gathin.tvhome --locales en; cmd locale set-app-locales com.gathin.tvhome --locales ro"
# The notch's accessibility service, in case the key-service step rewrote the list without it.
case "$($T 'settings get secure enabled_accessibility_services')" in
  *tv.notch.nowplaying*) ;;
  *) $T "settings put secure enabled_accessibility_services com.gathin.tvhome/.HomeKeyService:tv.notch.nowplaying/.NotchService" ;;
esac
