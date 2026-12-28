# Null Plate

An intermittent-fasting timer for Android. Tracks both sides of the clock — the fast and the eating window that follows it — with a playful, physiology-flavored commentary track instead of a plain countdown.

It is a port of [omfasty](https://github.com/anders81fin/omfasty), the same timer written as a bar widget for the [Omarchy](https://omarchy.org) shell. The rules are the same; the plumbing is not, for reasons described below.

## No account, no cloud, no ads

Everything stays on the phone. There is no sign-up, no subscription, no analytics and no advertising, and the app is free software under the MIT license.

That is not a promise you have to take on trust. The app declares no `INTERNET` permission, so Android will refuse it a network connection whatever its code asks for — check the list yourself:

```
aapt2 dump permissions app-debug.apk
```

Android's own cloud backup is switched off too (`allowBackup="false"`). Left on, the system would copy the app's data to the user's Google Drive without the app needing any permission at all, which would have made "stays on the phone" untrue no matter what the app did. The same goes for the phone-to-phone transfer offered when setting up a new device: the app's data extraction rules exclude it from that too.

The trade is that nothing else keeps a copy of your history, so **Export** writes it to a JSON file wherever you choose, and **Import** reads one back — for a new phone, or just to keep a copy you can read.

Your fasting history is health data. It belongs on your own device, and here it goes nowhere you did not send it.

## Features

- **Ongoing notification** counting up from the moment the fast started, with the current physiology stage as its text.
- **Fasting : eating ratio presets** — 14:10, 16:8, 18:6, 20:4, 22:2, and UMAD? (24:0, the joke option).
- **Eating-window tracking** — once a fast ends, the same counter runs against the eating-window target implied by the ratio you picked (`24 - fasting hours`).
- **Fix the start time** — forgot to press the button? While fasting, tap "Started … · Edit" and enter the real time. The moment it stands for is shown before you save, and the arrows beside it step to an earlier or later day; it cannot be in the future, before your previous fast ended, or more than 14 days back.
- **Stop whenever you like** — the clock is not a one-way street. "Discard" abandons a running fast without writing it to history (so a mistaken start cannot pad your streak), and "Stop" closes the eating window. Either one leaves the counter, the widget and the ongoing notification quiet until you start the next fast.
- **Progress bar** and a **streak counter** for fasts that hit their target.
- **Physiology-stage commentary** — a tongue-in-cheek line that updates through the fast (blood sugar, glycogen, the metabolic switch, ketosis, autophagy) and through the eating window (fueling up, window closing, into overtime). Not medical advice — it's a timer, not a lab.
- **Only real fasts count** — a fast ended before 12h is not saved: "End fast" then behaves like "Discard", and it affects neither the history, the streak nor the eating window.
- **Recent history** — the last three completed fasts, with actual vs. target hours.
- **Longest fasts** — the three longest fasts ever measured, regardless of when they happened.
- **Hourly nudges** — a notification on the hour, both while fasting and during the eating window.
- **Home screen widget** — the same ring, filling, with the clock in the middle.
- **Export and import** — the whole history as one readable JSON file.

## How it works

The desktop widget polled: a one-second timer recomputed the elapsed time and watched for a crossed hour boundary, which is affordable when a shell is always running. Android will not keep that alive, so both halves are handed to the platform instead.

The counter is an ongoing notification built with `setWhen(startedAt)` and `setUsesChronometer(true)`. The system redraws the elapsed time on its own, so no process of ours needs to stay awake for the timer to keep moving.

The nudges are scheduled rather than detected. Every whole-hour mark is computable in advance from the start instant, so the app enqueues the next one with WorkManager and re-arms it when it fires. Nothing watches the clock, and a nudge that arrives a minute late still reports the right hour.

State lives in two DataStore files — the current fast and the completed history — and the domain rules that read them (`app/src/main/java/io/github/anders81fin/nullplate/domain/`) are plain Kotlin with no Android dependencies, so they are covered by ordinary unit tests.

## Permissions

The app declares two: `POST_NOTIFICATIONS`, without which the timer and the nudges have nowhere to appear, and `RECEIVE_BOOT_COMPLETED`, which restores the running timer after a restart.

WorkManager, the library that schedules the hourly nudges, merges in two more of its own — `WAKE_LOCK` and `FOREGROUND_SERVICE`. Neither is used by this app's code, and neither grants network access. (It also declares `ACCESS_NETWORK_STATE`, which the manifest removes.)

## Building

Requires a JDK (17+) and the Android SDK.

```
./gradlew test          # unit tests, no device needed
./gradlew assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

## License

MIT — see [LICENSE](LICENSE).
