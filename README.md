# الروندة (Ronda)

A portrait-first Moroccan Ronda card game for Android, built with Kotlin and
Jetpack Compose. The table uses the 40-card Spanish deck: ranks 1–7, 10, 11,
and 12 in Oros, Copas, Espadas, and Bastos.

## Play

Open the app and tap one of your three cards to play it. A card captures a
matching rank and any consecutive ascending cards on the table (for example,
a 5 captures a 5, 6, and 7). If there is no match, it stays on the table.
Rounds deal three cards to each player at a time. Scores carry between rounds
until the configured 41- or 61-point target is reached.

The settings menu offers casual and tactical deterministic AI, local
pass-and-play, a wood or green-felt table, and both target scores. The rules
dialog explains the Ronda, Tringa, Minta, Missa, and last-capture bonuses.
Arabic Darija labels, optional device text-to-speech callouts, haptic card
feedback, a volume slider, a turn-history drawer, and rematch controls are
included. Optional voice clips and slide/capture effects can be supplied in
`app/src/main/assets/audio/`; synthesized audio is used when clips are absent.

## Build

Open this directory in Android Studio with Android Gradle Plugin 8.7.3, JDK
17+, and Android SDK Platform 35, then run the `app` configuration. The debug
APK can also be built with Gradle 8.9 using `gradle --no-daemon assembleDebug`.

The rules and deterministic move evaluation live in
`app/src/main/java/com/electra/launcher/engine/RondaRules.kt`.
