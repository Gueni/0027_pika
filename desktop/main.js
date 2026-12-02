const { app, BrowserWindow, ipcMain, protocol, net, shell, dialog, nativeTheme } = require('electron');
const path = require('path');
const fs = require('fs');
const fsp = fs.promises;
const { pathToFileURL } = require('url');
const piexif = require('piexifjs');
const { Library } = require('./lib/library');
const crypto = require('crypto');

// ---------------- PIN lock ----------------
const lock = { unlocked: false, hiddenAt: 0, file: null, fails: 0, until: 0 };
const RELOCK_MS = 60000; // minimized longer than this → ask again
function lockData() { try { return JSON.parse(fs.readFileSync(lock.file, 'utf8')); } catch { return null; } }
function pinHash(pin, salt) { return crypto.scryptSync(String(pin), salt, 32).toString('hex'); }
function relock() { if (lock.unlocked && lockData()) { lock.unlocked = false; send('lock:locked'); } }
// Library/file access only once the PIN was entered.
const rawHandle = ipcMain.handle.bind(ipcMain);
ipcMain.handle = (ch, fn) => rawHandle(ch, (...a) => {
  if (!lock.unlocked && !ch.startsWith('lock:') && ch !== 'app:theme') throw new Error('locked');
  return fn(...a);
});
ipcMain.handle('lock:info', () => ({ hasPin: !!lockData(), unlocked: lock.unlocked, wait: Math.max(0, Math.ceil((lock.until - Date.now()) / 1000)) }));
ipcMain.handle('lock:set', (_, pin) => {
  if (!/^\d{4}$/.test(pin)) return false;
  if (lockData() && !lock.unlocked) return false;
  const salt = crypto.randomBytes(16).toString('hex');
  fs.mkdirSync(path.dirname(lock.file), { recursive: true });
  fs.writeFileSync(lock.file, JSON.stringify({ salt, hash: pinHash(pin, salt) }));
  lock.unlocked = true;
  return true;
});
ipcMain.handle('lock:check', (_, pin) => {
  const d = lockData();
  if (!d) { lock.unlocked = true; return { ok: true }; }
  const wait = Math.ceil((lock.until - Date.now()) / 1000);
  if (wait > 0) return { ok: false, wait };
  const ok = crypto.timingSafeEqual(Buffer.from(pinHash(pin, d.salt), 'hex'), Buffer.from(d.hash, 'hex'));
  if (ok) { lock.unlocked = true; lock.fails = 0; return { ok: true }; }
  if (++lock.fails >= 5) { lock.fails = 0; lock.until = Date.now() + 30000; return { ok: false, wait: 30 }; }
  return { ok: false, left: 5 - lock.fails };
});

protocol.registerSchemesAsPrivileged([
  { scheme: 'pika', privileges: { standard: true, secure: true, supportFetchAPI: true, stream: true, bypassCSP: true, corsEnabled: true } },
]);

// Debug aid: PIKA_USERDATA=<dir> runs with a separate profile (tests).
if (process.env.PIKA_USERDATA) app.setPath('userData', process.env.PIKA_USERDATA);

let win;
let lib;

function send(channel, payload) {
  if (win && !win.isDestroyed()) win.webContents.send(channel, payload);
}

async function fileResponse(file, request) {
  const r = await net.fetch(pathToFileURL(file).toString(), { bypassCustomProtocolHandlers: true, headers: request.headers });
  // Allow the page to read pixels (editor canvas) — everything is local to this app.
  const headers = new Headers(r.headers);
  headers.set('Access-Control-Allow-Origin', '*');
  headers.set('Cache-Control', 'max-age=31536000');
  return new Response(r.body, { status: r.status, statusText: r.statusText, headers });
}

