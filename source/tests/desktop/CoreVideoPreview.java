package org.childhood.arcade;

import java.awt.*;
import java.awt.image.BufferedImage;
import javax.imageio.ImageIO;
import java.io.File;
import java.util.Arrays;

/** Desktop evidence renderer using production layout and pixel rotation, not an Android capture. */
public final class CoreVideoPreview {
    public static void main(String[] args)throws Exception {
        BufferedImage raw=ImageIO.read(new File(args[0]));
        int q=Integer.parseInt(args[2]),sw=Integer.parseInt(args[4]),sh=Integer.parseInt(args[5]);
        float aspect=Float.parseFloat(args[3]);int w=raw.getWidth(),h=raw.getHeight();
        int[] pixels=CoreVideoLayout.rotateArgb(raw.getRGB(0,0,w,h,null,0,w),w,h,q);
        int ow=(q&1)==0?w:h,oh=(q&1)==0?h:w;
        BufferedImage upright=new BufferedImage(ow,oh,BufferedImage.TYPE_INT_ARGB);
        upright.setRGB(0,0,ow,oh,pixels,0,ow);
        float[] v=CoreVideoLayout.vertices(q,w,h,aspect,sw,sh),uv=CoreVideoLayout.texture(q);
        int left=Math.round((v[0]+1)*sw/2),right=Math.round((v[2]+1)*sw/2),top=Math.round((1-v[5])*sh/2),bottom=Math.round((1-v[1])*sh/2);
        BufferedImage preview=new BufferedImage(sw,sh,BufferedImage.TYPE_INT_RGB);Graphics2D g=preview.createGraphics();
        g.setColor(Color.BLACK);g.fillRect(0,0,sw,sh);g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
        g.drawImage(upright,left,top,right,bottom,0,0,ow,oh,null);g.dispose();ImageIO.write(preview,"png",new File(args[1]));
        System.out.println("{\"rotation\":"+q+",\"aspect\":"+aspect+",\"vertices\":"+Arrays.toString(v)+",\"uv\":"+Arrays.toString(uv)+",\"scope\":\"production Java layout desktop preview, not Android capture\"}");
    }
}
