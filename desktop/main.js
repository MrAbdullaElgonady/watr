'use strict';
const { app, BrowserWindow, ipcMain, dialog, protocol, net, Menu, shell } = require('electron');
const path = require('path');
const fs = require('fs');
const os = require('os');
const crypto = require('crypto');
const { pathToFileURL } = require('url');
const { Readable } = require('stream');

const MIME = {
  mp3: 'audio/mpeg', m4a: 'audio/mp4', m4b: 'audio/mp4', aac: 'audio/aac', wav: 'audio/wav',
  ogg: 'audio/ogg', oga: 'audio/ogg', opus: 'audio/ogg', flac: 'audio/flac', wma: 'audio/x-ms-wma',
  mp4: 'video/mp4', m4v: 'video/mp4', mov: 'video/quicktime', webm: 'video/webm', mkv: 'video/x-matroska',
  avi: 'video/x-msvideo', wmv: 'video/x-ms-wmv', flv: 'video/x-flv', ts: 'video/mp2t', mpg: 'video/mpeg',
  mpeg: 'video/mpeg', '3gp': 'video/3gpp'
};
function mimeOf(p) {
  const e = (p.split('.').pop() || '').toLowerCase();
  return MIME[e] || 'application/octet-stream';
}

const AUDIO = ['mp3', 'm4a', 'aac', 'wav', 'ogg', 'oga', 'flac', 'opus', 'wma', 'm4b'];
const VIDEO = ['mp4', 'mkv', 'webm', 'avi', 'mov', 'm4v', 'wmv', 'flv', 'ts', 'mpg', 'mpeg', '3gp'];
const MAX_FILES = 6000;

// أي استثناء في العملية الرئيسية ما يطلعش رسالة خطأ للمستخدم، يتكتب في ملف لوج بدالها.
function logLine(msg) {
  try {
    const f = path.join(app.getPath('userData'), 'watr-error.log');
    fs.appendFileSync(f, new Date().toISOString() + ' ' + msg + '\n');
  } catch (e) { }
}
process.on('uncaughtException', (e) => { logLine('uncaught: ' + (e && e.stack || e)); });
process.on('unhandledRejection', (e) => { logLine('rejection: ' + (e && e.stack || e)); });

let win = null;
let prefsFile = null;
let prefs = {};

function loadPrefs() {
  prefsFile = path.join(app.getPath('userData'), 'watr-prefs.json');
  try { prefs = JSON.parse(fs.readFileSync(prefsFile, 'utf8')); } catch (e) { prefs = {}; }
}
function savePrefs() {
  try { fs.writeFileSync(prefsFile, JSON.stringify(prefs)); } catch (e) { }
}

function mediaKind(name) {
  const e = name.split('.').pop().toLowerCase();
  if (VIDEO.indexOf(e) >= 0) return 'video';
  if (AUDIO.indexOf(e) >= 0) return 'audio';
  return '';
}
function item(full, st, folderName) {
  return {
    id: 'd' + Buffer.from(full).toString('hex').slice(-24),
    title: path.basename(full).replace(/\.[^.]+$/, ''),
    path: full,
    folder: folderName,
    kind: mediaKind(full),
    ext: path.extname(full).replace('.', '').toLowerCase(),
    size: st.size,
    date: st.mtimeMs,
    dur: 0,
    artist: '',
    album: '',
    url: 'watr://m/' + encodeURIComponent(full)
  };
}

function roots() {
  const out = [];
  const add = (name, p) => { try { if (p && fs.existsSync(p) && !out.some(x => x.path === p)) out.push({ name, path: p }); } catch (e) { } };
  add('الموسيقى', app.getPath('music'));
  add('الفيديوهات', app.getPath('videos'));
  add('التنزيلات', app.getPath('downloads'));
  add('المستندات', app.getPath('documents'));
  add('مجلد المستخدم', os.homedir());
  (prefs.extraRoots || []).forEach(p => add(path.basename(p) || p, p));
  return out;
}

function walk(dir, depth, out) {
  if (depth > 6 || out.length >= MAX_FILES) return;
  let list;
  try { list = fs.readdirSync(dir, { withFileTypes: true }); } catch (e) { return; }
  for (const f of list) {
    if (out.length >= MAX_FILES) return;
    if (f.name.startsWith('.')) continue;
    const full = path.join(dir, f.name);
    if (f.isDirectory()) {
      if (['node_modules', 'AppData', 'Windows', 'Program Files', '$Recycle.Bin', 'ProgramData'].indexOf(f.name) >= 0) continue;
      walk(full, depth + 1, out);
    } else if (mediaKind(f.name)) {
      let st;
      try { st = fs.statSync(full); } catch (e) { continue; }
      out.push(item(full, st, path.basename(dir)));
    }
  }
}

