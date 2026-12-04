(function(root){
  'use strict';
  // Display-only layer: the original canvas remains the source for saves/thumbnails.
  function Filter(source,onError,size){
    this.source=source;this.onError=onError;this.size=size;this.mode='none';this.running=false;this.raf=0;this.frames=0;
    this.target=null;this.gl=null;this.failed=false;this.drawn=false;
    var self=this;this.resize=function(){if(self.mode==='xbrz'){self.sync();self.draw();}};
    root.addEventListener('resize',this.resize);
  }
  Filter.prototype.init=function(){
    if(this.gl)return;
    var target=document.createElement('canvas');target.className='video-filter-canvas';target.setAttribute('aria-hidden','true');
    target.style.cssText='position:absolute;display:none;pointer-events:none;z-index:1;';
    var gl=target.getContext('webgl',{alpha:false,antialias:false,preserveDrawingBuffer:true,depth:false,stencil:false});
    if(!gl)throw Error('当前设备不支持圆滑画面');this.disposed=false;
    this.target=target;this.gl=gl;
    function compile(type,text){var s=gl.createShader(type);gl.shaderSource(s,text);gl.compileShader(s);if(!gl.getShaderParameter(s,gl.COMPILE_STATUS)){var why=gl.getShaderInfoLog(s);gl.deleteShader(s);throw Error('滤镜编译失败：'+why);}return s;}
    var vertex=null,fragment=null,program=null;
    try{vertex=compile(gl.VERTEX_SHADER,root.ArcadeFilterSource.vertex);fragment=compile(gl.FRAGMENT_SHADER,root.ArcadeFilterSource.fragment);program=gl.createProgram();gl.attachShader(program,vertex);gl.attachShader(program,fragment);gl.linkProgram(program);if(!gl.getProgramParameter(program,gl.LINK_STATUS))throw Error('滤镜链接失败');}
    catch(e){if(program)gl.deleteProgram(program);this.dispose();throw e;}
    finally{if(vertex)gl.deleteShader(vertex);if(fragment)gl.deleteShader(fragment);}
    this.program=program;gl.useProgram(program);
    this.buffers=[];
    var self=this;
    [['a',[-1,-1,1,-1,-1,1,1,1]],['t',[0,0,1,0,0,1,1,1]]].forEach(function(row){var buffer=gl.createBuffer(),loc=gl.getAttribLocation(program,row[0]);self.buffers.push(buffer);gl.bindBuffer(gl.ARRAY_BUFFER,buffer);gl.bufferData(gl.ARRAY_BUFFER,new Float32Array(row[1]),gl.STATIC_DRAW);gl.enableVertexAttribArray(loc);gl.vertexAttribPointer(loc,2,gl.FLOAT,false,0,0);});
    this.texture=gl.createTexture();gl.activeTexture(gl.TEXTURE0);gl.bindTexture(gl.TEXTURE_2D,this.texture);
    gl.texParameteri(gl.TEXTURE_2D,gl.TEXTURE_MIN_FILTER,gl.NEAREST);gl.texParameteri(gl.TEXTURE_2D,gl.TEXTURE_MAG_FILTER,gl.NEAREST);
    gl.texParameteri(gl.TEXTURE_2D,gl.TEXTURE_WRAP_S,gl.CLAMP_TO_EDGE);gl.texParameteri(gl.TEXTURE_2D,gl.TEXTURE_WRAP_T,gl.CLAMP_TO_EDGE);
    gl.pixelStorei(gl.UNPACK_FLIP_Y_WEBGL,true);gl.pixelStorei(gl.UNPACK_COLORSPACE_CONVERSION_WEBGL,gl.NONE);
    gl.uniform1i(gl.getUniformLocation(program,'Texture'),0);gl.uniform1i(gl.getUniformLocation(program,'Xrgb'),0);
    this.locations={input:gl.getUniformLocation(program,'InputSize'),texture:gl.getUniformLocation(program,'TextureSize'),output:gl.getUniformLocation(program,'OutputSize')};
    this.raw=document.createElement('canvas');this.rawContext=this.raw.getContext('2d',{alpha:false});
    sourceParent(this.source).appendChild(target);
    target.addEventListener('webglcontextlost',function(e){e.preventDefault();if(!self.disposed)self.fail(Error('圆滑画面渲染已中断'));});
  };
  function sourceParent(source){return source.parentNode;}
  Filter.prototype.sync=function(){
    if(!this.target)return;var r=this.source.getBoundingClientRect(),p=sourceParent(this.source).getBoundingClientRect(),ratio=root.devicePixelRatio||1;
    this.target.style.left=(r.left-p.left)+'px';this.target.style.top=(r.top-p.top)+'px';this.target.style.width=r.width+'px';this.target.style.height=r.height+'px';
    var w=Math.max(1,Math.round(r.width*ratio)),h=Math.max(1,Math.round(r.height*ratio));
    if(this.target.width!==w||this.target.height!==h){this.target.width=w;this.target.height=h;}
  };
  Filter.prototype.fail=function(error){
    this.mode='none';this.failed=true;this.stop();this.source.style.opacity='';if(this.target)this.target.style.display='none';
    if(this.onError)this.onError('圆滑画面无法在当前设备启用，已恢复原始画面');
  };
  Filter.prototype.draw=function(){
    if(this.mode!=='xbrz'||!this.gl||!this.source.width||!this.source.height)return;
    try{
      var gl=this.gl,input=this.source,size=this.size&&this.size();
      if(size&&size.width>0&&size.height>0&&(input.width!==size.width||input.height!==size.height)){
        if(this.raw.width!==size.width||this.raw.height!==size.height){this.raw.width=size.width;this.raw.height=size.height;}
        this.rawContext.imageSmoothingEnabled=false;this.rawContext.drawImage(this.source,0,0,size.width,size.height);input=this.raw;
      }
      gl.useProgram(this.program);gl.viewport(0,0,this.target.width,this.target.height);gl.bindTexture(gl.TEXTURE_2D,this.texture);
      gl.texImage2D(gl.TEXTURE_2D,0,gl.RGBA,gl.RGBA,gl.UNSIGNED_BYTE,input);
      gl.uniform2f(this.locations.input,input.width,input.height);gl.uniform2f(this.locations.texture,input.width,input.height);gl.uniform2f(this.locations.output,this.target.width,this.target.height);
      gl.drawArrays(gl.TRIANGLE_STRIP,0,4);if(gl.getError()!==gl.NO_ERROR)throw Error('滤镜显示失败');
      this.target.style.display='block';this.source.style.opacity='0';this.drawn=true;this.frames++;
    }catch(e){this.fail(e);}
  };
  Filter.prototype.set=function(mode){
    if(mode!=='xbrz'){this.mode='none';this.stop();this.source.style.opacity='';if(this.target)this.target.style.display='none';return;}
    this.failed=false;try{this.init();this.mode='xbrz';this.sync();this.draw();if(this.running)this.start();}catch(e){this.fail(e);}
  };
  Filter.prototype.start=function(){
    this.running=true;if(this.mode!=='xbrz'||this.raf)return;var self=this;
    function tick(){self.raf=0;if(!self.running||self.mode!=='xbrz')return;self.draw();self.raf=root.requestAnimationFrame(tick);}this.raf=root.requestAnimationFrame(tick);
  };
  Filter.prototype.stop=function(){this.running=false;if(this.raf)root.cancelAnimationFrame(this.raf);this.raf=0;};
  Filter.prototype.status=function(){return {requested:this.mode,applied:this.mode==='xbrz'&&this.drawn?'xbrz':'none',failed:this.failed,frames:this.frames,width:this.target&&this.target.width,height:this.target&&this.target.height};};
  Filter.prototype.dispose=function(){
    this.disposed=true;this.stop();this.source.style.opacity='';root.removeEventListener('resize',this.resize);
    if(this.gl){if(this.texture)this.gl.deleteTexture(this.texture);if(this.program)this.gl.deleteProgram(this.program);var gl=this.gl;(this.buffers||[]).forEach(function(b){gl.deleteBuffer(b);});var ext=gl.getExtension('WEBGL_lose_context');if(ext)ext.loseContext();}
    if(this.target&&this.target.parentNode)this.target.parentNode.removeChild(this.target);this.target=null;this.gl=null;
  };
  root.ArcadeVideoFilter=Filter;
}(window));
