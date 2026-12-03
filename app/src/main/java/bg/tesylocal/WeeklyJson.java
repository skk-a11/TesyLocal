package bg.tesylocal;

import java.util.*;
import org.json.*;

/** Convert only schedule-related branches. The report never prints arbitrary keys or raw JSON. */
final class WeeklyJson {
    static String inspect(JSONObject p) {
        Map<String,Object> root=new HashMap<>();
        for(String name:new String[]{"setMode","setProgramStatus","programStatus","setProgram","program"})
            if(p.has(name)) root.put(name,convert(p.opt(name),0));
        return Weekly.describe(root);
    }
    private static Object convert(Object v,int depth) {
        if(depth>6 || v==JSONObject.NULL) return null;
        if(v instanceof JSONObject) {
            JSONObject obj=(JSONObject)v;
            Map<String,Object> map=new LinkedHashMap<>();
            Iterator<String> keys=obj.keys();
            while(keys.hasNext()) {
                String k=keys.next();
                map.put(k,convert(obj.opt(k),depth+1));
            }
            return map;
        }
        if(v instanceof JSONArray) {
            JSONArray arr=(JSONArray)v;
            List<Object> list=new ArrayList<>();
            for(int i=0;i<arr.length();i++) list.add(convert(arr.opt(i),depth+1));
            return list;
        }
        return v;
    }
}
