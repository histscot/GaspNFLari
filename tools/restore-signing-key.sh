#!/usr/bin/env bash
# Build step: turns the ANDROID_KEYSTORE_BASE64 secret back into a key file and checks that it opens.
set -euo pipefail
KEY="$RUNNER_TEMP/gaspari-signing.keystore"
if ! printf '%s' "$KEYSTORE_B64" | tr -d ' \r\n' | base64 -d > "$KEY" 2>/dev/null ||
   ! keytool -list -keystore "$KEY" -storepass android -alias androiddebugkey >/dev/null 2>&1; then
  echo "::error::The ANDROID_KEYSTORE_BASE64 secret is not a usable signing key. Run tools/make-signing-key.ps1 and paste the secret again."
  exit 1
fi
echo "ANDROID_KEYSTORE_FILE=$KEY" >> "$GITHUB_ENV"
