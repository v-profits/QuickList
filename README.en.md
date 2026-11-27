# QuickList / Быстрый список

Simple universal checklists with a home-screen widget. No account, no internet permission, all data stays on the device.
Универсальные чек-листы с виджетом. Без аккаунта, без интернета, все данные только на устройстве.

## Open in Android Studio
1. Android Studio Koala (2024.1) or newer → **File ▸ Open** → select the `QuickList` folder.
2. Wait for Gradle sync (JDK 17+, Android SDK 34 is installed automatically on request).
3. Run ▸ `app`.

## Features
- Unlimited checklists for any kind of task
- **Quick input**: the keyboard opens with the list; add many at once with commas
  - Items are kept as written, so quantities, names, and notes all work as plain text
  - `call mom!` → high priority
  - voice input (microphone button)
  - suggestions from your history; tap to re-add
  - re-adding a completed item restores it instead of duplicating
  - Home screen has a one-field quick add with a list picker
  - Share text from any app to QuickList → added to your last list
  - Launcher shortcut (long-press the app icon): add an item to the last-used list
- Optional notes, priority, due date & time with notification, and repeat (daily/weekly/monthly)
- Long-press and drag a list or item to its new position; the order is saved
- Swipe to delete with Undo, tap to edit, completed section (collapsible)
- Sort, rename, share as text, uncheck all, clear completed
- **Widget** (resizable): choose a list, tick items directly in the widget, "+" opens the list ready for typing
- Light / dark / system theme, dynamic colors (Android 12+), English / Russian (per-app language)
- Backup: export / import JSON (Settings)

## Structure
```
app/src/main/java/com/semenenko/quicklist/
  MainActivity.kt, QuickListApp.kt
  data/      Room entities, DAOs, Repository (incl. backup), Prefs
  util/      QuickParser, sorting & formatting
  reminders/ AlarmManager scheduler, notification + boot receivers
  widget/    Glance widget, config activity
  ui/        Compose screens, ViewModel, navigation, theme
```
Stack: Kotlin, Jetpack Compose (Material 3), Room (KSP), Glance, AppCompat per-app locales. minSdk 26, targetSdk 34.

## Notes
- Reminders use inexact alarms (no special permission): they fire within a few minutes of the chosen time.
- The widget follows the *system* theme/wallpaper colors (widgets live outside the app process).
- Existing lists and item data remain in the database; legacy shopping fields are kept for backup compatibility.
- To add a language: create `res/values-xx/strings.xml` and add it to `res/xml/locales_config.xml`.
