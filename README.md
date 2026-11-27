# DailyPlate Android

Standalone Android app for DailyPlate, built with Kotlin, Jetpack Compose, and Room. User data is stored locally on the device.

## Build locally

Install JDK 17, Android SDK platform 36, and Gradle 8.14.3, then run from this directory:

```sh
gradle :app:testDebugUnitTest :app:assembleDebug
```

The debug APK is written to `app/build/outputs/apk/debug/app-debug.apk`.

## GitHub Actions

Push this repository to GitHub to run Android unit tests, emulator tests, and a debug APK build. Publish a GitHub release with a version tag such as `v1.2.3` to build and attach `DailyPlate-v1.2.3-android.apk` automatically. The release APK is signed with the Android debug key for direct installation; it is not signed for Google Play.
