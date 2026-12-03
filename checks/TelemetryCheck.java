package bg.tesylocal;
import java.util.Map;
public class TelemetryCheck {
    static int count;
    static String read(Map<?,?> root) {
        return Telemetry.describe(root,(v,k)->v instanceof Map ? ((Map<?,?>)v).get(k) : null);
    }
    static String sample(Map<?,?> data) {
        return read(Map.of("setTempStatistic",Map.of("payload",data)));
    }
    static void check(boolean ok) {
        if (!ok) throw new AssertionError("Failed check "+(count+1));
        count++;
    }
    public static void main(String[] args) {
        String full=sample(Map.of("currentTemp",19.5,"heating","on","target",22,"timeRemaining",18));
        check(full.contains("19.5   heating = on"));
        check(full.contains("target = 22   timeRemaining = 18"));
        check(sample(Map.of("currentTemp",0,"heating","off")).contains("= 0   heating = off"));
        check(sample(Map.of("currentTemp","-1.5")).contains("-1.5   heating = ?"));
        check(sample(Map.of("heating","on")).contains("= ?   heating = on"));
        check(sample(Map.of("heating",false)).contains("heating = ?"));
        check(sample(Map.of("heating","heating")).contains("heating = ?"));
        check(sample(Map.of("currentTemp",Double.NaN)).contains("(°C) = ?"));
        check(sample(Map.of("currentTemp",999,"heating","off")).contains("999   heating = off")); // raw report, no plausibility claim
        check(read(Map.of("setMode","heating","onOff","on","setTemp",25)).endsWith("absent"));
        check(read(Map.of()).endsWith("absent"));
        check(read(Map.of("setTempStatistic",Map.of("code",500,"payload",Map.of("heating","on")))).endsWith("rejected code"));
        check(read(Map.of("setTempStatistic",Map.of("code",200))).endsWith("missing payload"));
        check(read(Map.of("setTempStatistic",Map.of("code",200,"payload",Map.of("heating","on")))).contains("heating = on"));
        check(read(Map.of("current_temp",20)).contains("unverified"));
        check(!read(Map.of("token","private","mac","private","ip","private")).contains("private"));
        check(!sample(Map.of("currentTemp","private","heating","private")).contains("private"));
        check(sample(Map.of()).contains("= ?   heating = ?"));
        System.out.println(count+" parser checks passed");
    }
}