// ---------------- التحديث من جوه التطبيق ----------------
const UPDATE_REPO = 'MrAbdullaElgonady/watr';
let updateInfo = null;
let updateFile = null;

function sendUpdate(evt) {
  try { if (win && win.webContents) win.webContents.send('app:update', evt); } catch (e) { }
}

function verParts(v) {
  return String(v || '').replace(/^v/, '').split('.').map(function (n) { return parseInt(n, 10) || 0; });
}

function isNewer(candidate, current) {
  const a = verParts(candidate);
  const b = verParts(current);
  const len = Math.max(a.length, b.length);
  for (let i = 0; i < len; i++) {
    const x = a[i] || 0;
    const y = b[i] || 0;
    if (x > y) return true;
    if (x < y) return false;
  }
  return false;
}

const UPDATE_SITE = 'https://elgonady.com/downloads/watr-version.json';

/** المصدر الأساسي: ملف صغير على موقع وتر. */
/** بياخد "sha256:abc…" أو "abc…" وبيرجع ٦٤ حرف hex صغيرة، أو null لو مش صالحة. */
function normSha(v) {
  const s = String(v || '').trim().toLowerCase().replace(/^sha256:/, '');
  return /^[0-9a-f]{64}$/.test(s) ? s : null;
}

async function checkSiteUpdate() {
  try {
    // كاسر كاش: نفس الملف بيتغيّر في مكانه مع كل إصدار
    const res = await net.fetch(UPDATE_SITE + '?t=' + Date.now(), { headers: { 'User-Agent': 'Watr', 'Cache-Control': 'no-cache' } });
    if (!res.ok) return null;
    const j = await res.json();
    const version = String(j.version || '').replace(/^v/, '').trim();
    if (!version) return null;
    const tag = 'v' + version;
    if (!isNewer(tag, app.getVersion())) return null;
    // windows في ملف الإصدارات كائن فيه url و sha256 و size — مش نص
    const w = (j.windows && typeof j.windows === 'object') ? j.windows : null;
    const url = String((w && w.url) || '').trim();
    if (!url) return null;
    return {
      tag: tag,
      url: url,
      size: Number((w && w.size) || 0),
      sha256: normSha(w && w.sha256),
      notes: String((w && w.notes) || j.notes || '').slice(0, 400)
    };
  } catch (e) {
    return null;
  }
}

async function checkUpdate() {
  try {
    const site = await checkSiteUpdate();
    if (site) { updateInfo = site; sendUpdate({ type: 'upd', tag: site.tag, notes: site.notes, size: site.size }); return; }
    const res = await net.fetch('https://api.github.com/repos/' + UPDATE_REPO + '/releases/latest', {
      headers: { 'User-Agent': 'Watr', 'Accept': 'application/vnd.github+json' }
    });
    if (!res.ok) { sendUpdate({ type: 'upd', none: true }); return; }
    const rel = await res.json();
    const tag = rel.tag_name || '';
    if (!isNewer(tag, app.getVersion())) { sendUpdate({ type: 'upd', none: true }); return; }
    const asset = (rel.assets || []).find(function (a) { return /^Watr-Setup-.*\.exe$/i.test(a.name); });
    if (!asset) { sendUpdate({ type: 'upd', none: true }); return; }
    updateInfo = { tag: tag, url: asset.browser_download_url, size: asset.size, sha256: normSha(asset.digest), notes: String(rel.body || '').slice(0, 400) };
    sendUpdate({ type: 'upd', tag: tag, notes: updateInfo.notes, size: updateInfo.size });
  } catch (e) {
    logLine('update check: ' + e);
    sendUpdate({ type: 'upd', none: true });
  }
}

