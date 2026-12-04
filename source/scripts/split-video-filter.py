"""Split canonical xBRZ into per-source-pixel flags and a cheap output pass. Keeps licenses and algorithm decisions. Use --check for byte-for-byte verification."""
from pathlib import Path
import re,json
r=Path(__file__).resolve().parents[1];d=r/'app/src/main/assets/video';s=(d/'xbrz.glsl').read_text().replace('COMPAT_VARYING vec4 TEX0;','COMPAT_VARYING mediump vec4 TEX0;');classify=s.replace('vec3 res = E;','vec4 codes = vec4(0.0);');classify=re.sub(r'(vec2 direction = vec2\([^;]+;)',r'\1\n    bool haveShallowLine=false,haveSteepLine=false;',classify);classify=classify.replace('bool haveShallowLine =','haveShallowLine =').replace('bool haveSteepLine  =','haveSteepLine  =').replace('bool haveSteepLine =','haveSteepLine =')
for channel,first,second in [('z','H','F'),('w','H','D'),('y','F','B'),('x','D','B')]:
 old='res = mix(res, blendPix, get_left_ratio(pos, origin, direction, scale));'
 value='codes.'+channel+' = (1.0+2.0*(doLineBlend?(1.0+(haveShallowLine?1.0:0.0)+(haveSteepLine?2.0:0.0)):0.0)+step(DistYCbCr(E, '+second+'),DistYCbCr(E, '+first+')))/255.0;'
 assert old in classify;classify=classify.replace(old,value,1)
classify=classify.replace('FragColor = vec4(res, 1.0);','FragColor = codes;');generated={'xbrz-classify.glsl':classify}
license=s[:s.index('#if defined(VERTEX)')];ratio=s[s.index('float get_left_ratio'):s.index('#define eq')]
present=license+'''#ifdef GL_FRAGMENT_PRECISION_HIGH
precision highp float;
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
'''+ratio+'''void main(){
vec2 pos=fract(TEX0.xy*TextureSize)-vec2(0.5),coord=TEX0.xy-pos/TextureSize,scale=OutputSize/TextureSize;
vec4 codes=floor(texture2D(Texture,coord)*255.0+0.5);vec3 res=original(coord);
'''
for ch,oa,dr,dx,dy,fo,so,axis in [
 ('z','0.0, 1.0/sqrt(2.0)','1.0,-1.0','1.0','-1.0','0.0,1.0','1.0,0.0','y'),
 ('w','-1.0/sqrt(2.0),0.0','1.0,1.0','1.0','1.0','0.0,1.0','-1.0,0.0','x'),
 ('y','1.0/sqrt(2.0),0.0','-1.0,-1.0','-1.0','-1.0','1.0,0.0','0.0,-1.0','x'),
 ('x','0.0,-1.0/sqrt(2.0)','-1.0,1.0','-1.0','1.0','-1.0,0.0','0.0,-1.0','y')]:
 # x/w rotate shallow/steep direction components, matching the canonical shader exactly.
 shallowaxis='x' if ch in ['z','x'] else 'y';steepaxis='y' if ch in ['z','x'] else 'x'
 shallowdelta={'z':1,'w':1,'y':-1,'x':-1}[ch];steepdelta={'z':-1,'w':1,'y':-1,'x':1}[ch];origsign=1 if ch in ['z','y'] else -1
 present+='''if(codes.CH>0.0){float packed=codes.CH-1.0,shape=floor(packed*0.5),choice=mod(packed,2.0);vec2 origin=vec2(ORIGIN),direction=vec2(DIRECTION);
if(shape>0.0){bool shallow=shape==2.0||shape==4.0,steep=shape==3.0||shape==4.0;origin=vec2(0.0);origin.AXIS=SIGN*(shallow?0.25:0.5);direction.SA+=shallow?SD:0.0;direction.TA+=steep?TD:0.0;}
vec2 offset=choice<0.5?vec2(FIRST):vec2(SECOND);res=mix(res,original(coord+offset/TextureSize),get_left_ratio(pos,origin,direction,scale));}
'''.replace('CH',ch).replace('ORIGIN',oa).replace('DIRECTION',dr).replace('AXIS',axis).replace('SIGN',str(float(origsign))).replace('SA',shallowaxis).replace('TA',steepaxis).replace('SD',str(float(shallowdelta))).replace('TD',str(float(steepdelta))).replace('FIRST',fo).replace('SECOND',so)
present+='gl_FragColor=vec4(res,1.0);}\n';generated['xbrz-classify.glsl']=generated['xbrz-classify.glsl'].replace('precision highp float;','precision mediump float;')
generated['xbrz-present.glsl']=present.replace('packed','cornerCode').replace('precision highp float;','precision mediump float;')
# The YCbCr transform is linear: transform sampled colors once, rather than every color pair.
src=generated['xbrz-classify.glsl']
start=src.index('float DistYCbCr(');end=src.index('bool IsPixEqual',start)
src=src[:start]+'float DistYCbCr(vec3 a,vec3 b){return length(a-b); }\n\n'+src[end:]
src=src.replace('return Xrgb == 1 ? color.bgr : color;', 'color=Xrgb==1?color.bgr:color;float y=dot(color,vec3(0.2627,0.6780,0.0593));return vec3(y,0.5/(1.0-0.0593)*(color.b-y),0.5/(1.0-0.2627)*(color.r-y));')
generated['xbrz-classify.glsl']=src

import sys
for name,text in generated.items():
 if '--check' in sys.argv:
  assert (d/name).read_text()==text,name+' does not match canonical split'
 else:(d/name).write_text(text)
print('Canonical xBRZ split shaders verified' if '--check' in sys.argv else 'Canonical xBRZ split shaders generated')
