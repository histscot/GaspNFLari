#!/usr/bin/env bash
# Build step: prints the APK's certificate fingerprint and, when a permanent key is set, proves the APK uses it.
set -euo pipefail
APK="$1"
SIGNER=$(ls "$ANDROID_HOME"/build-tools/*/apksigner | sort -V | tail -1)
plain() { tr -d ': ' | tr 'A-F' 'a-f'; }
CERTS=$("$SIGNER" verify --print-certs "$APK")
APK_SHA=$(echo "$CERTS" | grep -m1 'certificate SHA-256 digest' | sed 's/.*digest: *//' | plain)
[ -n "$APK_SHA" ] || { echo "::error::Could not read the APK signature."; exit 1; }
if [ -n "${ANDROID_KEYSTORE_FILE:-}" ]; then
  KEY_SHA=$(keytool -list -v -keystore "$ANDROID_KEYSTORE_FILE" -storepass android -alias androiddebugkey | grep -m1 'SHA256:' | sed 's/.*SHA256: *//' | plain)
  if [ "$APK_SHA" != "$KEY_SHA" ]; then
    echo "::error::The APK is not signed with your permanent key (APK $APK_SHA, key $KEY_SHA)."
    exit 1
  fi
  MSG="Signed with your permanent key. SHA-256: $APK_SHA"
  echo "::notice title=APK signature::$MSG"
else
  MSG="One-off signature (no permanent key set). SHA-256: $APK_SHA"
  echo "::warning title=APK signature::$MSG"
fi
echo "$MSG"
echo "**APK signature:** $MSG" >> "$GITHUB_STEP_SUMMARY"