async function downloadUpdate() {
  try {
    if (!updateInfo) await checkUpdate();
    if (!updateInfo) return;
    const dir = path.join(app.getPath('userData'), 'updates');
    fs.mkdirSync(dir, { recursive: true });
    const dest = path.join(dir, 'Watr-Setup-' + updateInfo.tag.replace(/^v/, '') + '.exe');
    const res = await net.fetch(updateInfo.url);
    if (!res.ok || !res.body) throw new Error('HTTP ' + res.status);
    const total = Number(res.headers.get('content-length')) || updateInfo.size || 0;
    const chunks = [];
    let got = 0;
    let lastPct = -1;
    const reader = res.body.getReader();
    for (;;) {
      const step = await reader.read();
      if (step.done) break;
      chunks.push(Buffer.from(step.value));
      got += step.value.length;
      const pct = total ? Math.round(got * 100 / total) : 0;
      if (pct !== lastPct) { lastPct = pct; sendUpdate({ type: 'updProgress', pct: pct }); }
    }
    const buf = Buffer.concat(chunks);
    if (total && buf.length !== total) throw new Error('incomplete');
    // مفيش بصمة = مفيش تثبيت: بنوجّه لصفحة التحميل
    if (!updateInfo.sha256) {
      sendUpdate({ type: 'updError', msg: 'مفيش بصمة للتحديث — بنفتحلك صفحة التحميل' });
      try { shell.openExternal('https://elgonady.com/watr/'); } catch (_) {}
      return;
    }
    const gotSha = crypto.createHash('sha256').update(buf).digest('hex');
    if (gotSha !== updateInfo.sha256) {
      try { if (fs.existsSync(dest)) fs.unlinkSync(dest); } catch (_) {}
      sendUpdate({ type: 'updError', msg: 'الملف اللي اتحمّل مش سليم — التحديث اتلغى. نزّل النسخة من صفحة التحميل.' });
      return;
    }
    fs.writeFileSync(dest, buf);
    updateFile = dest;
    sendUpdate({ type: 'updDone' });
  } catch (e) {
    logLine('update download: ' + e);
    sendUpdate({ type: 'updError', msg: 'التنزيل وقف' });
  }
}

function installUpdate() {
  try {
    if (!updateFile || !fs.existsSync(updateFile)) { sendUpdate({ type: 'updError', msg: 'ملف التحديث مش موجود' }); return; }
    require('child_process').spawn(updateFile, [], { detached: true, stdio: 'ignore' }).unref();
    setTimeout(function () { app.quit(); }, 500);
  } catch (e) {
    logLine('update install: ' + e);
    sendUpdate({ type: 'updError', msg: 'مش قادر أشغّل المثبّت' });
  }
}

ipcMain.handle('update:check', function () { checkUpdate(); return true; });
ipcMain.handle('update:download', function () { downloadUpdate(); return true; });
ipcMain.handle('update:install', function () { installUpdate(); return true; });

ipcMain.handle('media:scan', async () => {
  const out = [];
  for (const r of roots()) {
    try { walk(r.path, 0, out); } catch (e) { logLine('scan ' + r.path + ': ' + e); }
    // نفسح فرصة للواجهة تتنفس عشان الويندوز ما يقولش Not Responding
    await new Promise((res) => setImmediate(res));
  }
  return JSON.stringify(out);
});

ipcMain.handle('media:browse', (_e, p) => {
  const res = { path: p, parent: '', dirs: [], files: [] };
  try {
    let dir = p;
    if (!dir || !fs.existsSync(dir)) dir = app.getPath('music');
    res.path = dir;
    res.parent = path.dirname(dir) === dir ? '' : path.dirname(dir);
    const list = fs.readdirSync(dir, { withFileTypes: true });
    list.forEach(f => {
      if (f.name.startsWith('.')) return;
      const full = path.join(dir, f.name);
      if (f.isDirectory()) { res.dirs.push({ name: f.name, path: full }); return; }
      if (!mediaKind(f.name)) return;
      let st; try { st = fs.statSync(full); } catch (e) { return; }
      res.files.push(item(full, st, path.basename(dir)));
    });
    res.dirs.sort((a, b) => a.name.localeCompare(b.name, 'ar'));
    res.files.sort((a, b) => a.title.localeCompare(b.title, 'ar'));
  } catch (e) { }
  return JSON.stringify(res);
});

ipcMain.handle('media:roots', () => JSON.stringify(roots()));

ipcMain.handle('media:pick', async () => {
  const r = await dialog.showOpenDialog(win, { properties: ['openDirectory', 'multiSelections'] });
  if (!r.canceled && r.filePaths.length) {
    prefs.extraRoots = (prefs.extraRoots || []).concat(r.filePaths);
    savePrefs();
    if (win) win.webContents.send('app:menu', 'rescan');
  }
  return JSON.stringify(prefs.extraRoots || []);
});

ipcMain.handle('prefs:set', (_e, json) => {
  try { prefs.ui = JSON.parse(json); savePrefs(); } catch (e) { }
  return true;
});

ipcMain.handle('app:info', () => JSON.stringify({
  version: app.getVersion(), pkg: 'com.elgonady.watrdesktop', platform: 'windows'
}));

protocol.registerSchemesAsPrivileged([
  { scheme: 'watr', privileges: { standard: true, secure: true, supportFetchAPI: true, stream: true, bypassCSP: true } }
]);

