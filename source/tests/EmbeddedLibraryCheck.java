package org.childhood.arcade;
import java.io.*;import java.nio.file.*;import org.json.*;

/** APK assets are read-only: upgrades retain them; library removal cannot claim reclaimed bytes. */
public class EmbeddedLibraryCheck {
 static void ok(boolean value,String message){if(!value)throw new AssertionError(message);}
 static JSONObject game(String id,byte[] bytes)throws Exception{return new JSONObject().put("id",id).put("hash",HallUpdates.digest(bytes)).put("bytes",bytes.length).put("path","roms/"+id+".nes").put("system","nes").put("title",id).put("version","原版").put("art","art/imported.svg");}
 static final byte[] A={78,69,83,26,1,2,3,4},B={78,69,83,26,4,3,2,1};
 public static void main(String[] args)throws Exception {
  File home=Files.createTempDirectory("retained-builtins-").toFile();JSONObject a=game("one",A),b=game("two",B);JSONArray catalog=new JSONArray().put(a).put(b);HallResources r=new HallResources(home,catalog,catalog,null,null);File store=new File(home,"store");store.mkdirs();File prefs=new File(store,"prefs.json"),slot=new File(store,"slot:"+a.getString("hash")+":0.json");GameLibrary.write(prefs,"{\"welcome\":true}");GameLibrary.write(slot,"{\"saved\":true}");
  // A published importer can retain a reference to an APK asset instead of copying its ROM.
  JSONObject index=r.snapshotIndex();index.put("retained",new JSONArray().put(new JSONObject().put("sha256",a.getString("hash")).put("path",a.getString("path")).put("bytes",A.length).put("assetPath",a.getString("path"))));r.writeIndex(index);
  GameLibrary lib=new GameLibrary(home,r);JSONObject initial=lib.snapshot();ok(initial.getJSONArray("games").length()==2,"existing builtins disappeared");ok(initial.getLong("resourceBytes")==0,"APK bytes counted as removable storage");
  for(int i=0;i<2;i++){JSONObject g=initial.getJSONArray("games").getJSONObject(i);ok(g.getBoolean("embedded"),"asset not identified");ok(!g.optBoolean("imported")&&!g.optBoolean("custom")&&!g.optBoolean("resourcePackOnly"),"asset routed through external ROM reader");ok(g.getLong("reclaimBytes")==0,"claims APK reclamation");}
  JSONArray choice=new JSONArray().put(a.getString("hash"));ok(lib.preview(choice).getLong("reclaimBytes")==0,"builtin preview claims free space");ok(lib.delete(choice).getLong("releasedBytes")==0,"builtin removal claims free space");ok(lib.snapshot().getJSONArray("games").length()==1,"builtin card not removed");ok(new GameLibrary(home,new HallResources(home,catalog,catalog,null,null)).snapshot().getJSONArray("games").length()==1,"card returned after restart");ok(slot.isFile()&&prefs.isFile(),"old user data changed");ok(lib.restoreBuiltins().getJSONArray("games").length()==2,"local restoration failed");
  File duplicate=new File(home,a.getString("path"));duplicate.getParentFile().mkdirs();Files.write(duplicate.toPath(),A);ok(lib.preview(choice).getLong("reclaimBytes")==A.length,"external duplicate not counted");lib.delete(choice);ok(!duplicate.exists()&&lib.snapshot().getJSONArray("games").length()==1,"deleted duplicate returned via asset fallback");lib.restoreBuiltins();ok(lib.snapshot().getJSONArray("games").getJSONObject(0).getBoolean("embedded"),"restored card is not original APK resource");
  // An explicit reimport restores only incoming cards, while ordinary refresh never resurrects removals.
  lib.delete(choice);JSONObject m=UsbImportCheck.meta(A,"one","roms/one.nes");File zip=HallResourcesCheck.archive(home,"reimport.zip",m,"roms/one.nes",A);ok(new JSONObject(r.prepareFileForCheck(zip)).getString("phase").equals("review"),"reimport review");ok(new JSONObject(r.commit()).getString("phase").equals("done"),"reimport commit");ok(lib.snapshot().getJSONArray("games").length()==2,"explicit reimport did not restore card");ok(slot.isFile()&&GameLibrary.read(slot).equals("{\"saved\":true}"),"save identity/payload changed");
  System.out.println("PASS: existing APK games retained, correct asset reader, no fake space savings, persistent card removal, local restore, duplicate file cleanup, explicit reimport, old saves/prefs retained");
 }
}