async function createWindow() {
  win = new BrowserWindow({
    width: 1440,
    height: 920,
    minWidth: 900,
    minHeight: 600,
    backgroundColor: '#0f0e14',
    title: 'Pika',
    icon: path.join(__dirname, 'icon.png'),
    titleBarStyle: 'hidden',
    titleBarOverlay: { color: '#00000000', symbolColor: '#e5e1ea', height: 40 },
    webPreferences: { preload: path.join(__dirname, 'preload.js'), contextIsolation: true, sandbox: false },
  });
  win.removeMenu();
  win.on('minimize', () => { lock.hiddenAt = Date.now(); });
  win.on('restore', () => { if (lock.hiddenAt && Date.now() - lock.hiddenAt > RELOCK_MS) relock(); lock.hiddenAt = 0; });
  // External links (Google Maps etc.) open in the normal browser.
  win.webContents.setWindowOpenHandler(({ url }) => {
    if (/^https?:/.test(url)) shell.openExternal(url);
    return { action: 'deny' };
  });
  await win.loadFile(path.join(__dirname, 'renderer', 'index.html'));
  // Debug aid: PIKA_SHOT=<file.png> captures the window after startup.
  if (process.env.PIKA_SHOT) {
    setTimeout(async () => {
      const img = await win.webContents.capturePage();
      fs.writeFileSync(process.env.PIKA_SHOT, img.toPNG());
    }, +(process.env.PIKA_SHOT_DELAY || 9000));
  }
  if (process.env.PIKA_JS) {
    // Debug aid: run a snippet in the page (used for automated UI checks).
    setTimeout(() => win.webContents.executeJavaScript(process.env.PIKA_JS)
      .then((r) => {
        console.log('PIKA_JS_RESULT', JSON.stringify(r));
        if (process.env.PIKA_JS_OUT) fs.writeFileSync(process.env.PIKA_JS_OUT, JSON.stringify(r));
      })
      .catch((e) => { console.log('PIKA_JS_ERROR', String(e)); if (process.env.PIKA_JS_OUT) fs.writeFileSync(process.env.PIKA_JS_OUT, 'ERROR ' + String(e)); }), 4000);
  }
}

app.whenReady().then(async () => {
  lock.file = path.join(app.getPath('userData'), 'lock.json');
  lib = new Library(path.join(app.getPath('userData'), 'library'));
  await lib.load();
  if (!lib.roots.length) {
    const guess = ['D:\\PHOTOS', path.join(app.getPath('home'), 'Pictures')].find((p) => fs.existsSync(p));
    if (guess) lib.roots = [guess];
  }
  lib.on('status', (s) => send('lib:status', s));
  lib.on('changed', () => send('lib:changed'));

  // pika://thumb/?p=<path>  pika://file/?p=<path>  pika://preview/?p=<path>
  protocol.handle('pika', async (request) => {
    const u = new URL(request.url);
    if (!lock.unlocked) return new Response('locked', { status: 403 });
    const p = u.searchParams.get('p');
    if (!p) return new Response('missing', { status: 400 });
    try {
      if (u.hostname === 'thumb') {
        const t = await lib.thumb(p, true);
        return t ? fileResponse(t, request) : new Response('no thumb', { status: 404 });
      }
      if (u.hostname === 'preview') {
        const t = await lib.preview(p);
        return t ? fileResponse(t, request) : new Response('no preview', { status: 404 });
      }
      if (u.hostname === 'file') return fileResponse(p, request);
    } catch (e) {
      return new Response(String(e), { status: 500 });
    }
    return new Response('not found', { status: 404 });
  });

  await createWindow();
  lib.scan().then(() => lib.watch());
});

app.on('window-all-closed', () => {
  if (lib) lib.save();
  app.quit();
});

// ---------------- IPC ----------------

ipcMain.handle('lib:list', () => lib.list());
ipcMain.handle('lib:albums', () => lib.albums());
ipcMain.handle('lib:status', () => ({ ...lib.status, roots: lib.roots, places: Object.keys(lib.places).length }));
ipcMain.handle('lib:rescan', () => lib.scan());
ipcMain.handle('lib:address', (_, lat, lng) => lib.address(lat, lng));
ipcMain.handle('lib:favorite', (_, paths, value) => { paths.forEach((p) => lib.toggleFavorite(p, value)); return true; });

ipcMain.handle('lib:addRoot', async () => {
  const r = await dialog.showOpenDialog(win, { title: 'Add a photo folder', properties: ['openDirectory'] });
  if (r.canceled || !r.filePaths[0]) return lib.roots;
  await lib.setRoots([...new Set([...lib.roots, r.filePaths[0]])]);
  return lib.roots;
});
ipcMain.handle('lib:removeRoot', async (_, root) => {
  await lib.setRoots(lib.roots.filter((r) => r !== root));
  return lib.roots;
});

ipcMain.handle('fs:showInFolder', (_, p) => shell.showItemInFolder(p));
ipcMain.handle('fs:openDefault', (_, p) => shell.openPath(p));

