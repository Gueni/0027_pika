// Library: scans folders, caches metadata, generates thumbnails in the background, watches for changes.
const fs = require('fs');
const fsp = fs.promises;
const path = require('path');
const { EventEmitter } = require('events');
const chokidar = require('chokidar');
const media = require('./media');

/**
 * Work queue with two lanes: "hi" (what the user is looking at right now — newest request first)
 * and "lo" (background prefetch). A background job can be promoted when the user asks for it.
 */
class Queue {
  constructor(concurrency) { this.c = concurrency; this.running = 0; this.hi = []; this.lo = []; this.byKey = new Map(); }
  push(fn, priority = false, key = null) {
    return new Promise((resolve, reject) => {
      const job = { key, run: () => fn().then(resolve, reject) };
      (priority ? this.hi : this.lo).push(job);
      if (key) this.byKey.set(key, job);
      this.next();
    });
  }
  promote(key) {
    const job = this.byKey.get(key);
    if (!job) return;
    const i = this.lo.indexOf(job);
    if (i >= 0) { this.lo.splice(i, 1); this.hi.push(job); }
  }
  next() {
    while (this.running < this.c && (this.hi.length || this.lo.length)) {
      const job = this.hi.length ? this.hi.pop() : this.lo.shift();
      if (job.key) this.byKey.delete(job.key);
      this.running++;
      job.run().finally(() => { this.running--; this.next(); });
    }
  }
  get pending() { return this.hi.length + this.lo.length + this.running; }
}

class Library extends EventEmitter {
  constructor(dataDir) {
    super();
    this.dataDir = dataDir;
    this.dbFile = path.join(dataDir, 'library.json');
    this.thumbDir = path.join(dataDir, 'thumbs');
    this.previewDir = path.join(dataDir, 'previews');
    this.items = new Map(); // path -> record
    this.roots = [];
    this.favorites = new Set();
    this.places = {}; // "lat,lng" (0.05°) -> {name, sub}
    this.metaQ = new Queue(6);
    this.thumbQ = new Queue(3);
    this.inflight = new Map();
    this.watcher = null;
    this.saveTimer = null;
    this.status = { scanning: false, done: 0, total: 0, thumbs: 0 };
  }

  async load() {
    try {
      const raw = JSON.parse(await fsp.readFile(this.dbFile, 'utf8'));
      this.roots = raw.roots || [];
      this.favorites = new Set(raw.favorites || []);
      this.places = raw.places || {};
      for (const it of raw.items || []) this.items.set(it.path, it);
    } catch (_) {}
  }

  scheduleSave() {
    clearTimeout(this.saveTimer);
    this.saveTimer = setTimeout(() => this.save(), 1500);
  }

  async save() {
    await fsp.mkdir(this.dataDir, { recursive: true });
    const data = { roots: this.roots, favorites: [...this.favorites], places: this.places, items: [...this.items.values()] };
    const tmp = this.dbFile + '.tmp';
    await fsp.writeFile(tmp, JSON.stringify(data));
    await fsp.rename(tmp, this.dbFile);
  }

  list() {
    return [...this.items.values()]
      .filter((it) => this.roots.some((r) => it.path.startsWith(r)))
      .map((it) => ({ ...it, fav: this.favorites.has(it.path), place: this.placeFor(it) }))
      .sort((a, b) => b.date - a.date);
  }

  placeKey(lat, lng) { return `${(Math.round(lat * 20) / 20).toFixed(2)},${(Math.round(lng * 20) / 20).toFixed(2)}`; }
  placeFor(it) {
    if (it.lat == null) return undefined;
    return this.places[this.placeKey(it.lat, it.lng)]?.name || undefined;
  }

  async setRoots(roots) {
    this.roots = roots.map((r) => path.resolve(r));
    await this.save();
    await this.scan();
    this.watch();
  }

  async walk(dir, out) {
    let entries;
    try { entries = await fsp.readdir(dir, { withFileTypes: true }); } catch (_) { return; }
    for (const e of entries) {
      // Skip hidden files and Android trash/pending leftovers that cloud sync copies over.
      if (e.name.startsWith('.') || e.name === 'desktop.ini' || /^_?\.(trashed|pending)-/i.test(e.name)) continue;
      const full = path.join(dir, e.name);
      if (e.isDirectory()) await this.walk(full, out);
      else if (media.kindOf(full)) out.push(full);
    }
  }

  async scan() {
    if (this.status.scanning) return;
    this.status = { ...this.status, scanning: true, done: 0, total: 0 };
    this.emit('status', this.status);
    const files = [];
    for (const r of this.roots) await this.walk(r, files);
    const present = new Set(files);
    for (const p of [...this.items.keys()]) {
      if (!present.has(p) && this.roots.some((r) => p.startsWith(r))) this.items.delete(p);
    }
    this.status.total = files.length;
    let changed = false;
    await Promise.all(files.map((f) => this.metaQ.push(async () => {
      try {
        const st = await fsp.stat(f);
        const old = this.items.get(f);
        if (!old || old.mtime !== Math.round(st.mtimeMs) || old.size !== st.size) {
          this.items.set(f, { ...(await media.readMeta(f, st)), hash: media.hashFor(f, st) });
          changed = true;
        }
      } catch (_) {}
      this.status.done++;
      if (this.status.done % 50 === 0) this.emit('status', this.status);
    })));
    this.status.scanning = false;
    this.emit('status', this.status);
    await this.save();
    this.emit('changed');
    this.geocodeAll();
    this.prefetchThumbs();
    return changed;
  }

