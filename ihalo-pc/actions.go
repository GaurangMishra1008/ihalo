package main

import (
	"encoding/json"
	"errors"
	"fmt"
	"io"
	"net/http"
	"os"
	"path/filepath"
	"regexp"
	"strings"
	"time"

	_ "embed"
)

//go:embed assets/ihalo-home.apk
var launcherAPK []byte

//go:embed assets/ihalo-helper.apk
var helperAPK []byte

const (
	launcherPkg     = "app.ihalo.home"
	launcherService = "app.ihalo.home/com.fireframe.home.HomeService"
	mediaListener   = "app.ihalo.home/com.fireframe.home.MediaListener"
	tizenPkg        = "io.gh.reisxd.tizentube.cobalt"
	helperPkg       = "app.ihalo.helper"
	helperCls       = "app.ihalo.helper/app.ihalo.helper."
)

// What the remote's Netflix and Amazon Music buttons may open instead (iHalo Helper). "" keeps the button as it is.
var buttonApps = map[string]bool{"": true, "in.startv.hotstar": true, "com.amazon.firetv.youtube": true,
	tizenPkg: true, "com.amazon.firebat": true, "com.amazon.avod": true, "com.jio.media.jiotvplus": true,
	"com.netflix.ninja": true, "com.spotify.tv.android": true}

// Groups of Amazon apps that are turned off. Disabled, never deleted: Undo turns them all back on.
// Never listed: Prime Video, the Appstore, Settings, the keyboard, Bluetooth, WebView, Silk.
type group struct {
	ID, Name, Note string
	Packages       []string
}

var groups = []group{
	{"ads", "Ads and screen tracking", "Amazon's ads, autoplaying previews, and the service that tracks what's on screen.", []string{
		"com.amazon.kso.blackbird", "com.amazon.ftvads.deeplinking", "com.amazon.tv.acr", "com.amazon.hybridadidservice",
		"com.amazon.media.recommendations", "com.amazon.sneakpeek", "com.amazon.tigris"}},
	{"telemetry", "Telemetry and logs", "Usage reports and logs sent to Amazon.", []string{
		"com.amazon.tv.fw.metrics", "com.amazon.wirelessmetrics.service", "com.amazon.dp.logger",
		"com.amazon.neo.minerva.logcat", "com.amazon.logan", "com.amazon.perfc", "com.amazon.spiderpork"}},
	{"extras", "Shopping, promos and unused Amazon apps", "Shopping on TV, Amazon miniTV, Photos, Music, Kids, games hub, tutorials, smart-home and multi-room audio services.", []string{
		"com.amazon.shoptv.client", "com.amazon.shoptv.firetv.client", "com.amazon.minitv.android.app",
		"com.amazon.bueller.photos", "com.amazon.bueller.music", "com.amazon.tahoe", "com.amazon.gamehub",
		"com.amazon.storm.lightning.tutorial", "com.amazon.tmm.tutorial", "com.amazon.tv.releasenotes",
		"com.amazon.tv.matter", "com.amazon.tv.mattercohost", "com.amazon.whad", "com.amazon.whasettings",
		"com.amazon.audiohome", "com.amazon.wha.mediabrowserservice", "com.amazon.spotify.mediabrowserservice",
		"com.amazon.ods.kindleconnect", "com.amazon.rtcsessioncontroller", "com.amazon.hedwig",
		"com.amazon.wifilocker", "com.amazon.d3", "com.amazon.cardinal"}},
	{"updates", "Forced Amazon updates", "The services that push Fire OS updates and upgrade prompts.", []string{
		"com.amazon.tv.forcedotaupdater.v2", "com.amazon.tv.easyupgrade"}},
	{"alexa", "Alexa", "Voice search on the remote stops working.", []string{
		"com.amazon.vizzini", "com.amazon.vizzini.ftvcds", "com.amazon.alexa.externalmediaplayer.fireos",
		"com.amazon.alexamediaplayer.runtime.ftv", "com.amazon.alexadirectivebrokerservice",
		"com.amazon.alexa.datastore.app", "com.amazon.aca", "com.amazon.tv.alexaalerts", "com.amazon.tv.alexanotifications"}},
}

