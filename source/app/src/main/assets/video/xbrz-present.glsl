#define FRAGMENT
/*
   Hyllian's xBR-vertex code and texel mapping
   
   Copyright (C) 2011/2016 Hyllian - sergiogdb@gmail.com

   Permission is hereby granted, free of charge, to any person obtaining a copy
   of this software and associated documentation files (the "Software"), to deal
   in the Software without restriction, including without limitation the rights
   to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
   copies of the Software, and to permit persons to whom the Software is 
   furnished to do so, subject to the following conditions:

   The above copyright notice and this permission notice shall be included in
   all copies or substantial portions of the Software.

   THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
   IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
   FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
   AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
   LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
   OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN
   THE SOFTWARE.

*/ 

// This shader also uses code and/or concepts from xBRZ as it appears
// in the Desmume source code. The license for which is as follows:

// ****************************************************************************
// * This file is part of the HqMAME project. It is distributed under         *
// * GNU General Public License: http://www.gnu.org/licenses/gpl-3.0          *
// * Copyright (C) Zenju (zenju AT gmx DOT de) - All Rights Reserved          *
// *                                                                          *
// * Additionally and as a special exception, the author gives permission     *
// * to link the code of this program with the MAME library (or with modified *
// * versions of MAME that use the same license as MAME), and distribute      *
// * linked combinations including the two. You must obey the GNU General     *
// * Public License in all respects for all of the code used other than MAME. *
// * If you modify this file, you may extend this exception to your version   *
// * of the file, but you are not obligated to do so. If you do not wish to   *
// * do so, delete this exception statement from your version.                *
// ****************************************************************************

#ifdef GL_FRAGMENT_PRECISION_HIGH
precision mediump float;
#else
precision mediump float;
#endif
uniform sampler2D Texture;
uniform sampler2D PassPrev2Texture;
uniform int Xrgb;
uniform vec2 TextureSize;
uniform vec2 OutputSize;
varying mediump vec4 TEX0;
vec3 original(vec2 uv){vec3 c=texture2D(PassPrev2Texture,uv).rgb;return Xrgb==1?c.bgr:c;}
float get_left_ratio(vec2 center, vec2 origin, vec2 direction, vec2 scale)
{
  vec2 P0 = center - origin;
  vec2 proj = direction * (dot(P0, direction) / dot(direction, direction));
  vec2 distv = P0 - proj;
  vec2 orth = vec2(-direction.y, direction.x);
  float side = sign(dot(P0, orth));
  float v = side * length(distv * scale);

//  return step(0, v);
  return smoothstep(-sqrt(2.0)/2.0, sqrt(2.0)/2.0, v);
}

void main(){
vec2 pos=fract(TEX0.xy*TextureSize)-vec2(0.5),coord=TEX0.xy-pos/TextureSize,scale=OutputSize/TextureSize;
vec4 codes=floor(texture2D(Texture,coord)*255.0+0.5);vec3 res=original(coord);
if(codes.z>0.0){float cornerCode=codes.z-1.0,shape=floor(cornerCode*0.5),choice=mod(cornerCode,2.0);vec2 origin=vec2(0.0, 1.0/sqrt(2.0)),direction=vec2(1.0,-1.0);
if(shape>0.0){bool shallow=shape==2.0||shape==4.0,steep=shape==3.0||shape==4.0;origin=vec2(0.0);origin.y=1.0*(shallow?0.25:0.5);direction.x+=shallow?1.0:0.0;direction.y+=steep?-1.0:0.0;}
vec2 offset=choice<0.5?vec2(0.0,1.0):vec2(1.0,0.0);res=mix(res,original(coord+offset/TextureSize),get_left_ratio(pos,origin,direction,scale));}
if(codes.w>0.0){float cornerCode=codes.w-1.0,shape=floor(cornerCode*0.5),choice=mod(cornerCode,2.0);vec2 origin=vec2(-1.0/sqrt(2.0),0.0),direction=vec2(1.0,1.0);
if(shape>0.0){bool shallow=shape==2.0||shape==4.0,steep=shape==3.0||shape==4.0;origin=vec2(0.0);origin.x=-1.0*(shallow?0.25:0.5);direction.y+=shallow?1.0:0.0;direction.x+=steep?1.0:0.0;}
vec2 offset=choice<0.5?vec2(0.0,1.0):vec2(-1.0,0.0);res=mix(res,original(coord+offset/TextureSize),get_left_ratio(pos,origin,direction,scale));}
if(codes.y>0.0){float cornerCode=codes.y-1.0,shape=floor(cornerCode*0.5),choice=mod(cornerCode,2.0);vec2 origin=vec2(1.0/sqrt(2.0),0.0),direction=vec2(-1.0,-1.0);
if(shape>0.0){bool shallow=shape==2.0||shape==4.0,steep=shape==3.0||shape==4.0;origin=vec2(0.0);origin.x=1.0*(shallow?0.25:0.5);direction.y+=shallow?-1.0:0.0;direction.x+=steep?-1.0:0.0;}
vec2 offset=choice<0.5?vec2(1.0,0.0):vec2(0.0,-1.0);res=mix(res,original(coord+offset/TextureSize),get_left_ratio(pos,origin,direction,scale));}
if(codes.x>0.0){float cornerCode=codes.x-1.0,shape=floor(cornerCode*0.5),choice=mod(cornerCode,2.0);vec2 origin=vec2(0.0,-1.0/sqrt(2.0)),direction=vec2(-1.0,1.0);
if(shape>0.0){bool shallow=shape==2.0||shape==4.0,steep=shape==3.0||shape==4.0;origin=vec2(0.0);origin.y=-1.0*(shallow?0.25:0.5);direction.x+=shallow?-1.0:0.0;direction.y+=steep?1.0:0.0;}
vec2 offset=choice<0.5?vec2(-1.0,0.0):vec2(0.0,-1.0);res=mix(res,original(coord+offset/TextureSize),get_left_ratio(pos,origin,direction,scale));}
gl_FragColor=vec4(res,1.0);}
