# Simple Launcher: notes for Claude

- Design: always use the latest Material 3 (Expressive) components and styles from the newest
  stable `androidx.compose.material3` (check maven.google.com for newer versions first). Prefer
  official components (e.g. `SegmentedListItem`, `LargeFlexibleTopAppBar`, `SearchBar`,
  `MaterialExpressiveTheme`) over hand-built look-alikes. Custom drawing only where the launcher's
  own look needs it (home screen, search sheet, pause screen).
- Back navigation uses predictive back (`PredictiveBackHandler`, `enableOnBackInvokedCallback`).
- Never hand-build page transitions or back animations. Separate screens (settings, app lists) are
  their own activities, so Android draws the open/close and predictive back animations itself.
