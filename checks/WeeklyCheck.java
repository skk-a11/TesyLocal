package bg.tesylocal;

import java.nio.file.*;
import java.util.*;

public class WeeklyCheck {
    static int count;
    static void check(boolean ok) {
        if (!ok) throw new AssertionError("Failed check "+(count+1));
        count++;
    }
    static void invalid(int day,String start) {
        try {Weekly.slot(day,start);} catch(IllegalArgumentException e){check(true);return;}
        throw new AssertionError("Unexpected valid slot");
    }
    static Map<String,Object> row(int day,String a,String b,int t) {
        return Map.of("day",day,"from",a,"to",b,"temp",t);
    }
    static String inspect(Object v) {
        return Weekly.describe(Map.of("setProgram",Map.of("payload",v)));
    }
    public static void main(String[] args) throws Exception {
        Set<Integer> ids=new HashSet<>();
        for(int d=0;d<7;d++) for(int h=0;h<24;h++) for(int m:new int[]{0,30}) {
            int id=Weekly.slot(d,String.format(Locale.ROOT,"%02d:%02d",h,m));
            check(id>=1 && id<=336 && ids.add(id));
        }
        check(ids.size()==336);
        check(Weekly.slot(0,"00:00")==1);
        check(Weekly.slot(0,"06:30")==14);
        check(Weekly.slot(1,"00:00")==49);
        check(Weekly.slot(6,"23:30")==336);
        invalid(-1,"00:00");invalid(7,"00:00");invalid(0,"24:00");invalid(0,"03:15");
        invalid(0,"3:00");invalid(0,"23:60");
        var a=row(0,"06:30","08:00",21);
        var b=row(0,"08:00","09:00",20);
        var c=row(6,"23:30","24:00",19);
        check(inspect(a).contains("single interval"));
        check(inspect(a).contains("ID calculated only"));
        check(inspect(Map.of("program",Map.of("14",a,"336",c))).contains("Sun 23:30–24:00"));
        check(inspect(List.of(a,b)).contains("Readable time ranges = 2"));
        check(!inspect(List.of(a,b)).contains("[overlap"));
        check(inspect(List.of(a,a)).contains("[overlap"));
        check(inspect(List.of(a,row(0,"06:00","10:00",22))).contains("[overlap"));
        check(inspect(List.of(a,row(0,"07:30","10:00",22))).contains("[overlap"));
        check(!inspect(List.of(a,row(1,"06:30","08:00",22))).contains("[overlap"));
        check(inspect(Map.of("13",a)).contains("map key mismatch"));
        var bad=new HashMap<String,Object>(a);bad.put("program_number","15");
        check(inspect(bad).contains("program_number mismatch"));
        bad.put("program_number","14");check(!inspect(bad).contains("mismatch"));
        check(inspect(row(0,"00:00","23:59",20)).contains("23:59"));
        check(inspect(row(0,"23:30","01:00",20)).contains("Unparsed entries = 1"));
        check(inspect(row(0,"07:00","07:00",20)).contains("Unparsed entries = 1"));
        check(inspect(row(0,"07:00","08:15",31)).contains("outside app picker"));
        check(inspect(row(0,"07:00","08:15",21)).contains("unusual end"));
        check(inspect(Map.of()).contains("Empty setProgram payload"));
        check(inspect(Map.of("program",List.of())).contains("count 0"));
        check(Weekly.describe(Map.of()).contains("setProgram absent"));
        check(Weekly.describe(Map.of("program",List.of(a))).contains("expected #14"));
        check(Weekly.describe(Map.of("setProgram",Map.of("code",500,"payload",a))).contains("rejected"));
        check(!Weekly.describe(Map.of("setProgram",Map.of("code",500,"payload",a))).contains("expected #14"));
        String mode=Weekly.describe(Map.of("setMode",Map.of("payload",Map.of("name","program")),
            "setProgramStatus",Map.of("payload",Map.of("status","off"))));
        check(mode.contains("Mode = program") && mode.contains("Program status = off"));
        check(mode.contains("Week completeness unknown"));
        check(!inspect(Map.of("PRIVATE",a)).contains("PRIVATE"));
        check(!Weekly.describe(Map.of("token","PRIVATE","programStatus","PRIVATE")).contains("PRIVATE"));
        System.out.println(count+" weekly checks passed");
        if(args.length==1) {
            Set<Integer> seen=new HashSet<>();
            for(String line:Files.readAllLines(Paths.get(args[0]))) {
                String[] f=line.split(" ");
                int id=Weekly.slot(Integer.parseInt(f[1]),f[2]);
                check(id==Integer.parseInt(f[0]) && seen.add(id));
            }
            check(seen.size()==336);
            System.out.println("All 336 external lookup entries match");
        }
    }
}
