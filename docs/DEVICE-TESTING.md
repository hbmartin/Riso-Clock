# Testing on e-ink and emulators

Use an unlocked, authorized Android device or disposable emulator at API 29 or newer. Leave at least 150 MiB free in device data storage. Select the exact serial from the first command and substitute it for `SERIAL`.

```sh
adb devices -l
./scripts/install-debug.sh --serial SERIAL
./scripts/device-test.sh --serial SERIAL
```

The install helper builds and launches the ID ending in `.debug`. It requests an in-place install and preserves its data. A signature mismatch stops installation. Recover the original debug key or choose a fresh emulator. The helper never uninstalls a conflicting app.

Some e-readers automatically freeze newly installed apps. If the test cannot resolve its launcher on such a device, keep the screen awake and use `./scripts/device-test.sh --serial SERIAL --enable-sandbox`. This waits for the install policy to settle and enables disabled packages only among the two temporary packages installed by the current run. It leaves the device-wide freeze policy and existing apps alone.

## What the automated test does

The device helper builds with `-PisolatedDeviceTest`, which replaces `.debug` with `.sandbox` for this invocation. Release always uses the base ID. The helper checks APK identities and the AndroidJUnitRunner target, then refuses either pre-existing sandbox package. It installs only `.sandbox` and `.sandbox.test`. Run one device test at a time per checkout. Use the helper for this test because invoking individual cases out of order skips the setup.

1. Start with System and hardware paging enabled. Save Ink and switch paging off. Observe the saved selections, recreate the activity and check the route and settings.
2. End the first instrumentation process, force-stop the sandbox and start a separate instrumentation invocation. Verify both preferences, capture the app's Settings surface and use Back to reach the tab that was open.
3. Require a complete pass for each named test. Save device information, test results and the synthetic screenshot in `build/reports/device/`. The serial is for local selection only. Review any new fixture data before sharing reports.
4. Remove the test APK and sandbox installed by this run. Preserve ordinary debug and release installations.

After an explicit package rejection, a user restriction or a refusal for insufficient internal storage, fix the cause and retry. If the run is interrupted, inspect `build/sandbox-install.json` before cleaning build output. Match its serial to the connected device. Check each name under `installed` and any `pending` package with `adb -s SERIAL shell pm path PACKAGE`.

An install recorded as `pending` may have completed before ADB lost contact. The runner only uninstalls packages it confirmed installing. A pending entry alone cannot establish ownership. If ownership is clear, remove that run's package with `adb -s SERIAL uninstall PACKAGE`, test APK first. Remove the local recovery file once those packages are absent. If ownership is unclear, keep the packages and use a fresh emulator. Do not clear an existing app to unblock the test.

## Alarms and timers

No automated test can show that a device wakes up. Check these on a real BOOX Note Air4 C and on an API 37 emulator before a release. Settings → Diagnostics in a debug build can ring a timer in ten seconds and an alarm in the next minute.

