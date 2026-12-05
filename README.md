<div align="center">

<img src="docs/img/halo.svg" width="76" alt="iHalo logo">

# iHalo

### Your Fire TV, without the noise.

A calmer, faster, ad-free Fire TV Stick — an Apple&nbsp;TV-style home screen, Amazon's ads and
tracking switched off, ad-free YouTube, your phone as a remote, and a real power button.
**No root, and everything can be undone.**

[![Website & guides](https://img.shields.io/badge/Website%20%26%20guides-gaurangmishra1008.github.io%2Fihalo-8fe3cf?style=for-the-badge&labelColor=0b1416)](https://gaurangmishra1008.github.io/ihalo/)

![No root](https://img.shields.io/badge/no%20root-required-0b1416)
![Reversible](https://img.shields.io/badge/everything-reversible-0b1416)
![Free](https://img.shields.io/badge/price-free-0b1416)
![Beta](https://img.shields.io/badge/status-beta-e3a08f)

$\color{#e08f8f}{\textsf{Note: tested and built only for the Fire TV Stick (3rd Gen) on Fire OS 7.7.1.8}}$

</div>

---

<div align="center">

[<img src="docs/video/ihalo-demo.gif" width="640" alt="iHalo home screen demo">](https://github.com/GaurangMishra1008/ihalo/raw/main/docs/video/ihalo-home-demo.mp4)

**▶ [Watch the full demo](https://github.com/GaurangMishra1008/ihalo/raw/main/docs/video/ihalo-home-demo.mp4)** &nbsp;·&nbsp; <sub>the real thing, recorded on a Fire TV Stick. Scan the code on the TV and your phone becomes the remote.</sub>

</div>

<table>
<tr>
<td width="50%"><img src="docs/img/apps.jpg" alt="All apps below the dock"><br><sub><b>All apps</b> — one scroll below the dock</sub></td>
<td width="50%"><img src="docs/img/idle.jpg" alt="Idle clock screensaver"><br><sub><b>Idle</b> — a quiet clock, then sleep</sub></td>
</tr>
<tr>
<td width="50%"><img src="docs/img/bubble.jpg" alt="Phone remote QR bubble on the TV"><br><sub><b>Scan to pair</b> — the QR bubble on the TV</sub></td>
<td width="50%" align="center"><img src="docs/img/remote.jpg" alt="Phone remote" height="300"><br><sub><b>Phone remote</b> — no app to install</sub></td>
</tr>
</table>

## What you get

- **◎ iHalo Home** — an Apple TV-style home screen: big clock, greeting and weather, a dock of your apps with a sliding glass lens, and all your apps one scroll below.
- **⊘ No Amazon ads** — sponsored rows, autoplay previews and on-screen content tracking switched off.
- **⚡ Faster** — background bloat disabled, so more free memory and quicker apps on a small stick.
- **▶ Ad-free YouTube** — TizenTube Cobalt: YouTube's TV app with ads and sponsor segments skipped.
- **⛨ Ad-blocking DNS** — AdGuard DNS blocks ad and tracker domains for every app on the TV.
- **▢ Your phone is a remote** — scan the code on the home screen: sleep, mute, pause, arrows and apps from any phone on the Wi-Fi. No app to install.
- **⏻ A real power button** — the remote's power button puts the *stick* to sleep, and Bluetooth speakers let go so they can switch off too.
- **◷ Clock screensaver** — a quiet clock with the weather after 10 idle minutes, then sleep.
- **↺ Undo anytime** — nothing is deleted from the system; every change is recorded and can be turned back.

Your streaming apps, including Prime Video, keep working.

## Three ways to set it up

1. **Let an AI agent do it (recommended).** Give [iHalo-AI-Setup.md](ihalo-pc/iHalo-AI-Setup.md) to Claude Code
   or a similar agent and say *"Follow iHalo-AI-Setup.md and set up my Fire TV Stick."* It explains every step and asks before each change.
2. **The iHalo app (beta).** Download it from the [latest release](../../releases/latest), open it, press Apply.
3. **By hand.** Follow the [guides on the website](https://gaurangmishra1008.github.io/ihalo/) — English, हिंदी, Hinglish — every command explained.

> **Beta.** The iHalo PC app is in testing. Try it if you're comfortable with ADB. Everyone else: use the AI
> setup file (recommended) or the step-by-step guide on the website.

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

```sh
cd ihalo-pc && ./build.sh                                   # APKs + programs into ihalo-pc/dist/
cd ../ihalo-site && IHALO_REPO=GaurangMishra1008/ihalo IHALO_OUT=../docs python3 build.py
```

## Credits

iHalo Home is built on [FireFrame](https://github.com/dyascj/FireFrame) by dyascj (MIT).
Ad-free YouTube is [TizenTube Cobalt](https://github.com/reisxd/TizenTubeCobalt) by reisxd. Ad blocking uses
[AdGuard DNS](https://adguard-dns.io). Weather from [Open-Meteo](https://open-meteo.com).

---

<div align="center">
<sub>Not made by or affiliated with Amazon. Fire TV is a trademark of Amazon.com, Inc. or its affiliates.<br>
Use at your own risk; every change can be undone.</sub>
</div>
