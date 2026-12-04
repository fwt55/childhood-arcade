package org.childhood.arcade;
import android.content.Context;
import com.sun.jna.Function;
import com.sun.jna.Native;
import com.sun.jna.NativeLibrary;
import java.io.File;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
/** Read-only display copy. No reference to ROM/save memory is passed to this scaler. */
final class NativeVideoScaler {
 private final NativeLibrary library;private final Function filter;
 private ByteBuffer input,output;
 NativeVideoScaler(Context c){library=NativeLibrary.getInstance(new File(c.getApplicationInfo().nativeLibraryDir,"libarcade_xbrz.so").getAbsolutePath());filter=library.getFunction("arcade_xbrz2x");}
 void copy(ByteBuffer frame,int w,int h,int bytes){long n=(long)w*h;if(w<1||h<1||n>262144||(bytes!=2&&bytes!=4))throw new IllegalArgumentException("Display dimensions unsupported");int needed=(int)n*bytes;if(input==null||input.capacity()!=needed)input=ByteBuffer.allocateDirect(needed).order(ByteOrder.nativeOrder());if(output==null||output.capacity()!=n*16)output=ByteBuffer.allocateDirect((int)n*16).order(ByteOrder.nativeOrder());frame.position(0);input.clear();input.put(frame);input.flip();frame.position(0);}
 ByteBuffer scale(int w,int h,int bytes){input.position(0);output.position(0);int code=filter.invokeInt(new Object[]{Native.getDirectBufferPointer(input),w,h,bytes,Native.getDirectBufferPointer(output),output.capacity()});if(code!=0)throw new IllegalStateException("Display scaler error "+code);output.position(0);return output;}
}
