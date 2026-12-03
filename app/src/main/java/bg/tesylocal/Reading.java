package bg.tesylocal;

import java.io.IOException;
import org.json.JSONObject;

/** Use explicit appliance metadata only. Never treat a router BSSID as heater identity. */
final class Reading {
  final JSONObject payload;
  final String id, model;

  private static String identifier(JSONObject a, JSONObject b, boolean mac, String... keys)
      throws IOException {
    String found = "";
    for (JSONObject source : new JSONObject[] {a, b})
      for (String k : keys) {
        Object raw = source.opt(k);
        if (!(raw instanceof String) && !(raw instanceof Long) && !(raw instanceof Integer))
          continue;
        String v = raw.toString();
        String id = mac ? DeviceBook.identity(v, "") : DeviceBook.identity("", v);
        if (id.isEmpty()) continue;
        if (!found.isEmpty() && !id.equals(found)) throw new IOException("Conflicting device IDs");
        found = id;
      }
    return found;
  }

  private static String modelName(JSONObject a, JSONObject b) {
    for (String k : new String[] {"model", "modelName", "model_type"})
      for (JSONObject source : new JSONObject[] {a, b}) {
        Object raw = source.opt(k);
        if (raw instanceof String) {
          String m = DeviceBook.model((String) raw);
          if (!m.isEmpty()) return m;
        }
      }
    return "";
  }

  Reading(JSONObject envelope) throws Exception {
    payload = envelope.getJSONObject("payload");
    String mac = identifier(envelope, payload, true, "mac", "macAddr", "macAddress", "mac_address");
    id =
        mac.isEmpty()
            ? identifier(envelope, payload, false, "serial", "serialNumber", "serial_number")
            : mac;
    model = modelName(envelope, payload);
  }

  static JSONObject value(JSONObject p, String key) {
    JSONObject node = p == null ? null : p.optJSONObject(key);
    if (node == null || (node.has("code") && node.optInt("code", -1) != 200))
      return new JSONObject();
    JSONObject fields = node.optJSONObject("payload");
    return fields == null ? new JSONObject() : fields;
  }

  static boolean unchanged(JSONObject old, JSONObject fresh, String key, JSONObject body) {
    java.util.Iterator<String> it = body.keys();
    while (it.hasNext()) {
      String field = it.next();
      Object was = value(old, key).opt(field), actual = value(fresh, key).opt(field);
      if (was == null || !ControlState.equal(was, actual)) return false;
    }
    String mode = value(old, "setMode").optString("name");
    if (key.equals("setMode")
        && !value(old, "onOff")
            .optString("status")
            .equals(value(fresh, "onOff").optString("status"))) return false;
    if ((key.equals("setTemp") || key.equals("setDelayedStart"))
        && !mode.equals(value(fresh, "setMode").optString("name"))) return false;
    if (key.equals("setMode") && "delay start".equals(body.optString("name"))) {
      for (String f : new String[] {"time", "temp"})
        if (!ControlState.equal(
            value(old, "setDelayedStart").opt(f), value(fresh, "setDelayedStart").opt(f)))
          return false;
    }
    return true;
  }

  void validate() throws IOException {
    String power = value(payload, "onOff").optString("status");
    if (!"on".equals(power) && !"off".equals(power)) throw new IOException("Missing power state");
  }

  boolean confirms(String key, JSONObject expected) {
    JSONObject actual = value(payload, key);
    java.util.Iterator<String> fields = expected.keys();
    while (fields.hasNext()) {
      String field = fields.next();
      if (!ControlState.equal(expected.opt(field), actual.opt(field))) return false;
    }
    return true;
  }
}