type Options struct {
	Groups     []string `json:"groups"`
	DNS        bool     `json:"dns"`
	Animations bool     `json:"animations"`
	Sleep      bool     `json:"sleep"`
	Launcher   bool     `json:"launcher"`
	Name       string   `json:"name"`
	City       string   `json:"city"`
	TizenTube  bool     `json:"tizentube"`
	Helper     bool     `json:"helper"`
	Netflix    string   `json:"netflix"` // package the Netflix button opens, "" = unchanged
	Music      string   `json:"music"`   // the same for the Amazon Music button
}

type DeviceInfo struct {
	Serial  string `json:"serial"`
	Name    string `json:"name"`
	Model   string `json:"model"`
	FireOS  string `json:"fireos"`
	RAMFree int    `json:"ramFree"`
	Storage string `json:"storage"`
	ABI     string `json:"abi"`
}

var memRe = regexp.MustCompile(`MemAvailable:\s+(\d+)`)

func deviceInfo(serial string) DeviceInfo {
	d := DeviceInfo{Serial: serial}
	d.Model = shell(serial, "getprop ro.product.model")
	d.FireOS = shell(serial, "getprop ro.build.version.name")
	d.Name = shell(serial, "settings get global device_name")
	if d.Name == "null" {
		d.Name = ""
	}
	d.ABI = shell(serial, "getprop ro.product.cpu.abilist")
	if m := memRe.FindStringSubmatch(shell(serial, "cat /proc/meminfo")); m != nil {
		var kb int
		fmt.Sscan(m[1], &kb)
		d.RAMFree = kb / 1024
	}
	lines := strings.Split(shell(serial, "df -h /data"), "\n")
	if len(lines) > 1 {
		f := strings.Fields(lines[len(lines)-1])
		if len(f) >= 4 {
			d.Storage = f[3] + " free of " + f[1]
		}
	}
	return d
}

func pkgSet(list string) map[string]bool {
	m := map[string]bool{}
	for _, l := range strings.Split(list, "\n") {
		if strings.HasPrefix(l, "package:") {
			m[strings.TrimSpace(l[8:])] = true
		}
	}
	return m
}

func installed(serial, pkg string) bool { return pkgSet(shell(serial, "pm list packages "+pkg))[pkg] }

// The accessibility services, with ours added (and any other FireFrame-based Home service taken out, so only
// one launcher answers the Home button).
func servicesWith(serial, add string) string {
	cur := shell(serial, "settings get secure enabled_accessibility_services")
	var keep []string
	for _, s := range strings.Split(cur, ":") {
		s = strings.TrimSpace(s)
		if s == "" || s == "null" || strings.Contains(s, "com.fireframe.home.HomeService") {
			continue
		}
		keep = append(keep, s)
	}
	if add != "" {
		keep = append(keep, add)
	}
	return strings.Join(keep, ":")
}

func quote(s string) string { return "'" + strings.ReplaceAll(s, "'", `'\''`) + "'" }

