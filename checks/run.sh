#!/bin/sh
set -eu
cd "$(dirname "$0")/.."
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
src=app/src/main/java/bg/tesylocal
pkg=bg.tesylocal
javac -d "$out" "$src/ControlState.java" "$src/DeviceBook.java" "$src/SettingValues.java" "$src/Weekly.java" "$src/Telemetry.java" checks/DeviceBookCheck.java checks/SettingValuesCheck.java checks/TelemetryCheck.java checks/WeeklyCheck.java
for t in DeviceBookCheck SettingValuesCheck TelemetryCheck WeeklyCheck; do
    java -cp "$out" "$pkg.$t"
done
if [ -n "${ANDROID_JSON_JAR:-}" ]; then
    javac -cp "$out:$ANDROID_JSON_JAR" -d "$out" "$src/Reading.java" checks/ControlCheck.java
    java -cp "$out:$ANDROID_JSON_JAR" "$pkg.ControlCheck"
else
    echo "ControlCheck skipped. Set ANDROID_JSON_JAR to an Android-compatible org.json JAR."
fi
