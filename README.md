# Gaspari Gridiron NFL

A dice-driven NFL season simulator: schedules, standings, playoffs, league history, expansion teams and your own team logos.
One copy of the app (`www/`) serves all three platforms.

## Turn on the web app (one time)

1. In this repository open **Settings → Pages**.
2. Under **Build and deployment → Source**, choose **GitHub Actions**.
3. Open **Actions → Publish web app (iPhone and Windows) → Run workflow**.

The app is then at **https://histscot.github.io/GaspNFLari/**

## Install

**iPhone** — open the address in Safari, tap **Share → Add to Home Screen**, then always open it from that icon.
Do this *before* uploading logos: the Home Screen app keeps its own saves, separate from the Safari tab.

**Windows** — open the address in Edge or Chrome, then use the install button in the address bar
(Edge: **… → Apps → Install this site as an app**).

**Android** — on the phone, open **Releases → latest**, download `Gaspari-Gridiron-NFL.apk` and open it.
Allow "install unknown apps" if asked.

The web versions work offline after the first visit and pick up changes the next time they are opened online.
The Android app changes when you install a newer APK.

## Saves

Each device keeps its own saves. To move a league (logos included) use **Saves → Export this universe**
on one device and **Saves → Import a save file** on the other. Export now and then as a backup.

## Android updates and the signing key

Android only installs an update over an existing app when both are signed with the same key.
Until you add one, every build is signed differently: **export your universe, uninstall, install the new APK, import.**

To keep one key, create it once on a computer that has Java, keep the file somewhere safe,
and **never commit it** (this repository is public):

```
keytool -genkeypair -keystore debug.keystore -storepass android -keypass android -alias androiddebugkey -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=Android Debug,O=Android,C=US"
```

Turn it into text. In Windows PowerShell:

```
[Convert]::ToBase64String([IO.File]::ReadAllBytes("debug.keystore")) | Set-Clipboard
```

Then add it under **Settings → Secrets and variables → Actions → New repository secret**,
named `ANDROID_KEYSTORE_BASE64`.

## Home-screen widget (Android)

Long-press an empty spot on the home screen, choose **Widgets**, find **Gaspari Gridiron** and drag **Gridiron standings** into place. Open the app once so it can fill the widget.

- **Regular season:** conference standings as of the latest week played, in the same order as the app's Conference view. A green rank means a playoff spot.
- **Playoffs:** the next matchups. A taller widget shows more of them.
- **After the title game:** the champion.

Make the widget taller to see more teams (about five rows of home-screen space shows all 16, depending on the phone). If something does not fit, tap the page number at the top right. It follows whichever universe you opened last and updates when the app saves. Tap it to open the app. There is no widget for the iPhone, iPad or Windows web versions.

## Version number

Shown at the bottom of the **Saves** screen. For each release, raise `APP_VERSION` in `www/js/version.js`.
The Android build uses the same number as its version name.

## Editing

| Folder | What's in it |
|---|---|
| `www/js/engine.js` | dice charts, scoring, standings, scheduling |
| `www/js/core.js` | league defaults, saving, season and history logic |
| `www/js/views.js` | screens |
| `www/js/actions.js` | buttons, uploads, save files |
| `www/js/platform.js` | Android, iPhone and desktop differences |
| `android/` | Android project (Capacitor) |
| `assets/app-logo.png` | app logo; run `python3 tools/make_icons.py` after changing it |

Try it locally with `npm run serve`. When you add a file to `www/`, also add it to the list in `www/sw.js`.

Bundled: [SheetJS](https://sheetjs.com) (Apache-2.0) and the Barlow fonts (SIL Open Font License).
