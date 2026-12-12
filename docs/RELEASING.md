# Releasing Larder Lists

Larder Lists is distributed through **F-Droid** (main repository) and **IzzyOnDroid** (faster, uses our signed APKs from GitHub releases). It is not on Google Play.

## Rules that keep us F-Droid compatible

- **Free software only.** No Google Play Services, Firebase, Crashlytics, Google Analytics, or any closed-source library. Check new dependencies before adding them.
- **Builds from a clean checkout** with plain Gradle: no secrets, API keys or local-only files needed.
- **No tracking or ads.**

## Each release

1. Bump `versionCode` (by 1) and `versionName` (e.g. `1.1.0`) in `android/app/build.gradle.kts`.
2. Add `fastlane/metadata/android/en-US/changelogs/<versionCode>.txt` with a short list of changes (max 500 characters).
3. Update screenshots in `fastlane/metadata/android/en-US/images/phoneScreenshots/` if the UI changed.
4. Commit, then tag and push:
   ```bash
   git tag -a v1.1.0 -m "Larder Lists 1.1.0"
   git push origin main --tags
   ```
5. Build a signed release APK and attach it to a GitHub release for the tag (IzzyOnDroid picks it up from there).
6. F-Droid's update checker notices the new tag and builds it automatically; this can take a few days.

## Signing key

- Keep the release keystore **out of the repo** (`*.jks` and `*.keystore` are in `.gitignore`).
- Back it up in at least two places. Losing it means users can't update without uninstalling.

## First-time F-Droid submission

1. Have at least one tagged release that builds cleanly.
2. Fork https://gitlab.com/fdroid/fdroiddata and add `metadata/ca.phantomnomad.larderlists.yml` (template in F-Droid's docs; the important parts are `Builds`, `AutoUpdateMode: Version` and `UpdateCheckMode: Tags`).
3. Open a merge request. Reviewers may ask for changes; first reviews often take a few weeks.

## First-time IzzyOnDroid submission

Open a request at https://gitlab.com/IzzyOnDroid/repo/-/issues with the GitHub repo link once a signed APK is attached to a release.

## Before release: check Android developer verification

Google has announced mandatory developer registration for apps installed on certified Android devices, including apps from outside Google Play. Check the current status and how it applies in Canada before the first public release.
