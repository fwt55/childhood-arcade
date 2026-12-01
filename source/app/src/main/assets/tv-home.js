(function (root) {
  'use strict';
  root.createTVHome = function (host) {
    var el = document.getElementById('tv-home'), catalog = root.TVCatalog, e = host.escape;
    var nav = ['搜索','全部游戏','经典必玩','双人同乐','最近玩过','我的收藏','FC 红白机','街机','超任 SFC','世嘉 MD','GBA','动作','射击','格斗','角色扮演','体育','设置'];
    var descriptions = ['按名称、别名或拼音首字母查找','浏览全部游戏族','按精选顺序浏览经典作品','适合两位玩家一起游玩','最近启动的游戏','已收藏的游戏'];
    var platforms = ['FC','街机','SFC','MD','GBA'];
    var classics = ['contra','mario','battlecity','arcade-dino','bomberman','arcade-kof97','doubledragon','megaman2','arcade-mslug','kirby','castlevania'];
    var keys = 'ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789'.split('').concat(['删除','清空']);
    var source, sourceLength = -1, all = [], groups = [], list = [], letters = [], versions = Object.create(null);
    var category = 1, cursor = 1, previous = 1, region = 'grid', card = 0, letter = 0, key = 0, query = '';
    var columns = host.prefs().tvCompact ? 8 : 6, pad = false, opened = false, replayed = false;
    var dialogs = [], dwell, flashTimer, toastTimer, holdTimer, held, longPress, owner, generation = 0;
    function svg(path) { return '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.7" aria-hidden="true">'+path+'</svg>'; }
    var symbols = [svg('<circle cx="10" cy="10" r="6.5"/><path d="m15 15 6 6"/>'),svg('<path d="M3 3h7v7H3zm11 0h7v7h-7zM3 14h7v7H3zm11 0h7v7h-7z"/>'),
      svg('<path d="m12 2 3 6.5 7 1-5 5 1.2 7-6.2-3.4-6.2 3.4L7 14.5l-5-5 7-1z"/>'),
      svg('<circle cx="9" cy="8" r="3"/><path d="M2 20v-2a7 7 0 0 1 14 0v2zm14-15a3 3 0 0 1 0 6m2 3a5 5 0 0 1 4 5"/>'),
      svg('<circle cx="12" cy="12" r="9"/><path d="M12 6v7l4 2"/>'),
      svg('<path d="M12 21 3.5 12C-2 5 7-1 12 6c5-7 14-1 8.5 6z"/>')];
    var gear = svg('<path d="m9 3 1-1h4l1 3 3 1 3 1-1 4 1 3-3 2-2 4-4-1-4 1-2-4-3-2 1-4-1-3 4-2z"/><circle cx="12" cy="11.5" r="3"/>');
    el.innerHTML = '<div class="tv-stage"><div class="tv-top"><div class="tv-brand"><svg viewBox="0 0 48 34" fill="currentColor" aria-hidden="true"><path d="M8 3h32v4h4v5h4v16h-4v4h-8l-7-7H19l-7 7H4v-4H0V12h4V7h4z"/><path fill="#101113" d="M11 9h4v4h4v4h-4v4h-4v-4H7v-4h4zm23 2h5v5h-5zm-6 6h5v5h-5z"/></svg><i></i>童年游戏厅</div><span class="tv-total"></span><time class="tv-clock"></time></div><div class="tv-side"></div><div class="tv-main"><div class="tv-heading"><h1></h1><span class="tv-sub"></span><span class="tv-rowno"></span></div><div class="tv-scroll"><div class="tv-grid"></div></div></div><div class="tv-index"></div><div class="tv-foot"><div class="tv-info"></div><div class="tv-hints"></div></div><div class="tv-dialogs"></div><div class="tv-flash"></div><div class="tv-pop" role="status"></div></div>';
    function find(s) { return el.querySelector(s); }
    var stage = find('.tv-stage'), scroll = find('.tv-scroll'), grid = find('.tv-grid');
    function scale() { stage.style.transform = 'translate(-50%,-50%) scale('+Math.min(el.clientWidth/1600,el.clientHeight/900)+')'; }
    window.addEventListener('resize',function () { if (opened) scale(); });
    function clock() { var d = new Date(); find('.tv-clock').textContent = two(d.getHours())+':'+two(d.getMinutes()); }
    function two(n) { return (n<10?'0':'')+n; }
    function clamp(n,max) { return Math.min(Math.max(n,0),Math.max(0,max)); }
    function current() { return list[card]; }
    function versionIndex(f) {
      if (versions[f.name] !== undefined) return versions[f.name];
      if (category >= 6 && category <= 10) {
        for (var i=0;i<f.versions.length;i++) if (catalog.platform(f.versions[i])===platforms[category-6]) return i;
      }
      return 0;
    }
    function version(f) { return f.versions[versionIndex(f)]; }
    function fav(f) { return f.versions.some(host.favorite); }
    function ordered(ids) {
      var rows = [];
      ids.forEach(function (id) {
        var f = all.filter(function (family) { return family.versions.some(function (g) {return g.id===id;}); })[0];
        if (f && rows.indexOf(f)<0) rows.push(f);
      });
      return rows;
    }
    function buildGroups() {
      var prefs = host.prefs();
      groups = [all,all,ordered(classics),all.filter(function(f){return f.multi;}),
        ordered(prefs.recent.length?prefs.recent:['arcade-dino','battlecity','contra']),all.filter(fav)];
      platforms.forEach(function(p){groups.push(all.filter(function(f){return f.platforms.indexOf(p)>=0;}));});
      nav.slice(11,16).forEach(function(t){groups.push(all.filter(function(f){return f.genres.indexOf(t)>=0;}));});
    }
    function button(area,i,cls,body,label) {
      return '<button type="button" tabindex="-1" data-zone="'+area+'" data-i="'+i+'" class="'+cls+'"'+(label?' aria-label="'+e(label)+'"':'')+'>'+body+'</button>';
    }
    function sidebar() {
      var html='';
      if(category===0) {
        html='<h2>搜索游戏</h2>'+button('keys',-1,'tv-field',query?e(query):'<i>输入首字母</i>','搜索输入')+
          '<div class="tv-keys">'+keys.map(function(k,i){return button('keys',i,'tv-key'+(i>=36?' wide':''),k);}).join('')+
          '</div><p class="tv-tip">输入拼音首字母即可<br>HDL → 魂斗罗</p>';
      } else nav.forEach(function(n,i){
        if(i===6||i===11)html+='<div class="tv-group">'+(i===6?'机种':'类型')+'</div>';
        var icon=i<6?symbols[i]:i===16?gear:'';
        if(i===16)html+='<div class="tv-ending">';
        html+=button('nav',i,'tv-nav'+(i===category?' current':''),(icon?'<span class="tv-symbol">'+icon+'</span>':'')+e(n)+(i>0&&i<16?'<small>'+groups[i].length+'</small>':''));
        if(i===16)html+='</div>';
      });
      find('.tv-side').innerHTML=html;
    }
    function cardHTML(f,i) {
      var g=version(f), p=catalog.platform(g), cls={'街机':'arc',SFC:'sfc',MD:'md',GBA:'gba'}[p]||'fc';
      var img=g.art&&g.art!=='art/imported.svg'?'<img loading="lazy" alt="" src="'+e(g.art)+'">':'';
      return button('grid',i,'tv-card','<span class="tv-cover">'+img+'<span class="tv-platform '+cls+'">'+e(p)+'</span>'+
        (f.multi?'<span class="tv-players">2P</span>':'')+(fav(f)?'<span class="tv-heart">♥</span>':'')+
        '</span><span class="tv-caption">'+e(f.name)+'</span>',f.name);
    }
    function content() {
      list=category===0?catalog.search(all,query):groups[category];
      card=clamp(card,list.length-1);
      if(!list.length&&region==='grid')region=category===0?'keys':'nav';
      var sorted=category!==2&&category!==4&&!(category===0&&query);
      letters=[];
      if(sorted&&list.length>columns*2)list.forEach(function(f){if(letters.indexOf(f.letter)<0)letters.push(f.letter);});
      letter=clamp(letter,letters.length-1);
      if(!letters.length&&region==='index')region='grid';
      find('.tv-index').style.visibility=letters.length?'visible':'hidden';
      find('.tv-index').innerHTML=letters.map(function(l,i){return button('index',i,'tv-letter',l);}).join('');
      find('.tv-heading h1').textContent=category===0?(query?'搜索「'+query+'」':'搜索游戏'):nav[category];
      var order=sorted?'按拼音排序':category===2?'精选顺序':category===4?(host.prefs().recent.length?'按游玩时间':'演示记录'):'按匹配度排序';
      find('.tv-sub').textContent=list.length+' 款 · '+order;
      stage.classList.toggle('dense',columns===8);
      grid.innerHTML=list.length?list.map(cardHTML).join(''):'<div class="tv-empty" style="width:100%">'+(category===5?'还没有收藏的游戏':category===0?'未找到匹配的游戏':'这里还没有游戏')+'</div>';
      sidebar();paint();
    }
    function hint(k,v){return '<kbd>'+k+'</kbd>'+v;}
    function paint() {
      var modal=dialogs[dialogs.length-1], f=current(), row=Math.floor(card/columns);
      var old=find('.on');if(old)old.classList.remove('on');
      var z=modal?'modal':region;
      var i=modal?modal.i:z==='nav'?cursor:z==='grid'?card:z==='index'?letter:key;
      var target=find('[data-zone="'+z+'"][data-i="'+i+'"]');
      if(target){target.classList.add('on');try{target.focus({preventScroll:true});}catch(ignore){target.focus();}}
      if(target&&(modal||region==='nav')){
        var box=modal?find('.tv-options'):find('.tv-side');
        var bounds=box.getBoundingClientRect(),rect=target.getBoundingClientRect(),ratio=stage.getBoundingClientRect().width/1600;
        if(rect.bottom>bounds.bottom)box.scrollTop+=(rect.bottom-bounds.bottom)/ratio+5;
        if(rect.top<bounds.top)box.scrollTop-=(bounds.top-rect.top)/ratio+5;
      }
      if(f&&(region==='grid'||region==='index')) {
        var item=grid.children[card], first=grid.children[0];
        scroll.scrollTop=Math.max(0,item.offsetTop-first.offsetTop-(first.offsetHeight+14));
      }
      var currentLetter=find('.tv-letter.current');if(currentLetter)currentLetter.classList.remove('current');
      var marker=f&&find('[data-zone="index"][data-i="'+letters.indexOf(f.letter)+'"]');if(marker)marker.classList.add('current');
      find('.tv-rowno').innerHTML='行 <b>'+two(list.length?row+1:0)+'</b> / '+two(Math.ceil(list.length/columns));
      find('.tv-info').textContent=modal?modal.title:region==='nav'?(descriptions[cursor]||nav[cursor]):
        region==='keys'?'输入首字母或别名 · '+query.length+' / 10':region==='index'?'跳转至字母 '+letters[letter]:
        f?[f.name,f.platforms.join(' / '),f.genres.join(' / '),version(f).players,f.versions.length+' 个版本'].join(' · '):'';
      var ok=pad?'A':'OK',back=pad?'B':'返回';
      find('.tv-hints').innerHTML=modal?hint('↑↓','选择')+hint(ok,'确认')+hint(back,'返回'):
        region==='grid'?hint(ok,'详情')+hint(pad?'X':'长按 OK','更多')+(pad?hint('Y','收藏'):'')+hint(back,'分类'):
        region==='keys'?hint(ok,'输入')+hint('→','结果')+hint(back,'关闭搜索'):
        region==='index'?hint('↑↓','字母')+hint(ok,'跳转')+hint('←','游戏'):
        hint('↑↓','分类')+hint('→','进入')+hint(ok,'选择')+hint(back,'退出');
    }
    function bump(){var node=find('.on');if(!node)return;node.classList.remove('bump');void node.offsetWidth;node.classList.add('bump');}
    function pop(message){var node=find('.tv-pop');node.textContent=message;node.style.display='block';clearTimeout(toastTimer);toastTimer=setTimeout(function(){node.style.display='none';},1450);}
    function select(n) {
      clearTimeout(dwell);
      if(n===16){settings();return;}
      if(n===0){
        if(category!==0)previous=category;
        region='keys';key=-1;query='';
      }
      cursor=category=n;card=letter=0;scroll.scrollTop=0;content();
    }
    function toggleFavorite(f){
      if(!f)return;
      var removing=fav(f);
      host.toggleFavorite(f.versions,removing);
      buildGroups();content();pop(removing?'已取消收藏':'已加入收藏');
    }
    function jump(){
      var token=letters[letter];if(!token)return;
      card=list.map(function(f){return f.letter;}).indexOf(token);paint();
      var node=find('.tv-flash'),target=grid.children[card],old=find('.mark');
      if(old)old.classList.remove('mark');
      target.classList.add('mark');node.textContent=token;node.style.display='block';
      clearTimeout(flashTimer);flashTimer=setTimeout(function(){target.classList.remove('mark');node.style.display='none';},460);
    }
    function edit(value){query=value.slice(0,10);card=0;scroll.scrollTop=0;content();}
    function drawDialog(){
      var d=dialogs[dialogs.length-1];
      find('.tv-dialogs').innerHTML=d?'<div class="tv-shade"><section role="dialog" aria-modal="true" aria-label="'+e(d.title)+'" class="tv-panel"><h2>'+e(d.title)+'</h2><p>'+e(d.note)+'</p><div class="tv-options">'+d.options.map(function(option,i){return button('modal',i,'tv-option',e(option[0]));}).join('')+'</div></section></div>':'';
      paint();
    }
    function dialog(title,note,options,i){clearTimeout(dwell);dialogs.push({title:title,note:note,options:options,i:i||0});drawDialog();}
    function close(){dialogs.pop();drawDialog();}
    function dismiss(){dialogs=[];drawDialog();}
    function density(){columns=columns===6?8:6;host.preference('tvCompact',columns===8);content();}
    function hints(){pad=!pad;host.preference('tvPadHints',pad);paint();}
    function settings(){dialog('设置','电视大厅',[
      ['卡片密度 · '+(columns===6?'标准 6 列':'紧凑 8 列'),function(){close();density();settings();}],
      ['按键提示 · '+(pad?'手柄':'遥控器'),function(){close();hints();settings();}],
      ['手柄与系统设置',function(){dismiss();host.settings();}],
      ['切换到经典首页',function(){dismiss();host.classic();}],
      ['返回',close]
    ]);}
    function menu(f){
      if(!f)return;
      var game=version(f);
      var opts=[['开始游戏',function(){dismiss();host.start(game);}]];
      if(f.versions.length>1)opts.push(['选择版本',function(){
        dialog('选择版本',f.name,f.versions.map(function(g,i){return [catalog.platform(g)+' · '+(g.version||g.title),function(){
          versions[f.name]=i;dismiss();content();menu(f);
        }];}),versionIndex(f));
      }]);
      opts.push(['读取存档',function(){
        var request=dialogs[dialogs.length-1];host.slots(game).then(function(slots){
          if(!opened||dialogs[dialogs.length-1]!==request)return;
          var options=[];slots.forEach(function(slot,i){if(slot)options.push([(i?'手动存档 '+i:'快速存档')+' · '+host.time(slot.time),function(){dismiss();host.start(game,i);}]);});
          dialog('读取存档',options.length?f.name:'这个版本还没有存档',options.concat([['返回',close]]));
        }).catch(function(){pop('读取存档失败');});
      }],[fav(f)?'取消收藏':'收藏',function(){dismiss();toggleFavorite(f);}],
      ['操作说明',function(){dialog('操作说明',host.guide(game),[['返回',close]]);}]);
      dialog(f.name,catalog.platform(game)+' · '+(game.version||game.genre),opts);
    }
    function ok(){
      var d=dialogs[dialogs.length-1];
      if(d){d.options[d.i][1]();return;}
      if(region==='nav'){if(cursor===0||cursor===16)select(cursor);else{select(cursor);if(list.length)region='grid';paint();}}
      else if(region==='keys'){if(key<0){key=0;paint();}else edit(key===36?query.slice(0,-1):key===37?'':query+keys[key]);}
      else if(region==='index'){jump();region='grid';paint();}
      else if(current())host.detail(version(current()));
    }
    function back(){
      clearTimeout(dwell);
      if(dialogs.length){close();return;}
      if(region==='index')region='grid';
      else if(region==='grid')region=category===0?'keys':'nav';
      else if(category===0){region='nav';select(previous);return;}
      else{dialog('退出游戏厅？','收藏和存档会保留。',[['继续浏览',close],['退出游戏厅',function(){dismiss();host.exit();}]]);return;}
      paint();
    }
    function move(dir){
      var d=dialogs[dialogs.length-1],step=dir==='up'||dir==='left'?-1:1;
      if(d){var next=clamp(d.i+step,d.options.length-1);if(d.i===next)return bump();d.i=next;paint();return;}
      var before=[region,cursor,card,key,letter].join();
      if(region==='nav'){
        clearTimeout(dwell);
        if(dir==='up'||dir==='down'){
          cursor=clamp(cursor+step,16);
          if(cursor<16&&cursor!==category)dwell=setTimeout(function(){if(opened&&region==='nav')select(cursor);},260);
        }else if(dir==='right'){if(cursor===0||cursor===16)return select(cursor);select(cursor);if(list.length)region='grid';}
      }else if(region==='grid'){
        if(dir==='left'&&card%columns===0)region=category===0?'keys':'nav';
        else if(dir==='right'&&(card%columns===columns-1||card===list.length-1)){
          if(letters.length){region='index';letter=letters.indexOf(current().letter);}
        }else if(dir==='left'||dir==='right')card+=step;
        else if(dir==='up'&&card>=columns)card-=columns;
        else if(dir==='down'&&Math.floor(card/columns)<Math.floor((list.length-1)/columns))card=Math.min(card+columns,list.length-1);
      }else if(region==='index'){
        if(dir==='left')region='grid';
        else if(dir==='up'||dir==='down'){letter=clamp(letter+step,letters.length-1);jump();}
      }else{
        if(dir==='right'&&(key===-1||key===37||key<36&&key%6===5)){if(list.length)region='grid';}
        else if(dir==='left'){if(key>0&&(key===37||key<36&&key%6!==0))key--;}
        else if(dir==='right'&&key>=0)key=Math.min(37,key+1);
        else if(dir==='down')key=key===-1?0:key<30?key+6:key<36?36+(key%6>=3?1:0):key;
        else if(dir==='up')key=key>=36?(key===36?31:34):Math.max(-1,key-6);
      }
      paint();if(before===[region,cursor,card,key,letter].join())bump();
    }
    function command(k){
      if(!opened)return;
      if(/^(up|down|left|right)$/.test(k))return move(k);
      if(k==='ok')return ok();if(k==='back')return back();if(dialogs.length)return;
      if(k==='more'&&region==='grid')menu(current());
      else if(k==='fav'&&region==='grid')toggleFavorite(current());
      else if(k==='compact')density();else if(k==='pad')hints();
      else if(k==='prev'||k==='next'){region='nav';select(1+(category-1+(k==='next'?1:-1)+15)%15);}
      else if((k==='pgup'||k==='pgdown')&&list.length){
        region='grid';var height=grid.children[0].offsetHeight+14;
        card=clamp(card+(k==='pgup'?-1:1)*columns*Math.max(1,Math.floor(scroll.clientHeight/height)),list.length-1);paint();
      }else if(/^q-[a-z0-9]{0,10}$/i.test(k)){select(0);edit(k.slice(2).toUpperCase());}
    }
    function stop(){clearTimeout(holdTimer);held=owner=null;}
    function press(k,down,id){
      if(!k)return;
      if(!down){if(owner===id&&held===k){var shortOK=k==='ok'&&!longPress;stop();if(shortOK)ok();}return;}
      if(held===k&&owner===id)return;
      stop();held=k;owner=id;longPress=false;
      if(k==='ok'){if(region==='grid'&&!dialogs.length)holdTimer=setTimeout(function(){longPress=true;menu(current());},520);return;}
      command(k);
      if(!opened||! /^(up|down|left|right)$/.test(k))return;
      var delay=170;
      function repeat(){if(!opened||held!==k)return;move(k);delay=Math.max(65,delay-18);holdTimer=setTimeout(repeat,delay);}
      holdTimer=setTimeout(repeat,370);
    }
    function keyboard(ev,down,eventName){
      var raw=eventName||ev.key||'', k={ArrowUp:'up',ArrowDown:'down',ArrowLeft:'left',ArrowRight:'right',Enter:'ok',Escape:'back',Backspace:'back',PageUp:'pgup',PageDown:'pgdown'}[raw];
      if(category===0&&!dialogs.length&&(raw==='Backspace'||region==='keys'&&/^[a-z0-9]$/i.test(raw))){
        if(down)edit(raw==='Backspace'?query.slice(0,-1):query+raw.toUpperCase());
      }else{
        k=k||{x:'more',m:'more',y:'fav',q:'prev',e:'next',v:'compact',t:'pad'}[raw.toLowerCase()];
        if(!k)return false;
        if(!ev.repeat||!down)press(k,down,'keyboard');
      }
      if(ev.preventDefault)ev.preventDefault();return true;
    }
    el.addEventListener('click',function(ev){
      var target=ev.target;while(target!==el&&(!target.getAttribute||!target.getAttribute('data-zone')))target=target.parentNode;
      if(target===el)return;
      var z=target.getAttribute('data-zone'),i=Number(target.getAttribute('data-i'));
      if(dialogs.length&&z!=='modal')return;
      stop();clearTimeout(dwell);
      if(z==='modal'){dialogs[dialogs.length-1].i=i;return ok();}
      region=z;
      if(z==='nav')select(i);
      if(z==='keys'){key=i;if(i>=0)ok();else paint();}
      if(z==='index'){letter=i;ok();}
      if(z==='grid'){card=i;paint();host.detail(version(current()));}
    });
    grid.addEventListener('error',function(ev){if(ev.target.tagName==='IMG')ev.target.style.visibility='hidden';},true);
    window.addEventListener('blur',stop);
    var clockTimer;
    function show(){
      if(!opened){opened=true;generation++;el.style.display='block';scale();clock();clockTimer=setInterval(clock,10000);
        columns=host.prefs().tvCompact?8:6;pad=!!host.prefs().tvPadHints;}
      if(source!==host.games()||sourceLength!==host.games().length){source=host.games();sourceLength=source.length;all=catalog.families(source);}
      buildGroups();find('.tv-total').innerHTML='共 <b>'+all.length+'</b> 款游戏';content();
      if(!replayed){replayed=true;var match=location.hash.match(/^#keys=([^&]*)/i),epoch=generation;
        if(match)match[1].split(',').slice(0,100).forEach(function(token,i){setTimeout(function(){if(opened&&epoch===generation)command(token.toLowerCase());},80+i*135);});}
    }
    function hide(){if(!opened)return;opened=false;stop();clearTimeout(dwell);clearInterval(clockTimer);dialogs=[];find('.tv-dialogs').innerHTML='';el.style.display='none';}
    return {show:show,hide:hide,active:function(){return opened;},keyboard:keyboard,press:press,command:command,pop:pop,stop:stop};
  };
}(window));
