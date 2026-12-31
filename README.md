# Riso Clock

An offline clock for Android devices with an e-ink screen: alarms, a clock, a world clock for travelers, timers and a stopwatch. It is built on [Riso Compose](https://github.com/hbmartin/Riso-Compose) and takes its look from [L'Heure](app/src/main/res/raw/notice.txt), an unofficial fork of LineageOS DeskClock. Riso Clock is unofficial too. The authors of L'Heure, The LineageOS Project and Google neither support nor endorse it.

## Run locally

Install JDK 21 and Android SDK Platform 37.1, Build Tools 37.0.0 and Platform Tools. Set `JAVA_HOME` and `ANDROID_HOME`. Use Bash and Python 3.10+ for the helper scripts. Android Studio and ordinary Gradle builds work without Python. The first build downloads dependencies. The app works offline.

```sh
./scripts/verify.sh --quick
adb devices -l
./scripts/install-debug.sh --serial SERIAL
```

Open the root directory in Android Studio or run `./gradlew :app:assembleDebug`. Settings shows Diagnostics in debug builds only. It can ring a timer in ten seconds and an alarm in the next minute.

- [What the app does](docs/PRODUCT.md)
- [Build, test and find your way in the code](docs/DEVELOPMENT.md)
- [E-ink behavior and device checks](docs/DEVICE-TESTING.md)
- [Sign and publish to GitHub Releases](docs/RELEASING.md)
- [License](LICENSE.txt) and [notices about work by others](app/src/main/res/raw/notice.txt)

Before a release, have native readers check the German, Spanish, French, Russian and Chinese text. Publishing starts disabled.
