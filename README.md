# HabitIsle

HabitIsle turns a daily habit into a small island. Check in for the day and a new tile grows on it. Miss a day and that tile stays bare, so the island shows your actual history, good stretches and gaps alike.

<!-- Brag video: upload the video here through GitHub and replace this comment. -->

## Screenshots

<p align="center">
  <img src="docs/screenshots/home.png" alt="HabitIsle home screen" width="280">
  <img src="docs/screenshots/island.png" alt="A HabitIsle island on day 27" width="280">
</p>

## How it works

1. Create a goal, or tap Try Demo Mode to look around a sample island first.
2. Each day, log how it went: Thriving, Partial, Rest, or Missed. You can add a note too.
3. Every check-in fills the next tile. Tap any tile later to see that day or change it.
4. Drag to move around the island, pinch or scroll to zoom.
5. Open the Atlas to visit your other islands and seasons.
6. In Settings you can export your data as JSON, import a backup, and change reminders, biome, and sky.

A year is split into four seasons of 90 tiles. Finish one season and the bridge to the next opens. Endless goals start a fresh island when you complete one.

It runs offline. There are no accounts, no ads, and no server. Your data stays on your device, and you can export it as JSON whenever you want a backup.

Everything is free. There is no paid tier and nothing is locked.

## Download

Get the Android APK from the [v1.0.0 release](https://github.com/ibfavas/habitisle/releases/tag/v1.0.0).

## Run it yourself

Web version, with Node.js 24 or newer:

```sh
npm ci
npm run dev
```

Tests and production build:

```sh
npm test
npm run build
npm run preview
```

Android and desktop version, from the `kmp` folder with JDK 17:

```sh
cd kmp
./gradlew :shared:jvmTest
./gradlew :androidApp:assembleRelease
```

The Android app is Kotlin Multiplatform with Compose. The web app is React and Vite, and it installs as a PWA that works offline after the first load.

## A note on how this was made

This app is vibecoded. I built it by describing what I wanted and iterating on what came back, then testing and fixing things on my own phone. Expect rough edges in places, and feel free to open an issue or a pull request if you hit one.

## License

Apache License 2.0. See [LICENSE](LICENSE).
