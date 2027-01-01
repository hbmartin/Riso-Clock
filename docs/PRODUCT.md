# What Riso Clock does

Riso Clock is an offline clock for any Android device with an e-ink screen. It has five equal tools: alarms, a clock, a world clock for travelers, timers and a stopwatch. This page records what was agreed. When the app and this page differ, one of them is wrong.

## Every page

- Five tabs: Alarm, Clock, World, Timer and Stopwatch. The app reopens on the tab used last.
- The theme is System, Paper or Ink. A decorative band tops each page: Dial arcs, Minute rule, Sun and moon, Today's daylight or None.
- The languages are English, German, Spanish, French, Russian and Simplified Chinese.
- Nothing moves on its own except the time. Pages change at most once a minute, except a timer in its last minute and a running stopwatch.

## Alarms

- An alarm has a time, weekdays or a date, a label, a sound, vibration, a snooze length and a fade-in. It can follow the clock of another city. A one-time alarm always holds a real date. If you pick none, it takes the next time that hour comes round.
- Skip next sits a repeating alarm out once. Use its scheduled day even if a clock change pushes the ring past midnight. Dates and relative day labels follow the alarm’s city.
- On a wide screen the list and the editor share the page. On a small one the editor has its own page. The editor shows the date a one-time alarm will use when saved. Nothing changes until you press Save.
- Changing the time, date, weekdays or time zone switches the alarm on and cancels its snooze. A skipped date stays skipped if the new schedule still includes it. Other edits preserve the current state, including snoozes.
- Tap a ringing alarm to snooze it. Hold Stop for about a second to end it. Side buttons snooze, stop or change the volume, as set in Settings.
- Alarms and timers share a ringing limit of 1 to 60 minutes, initially 10. Each alert has its own deadline. After a restart, wait for a usable clock, then ring only for the time remaining. After the deadline, report a missed alarm or unanswered timer. Opening or dismissing a missed alarm clears just that occurrence.
- Stop ends all alarms and timers ringing when you begin the action. Snooze applies only to the alarms in that group and uses their shortest snooze length. Anything that starts ringing during the action stays active.
- One sound plays. An audible alarm takes priority, followed by an audible timer. An alarm can vibrate even when the timer supplies the sound.
- Sounds come from the device or from your own files. If a sound cannot play, a sound inside the app plays.
- Permissions are requested on one page when you save the first alarm or timer. The Alarm page warns until they are all there.

## Clock

- Four faces: large digits, a dial, a plate with the date and the days left in the year, and the time in words. A button shows all four to choose from.
- Tap the face for a full-screen clock and tap again to return. The screen stays on only while the device is plugged in.

## World

- Each city has one strip spanning the current day at Here, even when that day has 23 or 25 hours. Hour marks follow each city’s own clock. Real darkness is inked, from sunset to sunrise. One line marks now across every strip.
- Here is always first. It starts as the main city of the device's time zone. You can choose a closer one in that time zone, and the app remembers it for that zone. The app never asks for your location.
- Home appears below Here only while you are in another time zone, even if both clocks currently agree. Differences count from Here.
- The other cities keep your order.
- Tap an hour on a strip to show that moment in every city. Now returns to the present.
- A line warns when a city's clocks change within seven days.

## Timers and stopwatch

- Type a length or tap a recent one. The most recent choice comes first. Default lengths fill any space left. Several timers can run at once.
- Above one minute the digits and ring change together at whole minutes. At 60 seconds the ring refills. Each tick now represents one second. Paused timers show the exact time left.
- A timer that nobody answers stops at the shared ringing limit and says so. If a restart loses the deadline because the device clock was never set, the timer stays visible as unanswered without an end time.
- The stopwatch shows whole seconds while it runs and hundredths when it stops. It keeps laps and shares them as text.
- After a restart the stopwatch estimates downtime once from the device clock, then resumes counting elapsed time. If the clock shows a plausible but incorrect time at startup, the estimate can be wrong. Later clock changes leave the running total and recorded laps alone. If the clock was unset both when the stopwatch ran and when the device restarted, it resumes from the last saved total once the clock is set.

## When storage fails

Alarm, Timer and Stopwatch show a warning with Retry. If the app cannot load your data, it keeps your entry and waits for a successful read. If saving fails, changes remain active but may be lost when the app restarts. Retry saves the current state without repeating the action.

## Not included

Widgets, requests from assistants or other apps, importing alarms, shake and flip gestures, a system screen saver, notifications about upcoming alarms and backup.
