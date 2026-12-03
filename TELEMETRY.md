# CN06AS 4.79 | Can the heater report room temperature and element activity locally?

**Open question.** The official Android app knows how to consume these readings. Only a fresh reply from the heater can establish what firmware 4.79 actually returns in each Wi-Fi mode. This diagnostic records observations without changing heater settings.

## Evidence for the developer

The original source references below come from the source map for `assets/public/static/js/main.bd3f5af5.js` in the supplied MyTESY 3.0 Android package. No vendor source is included.

| Source | Finding |
|---|---|
| models/modelsFactory.js and models/cn05/cn06uv.js | The CN06 UV model inherits the CN05 UV handling. |
| models/cn05/cn05Basic.js, lines 116 and 202 | The temperature statistics handler consumes four fields. The status handler dispatches nested entries by name, assuming success when an entry omits its code. |
| services/Http.js, lines 35–42 | Local HTTP responses enter the message processor. |
| init.js, lines 289 and 526 onward | The app can initialise devices from the account and polls locally selected devices every 60 seconds. |
| pages/phoneApp/DeviceCN05UV.js, lines 255–326 | Missing room temperature can appear as zero. A powered heater can display Ready when an explicit heating-on reading is absent. |

I found no outgoing request for setTempStatistic in this bundle. The most relevant candidate location in a fresh getStatus reply is **payload.setTempStatistic.payload**. A handler shared with cloud messages cannot prove that the device includes this block in a local reply. An official-app screenshot may reflect cached state or display defaults.

| Field | Interpretation |
|---|---|
| currentTemp | Candidate measured room temperature in °C. Compare against the heater's own measured reading. |
| heating | Explicit on or off report. Check against independently observed activity. |
| target | Raw target field. Its precise meaning still needs confirmation on this firmware. |
| timeRemaining | Raw remaining time field. No unit conversion assumed. |

## Build and observe

Based on [TesyLocal v3.5.1](https://github.com/skk-a11/TesyLocal/tree/v3.5.1), commit b970e5a3dfac1d9c7b2d6b68b1f16f9761ae03e6. Use Gradle 8.9, JDK 17 and Android SDK 35 as in the original project. The upstream archive has no Gradle wrapper. From the project root, run the following with Gradle installed.

```sh
gradle -PtelemetrySideBySide :app:assembleDebug
```

The optional flag gives the debug build its own application ID and preferences. The APK will be under app/build/outputs/apk/debug/. The separate installation is labelled TESY Local Test. The diagnostic build has the new Local telemetry button. The ordinary app controls remain functional outside that view.

1. Select the intended heater. Keep normal home Wi-Fi and existing registration unchanged. Open **Settings → Local telemetry**. Verify the displayed address before interpreting observations.
2. The dialog requests a fresh getStatus on opening. Use **Read now** or enable **Repeat every 60 seconds**. Keep the dialog in the foreground. The interval starts after each reply. Only one sample runs at a time.
3. Observe a natural heating cycle. Record UTC times for independent observations of the element indicator or existing power measurement and the displayed measured room temperature. Keep the same operating mode if possible. Capture at least two samples on each side of a transition. Repeat for a second cycle if feasible.
4. Tap **Copy samples** before closing or leaving the app. Paste into a note and add firmware, network mode and observations. The report contains timestamps and selected fields only. It omits addresses, device identifiers and full responses. The clipboard can retain the copied text. The dialog keeps up to 60 samples, newest first, trims large reports, and discards them when closed or the app stops.
5. Compare each field separately. A changing measured temperature can be useful even if activity is absent. If someone later supplies observations from factory Wi-Fi LOCAL, analyse those separately. No reset, internet interruption or firmware change is needed for this first test.

## Interpret results

- **Block absent** means that reply lacks the expected entry. Repeated absence across a cycle narrows the finding to that mode and response format. It cannot rule out other reports.
- **?** means missing or unrecognised. The parser accepts simple decimal numbers and explicit lowercase on/off. It preserves a reported zero. It never substitutes the selected temperature, power switch or Manual mode. A numeric value still needs a plausibility check.
- **Direct fields** are separately labelled candidates at the top of the status payload. Other layouts are outside this check.
- **Rejected code or failed read** provides no activity evidence. The dialog uses the existing app's validated response reader. It never reuses an earlier sample to fill missing values.
- **Values present but constant** may be stale. Compare across transitions. A timestamp marks receipt on the phone, not measurement by the heater.
- **Values track independent observations** supports displaying the verified field for this particular firmware and network mode. Establish freshness and timeout behaviour before adding it to the normal home screen.

## Verification scope

See [current build and test results](ANDROID-TEST.md).
