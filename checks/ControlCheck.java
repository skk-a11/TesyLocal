package bg.tesylocal;

import java.util.*;
import org.json.JSONObject;

public final class ControlCheck {
  static int n;

  static void check(boolean b) {
    if (!b) throw new AssertionError("Control check " + (n + 1));
    n++;
  }

  static Reading read(String extra) throws Exception {
    return new Reading(
        new JSONObject("{\"payload\":{\"onOff\":{\"payload\":{\"status\":\"on\"}}" + extra + "}}"));
  }

  public static void main(String[] args) throws Exception {
    ControlState s = new ControlState();
    check(!s.fresh(0));
    check(ControlState.POLL_MS == 60000);
    check(ControlState.canPoll(true, false, false, true));
    check(!ControlState.canPoll(false, false, false, true));
    check(!ControlState.canPoll(true, true, false, true));
    check(!ControlState.canPoll(true, false, true, true));
    check(!ControlState.canPoll(true, false, false, false));
    s.expect("setSleepTemp", Map.of("time", 360));
    s.expect("setDelayedStart", Map.of("time", 180, "temp", 21));
    s.expect("setMode", Map.of("name", "delay start"));
    Reading r =
        read(
            ",\"setSleepTemp\":{\"payload\":{\"time\":\"360\"}},\"setDelayedStart\":{\"payload\":{\"temp\":21}}");
    r.validate();
    s.observe(100, (k, f) -> Reading.value(r.payload, k).opt(f));
    check(s.fresh(100));
    check(s.fresh(90099));
    check(!s.fresh(90100));
    check(s.expected.size() == 2 && !s.expected.containsKey("setSleepTemp"));
    s.failed();
    check(!s.fresh(100));
    check(s.expected.size() == 2);
    JSONObject stored = new JSONObject(new JSONObject(s.expected).toString());
    check(stored.getJSONObject("setDelayedStart").getInt("temp") == 21);
    s.observe(200, (k, f) -> null);
    check(s.expected.size() == 2);
    s.observe(300, (k, f) -> k.equals("setMode") ? "delay start" : null);
    check(s.expected.size() == 1 && s.expected.containsKey("setDelayedStart"));
    s.observe(400, (k, f) -> f.equals("temp") ? 20 : 180);
    check(s.expected.size() == 1);
    s.observe(500, (k, f) -> f.equals("temp") ? 21 : 180);
    check(s.expected.isEmpty());
    s.expect("setTemp", Map.of("temp", 20));
    s.expect("setTemp", Map.of("temp", 21));
    s.observe(600, (k, f) -> 20);
    check(!s.expected.isEmpty());
    s.observe(700, (k, f) -> 21);
    check(s.expected.isEmpty());
    check(!ControlState.equal(0, null));
    check(!ControlState.equal(0, "NaN"));
    check(!ControlState.equal("off", false));
    check(r.confirms("setSleepTemp", new JSONObject("{\"time\":360}")));
    check(!r.confirms("setDelayedStart", new JSONObject("{\"temp\":21,\"time\":180}")));
    check(
        !read(",\"setTemp\":{\"code\":500,\"payload\":{\"temp\":21}}")
            .confirms("setTemp", new JSONObject("{\"temp\":21}")));
    try {
      new Reading(new JSONObject("{\"payload\":{}}")).validate();
      throw new AssertionError();
    } catch (java.io.IOException ok) {
      n++;
    }
    Reading m =
        new Reading(
            new JSONObject(
                "{\"mac\":\"unknown\",\"model\":\"unknown\",\"payload\":{\"macAddr\":\"10:22:33:44:55:66\",\"modelName\":\"CN06AS\"}}"));
    check(m.id.equals("mac:102233445566"));
    check(m.model.equals("CN06AS"));
    check(read(",\"serial\":12345").id.equals("serial:12345"));
    check(read(",\"wifiinfo\":{\"BSSID\":\"10:22:33:44:55:66\"}").id.isEmpty());
    try {
      read(",\"mac\":\"102233445566\",\"macAddr\":\"102233445567\"");
      throw new AssertionError();
    } catch (java.io.IOException ok) {
      n++;
    }
    JSONObject original =
        read(",\"setMode\":{\"payload\":{\"name\":\"heating\"}},\"setDelayedStart\":{\"payload\":{\"time\":120,\"temp\":22}}")
            .payload;
    JSONObject changed = new JSONObject(original.toString());
    JSONObject activate = new JSONObject().put("name", "delay start");
    check(Reading.unchanged(original, changed, "setMode", activate));
    Reading.value(changed, "setDelayedStart").put("time", 180);
    check(!Reading.unchanged(original, changed, "setMode", activate));
    check(
        !Reading.unchanged(
            original,
            changed,
            "setDelayedStart",
            new JSONObject().put("time", 240).put("temp", 20)));
    check(Reading.unchanged(original, changed, "onOff", new JSONObject().put("status", "off")));
    check(!Reading.unchanged(original, changed, "setSleepTemp", new JSONObject().put("time", 360)));
    System.out.println(n + " control checks passed");
  }
}
