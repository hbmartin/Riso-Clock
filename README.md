# Riso Clock

Android application `me.haroldmartin.risoclock`.

## Run locally

Install JDK 21 and Android SDK Platform 37.1, Build Tools 37.0.0 and Platform Tools. Set `JAVA_HOME` and `ANDROID_HOME`. Use Bash and Python 3.10+ for the helper scripts. Android Studio and ordinary Gradle builds work without Python. The first build downloads dependencies. The app works offline.

```sh
./scripts/verify.sh --quick
adb devices -l
./scripts/install-debug.sh --serial SERIAL
```

Open the root directory in Android Studio or run `./gradlew :app:assembleDebug`. Replace the body of `Home.kt` to start your feature. Use Settings to change theme or paging. Diagnostics appears only in debug builds.

- [Build, test and customize](docs/DEVELOPMENT.md)
- [E-ink behavior and device checks](docs/DEVICE-TESTING.md)
- [Sign and publish to GitHub Releases](docs/RELEASING.md)
- [License](LICENSE.txt)

Review the icon, backup policy, description, privacy choices and license before distribution. Publishing starts disabled.
