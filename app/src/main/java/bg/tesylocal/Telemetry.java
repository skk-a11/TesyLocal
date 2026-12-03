package bg.tesylocal;

import java.util.function.BiFunction;

/** Reads only known fields. No inference from power, operating mode or setpoint. */
final class Telemetry {
    private static String number(Object value) {
        if (!(value instanceof Number || value instanceof String)) return "?";
        String s = value.toString().trim();
        if (s.length() > 24 || !s.matches("-?[0-9]+([.][0-9]+)?")) return "?";
        return s;
    }

    private static String activity(Object v) {
        if ("on".equals(v) || "off".equals(v)) return v.toString();
        return "?";
    }

    // The caller supplies the validated getStatus payload and an object lookup.
    // Keep direct candidates separate so an unrelated field never fills a gap.
    static String describe(Object root, BiFunction<Object,String,Object> get) {
        Object block = get.apply(root, "setTempStatistic");
        String result;
        if (block == null) {
            result = "setTempStatistic absent";
        } else {
            Object code = get.apply(block, "code");
            Object data = get.apply(block, "payload");
            if (code != null && !"200".equals(number(code))) {
                result = "setTempStatistic rejected code";
            } else if (data == null) {
                result = "setTempStatistic missing payload";
            } else {
                result = "setTempStatistic.payload"
                    + "\ncurrentTemp (°C) = " + number(get.apply(data, "currentTemp"))
                    + "   heating = " + activity(get.apply(data, "heating"))
                    + "\ntarget = " + number(get.apply(data, "target"))
                    + "   timeRemaining = " + number(get.apply(data, "timeRemaining"));
            }
        }
        if (get.apply(root,"currentTemp") != null || get.apply(root,"current_temp") != null
                || get.apply(root,"heating") != null) {
            result += "\nDirect fields (unverified) currentTemp = " + number(get.apply(root,"currentTemp"))
                + "   current_temp = " + number(get.apply(root,"current_temp"))
                + "   heating = " + activity(get.apply(root,"heating"));
        }
        return result;
    }
}
