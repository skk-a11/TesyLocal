package bg.tesylocal;

import java.util.*;

/** Interpret one snapshot. Never merge samples or infer that a week is complete. */
final class Weekly {
    static final String[] DAYS = {"Mon","Tue","Wed","Thu","Fri","Sat","Sun"};
    static int integer(Object v) {
        String s = String.valueOf(v);
        return s.matches("[0-9]{1,3}") ? Integer.parseInt(s) : -1;
    }
    static int minutes(Object value) {
        String t = String.valueOf(value);
        if ("24:00".equals(t)) return 1440;
        if (!t.matches("([01][0-9]|2[0-3]):[0-5][0-9]")) return -1;
        return Integer.parseInt(t.substring(0,2))*60 + Integer.parseInt(t.substring(3));
    }
    static int slot(int day, String start) {
        int m = minutes(start);
        if (day < 0 || day > 6 || m < 0 || m >= 1440 || m % 30 != 0)
            throw new IllegalArgumentException("Invalid day or start");
        return 1 + day*48 + m/30;
    }
    static boolean overlap(int day, int start, int end, int otherDay, int a, int b) {
        return day == otherDay && start < b && a < end;
    }
    private static boolean hasRow(Map<?,?> m) {
        return m.containsKey("day") || m.containsKey("from") || m.containsKey("program_number");
    }
    private static String allowed(Object v, String... values) {
        for (String s:values) if (s.equals(v)) return s;
        return v == null ? "absent" : "unrecognised";
    }
    private final StringBuilder out = new StringBuilder();
    private final List<Row> rows = new ArrayList<>();
    private int invalid;
    private static final class Row {
        int day,start,end,id;
        String text;
    }
    private Map<?,?> command(Map<?,?> p,String name) {
        if (!p.containsKey(name)) return Collections.emptyMap();
        Object node=p.get(name);
        if (node instanceof Map) {
            Map<?,?> m=(Map<?,?>)node;
            if (m.containsKey("code") && integer(m.get("code"))!=200) {
                out.append(name).append(" rejected response code\n");
                return Collections.emptyMap();
            }
            if (m.get("payload") instanceof Map) return (Map<?,?>)m.get("payload");
            if ("setProgram".equals(name) && m.get("payload") instanceof List) {
                collection(m.get("payload"),name+".payload");
                return Collections.emptyMap();
            }
        }
        out.append(name).append(" missing or unfamiliar payload\n");
        return Collections.emptyMap();
    }
    private static String safeId(Object value) {
        int id=integer(value);
        return id<1 || id>336 ? "?" : Integer.toString(id);
    }
    private void row(Object value, Object key, String source) {
        if (!(value instanceof Map)) {invalid++;return;}
        Map<?,?> m=(Map<?,?>)value;
        int day=integer(m.get("day"));
        String from=String.valueOf(m.get("from")), to=String.valueOf(m.get("to"));
        int start=minutes(from), end=minutes(to);
        int id;
        try {id=slot(day,from);} catch (IllegalArgumentException ex) {invalid++;return;}
        if (end<=start) {invalid++;return;}
        String temp=String.valueOf(m.get("temp"));
        if (!temp.matches("-?[0-9]{1,3}([.][0-9]{1,3})?")) temp="?";
        String flags="";
        if (key!=null) flags+=" key="+safeId(key);
        if (m.containsKey("program_number")) flags+=" reported="+safeId(m.get("program_number"));
        if ("?".equals(temp)) flags+=" [missing/invalid temperature]";
        else {
            double n=Double.parseDouble(temp);
            if (n<10 || n>30 || n!=Math.rint(n)) flags+=" [outside app picker]";
        }
        if (end%30!=0 && end!=1439) flags+=" [unusual end]";
        if (key!=null && integer(key)!=id) flags+=" [map key mismatch]";
        if (m.containsKey("program_number") && integer(m.get("program_number"))!=id)
            flags+=" [program_number mismatch]";
        if (key==null && !m.containsKey("program_number")) flags+=" [ID calculated only]";
        Row r=new Row();
        r.day=day;r.start=start;r.end=end;r.id=id;
        r.text=DAYS[day]+" "+from+"–"+to+"  "+temp+" °C  expected #"+id+"  "+source+flags;
        rows.add(r);
    }
    private void collection(Object v,String source) {
        if (v instanceof List) {
            List<?> list=(List<?>)v;
            out.append(source).append(" list, count ").append(list.size()).append('\n');
            for(Object item:list) row(item,null,source);
        } else if (v instanceof Map) {
            Map<?,?> map=(Map<?,?>)v;
            if (hasRow(map)) {
                out.append(source).append(" single interval candidate\n");
                row(map,null,source);
            } else {
                out.append(source).append(" map, count ").append(map.size()).append('\n');
                for(Map.Entry<?,?> e:map.entrySet()) row(e.getValue(),e.getKey(),source);
            }
        } else out.append(source).append(" null or unfamiliar format\n");
    }
    static String describe(Map<?,?> payload) { return new Weekly().inspect(payload); }
    private String inspect(Map<?,?> p) {
        Map<?,?> mode=command(p,"setMode"), status=command(p,"setProgramStatus");
        out.append("Mode = ").append(allowed(mode.get("name"),"program","heating","comfort","eco","sleep","off","delay start"))
            .append("\nProgram status = ").append(allowed(status.get("status"),"on","off")).append('\n');
        if (p.containsKey("programStatus"))
            out.append("Direct programStatus = ").append(allowed(p.get("programStatus"),"on","off")).append('\n');
        Map<?,?> sp=command(p,"setProgram");
        if (!p.containsKey("setProgram")) out.append("setProgram absent\n");
        if (sp.containsKey("program")) collection(sp.get("program"),"setProgram.payload.program");
        if (hasRow(sp) || (!sp.isEmpty() && !sp.containsKey("program")))
            collection(sp,"setProgram.payload");
        if (p.containsKey("setProgram") && sp.isEmpty() && p.get("setProgram") instanceof Map) {
            Map<?,?> env=(Map<?,?>)p.get("setProgram");
            if ((!env.containsKey("code") || integer(env.get("code"))==200)
                    && Collections.emptyMap().equals(env.get("payload"))) out.append("Empty setProgram payload\n");
        }
        if (p.containsKey("program")) collection(p.get("program"),"program");
        rows.sort(Comparator.comparingInt(r -> r.id));
        for (int i=0;i<rows.size();i++) {
            Row r=rows.get(i);
            boolean conflict=false;
            for (int j=0;j<rows.size();j++) {
                Row b=rows.get(j);
                if (i!=j && overlap(r.day,r.start,r.end,b.day,b.start,b.end)) {conflict=true;break;}
            }
            out.append(r.text).append(conflict?" [overlap or repeated observation]":"").append('\n');
        }
        out.append("Readable time ranges = ").append(rows.size()).append("   Unparsed entries = ").append(invalid);
        return out.append("\nWeek completeness unknown. Missing data never proves an empty schedule.").toString();
    }
}
