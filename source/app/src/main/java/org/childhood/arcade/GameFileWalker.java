package org.childhood.arcade;

import java.io.*;
import java.util.*;

/** Streaming discovery: no shallow-depth or five-second cutoff. Results can be paged while scanning. */
final class GameFileWalker {
 interface Observer {boolean stopped();void examined(int count,String relative);void found(File file,String relative)throws Exception;}
 static final class Result {int examined,unreadable;boolean limited;}
 static Result walk(File root,Observer observer)throws Exception {
  String rootPath=root.getCanonicalPath(),prefix=rootPath+File.separator;Result result=new Result();ArrayDeque<File> queue=new ArrayDeque<File>();HashSet<String> seen=new HashSet<String>();queue.add(root);
  while(!queue.isEmpty()&&!observer.stopped()){
   File dir=queue.remove();String directoryPath=dir.getCanonicalPath();if(!(directoryPath.equals(rootPath)||directoryPath.startsWith(prefix))||!seen.add(directoryPath))continue;
   File[] entries=dir.listFiles();if(entries==null){result.unreadable++;continue;}Arrays.sort(entries,new Comparator<File>(){public int compare(File a,File b){String x=a.getName(),y=b.getName();boolean ax=x.toLowerCase(Locale.US).endsWith(".zip"),by=y.toLowerCase(Locale.US).endsWith(".zip");return ax==by?x.compareToIgnoreCase(y):ax?-1:1;}});
   for(File file:entries){
    if(observer.stopped())return result;if(++result.examined>1000000||seen.size()+queue.size()>100000){result.limited=true;return result;}
    String filePath=file.getCanonicalPath();if(!(filePath.equals(rootPath)||filePath.startsWith(prefix)))continue;String name=file.getName();if(file.isHidden()||name.equalsIgnoreCase("android")||name.equalsIgnoreCase("lost.dir")||name.equalsIgnoreCase("system volume information"))continue;
    String relative=filePath.substring(rootPath.length());if(relative.startsWith(File.separator))relative=relative.substring(1);observer.examined(result.examined,relative);
    if(file.isDirectory())queue.add(file);else if(file.isFile()&&LooseGameImporter.supported(name))observer.found(file,relative);
   }
  }return result;
 }
}
