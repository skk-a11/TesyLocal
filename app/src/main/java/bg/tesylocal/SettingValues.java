package bg.tesylocal;

import java.util.LinkedHashMap;
import java.util.Map;

/** Independent of Android so the payload rules can be tested without a heater. */
final class SettingValues {
  static final String SLEEP = "setSleepTemp";
  static final String DELAY = "setDelayedStart";

  static String number(Object raw) {
    String text = String.valueOf(raw).trim();
    if (!text.matches("-?[0-9]{1,6}([.,][0-9]{1,8})?")) return "";
    text = text.replace(',', '.');
    double n = Double.parseDouble(text);
    return n == (int) n ? Integer.toString((int) n) : Double.toString(n);
  }

  private static double value(String raw, double min, double max) {
    double n = Double.parseDouble(number(raw));
    if (n < min || n > max) throw new IllegalArgumentException();
    return n;
  }

  static int minMinutes(String key) {
    return SLEEP.equals(key) ? 150 : DELAY.equals(key) ? 60 : 0;
  }

  static int maxMinutes(String key) {
    return SLEEP.equals(key) ? 900 : DELAY.equals(key) ? 5760 : 1440;
  }

  static Map<String, Number> configuration(String key, boolean timed, String temp, String time) {
    Map<String, Number> fields = new LinkedHashMap<>();
    if (!SLEEP.equals(key)) {
      if ("setTCorrection".equals(key)) fields.put("temp", value(temp, -5, 5));
      else {
        double n = value(temp, 10, 30);
        if (n != Math.rint(n)) throw new IllegalArgumentException();
        fields.put("temp", (int) n);
      }
    }
    if (timed || SLEEP.equals(key) || DELAY.equals(key)) {
      // The official pickers use coarse steps. Preserve valid integer minutes
      // reported between picker stops instead of rounding a device's setting.
      double n = value(time, minMinutes(key), maxMinutes(key));
      if (n != Math.rint(n)) throw new IllegalArgumentException();
      fields.put("time", (int) n);
    }
    return fields;
  }

  static boolean knownMode(String mode) {
    switch (mode) {
      case "off":
      case "heating":
      case "eco":
      case "sleep":
      case "comfort":
      case "program":
      case "delay start":
        return true;
      default:
        return false;
    }
  }

  static String nextMode(String mode) {
    if (!knownMode(mode)) throw new IllegalArgumentException();
    return "delay start".equals(mode) ? "heating" : "delay start";
  }
}
