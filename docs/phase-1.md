# Phase 1 · Trip reliability

This branch still uses Android Auto projection for automatic trips. It does not
detect the ignition, query a head unit app, scan for cars, or use location or
activity recognition. A late projection disconnect will still produce a late
reminder. The connection filter waits two additional seconds for a quick
reconnect, preserving the timestamp of the original event for trip history.

## Build and verify

Use JDK 17 and Android SDK 34 with Build Tools 34.0.0. Set ANDROID_HOME or
provide sdk.dir in local.properties. The repository includes the Gradle 8.9
wrapper. Use the same commands as the Android checks workflow.

```sh
./gradlew --no-daemon --no-configuration-cache :app:assembleDebug :app:testDebugUnitTest :app:lintDebug
```

The first run requires access to the Gradle, Google and Maven repositories.
The APK is at app/build/outputs/apk/debug/app-debug.apk. Tests use virtual
coroutine time and Robolectric API 34 with the Room database. Lint is blocking
for errors. No signing keys or production credentials are used.

## Operating model

- Open Kerb and enable Android Auto monitoring. It defaults to off, including
  after upgrading from a build without this switch. Allow notifications on
  Android 13+ and Nearby devices on Android 14+ for the connected-device
  foreground service. If access is denied, Kerb shows a paused state. Grant
  access in App settings and return, or turn monitoring off.
- Reopening the app, rebooting or updating the package attempts to restore
  monitoring only when enabled. Android may block a background start. Open the
  app to retry. A force-stopped app needs to be opened again.
- The first projection reading reconciles the stored trip. A connected reading
  resumes an open trip without repeating the entry prompt. A stable disconnected
  reading closes an open trip. If a disconnect happened while Android had killed
  the process, the original disconnect time is unknown. Recovery uses the first
  observed disconnect time. Disabling monitoring closes the trip silently.
- Room schema v1 is unchanged. The latest open row wins, breaking ties by ID.
  Older open rows are closed at the latest start time with their checklists
  preserved. The former DataStore pointer is ignored. The coordinator serializes
  events, and database transactions guard against duplicate starts, stale ends
  and saves to a trip that has already ended.
- Each entry and departure notification targets a specific trip ID. Leaving or
  Both reminders that are unfinished trigger a departure notification. Entry
  still prompts the user to add an item. Pre-trip and recurring reminders are
  outside this phase.
- Diagnostics is optional. Enable it before reproducing a problem. Reopen the
  dialog to see the latest 50 UTC timestamps and event names. Turn it off to
  clear. ALERT_POSTED means Android accepted the notification call, not that
  the phone displayed or sounded it.

## Device acceptance checklist

Use a parked vehicle or Android Auto Desktop Head Unit. Do not interact with
the phone while driving.

1. Verify a clean install is idle. Deny each permission, then restore it via
   Settings. Confirm monitoring starts without a reboot and shows one ongoing
   notification. Repeat on API 26, 33 and 34+.
2. Connect, open Add reminder, save an exit reminder, then restart the service
   while connected. Expect one trip, one reminder and no repeated entry prompt.
3. Interrupt projection for under two seconds and reconnect. Confirm no exit.
   Disconnect for longer and verify one exit and one history record.
4. Test View list on cold launch and while another trip is active. Mark the
   previous item done. Check that Dismiss and Not now do not open the app.
5. Reboot with monitoring both enabled and disabled. Test with the screen
   locked, notifications blocked and a pending trip. Check recovery on reopen.
6. Compare the head unit shutdown time, DISCONNECTED and ALERT_POSTED on ZLink
   and QLink. Record the delay before and after DISCONNECTED separately.