  watch() {
    if (this.watcher) this.watcher.close();
    if (!this.roots.length) return;
    this.watcher = chokidar.watch(this.roots, {
      ignoreInitial: true,
      awaitWriteFinish: { stabilityThreshold: 2000, pollInterval: 500 },
      ignored: (p) => path.basename(p).startsWith('.'),
    });
    const upsert = async (f) => {
      if (!media.kindOf(f)) return;
      try {
        const st = await fsp.stat(f);
        this.items.set(f, { ...(await media.readMeta(f, st)), hash: media.hashFor(f, st) });
        this.scheduleSave();
        this.emit('changed');
        this.geocodeAll();
      } catch (_) {}
    };
    this.watcher.on('add', upsert).on('change', upsert).on('unlink', (f) => {
      if (this.items.delete(f)) { this.scheduleSave(); this.emit('changed'); }
    });
  }

  thumbPath(it) { return path.join(this.thumbDir, it.hash.slice(0, 2), it.hash + '.jpg'); }
  previewPath(it) { return path.join(this.previewDir, it.hash.slice(0, 2), it.hash + '.jpg'); }

  /** Returns a thumbnail file path, generating it if needed (deduplicated, prioritized). */
  async thumb(p, priority = true) {
    const it = this.items.get(p);
    if (!it) return null;
    const out = this.thumbPath(it);
    if (fs.existsSync(out)) return out;
    const key = 't:' + out;
    if (this.inflight.has(key)) {
      if (priority) this.thumbQ.promote(key); // user is looking at it: jump the background queue
      return this.inflight.get(key);
    }
    this.inflight.set(key, this.thumbQ.push(async () => {
      try { return (await media.makeThumb(p, it.kind, out)) ? out : null; } catch (_) { return null; }
    }, priority, key).finally(() => this.inflight.delete(key)));
    return this.inflight.get(key);
  }

  async preview(p) {
    const it = this.items.get(p);
    if (!it) return null;
    const out = this.previewPath(it);
    if (fs.existsSync(out)) return out;
    const key = 'p:' + out;
    if (!this.inflight.has(key)) {
      this.inflight.set(key, media.makePreview(p, it.kind, out).then((ok) => (ok ? out : null)).catch(() => null)
        .finally(() => this.inflight.delete(key)));
    }
    return this.inflight.get(key);
  }

  prefetchThumbs() {
    const missing = this.list().filter((it) => !fs.existsSync(this.thumbPath(it)));
    this.status.thumbs = missing.length;
    const jobs = missing.map((it) => this.thumb(it.path, false).then(() => {
      this.status.thumbs = Math.max(0, this.status.thumbs - 1);
      if (this.status.thumbs % 25 === 0) this.emit('status', this.status);
    }));
    Promise.all(jobs).then(() => this.prefetchPreviews());
  }

  /** Converts HEIC photos to viewer-ready JPEGs in the background (one at a time), newest first. */
  async prefetchPreviews() {
    if (this.previewing) return;
    this.previewing = true;
    try {
      for (const it of this.list()) {
        if (it.kind !== 'heic' || fs.existsSync(this.previewPath(it))) continue;
        await this.preview(it.path);
      }
    } finally {
      this.previewing = false;
    }
  }

  // ---------- reverse geocoding (OpenStreetMap Nominatim, 1 request/second, cached) ----------
  async geocodeAll() {
    if (this.geocoding) return;
    this.geocoding = true;
    try {
      const keys = new Set();
      for (const it of this.items.values()) if (it.lat != null) keys.add(this.placeKey(it.lat, it.lng));
      for (const k of keys) {
        if (this.places[k]) continue;
        const [lat, lng] = k.split(',');
        try {
          const r = await fetch(`https://nominatim.openstreetmap.org/reverse?format=jsonv2&zoom=10&lat=${lat}&lon=${lng}&accept-language=en`, {
            headers: { 'User-Agent': 'PikaGalleryDesktop/1.0' },
          });
          if (r.status === 429 || r.status >= 500) break;
          const j = await r.json();
          const a = j.address || {};
          const name = a.city || a.town || a.village || a.municipality || a.county || a.state || a.country || '';
          this.places[k] = { name, sub: [a.state, a.country].filter((x) => x && x !== name).join(', ') };
          this.scheduleSave();
        } catch (_) { break; }
        await new Promise((r) => setTimeout(r, 1100));
      }
      this.emit('changed');
    } finally {
      this.geocoding = false;
    }
  }

  async address(lat, lng) {
    try {
      const r = await fetch(`https://nominatim.openstreetmap.org/reverse?format=jsonv2&zoom=18&lat=${lat}&lon=${lng}&accept-language=en`, {
        headers: { 'User-Agent': 'PikaGalleryDesktop/1.0' },
      });
      return (await r.json()).display_name || null;
    } catch (_) {
      return null;
    }
  }

  toggleFavorite(p, value) {
    if (value) this.favorites.add(p); else this.favorites.delete(p);
    this.scheduleSave();
  }

  albums() {
    const map = new Map();
    for (const it of this.list()) {
      const dir = path.dirname(it.path);
      if (!map.has(dir)) map.set(dir, { dir, name: path.basename(dir), cover: it, count: 0, videos: 0 });
      const a = map.get(dir);
      a.count++;
      if (it.kind === 'video') a.videos++;
    }
    return [...map.values()].sort((a, b) => b.cover.date - a.cover.date);
  }
}

module.exports = { Library };
