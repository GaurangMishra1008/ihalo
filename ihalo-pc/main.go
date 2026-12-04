package main

import (
	"crypto/rand"
	"embed"
	"encoding/hex"
	"encoding/json"
	"fmt"
	"io/fs"
	"net"
	"net/http"
	"os"
	"os/exec"
	"runtime"
	"strings"
	"sync"
	"time"
)

// iHalo: sets up a Fire TV Stick from a PC. A small local web page (only this computer can open it) with
// checkboxes; the work is done with ADB over Wi-Fi.

//go:embed web
var webFS embed.FS

const version = "0.1.0-beta"

type job struct {
	mu    sync.Mutex
	lines []string
	busy  bool
	err   string
}

func (j *job) log(s string) {
	j.mu.Lock()
	j.lines = append(j.lines, s)
	j.mu.Unlock()
}

func (j *job) start(f func(log func(string)) error) bool {
	j.mu.Lock()
	if j.busy {
		j.mu.Unlock()
		return false
	}
	j.busy, j.err, j.lines = true, "", nil
	j.mu.Unlock()
	go func() {
		err := f(j.log)
		j.mu.Lock()
		j.busy = false
		if err != nil {
			j.err = err.Error()
		}
		j.mu.Unlock()
	}()
	return true
}

var (
	work     job
	serialMu sync.Mutex
	serial   string
	lastPing = time.Now()
	pingMu   sync.Mutex
)

func writeJSON(w http.ResponseWriter, v any) {
	w.Header().Set("Content-Type", "application/json")
	json.NewEncoder(w).Encode(v)
}

func readJSON(r *http.Request, v any) error { return json.NewDecoder(r.Body).Decode(v) }

func currentSerial() string {
	serialMu.Lock()
	defer serialMu.Unlock()
	return serial
}

func main() {
	adbPath = findADB()
	mux := http.NewServeMux()
	sub, _ := fs.Sub(webFS, "web")
	mux.Handle("/", http.FileServer(http.FS(sub)))

	// Only iHalo's own page may use the API: it carries a random token from the address iHalo opened, and the
	// Host must be this computer (no other website can drive the TV through iHalo).
	b := make([]byte, 16)
	rand.Read(b)
	token := hex.EncodeToString(b)
	guard := func(h http.Handler) http.Handler {
		return http.HandlerFunc(func(w http.ResponseWriter, r *http.Request) {
			host := r.Host
			if i := strings.LastIndex(host, ":"); i >= 0 {
				host = host[:i]
			}
			if host != "127.0.0.1" && host != "localhost" {
				http.Error(w, "forbidden", 403)
				return
			}
			if strings.HasPrefix(r.URL.Path, "/api/") && r.Header.Get("X-iHalo") != token {
				http.Error(w, "forbidden", 403)
				return
			}
			h.ServeHTTP(w, r)
		})
	}

	mux.HandleFunc("/api/state", func(w http.ResponseWriter, r *http.Request) {
		pingMu.Lock()
		lastPing = time.Now()
		pingMu.Unlock()
		work.mu.Lock()
		defer work.mu.Unlock()
		writeJSON(w, map[string]any{"adb": adbPath != "", "serial": currentSerial(), "busy": work.busy,
			"log": work.lines, "error": work.err, "version": version, "groups": groups})
	})
	mux.HandleFunc("/api/setup-adb", func(w http.ResponseWriter, r *http.Request) {
		ok := work.start(func(log func(string)) error { return downloadADB(log) })
		writeJSON(w, map[string]any{"started": ok})
	})
	mux.HandleFunc("/api/scan", func(w http.ResponseWriter, r *http.Request) {
		writeJSON(w, map[string]any{"found": scan()})
	})
	mux.HandleFunc("/api/connect", func(w http.ResponseWriter, r *http.Request) {
		var q struct{ IP string }
		if readJSON(r, &q) != nil || net.ParseIP(strings.TrimSpace(q.IP)) == nil {
			writeJSON(w, map[string]any{"state": "error", "message": "That isn't an IP address."})
			return
		}
		s := strings.TrimSpace(q.IP) + ":5555"
		out, _ := adb(15*time.Second, "connect", s)
		state, _ := adb(10*time.Second, "-s", s, "get-state")
		switch {
		case state == "device":
			serialMu.Lock()
			serial = s
			serialMu.Unlock()
			writeJSON(w, map[string]any{"state": "device", "info": deviceInfo(s)})
		case strings.Contains(state+out, "unauthorized") || strings.Contains(out, "authenticate"):
			writeJSON(w, map[string]any{"state": "unauthorized"})
		default:
			writeJSON(w, map[string]any{"state": "error", "message": "Couldn't reach the TV: " + lastLine(out+"\n"+state)})
		}
	})
	mux.HandleFunc("/api/apply", func(w http.ResponseWriter, r *http.Request) {
		var o Options
		s := currentSerial()
		if readJSON(r, &o) != nil || s == "" {
			writeJSON(w, map[string]any{"started": false})
			return
		}
		ok := work.start(func(log func(string)) error { return apply(s, o, log) })
		writeJSON(w, map[string]any{"started": ok})
	})
	mux.HandleFunc("/api/undo", func(w http.ResponseWriter, r *http.Request) {
		s := currentSerial()
		ok := s != "" && work.start(func(log func(string)) error { undo(s, log); return nil })
		writeJSON(w, map[string]any{"started": ok})
	})
	mux.HandleFunc("/api/quit", func(w http.ResponseWriter, r *http.Request) {
		writeJSON(w, map[string]any{"ok": true})
		go func() { time.Sleep(300 * time.Millisecond); os.Exit(0) }()
	})

	ln, err := net.Listen("tcp", "127.0.0.1:0") // this computer only
	if err != nil {
		fmt.Println("iHalo couldn't start:", err)
		os.Exit(1)
	}
	url := fmt.Sprintf("http://%s/#%s", ln.Addr(), token)
	fmt.Println("iHalo", version, "is open at", url, "\nClose this window or press Quit on the page to stop it.")
	go openBrowser(url)

	// With no page open for a few minutes (the tab was closed), iHalo stops by itself.
	go func() {
		for range time.Tick(30 * time.Second) {
			pingMu.Lock()
			idle := time.Since(lastPing)
			pingMu.Unlock()
			work.mu.Lock()
			busy := work.busy
			work.mu.Unlock()
			if idle > 3*time.Minute && !busy {
				os.Exit(0)
			}
		}
	}()
	http.Serve(ln, guard(mux))
}

func openBrowser(url string) {
	time.Sleep(300 * time.Millisecond)
	var cmd *exec.Cmd
	switch runtime.GOOS {
	case "darwin":
		cmd = exec.Command("open", url)
	case "windows":
		cmd = exec.Command("rundll32", "url.dll,FileProtocolHandler", url)
	default:
		cmd = exec.Command("xdg-open", url)
	}
	cmd.Start()
}