func apply(serial string, o Options, log func(string)) error {
	if len(o.Groups) > 0 {
		log("Turning off Amazon apps…")
		off, skipped := 0, 0
		disabled := pkgSet(shell(serial, "pm list packages -d"))
		all := pkgSet(shell(serial, "pm list packages"))
		for _, g := range groups {
			if !contains(o.Groups, g.ID) {
				continue
			}
			for _, p := range g.Packages {
				if !all[p] || disabled[p] {
					continue // not on this model, or already off
				}
				out := shell(serial, "pm disable-user --user 0 "+p)
				if strings.Contains(out, "disabled-user") {
					off++
				} else {
					skipped++
				}
			}
		}
		log(fmt.Sprintf("  %d apps turned off%s.", off, map[bool]string{true: fmt.Sprintf(", %d refused by Fire OS (skipped)", skipped), false: ""}[skipped > 0]))
	}
	if o.DNS {
		log("Blocking ads and trackers with AdGuard DNS…")
		shell(serial, "settings put global private_dns_mode hostname")
		shell(serial, "settings put global private_dns_specifier dns.adguard-dns.com")
	}
	if o.Animations {
		log("Making animations faster…")
		for _, k := range []string{"window_animation_scale", "transition_animation_scale", "animator_duration_scale"} {
			shell(serial, "settings put global "+k+" 0.5")
		}
	}
	if o.Sleep {
		log("Screen off after 10 idle minutes, sleep after 15…")
		shell(serial, "settings put system screen_off_timeout 600000")
		shell(serial, "settings put secure sleep_timeout 900000")
	}
	if o.Launcher {
		log("Installing iHalo Home…")
		if err := installAPK(serial, "ihalo-home.apk", launcherAPK); err != nil {
			return fmt.Errorf("couldn't install iHalo Home: %v", err)
		}
		// An install stops the Home button service: switch it off and on again.
		shell(serial, "settings put secure enabled_accessibility_services "+quote(servicesWith(serial, "")))
		time.Sleep(time.Second)
		shell(serial, "settings put secure enabled_accessibility_services "+quote(servicesWith(serial, launcherService)))
		shell(serial, "settings put secure accessibility_enabled 1")
		shell(serial, "cmd notification allow_listener "+mediaListener) // the "Now playing" card
		shell(serial, "appops set "+launcherPkg+" GET_USAGE_STATS allow") // Wi-Fi data used today
		args := "am start -n " + launcherPkg + "/com.fireframe.home.MainActivity --es user_name " + quote(o.Name)
		if strings.TrimSpace(o.City) != "" {
			args += " --es weather_city " + quote(strings.TrimSpace(o.City))
		}
		shell(serial, args)
		log("  The Home button now opens iHalo Home.")
	}
	if o.Helper {
		if !buttonApps[o.Netflix] || !buttonApps[o.Music] {
			return fmt.Errorf("unknown app for a remote button")
		}
		// After iHalo Home: the helper is granted Home's phone-remote permission when it is installed.
		log("Installing iHalo Helper (power button, phone remote, clock screensaver)…")
		if err := installAPK(serial, "ihalo-helper.apk", helperAPK); err != nil {
			return fmt.Errorf("couldn't install iHalo Helper: %v", err)
		}
		shell(serial, "pm grant "+helperPkg+" android.permission.READ_LOGS") // to see the remote's buttons
		shell(serial, "dpm set-active-admin "+helperCls+"AdminReceiver")     // to put the TV to sleep
		shell(serial, "settings put secure screensaver_components "+helperCls+"ClockDream")
		shell(serial, "settings put secure screensaver_enabled 1")
		shell(serial, "settings put secure screensaver_activate_on_sleep 1")
		args := "am broadcast -f 0x20 -n " + helperCls + "BootReceiver"
		args += " --es netflix_button " + quote(orOff(o.Netflix)) + " --es music_button " + quote(orOff(o.Music))
		args += " --es weather_city " + quote(orOff(strings.TrimSpace(o.City)))
		shell(serial, args)
		if ip := tvIP(serial); ip != "" {
			log("  Phone remote: open http://" + ip + ":8095 on a phone on the same Wi-Fi (or scan the code on the home screen).")
		}
	}
	if o.TizenTube {
		if installed(serial, tizenPkg) {
			log("TizenTube is already installed.")
		} else {
			log("Downloading TizenTube (ad-free YouTube) from GitHub…")
			arm64 := strings.Contains(shell(serial, "getprop ro.product.cpu.abilist"), "arm64-v8a")
			name := "cobalt-arm.apk"
			if arm64 {
				name = "cobalt-arm64.apk"
			}
			data, err := latestAsset("reisxd/TizenTubeCobalt", name)
			if err != nil {
				return fmt.Errorf("couldn't download TizenTube: %v", err)
			}
			log(fmt.Sprintf("  Installing %s (%d MB)…", name, len(data)>>20))
			if err := installAPK(serial, name, data); err != nil {
				return fmt.Errorf("couldn't install TizenTube: %v", err)
			}
		}
	}
	log("Done.")
	return nil
}

