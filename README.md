# iHalo

A calmer, faster, ad-free Fire TV Stick. An Apple TV-style home screen, Amazon's ads and tracking switched off,
ad-free YouTube, your phone as a remote, and a real power button. No root, and everything can be undone.
$\color{red}{\text{NOTE: TESTED ONLY ON Fire TV Stick (3rd Gen) , Fire OS 7.7.1.8}}$

**Website, guides (English, हिंदी, Hinglish) and downloads: https://gaurangmishra1008.github.io/ihalo/**

> **Beta.** The iHalo PC app is in testing. Try it if you're comfortable with ADB. Everyone else: use the AI
> setup file (recommended) or the step-by-step guide on the website.

## Three ways to set it up

1. **Let an AI agent do it (recommended):** give [iHalo-AI-Setup.md](ihalo-pc/iHalo-AI-Setup.md) to Claude Code
   or a similar agent and say "Follow iHalo-AI-Setup.md and set up my Fire TV Stick."
2. **The iHalo app (beta):** download it from the [latest release](../../releases/latest), open it, press Apply.
3. **By hand:** the guides on the website, every command explained.

## What's in here

| Folder | What it is |
| --- | --- |
| `FireFrame-src/` | **iHalo Home**, the home screen (`app.ihalo.home`): a fork of [FireFrame](https://github.com/dyascj/FireFrame) with the Apple TV-style dock and app shelf, glass focus lens, Now playing, idle clock, system chips and the phone-remote QR code. Built by `build-ihalo.sh`. |
| `sleep-app/` | **iHalo Helper** (`app.ihalo.helper`): the remote's power button sleeps the TV, the phone remote (a web page on port 8095), the clock screensaver, speakers let go on sleep, and optional remaps of the Netflix and Music buttons. `./build.sh public`. |
| `ihalo-pc/` | **The iHalo app** for Windows, Mac and Linux (Go): finds the TV, applies or undoes everything over ADB. `./build.sh` builds both APKs and all four programs into `dist/`. |
| `ihalo-site/` | The website: `python3 build.py` turns the guides into pages. `docs/` is its built copy, served by GitHub Pages. |

## Building

Needs Java 17, the Android SDK (platform 34/35, build-tools 34 and 35), Go 1.22+ and Python 3.
The APKs are signed with your own key: make one with `keytool -genkeypair -keystore FireFrame-src/ihalo.keystore -alias ihalo`
(and set `KEYSTORE_PASS` and `IHALO_KEYSTORE_PASS` to its password). iHalo Home and iHalo Helper must be signed with the same key: the home screen
only takes the phone remote's keys from a helper signed like itself.

```
cd ihalo-pc && ./build.sh                                   # APKs + programs into ihalo-pc/dist/
cd ../ihalo-site && IHALO_REPO=GaurangMishra1008/ihalo IHALO_OUT=../docs python3 build.py
```

## Credits

iHalo Home is built on [FireFrame](https://github.com/dyascj/FireFrame) by dyascj (MIT).
Ad-free YouTube is [TizenTube Cobalt](https://github.com/reisxd/TizenTubeCobalt) by reisxd. Ad blocking uses
[AdGuard DNS](https://adguard-dns.io). Weather from [Open-Meteo](https://open-meteo.com).

Not made by or affiliated with Amazon. Fire TV is a trademark of Amazon.com, Inc. or its affiliates.
Use at your own risk; every change can be undone.
