# Sudarshan XII (Android)

Study app for https://souvikmalo.github.io/sudarshanxii/ — reads `data.json` from the site.
Runs on Android 6.0+ (minSdk 23). Kotlin + Jetpack Compose, Java 17.

First time in a new Codespace:

    ./setup.sh
    ./gradlew assembleRelease

Signed APK: `app/build/outputs/apk/release/app-release.apk`

Keep `release.jks` and `keystore.properties` backed up. Every update must be signed with the same key,
or Android refuses to install it over the old version.
