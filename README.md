# Twisted Home

A plain, private home screen for Fire TV (Fire OS sticks), styled like the Twisted Genetics MUTATOR panel. Big text, your favourite apps up top, everything else in a grid below. No ads, no rows of "sponsored" content, no tracking.

## Why it's safe to type passwords with it installed

Twisted Home **can't see what you type in other apps**. When you open YouTube (or anything else), that app is in front and the on-screen keyboard sends your typing straight to it.

On purpose, the app has:

- **No internet permission.** Android won't let it open a network connection, so it can't send anything off the stick.
- **No accessibility service.** Those can watch the screen and button presses. Most "take over the Home button" tools rely on them, which is why this app doesn't.
- **No keyboard (input method).** It never handles text input for other apps.
- **No third-party libraries.** Every line that runs is in this repo. (The only outside files are the Montserrat font files, used under the SIL Open Font License: see `app/src/main/assets/fonts/OFL.txt`.)
- **Backups turned off** (`allowBackup="false"`). It only stores which apps are favourites or hidden anyway.

Tip: for YouTube, choose the sign-in option that shows a code and enter it on your phone at **yt.be/activate**. Then no password gets typed on the TV at all. Netflix, Disney+ and most other big apps offer the same kind of phone sign-in.

## What it does

- **Favourites row:** big tiles for the apps you use most. Reorder them with *Move left / Move right*.
- **All apps:** every app on the stick, A–Z, using each app's TV banner where it has one.
- **Hide apps** you never use (Amazon extras etc.). Bring them back from *Options › Hidden apps*.
- **Hold Select** on any tile, or press **☰** on the remote, for the app menu.
- **Back** returns to the top instead of leaving.
- **Settings** button opens the Fire TV settings.
- **MUTATOR look:** matte black panel, white Montserrat lettering, the helix logo, a "screen" for the clock, and a mint outline on whatever is selected. The selected app's name lights up mint.
- **Wallpaper:** a neon corridor behind everything, under a dark tint so the text stays readable. To change it, replace `app/src/main/res/drawable-nodpi/wallpaper.jpg` with any 1920 x 1080 JPEG.

## Build it

**GitHub Actions (no Android Studio needed):** push this folder to a GitHub repo. Every push builds `TwistedHome.apk` (under *Actions › latest run › Artifacts*). Push a tag like `v1.0.0` and it's attached to a GitHub Release as well.

**Android Studio:** *File › Open* this folder, then *Build › Build App Bundle(s) / APK(s) › Build APK(s)*.

### Optional: a fixed signing key

Without one, each CI build is signed with a new throwaway key. That means installing a newer build means uninstalling the old one first, which loses your favourites. To avoid that, make a key once:

```bash
keytool -genkeypair -v -keystore twistedhome.jks -alias twistedhome \
  -keyalg RSA -keysize 4096 -validity 10000
base64 -i twistedhome.jks | pbcopy   # macOS: copies it to the clipboard
```

