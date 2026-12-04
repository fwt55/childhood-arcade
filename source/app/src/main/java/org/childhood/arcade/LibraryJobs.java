package org.childhood.arcade;

import org.json.*;
import java.util.*;
import java.util.concurrent.*;

/** One mutation at a time; JS only polls small, nonblocking status records. */
final class LibraryJobs {
 private final MainActivity activity;private final HallResources resources;private final UsbPackageBrowser browser;
 private final ExecutorService worker=Executors.newSingleThreadExecutor();
 private volatile String state="{\"phase\":\"idle\"}",ticket="";
 private volatile boolean busy,cancelled;
 private GameLibrary library;
 LibraryJobs(MainActivity a,HallResources r,UsbPackageBrowser b){activity=a;resources=r;browser=b;}
 synchronized String begin(final String operation,final String payload)throws Exception {
  if(busy)throw new IllegalStateException("请等待当前操作完成");
  if(!Arrays.asList("snapshot","preview-delete","delete","metadata","import","restore-builtins").contains(operation))throw new IllegalArgumentException("未知的游戏库操作");
  final JSONObject data=new JSONObject(payload);
  busy=true;cancelled=false;ticket=UUID.randomUUID().toString();state="{\"phase\":\"running\",\"label\":\"正在读取游戏库…\"}";
  worker.execute(new Runnable(){public void run(){try{
   if(library==null)library=new GameLibrary(activity.getFilesDir(),resources);
   JSONObject result;
   if(operation.equals("import")){
    final ArrayList<LooseGameImporter.Source> sources=browser.gameSources(data.getJSONArray("tokens"));
    final JSONArray rows=new JSONArray();HashSet<String> before=new HashSet<String>();JSONArray previousGames=library.snapshot().getJSONArray("games");for(int gi=0;gi<previousGames.length();gi++)before.add(previousGames.getJSONObject(gi).getString("hash"));
    for(int i=0;i<sources.size()&&!cancelled;i++){
     final int position=i+1;
     try{new GameArchiveImporter(activity,resources,new LooseGameImporter.Stop(){public boolean cancelled(){return cancelled;}},new LooseGameImporter.Progress(){public void stage(String label){try{JSONArray tail=new JSONArray();for(int j=Math.max(0,rows.length()-20);j<rows.length();j++)tail.put(rows.get(j));state=new JSONObject().put("phase","running").put("label",position+" / "+sources.size()+" · "+label).put("processed",rows.length()).put("rows",tail).toString();}catch(Exception ignored){}}},new GameArchiveImporter.Listener(){public void row(JSONObject row){rows.put(row);}}).importSource(sources.get(i));}
     catch(Exception e){rows.put(new JSONObject().put("name",sources.get(i).name).put("phase",cancelled?"cancelled":"failed").put("error",message(e)));}
    }
    JSONObject snapshot=library.snapshot();JSONArray after=snapshot.getJSONArray("games");int added=0,success=0,failed=0;for(int gi=0;gi<after.length();gi++)if(!before.contains(after.getJSONObject(gi).getString("hash")))added++;for(int ri=0;ri<rows.length();ri++){JSONObject row=rows.getJSONObject(ri);String phase=row.optString("phase");if(phase.equals("done")||phase.equals("duplicate"))success+=row.optInt("games",1);if(phase.equals("failed"))failed++;}result=new JSONObject().put("rows",rows).put("summary",new JSONObject().put("added",added).put("duplicates",Math.max(0,success-added)).put("failed",failed)).put("cancelled",cancelled).put("library",snapshot);
   }else if(operation.equals("snapshot"))result=library.snapshot();
   else if(operation.equals("restore-builtins"))result=library.restoreBuiltins();
   else if(operation.equals("preview-delete"))result=library.preview(data.getJSONArray("hashes"));
   else if(operation.equals("delete"))result=library.delete(data.getJSONArray("hashes")).put("library",library.snapshot());
   else result=library.saveMeta(data.getString("hash"),data.getJSONObject("patch")).put("library",library.snapshot());
   state=new JSONObject().put("phase","done").put("result",result).toString();
  }catch(Exception e){try{state=new JSONObject().put("phase","failed").put("error",message(e)).toString();}catch(Exception ignored){state="{\"phase\":\"failed\",\"error\":\"游戏库操作失败\"}";}}finally{busy=false;}}});
  return new JSONObject().put("ticket",ticket).toString();
 }
 String status(String id){if(ticket.equals(id)&&busy)try{JSONObject status=new JSONObject(state),pack=new JSONObject(resources.status());if(status.optString("phase").equals("running")&&Arrays.asList("importing","committing").contains(pack.optString("phase")))return status.put("label",status.optString("label")+" · "+pack.optString("label")).put("percent",pack.optInt("percent")).toString();}catch(Exception ignored){}return ticket.equals(id)?state:"{\"phase\":\"failed\",\"error\":\"操作记录已变化，请刷新\"}";}
 void cancel(String id){if(ticket.equals(id))cancelled=true;}
 void close(){cancelled=true;worker.shutdown();}
 private static String message(Exception e){return e.getMessage()==null?"文件操作失败，请检查存储和权限":e.getMessage();}
}
