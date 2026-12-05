package com.pricepulse.shared

/**
 * Elle işaretleme için sayfaya enjekte edilen JavaScript.
 * Android: Android.onPick(...)  ·  iOS: webkit.messageHandlers.pp.postMessage([...])
 */
object PickerScript {
    val JS: String = """
(function(){
  if (window.__ppInstalled) return; window.__ppInstalled = true;
  var last = null;
  var selOn = false;
  try { selOn = sessionStorage.getItem('__pp_sel') === '1'; } catch(e) {}
  window.__ppMode = function(on){
    selOn = !!on;
    try { sessionStorage.setItem('__pp_sel', on ? '1' : '0'); } catch(e) {}
    if(!on && window.__ppClear) window.__ppClear();
  };
  function post(a,b,c){
    if (window.Android && window.Android.onPick) { window.Android.onPick(a,b,c); }
    else if (window.webkit && window.webkit.messageHandlers && window.webkit.messageHandlers.pp) {
      window.webkit.messageHandlers.pp.postMessage([a,b,c]);
    }
  }
  function ok(s){ return /^[A-Za-z_][A-Za-z0-9_-]*${'$'}/.test(s); }
  function uniqId(el){ return el.id && ok(el.id) && document.querySelectorAll('#'+el.id).length===1; }
  function sel(el){
    var parts=[];
    while(el && el.nodeType===1 && el!==document.body && el!==document.documentElement){
      if(uniqId(el)){ parts.unshift('#'+el.id); return parts.join(' > '); }
      var p=el.tagName.toLowerCase();
      var cls=(typeof el.className==='string'?el.className.trim().split(/\s+/):[]).filter(ok).slice(0,2);
      if(cls.length) p+='.'+cls.join('.');
      var par=el.parentElement;
      if(par){
        var same=Array.prototype.filter.call(par.children,function(x){return x.tagName===el.tagName;});
        if(same.length>1) p+=':nth-of-type('+(same.indexOf(el)+1)+')';
      }
      parts.unshift(p); el=el.parentElement;
    }
    return 'body > '+parts.join(' > ');
  }
  function loose(el){
    var p=el.tagName.toLowerCase();
    if(el.id && ok(el.id)) return '#'+el.id;
    var cls=(typeof el.className==='string'?el.className.trim().split(/\s+/):[]).filter(ok).slice(0,3);
    if(cls.length) return p+'.'+cls.join('.');
    var par=el.parentElement;
    if(par){
      var pc=(typeof par.className==='string'?par.className.trim().split(/\s+/):[]).filter(ok).slice(0,2);
      if(pc.length) return par.tagName.toLowerCase()+'.'+pc.join('.')+' > '+p;
    }
    return '';
  }
  function txt(n){ return ((n.innerText||n.textContent)||'').trim(); }
  window.__ppClear = function(){ if(last){ last.style.outline=last.__po||''; last=null; } };
  document.addEventListener('click', function(e){
    if(!selOn) return;
    e.preventDefault(); e.stopPropagation(); e.stopImmediatePropagation();
    var t=e.target;
    while(t.parentElement && t.parentElement!==document.body){
      var pt=txt(t.parentElement);
      if(pt.length<=18 && pt.length>txt(t).length) t=t.parentElement; else break;
    }
    if(last) last.style.outline=last.__po||'';
    last=t; t.__po=t.style.outline; t.style.outline='3px solid #FF3D00';
    post(sel(t), loose(t), txt(t));
  }, true);
})();
"""

    /** Sayfada, verilen seçicilerden biri rakam içeren bir öğeyi gösterene kadar bekleme denetimi ("1" / "0"). */
    fun readyJs(selectorsJson: String): String =
        "(function(s){for(var i=0;i<s.length;i++){try{var e=document.querySelector(s[i]);" +
            "if(e&&/\\d/.test(e.innerText||e.textContent||''))return '1';}catch(x){}}return '0';})($selectorsJson)"

    const val OUTER_HTML_JS = "(function(){return document.documentElement.outerHTML;})()"
}
