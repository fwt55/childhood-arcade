/* Offline initials search, ES5-compatible for Android 5 WebView. */
(function(root,factory){
  if(typeof module==='object'&&module.exports)module.exports=factory(require('./pinyin-initials-data.js'));
  else root.ArcadePinyin=factory(root.ArcadePinyinData);
}(this,function(groups){
  'use strict';
  var letters=Object.create(null),cache=Object.create(null),cacheSize=0;
  Object.keys(groups).forEach(function(initials){
    var chars=groups[initials];
    for(var i=0;i<chars.length;i++)letters[chars.charAt(i)]=initials;
  });
  var roman={'Ⅰ':'1','Ⅱ':'2','Ⅲ':'3','Ⅳ':'4','Ⅴ':'5','Ⅵ':'6','Ⅶ':'7','Ⅷ':'8','Ⅸ':'9','Ⅹ':'10','Ⅺ':'11','Ⅻ':'12'};
  var punctuation=/[\s\-_,，。·.:：/／()（）\[\]【】“”‘’"'《》〈〉、!?！？+＋&＆]/;
  function romanDigits(text){return String(text||'').toUpperCase().replace(/[Ⅰ-Ⅻ]/g,function(ch){return roman[ch];});}
  function compact(text){return romanDigits(text).replace(/[\s\-_,，。·.:：/／()（）\[\]【】“”‘’"'《》〈〉、!?！？+＋&＆]/g,'');}
  function tokens(text,numericRomans){
    text=String(text||'');
    var key=(numericRomans?'digits:':'omit:')+text;
    if(Object.prototype.hasOwnProperty.call(cache,key))return cache[key];
    var out=[],upper=text.toUpperCase();
    for(var i=0;i<upper.length;i++){
      var ch=upper.charAt(i);
      if(roman[ch]){if(numericRomans)for(var digit=0;digit<roman[ch].length;digit++)out.push(roman[ch].charAt(digit));}
      else if(letters[ch])out.push(letters[ch]);
      else if(/[A-Z0-9]/.test(ch))out.push(ch);
      else if(!punctuation.test(ch))out.push('');
    }
    if(cacheSize>=512){cache=Object.create(null);cacheSize=0;}
    cache[key]=out;cacheSize++;
    return out;
  }
  function matches(text,query){
    query=compact(query);
    if(!/^[A-Z0-9]+$/.test(query))return false;
    return matchTokens(tokens(text,true),query)||matchTokens(tokens(text,false),query);
  }
  function matchTokens(source,query){
    for(var start=0;start<=source.length-query.length;start++){
      var j=0;
      while(j<query.length&&source[start+j].indexOf(query.charAt(j))>=0)j++;
      if(j===query.length)return true;
    }
    return false;
  }
  return {matches:matches,compact:compact};
}));