Then in the repo go to *Settings › Secrets and variables › Actions* and add `KEYSTORE_BASE64` (paste), `KEYSTORE_PASSWORD`, `KEY_ALIAS` (`twistedhome`) and `KEY_PASSWORD`. Keep the `.jks` file safe, and never commit it (it's already in `.gitignore`).

## Install it on the Fire TV

1. On the Fire TV go to *Settings › My Fire TV › About*, select the device name **7 times** to unlock *Developer Options*. Then in *Developer Options*, switch on **ADB debugging**.
2. Find the stick's IP address under *Settings › My Fire TV › About › Network*.
3. On your Mac (`brew install android-platform-tools` if you don't already have `adb`):

   ```bash
   adb connect 192.168.1.50:5555      # use your stick's IP; accept the prompt on the TV
   adb install -r TwistedHome.apk
   ```

4. Twisted Home now appears in *Your Apps*. Once it's set up, you can switch **ADB debugging** back off.

`adb install` doesn't need "Apps from unknown sources" switched on, so that can stay off.

## Getting to it quickly

Amazon's current firmware won't let any app take over the remote's **Home** button. Every workaround has been patched, blacklisted, or needs updates turned off. So Home still goes to Amazon's screen (handy for the Appstore). The options:

- **Open at start-up:** *Options › Open at start-up* opens Twisted Home whenever the stick powers up. On Fire OS 8 sticks (Android 11) the app will tell you it needs a one-time permission first:

  ```bash
  adb shell appops set uk.co.twistedgenetics.home SYSTEM_ALERT_WINDOW allow
  ```

  This only covers a real power-up. Waking from sleep goes to Amazon's screen.
- **Pin it** to the front of Amazon's app row so it's one click from Home.
- **Remote button:** the Alexa Voice Remote Pro and some cheap third-party Fire TV remotes have programmable buttons. Amazon only lets these open Appstore apps, so a small "opener" app from the Appstore is needed in between.
- **Rooted stick:** on an unlocked stick, Twisted Home can be the real Home screen. See the next section.

## Rooted stick: make Twisted Home the real Home screen

With root, Amazon's home screen can be switched off. The remote's **Home** button then goes straight to Twisted Home: no ads, no workarounds.

**Which sticks:** the Fire TV Stick 4K 2nd Gen (2023, `mantra`), 4K Max 2nd Gen (`karat`) and 4K Plus, on Fire OS 8. These can be rooted and bootloader-unlocked with the XDA tools:

- [Temp ROOT] Fire TV Stick 4K 2nd Gen series (karat/mantra): <https://xdaforums.com/t/temp-root-fire-tv-stick-4k-2nd-gen-series-karat-mantra.4798627/>
- [UNLOCK][ROOT][TWRP][UNBRICK] Fire TV Stick 4K 2nd Gen series (karat/mantra): <https://xdaforums.com/t/unlock-root-twrp-unbrick-fire-tv-stick-4k-2nd-gen-series-karat-mantra.4798951/>

Follow those threads for the root and unlock themselves. This section only covers what to do once you have a root shell.

### Before you start

- **Don't take Amazon updates.** A newer Fire OS can patch the exploit. The temp root switches off Amazon's update service by default. Leave it off.
- **Only use files from the XDA threads and the amonet GitHub.** "Jailbreak" downloads from anywhere else can carry malware.
- **Don't touch the LK, TEE or preloader partitions** from the root shell. The thread warns that damaging them permanently bricks the stick, and there's no recovery path for that.
- **Leave ADB debugging on** until you've checked that Home works. ADB is your way back if something goes wrong.

### Switch it over

1. Install Twisted Home (see above) and open it once.
2. Turn on *Options › Use as Home app*. **Do this first.** If Amazon's home screen is switched off while no other Home app is registered, the stick drops to a blank fallback screen.
3. From your Mac, open a root shell and run:

   ```bash
   adb shell
   su
   cmd package set-home-activity uk.co.twistedgenetics.home/.HomeAlias
   pm disable com.amazon.firehomestarter
   pm disable com.amazon.tv.launcher/.ui.HomeActivity_vNext
   exit
   exit
   ```

   This switches off only the *home screen part* of Amazon's launcher and its "Home starter". The rest of the launcher package stays on. **Don't** run `pm disable com.amazon.tv.launcher` on the whole package: that hides the Fire TV Settings pages, and Twisted Home's Settings button would stop working.

4. Press **Home** on the remote. Twisted Home should open. If Android asks which Home app to use, pick Twisted Home and choose *Always*.
5. Restart the stick (*Settings › My Fire TV › Restart*) and check it comes up in Twisted Home. *Options › Open at start-up* isn't needed any more, so you can switch it off.

### Undo it

```bash
adb shell
su
pm enable com.amazon.tv.launcher/.ui.HomeActivity_vNext
pm enable com.amazon.firehomestarter
exit
exit
```

Then turn *Options › Use as Home app* off. The Home button goes back to Amazon's screen.

**If the stick gets stuck on a blank screen:** it's Amazon's fallback Home. Connect with `adb connect <stick-ip>:5555` and run the undo commands above.

### The trade-off

Keeping the unlock means keeping Amazon's updates off, so the stick stops getting security fixes. And it now has root, on a device where you type passwords. Twisted Home itself doesn't change: it still has no internet permission and never sees your typing. But the stick as a whole is less locked down than before. Phone-code sign-ins (YouTube at **yt.be/activate**, Netflix, Disney+ and so on) matter more from here on: no password gets typed on the TV at all.

## Compatibility

- Fire OS 6, 7 and 8 sticks, Cubes and Fire TV smart TVs (Android 7.1 to 11).
- **Not** the Vega OS models (Fire TV Stick 4K Select, the 2026 Wi-Fi 6 Fire TV Stick HD, and the 2026 Fire TV Stick 4K). Those can't install apps from outside Amazon's Appstore.
- It also works as an ordinary launcher on any Android TV / Google TV box.
