package org.childhood.arcade;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;

/** Libretro XRGB8888 is a native-order integer, unlike Bitmap's raw RGBA byte layout. */
final class PixelFrame {
    static int[] xrgb(ByteBuffer frame,int pixels){
        if(pixels<1||pixels>1024*1024||frame.capacity()<pixels*4)throw new IllegalArgumentException("Invalid XRGB frame");
        ByteBuffer copy=frame.duplicate().order(ByteOrder.nativeOrder());copy.position(0);
        int[] colors=new int[pixels];copy.asIntBuffer().get(colors);
        for(int i=0;i<colors.length;i++)colors[i]|=0xff000000;
        return colors;
    }
}
