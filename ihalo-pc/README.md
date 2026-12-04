# iHalo (Beta)

> **Beta, in testing.** Try it if you're comfortable with ADB and Fire TV settings. Everything it changes can be undone.

A clean, Apple TV-style home screen and a one-click cleanup for the Amazon Fire TV Stick. No root.
iHalo is a small app for your computer: it finds the TV on your Wi-Fi and sets everything up over ADB.
Not made by or affiliated with Amazon.

## What it does (each one optional, all undoable)

- **iHalo Home**: a new home screen with a big clock, weather, your Bluetooth devices, and all your apps
  (press Down from the dock). The Home button opens it.
- **Turns off Amazon's bloat**: ads, screen tracking, telemetry, shopping and unused Amazon apps (Alexa optional).
  Apps are disabled, never deleted.
- **Blocks ads and trackers** with AdGuard's free DNS.
- **Ad-free YouTube**: installs [TizenTube Cobalt](https://github.com/reisxd/TizenTubeCobalt).
- **Faster animations** and optional **sleep timers**.

## Use it

1. On the TV: Settings > My Fire TV > About, click the device name 7 times. Then Settings > My Fire TV >
   Developer options: turn on **ADB debugging**.
2. Run iHalo on a computer on the same Wi-Fi:
   - Windows: `iHalo-windows.exe` (if SmartScreen warns, choose More info > Run anyway).
   - Mac: `iHalo-mac-apple-silicon` (M1 and newer) or `iHalo-mac-intel`. The first time, right-click it and choose Open.
   - Linux: `iHalo-linux`.
3. It opens in your browser. Press **Find my TV**, then **Connect**, and press OK on the TV's
   "Allow USB debugging?" prompt.
4. Pick what you want and press **Apply**. **Undo everything** puts the TV back the way it was.

The first run downloads ADB (Android Platform Tools, about 7 MB) from Google.

## Build

Needs Go 1.22+, Java 17 and the Android SDK (for the launcher): `./build.sh` builds `dist/` for Mac, Windows and Linux.

## Credits

iHalo Home is based on [FireFrame](https://github.com/dyascj/FireFrame) by dyascj (MIT licence).
YouTube app: [TizenTube Cobalt](https://github.com/reisxd/TizenTubeCobalt). DNS: [AdGuard DNS](https://adguard-dns.io).