- An alarm rings with the screen off, after an hour without use, and after a restart without unlocking.
- It rings with each permission refused in turn, and the Alarm page warns about it.
- Two timers a few minutes apart ring on time after a long sleep.
- Check [background audio](#android-17-background-audio) under normal and forced policies separately. The fade-in starts quietly and leaves the device’s alarm volume alone.
- On Android 12 and 12L outside the battery exemption, schedule with exact access, revoke it in Settings and leave the app closed. Check that an inexact wake-up remains in `adb -s SERIAL shell dumpsys alarm`. Record its delay and verify a single alert, or a missed notice if the window has closed. Repeat with access granted throughout.
- Start holding Stop just before a second timer or alarm rings. Only the earlier group should stop. Then start holding after both are ringing. Both should stop. Try the notification, side buttons and screen reader too. Snooze leaves timers active.
- With the ringing service unavailable, check that a second timer expiring leaves the backup notification audible. Check again when the service can take over. Confirm a silent alarm does not silence a sounding timer. Repeat with notifications refused, then with the backup channel silenced in the system's settings. If the service was started, it plays the configured alarm or timer sound from the background and the backup sound must not play on top. Android may mute or end a service that is not in front, as under [background audio](#android-17-background-audio), so record the Android version, the policy and what you actually hear.
- Let two timers expire one minute apart in extended idle. Confirm both stop at their own deadlines. Check each missed notification can be dismissed independently.
- A tap snoozes. A short touch on Stop does nothing and a hold of about a second stops it. The ring fills in four steps without ghosting.
- The page and volume buttons do what Settings says, with the screen on and over the lock screen.
- An unanswered alarm stops after the time set and leaves a notification. A tap on that opens the app once and the notification stays away.
- The device's own app freezing does not stop alarms. If it does, note which setting helps, because the Permissions page gives advice about it.
- Change the clock and the time zone by hand while an alarm is set, an alarm is snoozed and a timer runs.

## Android 17 background audio

Use a disposable API 37 emulator. Record whether full-screen access is allowed in Settings and save the initial `mHardeningOverride` from `adb -s SERIAL shell dumpsys audio`. Check `adb -s SERIAL shell cmd audio` for the commands this image supports. A successful exit alone does not confirm a mode change.

1. Start with the default policy. On the Android 17 release image, `adb -s SERIAL shell cmd audio clear-hardening` restores it. Verify `mHardeningOverride=0` in the audio dump.
2. Start a short timer, leave the app and switch off the screen. Test with full-screen access allowed and denied. Check the effective permission in Settings. A package-level denial can be overridden by a UID grant. For the denied case verify the display stays asleep with `adb -s SERIAL shell dumpsys power` and confirm the ringing screen never opened. Record the alarm player’s state, any mute reason and the sound you actually hear. A running service alone cannot confirm sound.
3. On images listing `set-hardening`, run `adb -s SERIAL shell cmd audio set-hardening 1` and verify `mHardeningOverride=2`. Repeat the test and record this result separately. [Forced enforcement](https://developer.android.com/about/versions/17/changes/bg-audio#testing-changes) removes the usual exact-alarm exemption. Muting here does not establish a failure under default policy.
4. Restore the initial override and full-screen setting, and verify both. If the shell differs or you cannot verify a mode, record the check as unverified.

## Manual acceptance

Run on an API 29 phone, an API 37 phone and a wide window. Include a real BOOX Note Air4 C before a release. Use an offline device with synthetic data. Record the build, OS, window size, density, font scale, navigation mode, e-ink refresh mode and observed behavior. A screenshot cannot establish refresh quality or ghosting.

- Cold-start with both system palettes. Inspect the splash, background, bar contrast and any flash when a stored override differs. Confirm static content stops redrawing. Check small launcher icons on both backgrounds.
- Use Settings, Back, rotation, split screen, gesture and three-button navigation. At 200% text size, wrap labels, reach the last action and check the page buttons where space permits. Repeat in RTL. If the feature uses a keyboard, check access to actions while the IME is visible.
- Focus Ink with the keyboard or D-pad and press Enter. Check that the row keeps focus through the save, the other controls stay legible and the next directional key moves from Ink.
- In debug, open **Settings → Diagnostics**. Compare measured window dimensions, scale, palette and input mode. Select **Long item**, focus the read-only pane with a keyboard or directional input and observe its focus, viewport and last movement. **Reset** returns to empty content. **Right to left** exercises Arabic text.
- Swipe the content vertically. It stays still under the finger and turns one page on release. With hardware paging enabled, Page Down or Volume Down advances a focused overflowing pane. Page Up or Volume Up goes back. An enclosing scroll can take over at a nested boundary. At the outer boundary a volume key reaches Android. Confirm it never activates an adjacent control. With paging off, volume keys control sound, Page keys keep platform scrolling and a swipe still turns one page.
- Exercise **Load failure** and **Write failure**. The message and Retry must stay available. Change settings inside a recovered example and leave Diagnostics. Confirm the real preferences are unaffected. No diagnostics entry should appear in a release.
- Repeat a cold start after changing real preferences. Check a signed update without clearing storage. Record any unavailable hardware keys or untested cases explicitly.
