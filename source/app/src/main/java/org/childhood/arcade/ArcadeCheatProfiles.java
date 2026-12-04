package org.childhood.arcade;

import org.json.JSONArray;
import org.json.JSONObject;
import java.io.*;
import java.util.*;
import java.security.MessageDigest;
import android.app.Activity;

/** Native arcade choices remain tied to the core's actual driver and current session. */
final class ArcadeCheatProfiles {
    static boolean driver(String name){return name!=null&&name.matches("[a-z0-9_-]{1,60}");}
    static JSONObject load(Activity activity,String driver)throws Exception{
        if(!driver(driver))return null;
        try(InputStream in=activity.getAssets().open("cheats/arcade-native/"+driver+".json")){
            ByteArrayOutputStream out=new ByteArrayOutputStream();byte[] b=new byte[8192];int n;
            while((n=in.read(b))>0){out.write(b,0,n);if(out.size()>3*1024*1024)throw new IOException("街机金手指数据过大");}
            return validate(new JSONObject(new String(out.toByteArray(),"UTF-8")));
        }catch(FileNotFoundException e){return null;}
    }
    static JSONObject validate(JSONObject value)throws Exception{
        if(value.getInt("schema")!=1||!"arcade".equals(value.getString("system")))throw new IOException("街机金手指数据无效");
        JSONArray rows=value.getJSONArray("entries");if(rows.length()>4096)throw new IOException("金手指项目过多");
        Set<String> ids=new HashSet<String>();
        for(int i=0;i<rows.length();i++){
            JSONObject row=rows.getJSONObject(i);String id=row.getString("id");
            if(!id.matches("[a-z0-9-]{1,64}")||!ids.add(id))throw new IOException("金手指条目无效");
            JSONArray choices=row.getJSONArray("options");if(choices.length()<2||choices.length()>512)throw new IOException("金手指选项无效");
            for(int j=0;j<choices.length();j++){
                JSONObject option=choices.getJSONObject(j);if(option.getString("label").length()>240)throw new IOException("金手指选项名称过长");
                if(option.has("writes")){JSONArray writes=option.getJSONArray("writes");if(writes.length()>1024||j==0&&writes.length()!=0)throw new IOException("金手指写入数量无效");
                    for(int k=0;k<writes.length();k++){JSONArray w=writes.getJSONArray(k);if(w.length()!=3||w.getInt(0)<0||w.getInt(0)>7||w.getLong(1)<=0||w.getLong(1)>0xffffffffL||w.getInt(2)<0||w.getInt(2)>255)throw new IOException("金手指写入地址无效");}}
            }
        }
        return value;
    }
    static Map<String,Integer> selection(JSONObject profile,JSONArray commands)throws Exception{
        Map<String,JSONObject> rows=new HashMap<String,JSONObject>();JSONArray entries=profile.getJSONArray("entries");
        for(int i=0;i<entries.length();i++){JSONObject row=entries.getJSONObject(i);rows.put(row.getString("id"),row);}
        if(commands.length()>64)throw new IOException("所选金手指过多，请减少项目");
        Map<String,Integer> result=new LinkedHashMap<String,Integer>();
        for(int i=0;i<commands.length();i++){
            String text=commands.getString(i);if(!text.matches("A:[a-z0-9-]{1,64}:[0-9]{1,3}"))throw new IOException("街机金手指命令无效");
            String[] parts=text.split(":");JSONObject row=rows.get(parts[1]);int selected=Integer.parseInt(parts[2]);
            if(row==null||selected<0||selected>=row.getJSONArray("options").length()||result.put(parts[1],selected)!=null)throw new IOException("金手指选项与当前游戏不匹配");
        }
        return result;
    }
    static String writes(JSONObject profile,JSONArray commands)throws Exception{
        Map<String,Integer> selection=selection(profile,commands);StringBuilder out=new StringBuilder();int count=0;JSONArray rows=profile.getJSONArray("entries");
        for(int i=0;i<rows.length();i++){
            JSONObject row=rows.getJSONObject(i);Integer option=selection.get(row.getString("id"));if(option==null||option==0)continue;
            JSONArray writes=row.getJSONArray("options").getJSONObject(option).getJSONArray("writes");
            for(int j=0;j<writes.length();j++){
                if(++count>1024)throw new IOException("所选金手指写入过多，请减少项目");JSONArray w=writes.getJSONArray(j);
                if(out.length()>0)out.append('\n');out.append(Integer.toHexString(w.getInt(0))).append(':').append(Long.toHexString(w.getLong(1))).append(':').append(Integer.toHexString(w.getInt(2)));
            }
        }
        return out.toString();
    }
    static Map<String,String> coreChoices(JSONObject profile,JSONArray commands)throws Exception{
        Map<String,Integer> selection=selection(profile,commands);Map<String,String> result=new LinkedHashMap<String,String>();JSONArray rows=profile.getJSONArray("entries");
        for(int i=0;i<rows.length();i++){JSONObject row=rows.getJSONObject(i);Integer option=selection.get(row.getString("id"));result.put(row.getString("key"),row.getJSONArray("options").getJSONObject(option==null?0:option).getString("value"));}
        return result;
    }
    static JSONObject fromCoreOptions(Map<String,String> specs)throws Exception{
        JSONArray rows=new JSONArray();
        for(Map.Entry<String,String> item:specs.entrySet()){
            String key=item.getKey(),spec=item.getValue();if(!key.startsWith("fbneo-cheat-"))continue;int split=spec.indexOf(';');if(split<1)continue;
            String[] values=spec.substring(split+1).trim().split("\\|",-1);if(values.length<2||values.length>512)continue;
            JSONArray options=new JSONArray();for(int i=0;i<values.length;i++)options.put(new JSONObject().put("label",label(values[i].replaceFirst("^[0-9]+ - ",""))).put("value",values[i]));
            byte[] digest=MessageDigest.getInstance("SHA-256").digest(key.getBytes("UTF-8"));StringBuilder id=new StringBuilder();for(int i=0;i<8;i++)id.append(String.format(Locale.US,"%02x",digest[i]&255));
            String title=spec.substring(0,split).replaceFirst("^\\[Cheat\\]\\[[^]]*\\] *","");
            rows.put(new JSONObject().put("id",id.toString()).put("key",key).put("title",label(title)).put("original",title).put("options",options));
        }
        if(rows.length()==0)return null;
        return validate(new JSONObject().put("schema",1).put("system","arcade").put("adapter","fbneo-options").put("id","fbneo-current-driver").put("entries",rows));
    }
    static String label(String text){
        String[][] pairs={{"Disabled","关闭"},{"Enabled","开启"},{"Infinite Time","无限时间"},{"Infinite Lives","无限生命"},{"Infinite Energy","无限体力"},{"Infinite Health","无限体力"},{"Invincibility","无敌"},{"Infinite Ammo","无限弹药"},{"Select Character","选择角色"},{"Select Weapon","选择武器"},{"Select Starting Stage","选择起始关卡"}};
        for(String[] pair:pairs)if(text.startsWith(pair[0]))return (pair[1]+text.substring(pair[0].length())).replace("PL1","1P").replace("PL2","2P");return text;
    }
    static void prepareNativeFile(Activity activity,File system,String driver)throws Exception{
        if(!driver(driver))return;
        byte[] data;
        try(InputStream in=activity.getAssets().open("cheats/arcade-native/"+driver+".ini")){
            ByteArrayOutputStream out=new ByteArrayOutputStream();byte[] b=new byte[8192];int n;while((n=in.read(b))>0){out.write(b,0,n);if(out.size()>1024*1024)throw new IOException("街机金手指文件过大");}data=out.toByteArray();
        }catch(FileNotFoundException absent){return;}
        File folder=new File(system,"fbneo/cheats");if(!folder.isDirectory()&&!folder.mkdirs())throw new IOException("无法准备街机金手指目录");
        android.util.AtomicFile file=new android.util.AtomicFile(new File(folder,driver+".ini"));FileOutputStream output=null;
        try{output=file.startWrite();output.write(data);file.finishWrite(output);}catch(IOException e){file.failWrite(output);throw e;}
    }
}
