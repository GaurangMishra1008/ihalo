# अपना Fire TV Stick सेट कीजिए

बिना रूट किए Fire TV Stick को विज्ञापन-मुक्त, तेज़ और Apple TV जैसी साफ़ होम स्क्रीन वाला बनाइए। हर बदलाव वापस किया जा सकता है, और Prime Video, Netflix, JioHotstar जैसे ऐप चलते रहेंगे।

## तीन तरीके, जो आसान लगे वो चुनिए

| तरीका | किसके लिए | क्या करना है |
| --- | --- | --- |
| **AI से करवाइए (सुझाया गया)** | जिनके पास Claude Code या कोई AI एजेंट है | एक .md फ़ाइल दीजिए, AI सब कर देगा |
| iHalo ऐप (बीटा) | जो ADB जानते हैं | कंप्यूटर पर ऐप खोलिए, बटन दबाइए |
| खुद कमांड चलाइए | जो सीखना चाहते हैं | नीचे दिए स्टेप्स |

## पहले टीवी पर यह कीजिए (तीनों तरीकों के लिए ज़रूरी)

1. **Settings → My Fire TV → About** खोलिए।
2. सबसे ऊपर वाली लाइन (डिवाइस का नाम) पर **7 बार** क्लिक कीजिए, जब तक "You are a developer" न लिखा आए।
3. वापस जाकर **Settings → My Fire TV → Developer options** खोलिए।
4. **ADB debugging** और **Apps from Unknown Sources** चालू कीजिए।
5. **Settings → My Fire TV → About → Network** में टीवी का **IP address** देख लीजिए (जैसे `192.168.1.50`)।

कंप्यूटर और टीवी **एक ही Wi-Fi** पर होने चाहिए।

## तरीका 1: AI से करवाइए (सुझाया गया)

**सबसे अच्छा तरीका।** सबसे आसान और सुरक्षित: AI हर स्टेप समझाता है और हर बदलाव से पहले पूछता है।

1. [iHalo-AI-Setup.md](iHalo-AI-Setup.md) फ़ाइल डाउनलोड कीजिए।
2. उसे किसी फ़ोल्डर में रखकर वहीं Claude Code (या कोई दूसरा AI एजेंट जो कमांड चला सके) खोलिए।
3. लिखिए: **"iHalo-AI-Setup.md पढ़ो और मेरा Fire TV Stick सेट करो"**
4. AI हर बदलाव से पहले आपसे पूछेगा। बस हाँ या ना बोलिए, और टीवी पर आने वाले संदेश पर OK दबाइए।

## तरीका 2: iHalo ऐप (बीटा)

**बीटा:** iHalo अभी टेस्टिंग में है। इसे तभी आज़माइए जब आप ADB और Fire TV की सेटिंग्स समझते हों। बाकी लोग तरीका 1 (सुझाया गया) या तरीका 3 अपनाएँ।

