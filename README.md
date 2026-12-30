# Minimal Launcher

A text-based Android home screen: a clock, your favourite apps and a searchable app list.
Needs Android 12 or later.

- **Swipe up** or tap *All apps*: app list. Type to search, press Enter to open the first result.
- **Swipe down**: notifications. **Double-tap**: lock. Both need the accessibility service, which
  you turn on from the launcher's settings.
- **Long-press an app**: add to home or to the toolbar (up to 5 icons at the bottom), reorder, rename, hide, app info, uninstall.
- **Long-press the home screen**: settings (theme, text size, font, background, text colour, icons, icon packs, hidden apps).
- **Ask an AI app**: type a question in the app list and tap *Ask*. It goes to your chosen app (Claude,
  ChatGPT, Gemini or anything else that accepts shared text). Long-press *Ask* to pick another app.
- **Claude Code sessions** (off at first): the Claude app's own widget on the home screen.
- **Claude notifications** (off at first): shows them on the home screen. Needs notification access, which
  you turn on from the launcher's settings. Other apps' notifications are ignored.
- **Home screen panel** (off at first): weather, headlines and a short note. The note is written on the
  phone by Gemini Nano, which only some phones have. Weather comes from Open-Meteo and headlines from
  Google News. Both feeds are for personal use only.

## Build

Needs JDK 21 and the Android SDK (platform 37). `local.properties` must contain `sdk.dir=<path to SDK>`.

    ./gradlew assembleDebug testDebugUnitTest lintDebug

## Signed release

Create a key once, outside this folder, and back it up. Updates must be signed with the same key.

    keytool -genkeypair -keystore /path/to/minimal-launcher.jks -alias launcher -keyalg RSA -keysize 4096 -validity 10000

Put the details in `keystore.properties` in this folder (ignored by git):

    storeFile=/path/to/minimal-launcher.jks
    storePassword=...
    keyAlias=launcher
    keyPassword=...

Then `./gradlew assembleRelease` writes `app/build/outputs/apk/release/app-release.apk`.

## Going back to your old launcher

Settings > Apps > Default apps > Home app, or uninstall this one.
