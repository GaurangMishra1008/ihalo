# Set up your Fire TV Stick

Turn a stock Fire TV Stick into an ad-free, faster TV box with a clean Apple TV-style home screen, without rooting it. Every change can be undone, and Prime Video, Netflix, JioHotstar and your other apps keep working.

Tested on a Fire TV Stick 3rd Gen (Fire OS 7). Fire OS 6, 7 and 8 sticks should work. Sticks on **Vega OS** (Fire TV Stick 4K Select, Fire TV Stick HD 2025) can't install Android apps, so this doesn't apply to them.

## Pick your way

| Way | For | What you do |
| --- | --- | --- |
| **Ask an AI (recommended)** | Anyone with Claude Code or another AI agent | Give it one .md file, it does the rest |
| iHalo app (Beta) | People comfortable with ADB | Open the app on your computer, press buttons |
| Run the commands | Anyone who wants to learn | Follow the steps below |

## First, on the TV (needed for every way)

1. Open **Settings → My Fire TV → About**.
2. Click the first line (the device name) **7 times**, until it says you are a developer.
3. Go back to **Settings → My Fire TV → Developer options**.
4. Turn on **ADB debugging** and **Apps from Unknown Sources**.
5. Note the TV's **IP address**: **Settings → My Fire TV → About → Network** (looks like `192.168.1.50`).

Your computer and the TV must be on the **same Wi-Fi**.

## Way 1: Ask an AI (recommended)

**Recommended.** The easiest and safest way: the AI explains each step and asks before every change.

1. Download [iHalo-AI-Setup.md](iHalo-AI-Setup.md).
2. Put it in a folder and open Claude Code (or any AI agent that can run commands) there.
3. Say: **"Follow iHalo-AI-Setup.md and set up my Fire TV Stick."**
4. The AI asks before every change. Answer yes or no, and press OK on the TV when asked.

## Way 2: iHalo app (Beta)

**Beta, in testing.** Try it if you're comfortable with ADB and Fire TV settings. Everyone else: use way 1 (recommended) or way 3.

1. Download iHalo from the [Download](index.html#download) section.
2. Open it. It opens in your browser.
3. Press **Find my TV**, then **Connect** next to your TV.
4. On the TV, "Allow USB debugging?" appears. Tick **Always allow** and press **OK**.
5. Pick what you want and press **Apply**. **Undo everything** puts the TV back the way it was.

On Windows, if SmartScreen warns you, choose **More info → Run anyway**. On a Mac, the first time, right-click the file and choose **Open**.

## Way 3: Run the commands

**Get ADB:** download [Platform Tools](https://developer.android.com/tools/releases/platform-tools) from Google and unzip it. Open a terminal (Command Prompt on Windows) in that folder.

**Connect to the TV:**

```
adb connect 192.168.1.50:5555
```

Press OK on the TV. `adb devices` should then show `device`.

**Turn off Amazon's bloat.** Apps are disabled, not deleted:

```
adb shell pm disable-user --user 0 com.amazon.kso.blackbird
```

| Group | Packages |
| --- | --- |
| Ads and screen tracking | `com.amazon.kso.blackbird`, `com.amazon.ftvads.deeplinking`, `com.amazon.tv.acr`, `com.amazon.hybridadidservice`, `com.amazon.media.recommendations`, `com.amazon.sneakpeek`, `com.amazon.tigris` |
| Telemetry and logs | `com.amazon.tv.fw.metrics`, `com.amazon.wirelessmetrics.service`, `com.amazon.dp.logger`, `com.amazon.neo.minerva.logcat`, `com.amazon.logan`, `com.amazon.perfc` |
| Shopping and unused apps | `com.amazon.shoptv.client`, `com.amazon.shoptv.firetv.client`, `com.amazon.minitv.android.app`, `com.amazon.bueller.photos`, `com.amazon.bueller.music`, `com.amazon.tahoe`, `com.amazon.gamehub`, `com.amazon.tv.releasenotes` |
| Forced updates (optional) | `com.amazon.tv.forcedotaupdater.v2`, `com.amazon.tv.easyupgrade` |
| Alexa (optional) | `com.amazon.vizzini`, `com.amazon.alexa.externalmediaplayer.fireos`, `com.amazon.alexamediaplayer.runtime.ftv`, `com.amazon.tv.alexaalerts`, `com.amazon.tv.alexanotifications` |

Keep on: Prime Video, the Amazon Appstore, Settings, the keyboard, Bluetooth, WebView and the Silk browser. To turn an app back on: `adb shell pm enable <package>`.

**Block ads and trackers on the whole TV (AdGuard DNS):**

```
adb shell settings put global private_dns_mode hostname
adb shell settings put global private_dns_specifier dns.adguard-dns.com
```

**Faster menus:**

```
adb shell settings put global window_animation_scale 0.5
adb shell settings put global transition_animation_scale 0.5
adb shell settings put global animator_duration_scale 0.5
```

**New home screen (iHalo Home):** download [iHalo-Home.apk](https://github.com/{{REPO}}/releases/latest/download/iHalo-Home.apk), then:

```
adb install -r iHalo-Home.apk
adb shell settings put secure enabled_accessibility_services app.ihalo.home/com.fireframe.home.HomeService
adb shell settings put secure accessibility_enabled 1
adb shell cmd notification allow_listener app.ihalo.home/com.fireframe.home.MediaListener
adb shell appops set app.ihalo.home GET_USAGE_STATS allow
```

**iHalo Helper** (power button sleeps the TV, phone remote, clock screensaver). Install it after iHalo Home. Download [iHalo-Helper.apk](https://github.com/{{REPO}}/releases/latest/download/iHalo-Helper.apk), then (put your city in the last line, or `off`):

```
adb install -r iHalo-Helper.apk
adb shell pm grant app.ihalo.helper android.permission.READ_LOGS
adb shell dpm set-active-admin app.ihalo.helper/app.ihalo.helper.AdminReceiver
adb shell settings put secure screensaver_components app.ihalo.helper/app.ihalo.helper.ClockDream
adb shell am broadcast -f 0x20 -n app.ihalo.helper/app.ihalo.helper.BootReceiver --es weather_city "Mumbai"
```

To make the Netflix button open another app, add `--es netflix_button in.startv.hotstar` (JioHotstar) to the last line. Then on the home screen, press up from the dock to **Use mobile as remote** and scan the code.

**Ad-free YouTube:** download `cobalt-arm.apk` from [TizenTube Cobalt](https://github.com/reisxd/TizenTubeCobalt/releases/latest) and run `adb install cobalt-arm.apk`.

Finish with `adb reboot`.

## If something goes wrong

| Problem | Fix |
| --- | --- |
| The TV isn't found | Same Wi-Fi? ADB debugging still on? Restart the TV and try again. |
| It says `unauthorized` | Press OK on "Allow USB debugging?" on the TV. |
| Home opens Amazon's screen again | Run the two `settings put secure` commands again. |
| An app stopped working | Turn its package back on with `adb shell pm enable <package>`. |
| A browser says it can't link to WebView | Use Silk (keep `com.amazon.cloud9` on). |
| Everything back to stock | iHalo's **Undo everything**, or `adb shell pm enable` for each package. |
