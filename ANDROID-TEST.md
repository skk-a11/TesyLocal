# TESY Local Test 3.5.1-test

This is an independent test build based on skk-a11/TesyLocal v3.5.1, commit b970e5a3dfac1d9c7b2d6b68b1f16f9761ae03e6. The original MIT licence is included. No changes to the upstream repository or Home Assistant are required.

## Install

Build the optional test variant from source using the instructions below. It requires Android 8.0 or later, targets Android 14 and appears as **TESY Local Test**. It has its own application ID, bg.tesylocal.telemetry, and its own preferences. Select the heater again on first launch. Keep the original app installed. Android Studio signs your debug APK locally. A differently signed build with the same test ID may require removing the earlier test installation and its settings.

The two diagnostic dialogs only read status. Ordinary controls can change the physical heater. Use a trusted network. Review copied diagnostics before sharing, especially weekly schedules.

## Changes

| Area | Behaviour |
|---|---|
| Sleep | The editor accepts a reported duration without temperature and saves only minutes. The tile shows duration. An absent target remains unknown. |
| Delayed start | Save time and temperature separately from activation. The official phone app selects delay start through operating mode. Ending it switches to Manual and can start heating immediately. Both mode changes require confirmation. When the mode is unrecognised, activation stays disabled. |
| Connection | A failed or invalid status read locks writes. A snapshot also expires after 90 seconds without a successful read. The screen retains the last read time and dims old values. A valid read restores eligible controls. |
| Confirmation | The app checks identity and relevant settings again before sending. A write is sent once, followed by status reads. Missing fields and unrelated changes cannot clear an outstanding request. Matching values, replacement requests for the same setting or explicitly forgetting the device resolve stored expectations. |
| Identification | Explicit MAC or serial metadata identifies a heater when available. Re-select a moved heater at its new address to recover the saved name. If a known address reports a different or missing pinned ID, controls lock. Verify the physical appliance before forgetting a stale association. |
| Refresh | The selected device refreshes on resume and approximately 60 seconds after completed reads in the foreground. Busy operations and pending dial edits defer refresh. No background polling service is installed. |

The official phone settings forms save Sleep duration and delayed-start temperature and duration. The CN05/CN06 phone controls use operating mode for activation. The app accepts whole minutes within the official ranges of 150–900 for Sleep and 60–5760 for delayed start, including intermediate values already reported by firmware. Actual firmware acceptance needs testing. A matching subsequent read confirms the observed setting, not physical heating activity.

The app never guesses a model from the IP address. Without stable metadata, the entry is marked **IP only**. A replacement heater at that address may be indistinguishable. A DHCP reservation helps in that case. Existing host/name records are migrated within the same installation. The separate test app cannot import another package's private preferences.

## Hardware acceptance checklist

1. Compare the displayed model with the appliance label. Record whether the app shows IP only. Confirm the name survives reopening.
2. Check the reported Sleep duration. If testing a change, record the original and restore it afterward. Verify that saving the duration does not activate Sleep.
3. Verify that saving delayed-start settings leaves the operating mode unchanged. Only test activation if the resulting heating behaviour is intended. Review the confirmation before returning to Manual.
4. Leave the app visible and observe an ordinary panel change over the next refresh cycle.
5. With no pending commands, disconnect only the test phone from the heater network and refresh. Check that stale controls lock. Reconnect and refresh to verify recovery.
6. Check both diagnostic dialogs. Missing telemetry or program data must remain unknown. Neither screen proves fully offline operation.

## Build and checks

Use Android SDK 35, JDK 17 and Gradle 8.9. The upstream repository does not include a Gradle wrapper. Run `gradle -PtelemetrySideBySide :app:assembleDebug` to build the separate variant with your own local debug key. Install `app/build/outputs/apk/debug/app-debug.apk` on the test phone. No APK or signing key is committed.

For verification, a separate test APK was built directly with Android SDK 35 tools, including Java compilation, AAPT2, D8, alignment and APK signing. The v2 and v3 signatures verified. The Gradle task itself was not exercised. No Android device, emulator or physical convector was available for runtime tests.

Run `checks/run.sh` with JDK 17 for 457 checks. For the additional 37 JSON checks, set ANDROID_JSON_JAR to a local copy of the test dependency com.vaadin.external.google:android-json:0.0.20131108.vaadin1. Android supplies org.json in the installed app.

| Standalone checks | Passed |
|---|---:|
| Sleep and delayed-start settings | 29 |
| Device identity and address changes | 36 |
| Confirmation, status parsing, freshness and write checks | 37 |
| Temperature diagnostics | 18 |
| Weekly diagnostics, including slot coverage | 374 |
| Total | 494 |

The checks exercise Java logic with synthetic inputs. Android lifecycle timing, dialog interactions and actual firmware responses still require device testing.
