'use strict';
/* وتر — طبقة الويب (PWA).
   بتشتغل بس لما الصفحة تتفتح في متصفح عادي. على أندرويد/آيفون/ويندوز الجسر الأصلي
   بيكون موجود قبل الملف ده، فبنسيب ونخرج من غير ما نلمس حاجة. */

(function () {
  if (window.watrDesktop || window.WatrNative) return;
  if (!(location.protocol === 'https:' || location.protocol === 'http:')) return;

  var DB_NAME = 'watr-web';
  var STORE = 'files';
  var dbPromise = null;
  var urlCache = new Map();
  var MAX_TOTAL = 1200 * 1024 * 1024; /* حدود عملية لتخزين المتصفح */

  var AUDIO = ['mp3', 'm4a', 'aac', 'wav', 'ogg', 'oga', 'flac', 'opus', 'm4b', 'weba'];
  var VIDEO = ['mp4', 'm4v', 'mov', 'mkv', 'webm', 'avi', 'ts', '3gp', 'mpg', 'mpeg'];

  function extOf(name) {
    var i = String(name || '').lastIndexOf('.');
    return i < 0 ? '' : String(name).slice(i + 1).toLowerCase();
  }
  function kindOf(name) {
    var e = extOf(name);
    if (VIDEO.indexOf(e) >= 0) return 'video';
    if (AUDIO.indexOf(e) >= 0) return 'audio';
    return '';
  }
  function titleOf(name) {
    var n = String(name || '');
    var i = n.lastIndexOf('.');
    return i > 0 ? n.slice(0, i) : n;
  }

  function openDb() {
    if (dbPromise) return dbPromise;
    dbPromise = new Promise(function (resolve, reject) {
      if (!window.indexedDB) { reject(new Error('المتصفح مش بيدعم التخزين')); return; }
      var req = indexedDB.open(DB_NAME, 1);
      req.onupgradeneeded = function () {
        var db = req.result;
        if (!db.objectStoreNames.contains(STORE)) db.createObjectStore(STORE, { keyPath: 'id' });
      };
      req.onsuccess = function () { resolve(req.result); };
      req.onerror = function () { reject(req.error || new Error('فشل فتح التخزين')); };
    });
    return dbPromise;
  }

  function tx(mode) {
    return openDb().then(function (db) {
      return db.transaction(STORE, mode).objectStore(STORE);
    });
  }

  function allRecords() {
    return tx('readonly').then(function (store) {
      return new Promise(function (resolve, reject) {
        var out = [];
        var req = store.openCursor();
        req.onsuccess = function () {
          var cur = req.result;
          if (cur) { out.push(cur.value); cur.continue(); } else { resolve(out); }
        };
        req.onerror = function () { reject(req.error); };
      });
    });
  }

  function putRecord(rec) {
    return tx('readwrite').then(function (store) {
      return new Promise(function (resolve, reject) {
        var req = store.put(rec);
        req.onsuccess = function () { resolve(rec); };
        req.onerror = function () { reject(req.error); };
      });
    });
  }

  function urlFor(rec) {
    if (urlCache.has(rec.id)) return urlCache.get(rec.id);
    var u = URL.createObjectURL(rec.blob);
    urlCache.set(rec.id, u);
    return u;
  }

  function itemOf(rec) {
    var kind = kindOf(rec.name);
    return {
      id: rec.id,
      title: titleOf(rec.name),
      path: 'web/' + rec.id,
      folder: rec.folder || 'ملفاتي',
      kind: kind,
      ext: extOf(rec.name),
      size: rec.size || (rec.blob ? rec.blob.size : 0),
      date: rec.date || Date.now(),
      dur: 0,
      artist: '',
      album: '',
      url: urlFor(rec)
    };
  }

  function scan() {
    return allRecords().then(function (recs) {
      recs.sort(function (a, b) { return (b.date || 0) - (a.date || 0); });
      var items = recs.filter(function (r) { return kindOf(r.name); }).map(itemOf);
      return JSON.stringify(items);
    }).catch(function () { return '[]'; });
  }

  function browse(path) {
    return scan().then(function (json) {
      var items = JSON.parse(json);
      var here = path || 'imported';
      if (here.indexOf('imported/') === 0) {
        var name = here.slice('imported/'.length);
        var inside = items.filter(function (i) { return (i.folder || 'ملفاتي') === name; });
        return JSON.stringify({ path: here, parent: 'imported', dirs: [], files: inside });
      }
      var seen = {};
      var dirs = [];
      items.forEach(function (i) {
        var f = i.folder || 'ملفاتي';
        if (!seen[f]) { seen[f] = 1; dirs.push({ name: f, path: 'imported/' + f }); }
      });
      dirs.sort(function (a, b) { return String(a.name).localeCompare(String(b.name), 'ar'); });
      return JSON.stringify({ path: 'imported', parent: '', dirs: dirs, files: items });
    });
  }

  function roots() {
    return Promise.resolve(JSON.stringify([{ name: 'ملفاتي', path: 'imported' }]));
  }

  function info() {
    return JSON.stringify({ version: '1.0.35', pkg: 'com.elgonady.watrweb', platform: 'web' });
  }

  function setPrefs() { /* الواجهة بتحفظ في localStorage بنفسها */ }

  function toast(msg) {
    if (typeof window.toast === 'function') { try { window.toast(msg); return; } catch (e) { } }
  }

  function addFiles(files) {
    var list = Array.prototype.slice.call(files || []);
    return allRecords().then(function (recs) {
      var total = recs.reduce(function (s, r) { return s + (r.size || 0); }, 0);
      var skipped = 0;
      var added = 0;
      var chain = Promise.resolve();
      list.forEach(function (f) {
        var kind = kindOf(f.name);
        if (!kind) { skipped++; return; }
        if (total + f.size > MAX_TOTAL) { skipped++; return; }
        total += f.size;
        chain = chain.then(function () {
          var id = 'w' + Math.abs(hash(f.name + ':' + f.size + ':' + (f.lastModified || 0))).toString(36);
          var rel = '';
          try { rel = f.webkitRelativePath || ''; } catch (e) { rel = ''; }
          var folder = 'ملفاتي';
          if (rel && rel.indexOf('/') > 0) {
            var parts = rel.split('/');
            parts.pop();
            folder = parts.join(' / ');
          }
          return putRecord({ id: id, name: f.name, folder: folder, size: f.size, date: f.lastModified || Date.now(), blob: f }).then(function () { added++; });
        });
      });
      return chain.then(function () { return { added: added, skipped: skipped }; });
    });
  }

  function hash(str) {
    var h = 0;
    for (var i = 0; i < str.length; i++) { h = ((h << 5) - h + str.charCodeAt(i)) | 0; }
    return h;
  }

  function pickFolder() {
    var input = document.createElement('input');
    input.type = 'file';
    input.multiple = true;
    input.accept = 'audio/*,video/*';
    /* المتصفحات اللي بتدعم اختيار مجلد كامل بتختاره، والباقي بيرجع لاختيار ملفات عادي */
    try { input.webkitdirectory = true; input.directory = true; } catch (e) { }
    input.style.position = 'fixed';
    input.style.left = '-9999px';
    document.body.appendChild(input);
    input.addEventListener('change', function () {
      var files = input.files;
      setTimeout(function () { if (input.parentNode) input.parentNode.removeChild(input); }, 1000);
      if (!files || !files.length) return;
      toast('بنجهّز الملفات…');
      addFiles(files).then(function (res) {
        if (res.added) {
          toast(res.added + ' ملف اتضاف للمكتبة');
          if (typeof window.rescan === 'function') window.rescan();
        } else {
          toast('مفيش ملف صوت أو فيديو في اللي اخترته');
        }
        if (res.skipped) setTimeout(function () { toast('بعض الملفات مش مدعومة أو مساحتها أكبر من المتاح'); }, 2600);
      }).catch(function (e) { toast('مش قادر أحفظ الملفات: ' + (e && e.message ? e.message : '')); });
    });
    input.click();
  }

  window.watrDesktop = {
    scan: scan,
    browse: browse,
    roots: roots,
    pickFolder: pickFolder,
    setPrefs: setPrefs,
    info: info
  };

  /* ---- لمسات الويب: مساحة الأمان في الآيفون + التشغيل من الشاشة الرئيسية ---- */
  function standalone() {
    return (window.navigator && window.navigator.standalone) ||
      (window.matchMedia && window.matchMedia('(display-mode: standalone)').matches);
  }

  function appChrome() {
    /* إحساس التطبيق: مفيش سكرول للصفحة، مفيش سحب مطاطي، مفيش زوم أو تحديد،
       ومساحة الأمان في الآيفون محسوبة. */
    var css =
      'html,body{overflow:hidden;overscroll-behavior:none;-webkit-text-size-adjust:100%}' +
      'body{-webkit-user-select:none;user-select:none;-webkit-touch-callout:none;' +
      '-webkit-tap-highlight-color:transparent;touch-action:manipulation}' +
      '#screens{overscroll-behavior-y:contain}' +
      '#nav{padding-bottom:calc(4px + env(safe-area-inset-bottom))}' +
      '#layers .vplayer .vtop{padding-top:calc(6px + env(safe-area-inset-top))}' +
      'input,textarea{-webkit-user-select:text;user-select:text}';
    try {
      var style = document.createElement('style');
      style.setAttribute('data-watr-web', '1');
      style.textContent = css;
      document.head.appendChild(style);
    } catch (e) { }
  }

  function registerSw() {
    if (!('serviceWorker' in navigator)) return;
    window.addEventListener('load', function () {
      navigator.serviceWorker.register('sw.js').catch(function () { });
    });
  }

  function askPersist() {
    try {
      if (navigator.storage && navigator.storage.persist) navigator.storage.persist();
    } catch (e) { }
  }

  if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', function () { appChrome(); });
  } else {
    appChrome();
  }
  registerSw();
  askPersist();
})();
