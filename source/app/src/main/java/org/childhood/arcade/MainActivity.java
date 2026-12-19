package org.childhood.arcade;

import android.app.Activity;
import android.content.Intent;
import android.content.ActivityNotFoundException;
import android.hardware.input.InputManager;
import android.media.AudioManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.AtomicFile;
import android.util.Base64;
import android.view.InputDevice;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.webkit.JavascriptInterface;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Toast;
import android.widget.FrameLayout;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.*;
import java.util.HashMap;

public class MainActivity extends Activity implements InputManager.InputDeviceListener {
    private WebView web;
    private PhonePadServer phonePad;
    private NativeNes nativeNes;
    private volatile ArcadeDisplay arcadeDisplay;
    private Runnable unwatchAudio;
    private volatile boolean startBusy=false,startCancelled=false;
    private volatile String startResult="{}";
    private int startTicket=0;
    private final Object startLock=new Object();
    private boolean activityResumed;
    private final Handler mainHandler=new Handler(Looper.getMainLooper());
    private final Runnable createDelayedContent=new Runnable(){public void run(){
        if(arcadeDisplay!=null&&!isFinishing()&&!isDestroyed()){
            arcadeDisplay.refresh();
            createArcadeContent();
        }
    }};
    HallResources resources;
    private UsbPackageBrowser usbBrowser;
    private ValueCallback<Uri[]> chooser;
    private String pendingBackup;
    private boolean fallbackPackActive;
    private boolean fallbackBackupActive;
    private boolean fallbackFileActive;
    private boolean backupPickerPending,backupFileReading;
    private boolean fallbackBackupPickerActive;
    private InputManager inputs;
    private LibraryJobs libraryJobs;
    private volatile String importedCheck="{\"phase\":\"idle\"}";
    private final java.util.concurrent.atomic.AtomicBoolean importedChecking=new java.util.concurrent.atomic.AtomicBoolean();
    private final UpdateCheck updateChecks=new UpdateCheck();
    private final HashMap<Integer, boolean[]> axes = new HashMap<Integer, boolean[]>();
    private final HashMap<Integer, float[]> sentAxes = new HashMap<Integer, float[]>();
    private final HashMap<Integer, boolean[]> triggers=new HashMap<Integer, boolean[]>();
    private final HashMap<Integer, float[]> rawAxes = new HashMap<Integer, float[]>();
    private volatile JSONObject controllerConfig=new JSONObject();
    private final HashMap<Integer, Integer> players = new HashMap<Integer, Integer>();
    private File storeDir;
    private final Object storeLock = new Object();
    private AtomicStoreBatch restoreBatch;
    private static final int PICK_FILE=10, EXPORT_FILE=11, PICK_PACK=12, PICK_BACKUP=13;

    @Override public void onCreate(Bundle saved) {
        super.onCreate(saved);
        HallUpdates.configureTls(this);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        setVolumeControlStream(AudioManager.STREAM_MUSIC);
        hideSystemUI();
        storeDir=new File(getFilesDir(),"store");
        File recovery=new File(getFilesDir(),"store.previous");
        if(!storeDir.exists()&&recovery.exists())recovery.renameTo(storeDir);
        storeDir.mkdirs();restoreBatch=new AtomicStoreBatch(storeDir);
        resources=new HallResources(this);usbBrowser=new UsbPackageBrowser(this);libraryJobs=new LibraryJobs(this,resources,usbBrowser);
        WebView.setWebContentsDebuggingEnabled(false);
        getSharedPreferences("deployment",0).edit().putBoolean("page_loaded",false).remove("health").remove("health_at").apply();
        arcadeDisplay=new ArcadeDisplay(this);
        if(arcadeDisplay.awaitingExternalWindow()){
            // Give the external window time to become available before creating its WebView.
            mainHandler.postDelayed(createDelayedContent,1000);
        }else createArcadeContent();
    }