function menu() {
  return Menu.buildFromTemplate([
    {
      label: 'وتر', submenu: [
        { label: 'تحديث المكتبة', accelerator: 'F5', click: () => win && win.webContents.send('app:menu', 'rescan') },
        { label: 'بحث', accelerator: 'CmdOrCtrl+F', click: () => win && win.webContents.send('app:menu', 'search') },
        { label: 'مؤقت النوم', click: () => win && win.webContents.send('app:menu', 'sleep') },
        { type: 'separator' },
        { label: 'الإعدادات', click: () => win && win.webContents.send('app:menu', 'settings') },
        { type: 'separator' },
        { label: 'خروج', role: 'quit' }
      ]
    },
    {
      label: 'تشغيل', submenu: [
        { label: 'تشغيل/إيقاف', accelerator: 'Space', click: () => win && win.webContents.send('app:menu', 'toggle') },
        { label: 'التالي', accelerator: 'CmdOrCtrl+Right', click: () => win && win.webContents.send('app:menu', 'next') },
        { label: 'السابق', accelerator: 'CmdOrCtrl+Left', click: () => win && win.webContents.send('app:menu', 'prev') }
      ]
    },
    {
      label: 'مساعدة', submenu: [
        { label: 'عن وتر', click: () => win && win.webContents.send('app:menu', 'about') },
        { label: 'صفحة وتر', click: () => shell.openExternal('https://elgonady.com/watr/') }
      ]
    }
  ]);
}

function createWindow() {
  win = new BrowserWindow({
    width: 1120, height: 780, minWidth: 420, minHeight: 520,
    backgroundColor: '#F3F6EC',
    title: 'وتر',
    webPreferences: {
      preload: path.join(__dirname, 'preload.js'),
      contextIsolation: true,
      nodeIntegration: false,
      sandbox: false
    }
  });
  win.loadFile(path.join(__dirname, 'ui', 'index.html'));
  win.webContents.on('render-process-gone', (_e, d) => { logLine('renderer gone: ' + JSON.stringify(d)); });
  win.webContents.on('preload-error', (_e, p2, err) => { logLine('preload ' + p2 + ': ' + err); });
  win.webContents.on('did-fail-load', (_e, code, desc, url) => { logLine('did-fail-load ' + code + ' ' + desc + ' ' + url); });
  win.on('closed', () => { win = null; });
}

app.whenReady().then(() => {
  loadPrefs();
  protocol.handle('watr', (req) => {
    try {
      const u = new URL(req.url);
      const p = decodeURIComponent(u.pathname.replace(/^\//, ''));
      let st = null;
      try { st = fs.statSync(p); } catch (e) { st = null; }
      if (!st || !st.isFile()) return new Response('missing', { status: 404 });
      const type = mimeOf(p);
      const total = st.size;
      if (req.method === 'HEAD') {
        return new Response(null, { status: 200, headers: { 'Content-Type': type, 'Content-Length': String(total), 'Accept-Ranges': 'bytes', 'Access-Control-Allow-Origin': '*' } });
      }
      const range = req.headers.get('range');
      const m = range ? /bytes=(\d*)-(\d*)/.exec(range) : null;
      if (m) {
        let start = m[1] ? parseInt(m[1], 10) : 0;
        let end = m[2] ? parseInt(m[2], 10) : total - 1;
        if (!isFinite(start) || start < 0) start = 0;
        if (!isFinite(end) || end >= total) end = total - 1;
        if (start > end) return new Response('bad range', { status: 416, headers: { 'Content-Range': 'bytes */' + total } });
        return new Response(Readable.toWeb(fs.createReadStream(p, { start, end })), {
          status: 206,
          headers: {
            'Content-Type': type,
            'Content-Length': String(end - start + 1),
            'Content-Range': 'bytes ' + start + '-' + end + '/' + total,
            'Accept-Ranges': 'bytes',
            'Access-Control-Allow-Origin': '*'
          }
        });
      }
      return new Response(Readable.toWeb(fs.createReadStream(p)), {
        status: 200,
        headers: { 'Content-Type': type, 'Content-Length': String(total), 'Accept-Ranges': 'bytes', 'Access-Control-Allow-Origin': '*' }
      });
    } catch (e) {
      logLine('watr:// ' + req.url + ': ' + e);
      return new Response('error', { status: 500 });
    }
  });
  Menu.setApplicationMenu(menu());
  createWindow();
  app.on('activate', () => { if (BrowserWindow.getAllWindows().length === 0) createWindow(); });
});

app.on('window-all-closed', () => { if (process.platform !== 'darwin') app.quit(); });
