package org.childhood.arcade;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import org.json.JSONArray;

/** Core-specific, bounded code grammar. A .cht direct-memory program is not a core code. */
final class CheatCodes {
    static List<String> validate(String system, JSONArray values) throws Exception {
        if(values==null||values.length()>64)throw new IOException("本次最多开启64条金手指代码，请减少选项");
        String pattern;
        if("nes".equals(system))pattern="(?:[APZLGITYEOXUKSVN]{6}|[APZLGITYEOXUKSVN]{8}|[A-F0-9]{4}(?:\\?[A-F0-9]{2})?:[A-F0-9]{2})";
        else if("gba".equals(system))pattern="[A-F0-9]{8} [A-F0-9]{4}(?:[A-F0-9]{4})?";
        else if("md".equals(system))pattern="(?:[A-F0-9]{6}:[A-F0-9]{4}|[A-Z0-9]{4}-[A-Z0-9]{4})";
        else if("sfc".equals(system))pattern="(?:[A-F0-9]{8}|[A-F0-9]{4}-[A-F0-9]{4})";
        else throw new IOException("当前街机内核暂不支持金手指");
        List<String> result=new ArrayList<String>();
        for(int i=0;i<values.length();i++){
            Object value=values.get(i);
            if(!(value instanceof String)||!((String)value).matches(pattern))throw new IOException("金手指格式与当前平台不匹配");
            result.add((String)value);
        }
        return result;
    }
}
