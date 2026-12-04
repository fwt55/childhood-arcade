package org.childhood.arcade;
import java.nio.*;
import java.util.Arrays;
public final class PixelFrameCheck {
    public static void main(String[] args){
        ByteBuffer frame=ByteBuffer.allocateDirect(16).order(ByteOrder.nativeOrder());frame.putInt(0x00ff0000).putInt(0x0000ff00).putInt(0x000000ff).putInt(0x00123456);frame.position(3);
        if(!Arrays.equals(PixelFrame.xrgb(frame,4),new int[]{0xffff0000,0xff00ff00,0xff0000ff,0xff123456})||frame.position()!=3)throw new AssertionError();
        if(!Arrays.equals(PixelFrame.xrgb(frame.asReadOnlyBuffer(),4),new int[]{0xffff0000,0xff00ff00,0xff0000ff,0xff123456}))throw new AssertionError();
        try{PixelFrame.xrgb(frame,5);throw new AssertionError();}catch(IllegalArgumentException expected){}
        System.out.println("PASS: XRGB native integer colors become opaque Bitmap ARGB without swapping red/blue or changing the shared frame position");
    }
}
