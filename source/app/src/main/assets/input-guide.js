(function(root){'use strict';
root.createControllerGuide=function(c){
 var M=root.HallModel,g=null,prompted={},drain={},axisDrain={},basic=[0,1,8,9,3,2,20],extra=[10,11,12,13,14,15],hold=null;
 var clock=c.clock||{now:function(){return root.performance&&root.performance.now?root.performance.now():Date.now();},set:function(fn,ms){return root.setTimeout(fn,ms);},clear:function(id){root.clearTimeout(id);}};
 function paint(){var item=g&&options()[g.focus];c.render(item?item[1]+':':undefined);}
 function label(n){return n===2?'选择 / 投币':n===3?'START（开始键）':n===20?'暂停 / 菜单':M.inputName(n);}
 function deviceName(id){return id.replace(/\s*\[[^\]]*\]$/,'').replace(/\s+#\d+$/,'');}
 function connected(){return g&&c.controllers().indexOf(g.device)>=0&&!M.hallOnly(c.config(),g.device);}
 function stopHold(){if(hold&&hold.timer!==undefined)clock.clear(hold.timer);hold=null;if(g)g.holdMs=0;}
 function release(){stopHold();if(g){Object.keys(g.raw).forEach(function(k){g.blocked[k]=true;});g.pressed={};}if(c.release)c.release();}
 function close(){if(g){drain[g.device]=Object.assign(drain[g.device]||{},g.raw);if(Object.keys(g.axis).some(function(k){return g.axis[k]!==null;}))axisDrain[g.device]=Object.assign({},g.axis);}release();g=null;paint();}
 function phase(value){stopHold();g.phase=value;g.focus=0;g.pressed={};g.status='';paint();}
 function open(player,id){var cfg=c.config(),ids=c.controllers().filter(function(k){return !M.hallOnly(cfg,k);}),assigned=M.assignments(ids,cfg.devices,cfg.deviceRoles);id=id||ids.filter(function(k){return assigned[k]===player;})[0];if(!id&&ids.length===1&&assigned[ids[0]]>0){id=ids[0];player=assigned[id];}if(!id||ids.indexOf(id)<0){c.toast('请先连接并分配当前玩家手柄');return;}if(/\[phone:[a-f0-9]{32,64}\]$/.test(id)){c.toast('手机按键已识别，请使用通用按键设置；游戏内可设置组合和连发');return;}release();g={device:id,player:player,phase:'intro',steps:basic.slice(),index:0,buttons:{},held:null,pressed:{},raw:{},blocked:{},axis:{},holdMs:0,focus:0,status:''};paint();}
 function back(){if(!g)return false;if(c.state.busy)return true;if(g.phase==='intro'||g.phase==='test'){close();return true;}if(g.phase==='capture'){if(g.held!==null)delete g.buttons[g.held];g.held=null;phase('ready');return true;}if(g.phase==='exit'){phase(g.beforeExit||'ready');return true;}g.beforeExit=g.phase;phase('exit');return true;}
 function next(){g.held=null;g.index++;phase(g.index>=g.steps.length?'review':'ready');}
 function options(){if(!g)return [];switch(g.phase){
 case'intro':return [['开始识别','guide-start'],['取消','guide-close']];
 case'ready':return [['开始录入这个键','guide-arm'],['没有这个键，跳过','guide-skip'],['上一步','guide-prev',g.index===0],['放弃识别','guide-close']];
 case'capture':return [['返回操作选项','guide-operation']];
 case'review':var a=[['保存并测试','guide-save',!Object.keys(g.buttons).length],['重新识别','guide-restart']];if(g.steps.length===basic.length)a.push(['补充肩键等按键','guide-more']);a.push(['放弃识别','guide-close']);return a;
 case'test':return [['完成，返回设置','guide-finish'],['重新识别','guide-restart']];
 case'exit':return [['继续识别','guide-continue'],['放弃识别','guide-abandon']];
 case'disconnected':return [['重新连接后继续','guide-reconnect'],['退出引导','guide-close']];}return [];}
 function navigate(source){var a=options();if(source===4||source===5){var n=g.focus;do{n=(n+(source===4?-1:1)+a.length)%a.length;}while(a[n][2]&&n!==g.focus);g.focus=n;paint();}else if(source===7){if(a[g.focus]&&!a[g.focus][2])action(a[g.focus][1]);}else if(source===6)back();}
 function startHold(source){stopHold();var current=g;hold={source:source,start:clock.now(),guide:current};function tick(){if(!hold||hold.guide!==current||g!==current||g.phase!=='test'||!g.raw[source]||g.blocked[source]||c.state.page!=='settings'||c.state.dialog||c.state.busy||!connected()){stopHold();return;}g.holdMs=Math.max(0,clock.now()-hold.start);if(g.holdMs>=4000){close();return;}paint();hold.timer=clock.set(tick,100);}hold.timer=clock.set(tick,100);}
 function physical(source,down,player,id,repeat){
  var pending=drain[id];if(pending&&pending[source]){if(!down){delete pending[source];if(!Object.keys(pending).length)delete drain[id];}return true;}
  if(!g||c.state.page!=='settings')return false;if(M.hallOnly(c.config(),id))return false;if(id!==g.device||player!==g.player)return true;
  var was=!!g.raw[source];if(down)g.raw[source]=true;else delete g.raw[source];if(g.blocked[source]){if(!down)delete g.blocked[source];return true;}
  if(c.state.busy||c.state.dialog){if(hold)stopHold();return true;}
  if(repeat||down&&was)return true;
  if(source>=4&&source<=7){if(down){if(g.phase==='capture'){if(source===6)back();}else navigate(source);}if(g&&g.phase==='capture'&&g.waitNeutral&&!Object.keys(g.raw).length){g.waitNeutral=false;paint();}return true;}
  if(g.phase==='test'){var target=M.deviceInput(c.config(),id,source);if(target!==null&&target!==undefined)g.pressed[target]=down;
   if(g.buttons[source]===3){if(down)startHold(source);else stopHold();}paint();return true;}
  if(g.phase!=='capture')return true;
  if(g.waitNeutral){if(!Object.keys(g.raw).length){g.waitNeutral=false;paint();}return true;}
  if(!down){if(g.held===source)next();return true;}if(g.held!==null)return true;
  if(!M.physicalButton(source)){g.status='请按实体按钮；向左可返回操作选项。';paint();return true;}
  if(Object.prototype.hasOwnProperty.call(g.buttons,source)){g.status=M.inputName(source)+' 已用于 '+label(g.buttons[source])+'，请换一个按钮或向左返回。';paint();return true;}
  g.buttons[source]=g.steps[g.index];g.held=source;g.status='已收到 '+M.inputName(source)+'，松开后继续。';paint();return true;
 }
 function axis(index,value,player,id){if(axisDrain[id]){if(index<2&&Math.abs(value)<=.2)delete axisDrain[id][index];if(!Object.keys(axisDrain[id]).some(function(k){return axisDrain[id][k]!==null;}))delete axisDrain[id];return true;}if(!g||c.state.page!=='settings'||M.hallOnly(c.config(),id))return false;if(id!==g.device||player!==g.player)return true;if(index>1)return true;var previous=g.axis[index],next=Math.abs(value)>.65?(index===0?(value<0?6:7):(value<0?4:5)):Math.abs(value)<.35?null:previous;if(previous!==next){g.axis[index]=next;if(previous!==null&&previous!==undefined)physical(previous,false,player,id);if(next!==null&&g)physical(next,true,player,id);}return true;}
 function adapt(source,id){if(g&&g.phase==='review'&&g.device===id){var v={deviceInputs:{}};v.deviceInputs[id]={buttons:g.buttons};return M.deviceInput(v,id,source);}return M.deviceInput(c.config(),id,source);}
 function render(){if(!g)return '';var b=c.btn,e=c.esc,head='<div class="v21-guide-head"><h3>手柄按键引导</h3><p>'+g.player+'P · '+e(deviceName(g.device))+'</p></div>',body='',chips=basic.map(function(n){var recorded=Object.keys(g.buttons).some(function(k){return g.buttons[k]===n;});return '<span class="v21-guide-step'+(recorded?' done':'')+((g.phase==='capture'||g.phase==='ready')&&g.steps[g.index]===n?' current':'')+'">'+e(label(n))+'</span>';}).join('');
  if(g.phase==='intro')body='<h4>一只手柄就能完成识别</h4><p>方向键或左摇杆：上下选操作，向右确认，向左返回。A/B尚未识别也能继续。</p><p>每项先选择“开始录入这个键”，再按目标实体按钮。没有的键可以跳过。</p><p>只保存到当前这只手柄，已有游戏改键继续生效。</p>';
  if(g.phase==='capture'||g.phase==='ready'){var target=g.steps[g.index];body='<p class="v21-guide-progress">第 '+(g.index+1)+' / '+g.steps.length+' 步 · '+(g.phase==='ready'?'选择操作':'正在录入')+'</p><div class="v21-guide-target">'+e(label(target))+'</div><p class="v21-guide-instruction">'+(g.phase==='ready'?'向右开始录入；上下可选跳过、上一步或放弃。':g.waitNeutral?'请先松开所有按钮，再按目标实体按钮。':'按下并松开你希望作为「'+e(label(target))+'」的实体按钮。')+'</p><p class="v21-guide-status" role="status">'+e(g.status||(g.phase==='capture'?'此时只录入按钮，不执行菜单确认或返回；向左返回操作。':'准备好后再开始录入，方向键不会被录成动作键。'))+'</p>';}
  if(g.phase==='review'||g.phase==='test'){body='<h4>'+(g.phase==='test'?'按一按，看看是否对应':'核对按键，再保存')+'</h4><div class="v21-guide-results">'+g.steps.map(function(n){var raw=Object.keys(g.buttons).filter(function(k){return g.buttons[k]===n;})[0],pressed=!!g.pressed[n];return '<div class="v21-guide-result'+(pressed?' pressed':'')+'"><strong>'+e(label(n))+'</strong><span>'+e(raw===undefined?'已跳过':M.inputName(Number(raw)))+'</span><small>'+(g.phase==='test'?(pressed?'已按下':'已松开'):'')+'</small></div>';}).join('')+'</div>';
   var start=Object.keys(g.buttons).some(function(k){return g.buttons[k]===3;});body+='<p role="status">'+e(g.status||(g.phase==='test'?(start?'长按START（开始键）4秒，完成并返回。短按仍用于测试。':'未识别START：上下选择“完成，返回设置”，向右确认。'):'上下选择操作，向右确认保存；普通按钮不会误触菜单。'))+'</p>';if(g.phase==='test'&&start)body+='<div class="v22-guide-hold"><progress max="4000" value="'+Math.min(4000,g.holdMs)+'" aria-label="长按START完成进度"></progress><span>'+(g.holdMs?'已按住 '+(g.holdMs/1000).toFixed(1)+' / 4 秒':'松开后计时归零；也可用方向操作完成。')+'</span></div>';}
  if(g.phase==='disconnected')body='<h4>当前手柄已断开</h4><p>草稿已保留，长按计时已清零。同一只手柄重连后，上下选择继续或退出，向右确认。</p><p role="status">'+e(g.status)+'</p>';
  if(g.phase==='exit')body='<h4>放弃本次识别？</h4><p>尚未保存的识别结果会放弃，原来的设置保持。</p>';
  var actions=options().map(function(a,i){return b(a[0],a[1],'',g.focus===i?'primary active':'',null,a[2]||c.state.busy);}).join('');
  return '<div class="v2-modal-backdrop"><section class="v2-modal v21-guide" role="dialog" aria-modal="true" aria-label="手柄按键引导">'+head+'<div class="v21-guide-steps">'+chips+'</div>'+body+'<div class="v2-actions">'+actions+'</div><p class="v21-guide-foot">方向键 / 左摇杆：上下选择 · 向右确认 · 向左返回。遥控器与鼠标也可操作。</p></section></div>';
 }
 function action(name){if(name.indexOf('guide-')!==0)return false;if(name==='guide-open'){open(c.player());return true;}if(!g||c.state.busy)return true;switch(name){
  case'guide-start':g.index=0;phase('ready');break;
  case'guide-arm':if(g.phase!=='ready')break;phase('capture');g.waitNeutral=Object.keys(g.raw).length>0;paint();break;
  case'guide-operation':if(g.phase==='capture')back();break;
  case'guide-close':if(g.phase==='disconnected')close();else back();break;
  case'guide-continue':phase(g.beforeExit||'ready');break;
  case'guide-abandon':close();break;
  case'guide-finish':if(g.phase==='test')close();break;
  case'guide-restart':var p=g.player,id=g.device;close();open(p,id);break;
  case'guide-skip':if(g.phase==='ready')next();break;
  case'guide-prev':if(g.phase!=='ready'||g.index===0)break;g.index--;Object.keys(g.buttons).forEach(function(k){if(g.buttons[k]===g.steps[g.index])delete g.buttons[k];});phase('ready');break;
  case'guide-more':g.steps=basic.concat(extra);g.index=basic.length;phase('ready');break;
  case'guide-reconnect':if(!connected()){g.status='尚未检测到这只手柄，请检查连接。';paint();break;}phase(g.beforeDisconnect||'ready');break;
  case'guide-save':if(g.phase!=='review'||!Object.keys(g.buttons).length)break;if(!connected()){disconnect();break;}var cfg=c.config(),previous=M.clone(cfg.deviceInputs||{}),current=g;cfg.deviceInputs=cfg.deviceInputs||{};cfg.deviceInputs[g.device]={buttons:M.clone(g.buttons)};try{M.validConfig(cfg);}catch(err){cfg.deviceInputs=previous;g.status=err.message;paint();break;}release();c.state.busy=true;paint();c.save().then(function(){c.state.busy=false;c.apply();if(g!==current)return;if(!connected()){g.beforeDisconnect='test';phase('disconnected');return;}phase('test');}).catch(function(err){cfg.deviceInputs=previous;c.state.busy=false;if(g===current){g.status='保存失败：'+err.message+'。原设置保留，请重试。';paint();}});break;
 }return true;}
 function disconnect(){if(!g||connected()||g.phase==='disconnected')return;release();if(g.phase==='capture'&&g.held!==null)delete g.buttons[g.held];g.held=null;g.beforeDisconnect=g.phase==='capture'?'ready':g.phase;g.raw={};g.axis={};phase('disconnected');}
 function unknown(source,player,id){if(g||!M.physicalButton(source)||prompted[id]||M.hallOnly(c.config(),id)||c.state.dialog)return;prompted[id]=true;if(c.state.page==='playing'){c.toast('收到尚未配置的手柄按钮，请暂停后到手柄设置完成 A/B/X/Y 引导');return;}c.enter();open(player,id);if(g){g.raw[source]=true;g.blocked[source]=true;}}
 return {open:open,render:render,action:action,back:back,input:physical,axis:axis,adapt:adapt,unknown:unknown,disconnect:disconnect,suspend:function(){release();if(g&&g.phase==='capture'){if(g.held!==null)delete g.buttons[g.held];g.held=null;phase('ready');}else if(g&&c.state.page==='settings')paint();},active:function(){return !!g;},consumes:function(id){return !!drain[id]||!!axisDrain[id]||!!g&&!M.hallOnly(c.config(),id);},capturesAxes:function(){return !!g;}};
};
}(this));
