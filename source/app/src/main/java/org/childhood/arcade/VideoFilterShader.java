package org.childhood.arcade;

import android.content.Context;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;

/** Offline display shaders. No ROM, state, or framebuffer data is modified. */
final class VideoFilterShader {
    static String read(Context context,String name)throws IOException {
        if(!name.equals("xbrz.glsl")&&!name.equals("xbrz-vertex.glsl")&&!name.equals("xbrz-classify.glsl")&&!name.equals("xbrz-present.glsl"))throw new IOException("Unknown display shader");
        InputStream in=context.getAssets().open("video/"+name);
        try {
            ByteArrayOutputStream out=new ByteArrayOutputStream();byte[] bytes=new byte[4096];int n;
            while((n=in.read(bytes))!=-1){if(out.size()+n>131072)throw new IOException("Display shader too large");out.write(bytes,0,n);}
            return new String(out.toByteArray(),"UTF-8");
        } finally {in.close();}
    }
}
