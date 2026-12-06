# TCL Smart TV Pro (G08, Android 14, firmware UTT2.250416.001 AU02)

Debloated on 6 December 2026 with `examples/tcl-g08-au-android14` plus the owner's extras, then the
repo launcher (`com.gathin.tvhome`) made Home. Everything is disabled, not uninstalled.

## Files
- `debloat.txt`: every package disabled (batch1-4b, then the Home takeover).
- `restore.sh`: re-enables all of them and gives Home back to Google TV.
- `install-launcher.sh`: rebuilds and reinstalls the launcher.

## Re-enable one app
Developer options and USB/Network debugging must be on again, then from the repo root:

    TV_HOST=<tv ip> tools/venv/bin/python tools/tv.py pm enable com.tcl.gamebar

(Or on the TV: Settings > Apps > See all apps > Show system apps > the app > Enable.)

## Change the dock or the wallpaper
Edit `launcher/app/src/main/res/values/config.xml`: `dock_apps` (order = left to right), `columns`
(dock slots), `hidden_apps`. For a wallpaper or a whole look, use a theme from `themes/`
(`tools/theme.sh`, see `themes/README.md`). Then run `work/tcl-g08-115/install-launcher.sh`.

## Remote buttons
- Gear: Google TV's mini panel (quick settings, media, notifications). The Google TV launcher (launcherx) stays
  enabled only for that panel and the YouTube button, restricted in the background
  (`cmd appops set com.google.android.apps.tv.launcherx RUN_ANY_IN_BACKGROUND ignore`). If it grabs Home, the
  launcher's HomeKeyService sends it back (`stock_home_redirect`, installed with HOME_KEY_SERVICE=1
  RESTORE_KEY_SERVICES=1, `key_filter=false` so held volume keeps ramping).
- Netflix (4062), TCL Channel button (4020 -> TV) and 4137 (-> Home) work from the Home screen (`app_keys`).
- `install-launcher.sh` must keep `HOME_KEY_SERVICE=1 RESTORE_KEY_SERVICES=1`.

## Notes
- `com.mediatek.backgrounddetection` was found disabled and re-enabled: on this firmware it is needed for deep standby (#4499).
- The setup wizard's saved Wi-Fi (not the one in use) was forgotten so the wizard could be disabled.
- Kept on: Google Assistant, Play Store/Services, the firmware updater, TCL Quick panel (Source key), TV app, HDMI inputs.
- Dock (6 slots): TV (cable channels), YouTube, Netflix, Max, Disney+, SkyShowtime. TV is the leftmost dock tile.
- CH+/CH- do nothing on Home (would need the key helper, which can break held volume); they work inside TV.
- USB debugging kept on by the owner; Network and Wireless debugging off.
- Ad-blocking DNS undo, if set: `settings put global private_dns_mode opportunistic`.
- Browser: TCL BrowseHere (com.tcl.browser) re-enabled on request.
- Theme: `work/tcl-g08-115/theme`: a 6-slot frosted-glass dock (TV, YouTube, Netflix, Max, Disney+, SkyShowtime)
  with the cinematic top shelf (the focused app's name large, its artwork washed softly over the wallpaper, white
  focus), the other apps in the grid below (Down), six warm analog-film wallpapers drawn in code
  (theme/make_wallpapers.py, CC0), one every 45 min.
  Top bar: Inputs, Wi-Fi, All apps, Settings (no VPN indicator).
  All apps holds Tailscale, Play Store, Gallery, Settings, MagiConnect, the old HBO Max; OK opens, hold OK adds to Home.
  Re-push: `TV_HOST=<tv ip> tools/theme.sh work/tcl-g08-115/theme`; remove: `tools/theme.sh --reset`.
- Home remembers the last focused tile (no setting to always start on TV).

## Screensaver

After 10 minutes of no use the TV shows the launcher's clock (`ClockDream`): the time and the Romanian date over
your grain wallpaper, dimmed 40%. Its Romanian date comes from
`cmd locale set-app-locales com.gathin.tvhome --locales ro` (the theme's `locale` reaches Home only). While music
plays, the notch shows over it too, centred. It stays in the middle (`"clock_centered": true` in `theme/config.json`, a switch added to
this launcher build for this TV: an LCD panel does not burn in; on an OLED it should move). Google's Ambient mode (AI art) is no longer used:
`settings put secure screensaver_components com.gathin.tvhome/com.gathin.tvhome.ClockDream`.
`restore.sh` puts Google's back. Uninstalling the launcher also makes Android fall back to its own.

## Now Playing notch

`notch/` is a small app of its own (package `tv.notch.nowplaying`, 14 KB, no internet permission). While music
plays it shows a small pill on Home, in the top row between the date and Inputs: the cover, the song (a long
title scrolls), the artist and three green bars. It hides when the music stops or another app is in front.

- **Back to Spotify:** press the remote's **Prime Video** button on Home (Prime Video is disabled, so the theme's
  `app_keys` gives that button, keycode 4099, to Spotify). The pill itself cannot be selected: it is a separate
  window over Home, and if it took the remote's focus, Home would lose it.
- The launcher is in Romanian: `"locale": "ro"` in `theme/config.json`, and the translation in
  `launcher/app/src/main/res/values-ro/strings.xml` (with `ro` in `res/xml/locales_config.xml`), made for this
  TV and not committed. Keep that file when you rebuild, or Home goes back to English words with a Romanian
  date. For English, remove the `locale` line, re-push the theme and move the notch back (`p.x = dp(38)`).
  Sharing it in the repo would also need `docs/workflows/translation.md`'s bookkeeping, and it takes the APK
  to 596,681 B, over the 576 KB gate (#1271).
- Its place is set for this launcher's top row at 1920x1080 (`params()` in `NotchService.java`). If the top row
  changes, move it there.

- It uses an accessibility service that only notices which app is in front. It reads no screen content and
  handles no keys, so held volume still ramps. It also uses notification access, which Android requires before
  an app may read what is playing.
- TCL's boot guard blocks it until it is allowed, and it reads the usage record (package names only) to see that
  Home is back after the Home button's hand-over from the Google TV launcher:
  `appops set tv.notch.nowplaying AUTO_START allow; appops set tv.notch.nowplaying GET_USAGE_STATS allow; appops write-settings`.
- To rebuild: `cd notch && ./gradlew --no-daemon assembleRelease`, then push and `pm install -r`, and put
  `com.gathin.tvhome/.HomeKeyService:tv.notch.nowplaying/.NotchService` back in `enabled_accessibility_services`.
- `restore.sh` removes it.

## Updates
- Apps: Play Store updates them automatically. To check: All apps > Play Store > profile icon (top right) >
  Manage apps & games > Updates.
- Firmware: AU02, built April 2026, security patch 2025-12-05. Check for a newer one in Settings > System >
  About > System update. Nothing that delivers updates was disabled (Play Store, Play Services, TCL's
  peripheral updater all on).
- Notifications and now playing: the gear's Google TV panel lists notifications at the bottom and shows a media
  card (play/pause) while Spotify or another app is playing.
- Launcher: rebuild from a fresh `git pull` with `work/tcl-g08-115/install-launcher.sh`.
