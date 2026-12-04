package org.childhood.arcade;

import java.util.concurrent.*;
import org.json.JSONObject;

/** A network request never occupies the WebView bridge thread. */
final class UpdateCheck {
 private final ConcurrentHashMap<String,String> results=new ConcurrentHashMap<String,String>();
 private final ExecutorService executor=Executors.newFixedThreadPool(2);
 String begin(final String url)throws Exception {
  if(url==null||!url.startsWith("https://raw.githubusercontent.com/TT-csk/childhood-arcade/"))throw new IllegalArgumentException("更新地址无效");
  final String id=java.util.UUID.randomUUID().toString();
  if(results.size()>=8)throw new IllegalStateException("请等待当前检查完成");
  results.put(id,"{\"pending\":true}");
  executor.execute(new Runnable(){public void run(){String value;try{value=new JSONObject().put("result",new JSONObject(new String(HallUpdates.download(url,2097152),"UTF-8"))).toString();}catch(Exception e){value="{\"error\":\"更新清单无法读取，请检查网络后重试\"}";}results.replace(id,value);}});
  return new JSONObject().put("ticket",id).toString();
 }
 String poll(String id){String value=results.get(id);if(value==null)return "{\"error\":\"更新检查已结束，请重新检查\"}";if(!value.equals("{\"pending\":true}"))results.remove(id);return value;}
 void cancel(String id){results.remove(id);}
 void close(){results.clear();executor.shutdownNow();}
}
