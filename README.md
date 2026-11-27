# DailyPlate Android

Standalone Android app for DailyPlate, built with Kotlin, Jetpack Compose, and Room. User data is stored locally on the device.

## Build locally

Install JDK 17, Android SDK platform 36, and Gradle 8.14.3, then run from this directory:

```sh
gradle :app:testDebugUnitTest :app:assembleDebug
```

The debug APK is written to `app/build/outputs/apk/debug/app-debug.apk`.

## GitHub Actions

Push this repository to GitHub to run Android unit tests, emulator tests, and a debug APK build. Publishing a GitHub release with a version tag such as `1.2.3` (a leading `v` is optional) automatically builds and attaches `DailyPlate-1.2.3-android.apk`.

You can also run the **Android Release** workflow manually from the repository's Actions tab. Enter the tag of an existing published release, such as `1.2.3`; the workflow checks out that tag, builds the APK, and attaches it to that release. The release APK is signed with the Android debug key for direct installation; it is not signed for Google Play.

