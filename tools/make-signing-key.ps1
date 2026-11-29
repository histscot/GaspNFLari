# Creates the permanent Android signing key (once) and copies it, as text, to the clipboard
# so it can be pasted into the GitHub secret ANDROID_KEYSTORE_BASE64.
# The key stays on this computer. Running this again reuses it and never replaces it.
param([string]$Folder = (Join-Path $HOME 'gaspari-key'))
$ErrorActionPreference = 'Stop'

$keytool = $null
$cmd = Get-Command keytool -ErrorAction SilentlyContinue
if ($cmd) { $keytool = $cmd.Source }
if (-not $keytool) {
    $places = @()
    if ($env:JAVA_HOME) { $places += "$env:JAVA_HOME\bin\keytool.exe" }
    $places += "$env:ProgramFiles\Eclipse Adoptium\*\bin\keytool.exe",
               "$env:ProgramFiles\Java\*\bin\keytool.exe",
               "$env:ProgramFiles\Android\Android Studio\jbr\bin\keytool.exe"
    $found = Get-Item -Path $places -ErrorAction SilentlyContinue | Select-Object -First 1
    if ($found) { $keytool = $found.FullName }
}
if (-not $keytool) {
    Write-Host 'Java was not found. Install the Temurin JDK from https://adoptium.net, then run this again.'
    exit 1
}

New-Item -ItemType Directory -Force -Path $Folder | Out-Null
$key = Join-Path (Resolve-Path $Folder).Path 'debug.keystore'

if (Test-Path $key) {
    Write-Host "Using the key you already have: $key"
} else {
    & $keytool -genkeypair -keystore $key -storepass android -keypass android -alias androiddebugkey -keyalg RSA -keysize 2048 -validity 10000 -dname 'CN=Android Debug,O=Android,C=US'
    if ($LASTEXITCODE -ne 0 -or -not (Test-Path $key)) { throw 'keytool could not create the key.' }
    Write-Host "Created your key: $key"
}

$details = & $keytool -list -v -keystore $key -storepass android -alias androiddebugkey
if ($LASTEXITCODE -ne 0) { throw "Could not read $key" }
$fingerprint = ($details | Select-String 'SHA256:' | Select-Object -First 1).Line -replace '.*SHA256:\s*', ''

Set-Clipboard -Value ([Convert]::ToBase64String([IO.File]::ReadAllBytes($key)))

Write-Host ''
Write-Host "Fingerprint (safe to share): $fingerprint"
Write-Host ''
Write-Host 'The key, as text, is now on your clipboard. Keep it private.'
Write-Host '1. Open https://github.com/histscot/GaspNFLari/settings/secrets/actions/new'
Write-Host '2. Name:   ANDROID_KEYSTORE_BASE64'
Write-Host '3. Secret: paste (Ctrl+V), then choose Add secret.'
Write-Host "4. Back up this file somewhere private: $key"
