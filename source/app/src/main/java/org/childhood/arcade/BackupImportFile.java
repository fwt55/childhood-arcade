package org.childhood.arcade;
import java.io.*;
import java.nio.charset.*;
/** Bounded backup text decoding. Selecting a file never writes application data. */
final class BackupImportFile {
 static final int MAX_BYTES=50*1024*1024;
 interface ChunkSink {void chunk(String text)throws IOException;}
 static String read(InputStream input,int limit)throws IOException{
  final StringBuilder text=new StringBuilder();
  transfer(input,limit,new ChunkSink(){public void chunk(String part){text.append(part);}});
  return text.toString();
 }
 /** The TV bridge consumes one bounded chunk at a time, never the entire file. */
 static void transfer(final InputStream input,final int limit,ChunkSink sink)throws IOException{
  if(input==null)throw new IOException("无法读取备份文件");
  if(limit<0)throw new IOException("备份文件大小限制无效");
  final long[] count={0};
  InputStream bounded=new FilterInputStream(input){
   private void counted(int n)throws IOException{if(n>0){count[0]+=n;if(count[0]>limit)throw new IOException("备份文件过大，请选择50MB以内的备份");}}
   public int read()throws IOException{int value=in.read();if(value!=-1)counted(1);return value;}
   public int read(byte[] b,int off,int len)throws IOException{if(len==0)return 0;int n=in.read(b,off,(int)Math.min(len,(long)limit-count[0]+1));counted(n);return n;}
  };
  Reader reader=new InputStreamReader(bounded,Charset.forName("UTF-8").newDecoder().onMalformedInput(CodingErrorAction.REPORT).onUnmappableCharacter(CodingErrorAction.REPORT));
  char[] block=new char[32769];boolean first=true;int n;
  try{
   while((n=reader.read(block,0,32768))!=-1){
    if(n==0)continue;
    // Keep a supplementary character together across bridge messages.
    if(Character.isHighSurrogate(block[n-1])){int next=reader.read();if(next!=-1)block[n++]=(char)next;}
    int offset=first&&block[0]=='\uFEFF'?1:0;first=false;
    if(n>offset)sink.chunk(new String(block,offset,n-offset));
   }
  }catch(CharacterCodingException e){throw new IOException("备份文件不是有效的UTF-8文本");}
  if(count[0]==0)throw new IOException("备份文件为空");
 }
}
