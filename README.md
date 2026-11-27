# DailyPlate Android

Standalone Android app for DailyPlate, built with Kotlin, Jetpack Compose, and Room. User data is stored locally on the device.

## Build locally

Install JDK 17, Android SDK platform 36, and Gradle 8.14.3, then run from this directory:

```sh
gradle :app:testDebugUnitTest :app:assembleDebug
```

The debug APK is written to `app/build/outputs/apk/debug/app-debug.apk`.

## GitHub Actions

Push this repository to GitHub to run Android unit tests, emulator tests, and a debug APK build. Push a version tag such as `1.2.3` or `v1.2.3` to build the release APK first, then create a GitHub release with generated notes and attach `DailyPlate-1.2.3-android.apk`.

You can also run the **Android Release** workflow manually from the repository's Actions tab and enter a version tag. It builds that tag and attaches the APK to a matching release, creating the release if one does not exist yet. The release APK is signed with the Android debug key for direct installation; it is not signed for Google Play.
