# Larder Lists — Android app

The Android project hasn't been generated yet. Create it with Android Studio's template so it gets the current Gradle, AGP and Compose versions:

1. Android Studio → **New Project → Empty Activity** (Jetpack Compose).
2. Settings:
   - Name: `Larder Lists`
   - Package name: `ca.phantomnomad.larderlists`
   - Save location: this `android/` folder
   - Language: Kotlin · Build configuration: Kotlin DSL (`build.gradle.kts`)
   - Minimum SDK: API 24 (Android 7.0)
3. Commit the generated project.

## Planned dependencies

- Jetpack Compose + Material 3
- Room (local offline database, source of truth for the UI)
- Kotlin coroutines / Flow
- WorkManager (background sync queue)
- An HTTP client for PocketBase's REST API and realtime (SSE): Ktor or OkHttp
- DataStore (server URL, signed-in session)

## Planned structure

```
data/      Room entities and DAOs, PocketBase API client, sync engine
ui/        Compose screens: sign-in, lists, list detail, categories, sharing
domain/    Models and rules (e.g. parent checkbox state from sub-items)
```
