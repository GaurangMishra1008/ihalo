# Apna Fire TV Stick setup karo

Bina root kiye apne Fire TV Stick ko ad-free, fast aur Apple TV jaisi clean home screen wala banao. Har change undo ho sakta hai, aur Prime Video, Netflix, JioHotstar jaise apps chalte rahenge.

## Teen tareeke, jo easy lage wo chuno

| Tareeka | Kiske liye | Kya karna hai |
| --- | --- | --- |
| **AI se karwao (Recommended)** | Jinke paas Claude Code ya koi AI agent hai | Ek .md file do, AI sab kar dega |
| iHalo app (Beta) | Pro users ke liye | Computer pe app kholo, buttons dabao |
| Khud commands chalao | Jo seekhna chahte hain | Neeche diye steps |

## Pehle TV pe ye karo (teeno tareekon ke liye zaroori)

1. **Settings → My Fire TV → About** kholo.
2. Sabse upar wali line (device ka naam) pe **7 baar** click karo, jab tak "You are a developer" na aa jaye.
3. Wapas jaake **Settings → My Fire TV → Developer options** kholo.
4. **ADB debugging** aur **Apps from Unknown Sources** ON karo.
5. **Settings → My Fire TV → About → Network** mein TV ka **IP address** dekh lo (jaise `192.168.1.50`).

Computer aur TV **same Wi-Fi** pe hone chahiye.

## Tareeka 1: AI se karwao (Recommended)

**Recommended.** Sabse easy aur safe tareeka: AI har step samjhata hai aur har change se pehle poochta hai.

1. [iHalo-AI-Setup.md](iHalo-AI-Setup.md) file download karo.
2. Usse kisi folder mein rakh ke wahin Claude Code (ya koi bhi AI agent jo commands chala sake) kholo.
3. Likho: **"iHalo-AI-Setup.md padho aur mera Fire TV Stick setup karo"**
4. AI har change se pehle tumse poochega. Bas haan ya na bolo, aur TV pe aane wale message pe OK dabao.

## Tareeka 2: iHalo app (Beta)

**Beta:** iHalo abhi testing mode mein hai. Tabhi try karo jab tum pro ho, matlab ADB aur Fire TV settings samajhte ho. Baaki log Tareeka 1 (Recommended) ya Tareeka 3 use karo.

1. iHalo [Download](index.html#download) section se download karo.
2. File kholo. Browser mein iHalo khul jayega.
3. **Find my TV** dabao, phir apne TV ke aage **Connect** dabao.
4. TV pe "Allow USB debugging?" aayega. **Always allow** tick karke **OK** dabao.
5. Jo-jo chahiye wo chuno aur **Apply** dabao. Sab pehle jaisa karna ho to **Undo everything** dabao.

Windows pe warning aaye to **More info → Run anyway** dabao. Mac pe pehli baar file pe right-click karke **Open** chuno.

## Tareeka 3: Khud commands chalao

**ADB install karo:** Google se [Platform Tools](https://developer.android.com/tools/releases/platform-tools) download karke unzip karo. Phir usi folder mein Terminal ya Command Prompt kholo.

**TV se connect karo:**

```
adb connect 192.168.1.50:5555
```

TV pe OK dabao. `adb devices` chalane pe `device` likha aana chahiye.

**Amazon ke faltu apps band karo** (delete nahi hote, sirf band hote hain):

```
adb shell pm disable-user --user 0 com.amazon.kso.blackbird
adb shell pm disable-user --user 0 com.amazon.tv.acr
adb shell pm disable-user --user 0 com.amazon.media.recommendations
adb shell pm disable-user --user 0 com.amazon.sneakpeek
```

Poori list [English guide](guide-en.html) mein hai. Koi app wapas chalu karna ho: `adb shell pm enable <package>`

**Poore TV pe ads aur trackers block karo (AdGuard DNS):**

```
adb shell settings put global private_dns_mode hostname
adb shell settings put global private_dns_specifier dns.adguard-dns.com
```

**Menus fast karo:**

```
adb shell settings put global window_animation_scale 0.5
adb shell settings put global transition_animation_scale 0.5
adb shell settings put global animator_duration_scale 0.5
```

**Nayi home screen (iHalo Home):** [iHalo-Home.apk](https://github.com/{{REPO}}/releases/latest/download/iHalo-Home.apk) download karo, phir:

```
adb install -r iHalo-Home.apk
adb shell settings put secure enabled_accessibility_services app.ihalo.home/com.fireframe.home.HomeService
adb shell settings put secure accessibility_enabled 1
adb shell cmd notification allow_listener app.ihalo.home/com.fireframe.home.MediaListener
adb shell appops set app.ihalo.home GET_USAGE_STATS allow
```

**iHalo Helper** (power button se TV sleep, phone remote, clock screensaver). Isse iHalo Home ke baad install karo. [iHalo-Helper.apk](https://github.com/{{REPO}}/releases/latest/download/iHalo-Helper.apk) download karo, phir (last line mein apna city likho, ya `off`):

```
adb install -r iHalo-Helper.apk
adb shell pm grant app.ihalo.helper android.permission.READ_LOGS
adb shell dpm set-active-admin app.ihalo.helper/app.ihalo.helper.AdminReceiver
adb shell settings put secure screensaver_components app.ihalo.helper/app.ihalo.helper.ClockDream
adb shell am broadcast -f 0x20 -n app.ihalo.helper/app.ihalo.helper.BootReceiver --es weather_city "Mumbai"
```

Netflix button se koi aur app kholna ho to last line mein `--es netflix_button in.startv.hotstar` (JioHotstar) jod do. Phir home screen pe dock se upar jaake **Use mobile as remote** chuno aur phone camera se code scan karo.

**Bina ads ka YouTube:** [TizenTube Cobalt](https://github.com/reisxd/TizenTubeCobalt/releases/latest) se `cobalt-arm.apk` download karke `adb install cobalt-arm.apk` chalao.

Last mein `adb reboot` se TV restart karo.

## Koi problem aaye to

| Problem | Solution |
| --- | --- |
| TV nahi mil raha | Same Wi-Fi hai? ADB debugging ON hai? TV restart karke phir try karo. |
| `unauthorized` likha aaye | TV pe "Allow USB debugging?" mein OK dabao. |
| Home dabane pe Amazon ki screen khule | Upar wali do `settings put secure` commands phir se chalao. |
| Koi app chalna band ho gaya | Uska package `adb shell pm enable` se wapas chalu karo. |
