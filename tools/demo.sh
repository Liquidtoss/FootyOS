#!/bin/bash
# Builds an app file to install on a phone, which updates the one before it: tools/demo.sh <out.apk>
# It needs JAVA_HOME, ANDROID_HOME and gradle, and signs with this computer's own debug key, which
# is never in the repository. Android only updates an app from a file with the same key and a version
# number that isn't lower, so build every demo on the same computer and keep a copy of its key.
set -euo pipefail
out=${1:?"usage: tools/demo.sh <out.apk>"}
key=~/.android/debug.keystore
case $out in /*|?:*) ;; *) out=$PWD/$out ;; esac
[ -f "$key" ] || { echo "No key at $key. A new one would make a file that can't update the app on the phone." >&2; exit 1; }
cd "$(dirname "$0")/.."
[ -d core/clips/private/res/raw ] || echo "Without the private clips: the moves on the pitch have no clip in this file." >&2
# The time in UTC as year, day of the year, hour and minute. It always rises and fits what Android allows.
version=$(date -u +%y%j%H%M)
"${GRADLE:-gradle}" -q :app:assembleRelease -PdemoVersion="$version"
signer=$(ls -d "$ANDROID_HOME"/build-tools/* | sort -V | tail -1)/lib/apksigner.jar
"$JAVA_HOME/bin/java" -jar "$signer" sign --ks "$key" --ks-pass pass:android --v4-signing-enabled false --out "$out" app/build/outputs/apk/release/app-release-unsigned.apk
"$JAVA_HOME/bin/java" -jar "$signer" verify --print-certs "$out" | grep "SHA-256"
echo "version $version: $out"
