# Hush TV

*A quiet TV: one soft colour at a time.*

A calm, fast Home screen for a **TCL Smart TV Pro (G08, Google TV 14)**: no ads, no AI wallpaper, no
TCL promo apps. Each app tints the screen in its own colour, a clock screensaver stays put, and a
Dynamic-Island-style notch shows what Spotify is playing.

![Home screen with the Spotify notch](screenshots/01-home.jpg)

> **By [Tudor Adochiei](https://github.com/tudor-adochiei).** Built on
> [cleanyourtv](https://github.com/Gathin23/cleanyourtv) by Gathin (MIT): its debloat method, ADB tools and
> launcher. This repo is a showcase and a kit, not a fork of cleanyourtv.

---

## Before and after

| Before: stock Google TV | After |
|---|---|
| ![Stock Google TV](screenshots/00-before-stock-google-tv.jpg) | ![After](screenshots/01-home.jpg) |

## What changed on the TV

### 1. Debloat, fully reversible
- **37 packages disabled, nothing uninstalled:** TCL promo, telemetry and ad services, cast and mirroring,
  TCL Channel, the media player, the setup wizard.
- Done in small batches, with a screenshot after each one ([`kit/batch*.txt`](kit)).
- The full list, with a reason for each package, is in [`kit/debloat.txt`](kit/debloat.txt).
- One command puts it all back: [`kit/restore.sh`](kit/restore.sh).
- Kept on purpose: the TV app and HDMI inputs, Play Store and Play Services, Google Assistant, the firmware
  updater, the remote and Bluetooth.
- `com.mediatek.backgrounddetection` was found disabled and turned back **on**: this firmware needs it for
  deep standby.

### 2. A Home screen that's easy for everyone
- Six big dock tiles: **TV** first (live cable channels, one press for older family members), then
  YouTube, Netflix, Max, Disney+ and SkyShowtime. Everything else lives in an App library.
- **The colour follows the focus.** The stock app posters are gone. Instead, the selected app's colour
  washes down from the top over warm, grainy, analog-film backgrounds, a bit like an always-on display.
- Six wallpapers drawn in code ([`kit/theme/make_wallpapers.py`](kit/theme/make_wallpapers.py), CC0),
  rotating every 45 minutes.
- Fully in **Romanian**: the date, the menus and the App library ([translation](launcher-patch/01-centred-clock-and-romanian.patch)).

![The colour follows the focused app](screenshots/colour-follows-focus.gif)

### 3. Every remote button still works
- **Gear:** Google TV's own mini panel (quick settings, media card, notifications), not a bare Settings
  screen.
- **YouTube** and **Netflix** buttons work as before, and **held volume** still ramps up quickly.
- **Prime Video** button: Prime Video is disabled, so on Home this button opens **Spotify**.
- The trick behind this: the Google TV launcher stays installed for its panel, but is held back in the
  background. When it grabs Home, cleanyourtv's Home key helper sends it straight back.

### 4. The Spotify notch
A small app of its own ([`kit/notch/`](kit/notch), about 15 KB, no internet permission).

| On Home: between the date and Surse | On the screensaver: centred |
|---|---|
| ![Notch on Home](screenshots/06-notch-home.jpg) | ![Notch on the screensaver](screenshots/07-notch-screensaver.jpg) |

- Shows the cover, the title (a long one scrolls), the artist and three green bars while music plays.
- Slides in with a little bounce, pulses gently when the song changes, and hides when the music stops or
  another app opens.
- It works with any app that publishes a media session, not just Spotify.
- **What it can see:** it learns which app is in front from accessibility *window changes* and Android's
  usage record (package names only). It never reads screen content or handles keys, so held volume keeps
  working.
- It reads what's playing through notification access, which Android requires for that.
- **Two TCL quirks it handles:**
  - Pressing Home first opens Google TV for a split second. The notch re-checks 0.7 s later, so it
    comes back on its own.
  - TCL's boot guard blocks background services until the app is allowed (`AUTO_START`).

### 5. A screensaver without AI art
- Google's Ambient mode is replaced by the launcher's clock: big time, the Romanian date, the grain
  wallpaper dimmed underneath, and the notch centred above.
- A new `clock_centered` switch keeps the clock in the middle. It's fine on this LCD panel; leave it off
  on an OLED, where a still clock can burn in.

![Clock screensaver](screenshots/03-screensaver.jpg)

## More screenshots

| App library | Inputs |
|---|---|
| ![App library](screenshots/04-app-library.jpg) | ![Inputs](screenshots/05-inputs.jpg) |

| TV | YouTube | Netflix |
|---|---|---|
| ![](screenshots/02-colour-1-tv.jpg) | ![](screenshots/02-colour-2-youtube.jpg) | ![](screenshots/02-colour-3-netflix.jpg) |
| **Max** | **Disney+** | **SkyShowtime** |
| ![](screenshots/02-colour-4-hbomax.jpg) | ![](screenshots/02-colour-5-disney.jpg) | ![](screenshots/02-colour-6-skyshowtime.jpg) |

---

## Do it on your own TCL

Tested on: **TCL Smart TV Pro G08, Google TV / Android 14, firmware UTT2.250416.001 AU02, 1920x1080.**
Other TCL Google TV models are close, but check every package on your own set before you disable it.

You need a computer with Python 3, ADB debugging switched on in the TV's Developer options, and for the
launcher and the notch, JDK 17 and the Android SDK (platform 34).

1. **Start with cleanyourtv.** Clone it and read its [`PROMPT.md`](https://github.com/Gathin23/cleanyourtv/blob/main/PROMPT.md).
   Its safety rules apply here too: disable, never uninstall; back up first; leave the TV app, inputs,
   remote and Play Store alone.

   ```bash
   git clone https://github.com/Gathin23/cleanyourtv && cd cleanyourtv
   python3 -m venv tools/venv && tools/venv/bin/pip install -r tools/requirements.txt
   ```

2. **Copy this kit in:** this repo's `kit/` folder becomes `work/tcl-g08-115/` (cleanyourtv ignores
   `work/`). The scripts expect that path.

   ```bash
   cp -r /path/to/this-repo/kit work/tcl-g08-115
   export TV_HOST=192.168.1.50   # your TV's IP address
   ```

3. **Debloat in batches.** Read each `batch*.txt` first and comment out anything you use. Then run, one
   batch at a time:

   ```bash
   tools/disable.sh work/tcl-g08-115/batch1.txt
   ```

4. **Apply the launcher changes, then install the launcher.** Patch 01 adds the centred clock switch and
   Romanian. Patch 02 is this TV's dock and buttons. Edit `dock_apps` to your own apps.

   ```bash
   git apply /path/to/this-repo/launcher-patch/01-centred-clock-and-romanian.patch
   git apply /path/to/this-repo/launcher-patch/02-tcl-g08-config.patch
   work/tcl-g08-115/install-launcher.sh
   tools/theme.sh work/tcl-g08-115/theme
   ```

   Not Romanian? Remove `"locale"` from `kit/theme/config.json`, and the `set-app-locales` lines from
   `install-launcher.sh`.

5. **Build and install the notch** (optional):

   ```bash
   cd work/tcl-g08-115/notch && ./gradlew --no-daemon assembleRelease && cd -
   tools/venv/bin/python tools/b64push.py work/tcl-g08-115/notch/app/build/outputs/apk/release/app-release.apk /data/local/tmp/notch.apk
   tools/venv/bin/python tools/tv.py "pm install -r /data/local/tmp/notch.apk"
   tools/venv/bin/python tools/tv.py "cmd notification allow_listener tv.notch.nowplaying/tv.notch.nowplaying.NotchListener"
   tools/venv/bin/python tools/tv.py "appops set tv.notch.nowplaying AUTO_START allow; appops set tv.notch.nowplaying GET_USAGE_STATS allow; appops write-settings"
   tools/venv/bin/python tools/tv.py "settings put secure enabled_accessibility_services com.gathin.tvhome/.HomeKeyService:tv.notch.nowplaying/.NotchService"
   ```

   Its position is set for this launcher's top row at 1080p (`params()` in `NotchService.java`).

6. **The clock screensaver:**

   ```bash
   tools/venv/bin/python tools/tv.py "settings put secure screensaver_components com.gathin.tvhome/com.gathin.tvhome.ClockDream"
   ```

7. **Close ADB when you're done**, as cleanyourtv describes. Port 5555 is plaintext.

**Undo everything:** `work/tcl-g08-115/restore.sh` re-enables every package, removes the notch and puts
Google's screensaver back. `UNINSTALL_LAUNCHER=1` removes the launcher too.

More detail on each step, the remote's keycodes and the notes for this firmware: [`kit/README.md`](kit/README.md).

## What's in this repo

| Path | What |
|---|---|
| `kit/` | Drop-in folder for a cleanyourtv checkout: debloat batches, restore and install scripts, theme, notch source |
| `kit/theme/` | Theme config, six wallpapers and the script that draws them (CC0) |
| `kit/notch/` | The Now Playing notch app (Java, minSdk 26, built from source; no prebuilt APKs here) |
| `launcher-patch/` | `git apply` patches for cleanyourtv: centred clock + Romanian, and this TV's config.xml |
| `screenshots/` | Taken on the TV with `tools/tv.py --screenshot` |

## Notes
- These changes aren't part of cleanyourtv itself. Its maintainer keeps the core small on purpose. The
  Romanian translation also takes the launcher APK past cleanyourtv's 576 KB size limit.
- Not affiliated with TCL, Google, Spotify or any streaming service. App names and logos in the screenshots
  belong to their owners. Song titles and covers in the notch are whatever was playing.

## License
MIT, see [LICENSE](LICENSE). The patches change cleanyourtv's code, which is MIT © 2026 Gathin. The wallpapers are CC0.
