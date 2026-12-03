# TesyLocal | Weekly scheduling on CN06AS firmware 4.79

**We can reproduce the complete identifier table. Local retrieval and persistence remain unverified.** The most useful next observation is a fresh local response from a heater that already has distinct intervals on two or more days.

This project extends TesyLocal v3.5.1 (b970e5a3dfac1d9c7b2d6b68b1f16f9761ae03e6). It includes the earlier temperature diagnostic. No schedule changes are sent. The original app's ordinary controls remain available outside the diagnostic screens.

## Why the official app can show a week

I traced the CN06 UV path in MyTESY Android 3.0, using the source map for main.bd3f5af5.js. The following references let the developer reproduce the findings without distributing the vendor bundle.

| Source and location | Evidence |
|---|---|
| models/cn05/cn06uv.js and models/cn05/cn05Basic.js, lines 109–113 and 158–163 | The inherited class defines setProgram twice. JavaScript uses the later method, which processes one interval. Both definitions survive in the compiled bundle. The earlier whole-program handler is shadowed. |
| init.js, lines 149–165 and 289, and redux/reducers/DevicesReducer.js, lines 80–86 | The app loads account state and merges individual intervals by identifier. A populated screen can combine cached data and incremental updates. |
| models/cn05/cn05Basic.js, lines 202–211 | getStatus dispatches nested command entries. This makes a nested interval worth checking. It does not establish that the heater returns any schedule locally. |
| services/serviceFactory.js, lines 15–35, and pages/phoneApp/DeviceCN05UV.js, lines 283–291 | The dispatcher selects HTTP for local operation. The Program tab can be available while local. UI availability alone cannot establish retrieval or persistence. |
| pages/phoneApp/DeviceCN05UVProgram.js, lines 107–123 and 419–440 | Activating selects program mode. Deactivating selects manual heating mode. Deactivation can therefore change how the heater runs. |
| helpers/DeviceSettingsHelper.js, lines 137–147 and 292–299 | The activation path uses setMode. A separate setProgramStatus helper exists, but I found no invocation of that helper in this bundle. Preserve both observations independently. |

I found no dedicated outgoing full-week read in the examined CN06 path. A single returned interval, selected mode, or status flag cannot reconstruct a complete schedule. An absent field must never clear a previously known schedule.

## Weekday and identifier conversion

The APK's embedded table matches the following formula for **all 336 entries**. These are possible starting positions. The table does not establish firmware storage capacity.

    program_number = 1 + 48 × day + 2 × hour + minute / 30

Only use this after validating day 0–6, hour 0–23 and minute 00 or 30. For the inverse, subtract one, divide by 48 for the zero-based day and multiply the remainder by 30 for minutes since midnight. The identifier depends only on weekday and start time.

| Day | TESY | First ID | Last ID |
|---|---:|---:|---:|
| Monday | 0 | 1 | 48 |
| Tuesday | 1 | 49 | 96 |
| Wednesday | 2 | 97 | 144 |
| Thursday | 3 | 145 | 192 |
| Friday | 4 | 193 | 240 |
| Saturday | 5 | 241 | 288 |
| Sunday | 6 | 289 | 336 |

For Android java.time.DayOfWeek, subtract one from getValue(). For java.util.Calendar.DAY_OF_WEEK, use (value + 5) % 7. For JavaScript getDay(), use (value + 6) % 7. Use the heater's local wall clock. Preserve the original weekday even when the phone is travelling.

For example, Monday 06:30–08:00 at 21 °C has day 0 and identifier 14. Moving it to Tuesday at the same time changes its identifier to 62. Changing only temperature or end time preserves the identifier. The helper can represent the ID as a decimal string. Accept integers and decimal digit strings when reading.

The source archive includes an independently calculated lookup in checks/weekly-slots.csv.

## Validation and editing pitfalls

- The phone form uses whole degrees from 10 to 30 °C. Flag outliers for review. This is a UI range, not verified firmware acceptance.
- The add form initialises its end to 23:59, while the picker includes 24:00. Preserve either spelling when reading. Never use 24:00 as a start or silently convert it to 00:00 on the same day.
- Require an end later than the start. Flag midnight crossings for manual review. Do not split them automatically without verifying both days.
- Two intervals conflict when they share a weekday and each starts before the other ends. Thus 06:30–08:00 and 08:00–09:00 can touch. Reject duplicates, partial overlaps and containment.
- For future edits, exclude only the exact original record from conflict checks. The official edit form can compare an interval against itself. Validate against the destination day as well when moving.
- The vendor lookup defaults to ID 1 when a start cannot be found. Reject an invalid start so Monday midnight cannot be overwritten accidentally.
- The official edit helper deletes the old entry, waits roughly two seconds and adds the replacement. Copying a day also removes destination entries before adding replacements. These operations can leave partial schedules. Avoid reproducing them until full read-back and recovery are demonstrated.

Relevant files include helpers/ProgramHelper.js, helpers/DeviceSettingsHelper.js lines 230–289, pages/phoneApp/AddProgram.js, EditProgram.js and DeviceCN05UVProgram.js lines 54–103 and 206–255.

## Read-only hardware check

1. Use a heater with an existing known program. Record its firmware, Wi-Fi mode and expected intervals from the usual app. Choose a week with distinct entries across several days if available. No reset, cloud disconnection or program change is needed.
2. Build with JDK 17, Gradle 8.9 and Android SDK 35. The upstream project has no wrapper. Run `gradle -PtelemetrySideBySide :app:assembleDebug` to build a variant that can be installed alongside the signed app. The debug APK is built under app/build/outputs/apk/debug/. Select the intended heater in this separate installation.
3. Open **Settings → Weekly schedule**. The app reads a fresh getStatus on opening. Use **Read now** or enable 60-second repeats while the dialog stays open. The timestamp is UTC receipt time. The interval times remain the original device times.
4. Compare the returned days, identifiers, start/end times and temperatures with your reference. If possible, repeat across a naturally occurring interval boundary. Close and reopen the diagnostic for an independent read.
5. Use **Copy samples** before leaving. The report excludes device identifiers and raw JSON, but the schedule itself can reveal occupancy patterns. Review before sharing. Up to 60 samples are kept in memory, with older samples trimmed for large reports. The OS clipboard can persist after closing.

| Observation | Interpretation |
|---|---|
| Failed read or rejected code | No reliable conclusion. The original reader expects a valid envelope and limits replies to 64 KiB. |
| Mode or status only | Some state is visible. No interval retrieval demonstrated. |
| Missing, empty or unrecognised program data | Inconclusive. Never replace stored intervals with an empty week on this basis. |
| One interval despite several configured | Evidence for partial reporting. Compare its ID across a natural transition. |
| Multiple intervals | Compare all entries against the reference, including inactive days. Check for missing or extra entries. |
| Complete match on repeat reads | Evidence for local reading on this configuration. Writes, persistence after changes and offline operation remain separate questions. |

The parser checks a single setProgram payload, nested program maps, keyed collections and lists, plus direct program candidates. These are possible representations. The diagnostic reports observed and computed identifiers separately, flags mismatches and overlaps, and never merges responses. Unknown shapes, invalid ranges and unrecognised field names may contain information outside its scope. Diagnostic field labels are English. Navigation and controls support Bulgarian and English.

## Verification

The 336 identifiers matched the APK table. See [current build and test results](ANDROID-TEST.md).
