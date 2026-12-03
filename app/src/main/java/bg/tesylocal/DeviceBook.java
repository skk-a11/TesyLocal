package bg.tesylocal;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Locale;
import java.util.TreeMap;

/** Small, UI-thread-owned address book. Addresses may change independently of identity. */
final class DeviceBook {
  static final class Entry {
    final String host, id, name, model;

    private Entry(String host, String id, String name, String model) {
      this.host = host;
      this.id = id;
      this.name = name == null || name.trim().isEmpty() ? "TESY" : name.trim();
      this.model = model;
    }

    boolean stable() {
      return !id.startsWith("ip:");
    }
  }

  private final TreeMap<String, Entry> hosts = new TreeMap<>();

  Entry get(String host) {
    return hosts.get(host);
  }

  Collection<Entry> entries() {
    return new ArrayList<>(hosts.values());
  }

  void forget(String host) {
    hosts.remove(host);
  }

  void rename(String host, String name) {
    Entry old = get(host);
    if (old != null) hosts.put(host, new Entry(host, old.id, name, old.model));
  }

  private static String text(String s) {
    return s == null ? "" : s.trim();
  }

  private static boolean placeholder(String value) {
    switch (value.toUpperCase(Locale.ROOT)) {
      case "":
      case "NULL":
      case "NONE":
      case "UNKNOWN":
      case "UNDEFINED":
      case "N/A":
      case "NA":
      case "DEFAULT":
      case "NOT AVAILABLE":
      case "NOT SET":
        return true;
      default:
        return value.matches("0+");
    }
  }

  /** Accept explicit device identifiers only. Never use the Wi-Fi access point's BSSID. */
  static String identity(String mac, String serial) {
    String addr = text(mac).toUpperCase(Locale.ROOT);
    if (addr.matches(
        "[0-9A-F]{12}|(?:[0-9A-F]{2}:){5}[0-9A-F]{2}|(?:[0-9A-F]{2}-){5}[0-9A-F]{2}")) {
      addr = addr.replace(":", "").replace("-", "");
      if (!addr.equals("000000000000")
          && !addr.equals("020000000000")
          && (Integer.parseInt(addr.substring(0, 2), 16) & 1) == 0) {
        return "mac:" + addr;
      }
    }
    String sn = text(serial).toUpperCase(Locale.ROOT);
    if (!placeholder(sn) && sn.matches("[A-Z0-9][A-Z0-9._-]{2,63}")) return "serial:" + sn;
    return "";
  }

  static String model(String raw) {
    String s = text(raw);
    return !placeholder(s) && s.matches("[\\p{L}0-9][\\p{L}0-9 ._()/+\\-]{0,63}") ? s : "";
  }

  private Entry byId(String id) {
    for (Entry e : hosts.values()) if (e.id.equals(id)) return e;
    return null;
  }

  /** Restore saved entries, including legacy host/name pairs with no identifier. */
  void restore(String host, String id, String name, String rawModel) {
    if (text(host).isEmpty()) return;
    String key = text(id);
    if (key.isEmpty()) key = "ip:" + host;
    // Keep an unfamiliar persisted identifier pinned rather than silently downgrading.
    if (byId(key) == null) hosts.put(host, new Entry(host, key, name, model(rawModel)));
  }

  /**
   * Accept a validated status observation. Null indicates a conflict requiring explicit user
   * action. Never transfer a pinned name just because a different heater took its IP.
   */
  Entry accept(String host, String id, String rawModel) {
    if (text(host).isEmpty()) return null;
    String key = text(id);
    if (key.isEmpty()) key = "ip:" + host;
    if (!(key.equals("ip:" + host) || key.startsWith("mac:") || key.startsWith("serial:")))
      return null;
    String model = model(rawModel);
    Entry occupant = get(host);
    if (occupant != null) {
      if (occupant.stable() && !occupant.id.equals(key)) return null;
      if (!occupant.stable()
          && !occupant.model.isEmpty()
          && !model.isEmpty()
          && !occupant.model.equalsIgnoreCase(model)) return null;
    }
    Entry prior = byId(key);
    if (prior == null) prior = occupant;
    if (prior != null && model.isEmpty()) model = prior.model;
    Entry next = new Entry(host, key, prior == null ? "TESY" : prior.name, model);
    if (prior != null) hosts.remove(prior.host);
    hosts.put(host, next);
    return next;
  }
}
