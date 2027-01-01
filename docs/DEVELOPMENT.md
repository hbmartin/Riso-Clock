# Developing Riso Clock

Open the repository root in Android Studio. Choose JDK 21 for Gradle in the IDE and point `JAVA_HOME` and your shell `PATH` to the same JDK. Use the checked-in Gradle wrapper. No sibling checkout or local Maven publication is needed.

## Prepare a machine

Install the Android SDK command-line tools through SDK Manager. Set `ANDROID_HOME` to the SDK directory and put `platform-tools` and `cmdline-tools/latest/bin` on `PATH`. Accept the SDK licenses for this installation. Install the build packages through SDK Manager or run

```sh
sdkmanager "platforms;android-37.1" "build-tools;37.0.0" "platform-tools"
./gradlew --version
./scripts/verify.sh --quick
```

The minimum device API is 29. The target is 37. The compiler needs the 37.1 platform. A local `sdk.dir` in `local.properties` also works. The helpers use Bash and Python 3.10+ with the standard library. On a machine with an unavailable Gradle cache, set `GRADLE_USER_HOME` to a writable directory before building. The first build needs the network for Gradle, Maven artifacts and Robolectric's Android runtime. Runtime functionality is offline.

## Find your way

[PRODUCT.md](PRODUCT.md) says what the app does. The code is below `app/src/main/kotlin/me/haroldmartin/risoclock`.

| Package | What it holds |
| --- | --- |
| (root) | `App` shows the pages, the tab bar and the way back. `MainActivity` collects state and passes it down. `ClockApp` owns the two files the app keeps. |
| `look` | The theme, icons, tab bar, bands, tick ring, dial and the clocks that make a page change. |
| `clock`, `world` | The faces, the time in words, cities, daylight and the day strips. |
| `schedule` | Alarms, timers and the stopwatch as plain Kotlin without Android. |
| `ring` | Wake-ups, sound, notifications, the ringing page and permissions. |
| `alarm`, `timer`, `stopwatch`, `settings` | The pages of these tabs. |

### How an alarm rings

1. `Schedule` is everything that must survive a restart. Every change goes through `Engine`, one at a time. It brings the schedule up to date, makes the change and saves it.
2. `Schedule.wanted` works out from the saved state alone what the device should do: when to wake up, what rings and which notifications show. `AndroidDevice` does that. Doing it twice changes nothing, so the app does it again whenever it starts, the device restarts, or the clock or time zone changes.
3. Alarms, snoozes and timers wake the device through `setAlarmClock`, because a sleeping device may delay the other exact wake-ups when they come minutes apart. The end of a ring uses `setExactAndAllowWhileIdle`. `RingReceiver` then catches up, and `RingService` sounds for as long as the schedule says that something rings. The service decides nothing itself. When the system refuses to start it or to keep it in front, a notification with its own sound stands in. If the service runs but the user would not notice that notification, because notifications are off or its channel is blocked or silenced, the service makes the sound from the background instead, for as long as the system lets it.
4. Both files are in storage that can be read before the first unlock, so an alarm rings after a restart in the night. A damaged schedule is kept beside the new one, and the Alarm page says so.

Do not decide anything in a receiver, the service or a page that `Schedule` could decide. Add a test to `AlarmTest` or `TimerTest` first. `Clockwork` there moves time, restarts the device and travels between time zones.

### Rules for pages

- Use `RisoTheme` and the parts in `look`. `Page` and `PagedList` place content in one `RisoScaffold`, which owns insets, scrolling, snap behavior and page buttons. Avoid a second full-height scroll or window padding.
- Nothing polls and nothing animates. `rememberNow` wakes on the minute. `rememberBeat` wakes when something on the page would look different.
- `SettingsStore` saves the settings together. `SettingsModel` displays the last confirmed values and combines new edits into the next write. After a write failure, Retry or a new edit saves the latest requested combination. A read failure exposes defaults with editing disabled until Retry succeeds. Keep stored names stable or provide a migration, for the settings and for `Schedule`.
- `src/debug` provides Diagnostics. `src/release` supplies a no-op entry. Put synthetic data and debugging controls in the debug source set.
- The manifest disables backup. The rules in `res/xml/backup_rules.xml` exclude all storage from cloud backup and device transfer. The app has no Internet permission, account, Play Services or vendor SDK. `scripts/android.py` lists the exact permissions a release may ask for. Change the list only together with the manifest and the reason.

