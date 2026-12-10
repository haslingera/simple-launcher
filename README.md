# Simple Launcher

A minimal Android home screen built to reduce screen time.

- **Home:** just your wallpaper, with the time, date and weather centred above a quiet
  "swipe up to search apps" hint. No icons, no app drawer, no widgets.
- **Swipe up:** a Material bottom sheet with the search bar follows your finger up and
  rides on the keyboard; the wallpaper dims, and the clock and weather move to the
  middle of the space above the sheet.
- **Type:** matching apps appear above the Material 3 search bar as list items, icon on
  the left, best match closest to your thumb. An empty search shows **no apps at all**.
- The top match is highlighted: pressing **Enter/Go** opens it. When only one app
  matches, it opens on its own. Long-press a result for app info.
- Back, swiping down, the home button, or tapping empty space closes the search; the
  backdrop clears in step with the keyboard sliding away.
- The status bar is hidden; swipe down on the home screen to pull down notifications.
- On first start it asks to become your default home app.
- Material 3 design, using your dynamic (wallpaper-based) colours on Android 12+.
  Home-screen text switches between a dark and a light palette tone to contrast with
  the wallpaper.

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
