package org.childhood.arcade;
import java.io.*;import java.nio.file.*;import java.security.*;import java.util.*;
public class AtomicStoreBatchCheck {
 static void require(boolean yes){if(!yes)throw new AssertionError();}
 static byte[] digest(File f)throws Exception{MessageDigest d=MessageDigest.getInstance("SHA-256");try(InputStream in=new FileInputStream(f)){byte[] b=new byte[16384];int n;while((n=in.read(b))!=-1)d.update(b,0,n);}return d.digest();}
 public static void main(String[] args)throws Exception{
  Path root=Files.createTempDirectory("arcade-store-batch-");
  try{
   File store=root.resolve("store").toFile();require(store.mkdir());Path prefs=store.toPath().resolve("prefs.json");Files.writeString(prefs,"{\"old\":true}");Files.writeString(store.toPath().resolve("untouched.json"),"sentinel");AtomicStoreBatch b=new AtomicStoreBatch(store);
   require(b.begin(1001).isEmpty());String t=b.begin(2);require(!t.isEmpty()&&b.active()&&b.begin(0).isEmpty());require(!b.put("wrong",0,"prefs","{}"));require(!b.put(t,0,"../outside","{}"));require(b.put(t,0,"prefs","{\"中文\":\"🎮\"}"));require(Files.readString(prefs).equals("{\"old\":true}"));require(!b.commit(t));require(!b.put(t,1,"prefs","{}"));require(!b.put(t,0,"hall-v2","{}"));require(b.put(t,1,"hall-v2","{}"));require(b.commit(t)&&!b.active());require(Files.readString(prefs).equals("{\"中文\":\"🎮\"}"));require(Files.readString(store.toPath().resolve("untouched.json")).equals("sentinel"));
   t=b.begin(1);require(b.put(t,0,"prefs","{}"));require(!b.abort("wrong")&&b.abort(t));require(Files.readString(prefs).contains("中文"));
   AtomicStoreBatch broken=new AtomicStoreBatch(store){boolean fail=true;boolean move(File from,File to){if(fail&&from.getName().equals("store.stage")){fail=false;return false;}return super.move(from,to);}};
   t=broken.begin(1);require(broken.put(t,0,"prefs","{\"bad\":true}"));require(!broken.commit(t));require(store.isDirectory()&&Files.readString(prefs).contains("中文"));require(broken.commit(broken.begin(0)));
   File large=new File(store,"battery:"+"a".repeat(64)+".json");try(OutputStream out=new FileOutputStream(large)){byte[] block=new byte[8192];Arrays.fill(block,(byte)65);for(int i=0;i<3072;i++)out.write(block);}byte[] before=digest(large);t=b.begin(0);require(!t.isEmpty()&&b.commit(t));require(Arrays.equals(before,digest(large)));
   System.out.println("PASS staged restore, count/token/order/key guards, cancel, failed-commit rollback, untouched data, 24MiB copy under bounded UTF16 heap");
  }finally{try(java.util.stream.Stream<Path> paths=Files.walk(root)){paths.sorted(Comparator.reverseOrder()).forEach(p->{try{Files.delete(p);}catch(IOException e){throw new RuntimeException(e);}});}}
 }
}
