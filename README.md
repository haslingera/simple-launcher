# Simple Launcher

A minimal Android home screen built to reduce screen time.

- **Home:** just your wallpaper, the time, the date, the current weather, and a quiet
  "swipe up to search apps" hint. No icons, no app drawer, no widgets.
- **Swipe up:** the wallpaper blurs and darkens (following your finger), and a search
  field opens on top of the keyboard.
- **Type:** matching apps appear above the field, best match closest to your thumb.
  An empty search shows **no apps at all**, so there is nothing to browse.
- Press **Go** on the keyboard to open the top match. Long-press a result for app info.
- Back, the home button, tapping empty space, or hiding the keyboard closes the search.

## Details

- Kotlin + Jetpack Compose, min Android 8.0 (API 26), target API 35.
- Wallpaper blur uses the system's cross-window blur (`Window.setBackgroundBlurRadius`,
  Android 12+). Where blur is unavailable (older Android, battery saver, or a device
  that disables it), the wallpaper is darkened more strongly instead.
- Weather comes from [Open-Meteo](https://open-meteo.com) (free, no API key) using your
  coarse location. It refreshes at most every 30 minutes and is cached between launches.
  °F is used for US-region locales, °C elsewhere.
- Apps are listed through `LauncherApps`, so work-profile apps appear too, and the list
  updates when apps are installed or removed.
- Search matches the start of the name, the start of any word, anywhere in the name,
  or initials ("gm" → "Google Maps"), ignoring case and accents.

## Build & install

Open the project in Android Studio, or from the command line with an Android SDK set up:

```sh
./gradlew assembleDebug
adb install app/build/outputs/apk/debug/app-debug.apk
```

Then press the home button and choose **Simple Launcher** as your default home app
(or Settings → Apps → Default apps → Home app).
