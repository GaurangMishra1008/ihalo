#!/bin/sh
# Builds iHalo for Mac, Windows and Linux into dist/. Rebuilds iHalo Home and iHalo Helper first.
set -e
cd "$(dirname "$0")"
../FireFrame-src/build-ihalo.sh >/dev/null
cp ../FireFrame-src/out-ihalo/ihalo-home.apk assets/ihalo-home.apk
../sleep-app/build.sh public >/dev/null
cp ../sleep-app/iHalo-Helper.apk assets/ihalo-helper.apk
# The two APKs also go on the GitHub release, for the AI file and the manual guide.

rm -rf dist && mkdir -p dist
build() { GOOS=$1 GOARCH=$2 CGO_ENABLED=0 go build -trimpath -ldflags "-s -w $4" -o "dist/$3" .; echo "  dist/$3"; }
build darwin arm64 iHalo-mac-apple-silicon
build darwin amd64 iHalo-mac-intel
build windows amd64 iHalo-windows.exe
build linux amd64 iHalo-linux
cp assets/ihalo-home.apk dist/iHalo-Home.apk
cp assets/ihalo-helper.apk dist/iHalo-Helper.apk
ls -lh dist
