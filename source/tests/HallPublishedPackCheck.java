package org.childhood.arcade;
import java.io.*;
import java.nio.file.*;
import org.json.*;

/** Run the production importer against the existing release ZIP, without Android/TV. */
public final class HallPublishedPackCheck {
 public static void main(String[] args)throws Exception{
  File dir=Files.createTempDirectory("hall-published-pack-").toFile();try{
   JSONArray catalog=new JSONArray(new String(Files.readAllBytes(new File(args[1]).toPath()),"UTF-8"));HallResources resources=new HallResources(dir,catalog);
   JSONObject review=new JSONObject(resources.prepareFileForCheck(new File(args[0])));if(!review.getString("phase").equals("review"))throw new AssertionError(review.toString());
   JSONObject done=new JSONObject(resources.commit());if(!done.getString("phase").equals("done"))throw new AssertionError(done.toString());
   JSONArray games=resources.games();for(int i=0;i<games.length();i++){JSONObject g=games.getJSONObject(i);File f=resources.resolve(g.getString("hash"));if(f==null||!HallUpdates.fileDigest(f).equals(g.getString("hash")))throw new AssertionError("committed hash differs");}
   System.out.println("PASS: archive imported by production importer, "+new File(args[0]).getName()+": "+games.length()+" games committed and rehashed. Desktop JVM only.");
  }finally{remove(dir);}
 }
 static void remove(File f){if(f.isDirectory()){File[] children=f.listFiles();if(children!=null)for(File c:children)remove(c);}f.delete();}
}
