attribute vec2 a;attribute vec2 t;varying mediump vec4 TEX0;void main(){gl_Position=vec4(a,0.,1.);TEX0=vec4(t*1.0001,0.,1.);}
