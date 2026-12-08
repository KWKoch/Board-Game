# Board Game

Native Android app (Kotlin + Jetpack Compose). Working title. Squatch Squad Studios.

## Get the APK

Every push to `main` builds a debug APK and posts it to the **latest** release:

https://github.com/KWKoch/board-game/releases/tag/latest

Open that link on your phone, download `board-game-debug.apk`, and install it. You'll need to allow installs from your browser the first time.

## Build locally

Needs JDK 17 and the Android SDK.

    ./gradlew assembleDebug

APK lands in `app/build/outputs/apk/debug/`.