1. iHalo को [Download](index.html#download) सेक्शन से डाउनलोड कीजिए।
2. फ़ाइल खोलिए। ब्राउज़र में iHalo खुल जाएगा।
3. **Find my TV** दबाइए, फिर अपने टीवी के आगे **Connect** दबाइए।
4. टीवी पर "Allow USB debugging?" आएगा। **Always allow** पर टिक करके **OK** दबाइए।
5. जो-जो चाहिए वो चुनिए और **Apply** दबाइए। सब पहले जैसा करना हो तो **Undo everything** दबाइए।

Windows पर चेतावनी आए तो **More info → Run anyway** दबाइए। Mac पर पहली बार फ़ाइल पर राइट-क्लिक करके **Open** चुनिए।

## तरीका 3: खुद कमांड चलाइए

**ADB इंस्टॉल कीजिए:** Google से [Platform Tools](https://developer.android.com/tools/releases/platform-tools) डाउनलोड करके unzip कीजिए। फिर उसी फ़ोल्डर में Terminal या Command Prompt खोलिए।

**टीवी से जुड़िए:**

```
adb connect 192.168.1.50:5555
```

टीवी पर OK दबाइए। `adb devices` चलाने पर `device` लिखा आना चाहिए।

**Amazon के फ़ालतू ऐप बंद कीजिए** (डिलीट नहीं होते, सिर्फ़ बंद होते हैं):

```
adb shell pm disable-user --user 0 com.amazon.kso.blackbird
adb shell pm disable-user --user 0 com.amazon.tv.acr
adb shell pm disable-user --user 0 com.amazon.media.recommendations
adb shell pm disable-user --user 0 com.amazon.sneakpeek
```

पूरी लिस्ट [English guide](guide-en.html) में है। किसी ऐप को वापस चालू करना हो: `adb shell pm enable <package>`

**पूरे टीवी पर विज्ञापन और ट्रैकर ब्लॉक कीजिए (AdGuard DNS):**

```
adb shell settings put global private_dns_mode hostname
adb shell settings put global private_dns_specifier dns.adguard-dns.com
```

**मेन्यू तेज़ कीजिए:**

```
adb shell settings put global window_animation_scale 0.5
adb shell settings put global transition_animation_scale 0.5
adb shell settings put global animator_duration_scale 0.5
```

**नई होम स्क्रीन (iHalo Home):** [iHalo-Home.apk](https://github.com/{{REPO}}/releases/latest/download/iHalo-Home.apk) डाउनलोड कीजिए, फिर:

```
adb install -r iHalo-Home.apk
adb shell settings put secure enabled_accessibility_services app.ihalo.home/com.fireframe.home.HomeService
adb shell settings put secure accessibility_enabled 1
adb shell cmd notification allow_listener app.ihalo.home/com.fireframe.home.MediaListener
adb shell appops set app.ihalo.home GET_USAGE_STATS allow
```

**iHalo Helper** (पावर बटन से टीवी स्लीप, फ़ोन रिमोट, घड़ी वाला स्क्रीनसेवर)। इसे iHalo Home के बाद इंस्टॉल कीजिए। [iHalo-Helper.apk](https://github.com/{{REPO}}/releases/latest/download/iHalo-Helper.apk) डाउनलोड कीजिए, फिर (आख़िरी लाइन में अपना शहर लिखिए, या `off`):

```
adb install -r iHalo-Helper.apk
adb shell pm grant app.ihalo.helper android.permission.READ_LOGS
adb shell dpm set-active-admin app.ihalo.helper/app.ihalo.helper.AdminReceiver
adb shell settings put secure screensaver_components app.ihalo.helper/app.ihalo.helper.ClockDream
adb shell am broadcast -f 0x20 -n app.ihalo.helper/app.ihalo.helper.BootReceiver --es weather_city "Mumbai"
```

Netflix बटन से कोई दूसरा ऐप खुलवाना हो तो आख़िरी लाइन में `--es netflix_button in.startv.hotstar` (JioHotstar) जोड़िए। फिर होम स्क्रीन पर डॉक से ऊपर जाकर **Use mobile as remote** चुनिए और फ़ोन के कैमरे से कोड स्कैन कीजिए।

**बिना विज्ञापन YouTube:** [TizenTube Cobalt](https://github.com/reisxd/TizenTubeCobalt/releases/latest) से `cobalt-arm.apk` डाउनलोड करके `adb install cobalt-arm.apk` चलाइए।

आख़िर में `adb reboot` से टीवी रीस्टार्ट कीजिए।

## कोई दिक्कत आए तो

| दिक्कत | हल |
| --- | --- |
| टीवी नहीं मिल रहा | एक ही Wi-Fi है? ADB debugging चालू है? टीवी रीस्टार्ट करके फिर कोशिश कीजिए। |
| `unauthorized` लिखा आए | टीवी पर "Allow USB debugging?" में OK दबाइए। |
| Home दबाने पर Amazon की स्क्रीन खुले | ऊपर वाली दो `settings put secure` कमांड फिर से चलाइए। |
| कोई ऐप चलना बंद हो गया | उसका पैकेज `adb shell pm enable` से वापस चालू कीजिए। |
