# Habit Tracker

Android habit tracker with a phone app and Wear OS companion app.

The project is built with Kotlin, Jetpack Compose, Room, WorkManager, and the Wear OS Data Layer. The phone app manages habits, streaks, reminders, and local persistence; the watch app provides quick daily completion from the wrist, including Wear OS tile support.

## Features

- Android phone app built with Jetpack Compose and Material 3.
- Local habit persistence with Room.
- Habit reminders with WorkManager.
- JSON-oriented export/import support via Kotlin serialization.
- Wear OS companion app.
- Phone/watch sync using Google Play Services Wearable Data Layer.
- Wear OS tile for glanceable habit status.

## Modules

```text
app/   Android phone application
wear/  Wear OS companion application
```

Both modules currently use the same package/application id family:

```text
com.hugo.habitracker
```

## Build requirements

- JDK 17
- Android SDK with platform 35
- Android Gradle Plugin 8.9.x compatible toolchain

Create a local `local.properties` file outside git if needed:

```properties
sdk.dir=/path/to/Android/sdk
```

On this machine the SDK is usually:

```properties
sdk.dir=/home/thalos/Android/sdk
```

## Build from CLI

```bash
./gradlew :app:assembleDebug :wear:assembleDebug
```

Phone debug APK:

```text
app/build/outputs/apk/debug/app-debug.apk
```

Wear debug APK:

```text
wear/build/outputs/apk/debug/wear-debug.apk
```

## Release builds

Unsigned release builds can be produced with:

```bash
./gradlew :app:assembleRelease :wear:assembleRelease
```

Do **not** commit release keystores, signing configs, APKs, or AABs. Store signing material outside the repo and upload signed APKs as GitHub Release assets.

## Public repo notes

This repository intentionally excludes:

- Gradle caches
- build outputs
- debug/release APKs
- `local.properties`
- signing files
- IDE metadata

## License

No explicit license has been selected yet. Add one before inviting external reuse.