ipcMain.handle('fs:trash', async (_, paths) => {
  let ok = 0;
  for (const p of paths) {
    try { await shell.trashItem(p); lib.items.delete(p); ok++; } catch (_) {}
  }
  lib.scheduleSave();
  return ok;
});

async function uniqueTarget(dir, name) {
  let target = path.join(dir, name);
  const ext = path.extname(name);
  const base = path.basename(name, ext);
  for (let i = 1; fs.existsSync(target); i++) target = path.join(dir, `${base} (${i})${ext}`);
  return target;
}

ipcMain.handle('fs:moveCopy', async (_, paths, destDir, copy) => {
  await fsp.mkdir(destDir, { recursive: true });
  let ok = 0;
  for (const p of paths) {
    try {
      const target = await uniqueTarget(destDir, path.basename(p));
      if (copy) await fsp.copyFile(p, target);
      else {
        try { await fsp.rename(p, target); } catch (_) { await fsp.copyFile(p, target); await fsp.unlink(p); }
        lib.items.delete(p);
      }
      ok++;
    } catch (_) {}
  }
  await lib.scan();
  return ok;
});

ipcMain.handle('fs:rename', async (_, p, newBase) => {
  const ext = path.extname(p);
  const clean = newBase.replace(/[\\/:*?"<>|]/g, '').trim();
  if (!clean) return null;
  const target = path.join(path.dirname(p), clean + ext);
  if (fs.existsSync(target)) return null;
  await fsp.rename(p, target);
  lib.items.delete(p);
  await lib.scan();
  return target;
});

ipcMain.handle('fs:pickFolder', async () => {
  const r = await dialog.showOpenDialog(win, { title: 'Choose a folder', defaultPath: lib.roots[0], properties: ['openDirectory', 'createDirectory'] });
  return r.canceled ? null : r.filePaths[0];
});

function toRational(v, den = 1000) { return [Math.round(v * den), den]; }
function dms(v) {
  v = Math.abs(v);
  const d = Math.floor(v); const mF = (v - d) * 60; const m = Math.floor(mF); const s = (mF - m) * 60;
  return [[d, 1], [m, 1], toRational(s, 100)];
}
function exifDate(ms) {
  const d = new Date(ms);
  const z = (n) => String(n).padStart(2, '0');
  return `${d.getFullYear()}:${z(d.getMonth() + 1)}:${z(d.getDate())} ${z(d.getHours())}:${z(d.getMinutes())}:${z(d.getSeconds())}`;
}

/** Saves an edited JPEG (data URL), keeping date / camera / GPS from the original. */
ipcMain.handle('fs:saveEdited', async (_, p, dataUrl, overwrite) => {
  const it = lib.items.get(p);
  let jpeg = Buffer.from(dataUrl.split(',')[1], 'base64').toString('binary');
  try {
    const zeroth = { [piexif.ImageIFD.Software]: 'Pika' };
    if (it?.make) zeroth[piexif.ImageIFD.Make] = it.make;
    if (it?.model) zeroth[piexif.ImageIFD.Model] = it.model;
    const exif = {};
    if (it?.date) { exif[piexif.ExifIFD.DateTimeOriginal] = exifDate(it.date); exif[piexif.ExifIFD.DateTimeDigitized] = exifDate(it.date); }
    const gps = {};
    if (it?.lat != null) {
      gps[piexif.GPSIFD.GPSLatitudeRef] = it.lat >= 0 ? 'N' : 'S';
      gps[piexif.GPSIFD.GPSLatitude] = dms(it.lat);
      gps[piexif.GPSIFD.GPSLongitudeRef] = it.lng >= 0 ? 'E' : 'W';
      gps[piexif.GPSIFD.GPSLongitude] = dms(it.lng);
    }
    jpeg = piexif.insert(piexif.dump({ '0th': zeroth, Exif: exif, GPS: gps }), jpeg);
  } catch (_) {}
  const buf = Buffer.from(jpeg, 'binary');
  let target;
  if (overwrite && /\.jpe?g$/i.test(p)) target = p;
  else target = await uniqueTarget(path.dirname(p), path.basename(p, path.extname(p)) + '_edited.jpg');
  await fsp.writeFile(target, buf);
  await lib.scan();
  return target;
});

ipcMain.handle('app:theme', (_, mode) => {
  nativeTheme.themeSource = mode;
  if (win) win.setTitleBarOverlay({ color: '#00000000', symbolColor: mode === 'light' ? '#1b1a22' : '#e5e1ea', height: 40 });
});
