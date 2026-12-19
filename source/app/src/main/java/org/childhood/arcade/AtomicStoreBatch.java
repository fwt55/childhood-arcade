package org.childhood.arcade;

import java.io.*;
import java.util.HashSet;
import java.util.UUID;

/** Stage one validated entry at a time; the live store changes only at commit. */
class AtomicStoreBatch {
    private final File store,stage,previous;
    private final HashSet<String> keys=new HashSet<String>();
    private String token;
    private int expected,written;
    AtomicStoreBatch(File store){this.store=store;stage=new File(store.getParentFile(),"store.stage");previous=new File(store.getParentFile(),"store.previous");}
    synchronized boolean active(){return token!=null;}
    synchronized String begin(int count){
        if(active()||count<0||count>1000||!store.isDirectory())return "";
        try{
            remove(stage);if(stage.exists()||!stage.mkdir())throw new IOException("Cannot stage restore");
            File[] originals=store.listFiles();if(originals==null)throw new IOException("Cannot read store");
            byte[] block=new byte[16384];
            for(File source:originals)if(source.isFile()&&source.getName().endsWith(".json")){
                try(InputStream in=new FileInputStream(source);FileOutputStream out=new FileOutputStream(new File(stage,source.getName()))){int n;while((n=in.read(block))!=-1)if(n>0)out.write(block,0,n);out.getFD().sync();}
            }
            keys.clear();expected=count;written=0;token=UUID.randomUUID().toString();return token;
        }catch(IOException e){remove(stage);reset();return "";}
    }
    synchronized boolean put(String ticket,int index,String key,String validatedJson){
        if(!matches(ticket)||index!=written||written>=expected||key==null||!key.matches("prefs|hall-v2|slot:[a-f0-9]{64}:[0-3]|battery:[a-f0-9]{64}")||keys.contains(key)||validatedJson==null)return false;
        try(FileOutputStream out=new FileOutputStream(new File(stage,key+".json"))){Utf8Streams.write(out,validatedJson);out.getFD().sync();}
        catch(IOException e){return false;}
        keys.add(key);written++;return true;
    }
    synchronized boolean commit(String ticket){
        if(!matches(ticket)||written!=expected)return false;
        boolean moved=false,committed=false;
        try{
            remove(previous);if(previous.exists()||!move(store,previous))return false;
            moved=true;if(!move(stage,store))return false;
            committed=true;remove(previous);return true;
        }finally{
            if(moved&&!committed&&!store.exists())move(previous,store);
            if(!committed&&store.exists())remove(stage);
            reset();
        }
    }
    synchronized boolean abort(String ticket){if(!matches(ticket))return false;remove(stage);reset();return true;}
    synchronized void abort(){if(active()){remove(stage);reset();}}
    boolean move(File from,File to){return from.renameTo(to);}
    private boolean matches(String ticket){return token!=null&&token.equals(ticket);}
    private void reset(){token=null;keys.clear();expected=written=0;}
    private static void remove(File file){File[] children=file.listFiles();if(children!=null)for(File child:children)remove(child);file.delete();}
}