func undo(serial string, log func(string)) {
	log("Turning Amazon apps back on…")
	n := 0
	disabled := pkgSet(shell(serial, "pm list packages -d"))
	for _, g := range groups {
		for _, p := range g.Packages {
			if disabled[p] {
				shell(serial, "pm enable "+p)
				n++
			}
		}
	}
	log(fmt.Sprintf("  %d apps turned back on.", n))
	log("Normal DNS, animations and sleep timers…")
	shell(serial, "settings put global private_dns_mode off")
	for _, k := range []string{"window_animation_scale", "transition_animation_scale", "animator_duration_scale"} {
		shell(serial, "settings put global "+k+" 1.0")
	}
	if installed(serial, helperPkg) {
		log("Removing iHalo Helper…")
		// Fire OS refuses "dpm remove-active-admin" from adb; the helper gives up device admin itself.
		shell(serial, "am broadcast -f 0x20 -n "+helperCls+"BootReceiver --ez release_admin true")
		time.Sleep(time.Second)
		shell(serial, "settings delete secure screensaver_components")
		adb(60*time.Second, "-s", serial, "uninstall", helperPkg)
	}
	if installed(serial, launcherPkg) {
		log("Removing iHalo Home (the Home button goes back to Amazon)…")
		shell(serial, "settings put secure enabled_accessibility_services "+quote(servicesWith(serial, "")))
		adb(60*time.Second, "-s", serial, "uninstall", launcherPkg)
	}
	log("Done. TizenTube stays installed; uninstall it from the TV's settings if you don't want it.")
}

func orOff(s string) string {
	if s == "" {
		return "off"
	}
	return s
}

// The TV's Wi-Fi address, for the phone remote's link.
func tvIP(serial string) string {
	out := shell(serial, "ip -f inet addr show wlan0")
	for _, f := range strings.Fields(out) {
		if strings.Count(f, ".") == 3 && strings.Contains(f, "/") {
			return strings.SplitN(f, "/", 2)[0]
		}
	}
	return ""
}

func contains(list []string, s string) bool {
	for _, x := range list {
		if x == s {
			return true
		}
	}
	return false
}

func installAPK(serial, name string, data []byte) error {
	tmp := filepath.Join(os.TempDir(), "ihalo-"+name)
	if err := os.WriteFile(tmp, data, 0o600); err != nil {
		return err
	}
	defer os.Remove(tmp)
	out, err := adb(5*time.Minute, "-s", serial, "install", "-r", tmp)
	if err != nil || !strings.Contains(out, "Success") {
		if out == "" && err != nil {
			out = err.Error()
		}
		return errors.New(lastLine(out))
	}
	return nil
}

func lastLine(s string) string {
	l := strings.Split(strings.TrimSpace(s), "\n")
	return l[len(l)-1]
}

// latestAsset downloads one file of a GitHub repo's latest release.
func latestAsset(repo, name string) ([]byte, error) {
	resp, err := http.Get("https://api.github.com/repos/" + repo + "/releases/latest")
	if err != nil {
		return nil, err
	}
	defer resp.Body.Close()
	var rel struct {
		Assets []struct {
			Name string `json:"name"`
			URL  string `json:"browser_download_url"`
		} `json:"assets"`
	}
	if err := json.NewDecoder(resp.Body).Decode(&rel); err != nil {
		return nil, err
	}
	for _, a := range rel.Assets {
		if a.Name == name {
			r, err := http.Get(a.URL)
			if err != nil {
				return nil, err
			}
			defer r.Body.Close()
			if r.StatusCode != 200 {
				return nil, errors.New(r.Status)
			}
			return io.ReadAll(io.LimitReader(r.Body, 400<<20))
		}
	}
	return nil, errors.New(name + " isn't in the latest release")
}
