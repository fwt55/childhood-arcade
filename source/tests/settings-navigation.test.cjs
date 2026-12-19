// Real app navigation functions; a small DOM/geometry fixture replaces rendering.
const test=require('node:test'),assert=require('node:assert/strict'),fs=require('node:fs'),path=require('node:path'),vm=require('node:vm');
const acorn=require('/Users/caodaxia/.codex/video-toolchain/renderers/node_modules/acorn');
const assets=path.join(__dirname,'../app/src/main/assets'),source=fs.readFileSync(path.join(assets,'app.js'),'utf8');
const names=['focusedKey','focusableIn','settingsRegion','rememberSettingsFocus','focusElement','settingsTarget','focusKey','scrollArea','keepVisible','focusMove','btn'];
const functions={};function visit(n){if(!n||typeof n!=='object')return;if(n.type==='FunctionDeclaration'&&names.includes(n.id.name))functions[n.id.name]=source.slice(n.start,n.end);for(const x of Object.values(n)){if(Array.isArray(x))x.forEach(visit);else if(x&&typeof x==='object')visit(x);}}
visit(acorn.parse(source,{ecmaVersion:2020}));for(const name of names)assert(functions[name],name);
function setup(width=1280){
  const scale=width/1280,document={activeElement:null};
  class Element{
    constructor(tag,attrs={},rect={left:0,top:0,width:0,height:0}){this.tagName=tag.toUpperCase();this.attrs=attrs;this.rect=rect;this.children=[];this.parentNode=null;this.scrollTop=0;this.disabled=!!attrs.disabled;this.classList={contains:n=>String(this.attrs.class||'').split(' ').includes(n)};}
    append(el){el.parentNode=this;this.children.push(el);return el;}
    getAttribute(name){return this.attrs[name]===undefined?null:String(this.attrs[name]);}
    contains(el){for(let p=el;p;p=p.parentNode)if(p===this)return true;return false;}
    focus(){document.activeElement=this;}
    getBoundingClientRect(){let offset=0;for(let p=this.parentNode;p;p=p.parentNode)offset+=p.scrollTop||0;const r=this.rect;return {left:r.left*scale,top:r.top*scale-offset,width:r.width*scale,height:r.height*scale,right:(r.left+r.width)*scale,bottom:(r.top+r.height)*scale-offset};}
    querySelectorAll(selector){const rows=[];function simple(el,token){if(token.includes(':not(:disabled)')&&el.disabled)return false;token=token.replace(':not(:disabled)','');const tag=token.match(/^[a-z]+/i);if(tag&&el.tagName!==tag[0].toUpperCase())return false;for(const match of token.matchAll(/\.([\w-]+)/g))if(!el.classList.contains(match[1]))return false;for(const match of token.matchAll(/\[([\w-]+)=(?:"([^"]+)"|([^\]]+))\]/g))if(el.getAttribute(match[1])!==(match[2]||match[3]))return false;return true;}
      function matches(el,part){const tokens=part.trim().split(/\s+/);if(!simple(el,tokens.pop()))return false;for(let p=el.parentNode;tokens.length;p=p&&p.parentNode){if(!p)return false;if(simple(p,tokens[tokens.length-1]))tokens.pop();}return true;}
      function walk(el){for(const child of el.children){if(selector.split(',').some(part=>matches(child,part)))rows.push(child);walk(child);}}walk(this);return rows;}
    querySelector(selector){return this.querySelectorAll(selector)[0]||null;}
  }
  const make=(tag,attrs,rect)=>new Element(tag,attrs,rect),body=make('body'),app=body.append(make('div')),overlay=body.append(make('div'));
  const header=app.append(make('header'));
  function button(parent,key,x,y,w=200,h=40,extra={}){return parent.append(make('button',{'data-focus':key,'data-action':key.split(':')[0],...extra},{left:x,top:y,width:w,height:h}));}
  const search=button(header,'search:',1030,20),headerSettings=button(header,'settings:',1150,20);
  const layout=app.append(make('main',{class:'v2-layout'},{left:20,top:110,width:1240,height:580}));
  const sidebar=layout.append(make('aside',{class:'v2-sidebar'},{left:20,top:120,width:240,height:500}));
  const panel=layout.append(make('section',{class:'v2-panel','data-nav-section':'resources'},{left:300,top:120,width:920,height:500}));
  const sideA=button(sidebar,'v2-go:updates',40,150),sideB=button(sidebar,'v2-go:controllers',40,230),sideC=button(sidebar,'v2-go:resources',40,410,200,40,{class:'active'});
  const context={document,app,overlay,state:{page:'settings',paused:false,dialog:null,busy:false},settingsFocus:{lastRegion:null,sidebar:null,panel:null},esc:String};
  vm.createContext(context);vm.runInContext(Object.values(functions).join('\n'),context);document.activeElement=body;
  function mount(html){panel.children=[];let i=0;for(const match of html.matchAll(/<button\b([^>]*)>/g)){const a=match[1],attrs={};for(const attr of a.matchAll(/([\w-]+)="([^"]*)"/g))attrs[attr[1]]=attr[2];if(/\bdisabled\b/.test(a))attrs.disabled=true;const el=make('button',attrs,{left:900,top:150+i++*55,width:200,height:40});panel.append(el);}return panel.children;}
  return {context,document,body,app,overlay,layout,sidebar,panel,search,headerSettings,sideA,sideB,sideC,button,make,mount};
}
for(const width of [800,1280,1920]){
  test(width+': sidebar stays on boundaries; right enters panel and left returns to remembered category',()=>{
    const x=setup(width),p=x.button(x.panel,'v2-import:',800,300);x.sideC.focus();x.context.focusMove('down');assert.equal(x.document.activeElement,x.sideC);
    x.context.focusMove('right');assert.equal(x.document.activeElement,p);x.context.focusMove('left');assert.equal(x.document.activeElement,x.sideC);
    x.sideA.focus();x.context.focusMove('up');assert.equal(x.document.activeElement,x.sideA);x.context.focusMove('down');assert.equal(x.document.activeElement,x.sideB);
  });
  test(width+': panel up/down never escape into sidebar or header',()=>{
    const x=setup(width),first=x.button(x.panel,'first:',800,220),last=x.button(x.panel,'last:',800,300);last.focus();x.context.focusMove('down');assert.equal(x.document.activeElement,last);
    x.context.focusMove('up');assert.equal(x.document.activeElement,first);x.context.focusMove('up');assert.equal(x.document.activeElement,first);
  });
  test(width+': horizontal controls stay in row; vertical controls skip overlapping row',()=>{
    const x=setup(width),a=x.button(x.panel,'a:',360,200,160,40),b=x.button(x.panel,'b:',600,200,160,60),next=x.button(x.panel,'next:',600,320,160,40);
    a.focus();x.context.focusMove('right');assert.equal(x.document.activeElement,b);x.context.focusMove('left');assert.equal(x.document.activeElement,a);
    x.context.focusMove('down');assert.equal(x.document.activeElement,next);x.context.focusMove('right');assert.equal(x.document.activeElement,next);
  });
  test(width+': offscreen recovery stays inside panel and scrolls its own container',()=>{
    const x=setup(width),visible=x.button(x.panel,'lib22-file:visible',900,220),off=x.button(x.panel,'lib22-file:off',900,750);
    off.focus();x.context.focusMove('down');assert.equal(x.document.activeElement,visible);assert.equal(x.sidebar.scrollTop,0);
    x.context.focusElement(off);assert(x.panel.scrollTop>0);const r=off.getBoundingClientRect(),p=x.panel.getBoundingClientRect();assert(r.bottom<=p.bottom);assert.equal(x.layout.scrollTop,0);
  });
}
test('invalid restored focus falls back within the current panel instead of Search',()=>{
  const x=setup(),a=x.button(x.panel,'lib22-file:a',900,200),b=x.button(x.panel,'lib22-file:b',900,270),c=x.button(x.panel,'lib22-file:c',900,340);
  b.focus();x.context.rememberSettingsFocus(b);x.panel.children=[a,c];x.document.activeElement=x.body;x.context.focusKey('lib22-file:b');
  assert(x.panel.contains(x.document.activeElement));assert.notEqual(x.document.activeElement,x.search);
});
test('context change chooses a control in the new panel rather than an old panel index',()=>{
  const x=setup(),old=x.button(x.panel,'old:',900,200);old.focus();x.context.rememberSettingsFocus(old);
  x.panel.children=[];x.panel.attrs['data-nav-section']='av';const first=x.button(x.panel,'volume:-10',900,200);x.document.activeElement=x.body;x.context.focusKey('v2-go:av-hidden');assert.equal(x.document.activeElement,first);
});
test('hidden and disabled controls cannot receive restored focus',()=>{
  const x=setup(),hidden=x.button(x.panel,'hidden:',900,200,0,40),disabled=x.button(x.panel,'disabled:',900,260,200,40,{disabled:true}),ok=x.button(x.panel,'ok:',900,320);
  x.context.settingsFocus.lastRegion='panel';x.context.focusKey('hidden:');assert.equal(x.document.activeElement,ok);x.context.focusKey('disabled:');assert.equal(x.document.activeElement,ok);assert(!x.context.focusableIn(x.panel).includes(hidden));assert(!x.context.focusableIn(x.panel).includes(disabled));
});
test('entering settings does not restore a stale header Search or Settings control',()=>{
  const x=setup();x.button(x.panel,'panel:',900,200);x.context.focusKey('settings:');assert.equal(x.document.activeElement,x.sideC);
  x.context.focusKey('search:');assert.equal(x.document.activeElement,x.sideC);
});
test('current-game panel without sidebar keeps left boundary and stays operable',()=>{
  const x=setup();x.layout.children=[x.panel];const a=x.button(x.panel,'v2-bind:0',350,200),b=x.button(x.panel,'v2-bind:1',600,200);a.focus();x.context.focusMove('left');assert.equal(x.document.activeElement,a);x.context.focusMove('right');assert.equal(x.document.activeElement,b);
});
test('inline and overlay dialogs each keep directional navigation inside their own scope',()=>{
  const x=setup();x.button(x.panel,'background:',350,200);const modal=x.app.append(x.make('section',{class:'v2-modal'},{left:400,top:180,width:500,height:300}));
  const a=x.button(modal,'modal:a',450,220),b=x.button(modal,'modal:b',450,300);a.focus();x.context.focusMove('down');assert.equal(x.document.activeElement,b);x.context.focusMove('down');assert.equal(x.document.activeElement,b);x.context.focusKey('missing:');assert.equal(x.document.activeElement,a);
  x.context.state.dialog={};const c=x.button(x.overlay,'dialog:0',450,220),d=x.button(x.overlay,'dialog:1',450,300);c.focus();x.context.focusMove('down');assert.equal(x.document.activeElement,d);x.context.focusMove('down');assert.equal(x.document.activeElement,d);
});
test('returning from inline dialog restores its prior panel control',()=>{
  const x=setup(),p=x.button(x.panel,'v21-turbo:new',800,300);p.focus();x.context.rememberSettingsFocus(p);const modal=x.app.append(x.make('section',{class:'v2-modal'})),m=x.button(modal,'modal:cancel',450,220);m.focus();x.context.rememberSettingsFocus(m);
  x.app.children=x.app.children.filter(el=>el!==modal);x.document.activeElement=x.body;x.context.focusKey('modal:cancel');assert.equal(x.document.activeElement,p);
});
test('home restores a game rather than Search and normal navigation is preserved',()=>{
  const x=setup();x.context.state.page='home';const card=x.button(x.layout,'game:mario',350,200,200,40,{'data-action':'detail'});x.context.focusKey();assert.equal(x.document.activeElement,card);x.context.focusKey('search:');assert.equal(x.document.activeElement,card);
});
function libraryFixture(phase='ready'){
  const x=setup();x.panel.attrs['data-nav-section']='library22';let current=phase;const files=Array.from({length:51},(_,i)=>({id:'file-'+i,name:'game-'+i+'.zip',kind:'zip',bytes:100,location:'fixture'}));
  const snapshot=(page=0)=>({phase:current,revision:1,page:Math.max(0,Math.min(1,page)),pages:2,total:51,allTotal:51,zipCount:51,items:files.slice(page*50,page*50+50),sources:[]});
  const c=x.context;c.window=c;c.setTimeout=()=>0;c.clearTimeout=()=>{};vm.runInContext(fs.readFileSync(path.join(assets,'library22.js'),'utf8'),c);
  const library=c.createGameLibrary22({native:{beginGamesScan:()=>JSON.stringify(snapshot()),gamesScanStatus:page=>JSON.stringify(snapshot(page)),stopGamesScan:()=>{current='ready';}},store:{},btn:c.btn,esc:String,active:()=>true,render:()=>{},error:(a,e)=>{throw e;}});library.openImport();x.mount(library.render());
  return {...x,library};
}
test('real library render: last-page Next becomes disabled and focus moves to a file on that page',()=>{
  const x=libraryFixture(),next=x.panel.querySelector('[data-focus="lib22-scan-page:1"]');next.focus();x.context.rememberSettingsFocus(next);
  x.library.action('lib22-scan-page','1');x.mount(x.library.render());x.context.focusKey('lib22-scan-page:1');assert.equal(x.document.activeElement.getAttribute('data-focus'),'lib22-file:file-50');assert(x.panel.contains(x.document.activeElement));
});
test('real library render: disappearing Stop scanning button restores a nearby panel control',()=>{
  const x=libraryFixture('scanning'),stop=x.panel.querySelector('[data-focus="lib22-stop-scan:"]');stop.focus();x.context.rememberSettingsFocus(stop);
  x.library.action('lib22-stop-scan');x.mount(x.library.render());x.context.focusKey('lib22-stop-scan:');assert(x.panel.contains(x.document.activeElement));assert.notEqual(x.document.activeElement,x.search);
});
test('real library render: selecting a file preserves the same focused file after rerender',()=>{
  const x=libraryFixture(),file=x.panel.querySelector('[data-focus="lib22-file:file-3"]');file.focus();x.context.rememberSettingsFocus(file);
  x.library.action('lib22-file','file-3');x.mount(x.library.render());x.context.focusKey('lib22-file:file-3');assert.equal(x.document.activeElement.getAttribute('data-focus'),'lib22-file:file-3');
});
test('modified navigation scripts retain ES5 syntax',()=>{
  for(const name of ['app.js','v2-ui.js'])acorn.parse(fs.readFileSync(path.join(assets,name),'utf8'),{ecmaVersion:5});
});
