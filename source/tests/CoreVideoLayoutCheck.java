package org.childhood.arcade;

import java.util.Arrays;

public final class CoreVideoLayoutCheck {
    static void need(boolean value,String message){if(!value)throw new AssertionError(message);}
    static void near(float actual,float expected){need(Math.abs(actual-expected)<0.00001f,"layout: "+actual+" != "+expected);}
    public static void main(String[] args){
        int[] source={1,2,3,4,5,6};
        int[][] expected={{1,2,3,4,5,6},{3,6,2,5,1,4},{6,5,4,3,2,1},{4,1,5,2,6,3}};
        for(int q=0;q<4;q++){
            int[] pixels=CoreVideoLayout.rotateArgb(source,3,2,q);
            need(Arrays.equals(pixels,expected[q]),"wrong orientation q="+q);
            int w=(q&1)==0?3:2,h=(q&1)==0?2:3;
            float[] uv=CoreVideoLayout.texture(q);
            int[] destinations={(h-1)*w,h*w-1,0,w-1};
            for(int corner=0;corner<4;corner++){
                int sx=Math.round(uv[corner*2]*2),sy=Math.round(uv[corner*2+1]);
                need(source[sy*3+sx]==pixels[destinations[corner]],"GPU/thumbnail corner differs q="+q);
            }
        }
        float[] portrait=CoreVideoLayout.vertices(1,448,224,.75f,1920,1080);
        near(portrait[0],-.421875f);near(portrait[1],-1);near(portrait[6],.421875f);near(portrait[7],1);
        float[] tall=CoreVideoLayout.vertices(3,448,224,.75f,720,1280);
        near(tall[0],-1);near(tall[1],-.75f);
        float[] original={-1,-1,1,-1,-1,1,1,1};
        need(Arrays.equals(original,CoreVideoLayout.vertices(0,256,224,4f/3,1920,1080)),"SFC Raiden layout changed");
        need(Arrays.equals(original,CoreVideoLayout.vertices(0,320,224,4f/3,1280,720)),"horizontal game changed");
        need(Arrays.equals(original,CoreVideoLayout.vertices(2,320,224,4f/3,1280,720)),"180-degree landscape aspect changed");
        near(CoreVideoLayout.displayAspect(1,448,224,.75f),.75f);
        near(CoreVideoLayout.displayAspect(1,448,224,Float.NaN),.5f);
        near(CoreVideoLayout.displayAspect(3,448,224,Float.POSITIVE_INFINITY),.5f);
        CoreVideoLayout.State state=new CoreVideoLayout.State();
        for(int i=0;i<100;i++){
            need(state.setRotation(1),"valid rotation rejected");state.setAspect(.75f);
            need(!state.setRotation(99)&&state.rotation==1,"invalid rotation changed layout");
            state.reset();need(state.rotation==0&&state.aspect==0,"portrait leaked to next game");
            need(state.setRotation(0),"horizontal rejected");state.setAspect(4f/3);
            state.reset();need(state.rotation==0&&state.aspect==0,"horizontal reset failed");
        }
        need(!state.setRotation(-1),"negative rotation accepted");
        state.setAspect(Float.NaN);need(state.aspect==0,"invalid geometry retained");
        System.out.println("PASS: four orientations, GPU/thumbnail corner agreement, portrait aspect, SFC/horizontal unchanged, invalid callbacks and 100 switch/reset cycles");
    }
}
