package org.childhood.arcade;
import java.io.*;
import java.nio.charset.StandardCharsets;
public final class BackupImportFileCheck {
 interface Action{void run()throws Exception;}
 static void rejects(Action a)throws Exception{try{a.run();throw new AssertionError("bad file accepted");}catch(IOException expected){}}
 public static void main(String[] args)throws Exception{
  byte[] good="{\"说明\":\"存档\"}".getBytes(StandardCharsets.UTF_8);
  String a=BackupImportFile.read(new ByteArrayInputStream(good),good.length);if(!a.contains("存档"))throw new AssertionError("UTF8 damaged");
  byte[] bom=new byte[good.length+3];bom[0]=(byte)0xef;bom[1]=(byte)0xbb;bom[2]=(byte)0xbf;System.arraycopy(good,0,bom,3,good.length);
  if(!a.equals(BackupImportFile.read(new ByteArrayInputStream(bom),bom.length)))throw new AssertionError("BOM handling");
  rejects(()->BackupImportFile.read(new ByteArrayInputStream(good),good.length-1));
  rejects(()->BackupImportFile.read(new ByteArrayInputStream(new byte[0]),10));
  rejects(()->BackupImportFile.read(new ByteArrayInputStream(new byte[]{(byte)0xc3,0x28}),10));
  rejects(()->BackupImportFile.read(null,10));
  System.out.println("PASS: selected backup bytes remain unchanged; strict UTF8/BOM/bounds/empty failures handled before confirmation");
 }
}
