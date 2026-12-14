# Simple Launcher

A minimal Android home screen built to reduce screen time.

- **Settings:** type “settings” in the search (or long-press the home screen) for Simple
  Launcher's settings page: home app, favourite, weather and screen time on/off, paused apps,
  pause suggestions, the weekly check-in, web search engine and language.
- **Suggestions:** an app you open a lot (10+ times or 45+ minutes a day, on 3 of the last 7
  days) gets a small card above the search bar: “Add a short pause before it opens?”. At most one
  a day; “Not now” leaves that app alone for two weeks. Once a week (from Sunday) a check-in
  shows the 3 apps with the most time that week, with a switch to pause each. Both can be turned
  off in the settings.
- **Languages:** English, German, Spanish, French, Italian, Portuguese (Brazil), Dutch, Polish,
  Turkish, Japanese, Korean and Simplified Chinese; follows the phone, or pick one in the
  settings (on Android 13+ also in the phone's per-app language setting).
- **First run:** a short onboarding explains the idea and sets things up, one calm step at a
  time: make it your home app, screen time (usage access), weather (rough location), apps to
  pause, and one favourite. Every step can be skipped; steps already set up are skipped.
- **Home:** just your wallpaper (no status bar; swipe in from the top edge to peek at it) and a small bento block at the bottom:
  a weather card, a screen-time card and the search bar, all the same width. No icons, no
  app drawer, no widgets.
  - Tap the weather card for a forecast sheet (now, the next hours, the next days).
  - Tap the screen-time card for your phone's screen-time page (Digital Wellbeing). The
    first time, it takes you to the usage-access setting so the launcher can count it.
- **Open the search:** tap the search bar, or swipe up. Swiping, the cards and bar stretch
  up a little, held back like a rubber band; past a threshold you get a haptic tick and
  letting go opens the search at the speed of your swipe (a quick flick opens it straight
  away). The bar rides up on the keyboard, a solid colour from your palette fades in over
  the wallpaper, and today's screen time shows above the results.
- **Type:** matching apps appear above the search bar, icon on the left, best match
  right above the bar. Four rows show; the rest fold into a pile of their icons above
  them ("7 more"), each icon further back a bit smaller and peeking out above the one in front. Drag down to bring them out of the stack one by one, or tap the stack. An empty search shows **no apps**.
- **Search the web:** once you type, a "Search <engine> for …" row opens your query in
  your default browser. It is the Enter action when no app matches. The first time, you
  pick the engine (Google, DuckDuckGo, Bing, Ecosia, Brave Search, Startpage); long-press
  the home screen to change it.
- The top match is highlighted: pressing **Enter/Go** opens it. Long-press a result for app info.
- Back, swiping down, the home button, or tapping empty space closes the search; the
  background clears in step with the keyboard sliding away.
- Pull down on the home screen for the notifications: past the threshold (a haptic tick) they open when you let go; slide back to cancel; a quick flick opens them straight away.
- Swipe down on an empty search to close it (with a haptic tick). While results show, a swipe down belongs to the list; back closes the search.
- On first start it asks to become your default home app.
- Material 3 design, light or dark as your phone is set, using your dynamic
  (wallpaper-based) colours on Android 12+.

## Details

- Kotlin + Jetpack Compose, min Android 8.0 (API 26), target API 35.
- Screen time is today's total foreground time of all apps except the launcher, from
  `UsageStatsManager` (needs usage access, which the user allows in Settings).
- Weather comes from [Open-Meteo](https://open-meteo.com) (free, no API key) using your
  coarse location, including the hourly and daily forecast. It refreshes at most every 30 minutes and is cached between launches.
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

### Favourite app

One app can sit on the home screen as a round bubble beside the search bar. Long-press an
app in the search results → **Favourite on home** to set it (or to remove it). It opens with
a tap, through the pause screen if the app has one. Long-press the home screen →
**Favourite app** to remove it.

### Block recents

Android keeps the recents screen even with another home app, and apps can't remove other
apps from it. Simple Launcher includes an optional accessibility service, **Block recents**:
turn it on under Settings → Accessibility (or long-press the home screen → Block recents).

It is left out of the default build, because Google Play Protect refuses to install sideloaded
APKs that declare an accessibility service. Build with `./gradlew assembleRelease -PrecentsBlocker=true`
to include it, and install that APK with `adb install -r` (Play Protect does not block adb installs).
Whenever the recents screen opens, it goes straight back home. It only looks at which app's
window comes to the front, never at screen content. The quick sideways swipe along the
bottom bar switches apps without showing recents, so that isn't blocked.

## Signing

Android only updates an installed app with an APK signed by the same key. By default each
machine signs with its own debug key, so an APK built on another machine needs an uninstall
first. To avoid that, copy the same `app/signing/shared.keystore` (store and key password
`simplelauncher`, alias `simplelauncher`) to every machine that builds; the build uses it when
present. The folder is git-ignored.
