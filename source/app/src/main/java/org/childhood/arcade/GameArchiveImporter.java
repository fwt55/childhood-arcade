package org.childhood.arcade;

import android.content.Context;
import android.net.Uri;
import android.database.Cursor;
import android.provider.DocumentsContract;
import org.json.*;
import java.io.*;
import java.util.*;
import java.util.zip.*;

/** One entry point for loose ROMs, ordinary ZIP collections and manifest-bearing resource ZIPs. */
final class GameArchiveImporter {
 interface Listener {void row(JSONObject value)throws Exception;}
 private static final long MAX_EXPANDED=2147483647L,MAX_FILE=536870912L;
 private final Context context;private final HallResources resources;private final LooseGameImporter.Stop stop;private final LooseGameImporter.Progress progress;private final Listener listener;
 private final JSONArray rows=new JSONArray();private long expanded;private int processed;
 private static final class Limit extends IOException {Limit(String message){super(message);}}
 GameArchiveImporter(Context context,HallResources resources,LooseGameImporter.Stop stop,LooseGameImporter.Progress progress){this(context,resources,stop,progress,null);}
 GameArchiveImporter(Context context,HallResources resources,LooseGameImporter.Stop stop,LooseGameImporter.Progress progress,Listener listener){this.context=context;this.resources=resources;this.stop=stop;this.progress=progress;this.listener=listener;}
 private void emit(JSONObject row)throws Exception{rows.put(row);if(listener!=null)listener.row(row);}
 private void current()throws IOException{if(stop.cancelled())throw new InterruptedIOException("已停止后续导入");}
 static boolean safeEntry(String name){if(name==null||name.length()>4096||name.startsWith("/")||name.startsWith("\\")||name.matches("^[a-zA-Z]:.*"))return false;for(String p:name.replace('\\','/').split("/"))if(p.equals("..")||p.equals("."))return false;return true;}
 private File temporary(String suffix)throws IOException{return File.createTempFile("loose-game-",suffix,resources.cacheDirectory());}
 private void copy(InputStream input,File target,long expected,long crc)throws Exception{copy(input,target,expected,crc,MAX_FILE);}
 private void copy(InputStream input,File target,long expected,long crc,long maximum)throws Exception{
  CRC32 checksum=new CRC32();long count=0,last=0;try(InputStream in=input;FileOutputStream out=new FileOutputStream(target)){
   if(in==null)throw new IOException("文件无法读取，请检查U盘和授权");byte[] buffer=new byte[65536];int n;
   while((n=in.read(buffer))!=-1){current();count+=n;expanded+=n;if(count>maximum)throw new Limit("文件超过当前允许的导入体积");if(expanded>MAX_EXPANDED)throw new Limit("本次资源包展开体积超过2GB，请拆分后导入");if(resources.homeDirectory().getUsableSpace()<n+16777216L)throw new IOException("电视空间不足，已完成的游戏保留");out.write(buffer,0,n);checksum.update(buffer,0,n);long now=System.nanoTime();if(now-last>250000000L){progress.stage("读取与检查："+(count/1048576)+" MB"+(expected>0?" / "+expected/1048576+" MB":""));last=now;}}
   out.getFD().sync();
  }if(expected>=0&&count!=expected)throw new IOException("源文件大小不一致，可能已拔出U盘");if(crc>=0&&checksum.getValue()!=crc)throw new IOException("ZIP条目校验失败，请检查资源包");
 }
 private static String leaf(String path){String clean=path.replace('\\','/');return clean.substring(clean.lastIndexOf('/')+1);}
 private boolean manifest(ZipFile zip)throws Exception{
  ZipEntry e=zip.getEntry("manifest.json");if(e==null)e=zip.getEntry("game-pack/manifest.json");if(e==null||e.getSize()>2097152)return false;
  try(InputStream in=zip.getInputStream(e);ByteArrayOutputStream bytes=new ByteArrayOutputStream()){byte[] b=new byte[8192];int n;while((n=in.read(b))!=-1){if(bytes.size()+n>2097152)return false;bytes.write(b,0,n);}JSONObject m=new JSONObject(bytes.toString("UTF-8"));return m.optInt("schema")==1&&(m.optString("kind").equals("game-resources")||!m.has("kind")&&m.has("files"));}catch(JSONException invalid){return false;}
 }
 private boolean rawEntry(ZipFile zip,ZipEntry e)throws Exception{
  String name=e.getName().toLowerCase(Locale.US);if(name.matches(".+\\.(nes|gba|md|gen|sfc|smc)"))return true;if(!name.matches(".+\\.(bin|rom)"))return false;
  byte[] header=new byte[512];try(InputStream in=zip.getInputStream(e)){int position=0,n;while(position<header.length&&(n=in.read(header,position,header.length-position))>0)position+=n;}
  try{LooseGameImporter.platform(name,header,e.getSize());return true;}catch(IOException other){return false;}
 }
 private File extract(ZipFile zip,ZipEntry e,List<File> owned)throws Exception{if(!safeEntry(e.getName())||e.isDirectory())throw new IOException("ZIP内文件路径无效");if(e.getSize()>MAX_FILE)throw new Limit("ZIP内单个文件超过512MB");File file=temporary(".data");owned.add(file);copy(zip.getInputStream(e),file,e.getSize(),e.getCrc());return file;}
 private void process(File file,String name,LooseGameImporter.Neighbors neighbors,int depth)throws Exception{
  current();if(++processed>10000)throw new Limit("资源包中的游戏文件超过10000个，请拆分后导入");if(depth>6)throw new Limit("ZIP嵌套层数过深，请解开外层后导入");progress.stage("识别文件 "+processed+"："+name);
  if(!name.toLowerCase(Locale.US).endsWith(".zip")){emit(new LooseGameImporter(context,resources).installFile(file,name,neighbors,stop,progress));return;}
  try(final ZipFile zip=new ZipFile(file)){
   ArrayList<ZipEntry> candidates=new ArrayList<ZipEntry>();boolean payload=false,optical=false;Enumeration<? extends ZipEntry> iterator=zip.entries();int entries=0;
   while(iterator.hasMoreElements()){current();ZipEntry e=iterator.nextElement();if(++entries>30000)throw new Limit("ZIP文件条目过多，请拆分资源包");if(!safeEntry(e.getName()))throw new IOException("ZIP包含无效路径："+e.getName());if(e.isDirectory())continue;String lower=e.getName().toLowerCase(Locale.US);if(lower.endsWith(".zip")||rawEntry(zip,e))candidates.add(e);if(LooseGameImporter.romPart(e.getName()))payload=true;if(lower.matches(".+\\.(cue|chd|iso)"))optical=true;}
   if(manifest(zip)){
    progress.stage("检查资源包："+name);JSONObject review=new JSONObject(resources.prepareFileForCheck(file));if(review.has("error"))throw new IOException(review.getString("error"));if(stop.cancelled()){resources.cancel();current();}JSONObject result=new JSONObject(resources.commit());if(!result.optString("phase").equals("done"))throw new IOException(result.optString("error","资源包导入失败"));int games=result.optInt("added")+result.optInt("duplicates");emit(new JSONObject().put("name",name).put("phase",result.optLong("writtenFiles")>0?"done":"duplicate").put("games",games).put("added",result.optInt("added")).put("repaired",result.optInt("repaired")));return;
   }
   if(candidates.isEmpty()){
    if(optical)throw new IOException("当前模拟核心不支持此ZIP内的光盘镜像格式");if(!payload)throw new IOException("ZIP内没有当前支持的游戏文件");if(leaf(name).equalsIgnoreCase("neogeo.zip")||leaf(name).equalsIgnoreCase("pgm.zip")){emit(new JSONObject().put("name",name).put("phase","dependency").put("label","依赖文件会随同目录的游戏处理"));return;}emit(new LooseGameImporter(context,resources).installFile(file,name,neighbors,stop,progress));return;
   }
   for(final ZipEntry entry:candidates){if(stop.cancelled())break;final ArrayList<File> owned=new ArrayList<File>();final String path=entry.getName().replace('\\','/'),prefix=path.contains("/")?path.substring(0,path.lastIndexOf('/')+1):"";
    try{File child=extract(zip,entry,owned);final HashMap<String,File> cached=new HashMap<String,File>();LooseGameImporter.Neighbors siblings=new LooseGameImporter.Neighbors(){public File find(String filename)throws Exception{String key=filename.toLowerCase(Locale.US);if(cached.containsKey(key))return cached.get(key);ZipEntry match=zip.getEntry(prefix+filename);if(match==null){Enumeration<? extends ZipEntry> all=zip.entries();while(all.hasMoreElements()){ZipEntry e=all.nextElement();if(e.getName().replace('\\','/').equalsIgnoreCase(prefix+filename)){match=e;break;}}}File value=match==null||match.isDirectory()?null:extract(zip,match,owned);if(value==null&&neighbors!=null)value=neighbors.find(filename);cached.put(key,value);return value;}};
     process(child,name+" / "+path,siblings,depth+1);
    }catch(Limit exceeded){throw exceeded;}catch(Exception error){emit(new JSONObject().put("name",name+" / "+path).put("phase",stop.cancelled()?"cancelled":"failed").put("error",error.getMessage()==null?"游戏读取失败":error.getMessage()));}finally{for(File temporary:owned)temporary.delete();}
   }
  }catch(ZipException invalid){throw new IOException("ZIP无法读取，可能已损坏或加密",invalid);}
 }
 JSONArray importFile(final File file,String name)throws Exception{
  final HashMap<String,File> siblings=new HashMap<String,File>();File[] nearby=file.getParentFile().listFiles();if(nearby!=null)for(File neighbor:nearby)if(neighbor.isFile()&&PackFileScanner.inside(file.getParentFile(),neighbor))siblings.put(neighbor.getName().toLowerCase(Locale.US),neighbor);
  process(file,name,new LooseGameImporter.Neighbors(){public File find(String filename){return siblings.get(filename.toLowerCase(Locale.US));}},0);return rows;
 }
 JSONArray importSource(LooseGameImporter.Source source)throws Exception{
  if("file".equals(source.uri.getScheme()))return importFile(new File(source.uri.getPath()),source.name);
  if(context==null)throw new IOException("文件授权不可读取");final LooseGameImporter.Source selected=source;final ArrayList<File> owned=new ArrayList<File>();File file=temporary(".source");owned.add(file);try{copy(context.getContentResolver().openInputStream(source.uri),file,source.bytes,-1,source.name.toLowerCase(Locale.US).endsWith(".zip")?MAX_EXPANDED:MAX_FILE);final HashMap<String,File> cached=new HashMap<String,File>();LooseGameImporter.Neighbors neighbors=new LooseGameImporter.Neighbors(){public File find(String filename)throws Exception{String key=filename.toLowerCase(Locale.US);if(cached.containsKey(key))return cached.get(key);File match=null;if(selected.parentDocument!=null){Uri children=DocumentsContract.buildChildDocumentsUriUsingTree(selected.uri,DocumentsContract.getDocumentId(selected.parentDocument));try(Cursor cursor=context.getContentResolver().query(children,new String[]{DocumentsContract.Document.COLUMN_DOCUMENT_ID,DocumentsContract.Document.COLUMN_DISPLAY_NAME,DocumentsContract.Document.COLUMN_MIME_TYPE,DocumentsContract.Document.COLUMN_SIZE},null,null,null)){int count=0;if(cursor!=null)while(cursor.moveToNext()){current();if(++count>1000000)throw new Limit("同目录文件过多");if(cursor.getString(1).equalsIgnoreCase(filename)&&!DocumentsContract.Document.MIME_TYPE_DIR.equals(cursor.getString(2))){match=temporary(".dependency");owned.add(match);Uri uri=DocumentsContract.buildDocumentUriUsingTree(selected.uri,cursor.getString(0));copy(context.getContentResolver().openInputStream(uri),match,cursor.isNull(3)?-1:cursor.getLong(3),-1);break;}}}}cached.put(key,match);return match;}};process(file,source.name,neighbors,0);return rows;}finally{for(File temporary:owned)temporary.delete();}
 }
}
