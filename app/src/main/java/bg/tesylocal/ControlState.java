package bg.tesylocal;

import java.util.*;
import java.util.function.BiFunction;

/** One instance per selected device. Missing fields never acknowledge a requested change. */
final class ControlState {
  static final long POLL_MS = 60_000, EXPIRE_MS = 90_000;
  long received = -1;
  final Map<String, Map<String, Object>> expected = new LinkedHashMap<>();

  boolean fresh(long now) {
    return received >= 0 && now >= received && now - received < EXPIRE_MS;
  }

  void failed() {
    received = -1;
  }

  void expect(String key, Map<String, Object> fields) {
    expected.computeIfAbsent(key, ignored -> new LinkedHashMap<>()).putAll(fields);
  }

  static boolean equal(Object wanted, Object got) {
    if (wanted instanceof Number && (got instanceof Number || got instanceof String)) {
      try {
        double n = Double.parseDouble(got.toString());
        return Double.isFinite(n) && Math.abs(((Number) wanted).doubleValue() - n) < 0.00001;
      } catch (NumberFormatException bad) {
        return false;
      }
    }
    return wanted != null && wanted.equals(got);
  }

  void observe(long now, BiFunction<String, String, Object> lookup) {
    received = now;
    expected
        .entrySet()
        .removeIf(
            e -> {
              for (Map.Entry<String, Object> f : e.getValue().entrySet())
                if (!equal(f.getValue(), lookup.apply(e.getKey(), f.getKey()))) return false;
              return true;
            });
  }

  static boolean canPoll(boolean foreground, boolean busy, boolean draft, boolean selected) {
    return foreground && !busy && !draft && selected;
  }
}