    private void createArcadeContent(){
        web=new WebView(arcadeDisplay.contentContext());
        WebSettings settings=web.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setUseWideViewPort(true);
        settings.setDomStorageEnabled(true);
        settings.setDatabaseEnabled(true);
        settings.setAllowFileAccess(true);
        settings.setAllowContentAccess(true);
        settings.setAllowFileAccessFromFileURLs(false);
        settings.setAllowUniversalAccessFromFileURLs(false);
        settings.setMediaPlaybackRequiresUserGesture(false);
        settings.setTextZoom(100);
        web.setBackgroundColor(0x00000000);
        web.addJavascriptInterface(new Bridge(),"NativeArcade");
        web.setWebViewClient(new WebViewClient(){
            @Override public boolean shouldOverrideUrlLoading(WebView v,String url){return !(url.startsWith("file:///android_asset/")||url.startsWith("https://appassets.androidplatform.net/assets/"));}
            @Override public WebResourceResponse shouldInterceptRequest(WebView v,WebResourceRequest request){
                String address=request.getUrl().toString();
                if(address.startsWith("https://appassets.androidplatform.net/assets/")){
                    String asset=request.getUrl().getPath().substring("/assets/".length());
                    if(asset.contains("..")||asset.startsWith("/"))return new WebResourceResponse("text/plain","UTF-8",new ByteArrayInputStream(new byte[0]));
                    if(asset.matches("(?:user-art|packed-art)/[a-f0-9]{64}\\.(?:png|jpg|webp)")){
                        String name=asset.substring(asset.indexOf('/')+1),type=name.endsWith(".png")?"image/png":name.endsWith(".webp")?"image/webp":"image/jpeg";
                        try{File image=asset.startsWith("user-art/")?new File(getFilesDir(),"library-covers/"+name):resources.resolve(name.substring(0,64));if(image!=null&&image.isFile())return new WebResourceResponse(type,null,new FileInputStream(image));}catch(Exception ignored){}
                        return new WebResourceResponse("text/plain","UTF-8",404,"Not Found",null,new ByteArrayInputStream(new byte[0]));
                    }
                    String mime=asset.endsWith(".js")?"text/javascript":asset.endsWith(".css")?"text/css":asset.endsWith(".html")?"text/html":asset.endsWith(".wasm")?"application/wasm":asset.endsWith(".svg")?"image/svg+xml":asset.endsWith(".png")?"image/png":asset.endsWith(".ttf")?"font/ttf":"application/octet-stream";
                    try{return new WebResourceResponse(mime,(mime.startsWith("text/")?"UTF-8":null),getAssets().open(asset));}catch(IOException e){return new WebResourceResponse("text/plain","UTF-8",404,"Not Found",null,new ByteArrayInputStream(new byte[0]));}
                }
                String scheme=request.getUrl().getScheme();
                if("http".equals(scheme)||"https".equals(scheme))return new WebResourceResponse("text/plain","UTF-8",new ByteArrayInputStream(new byte[0]));
                return null;
            }
            @Override public void onPageFinished(final WebView v,String url){
                hideSystemUI();
                if (!url.equals("https://appassets.androidplatform.net/assets/index.html")) return;
                announceControllers();
                getSharedPreferences("deployment",0).edit().putBoolean("page_loaded",true).apply();
                final Runnable ready=new Runnable(){public void run(){if(web==v&&arcadeDisplay!=null)arcadeDisplay.contentReady();}};
                if(Build.VERSION.SDK_INT>=23){
                    v.postVisualStateCallback(0,new WebView.VisualStateCallback(){
                        @Override public void onComplete(long requestId){ready.run();}
                    });
                }else v.post(ready);
            }
        });
        web.setWebChromeClient(new WebChromeClient(){
            @Override public boolean onShowFileChooser(WebView v,ValueCallback<Uri[]> callback,FileChooserParams params){
                if(chooser!=null)chooser.onReceiveValue(null);
                chooser=callback;
                Intent intent=new Intent(Intent.ACTION_OPEN_DOCUMENT);
                intent.addCategory(Intent.CATEGORY_OPENABLE);intent.setType("*/*");
                intent.putExtra(Intent.EXTRA_ALLOW_MULTIPLE,params.getMode()==FileChooserParams.MODE_OPEN_MULTIPLE);
                fallbackFileActive=false;try{startActivityForResult(intent,PICK_FILE);}catch(ActivityNotFoundException e){fallbackFileActive=true;new LegacyBackupPicker(MainActivity.this).start();}
                return true;
            }
        });
        FrameLayout root=new FrameLayout(arcadeDisplay.contentContext());root.setBackgroundColor(0xff100f0c);
        root.addView(web,new FrameLayout.LayoutParams(-1,-1));
        nativeNes=new NativeNes(this,root);
        arcadeDisplay.setContent(root);
        nativeNes.preferHdmi(arcadeDisplay.isExternal());
        unwatchAudio=HdmiAudio.watch(this,new Runnable(){public void run(){
            if(arcadeDisplay!=null){
                if(arcadeDisplay.isExternal())nativeNes.audioOutputsChanged();
                arcadeDisplay.audioDevicesChanged();
            }
        }});
        web.loadUrl("https://appassets.androidplatform.net/assets/index.html");
        web.post(new Runnable(){public void run(){if(web==null)return;
            web.evaluateJavascript("(function(){var a=window.Arcade;return {title:document.title,ready:!!a,state:a?a.getState():null,catalogCount:window.GAME_CATALOG?window.GAME_CATALOG.length:0,visible:document.visibilityState,viewport:{width:innerWidth,height:innerHeight,dpr:devicePixelRatio,scale:window.visualViewport?window.visualViewport.scale:1}};})()",new ValueCallback<String>(){public void onReceiveValue(String value){getSharedPreferences("deployment",0).edit().putString("health",value).putLong("health_at",android.os.SystemClock.elapsedRealtime()).apply();}});
            web.postDelayed(this,1000);
        }});
        inputs=(InputManager)getSystemService(INPUT_SERVICE);inputs.registerInputDeviceListener(this,null);
    }
    @Override public void onRequestPermissionsResult(int request,String[] permissions,int[] results){super.onRequestPermissionsResult(request,permissions,results);if(request==UsbPackageBrowser.PERMISSION)usbBrowser.permissionResult(results.length>0&&results[0]==android.content.pm.PackageManager.PERMISSION_GRANTED);if(request==LegacyPackPicker.PERMISSION)new LegacyPackPicker(this).permissionResult(results.length>0&&results[0]==android.content.pm.PackageManager.PERMISSION_GRANTED);if(request==LegacyBackupExporter.PERMISSION)new LegacyBackupExporter(this).permissionResult(results.length>0&&results[0]==android.content.pm.PackageManager.PERMISSION_GRANTED);if(request==LegacyBackupPicker.PERMISSION)new LegacyBackupPicker(this).permissionResult(results.length>0&&results[0]==android.content.pm.PackageManager.PERMISSION_GRANTED);}
    void legacyFileFinished(Uri uri){if(backupPickerPending){selectedBackup(uri);return;}if(chooser!=null){chooser.onReceiveValue(uri==null?null:new Uri[]{uri});chooser=null;}}
    void legacyFileFailed(String reason){if(backupPickerPending){backupFileResult("failed",reason);return;}legacyFileFinished(null);Toast.makeText(this,reason,Toast.LENGTH_LONG).show();}
    private synchronized boolean chooseBackupFile(){
        if(backupPickerPending)return false;
        backupPickerPending=true;backupFileReading=false;fallbackBackupPickerActive=false;
        runOnUiThread(new Runnable(){public void run(){
            Intent intent=new Intent(Intent.ACTION_OPEN_DOCUMENT);intent.addCategory(Intent.CATEGORY_OPENABLE);intent.setType("application/json");
            try{startActivityForResult(intent,PICK_BACKUP);}
            catch(ActivityNotFoundException absent){if(Build.VERSION.SDK_INT>=29)backupFileResult("failed","电视没有可用的文件选择器，暂时无法选择备份；请配置兼容的系统文件选择器后重试");else{fallbackBackupPickerActive=true;new LegacyBackupPicker(MainActivity.this).start();}}
            catch(Exception e){backupFileResult("failed","无法打开备份文件选择，请检查系统权限后重试");}
        }});return true;
    }
    private synchronized void selectedBackup(final Uri uri){
        if(!backupPickerPending||backupFileReading)return;
        if(uri==null){backupFileResult("cancelled","");return;}
        backupFileReading=true;
        new Thread(new Runnable(){public void run(){
            try(InputStream in=getContentResolver().openInputStream(uri)){
                backupFilePart("begin","");
                BackupImportFile.transfer(in,BackupImportFile.MAX_BYTES,new BackupImportFile.ChunkSink(){public void chunk(String part)throws IOException{backupFilePart("chunk",part);}});
                backupFilePart("complete","");
                synchronized(MainActivity.this){backupPickerPending=false;backupFileReading=false;}
            }
            catch(IOException e){backupFileResult("failed",e.getMessage()==null?"备份文件无法读取":e.getMessage());}
            catch(Exception e){backupFileResult("failed","备份文件无法读取，请检查读取权限后重试");}
        }},"backup-file-read").start();
    }
    private void backupFilePart(String phase,String text)throws IOException{
        final String script;
        try{script="(function(){return !!(window.Arcade&&Arcade.backupFilePart("+new JSONObject().put("phase",phase).put("text",text).toString().replace(String.valueOf((char)0x2028),"\\u2028").replace(String.valueOf((char)0x2029),"\\u2029")+"));})()";}catch(Exception e){throw new IOException("备份内容无法传送");}
        final java.util.concurrent.CountDownLatch done=new java.util.concurrent.CountDownLatch(1);final boolean[] accepted={false};
        runOnUiThread(new Runnable(){public void run(){if(web==null||isFinishing()){done.countDown();return;}web.evaluateJavascript(script,new ValueCallback<String>(){public void onReceiveValue(String result){accepted[0]="true".equals(result);done.countDown();}});}});
        try{if(!done.await(30,java.util.concurrent.TimeUnit.SECONDS)||!accepted[0])throw new IOException("备份读取没有完成，请重试");}catch(InterruptedException e){Thread.currentThread().interrupt();throw new IOException("备份读取已停止");}
    }
    private synchronized void backupFileResult(String phase,String value){
        if(!backupPickerPending)return;backupPickerPending=false;backupFileReading=false;
        try{JSONObject result=new JSONObject().put("phase",phase).put(phase.equals("selected")?"text":"message",value);js("Arcade.backupFileResult("+result.toString().replace(String.valueOf((char)0x2028),"\\u2028").replace(String.valueOf((char)0x2029),"\\u2029")+")");}catch(Exception ignored){}
    }
    String legacyBackupData(){return pendingBackup;}
    void legacyBackupFinished(boolean ok){pendingBackup=null;js("Arcade.backupResult("+ok+")");if(!ok)Toast.makeText(this,"备份未保存，请检查存储权限和空间",Toast.LENGTH_LONG).show();}
    private void hideSystemUI(){hideSystemUI(getWindow());}
    static void hideSystemUI(Window window){window.getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_FULLSCREEN|View.SYSTEM_UI_FLAG_HIDE_NAVIGATION|View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY|View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN|View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION|View.SYSTEM_UI_FLAG_LAYOUT_STABLE);}
    private void js(final String value){if(web!=null)web.post(new Runnable(){public void run(){if(web!=null)web.evaluateJavascript("if(window.Arcade){"+value+"}",null);}});}
    void onArcadeFocusLost(){js("Arcade.lifecyclePause()");}
    void releaseExternalInput(){
        clearDirections();
        js("Arcade.engine.releaseAll()");
    }
    void pauseForDisplayChange(){
        pauseArcade();
    }
    void prepareWebViewForDisplayChange(){
        // The hardware compositor can retain a stale density after moving between displays.
        if(web!=null)web.setLayerType(View.LAYER_TYPE_SOFTWARE,null);
    }
    private void pauseArcade(){
        synchronized(startLock){
            if(startBusy)startCancelled=true;
            else if(nativeNes!=null)nativeNes.pause();
        }
        clearDirections();
        onArcadeFocusLost();
    }
    private void clearDirections(){axes.clear();sentAxes.clear();triggers.clear();}
    void displayStatusChanged(boolean external){
        if(nativeNes!=null)nativeNes.preferHdmi(external);
        js("Arcade.displayChanged&&Arcade.displayChanged()");
    }
    private boolean showingExternally(){return arcadeDisplay!=null&&arcadeDisplay.isExternal();}
    @Override public void onWindowFocusChanged(boolean focused){
        super.onWindowFocusChanged(focused);
        if(focused){
            hideSystemUI();
            if(arcadeDisplay!=null)arcadeDisplay.refresh();
        }else if(!showingExternally())onArcadeFocusLost();
    }
    @Override protected void onPause(){
        synchronized(startLock){activityResumed=false;}
        pauseArcade();
        super.onPause();
        if(phonePad!=null)phonePad.setActive(false);
    }
    @Override protected void onResume(){super.onResume();if(phonePad!=null)phonePad.setActive(true);synchronized(startLock){activityResumed=true;}if(arcadeDisplay!=null)arcadeDisplay.refresh();if(web!=null)js("Arcade.updateResumed&&Arcade.updateResumed()");}
    @Override protected void onDestroy(){
        synchronized(storeLock){if(restoreBatch!=null)restoreBatch.abort();}
        if(phonePad!=null){phonePad.close();phonePad=null;}
        mainHandler.removeCallbacks(createDelayedContent);
        if(unwatchAudio!=null)unwatchAudio.run();
        if(arcadeDisplay!=null){arcadeDisplay.close();arcadeDisplay=null;}
        if(libraryJobs!=null)libraryJobs.close();
        updateChecks.close();
        if(usbBrowser!=null)usbBrowser.close();if(resources!=null)resources.cancel();if(startBusy)startCancelled=true;else if(nativeNes!=null)nativeNes.close();if(inputs!=null)inputs.unregisterInputDeviceListener(this);if(web!=null){web.removeJavascriptInterface("NativeArcade");web.destroy();web=null;}super.onDestroy();
    }
    private boolean gamepad(KeyEvent event){InputDevice d=event.getDevice();int sources=d==null?0:d.getSources();int key=event.getKeyCode();return ControllerCompatibility.isGamepad(event.getSource(),sources,key,event.getDeviceId());}
    private final java.util.HashMap<Integer,String> announcedControllerKeys=new java.util.HashMap<Integer,String>();
    private void announceControllers(){for(int id:InputDevice.getDeviceIds()){InputDevice d=InputDevice.getDevice(id);if(d!=null&&ControllerCompatibility.hasPadSource(d.getSources())){int p=player(id);String key=controllerKey(id);if(!key.equals(announcedControllerKeys.get(id))){announcedControllerKeys.put(id,key);js("Arcade.nativeRegister("+id+","+p+","+JSONObject.quote(key)+")");}}}}
    private String rawControllerKey(InputDevice device){return device.getName()+" ["+device.getDescriptor()+"]";}
    private String controllerKey(int id){
        InputDevice device=InputDevice.getDevice(id);if(device==null)return "安卓输入设备 "+id;
        String raw=rawControllerKey(device);if(!ControllerCompatibility.hasPadSource(device.getSources()))return raw;
        JSONObject profiles=controllerConfig.optJSONObject("deviceInputs"),roles=controllerConfig.optJSONObject("deviceRoles");if(roles!=null&&roles.has(raw))return raw;if(profiles==null)profiles=new JSONObject();
        java.util.ArrayList<String> learned=new java.util.ArrayList<String>(),siblings=new java.util.ArrayList<String>(),active=new java.util.ArrayList<String>();
        java.util.Iterator<String> keys=profiles.keys();while(keys.hasNext())learned.add(keys.next());if(roles!=null){keys=roles.keys();while(keys.hasNext()){String roleKey=keys.next();if(!learned.contains(roleKey))learned.add(roleKey);}}
        for(int otherId:InputDevice.getDeviceIds()){
            InputDevice other=InputDevice.getDevice(otherId);if(other==null)continue;
            if(ControllerCompatibility.hasPadSource(other.getSources()))active.add(rawControllerKey(other));
            else if(device.getVendorId()!=0&&device.getVendorId()==other.getVendorId()&&device.getProductId()==other.getProductId()&&device.getName().equals(other.getName()))siblings.add(rawControllerKey(other));
        }
        return ControllerCompatibility.reconnectKey(raw,learned.toArray(new String[0]),siblings.toArray(new String[0]),active.toArray(new String[0]));
    }
    private boolean hallOnly(int id){JSONObject roles=controllerConfig.optJSONObject("deviceRoles");return roles!=null&&"hall".equals(roles.optString(controllerKey(id)));}
    private int registerController(int id,int value){
        players.put(id,value);String key=controllerKey(id);
        if(!key.equals(announcedControllerKeys.get(id))){announcedControllerKeys.put(id,key);js("Arcade.nativeRegister("+id+","+value+","+JSONObject.quote(key)+")");}
        return value;
    }
    private int player(int id){
        // Even keyboard-source interfaces need their stable identity announced before key forwarding.
        if(hallOnly(id))return registerController(id,0);
        JSONObject effective=controllerConfig.optJSONObject("effectiveDevices");if(effective!=null&&effective.has(controllerKey(id)))return registerController(id,effective.optInt(controllerKey(id),0));
        Integer existing=players.get(id);if(existing!=null&&existing>0)return registerController(id,existing);
        return registerController(id,!players.containsValue(1)?1:!players.containsValue(2)?2:!players.containsValue(3)?3:!players.containsValue(4)?4:0);
    }
    @Override public boolean dispatchKeyEvent(KeyEvent e){
        if(showingExternally()&&arcadeDisplay.handlePhoneKey(e,gamepad(e)))return true;
        return handleArcadeKey(e)||super.dispatchKeyEvent(e);
    }
    boolean handleArcadeKey(KeyEvent e){
        int c=e.getKeyCode();
        if(c==KeyEvent.KEYCODE_VOLUME_UP||c==KeyEvent.KEYCODE_VOLUME_DOWN||c==KeyEvent.KEYCODE_VOLUME_MUTE)return false;
        boolean handle=c==4||c==19||c==20||c==21||c==22||c==23||c==66||c==82||c==96||c==97||c==99||c==100||c==108||c==109||c==110||c==102||c==103||c==104||c==105||c==106||c==107||gamepad(e);
        if(handle&&(e.getAction()==KeyEvent.ACTION_DOWN||e.getAction()==KeyEvent.ACTION_UP)){
            boolean pad=gamepad(e);int p=pad?player(e.getDeviceId()):1;
            // Route all gameplay input through the shared remapping/combination router.
            js("Arcade.nativeKey("+c+","+(e.getAction()==KeyEvent.ACTION_DOWN)+","+e.getDeviceId()+","+gamepad(e)+","+(e.getRepeatCount()>0)+")");return true;
        }
        return false;
    }
    // WebView consumes joystick motion before Activity.onGenericMotionEvent.
    // Intercept at dispatch so hats/sticks follow the same native path as buttons.
    @Override public boolean dispatchGenericMotionEvent(MotionEvent e){
        return handleArcadeMotion(e)||super.dispatchGenericMotionEvent(e);
    }
    boolean handleArcadeMotion(MotionEvent e){
        if((e.getSource()&InputDevice.SOURCE_JOYSTICK)==InputDevice.SOURCE_JOYSTICK&&e.getAction()==MotionEvent.ACTION_MOVE){
            // Preserve digital hats, but suppress noisy analog rest values before merging.
            boolean[] old=axes.get(e.getDeviceId());if(old==null)old=new boolean[4];
            int p=player(e.getDeviceId());
            if(hallOnly(e.getDeviceId())){
                boolean[] now=ControllerDirections.update(e.getAxisValue(MotionEvent.AXIS_HAT_X),e.getAxisValue(MotionEvent.AXIS_HAT_Y),0,0,old);
                for(int i=0;i<4;i++)if(now[i]!=old[i])js("Arcade.nativeKey("+(19+i)+","+now[i]+","+e.getDeviceId()+",true,false)");axes.put(e.getDeviceId(),now);
                float[] values={e.getAxisValue(MotionEvent.AXIS_X),e.getAxisValue(MotionEvent.AXIS_Y)},sent=sentAxes.get(e.getDeviceId());if(sent==null)sent=new float[]{Float.NaN,Float.NaN};for(int i=0;i<2;i++)if(Float.isNaN(sent[i])||Math.abs(values[i]-sent[i])>=.025f){sent[i]=values[i];js("Arcade.nativeAxis("+i+","+values[i]+","+e.getDeviceId()+")");}sentAxes.put(e.getDeviceId(),sent);return true;
            }
            JSONObject assigned=controllerConfig.optJSONObject("effectiveDevices");if(assigned!=null)p=assigned.optInt(controllerKey(e.getDeviceId()),p);
            float[] values={e.getAxisValue(MotionEvent.AXIS_X),e.getAxisValue(MotionEvent.AXIS_Y),e.getAxisValue(MotionEvent.AXIS_Z),e.getAxisValue(MotionEvent.AXIS_RZ)};
            synchronized(rawAxes){rawAxes.put(e.getDeviceId(),values.clone());}
            JSONObject calibrations=controllerConfig.optJSONObject("calibration"),cal=calibrations==null?null:calibrations.optJSONObject(String.valueOf(p));JSONArray center=cal==null?null:cal.optJSONArray("center");if(cal!=null&&!cal.optString("device").equals(controllerKey(e.getDeviceId())))center=null;
            for(int i=0;i<values.length;i++)values[i]=ControllerDirections.normalized(values[i],center==null?0:(float)center.optDouble(i,0));
            boolean[] now=ControllerDirections.update(e.getAxisValue(MotionEvent.AXIS_HAT_X),e.getAxisValue(MotionEvent.AXIS_HAT_Y),0,0,old);
            for(int i=0;i<4;i++)if(now[i]!=old[i]){js("Arcade.nativeKey("+(19+i)+","+now[i]+","+e.getDeviceId()+",true,false)");}
            float[] sent=sentAxes.get(e.getDeviceId());if(sent==null)sent=new float[]{Float.NaN,Float.NaN,Float.NaN,Float.NaN};for(int i=0;i<4;i++)if(Float.isNaN(sent[i])||Math.abs(values[i]-sent[i])>=.025f){sent[i]=values[i];js("Arcade.nativeAxis("+i+","+values[i]+","+e.getDeviceId()+")");}sentAxes.put(e.getDeviceId(),sent);
            boolean[] previousTriggers=triggers.get(e.getDeviceId());if(previousTriggers==null)previousTriggers=new boolean[2];boolean[] nextTriggers={Math.max(e.getAxisValue(MotionEvent.AXIS_LTRIGGER),e.getAxisValue(MotionEvent.AXIS_BRAKE))>.5f,Math.max(e.getAxisValue(MotionEvent.AXIS_RTRIGGER),e.getAxisValue(MotionEvent.AXIS_GAS))>.5f};for(int i=0;i<2;i++)if(nextTriggers[i]!=previousTriggers[i])js("Arcade.nativeKey("+(104+i)+","+nextTriggers[i]+","+e.getDeviceId()+",true,false)");triggers.put(e.getDeviceId(),nextTriggers);axes.put(e.getDeviceId(),now);return true;
        }
        return false;
    }
    @Override public void onInputDeviceAdded(int id){announceControllers();}
    @Override public void onInputDeviceChanged(int id){announceControllers();}
    @Override public void onInputDeviceRemoved(int id){String key=announcedControllerKeys.remove(id);axes.remove(id);sentAxes.remove(id);triggers.remove(id);synchronized(rawAxes){rawAxes.remove(id);}Integer p=players.remove(id);if(p!=null&&p>0&&!announcedControllerKeys.containsValue(key)&&nativeNes!=null&&nativeNes.isRunning())nativeNes.pause();js("Arcade.nativeDisconnected("+id+")");}
    @Override protected void onActivityResult(int request,int result,Intent data){
        super.onActivityResult(request,result,data);if(request==UsbPackageBrowser.TREE||request==UsbPackageBrowser.ALL_FILES)usbBrowser.result(request,result,data);
        if(request==43||request==44)HallUpdates.result(this,request,result,data);
        if(request==PICK_BACKUP){if(!fallbackBackupPickerActive)selectedBackup(result==RESULT_OK&&data!=null?data.getData():null);return;}
        if(request==PICK_PACK&&!fallbackPackActive){if(result==RESULT_OK&&data!=null&&data.getData()!=null)resources.prepare(data.getData());else resources.cancel();}
        if(request==PICK_FILE&&!fallbackFileActive&&chooser!=null){Uri[] uris=null;if(result==RESULT_OK&&data!=null){if(data.getClipData()!=null){int n=data.getClipData().getItemCount();uris=new Uri[n];for(int i=0;i<n;i++)uris[i]=data.getClipData().getItemAt(i).getUri();}else if(data.getData()!=null)uris=new Uri[]{data.getData()};}chooser.onReceiveValue(uris);chooser=null;}
        if(request==EXPORT_FILE&&!fallbackBackupActive){boolean ok=false;if(result==RESULT_OK&&data!=null&&data.getData()!=null&&pendingBackup!=null){try(OutputStream out=getContentResolver().openOutputStream(data.getData())){if(out==null)throw new IOException("备份位置无法写入");Utf8Streams.write(out,pendingBackup);ok=true;}catch(Exception ignored){}}pendingBackup=null;js("Arcade.backupResult("+ok+")");}
    }
    private File keyFile(File dir,String key)throws IOException {if(key==null||!key.matches("[a-z0-9:_-]{1,160}"))throw new IOException("Invalid key");return new File(dir,key+".json");}
    private byte[] readAll(InputStream in,int max)throws IOException{try{ByteArrayOutputStream out=new ByteArrayOutputStream();byte[] buf=new byte[8192];int n;while((n=in.read(buf))!=-1){if(out.size()+n>max)throw new IOException("Data too large");out.write(buf,0,n);}return out.toByteArray();}finally{in.close();}}
    private void atomicWrite(File f,String value)throws IOException {AtomicFile a=new AtomicFile(f);FileOutputStream out=null;try{out=a.startWrite();Utf8Streams.write(out,value);a.finishWrite(out);}catch(IOException e){if(out!=null)a.failWrite(out);throw e;}}
    private void deleteTree(File file){if(file.isDirectory()){File[] children=file.listFiles();if(children!=null)for(File child:children)deleteTree(child);}file.delete();}
    public class Bridge {
        @JavascriptInterface public String displayStatus(){ArcadeDisplay display=arcadeDisplay;return display==null?"{}":display.status();}
        @JavascriptInterface public void preferExternalDisplay(final boolean enabled){
            runOnUiThread(new Runnable(){public void run(){if(arcadeDisplay!=null)arcadeDisplay.setPreferExternal(enabled);}});
        }
        @JavascriptInterface public String platformInfo(){try{return new JSONObject().put("api",android.os.Build.VERSION.SDK_INT).put("version",getPackageManager().getPackageInfo(getPackageName(),0).versionName).put("versionCode",getPackageManager().getPackageInfo(getPackageName(),0).versionCode).put("model",android.os.Build.MANUFACTURER+" "+android.os.Build.MODEL).put("android",android.os.Build.VERSION.RELEASE).put("abi",android.os.Build.CPU_ABI).toString();}catch(Exception ignored){return "{}";}}
        @JavascriptInterface public synchronized String phoneStart(){try{if(phonePad==null)phonePad=new PhonePadServer(new PhonePadServer.Listener(){public void event(JSONObject event){js("Arcade.phoneEvent("+event.toString().replace("\u2028","\\u2028").replace("\u2029","\\u2029")+")");}public InputStream asset(String name)throws IOException{return getAssets().open(name);}});return phonePad.start().toString();}catch(Exception e){try{return new JSONObject().put("error",e.getMessage()==null?"手机连接服务未就绪":e.getMessage()).toString();}catch(Exception ignored){return "{}";}}}
        @JavascriptInterface public void phoneSend(String key,String text){if(phonePad!=null)phonePad.send(key,text);}
        @JavascriptInterface public void configureControllers(String json){try{controllerConfig=new JSONObject(json);runOnUiThread(new Runnable(){public void run(){axes.clear();sentAxes.clear();for(Integer id:players.keySet())if(hallOnly(id))players.put(id,0);announceControllers();}});}catch(Exception ignored){}}
        @JavascriptInterface public String controllerSnapshot(){JSONArray rows=new JSONArray();synchronized(rawAxes){for(Integer id:rawAxes.keySet())try{if(hallOnly(id))continue;JSONArray a=new JSONArray();for(float v:rawAxes.get(id))a.put(v);rows.put(new JSONObject().put("id",id).put("key",controllerKey(id)).put("player",players.containsKey(id)?players.get(id):1).put("axes",a));}catch(Exception ignored){}}return rows.toString();}
        @JavascriptInterface public String beginGamesScan(){return usbBrowser.scanGames();}
        @JavascriptInterface public String gamesScanStatus(int page,String filter){return usbBrowser.gamesStatus(page,filter);}
        @JavascriptInterface public String stopGamesScan(){return usbBrowser.stopGames();}
        @JavascriptInterface public String beginLibraryJob(String operation,String payload){try{if(startBusy||nativeNes.isRunning())return "{\"error\":\"请先退出游戏，再管理资源\"}";return libraryJobs.begin(operation,payload);}catch(Exception e){try{return new JSONObject().put("error",e.getMessage()).toString();}catch(Exception ignored){return "{\"error\":\"游戏库操作无法开始\"}";}}}
        @JavascriptInterface public String libraryJobStatus(String ticket){return libraryJobs.status(ticket);}
        @JavascriptInterface public void cancelLibraryJob(String ticket){libraryJobs.cancel(ticket);}
        @JavascriptInterface public String beginUsbScan(){return usbBrowser.scanPacks();}
        @JavascriptInterface public String usbScanStatus(){return usbBrowser.status();}
        @JavascriptInterface public String browseUsbDirectory(String token){return usbBrowser.browse(token);}
        @JavascriptInterface public String selectUsbPack(String token){return usbBrowser.select(token);}
        @JavascriptInterface public void requestUsbAccess(String mode){usbBrowser.request(mode);}
        @JavascriptInterface public String beginCommitPackImport(){return resources.beginCommit();}
        @JavascriptInterface public String resourceState(){try{return resources.state();}catch(Exception e){return "{}";}}
        @JavascriptInterface public String resourceVersion(){try{return resources.version();}catch(Exception e){return "";}}
        @JavascriptInterface public String resourcePresence(String json){try{return resources.presence(json);}catch(Exception e){return "{}";}}
        @JavascriptInterface public String importedGames(){try{return resources.games().toString();}catch(Exception e){return "[]";}}
        @JavascriptInterface public String readPacked(String hash){try{if(!hash.matches("[a-f0-9]{64}"))return null;File f=resources.resolve(hash);if(f!=null)return Base64.encodeToString(readAll(new FileInputStream(f),8*1024*1024),Base64.NO_WRAP);for(String key:new String[]{"packed:"+hash,"rom:"+hash}){String text=readStore(key);if(text!=null){Object value=new org.json.JSONTokener(text).nextValue();if(value instanceof String)return (String)value;}}return null;}catch(Exception e){return null;}}
        @JavascriptInterface public boolean chooseBackupFile(){return MainActivity.this.chooseBackupFile();}
        @JavascriptInterface public String beginPackImport(){resources.waiting();runOnUiThread(new Runnable(){public void run(){Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.addCategory(Intent.CATEGORY_OPENABLE);i.setType("application/zip");fallbackPackActive=false;try{startActivityForResult(i,PICK_PACK);}catch(ActivityNotFoundException e){fallbackPackActive=true;new LegacyPackPicker(MainActivity.this).start();}}});return resources.status();}
        @JavascriptInterface public String beginResourceUpdate(final String json){resources.waiting();new Thread(new Runnable(){public void run(){File zip=new File(getCacheDir(),"download-resources.zip");try{JSONObject r=new JSONObject(json);long bytes=r.getLong("bytes");if(bytes<1||bytes>2147483647L||getCacheDir().getUsableSpace()<bytes*2+10485760)throw new IOException("本机剩余空间不足");resources.downloading(0,bytes);long received=HallUpdates.downloadFile(r.getString("url"),zip,bytes,new HallUpdates.Progress(){public void received(long n,long total){resources.downloading(n,total);}});if(received!=bytes||!HallUpdates.fileDigest(zip).equals(r.getString("sha256")))throw new IOException("资源下载校验失败");resources.prepare(Uri.fromFile(zip));}catch(Exception e){zip.delete();resources.fail(e.getMessage());}}},"resource-download").start();return resources.status();}
        @JavascriptInterface public String packImportStatus(){return resources.status();}
        @JavascriptInterface public String commitPackImport(){return resources.commit();}
        @JavascriptInterface public void cancelPackImport(){resources.cancel();}
        @JavascriptInterface public void setSmoothing(boolean value){nativeNes.setSmoothing(value);}
        @JavascriptInterface public void setVideoFilter(String value){nativeNes.setVideoFilter(value);}
        @JavascriptInterface public String beginUpdateCheck(String url){try{return updateChecks.begin(url);}catch(Exception e){return "{\"error\":\"暂时无法检查更新，请重试\"}";}}
        @JavascriptInterface public String pollUpdateCheck(String ticket){return updateChecks.poll(ticket);}
        @JavascriptInterface public void cancelUpdateCheck(String ticket){updateChecks.cancel(ticket);}
        @JavascriptInterface public String fetchUpdate(String url){try{return new String(HallUpdates.download(url,2097152),"UTF-8");}catch(Exception e){return "{\"error\":\"更新清单无法读取，请检查网络后重试\"}";}}
        @JavascriptInterface public String prepareAppUpdate(String json){return HallUpdates.prepare(MainActivity.this,json);}
        @JavascriptInterface public void beginAppUpdate(String json){HallUpdates.begin(MainActivity.this,json);}
        @JavascriptInterface public String appUpdateStatus(){return HallUpdates.status(MainActivity.this);}
        @JavascriptInterface public void completeAppUpdate(){HallUpdates.complete(MainActivity.this);}
        @JavascriptInterface public void beginImportedCheck(){if(!importedChecking.compareAndSet(false,true))return;importedCheck="{\"phase\":\"checking\"}";new Thread(new Runnable(){public void run(){try{String error=resources.verifyInstalled();importedCheck=new JSONObject().put("phase","done").put("error",new JSONArray("["+error+"]").get(0)).toString();}catch(Exception e){try{importedCheck=new JSONObject().put("phase","done").put("error",e.getMessage()).toString();}catch(Exception ignored){importedCheck="{\"phase\":\"done\",\"error\":\"资源核验失败\"}";}}finally{importedChecking.set(false);}}},"installed-resource-check").start();}
        @JavascriptInterface public String importedCheckStatus(){return importedCheck;}
        @JavascriptInterface public String verifyImportedResources(){try{return resources.verifyInstalled();}catch(Exception e){return JSONObject.quote(e.getMessage());}}
        @JavascriptInterface public String checkGame(String json){try{JSONObject g=new JSONObject(json);File f=resources.resolve(g.getString("hash"));String hash;if(f!=null)hash=HallUpdates.fileDigest(f);else if(g.optString("system","nes").equals("nes"))hash=HallUpdates.streamDigest(getAssets().open(g.getString("path")));else {String path=g.getString("path");if(path.contains("..")||path.startsWith("/"))throw new IOException("路径无效");f=new File(getFilesDir(),path);hash=HallUpdates.fileDigest(f);}if(!hash.equals(g.getString("hash")))return JSONObject.quote(g.getString("title")+"：校验失败");String dependency=HallResources.dependencyError(g,f);return dependency==null?"null":JSONObject.quote(g.getString("title")+"："+dependency);}catch(Exception e){return JSONObject.quote("文件缺失或无法读取");}}

        @JavascriptInterface public boolean nativeNesAvailable(){return new File(getApplicationInfo().nativeLibraryDir,"libfceumm.so").isFile();}
        @JavascriptInterface public boolean supportsArcadeCapability(String capability){return nativeNes.supportsArcadeCapability(capability);}
        @JavascriptInterface public String beginGameStart(final String json){
            synchronized(startLock){if(!activityResumed)return "{\"error\":\"已取消游戏启动\"}";if(startBusy)return "{\"error\":\"上一次启动仍在收尾，请稍后重试\"}";startBusy=true;startCancelled=false;startResult="{}";final int ticket=++startTicket;
                new Thread(new Runnable(){public void run(){try{JSONObject request=new JSONObject(json),g=request.getJSONObject("game");String kind=request.getString("kind"),hash=g.getString("hash"),path=g.getString("path");nativeNes.startStage("检查资源");
                    if(!kind.equals("nes")){File main=resources.resolve(hash);if(main==null){if(path.contains("..")||path.startsWith("/"))throw new IOException("资源路径无效");main=new File(getFilesDir(),path);}if(!main.isFile())throw new IOException("游戏资源尚未安装，请先导入游戏资源");String dependency=HallResources.dependencyError(g,main);if(dependency!=null)throw new IOException(dependency);}
                    if(startCancelled)throw new IOException("已取消游戏启动");String name=path.substring(path.lastIndexOf('/')+1);
                    String loaded=kind.equals("sfc")?nativeNes.loadSfc(name,hash):kind.equals("md")?nativeNes.loadMd(name,hash):kind.equals("gba")?nativeNes.loadGba(name,hash):kind.equals("arcade")?nativeNes.loadArcade(name,hash):nativeNes.load(request.getString("data"),hash);
                    startResult=loaded;
                }catch(Throwable e){try{startResult=new JSONObject().put("error",e.getMessage()==null?e.toString():e.getMessage()).toString();}catch(Exception ignored){startResult="{\"error\":\"游戏启动失败\"}";}}
                finally{synchronized(startLock){if(startCancelled){nativeNes.close();startResult="{\"error\":\"已取消游戏启动\"}";}startBusy=false;}}}},"game-start-"+ticket).start();return "{\"ticket\":"+ticket+"}";
            }
        }
        @JavascriptInterface public String pollGameStart(int ticket){synchronized(startLock){try{if(ticket!=startTicket)return "{\"error\":\"启动请求已失效\"}";return new JSONObject().put("pending",startBusy).put("stage",nativeNes.startStage()).put("result",new JSONObject(startResult)).toString();}catch(Exception e){return "{\"error\":\"无法读取启动状态\"}";}}}
        @JavascriptInterface public void completeGameStart(){nativeNes.startStage("画面帧已输出");}
        @JavascriptInterface public String lastGameStart(){return getSharedPreferences("game-start",0).getString("last","{}");}
        @JavascriptInterface public String nativeSfcStart(String name,String hash){return nativeNes.loadSfc(name,hash);}
        @JavascriptInterface public String nativeMdStart(String name,String hash){return nativeNes.loadMd(name,hash);}
        @JavascriptInterface public String nativeGbaStart(String name,String hash){return nativeNes.loadGba(name,hash);}
        @JavascriptInterface public String nativeArcadeStart(String name,String hash){return nativeNes.loadArcade(name,hash);}
        @JavascriptInterface public String nativeNesStart(String data,String hash){return nativeNes.load(data,hash);}
        @JavascriptInterface public void nativeNesPause(){nativeNes.pause();}
        @JavascriptInterface public boolean nativeNesResume(){
            synchronized(startLock){
                if(!activityResumed)return false;
                nativeNes.resume();
                return true;
            }
        }
        @JavascriptInterface public void nativeNesClose(){synchronized(startLock){if(startBusy){startCancelled=true;return;}}nativeNes.close();}
        @JavascriptInterface public void nativeNesButton(int player,int button,boolean down){nativeNes.button(player,button,down);}
        @JavascriptInterface public void nativeNesRelease(){nativeNes.releaseAll();}
        @JavascriptInterface public void nativeNesVolume(float value){nativeNes.volume(value);}
        @JavascriptInterface public void nativeNesBounds(float left,float top,float width,float height,float viewportWidth,float viewportHeight){nativeNes.bounds(left,top,width,height,viewportWidth,viewportHeight);}
        @JavascriptInterface public String nativeNesSnapshot(){return nativeNes.snapshot();}
        @JavascriptInterface public String nativeNesRestore(String value){return nativeNes.restore(value);}
        @JavascriptInterface public String nativeNesImage(){return nativeNes.image();}
        @JavascriptInterface public String nativeNesStats(){return nativeNes.stats();}
        @JavascriptInterface public boolean nativeStateCompatible(String previous,String current,String hash){return NativeCoreIdentity.stateCompatible(previous,current,hash);}
        @JavascriptInterface public String nativeCheatInfo(boolean fingerprint){return nativeNes.cheatInfo(fingerprint);}
        @JavascriptInterface public String nativeCheatApply(String json){return nativeNes.applyCheats(json);}
        @JavascriptInterface public String readAsset(String path){if(path==null||!path.matches("roms/[a-z0-9-]+\\.nes"))return null;try{return Base64.encodeToString(readAll(getAssets().open(path),8*1024*1024),Base64.NO_WRAP);}catch(Exception e){return null;}}
        @JavascriptInterface public String readStore(String key){synchronized(storeLock){try{File f=keyFile(storeDir,key);if(!f.exists())return null;return new String(readAll(new AtomicFile(f).openRead(),32*1024*1024),"UTF-8");}catch(Exception e){return "{\"__readError\":true}";}}}
        @JavascriptInterface public boolean writeStore(String key,String value){synchronized(storeLock){if(restoreBatch.active())return false;try{if(value==null||value.length()>32*1024*1024)return false;new JSONObject("{\"value\":"+value+"}");atomicWrite(keyFile(storeDir,key),value);return true;}catch(Exception e){return false;}}}
        @JavascriptInterface public String appAbi(){String arch=System.getProperty("os.arch", "");if(arch.equals("aarch64")||arch.equals("arm64"))return "arm64-v8a";if(arch.startsWith("arm"))return "armeabi-v7a";return "unknown";}
        @JavascriptInterface public String migrateLegacyNes(){synchronized(storeLock){try{int count=0;for(LegacyNesSaves.Item item:LegacyNesSaves.read(new File(getFilesDir(),"nes"),storeDir)){JSONObject value=new JSONObject().put("schema",1).put("format","nes-sram-base64").put("hash",item.hash).put("engine","fceumm-native-81ebd3e72d96").put("bytes",item.data.length).put("sha256",HallUpdates.streamDigest(new ByteArrayInputStream(item.data))).put("data",Base64.encodeToString(item.data,Base64.NO_WRAP));atomicWrite(keyFile(storeDir,"battery:"+item.hash),value.toString());count++;}return new JSONObject().put("migrated",count).toString();}catch(Exception e){return "{\"error\":\"旧游戏内存档备份准备失败，原文件已保留\"}";}}}
        @JavascriptInterface public String listStoreKeys(){synchronized(storeLock){JSONArray list=new JSONArray();File[] files=storeDir.listFiles();if(files!=null)for(File f:files)if(f.getName().endsWith(".json"))list.put(f.getName().substring(0,f.getName().length()-5));return list.toString();}}
        @JavascriptInterface public String beginStoreBatch(int count){synchronized(storeLock){return restoreBatch.begin(count);}}
        @JavascriptInterface public boolean putStoreBatch(String token,int index,String key,String value){synchronized(storeLock){try{if(value==null||value.length()>32*1024*1024)return false;new JSONObject(value);return restoreBatch.put(token,index,key,value);}catch(Exception e){return false;}}}
        @JavascriptInterface public boolean commitStoreBatch(String token){synchronized(storeLock){return restoreBatch.commit(token);}}
        @JavascriptInterface public boolean abortStoreBatch(String token){synchronized(storeLock){return restoreBatch.abort(token);}}
        @JavascriptInterface public boolean writeBatch(String json){synchronized(storeLock){if(restoreBatch.active())return false;File stage=new File(getFilesDir(),"store.stage"),old=new File(getFilesDir(),"store.previous");boolean moved=false;try{
            JSONArray entries=new JSONArray(json);if(entries.length()>1000)return false;deleteTree(stage);stage.mkdirs();File[] originals=storeDir.listFiles();if(originals!=null)for(File f:originals)if(f.isFile()&&f.getName().endsWith(".json"))atomicWrite(new File(stage,f.getName()),new String(readAll(new FileInputStream(f),32*1024*1024),"UTF-8"));
            for(int i=0;i<entries.length();i++){JSONObject entry=entries.getJSONObject(i);String key=entry.getString("key");if(!key.equals("prefs")&&!key.equals("hall-v2")&&!key.matches("slot:[a-f0-9]{64}:[0-3]|battery:[a-f0-9]{64}"))throw new IOException("Invalid backup key");atomicWrite(keyFile(stage,key),entry.getJSONObject("value").toString());}
            deleteTree(old);if(!storeDir.renameTo(old))throw new IOException("Cannot stage original");moved=true;if(!stage.renameTo(storeDir))throw new IOException("Cannot commit backup");deleteTree(old);return true;
        }catch(Exception e){if(moved&&!storeDir.exists())old.renameTo(storeDir);deleteTree(stage);return false;}}}
        @JavascriptInterface public void finishApp(){runOnUiThread(new Runnable(){public void run(){finish();}});}
        @JavascriptInterface public void exportBackup(final String json){runOnUiThread(new Runnable(){public void run(){if(json==null||json.length()>50*1024*1024){js("Arcade.backupResult(false)");return;}pendingBackup=json;Intent intent=new Intent(Intent.ACTION_CREATE_DOCUMENT);intent.addCategory(Intent.CATEGORY_OPENABLE);intent.setType("application/json");intent.putExtra(Intent.EXTRA_TITLE,"童年游戏厅_存档备份.json");fallbackBackupActive=false;try{startActivityForResult(intent,EXPORT_FILE);}catch(ActivityNotFoundException e){fallbackBackupActive=true;new LegacyBackupExporter(MainActivity.this).start();}}});}
    }
}
