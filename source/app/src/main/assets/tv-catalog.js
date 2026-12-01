(function (root) {
  'use strict';
  var numerals = 'ⅠⅡⅢⅣⅤⅥⅦⅧⅨⅩⅪⅫ';
  function initials(title, aliases) {
    var text = title.toUpperCase().replace(/[Ⅰ-Ⅻ]/g, function (r) { return numerals.indexOf(r) + 1; })
      .replace(/(^|[^A-Z])(VIII|VII|VI|IV|III|II|IX|XII|XI|X|V|I)(?![A-Z])/g, function (_, before, r) {
        return before + ['','I','II','III','IV','V','VI','VII','VIII','IX','X','XI','XII'].indexOf(r);
      });
    var missing = false, key = '';
    for (var i = 0; i < text.length; i++) {
      var code = text.charCodeAt(i), c = text.charAt(i);
      if (/[A-Z0-9]/.test(c)) key += c;
      else if (code >= 0x3400 && code < 0xa000) {
        var initial = root.TV_INITIALS.charAt(code - 0x4e00);
        if (!initial || initial === '?') missing = true;
        else key += initial;
      }
    }
    var fallback = (aliases || '').match(/\b[A-Z][A-Z0-9]+\b/);
    return (missing || !key) && fallback ? fallback[0] : key;
  }
  function platform(g) {
    if (ArcadeLib.isArcade(g)) return '街机';
    return !g.system || g.system === 'nes' ? 'FC' : g.system.toUpperCase();
  }
  var compareTitle;
  if (typeof Intl !== 'undefined' && Intl.Collator) {
    try { compareTitle = new Intl.Collator('zh-CN-u-co-pinyin', {numeric:true}).compare; } catch (ignored) {}
  }
  function families(games) {
    var seen = Object.create(null), list = [];
    games.forEach(function (g) {
      var name = g.title.trim(), fam = seen[name];
      if (!fam) {
        fam = seen[name] = {name:name, versions:[], platforms:[], genres:[], multi:false, aliases:[], key:initials(name,g.aliases)};
        fam.letter = /^[A-Z]/.test(fam.key) ? fam.key[0] : '#';
        list.push(fam);
      }
      fam.versions.push(g);
      [ [fam.platforms, platform(g)], [fam.genres, g.genre] ].forEach(function (pair) {
        if (pair[1] && pair[0].indexOf(pair[1]) === -1) pair[0].push(pair[1]);
      });
      fam.multi = fam.multi || /双人|多人|四人|轮流|[2-4]P/i.test(g.players);
      fam.aliases.push((g.aliases || '').toUpperCase());
    });
    return list.sort(function (a,b) {
      if (a.letter !== b.letter && (a.letter === '#' || b.letter === '#')) return a.letter === '#' ? 1 : -1;
      if (a.letter !== b.letter) return a.letter < b.letter ? -1 : 1;
      if (compareTitle) return compareTitle(a.name,b.name);
      return a.key < b.key ? -1 : a.key > b.key ? 1 : a.name.localeCompare(b.name);
    });
  }
  function search(list,q) {
    if (!q) return list;
    var ranks = [[],[],[]];
    list.forEach(function (f) {
      var i = f.key.indexOf(q);
      if (i === 0) ranks[0].push(f);
      else if (i > 0) ranks[1].push(f);
      else if (f.aliases.some(function (a) { return a.indexOf(q) >= 0; })) ranks[2].push(f);
    });
    return ranks[0].concat(ranks[1],ranks[2]);
  }
  root.TVCatalog = { families:families, search:search, platform:platform };
}(window));