### Data and pictures

- City names are in `res/values*/cities.xml`, their positions and time zones in `res/raw/cities.csv` and `zones.csv`. `CitiesTest` checks them against each other.
- Translations are in `res/values-*/strings.xml`. The time in words is Kotlin code in `clock`, one file for each language.
- The fonts are unmodified files, because the license of Source Serif reserves its name. Work by others is listed in `res/raw/notice.txt`, which the About page shows.

## Run checks

| Purpose | Command |
| --- | --- |
| Fix formatting | `./gradlew :app:detektDebug --auto-correct` |
| Check style, compile and test on the host | `./scripts/verify.sh --quick` |
| Host UI tests only | `./gradlew :app:testDebugUnitTest` |
| Lint and Detekt | `./gradlew :app:lintDebug :app:detektMain` |
| Compare preview images | `./gradlew :app:validateDebugScreenshotTest` |
| Complete local verification | `./scripts/verify.sh` |
| Inspect the unsigned release | `./scripts/check-release.sh` |

The quick check runs Detekt on the debug sources first and stops there if it finds a problem. Auto-correct edits source files. It fixes import order, indentation and spacing and leaves findings that need a decision. Full verification includes the quick tasks, Python script tests, static analysis, screenshot comparison, instrumentation compilation and release inspection. It never selects a connected device. Reports are under `app/build/reports/` and `build/reports/`. Host UI tests use Robolectric at API 35. The device workflow runs the restart check separately.

CI also tests two Semgrep rules for Android command-line tool paths and atomic sandbox recovery writes. To run the same checks locally with Semgrep 1.190.0, use

```sh
semgrep --test config/semgrep
semgrep scan --error --config config/semgrep/android.yml --config config/semgrep/recovery.yml \
  .github/actions .github/workflows scripts/device.py
```

Previews in `app/src/screenshotTest/kotlin/preview/Screens.kt` draw each page from fixed sample data at a fixed time: on a phone, on a ten-inch reader, with double-size text in a right-to-left layout, and some of them in each language. To accept an intentional change, run `./gradlew :app:updateDebugScreenshotTest`, inspect the images in `app/src/screenshotTestDebug/reference/` and commit them with the UI change. The comparison lets 0.003% of the pixels differ, because Intel and Apple processors round the edges of curves differently. A screenshot plugin path encoding bug can cause `NoSuchFileException` in checkouts with non-ASCII characters in the absolute path. Use an ASCII checkout path for these tasks. Spaces in the path and Unicode in the app label work.

## Maintain the project

Git ignores `build/` and `output/` across modules and keeps those names available in source packages. If a module itself is named `output` or `build`, add an exception for its exact directory at the end of the root `.gitignore`. For example, `!/features/output/` tracks that module while its generated `build/` and `output/` folders stay ignored.

Keep `.riso.json` as a record of the original identity. Adopt future template improvements as reviewed patches. The project builds independently. Compare Gradle wrapper checksums, `gradle/libs.versions.toml`, SDK versions in CI and scripts, Riso behavior, settings migrations and release checks when upgrading. Use the published Riso dependency. Review `config/detekt/detekt.yml` and `app/lint.xml` before accepting rule changes. Lint skips `GradleDependency` and `AndroidGradlePluginVersion` so newer library, Gradle and Android Gradle Plugin releases remain advisory. Other enabled lint warnings still fail verification.

GitHub Actions runs host verification and disposable emulator tests. Dependabot checks Gradle dependencies and action pins weekly. Review grouped updates, inspect screenshot diffs, then exercise the supported API endpoints and an in-place update before [publishing](RELEASING.md).
