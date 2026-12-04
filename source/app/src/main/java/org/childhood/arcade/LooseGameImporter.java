package org.childhood.arcade;

import android.content.Context;
import android.net.Uri;
import org.json.*;
import java.io.*;
import java.util.*;
import java.util.zip.*;

/** Format-based admission. Catalog matches enrich metadata; they are never a game whitelist. */
final class LooseGameImporter {
 interface Stop {boolean cancelled();}
 interface Progress {void stage(String label);}
 interface Neighbors {File find(String filename)throws Exception;}
 static final class Source {final Uri uri;final String name;final long bytes;Uri parentDocument;Source(Uri uri,String name){this(uri,name,-1);}Source(Uri uri,String name,long bytes){this.uri=uri;this.name=name;this.bytes=bytes;}}
 private final Context context;private final HallResources resources;
 LooseGameImporter(Context c,HallResources r){context=c;resources=r;}
 static boolean supported(String name){return name!=null&&name.toLowerCase(Locale.US).matches(".+\\.(nes|gba|md|gen|bin|rom|sfc|smc|zip)");}
 static byte[] header(File file)throws IOException{byte[] head=new byte[512];try(InputStream in=new FileInputStream(file)){int p=0,n;while(p<head.length&&(n=in.read(head,p,head.length-p))>0)p+=n;}return head;}
 static String platform(String name,byte[] head,long bytes)throws IOException {
  String n=name.toLowerCase(Locale.US);
  if(n.endsWith(".nes")||n.endsWith(".rom")&&head[0]==78&&head[1]==69&&head[2]==83&&head[3]==26){if(bytes<16||bytes>8388608||head[0]!=78||head[1]!=69||head[2]!=83||head[3]!=26)throw new IOException("NES游戏文件格式无效");return "nes";}
  if(n.endsWith(".gba")){if(bytes<192||bytes>33554432)throw new IOException("GBA游戏大小无效");int sum=0;for(int i=0xa0;i<=0xbc;i++)sum+=head[i]&255;if(((-sum-0x19)&255)!=(head[0xbd]&255)&&!gbaPatchedHeader(head))throw new IOException("GBA文件头校验失败");return "gba";}
  if(n.matches(".+\\.(md|gen|bin|rom)")){if(bytes<512||bytes>16777216||head[256]!=83||head[257]!=69||head[258]!=71||head[259]!=65)throw new IOException("无法识别为原始MD游戏文件");return "md";}
  if(n.matches(".+\\.(sfc|smc)")){if(bytes<32768||bytes>16777216||(bytes%1024!=0&&bytes%1024!=512))throw new IOException("SFC游戏大小或格式无效");return "sfc";}
  if(n.endsWith(".zip"))return "arcade";
  throw new IOException("当前模拟核心不支持此游戏文件格式");
 }
 // Translation and gameplay patches may retain the GBA logo but not refresh the title checksum.
 // Match the full 156-byte signature and fixed header marker, independently of source/catalog.
 static boolean gbaPatchedHeader(byte[] head)throws IOException {
  if(head.length<192||(head[0xb2]&255)!=0x96)return false;
  try{return HallUpdates.digest(Arrays.copyOfRange(head,4,0xa0)).equals("08a0153cfd6b0ea54b938f7d209933fa849da0d56f5a34c481060c9ff2fad818");}catch(Exception e){throw new IOException("GBA signature check failed",e);}
 }
 static boolean arcadeSystem(String system){return Arrays.asList("arcade","neogeo","cps1","cps2","konami","pgm","sega","irem").contains(system);}
 static boolean romPart(String name){return name.toLowerCase(Locale.US).matches(".+\\.(bin|rom|[pcvms][0-9]+|[0-9]+[a-z]?|u[0-9]+|ic[0-9]+)");}
 static boolean arcadeArchive(File file)throws IOException{try(ZipFile zip=new ZipFile(file)){Enumeration<? extends ZipEntry> entries=zip.entries();int count=0;boolean payload=false;while(entries.hasMoreElements()){ZipEntry e=entries.nextElement();if(++count>20000)throw new IOException("ZIP文件条目过多");if(!e.isDirectory()&&e.getSize()>0&&romPart(e.getName()))payload=true;}return payload;}catch(ZipException e){throw new IOException("街机ZIP文件格式无效",e);}}
 JSONObject gameFor(String name,File raw)throws Exception {
  String hash=HallUpdates.fileDigest(raw),system=platform(name,header(raw),raw.length());JSONArray base=resources.baseCatalog();JSONObject known=null,template=null;
  for(JSONArray list:new JSONArray[]{base,resources.games()})for(int i=0;i<list.length();i++){JSONObject g=list.getJSONObject(i);if(hash.equals(g.getString("hash")))known=g;if(template==null&&(system.equals("arcade")?arcadeSystem(g.optString("system")):g.optString("system","nes").equals(system)))template=g;}
  if(system.equals("arcade")&&!arcadeArchive(raw))throw new IOException("ZIP内没有可识别的街机ROM文件");
  if(known!=null)return new JSONObject(known.toString()).put("system",known.optString("system","nes")).put("imported",true);
  if(template==null)throw new IOException("当前大厅没有这个平台的模拟核心");
  JSONObject game=new JSONObject(template.toString());for(String key:new String[]{"group","bios","biosHash","dependencies","resourcePackOnly","custom","available","nativeCore","nativeLibrary"})game.remove(key);
  String id="user-"+hash.substring(0,24),leaf=new File(name).getName(),title=leaf.replaceFirst("(?i)\\.[^.]+$","");if(title.isEmpty())title="游戏";
  String ext=system.equals("arcade")?"zip":system.equals("sfc")?"sfc":system.equals("md")?"md":system.equals("gba")?"gba":"nes";
  String filename=id+"."+ext;if(system.equals("arcade")){String shortName=title.toLowerCase(Locale.US);if(shortName.matches("[a-z0-9_-]{1,60}"))filename=shortName+".zip";game.put("compatibility","待核心运行检查");}
  return game.put("id",id).put("hash",hash).put("system",system).put("path",system.equals("nes")?"roms/"+filename:system+"/roms/"+filename).put("bytes",raw.length()).put("title",title.substring(0,Math.min(100,title.length()))).put("aliases","").put("version","默认版本").put("players","待核对").put("genre","未分类").put("art","art/imported.svg").put("imported",true);
 }
 JSONObject installFile(File raw,String name,Neighbors neighbors,Stop stop,Progress progress)throws Exception {
  if(resources.busy())throw new IOException("请先完成当前导入");if(stop.cancelled())throw new InterruptedIOException("已停止后续导入");
  progress.stage("识别平台与校验："+name);JSONObject game=gameFor(name,raw);String hash=game.getString("hash"),path=game.getString("path"),parent=path.substring(0,path.lastIndexOf('/')+1);
  LinkedHashMap<String,File> payloads=new LinkedHashMap<String,File>();payloads.put(path,raw);JSONArray dependencies=new JSONArray();
  if(game.has("bios")&&!game.isNull("bios")&&!game.optString("bios").isEmpty()){
   String bios=game.getString("bios");File dependency=neighbors==null?null:neighbors.find(bios);if(dependency==null&&game.optString("biosHash").matches("[a-f0-9]{64}"))dependency=resources.resolve(game.getString("biosHash"));if(dependency==null||!dependency.isFile())throw new IOException("缺少 "+bios+"，请把依赖文件与游戏放在同一文件夹或ZIP内");payloads.put(parent+bios,dependency);game.put("biosHash",HallUpdates.fileDigest(dependency));
  }
  JSONArray expected=game.optJSONArray("dependencies");if(expected!=null)for(int i=0;i<expected.length();i++){String filename=new File(expected.getString(i)).getName();File dependency=neighbors==null?null:neighbors.find(filename);if(dependency==null)throw new IOException("缺少依赖："+filename);payloads.put(parent+filename,dependency);dependencies.put(parent+filename);}
  if(arcadeSystem(game.optString("system"))&&neighbors!=null)for(String bios:new String[]{"neogeo.zip","pgm.zip"}){if(game.optString("bios").equals(bios))continue;File dependency=neighbors.find(bios);if(dependency!=null&&dependency.isFile()){payloads.put(parent+bios,dependency);dependencies.put(parent+bios);}}
  if(dependencies.length()>0)game.put("dependencies",dependencies);else game.remove("dependencies");
  File existing=resources.resolve(hash);if(payloads.size()==1&&existing!=null&&existing.isFile()&&existing.length()==raw.length()&&HallUpdates.fileDigest(existing).equals(hash))return new JSONObject().put("name",name).put("hash",hash).put("phase","duplicate").put("title",game.getString("title"));
  long total=0;JSONArray files=new JSONArray();for(Map.Entry<String,File> item:payloads.entrySet()){File file=item.getValue();if(file.length()>536870912L)throw new IOException("单个游戏或依赖超过512MB限制");total+=file.length();files.put(new JSONObject().put("path",item.getKey()).put("sha256",HallUpdates.fileDigest(file)).put("bytes",file.length()));}
  if(resources.homeDirectory().getUsableSpace()<total*2+16777216L)throw new IOException("电视可用空间不足");
  JSONObject manifest=new JSONObject().put("schema",1).put("kind","game-resources").put("version","0.0.0").put("minHallVersion","2.2.0").put("files",files).put("games",new JSONArray().put(game));File pack=File.createTempFile("resource-",".zip",resources.cacheDirectory());
  try{
   progress.stage("准备写入："+name);try(ZipOutputStream out=new ZipOutputStream(new FileOutputStream(pack))){out.putNextEntry(new ZipEntry("manifest.json"));out.write(manifest.toString().getBytes("UTF-8"));out.closeEntry();for(Map.Entry<String,File> item:payloads.entrySet()){out.putNextEntry(new ZipEntry(item.getKey()));try(InputStream in=new FileInputStream(item.getValue())){byte[] buf=new byte[65536];int n;while((n=in.read(buf))!=-1){if(stop.cancelled())throw new InterruptedIOException("已停止后续导入");out.write(buf,0,n);}}out.closeEntry();}}
   progress.stage("写入并校验："+name);JSONObject review=new JSONObject(resources.prepareFileForCheck(pack));if(review.has("error"))throw new IOException(review.getString("error"));if(stop.cancelled()){resources.cancel();throw new InterruptedIOException("已停止后续导入");}JSONObject result=new JSONObject(resources.commit());if(!result.optString("phase").equals("done"))throw new IOException(result.optString("error","导入未完成"));return new JSONObject().put("name",name).put("hash",hash).put("title",game.getString("title")).put("system",game.getString("system")).put("phase",review.optLong("writeBytes")>0?"done":"duplicate");
  }finally{pack.delete();}
 }
 JSONObject importOne(Source source,Stop stop,Progress progress)throws Exception {JSONArray rows=new GameArchiveImporter(context,resources,stop,progress).importSource(source);return rows.length()==1?rows.getJSONObject(0):new JSONObject().put("name",source.name).put("phase","done").put("games",rows.length());}
}
