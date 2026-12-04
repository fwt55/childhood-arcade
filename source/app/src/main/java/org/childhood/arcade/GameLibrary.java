package org.childhood.arcade;

import android.util.AtomicFile;
import org.json.*;
import java.io.*;
import java.util.*;

/** File ownership, shared-dependency accounting and restart-safe removal. Saves are untouched. */
final class GameLibrary {
 private final File home,store,trash,journal,metadata;
 private final HallResources resources;
 GameLibrary(File home,HallResources resources)throws Exception {
  this.home=home;this.resources=resources;store=new File(home,"store");store.mkdirs();
  trash=new File(home,"library-trash");journal=new File(home,"library-delete.json");metadata=new File(store,"library-meta.json");recover();
 }
 static String read(File file)throws Exception {try(InputStream in=new AtomicFile(file).openRead();ByteArrayOutputStream out=new ByteArrayOutputStream()){byte[] b=new byte[32768];int n;while((n=in.read(b))!=-1){if(out.size()+n>33554432)throw new IOException("游戏库记录过大");out.write(b,0,n);}return out.toString("UTF-8");}}
 static void write(File file,String text)throws Exception {AtomicFile a=new AtomicFile(file);FileOutputStream out=null;try{file.getParentFile().mkdirs();out=a.startWrite();out.write(text.getBytes("UTF-8"));out.getFD().sync();a.finishWrite(out);}catch(Exception e){if(out!=null)a.failWrite(out);throw e;}}
 private static void writeBytes(File file,byte[] bytes)throws Exception{AtomicFile atomic=new AtomicFile(file);FileOutputStream out=null;try{file.getParentFile().mkdirs();out=atomic.startWrite();out.write(bytes);out.getFD().sync();atomic.finishWrite(out);}catch(Exception e){if(out!=null)atomic.failWrite(out);throw e;}}
 private static void erase(File f)throws IOException{if(f.isDirectory()){File[] children=f.listFiles();if(children==null)throw new IOException("清理目录不可读");for(File c:children)erase(c);}if(f.exists()&&!f.delete())throw new IOException("无法删除游戏文件："+f.getName());}
 private File owned(String relative)throws Exception {for(String part:relative.split("/",-1))if(part.isEmpty()||part.equals(".")||part.equals(".."))throw new IOException("游戏文件路径无效");File f=new File(home,relative).getCanonicalFile();if(!f.getPath().startsWith(home.getCanonicalPath()+File.separator)||!relative.matches("(?:resource-generations/pack-[a-zA-Z0-9-]+/(?:[a-zA-Z0-9_./-]+)|(?:arcade|gba|md|sfc|roms)/[a-zA-Z0-9_./-]+|store/(?:rom|packed):[a-f0-9]{64}\\.json)"))throw new IOException("游戏文件位置无效");return f;}
 private String relative(File f)throws Exception {String p=f.getCanonicalPath(),r=home.getCanonicalPath()+File.separator;if(!p.startsWith(r))throw new IOException("文件不属于游戏库");return p.substring(r.length());}
 private JSONObject record(File file)throws Exception{return file.exists()||new File(file+".bak").exists()?new JSONObject(read(file)):new JSONObject();}
 synchronized JSONObject meta()throws Exception{return record(metadata);}
 synchronized JSONObject saveMeta(String hash,JSONObject patch)throws Exception {
  if(!hash.matches("[a-f0-9]{64}"))throw new IOException("游戏身份无效");
  boolean known=false;for(JSONObject game:allGames().values())if(game.getString("hash").equals(hash))known=true;
  if(!known)throw new IOException("此游戏已不在游戏库");
  JSONObject data=meta(),row=data.optJSONObject(hash);if(row==null)row=new JSONObject();
  for(String key:new String[]{"title","genre","players","art"})if(patch.has(key)){
   String value=patch.getString(key);int max=key.equals("art")?400000:key.equals("title")?100:40;
   if(value.length()>max||(key.equals("title")&&value.trim().isEmpty()))throw new IOException("游戏资料长度无效");
   if(key.equals("art")&&!value.matches("data:image/(?:png|jpeg|webp);base64,[a-zA-Z0-9+/=]+")&&!value.equals("art/imported.svg"))throw new IOException("请选择有效的游戏封面");
   if(key.equals("art")&&value.startsWith("data:image/")){
    String mime=value.substring(11,value.indexOf(';')),extension=mime.equals("jpeg")?"jpg":mime;byte[] bytes=android.util.Base64.decode(value.substring(value.indexOf(',')+1),android.util.Base64.DEFAULT);if(bytes.length>300000)throw new IOException("封面图片过大");String name=HallUpdates.digest(bytes)+"."+extension;File file=new File(home,"library-covers/"+name);if(!file.isFile())writeBytes(file,bytes);value="user-art/"+name;
   }
   row.put(key,value);
  }
  data.put(hash,row);String encoded=data.toString();if(encoded.getBytes("UTF-8").length>8388608)throw new IOException("游戏资料记录过大，请减少过长的资料");write(metadata,encoded);HashSet<String> covers=new HashSet<String>();Iterator<String> keys=data.keys();while(keys.hasNext()){JSONObject saved=data.optJSONObject(keys.next());if(saved!=null&&saved.optString("art").startsWith("user-art/"))covers.add(saved.getString("art").substring(9));}File[] files=new File(home,"library-covers").listFiles();if(files!=null)for(File file:files)if(file.getName().matches("[a-f0-9]{64}\\.(?:png|jpg|webp)")&&!covers.contains(file.getName()))file.delete();return row;
 }
 private LinkedHashMap<String,JSONObject> allGames()throws Exception {
  LinkedHashMap<String,JSONObject> result=new LinkedHashMap<String,JSONObject>();
  for(JSONArray list:new JSONArray[]{resources.baseCatalog(),resources.games()})for(int i=0;i<list.length();i++){
   JSONObject g=list.getJSONObject(i);result.put(g.getString("hash"),new JSONObject(g.toString()));
  }
  File custom=new File(store,"custom.json");if(custom.isFile()){JSONArray list=new JSONArray(read(custom));for(int i=0;i<list.length();i++){JSONObject g=list.getJSONObject(i);result.put(g.getString("hash"),g);}}
  JSONArray imported=resources.games();for(int i=0;i<imported.length();i++){JSONObject game=imported.getJSONObject(i);result.put(game.getString("hash"),new JSONObject(game.toString()));}
  return result;
 }
 private static final class View {
  final LinkedHashMap<String,JSONObject> games=new LinkedHashMap<String,JSONObject>();
  final HashMap<String,JSONObject> bundled=new HashMap<String,JSONObject>();
  final LinkedHashMap<String,File> files=new LinkedHashMap<String,File>();
  final HashMap<String,HashSet<String>> owners=new HashMap<String,HashSet<String>>();
  final HashMap<String,ArrayList<String>> perGame=new HashMap<String,ArrayList<String>>();
 }
 private void add(View v,String hash,File file)throws Exception {
  if(file==null||!file.isFile())return;String p=relative(file);owned(p);
  v.files.put(p,file);if(!v.owners.containsKey(p))v.owners.put(p,new HashSet<String>());v.owners.get(p).add(hash);
  if(!v.perGame.containsKey(hash))v.perGame.put(hash,new ArrayList<String>());
  if(!v.perGame.get(hash).contains(p))v.perGame.get(hash).add(p);
 }
 private void addBundle(View view,String hash,File main,JSONObject game)throws Exception{if(main==null||!main.isFile())return;add(view,hash,main);if(game.has("bios")&&!game.isNull("bios")&&!game.optString("bios").isEmpty())add(view,hash,new File(main.getParentFile(),game.getString("bios")));JSONArray deps=game.optJSONArray("dependencies");if(deps!=null)for(int i=0;i<deps.length();i++){String dep=deps.getString(i);if(!HallResources.safe(dep))throw new IOException("游戏依赖位置无效");add(view,hash,new File(main.getParentFile(),new File(dep).getName()));}}
 private View view()throws Exception {
  View v=new View();Map<String,File> resolved=resources.resolvedFiles();HashMap<String,ArrayList<JSONObject>> legacy=new HashMap<String,ArrayList<JSONObject>>();JSONArray base=resources.baseCatalog();for(int i=0;i<base.length();i++){JSONObject row=base.getJSONObject(i);String hash=row.getString("hash");if(!legacy.containsKey(hash))legacy.put(hash,new ArrayList<JSONObject>());legacy.get(hash).add(row);}
  JSONArray embedded=resources.bundledGames(),removed=resources.snapshotIndex().optJSONArray("removedBuiltins");HashSet<String> hidden=new HashSet<String>();if(removed!=null)for(int i=0;i<removed.length();i++)hidden.add(removed.getString(i));for(int i=0;i<embedded.length();i++){JSONObject game=embedded.getJSONObject(i);v.bundled.put(game.getString("hash"),game);}
  for(JSONObject g:allGames().values()){
   String hash=g.getString("hash");if(hidden.contains(hash))continue;File main=resolved.get(hash);
   if(main==null&&HallResources.safe(g.optString("path")))main=new File(home,g.getString("path"));
   if((main==null||!main.isFile())&&legacy.containsKey(hash))for(JSONObject row:legacy.get(hash)){File candidate=new File(home,row.getString("path"));if(candidate.isFile()){main=candidate;break;}}
   if(main==null||!main.isFile()){
    main=new File(store,"rom:"+hash+".json");if(!main.isFile())main=new File(store,"packed:"+hash+".json");
   }
   if(!main.isFile()){if(v.bundled.containsKey(hash)){JSONObject original=v.bundled.get(hash);g.put("path",original.getString("path")).put("system","nes").put("embedded",true);g.remove("imported");g.remove("custom");g.remove("resourcePackOnly");v.games.put(hash,g);v.perGame.put(hash,new ArrayList<String>());}continue;}if(!g.has("bytes")||g.optLong("bytes")==0)g.put("bytes",main.length());
   if(!relative(main).startsWith("store/")){g.put("imported",true);g.remove("custom");}v.games.put(hash,g);addBundle(v,hash,main,g);if(HallResources.safe(g.optString("path")))addBundle(v,hash,new File(home,g.getString("path")),g);if(legacy.containsKey(hash))for(JSONObject row:legacy.get(hash))if(HallResources.safe(row.optString("path")))addBundle(v,hash,new File(home,row.getString("path")),row);add(v,hash,new File(store,"rom:"+hash+".json"));add(v,hash,new File(store,"packed:"+hash+".json"));if(g.optString("artHash").matches("[a-f0-9]{64}"))add(v,hash,resolved.get(g.getString("artHash")));
   if(g.has("bios")&&!g.isNull("bios")&&!g.optString("bios").isEmpty())add(v,hash,new File(main.getParentFile(),g.getString("bios")));
   JSONArray deps=g.optJSONArray("dependencies");if(deps!=null)for(int i=0;i<deps.length();i++){
    String dep=deps.getString(i);if(!HallResources.safe(dep))throw new IOException("游戏依赖位置无效");
    add(v,hash,new File(main.getParentFile(),new File(dep).getName()));
   }
  }return v;
 }
 synchronized JSONObject snapshot()throws Exception {synchronized(resources){
  View v=view();JSONArray games=new JSONArray();JSONObject overrides=meta();long total=0,shared=0;
  for(Map.Entry<String,File> f:v.files.entrySet()){total+=f.getValue().length();if(v.owners.get(f.getKey()).size()>1)shared+=f.getValue().length();}
  for(Map.Entry<String,JSONObject> entry:v.games.entrySet()){
   String hash=entry.getKey();JSONObject game=new JSONObject(entry.getValue().toString()),patch=overrides.optJSONObject(hash);
   if((patch==null||!patch.has("art"))&&game.optString("artHash").matches("[a-f0-9]{64}")){String path=game.optString("art").toLowerCase(Locale.US),type=path.endsWith(".png")?"png":path.endsWith(".webp")?"webp":path.endsWith(".jpg")||path.endsWith(".jpeg")?"jpg":"";if(!type.isEmpty())game.put("art","packed-art/"+game.getString("artHash")+"."+type);}
   if(patch!=null)for(String key:new String[]{"title","genre","players","art"})if(patch.has(key))game.put(key,patch.get(key));
   long bytes=0,exclusive=0;for(String p:v.perGame.get(hash)){long n=v.files.get(p).length();bytes+=n;if(v.owners.get(p).size()==1)exclusive+=n;}
   games.put(game.put("installed",true).put("diskBytes",bytes).put("reclaimBytes",exclusive));
  }
  return new JSONObject().put("games",games).put("resourceBytes",total).put("sharedBytes",shared).put("availableBytes",home.getUsableSpace()).put("metadata",overrides);
 }}
 private HashSet<String> selection(JSONArray hashes,View v)throws Exception {
  if(hashes.length()<1||hashes.length()>5000)throw new IOException("请选择要删除的游戏");HashSet<String> ids=new HashSet<String>();
  for(int i=0;i<hashes.length();i++){String hash=hashes.getString(i);if(!hash.matches("[a-f0-9]{64}")||!v.games.containsKey(hash))throw new IOException("游戏库已变化，请刷新后重试");ids.add(hash);}return ids;
 }
 private ArrayList<String> removable(View v,Set<String> selected){ArrayList<String> paths=new ArrayList<String>();for(String p:v.files.keySet())if(selected.containsAll(v.owners.get(p)))paths.add(p);return paths;}
 synchronized JSONObject preview(JSONArray hashes)throws Exception {synchronized(resources){
  if(resources.busy())throw new IOException("请先完成或取消正在进行的导入");View v=view();Set<String> ids=selection(hashes,v);long bytes=0;for(String p:removable(v,ids))bytes+=v.files.get(p).length();
  int bundled=0;for(String hash:ids)if(v.bundled.containsKey(hash))bundled++;return new JSONObject().put("count",ids.size()).put("builtinCount",bundled).put("reclaimBytes",bytes).put("keepSaves",true);
 }}
 synchronized JSONObject delete(JSONArray hashes)throws Exception {synchronized(resources){
  if(resources.busy())throw new IOException("请先完成或取消正在进行的导入");recover();View v=view();Set<String> ids=selection(hashes,v);ArrayList<String> paths=removable(v,ids);JSONObject old=resources.snapshotIndex(),next=new JSONObject(old.toString());
  JSONArray remaining=new JSONArray();JSONArray rows=old.getJSONArray("games");for(int i=0;i<rows.length();i++)if(!ids.contains(rows.getJSONObject(i).getString("hash")))remaining.put(rows.get(i));next.put("games",remaining);
  LinkedHashSet<String> hidden=new LinkedHashSet<String>();JSONArray previous=old.optJSONArray("removedBuiltins");if(previous!=null)for(int h=0;h<previous.length();h++)hidden.add(previous.getString(h));for(String hash:ids)if(v.bundled.containsKey(hash))hidden.add(hash);JSONArray removedBuiltins=new JSONArray();for(String hash:hidden)removedBuiltins.put(hash);next.put("removedBuiltins",removedBuiltins);
  HashSet<String> removedPaths=new HashSet<String>(paths);
  for(String key:new String[]{"files","retained"}){JSONArray keep=new JSONArray(),files=old.optJSONArray(key);if(files!=null)for(int i=0;i<files.length();i++){JSONObject row=files.getJSONObject(i);File f=resources.fileRef(row);if(f==null||!removedPaths.contains(relative(f)))keep.put(row);}next.put(key,keep);}
  String txn=UUID.randomUUID().toString();next.put("deleteTransaction",txn);JSONArray moves=new JSONArray();int i=0;long bytes=0;
  for(String p:paths){File f=owned(p);moves.put(new JSONObject().put("path",p).put("target",String.valueOf(i++)).put("bytes",f.length()));bytes+=f.length();}
  JSONObject work=new JSONObject().put("id",txn).put("moves",moves);write(journal,work.toString());trash.mkdirs();boolean committed=false;
  try{
   for(i=0;i<moves.length();i++){JSONObject move=moves.getJSONObject(i);File from=owned(move.getString("path"));if(!from.renameTo(new File(trash,move.getString("target"))))throw new IOException("无法移除游戏，原资源将恢复");}
   resources.writeIndex(next);committed=true;
  }finally{if(!committed)recover();}
  // Finalization is idempotent. A failed erase stays journaled and is retried after restart.
  long pending=0;try{finishTrash();}catch(IOException e){for(File f:trash.listFiles()==null?new File[0]:trash.listFiles())pending+=f.length();}
  return new JSONObject().put("count",ids.size()).put("releasedBytes",Math.max(0,bytes-pending)).put("pendingBytes",pending).put("keepSaves",true);
 }}
 synchronized JSONObject restoreBuiltins()throws Exception{synchronized(resources){if(resources.busy())throw new IOException("请先完成当前导入");recover();JSONObject next=resources.snapshotIndex();next.remove("removedBuiltins");resources.writeIndex(next);return snapshot();}}
 private void finishTrash()throws IOException{if(trash.exists())erase(trash);if(journal.exists()&&!journal.delete())throw new IOException("清理记录未完成");new File(journal+".bak").delete();}
 synchronized void recover()throws Exception {if(!journal.exists()&&!new File(journal+".bak").exists())return;JSONObject work=record(journal);String committed=resources.snapshotIndex().optString("deleteTransaction");if(committed.equals(work.getString("id"))){finishTrash();return;}
  JSONArray moves=work.getJSONArray("moves");for(int i=moves.length()-1;i>=0;i--){JSONObject move=moves.getJSONObject(i);String target=move.getString("target");if(!target.matches("[0-9]+"))throw new IOException("恢复记录无效");File saved=new File(trash,target),original=owned(move.getString("path"));if(saved.exists()){if(original.exists())throw new IOException("恢复位置已被占用，请保留现场");original.getParentFile().mkdirs();if(!saved.renameTo(original))throw new IOException("游戏资源恢复未完成");}}
  finishTrash();
 }
}
