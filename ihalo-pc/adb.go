package main

import (
	"archive/zip"
	"bytes"
	"context"
	"errors"
	"fmt"
	"io"
	"net/http"
	"os"
	"os/exec"
	"path/filepath"
	"runtime"
	"strings"
	"time"
)

// ADB: the user's own if it is on the PATH, else Google's Platform Tools, downloaded once into iHalo's folder.
// Platform Tools can't be shipped inside iHalo (Google's licence), so it comes straight from Google.

var adbPath string

func dataDir() string {
	d, err := os.UserConfigDir()
	if err != nil {
		d = os.TempDir()
	}
	return filepath.Join(d, "iHalo")
}

func adbName() string {
	if runtime.GOOS == "windows" {
		return "adb.exe"
	}
	return "adb"
}

func findADB() string {
	own := filepath.Join(dataDir(), "platform-tools", adbName())
	if _, err := os.Stat(own); err == nil {
		return own
	}
	if p, err := exec.LookPath("adb"); err == nil {
		return p
	}
	return ""
}

func platformToolsURL() string {
	osName := map[string]string{"darwin": "darwin", "windows": "windows", "linux": "linux"}[runtime.GOOS]
	return "https://dl.google.com/android/repository/platform-tools-latest-" + osName + ".zip"
}

// downloadADB fetches Platform Tools from Google and unpacks it into iHalo's folder.
func downloadADB(log func(string)) error {
	url := platformToolsURL()
	log("Downloading ADB (Android Platform Tools) from Google…")
	resp, err := http.Get(url)
	if err != nil {
		return err
	}
	defer resp.Body.Close()
	if resp.StatusCode != 200 {
		return fmt.Errorf("Google's server answered %s", resp.Status)
	}
	body, err := io.ReadAll(io.LimitReader(resp.Body, 200<<20))
	if err != nil {
		return err
	}
	zr, err := zip.NewReader(bytes.NewReader(body), int64(len(body)))
	if err != nil {
		return err
	}
	dest := dataDir()
	for _, f := range zr.File {
		p := filepath.Join(dest, filepath.FromSlash(f.Name))
		if !strings.HasPrefix(p, filepath.Clean(dest)+string(os.PathSeparator)) {
			continue // a path that would leave the folder
		}
		if f.FileInfo().IsDir() {
			os.MkdirAll(p, 0o755)
			continue
		}
		os.MkdirAll(filepath.Dir(p), 0o755)
		rc, err := f.Open()
		if err != nil {
			return err
		}
		out, err := os.OpenFile(p, os.O_CREATE|os.O_WRONLY|os.O_TRUNC, f.Mode()|0o600)
		if err != nil {
			rc.Close()
			return err
		}
		_, err = io.Copy(out, rc)
		rc.Close()
		out.Close()
		if err != nil {
			return err
		}
	}
	adbPath = findADB()
	if adbPath == "" {
		return errors.New("ADB wasn't in Google's download")
	}
	log("ADB is ready.")
	return nil
}

// adb runs one adb command and returns what it printed.
func adb(timeout time.Duration, args ...string) (string, error) {
	if adbPath == "" {
		return "", errors.New("ADB isn't set up yet")
	}
	ctx, cancel := context.WithTimeout(context.Background(), timeout)
	defer cancel()
	cmd := exec.CommandContext(ctx, adbPath, args...)
	hideWindow(cmd)
	out, err := cmd.CombinedOutput()
	s := strings.TrimSpace(strings.ReplaceAll(string(out), "\r", ""))
	if ctx.Err() == context.DeadlineExceeded {
		return s, errors.New("timed out")
	}
	return s, err
}

// shell runs a command on the TV.
func shell(serial string, command string) string {
	out, _ := adb(60*time.Second, "-s", serial, "shell", command)
	return out
}
