package org.childhood.arcade;

import java.io.*;
import java.net.*;
import java.nio.charset.Charset;
import java.security.*;
import java.util.*;
import java.util.concurrent.*;
import org.json.JSONObject;

/** Local-only phone assets and bounded WebSocket transport. Input policy remains in the shared hall router. */
final class PhonePadServer implements Closeable {
    interface Listener { void event(JSONObject event); InputStream asset(String name)throws IOException; }
    private final Listener listener;
    private final String token=randomHex(24);
    private final ConcurrentHashMap<String,Client> clients=new ConcurrentHashMap<String,Client>();
    private final ExecutorService workers=new ThreadPoolExecutor(12,12,30,TimeUnit.SECONDS,new ArrayBlockingQueue<Runnable>(32),new ThreadFactory(){public Thread newThread(Runnable r){Thread t=new Thread(r,"phone-pad-worker");t.setDaemon(true);return t;}},new ThreadPoolExecutor.AbortPolicy());
    private ServerSocket server;
    private volatile boolean running,active=true;
    private static final Charset UTF8=Charset.forName("UTF-8");
    PhonePadServer(Listener listener){this.listener=listener;}
    synchronized JSONObject start()throws Exception {
        if(!running){server=new ServerSocket(0,16,InetAddress.getByName("0.0.0.0"));running=true;Thread t=new Thread(new Runnable(){public void run(){accept();}},"phone-pad-listen");t.setDaemon(true);t.start();}
        JSONObject out=new JSONObject();String ip=address();if(ip==null)throw new IOException("未找到局域网地址，请连接家庭网络后重试");
        return out.put("url","http://"+ip+":"+server.getLocalPort()+"/phone/?token="+token).put("address",ip+":"+server.getLocalPort()).put("port",server.getLocalPort());
    }
    int port(){return server==null?0:server.getLocalPort();}
    String pairingToken(){return token;}
    void setActive(boolean value){active=value;if(!value)for(Client c:clients.values())c.close();}
    void send(String key,String text){Client c=clients.get(key);if(c!=null&&text!=null&&text.getBytes(UTF8).length<=32768)c.offer(text);}
    private void accept(){while(running)try{final Socket socket=server.accept();socket.setSoTimeout(5000);socket.setTcpNoDelay(true);try{workers.execute(new Runnable(){public void run(){handle(socket);}});}catch(RejectedExecutionException full){socket.close();}}catch(IOException e){if(!running)return;}}
    private void handle(Socket socket){Client client=null;try{
        InputStream in=new BufferedInputStream(socket.getInputStream());OutputStream out=socket.getOutputStream();String request=line(in,4096);String[] first=request.split(" ");if(first.length<2||!"GET".equals(first[0])){response(out,405,"text/plain","GET only".getBytes(UTF8));return;}
        Map<String,String> headers=new HashMap<String,String>();int bytes=request.length();for(;;){String l=line(in,4096);bytes+=l.length();if(bytes>8192)throw new IOException("header too large");if(l.length()==0)break;int i=l.indexOf(':');if(i>0)headers.put(l.substring(0,i).toLowerCase(Locale.US),l.substring(i+1).trim());}
        URI uri=new URI(first[1]);String path=uri.getPath();Map<String,String> q=query(uri.getRawQuery());
        if("/phone/ws".equals(path)){
            if(!active||!MessageDigest.isEqual(token.getBytes(UTF8),value(q,"token").getBytes(UTF8))||!value(q,"key").matches("[a-f0-9]{32,64}")){response(out,403,"text/plain","连接已失效，请重新扫码".getBytes(UTF8));return;}
            String origin=headers.get("origin"),host=headers.get("host");if(origin!=null&&!origin.equals("http://"+host)){response(out,403,"text/plain","origin".getBytes(UTF8));return;}
            String ws=headers.get("sec-websocket-key");if(ws==null||!"13".equals(headers.get("sec-websocket-version"))||!value(headers,"upgrade").equalsIgnoreCase("websocket")){response(out,400,"text/plain","invalid websocket".getBytes(UTF8));return;}
            String key=q.get("key");if(!clients.containsKey(key)&&clients.size()>=8){response(out,429,"text/plain","too many phones".getBytes(UTF8));return;}
            String accept=base64(MessageDigest.getInstance("SHA-1").digest((ws+"258EAFA5-E914-47DA-95CA-C5AB0DC85B11").getBytes(UTF8)));
            out.write(("HTTP/1.1 101 Switching Protocols\r\nUpgrade: websocket\r\nConnection: Upgrade\r\nSec-WebSocket-Accept: "+accept+"\r\n\r\n").getBytes(UTF8));out.flush();socket.setSoTimeout(15000);
            client=new Client(key,socket,in,out);Client previous=clients.put(key,client);if(previous!=null)previous.close();client.beginWriter();emit("connect",key,null);client.read();
        }else{
            if(path==null||!path.startsWith("/phone/")||path.contains("..")||path.indexOf('\\')>=0){response(out,404,"text/plain",new byte[0]);return;}
            String name=path.substring(1);if(name.equals("phone/"))name+="index.html";
            if(!name.matches("phone/(?:assets/)?[a-zA-Z0-9_.-]+")){response(out,404,"text/plain",new byte[0]);return;}
            try(InputStream asset=listener.asset(name)){ByteArrayOutputStream data=new ByteArrayOutputStream();byte[] b=new byte[16384];int n;while((n=asset.read(b))!=-1){data.write(b,0,n);if(data.size()>6000000)throw new IOException("asset too large");}response(out,200,mime(name),data.toByteArray());}
        }
    }catch(Exception ignored){}finally{if(client!=null){if(clients.remove(client.key,client))emit("disconnect",client.key,null);client.close();}else try{socket.close();}catch(IOException ignored){}}}
    private void emit(String type,String key,JSONObject data){try{JSONObject e=new JSONObject().put("type",type).put("key",key);if(data!=null)e.put("data",data);listener.event(e);}catch(Exception ignored){}}
    private final class Client {
        final String key;final Socket socket;final InputStream in;final OutputStream out;final Object lock=new Object();volatile boolean open=true;String latest;
        Client(String k,Socket s,InputStream i,OutputStream o){key=k;socket=s;in=i;out=o;}
        void offer(String text){synchronized(lock){latest=text;lock.notifyAll();}}
        void beginWriter(){Thread t=new Thread(new Runnable(){public void run(){try{while(open){String text;synchronized(lock){while(open&&latest==null)lock.wait();if(!open)return;text=latest;latest=null;}frame(1,text.getBytes(UTF8));}}catch(Exception e){close();}}},"phone-pad-send");t.setDaemon(true);t.start();}
        synchronized void frame(int opcode,byte[] data)throws IOException{out.write(0x80|opcode);if(data.length<126)out.write(data.length);else{out.write(126);out.write(data.length>>8);out.write(data.length);}out.write(data);out.flush();}
        void read()throws Exception{while(open&&active&&clients.get(key)==this){
            int a=in.read(),b=in.read();if(a<0||b<0)return;if((a&0x70)!=0||(a&0x80)==0||(b&0x80)==0)throw new IOException("unsupported frame");
            int op=a&15,len=b&127;if(len==126)len=(readByte(in)<<8)|readByte(in);else if(len==127)throw new IOException("oversized frame");
            if(len>16384||(op>=8&&len>125))throw new IOException("oversized frame");byte[] mask=readBytes(in,4),data=readBytes(in,len);for(int i=0;i<len;i++)data[i]^=mask[i&3];
            if(op==8){try{frame(8,new byte[0]);}catch(Exception ignored){}return;}if(op==9){frame(10,data);continue;}if(op==10)continue;if(op!=1)throw new IOException("text frames only");
            if(clients.get(key)==this)emit("message",key,new JSONObject(new String(data,UTF8)));
        }}
        void close(){if(!open)return;open=false;synchronized(lock){lock.notifyAll();}try{socket.close();}catch(Exception ignored){}}
    }
    public synchronized void close(){running=false;for(Client c:clients.values())c.close();clients.clear();if(server!=null)try{server.close();}catch(Exception ignored){}workers.shutdownNow();}
    private static String value(Map<String,String> map,String key){String v=map.get(key);return v==null?"":v;}
    private static int readByte(InputStream in)throws IOException{int n=in.read();if(n<0)throw new EOFException();return n;}
    private static byte[] readBytes(InputStream in,int count)throws IOException{byte[] b=new byte[count];int at=0;while(at<count){int n=in.read(b,at,count-at);if(n<0)throw new EOFException();at+=n;}return b;}
    private static String line(InputStream in,int limit)throws IOException{ByteArrayOutputStream out=new ByteArrayOutputStream();for(int i=0;i<limit;i++){int b=in.read();if(b<0)throw new EOFException();if(b==10)return new String(out.toByteArray(),UTF8).replace("\r","");out.write(b);}throw new IOException("line too long");}
    private static Map<String,String> query(String raw)throws Exception{Map<String,String> q=new HashMap<String,String>();if(raw!=null)for(String p:raw.split("&")){int i=p.indexOf('=');if(i>0)q.put(URLDecoder.decode(p.substring(0,i),"UTF-8"),URLDecoder.decode(p.substring(i+1),"UTF-8"));}return q;}
    private static void response(OutputStream out,int status,String type,byte[] data)throws IOException{String label=status==200?"OK":status==403?"Forbidden":status==404?"Not Found":"Error";out.write(("HTTP/1.1 "+status+" "+label+"\r\nContent-Type: "+type+"\r\nContent-Length: "+data.length+"\r\nCache-Control: no-store\r\nX-Content-Type-Options: nosniff\r\nConnection: close\r\n\r\n").getBytes(UTF8));out.write(data);out.flush();}
    private static String mime(String n){return n.endsWith(".js")?"text/javascript; charset=utf-8":n.endsWith(".css")?"text/css; charset=utf-8":n.endsWith(".html")?"text/html; charset=utf-8":n.endsWith(".svg")?"image/svg+xml":n.endsWith(".ttf")?"font/ttf":"application/octet-stream";}
    static String address()throws Exception{List<String> fallback=new ArrayList<String>();Enumeration<NetworkInterface> interfaces=NetworkInterface.getNetworkInterfaces();while(interfaces.hasMoreElements()){NetworkInterface ni=interfaces.nextElement();if(!ni.isUp()||ni.isLoopback()||ni.getName().startsWith("tun")||ni.getName().startsWith("utun"))continue;Enumeration<InetAddress> ips=ni.getInetAddresses();while(ips.hasMoreElements()){InetAddress ip=ips.nextElement();if(ip instanceof Inet4Address&&ip.isSiteLocalAddress()){if(ni.getName().matches("wlan.*|eth.*|en0"))return ip.getHostAddress();fallback.add(ip.getHostAddress());}}}return fallback.isEmpty()?null:fallback.get(0);}
    private static String randomHex(int n){byte[] b=new byte[n];new SecureRandom().nextBytes(b);StringBuilder s=new StringBuilder();for(byte v:b)s.append(String.format(Locale.US,"%02x",v&255));return s.toString();}
    private static String base64(byte[] b){String alphabet="ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/";StringBuilder s=new StringBuilder();for(int i=0;i<b.length;i+=3){int n=(b[i]&255)<<16;if(i+1<b.length)n|=(b[i+1]&255)<<8;if(i+2<b.length)n|=b[i+2]&255;s.append(alphabet.charAt(n>>18&63)).append(alphabet.charAt(n>>12&63)).append(i+1<b.length?alphabet.charAt(n>>6&63):'=').append(i+2<b.length?alphabet.charAt(n&63):'=');}return s.toString();}
}
