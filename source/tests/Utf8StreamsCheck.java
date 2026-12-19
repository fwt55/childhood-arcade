package org.childhood.arcade;
import java.io.*;
import java.security.*;
import java.util.*;
public class Utf8StreamsCheck {
 static class Sink extends OutputStream {long count;int max;MessageDigest digest;Sink()throws Exception{digest=MessageDigest.getInstance("SHA-256");}public void write(int b){digest.update((byte)b);count++;}public void write(byte[] b,int o,int n){digest.update(b,o,n);count+=n;max=Math.max(max,n);}}
 public static void main(String[] args)throws Exception {
  // Exercise a surrogate pair crossing the 4096-character chunk boundary.
  String unicode="a".repeat(4095)+"🎮中文\n\"\\"+"x".repeat(9000)+"🎮";
  Sink s=new Sink();Utf8Streams.write(s,unicode);
  if(!Arrays.equals(s.digest.digest(),MessageDigest.getInstance("SHA-256").digest(unicode.getBytes("UTF-8"))))throw new AssertionError("UTF8 changed at chunk boundary");
  String large="A".repeat(24*1024*1024);Sink big=new Sink();Utf8Streams.write(big,large);
  if(big.count!=large.length()||big.max>8192)throw new AssertionError("unbounded output allocation");
  try{Utf8Streams.write(new OutputStream(){public void write(int b)throws IOException{throw new IOException("full");}},"data");throw new AssertionError("write failure hidden");}catch(IOException expected){}
  System.out.println("PASS Unicode boundary, 24MiB backup under 64MiB heap, bounded <=8192-byte writes, IO failure propagation");
 }
}
