# Electra Launcher

A native Kotlin/Compose Android HOME app with a dark vehicle showroom, animated
side door, installed-app grid, app search, and optional sound and finish settings.

## Open and run

Open this directory in Android Studio (Android Gradle Plugin 8.7.3, JDK 17+,
Android SDK Platform 35), sync Gradle, then run the `app` configuration on a
device or emulator (Android 8.0+). The app drawer displays **Electra** with its
launcher icon. Tap **Set as home** to request the Android Home role on Android
10+, or open Home settings on older Android versions. You can also select
Electra from the system's Home app settings. English and Arabic follow the
device or app language; Android 13+ exposes the app-language picker in system
settings.

## Vehicle assets

Place original transparent PNG layers in `app/src/main/assets/vehicle/`:

* `body.png`: vehicle with the near-side front door removed.
* `door.png`: the isolated door, aligned to the body.

Both images must have identical canvas dimensions and alignment. Until both
files are supplied, the launcher renders its built-in vector-style vehicle.
The opening animation rotates the door layer in 3D; it does not require a 3D
engine or a third-party model library.

The door sound is synthesized locally. No microphone or storage permissions,
ads, or network access are used. A narrow `<queries>` declaration allows
enumerating launchable apps without requesting `QUERY_ALL_PACKAGES`.
