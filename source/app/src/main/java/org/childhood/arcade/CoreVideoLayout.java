package org.childhood.arcade;

/** Libretro SET_ROTATION is counter-clockwise quarter turns, not a game-name heuristic. */
final class CoreVideoLayout {
    static final class State {
        volatile int rotation;
        volatile float aspect;
        boolean setRotation(int value){if(value<0||value>3)return false;rotation=value;return true;}
        void setAspect(float value){aspect=validAspect(value)?value:0;}
        void reset(){rotation=0;aspect=0;}
    }
    static boolean validAspect(float value){return !Float.isNaN(value)&&!Float.isInfinite(value)&&value>=0.1f&&value<=10f;}
    static float displayAspect(int rotation,int width,int height,float reported){
        // The core reports the intended display aspect (PGM vertical games report 3:4).
        if(validAspect(reported))return reported;
        if(width<1||height<1)return 1;
        return (rotation&1)==0?(float)width/height:(float)height/width;
    }
    static float[] texture(int rotation){
        switch(rotation){
            case 1:return new float[]{0,0,0,1,1,0,1,1};
            case 2:return new float[]{1,0,0,0,1,1,0,1};
            case 3:return new float[]{1,1,1,0,0,1,0,0};
            default:return new float[]{0,1,1,1,0,0,1,0};
        }
    }
    static float[] vertices(int rotation,int width,int height,float reported,int surfaceWidth,int surfaceHeight){
        float x=1,y=1,aspect=displayAspect(rotation,width,height,reported);
        // Preserve the existing horizontal-game scale modes. Fit declared portrait output only.
        if(((rotation&1)!=0||aspect<1)&&surfaceWidth>0&&surfaceHeight>0){
            float surface=(float)surfaceWidth/surfaceHeight;
            if(surface>aspect)x=aspect/surface;else y=surface/aspect;
        }
        return new float[]{-x,-y,x,-y,-x,y,x,y};
    }
    static int[] rotateArgb(int[] source,int width,int height,int rotation){
        if(width<1||height<1||source.length!=width*height)throw new IllegalArgumentException("Invalid frame");
        int q=rotation&3,outWidth=(q&1)==0?width:height,outHeight=(q&1)==0?height:width;
        int[] out=new int[source.length];
        for(int y=0;y<outHeight;y++)for(int x=0;x<outWidth;x++){
            int sx=x,sy=y;
            if(q==1){sx=width-1-y;sy=x;}
            else if(q==2){sx=width-1-x;sy=height-1-y;}
            else if(q==3){sx=y;sy=height-1-x;}
            out[y*outWidth+x]=source[sy*width+sx];
        }
        return out;
    }
}
