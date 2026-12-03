package bg.tesylocal;

import java.util.Map;

public final class SettingValuesCheck {
  private static int count;

  private static void check(boolean ok) {
    if (!ok) throw new AssertionError("Settings check " + (count + 1));
    count++;
  }

  private static void reject(Runnable action) {
    try {
      action.run();
    } catch (IllegalArgumentException expected) {
      count++;
      return;
    }
    throw new AssertionError("Expected rejected input at " + (count + 1));
  }

  public static void main(String[] args) {
    String sleep = SettingValues.SLEEP, delay = SettingValues.DELAY;
    check(SettingValues.configuration(sleep, true, "", "360").equals(Map.of("time", 360)));
    check(SettingValues.configuration(sleep, true, "25", "150").equals(Map.of("time", 150)));
    check(SettingValues.configuration(sleep, true, "", "900").equals(Map.of("time", 900)));
    check(SettingValues.configuration(sleep, true, "", "175").equals(Map.of("time", 175)));
    reject(() -> SettingValues.configuration(sleep, true, "", "149"));
    reject(() -> SettingValues.configuration(sleep, true, "", "901"));
    reject(() -> SettingValues.configuration(sleep, true, "", "150.5"));
    reject(() -> SettingValues.configuration(sleep, true, "", ""));
    check(
        SettingValues.configuration(delay, true, "21", "120")
            .equals(Map.of("time", 120, "temp", 21)));
    check(
        SettingValues.configuration(delay, true, "10", "60")
            .equals(Map.of("time", 60, "temp", 10)));
    check(
        SettingValues.configuration(delay, true, "30", "5760")
            .equals(Map.of("time", 5760, "temp", 30)));
    check(
        SettingValues.configuration(delay, true, "20", "95")
            .equals(Map.of("time", 95, "temp", 20)));
    reject(() -> SettingValues.configuration(delay, true, "", "120"));
    reject(() -> SettingValues.configuration(delay, true, "22", "59"));
    reject(() -> SettingValues.configuration(delay, true, "22", "5761"));
    reject(() -> SettingValues.configuration(delay, true, "31", "120"));
    reject(() -> SettingValues.configuration(delay, true, "20.5", "120"));
    check(SettingValues.nextMode("off").equals("delay start"));
    check(SettingValues.nextMode("program").equals("delay start"));
    check(SettingValues.nextMode("heating").equals("delay start"));
    check(SettingValues.nextMode("delay start").equals("heating"));
    reject(() -> SettingValues.nextMode(""));
    reject(() -> SettingValues.nextMode("on"));
    check(
        SettingValues.configuration("setComfortTemp", false, "22", "").equals(Map.of("temp", 22)));
    check(
        SettingValues.configuration("setEcoTemp", true, "22", "480")
            .equals(Map.of("temp", 22, "time", 480)));
    check(
        SettingValues.configuration("setTCorrection", false, "-1,5", "")
            .equals(Map.of("temp", -1.5)));
    reject(() -> SettingValues.configuration("setTCorrection", false, "NaN", ""));
    check(SettingValues.number(120.0).equals("120"));
    check(SettingValues.number(null).isEmpty());
    System.out.println(count + " settings checks passed");
  }
}
