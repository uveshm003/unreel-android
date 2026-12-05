#!/usr/bin/env bash
set -euo pipefail
umask 077

die() { echo "$*" >&2; exit 1; }
usage='Usage: capture-fixture.sh <package> <label> [--positive|--negative]'
[[ $# -ge 2 && $# -le 3 ]] || die "$usage"
package=$1
label=$2
kind=${3:-}
[[ $package =~ ^[A-Za-z_][A-Za-z0-9_]*(\.[A-Za-z_][A-Za-z0-9_]*)+$ ]] || die 'Invalid Android package.'
[[ $label =~ ^[a-zA-Z0-9][a-zA-Z0-9_-]*$ ]] || die 'Use letters, digits, hyphens or underscores for the label.'
case "$kind" in ''|--positive|--negative) ;; *) die "$usage";; esac
root=$(cd "$(dirname "$0")/.." && pwd)
if [[ -z ${ANDROID_SERIAL:-} ]]; then
    devices=$(adb devices | awk 'NR > 1 && NF >= 2 {print $1}')
    [[ -n $devices ]] || die 'No device connected. Connect a device and enable USB debugging.'
    [[ $devices != *$'\n'* ]] || die 'Several devices connected. Set ANDROID_SERIAL to select one.'
    ANDROID_SERIAL=$devices
    export ANDROID_SERIAL
fi
[[ $(adb get-state) == device ]] || die 'Selected device is unavailable. Check adb devices.'
installed_version() {
    # Updated system apps can also list the factory version after the active package.
    adb shell dumpsys package "$package" | awk '
        !found && $1 ~ /^versionCode=[0-9]+$/ { sub(/^versionCode=/, "", $1); print $1; found=1 }
    '
}
version=$(installed_version)
[[ $version =~ ^[0-9]+$ ]] || die "Cannot read versionCode. Is $package installed?"
dir="$root/core/detection/src/test/resources/fixtures/$package/$version"
dest="$dir/$label.json"
[[ ! -e $dest ]] || die "Fixture already exists: $dest"

# Both copies of the raw hierarchy stay private and are removed even on a failed conversion.
tmp=$(mktemp -d /tmp/unreel-fixture.XXXXXXXX)
remote=''
cleanup() {
    if [[ -n $remote ]]; then adb shell rm -rf "$remote" >/dev/null || true; fi
    rm -rf "$tmp"
}
trap cleanup EXIT
trap 'exit 1' HUP INT TERM
remote=$(adb shell mktemp -d /data/local/tmp/unreel-fixture.XXXXXXXX | tr -d '\r')
[[ $remote =~ ^/data/local/tmp/unreel-fixture\.[[:alnum:]]+$ ]] || { remote=''; die 'Cannot allocate private device directory.'; }
adb shell uiautomator dump "$remote/window.xml" >/dev/null
[[ $(installed_version) == "$version" ]] || die 'App version changed during capture. Retry on the updated app.'
adb pull "$remote/window.xml" "$tmp/window.xml" >/dev/null
python3 - "$tmp/window.xml" "$package" <<'PY'
import sys
from xml.etree import ElementTree

root = ElementTree.parse(sys.argv[1]).getroot()
node = root.find("node")
if node is None or node.get("package") != sys.argv[2]:
    sys.exit("Open the requested app screen before capturing.")
PY
(cd "$root" && ./gradlew -q :core:detection:sanitiseFixture --args="$package $tmp/window.xml $tmp/fixture.json")
mkdir -p "$dir"
# Publish only complete sanitised output, without replacing a concurrent capture.
stage=$(mktemp "$dir/.fixture-XXXXXXXX")
trap 'rm -f "$stage"; cleanup' EXIT
cp "$tmp/fixture.json" "$stage"
ln "$stage" "$dest"
echo "Captured ${kind#--} fixture: $dest"
