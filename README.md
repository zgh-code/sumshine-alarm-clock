![Sumshine](docs/banner.png)
A kotlin based alarm clock with no ads, no tracking and optional math problems.

## What it does

- **Three ways to stop an alarm:** tap once (like a normal alarm), pick the answer for an easy math sum, or type the answer to a harder problem.
- **Bedtime:** choose your sleep and wake up times, with an optional notification when it's time for bed.
- **Several alarms:** set as many as you need. Hold down on one to copy, skip or delete it.
- **Six dark themes:** more will be added in future updates.
- **Folding phones:** it has layouts for both screens, and keeps your place when you fold or unfold.
<br>

## Image preview
<p align="center">
  <img src="docs/alarms.jpg" width="24%" alt="The Alarms page">
  <img src="docs/bedtime.jpg" width="24%" alt="The Bedtime page">
  <img src="docs/ringing.jpg" width="24%" alt="A normal alarm ringing, with a Stop button">
  <img src="docs/math.jpg" width="24%" alt="A math alarm ringing, with four answers to pick from">
</p>
<br>

## Permissions
This was really important to me there are no ads, accounts, tracking or sleep analysis. The app doesn't have permission to use the internet, so it can't send your data anywhere. The full code is open source, right here in this repo.

| Permission | Why it's needed |
|---|---|
| `USE_EXACT_ALARM`, `SCHEDULE_EXACT_ALARM` | Ring at the right minute |
| `POST_NOTIFICATIONS`, `USE_FULL_SCREEN_INTENT` | Show the alarm, over the lock screen too |
| `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_SYSTEM_EXEMPTED`, `WAKE_LOCK` | Keep ringing until you turn it off |
| `RECEIVE_BOOT_COMPLETED` | Set alarms again after a restart |
| `VIBRATE` | Vibrate with the alarm |

## Build it

Open the project in Android Studio and press Run. It needs Android 12 or newer.

Run the tests with:

```bash
./gradlew testDebugUnitTest
```

## Privacy

See [PRIVACY.md](PRIVACY.md).

## License

Copyright (C) 2026 zgh-code

Sumshine is free software under the [GNU General Public License, version 3](LICENSE). It comes with no warranty.

The [Barlow](https://github.com/jpt/barlow) font is under the SIL Open Font License. Its license is in `app/src/main/assets/licenses`.
