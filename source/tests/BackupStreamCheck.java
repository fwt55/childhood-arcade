package org.childhood.arcade;
import java.io.*;import java.util.*;
public class BackupStreamCheck {
 public static void main(String[] a)throws Exception {
  final int size=24*1024*1024;InputStream in=new InputStream(){int left=size;public int read(){if(left==0)return -1;left--;return 65;}public int read(byte[] b,int o,int n){if(left==0)return -1;n=Math.min(n,left);Arrays.fill(b,o,o+n,(byte)65);left-=n;return n;}};
  final long[] count={0};BackupImportFile.transfer(in,size,new BackupImportFile.ChunkSink(){public void chunk(String part){if(part.length()>32769)throw new AssertionError("large bridge part");count[0]+=part.length();}});if(count[0]!=size)throw new AssertionError("incomplete transfer");
  String text="\uFEFF"+"a".repeat(32766)+"🎮中文"+"x".repeat(32768)+"🎮";byte[] bytes=text.getBytes("UTF-8");final StringBuilder out=new StringBuilder();BackupImportFile.transfer(new ByteArrayInputStream(bytes),bytes.length,new BackupImportFile.ChunkSink(){public void chunk(String part){if(Character.isHighSurrogate(part.charAt(part.length()-1))||Character.isLowSurrogate(part.charAt(0)))throw new AssertionError("split surrogate");out.append(part);}});if(!out.toString().equals(text.substring(1)))throw new AssertionError("unicode/BOM changed");
  for(byte[] bad:new byte[][]{new byte[0],{(byte)0xe4,(byte)0xb8}}){try{BackupImportFile.transfer(new ByteArrayInputStream(bad),50,new BackupImportFile.ChunkSink(){public void chunk(String p){}});throw new AssertionError("invalid accepted");}catch(IOException expected){}}
  try{BackupImportFile.transfer(new ByteArrayInputStream(bytes),bytes.length-1,new BackupImportFile.ChunkSink(){public void chunk(String p){}});throw new AssertionError("oversize accepted");}catch(IOException expected){}
  System.out.println("PASS 24MiB streaming under 32MiB UTF16 heap; Unicode/BOM; strict invalid UTF8; exact byte limit");
 }
}
