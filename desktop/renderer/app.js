/* Pika for Windows — renderer */
'use strict';

// ---------------------------------------------------------------- icons
const P = {
  photo: 'M21 19V5c0-1.1-.9-2-2-2H5c-1.1 0-2 .9-2 2v14c0 1.1.9 2 2 2h14c1.1 0 2-.9 2-2zM8.5 13.5l2.5 3.01L14.5 12l4.5 6H5l3.5-4.5z',
  library: 'M22 16V4c0-1.1-.9-2-2-2H8c-1.1 0-2 .9-2 2v12c0 1.1.9 2 2 2h12c1.1 0 2-.9 2-2zm-11-4l2.03 2.71L16 11l4 5H8l3-4zM2 6v14c0 1.1.9 2 2 2h14v-2H4V6H2z',
  map: 'M20.5 3l-.16.03L15 5.1 9 3 3.36 4.9c-.21.07-.36.25-.36.48V20.5c0 .28.22.5.5.5l.16-.03L9 18.9l6 2.1 5.64-1.9c.21-.07.36-.25.36-.48V3.5c0-.28-.22-.5-.5-.5zM15 19l-6-2.11V5l6 2.11V19z',
  place: 'M12 2C8.13 2 5 5.13 5 9c0 5.25 7 13 7 13s7-7.75 7-13c0-3.87-3.13-7-7-7zm0 9.5c-1.38 0-2.5-1.12-2.5-2.5s1.12-2.5 2.5-2.5 2.5 1.12 2.5 2.5-1.12 2.5-2.5 2.5z',
  heart: 'M12 21.35l-1.45-1.32C5.4 15.36 2 12.28 2 8.5 2 5.42 4.42 3 7.5 3c1.74 0 3.41.81 4.5 2.09C13.09 3.81 14.76 3 16.5 3 19.58 3 22 5.42 22 8.5c0 3.78-3.4 6.86-8.55 11.54L12 21.35z',
  heartO: 'M16.5 3c-1.74 0-3.41.81-4.5 2.09C10.91 3.81 9.24 3 7.5 3 4.42 3 2 5.42 2 8.5c0 3.78 3.4 6.86 8.55 11.54L12 21.35l1.45-1.32C18.6 15.36 22 12.28 22 8.5 22 5.42 19.58 3 16.5 3zm-4.4 15.55l-.1.1-.1-.1C7.14 14.24 4 11.39 4 8.5 4 6.5 5.5 5 7.5 5c1.54 0 3.04.99 3.57 2.36h1.87C13.46 5.99 14.96 5 16.5 5c2 0 3.5 1.5 3.5 3.5 0 2.89-3.14 5.74-7.9 10.05z',
  play: 'M8 5v14l11-7z',
  video: 'M10 16.5l6-4.5-6-4.5v9zM12 2C6.48 2 2 6.48 2 12s4.48 10 10 10 10-4.48 10-10S17.52 2 12 2zm0 18c-4.41 0-8-3.59-8-8s3.59-8 8-8 8 3.59 8 8-3.59 8-8 8z',
  search: 'M15.5 14h-.79l-.28-.27C15.41 12.59 16 11.11 16 9.5 16 5.91 13.09 3 9.5 3S3 5.91 3 9.5 5.91 16 9.5 16c1.61 0 3.09-.59 4.23-1.57l.27.28v.79l5 4.99L20.49 19l-4.99-5zm-6 0C7.01 14 5 11.99 5 9.5S7.01 5 9.5 5 14 7.01 14 9.5 11.99 14 9.5 14z',
  settings: 'M19.14 12.94c.04-.3.06-.61.06-.94 0-.32-.02-.64-.07-.94l2.03-1.58c.18-.14.23-.41.12-.61l-1.92-3.32c-.12-.22-.37-.29-.59-.22l-2.39.96c-.5-.38-1.03-.7-1.62-.94l-.36-2.54c-.04-.24-.24-.41-.48-.41h-3.84c-.24 0-.43.17-.47.41l-.36 2.54c-.59.24-1.13.57-1.62.94l-2.39-.96c-.22-.08-.47 0-.59.22L2.74 8.87c-.12.21-.08.47.12.61l2.03 1.58c-.05.3-.09.63-.09.94s.02.64.07.94l-2.03 1.58c-.18.14-.23.41-.12.61l1.92 3.32c.12.22.37.29.59.22l2.39-.96c.5.38 1.03.7 1.62.94l.36 2.54c.05.24.24.41.48.41h3.84c.24 0 .44-.17.47-.41l.36-2.54c.59-.24 1.13-.56 1.62-.94l2.39.96c.22.08.47 0 .59-.22l1.92-3.32c.12-.22.07-.47-.12-.61l-2.01-1.58zM12 15.6c-1.98 0-3.6-1.62-3.6-3.6s1.62-3.6 3.6-3.6 3.6 1.62 3.6 3.6-1.62 3.6-3.6 3.6z',
  close: 'M19 6.41L17.59 5 12 10.59 6.41 5 5 6.41 10.59 12 5 17.59 6.41 19 12 13.41 17.59 19 19 17.59 13.41 12z',
  back: 'M20 11H7.83l5.59-5.59L12 4l-8 8 8 8 1.41-1.41L7.83 13H20v-2z',
  chevL: 'M15.41 7.41L14 6l-6 6 6 6 1.41-1.41L10.83 12z',
  chevR: 'M10 6L8.59 7.41 13.17 12l-4.58 4.59L10 18l6-6z',
  info: 'M12 2C6.48 2 2 6.48 2 12s4.48 10 10 10 10-4.48 10-10S17.52 2 12 2zm1 15h-2v-6h2v6zm0-8h-2V7h2v2z',
  edit: 'M3 17.25V21h3.75L17.81 9.94l-3.75-3.75L3 17.25zM20.71 7.04c.39-.39.39-1.02 0-1.41l-2.34-2.34c-.39-.39-1.02-.39-1.41 0l-1.83 1.83 3.75 3.75 1.83-1.83z',
  del: 'M6 19c0 1.1.9 2 2 2h8c1.1 0 2-.9 2-2V7H6v12zM19 4h-3.5l-1-1h-5l-1 1H5v2h14V4z',
  lock: 'M18 8h-1V6c0-2.76-2.24-5-5-5S7 3.24 7 6v2H6c-1.1 0-2 .9-2 2v10c0 1.1.9 2 2 2h12c1.1 0 2-.9 2-2V10c0-1.1-.9-2-2-2zm-6 9c-1.1 0-2-.9-2-2s.9-2 2-2 2 .9 2 2-.9 2-2 2zm3.1-9H8.9V6c0-1.71 1.39-3.1 3.1-3.1 1.71 0 3.1 1.39 3.1 3.1v2z',
  folder: 'M10 4H4c-1.1 0-1.99.9-1.99 2L2 18c0 1.1.9 2 2 2h16c1.1 0 2-.9 2-2V8c0-1.1-.9-2-2-2h-8l-2-2z',
  slideshow: 'M10 8v8l5-4-5-4zm9-5H5c-1.1 0-2 .9-2 2v14c0 1.1.9 2 2 2h14c1.1 0 2-.9 2-2V5c0-1.1-.9-2-2-2zm0 16H5V5h14v14z',
  more: 'M12 8c1.1 0 2-.9 2-2s-.9-2-2-2-2 .9-2 2 .9 2 2 2zm0 2c-1.1 0-2 .9-2 2s.9 2 2 2 2-.9 2-2-.9-2-2-2zm0 6c-1.1 0-2 .9-2 2s.9 2 2 2 2-.9 2-2-.9-2-2-2z',
  check: 'M9 16.17L4.83 12l-1.42 1.41L9 19 21 7l-1.41-1.41z',
  camera: 'M12 15.2a3.2 3.2 0 100-6.4 3.2 3.2 0 000 6.4zM9 2L7.17 4H4c-1.1 0-2 .9-2 2v12c0 1.1.9 2 2 2h16c1.1 0 2-.9 2-2V6c0-1.1-.9-2-2-2h-3.17L15 2H9z',
  calendar: 'M19 4h-1V2h-2v2H8V2H6v2H5c-1.11 0-1.99.9-1.99 2L3 20a2 2 0 002 2h14c1.1 0 2-.9 2-2V6c0-1.1-.9-2-2-2zm0 16H5V10h14v10z',
  grid: 'M3 3v8h8V3H3zm6 6H5V5h4v4zm-6 4v8h8v-8H3zm6 6H5v-4h4v4zm4-16v8h8V3h-8zm6 6h-4V5h4v4zm-6 4v8h8v-8h-8zm6 6h-4v-4h4v4z',
  cloud: 'M19.35 10.04C18.67 6.59 15.64 4 12 4 9.11 4 6.6 5.64 5.35 8.04 2.34 8.36 0 10.91 0 14c0 3.31 2.69 6 6 6h13c2.76 0 5-2.24 5-5 0-2.64-2.05-4.78-4.65-4.96z',
  open: 'M19 19H5V5h7V3H5a2 2 0 00-2 2v14a2 2 0 002 2h14c1.1 0 2-.9 2-2v-7h-2v7zM14 3v2h3.59l-9.83 9.83 1.41 1.41L19 6.41V10h2V3h-7z',
  rotate: 'M15.55 5.55L11 1v3.07C7.06 4.56 4 7.92 4 12s3.05 7.44 7 7.93v-2.02c-2.84-.48-5-2.94-5-5.91s2.16-5.43 5-5.91V10l4.55-4.45zM19.93 11a7.906 7.906 0 00-1.62-3.89l-1.42 1.42c.54.75.88 1.6 1.02 2.47h2.02zM13 17.9v2.02c1.39-.17 2.74-.71 3.9-1.61l-1.44-1.44c-.75.54-1.59.89-2.46 1.03zm3.89-2.42l1.42 1.41c.9-1.16 1.45-2.5 1.62-3.89h-2.02c-.14.87-.48 1.72-1.02 2.48z',
  flip: 'M15 21h2v-2h-2v2zm4-12h2V7h-2v2zM3 5v14c0 1.1.9 2 2 2h4v-2H5V5h4V3H5c-1.1 0-2 .9-2 2zm16-2v2h2c0-1.1-.9-2-2-2zm-8 20h2V1h-2v22zm8-6h2v-2h-2v2zM15 5h2V3h-2v2zm4 8h2v-2h-2v2zm0 8c1.1 0 2-.9 2-2h-2v2z',
  crop: 'M17 15h2V7c0-1.1-.9-2-2-2H9v2h8v8zM7 17V1H5v4H1v2h4v10c0 1.1.9 2 2 2h10v4h2v-4h4v-2H7z',
  tune: 'M3 17v2h6v-2H3zM3 5v2h10V5H3zm10 16v-2h8v-2h-8v-2h-2v6h2zM7 9v2H3v2h4v2h2V9H7zm14 4v-2H11v2h10zm-6-4h2V7h4V5h-4V3h-2v6z',
  filter: 'M19.02 10v9H5V5h9V3H5.02c-1.1 0-2 .9-2 2v14c0 1.1.9 2 2 2h14c1.1 0 2-.9 2-2v-9h-2zM17 10l.94-2.06L20 7l-2.06-.94L17 4l-.94 2.06L14 7l2.06.94zm-3.75.75L12 8l-1.25 2.75L8 12l2.75 1.25L12 16l1.25-2.75L16 12z',
  copy: 'M16 1H4c-1.1 0-2 .9-2 2v14h2V3h12V1zm3 4H8c-1.1 0-2 .9-2 2v14c0 1.1.9 2 2 2h11c1.1 0 2-.9 2-2V7c0-1.1-.9-2-2-2zm0 16H8V7h11v14z',
  move: 'M20 6h-8l-2-2H4c-1.1 0-1.99.9-1.99 2L2 18c0 1.1.9 2 2 2h16c1.1 0 2-.9 2-2V8c0-1.1-.9-2-2-2zm-6 12v-3h-4v-4h4V8l5 5-5 5z',
  focus: 'M5 15H3v4c0 1.1.9 2 2 2h4v-2H5v-4zM5 5h4V3H5c-1.1 0-2 .9-2 2v4h2V5zm14-2h-4v2h4v4h2V5c0-1.1-.9-2-2-2zm0 16h-4v2h4c1.1 0 2-.9 2-2v-4h-2v4zM12 9c-1.66 0-3 1.34-3 3s1.34 3 3 3 3-1.34 3-3-1.34-3-3-3z',
  recent: 'M13 3a9 9 0 00-9 9H1l3.89 3.89.07.14L9 12H6c0-3.87 3.13-7 7-7s7 3.13 7 7-3.13 7-7 7c-1.93 0-3.68-.79-4.94-2.06l-1.42 1.42A8.954 8.954 0 0013 21a9 9 0 000-18zm-1 5v5l4.28 2.54.72-1.21-3.5-2.08V8H12z',
  refresh: 'M17.65 6.35A7.958 7.958 0 0012 4c-4.42 0-7.99 3.58-7.99 8s3.57 8 7.99 8c3.73 0 6.84-2.55 7.73-6h-2.08A5.99 5.99 0 0112 18c-3.31 0-6-2.69-6-6s2.69-6 6-6c1.66 0 3.14.69 4.22 1.78L13 11h7V4l-2.35 2.35z',
  compare: 'M10 3H5c-1.1 0-2 .9-2 2v14c0 1.1.9 2 2 2h5v2h2V1h-2v2zm0 15H5l5-6v6zm9-15h-5v2h5v13l-5-6v9h5c1.1 0 2-.9 2-2V5c0-1.1-.9-2-2-2z',
  file: 'M14 2H6c-1.1 0-1.99.9-1.99 2L4 20c0 1.1.89 2 1.99 2H18c1.1 0 2-.9 2-2V8l-6-6zm2 16H8v-2h8v2zm0-4H8v-2h8v2zm-3-5V3.5L18.5 9H13z',
  alt: 'M14 6l-3.75 5 2.85 3.8-1.6 1.2C9.81 13.75 7 10 7 10l-6 8h22L14 6z',
  sort: 'M3 18h6v-2H3v2zM3 6v2h18V6H3zm0 7h12v-2H3v2z',
  ruler: 'M21 6H3c-1.1 0-2 .9-2 2v8c0 1.1.9 2 2 2h18c1.1 0 2-.9 2-2V8c0-1.1-.9-2-2-2zm0 10H3V8h2v4h2V8h2v4h2V8h2v4h2V8h2v4h2V8h2v8z',
};
const ico = (n) => `<svg viewBox="0 0 24 24"><path d="${P[n]}"/></svg>`;
const $ = (s, el = document) => el.querySelector(s);
const esc = (s) => String(s ?? '').replace(/[&<>"]/g, (c) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;' }[c]));

// ---------------------------------------------------------------- state
const S = {
  items: [],
  byPath: new Map(),
  view: 'photos',
  param: null,
  cols: +(localStorage.cols || 6),
  sel: new Set(),
  theme: localStorage.theme || 'dark',
  status: {},
  grid: null,
  mapStyle: localStorage.mapStyle || 'street',
  sortBy: localStorage.sortBy || 'taken',
  sortDesc: localStorage.sortDesc !== '0',
  groupBy: localStorage.groupBy || 'auto',
};

const thumbUrl = (p) => 'pika://thumb/?p=' + encodeURIComponent(p);
const fileUrl = (p) => 'pika://file/?p=' + encodeURIComponent(p);
const previewUrl = (p) => 'pika://preview/?p=' + encodeURIComponent(p);
const isHeic = (it) => it.kind === 'heic';
const needsPreview = (it) => it.kind === 'heic' || /\.(tif|tiff|bmp)$/i.test(it.name);

// ---------------------------------------------------------------- formatting
const LOC = undefined;
const fmt = {
  day(ms) {
    const d = new Date(ms); const t = new Date();
    const same = (a, b) => a.toDateString() === b.toDateString();
    const y = new Date(t); y.setDate(t.getDate() - 1);
    if (same(d, t)) return 'Today';
    if (same(d, y)) return 'Yesterday';
    return d.toLocaleDateString(LOC, d.getFullYear() === t.getFullYear()
      ? { weekday: 'short', month: 'short', day: 'numeric' } : { weekday: 'short', month: 'short', day: 'numeric', year: 'numeric' });
  },
  month: (ms) => new Date(ms).toLocaleDateString(LOC, { month: 'long', year: 'numeric' }),
  full: (ms) => new Date(ms).toLocaleDateString(LOC, { weekday: 'long', year: 'numeric', month: 'long', day: 'numeric' }),
  time: (ms) => new Date(ms).toLocaleTimeString(LOC, { hour: '2-digit', minute: '2-digit' }),
  short: (ms) => new Date(ms).toLocaleDateString(LOC, { month: 'short', day: 'numeric', year: 'numeric' }),
  size(b) { if (!b) return '—'; const u = ['B', 'KB', 'MB', 'GB']; let i = 0; while (b >= 1024 && i < 3) { b /= 1024; i++; } return (i ? b.toFixed(1) : b) + ' ' + u[i]; },
  dur(ms) { const s = Math.round((ms || 0) / 1000); const h = Math.floor(s / 3600); const m = Math.floor((s % 3600) / 60); const ss = String(s % 60).padStart(2, '0'); return h ? `${h}:${String(m).padStart(2, '0')}:${ss}` : `${m}:${ss}`; },
  exp: (s) => (s >= 1 ? s.toFixed(1) + 's' : '1/' + Math.round(1 / s) + 's'),
  n: (n) => n.toLocaleString(),
};

function toast(msg) {
  const t = $('#toast');
  t.textContent = msg;
  t.classList.add('show');
  clearTimeout(toast.t);
  toast.t = setTimeout(() => t.classList.remove('show'), 2600);
}

// ---------------------------------------------------------------- data
async function loadItems() {
  S.items = await window.pika.list();
  S.byPath = new Map(S.items.map((it) => [it.path, it]));
  updateNavCounts();
}

function albumsFrom(items) {
  const m = new Map();
  for (const it of items) {
    const dir = it.path.slice(0, it.path.lastIndexOf('\\'));
    if (!m.has(dir)) m.set(dir, { dir, name: it.album, cover: it, items: [] });
    m.get(dir).items.push(it);
  }
  return [...m.values()].sort((a, b) => b.cover.date - a.cover.date);
}

function placesFrom(items) {
  const m = new Map();
  for (const it of items) {
    if (!it.place) continue;
    if (!m.has(it.place)) m.set(it.place, { name: it.place, cover: it, items: [] });
    m.get(it.place).items.push(it);
  }
  return [...m.values()].sort((a, b) => b.items.length - a.items.length);
}

function memoriesFrom(items) {
  const now = new Date();
  const doy = (d) => Math.floor((Date.UTC(2001, d.getMonth(), d.getDate()) - Date.UTC(2001, 0, 1)) / 864e5);
  const today = doy(now);
  const by = new Map();
  for (const it of items) {
    const d = new Date(it.date);
    if (d.getFullYear() >= now.getFullYear()) continue;
    if (Math.abs(doy(d) - today) <= 2) {
      const ago = now.getFullYear() - d.getFullYear();
      if (!by.has(ago)) by.set(ago, []);
      by.get(ago).push(it);
    }
  }
  return [...by.entries()].sort((a, b) => a[0] - b[0]).map(([ago, list]) => ({ ago, items: list }));
}

// ---------------------------------------------------------------- nav
const NAV = [
  { id: 'photos', label: 'Photos', icon: 'photo' },
  { id: 'albums', label: 'Albums', icon: 'library' },
  { id: 'map', label: 'Map', icon: 'map' },
  { id: 'places', label: 'Places', icon: 'place' },
  { sep: 'Collections' },
  { id: 'favorites', label: 'Favorites', icon: 'heart' },
  { id: 'videos', label: 'Videos', icon: 'video' },
  { id: 'recent', label: 'Recently added', icon: 'recent' },
  { id: 'search', label: 'Search', icon: 'search' },
];

function buildNav() {
  $('.logo').innerHTML = ico('library');
  $('#nav').innerHTML = NAV.map((n) => n.sep ? `<div class="nav-sep">${n.sep}</div>`
    : `<button class="nav-btn" data-view="${n.id}">${ico(n.icon)}<span>${n.label}</span><span class="count" id="cnt-${n.id}"></span></button>`).join('');
  $('#settingsBtn').innerHTML = `${ico('settings')}<span>Settings</span>`;
  document.querySelectorAll('.nav-btn').forEach((b) => b.addEventListener('click', () => go(b.dataset.view)));
  document.querySelectorAll('[data-icon]').forEach((e) => (e.innerHTML = ico(e.dataset.icon)));
}

function updateNavCounts() {
  const set = (id, n) => { const e = $('#cnt-' + id); if (e) e.textContent = n ? fmt.n(n) : ''; };
  set('photos', S.items.length);
  set('favorites', S.items.filter((i) => i.fav).length);
  set('videos', S.items.filter((i) => i.kind === 'video').length);
}

function go(view, param = null, keepScroll = false) {
  if (S.view === 'map' && view !== 'map' && S.mapObj) { S.mapObj.remove(); S.mapObj = null; }
  S.view = view; S.param = param;
  if (!keepScroll) clearSelection(false);
  document.querySelectorAll('.nav-btn').forEach((b) => b.classList.toggle('active', b.dataset.view === view || (view === 'album' && b.dataset.view === 'albums') || (view === 'place' && b.dataset.view === 'places')));
  render(keepScroll);
}

function setTitle(t, sub = '') {
  $('#viewTitle').textContent = t;
  $('#viewSub').textContent = sub;
}

function countLabel(list) {
  const v = list.filter((i) => i.kind === 'video').length;
  return `${fmt.n(list.length - v)} photos${v ? ` · ${fmt.n(v)} videos` : ''}`;
}

function render(keepScroll = false) {
  const view = $('#view');
  const prevScroll = keepScroll && S.grid ? S.grid.el.scrollTop : 0;
  S.grid?.destroy();
  S.grid = null;
  view.innerHTML = '';
  $('#topActions').innerHTML = '';
  $('#zoomWrap').classList.toggle('hidden', ['albums', 'places', 'map', 'settings'].includes(S.view));
  const recentCut = Date.now() - 30 * 864e5;
  switch (S.view) {
    case 'photos': {
      setTitle('Photos', countLabel(S.items));
      gridView(view, S.items, { memories: true });
      break;
    }
    case 'favorites': { const l = S.items.filter((i) => i.fav); setTitle('Favorites', countLabel(l)); gridView(view, l, { empty: ['heart', 'No favorites yet', 'Press F or tap ♥ on a photo to add it here.'] }); break; }
    case 'videos': { const l = S.items.filter((i) => i.kind === 'video'); setTitle('Videos', countLabel(l)); gridView(view, l); break; }
    case 'recent': { const l = S.items.filter((i) => i.mtime >= recentCut).sort((a, b) => b.mtime - a.mtime); setTitle('Recently added', 'Last 30 days'); gridView(view, l, { grouping: 'none', noSort: true }); break; }
    case 'album': {
      const l = S.items.filter((i) => i.path.startsWith(S.param + '\\') && !i.path.slice(S.param.length + 1).includes('\\'));
      setTitle(S.param.split('\\').pop(), countLabel(l));
      $('#topActions').innerHTML = `<button class="btn" id="openDir">${ico('folder')}Open folder</button>`;
      $('#openDir').onclick = () => window.pika.openDefault(S.param);
      gridView(view, l);
      break;
    }
    case 'place': { const l = S.items.filter((i) => i.place === S.param); setTitle(S.param, countLabel(l)); gridView(view, l); break; }
    case 'albums': albumsView(view); break;
    case 'places': placesView(view); break;
    case 'map': mapView(view); break;
    case 'search': searchView(view); break;
    case 'settings': settingsView(view); break;
  }
  if (S.grid && prevScroll) S.grid.el.scrollTop = prevScroll;
}

// ---------------------------------------------------------------- virtual grid
const seenThumbs = new Set();
class VGrid {
  constructor(host, items, opts = {}) {
    this.items = items;
    this.opts = opts;
    this.el = document.createElement('div');
    this.el.className = 'vgrid';
    this.inner = document.createElement('div');
    this.inner.className = 'spacer-y';
    this.el.appendChild(this.inner);
    host.appendChild(this.el);
    this.rendered = new Map();
    this.index = new Map(items.map((it, i) => [it.path, i]));
    this.el.addEventListener('scroll', () => this.schedule());
    this.ro = new ResizeObserver(() => { this.build(); this.render(true); });
    this.ro.observe(this.el);
    this.el.addEventListener('wheel', (e) => {
      if (!e.ctrlKey) return;
      e.preventDefault();
      setCols(S.cols + (e.deltaY > 0 ? 1 : -1));
    }, { passive: false });
  }

  get grouping() { return this.opts.grouping || effectiveGrouping(); }

  build() {
    const W = this.el.clientWidth - 20 - 56;
    const gap = 4;
    const cols = S.cols;
    this.cell = Math.max(60, Math.floor((W - gap * (cols - 1)) / cols));
    const rows = [];
    let y = 8;
    if (this.opts.memories) {
      const mem = memoriesFrom(this.items);
      if (mem.length) { rows.push({ type: 'mem', y, h: 262, mem }); y += 262; }
    }
    const groups = [];
    const grouping = this.grouping;
    const dateOf = sortDateOf();
    if (grouping === 'none') groups.push({ key: 'all', title: null, list: this.items });
    else {
      let cur = null;
      for (const it of this.items) {
        const t = dateOf(it);
        const d = new Date(t);
        const key = grouping === 'day' ? d.toDateString() : grouping === 'month' ? `${d.getFullYear()}-${d.getMonth()}`
          : grouping === 'year' ? String(d.getFullYear()) : 'a:' + it.album;
        if (!cur || cur.key !== key) {
          const title = grouping === 'day' ? fmt.day(t) : grouping === 'month' ? fmt.month(t) : grouping === 'year' ? String(d.getFullYear()) : it.album;
          cur = { key, title, list: [], year: grouping === 'album' ? null : d.getFullYear() };
          groups.push(cur);
        }
        cur.list.push(it);
      }
    }
    this.years = [];
    for (const g of groups) {
      if (g.title) {
        if (g.year != null && (!this.years.length || this.years[this.years.length - 1].year !== g.year)) this.years.push({ year: g.year, y });
        rows.push({ type: 'head', y, h: 56, g });
        y += 56;
      }
      for (let i = 0; i < g.list.length; i += cols) {
        rows.push({ type: 'row', y, h: this.cell + gap, list: g.list.slice(i, i + cols) });
        y += this.cell + gap;
      }
    }
    this.rows = rows;
    this.total = y + 120;
    this.inner.style.height = this.total + 'px';
    this.buildScrubber();
  }

  buildScrubber() {
    this.scrub?.remove();
    if (!this.years || this.years.length < 2) return;
    this.scrub = document.createElement('div');
    this.scrub.className = 'scrubber';
    const h = this.el.clientHeight - 16;
    let last = -100;
    for (const yr of this.years) {
      const pos = (yr.y / this.total) * h;
      if (pos - last < 18) continue;
      last = pos;
      const e = document.createElement('div');
      e.className = 'yr';
      e.style.top = pos + 'px';
      e.textContent = yr.year;
      e.onclick = () => this.el.scrollTo({ top: yr.y, behavior: 'smooth' });
      this.scrub.appendChild(e);
    }
    this.el.parentElement.appendChild(this.scrub);
  }

  schedule() {
    if (this.raf) return;
    this.raf = requestAnimationFrame(() => { this.raf = 0; this.render(); });
  }

  render(force = false) {
    if (!this.rows) return;
    if (force) { this.rendered.forEach((el) => el.remove()); this.rendered.clear(); }
    const top = this.el.scrollTop - 800;
    const bottom = this.el.scrollTop + this.el.clientHeight + 800;
    let lo = 0, hi = this.rows.length - 1;
    while (lo < hi) { const mid = (lo + hi) >> 1; if (this.rows[mid].y + this.rows[mid].h < top) lo = mid + 1; else hi = mid; }
    const want = new Set();
    for (let i = lo; i < this.rows.length && this.rows[i].y < bottom; i++) want.add(i);
    for (const [i, el] of this.rendered) if (!want.has(i)) { el.remove(); this.rendered.delete(i); }
    for (const i of want) if (!this.rendered.has(i)) { const el = this.renderRow(this.rows[i]); this.inner.appendChild(el); this.rendered.set(i, el); }
  }

  renderRow(r) {
    if (r.type === 'mem') {
      const el = document.createElement('div');
      el.className = 'vrow memories';
      el.style.cssText = `top:${r.y}px;height:${r.h}px;display:block`;
      el.innerHTML = `<h2>On this day</h2><div class="mem-row">${r.mem.map((m, k) => `
        <div class="mem" data-k="${k}"><img src="${thumbUrl(m.items[0].path)}"><div class="lbl"><b>${m.ago === 1 ? '1 year ago' : m.ago + ' years ago'}</b><span>${fmt.short(m.items[0].date)} · ${m.items.length}</span></div></div>`).join('')}</div>`;
      el.querySelectorAll('.mem').forEach((m) => (m.onclick = () => openViewer(r.mem[+m.dataset.k].items, 0)));
      return el;
    }
    if (r.type === 'head') {
      const el = document.createElement('div');
      el.className = 'vhead';
      el.style.cssText = `top:${r.y}px;height:${r.h}px`;
      el.innerHTML = `<h3>${esc(r.g.title)}<small>${r.g.list.length} item${r.g.list.length === 1 ? '' : 's'}</small></h3>
        <button class="icon-btn sel-day" title="Select all">${ico('check')}</button>`;
      el.querySelector('.sel-day').onclick = () => {
        const all = r.g.list.every((it) => S.sel.has(it.path));
        r.g.list.forEach((it) => (all ? S.sel.delete(it.path) : S.sel.add(it.path)));
        selectionChanged();
      };
      return el;
    }
    const el = document.createElement('div');
    el.className = 'vrow';
    el.style.cssText = `top:${r.y}px;height:${this.cell}px`;
    for (const it of r.list) {
      const c = document.createElement('div');
      c.className = 'cell' + (S.sel.has(it.path) ? ' selected' : '');
      c.style.width = c.style.height = this.cell + 'px';
      c.dataset.p = it.path;
      c.innerHTML = `<img loading="lazy" decoding="async" src="${thumbUrl(it.path)}">
        ${it.kind === 'video' || it.fav ? '<div class="shade"></div>' : ''}
        ${it.kind === 'video' ? `<div class="badge">${fmt.dur(it.duration)}${ico('play')}</div>` : ''}
        ${it.fav ? `<div class="fav">${ico('heart')}</div>` : ''}
        <div class="check">${ico('check')}</div>`;
      const img = c.querySelector('img');
      if (seenThumbs.has(it.path)) img.classList.add('loaded'); // no fade when scrolling back
      else img.onload = () => { seenThumbs.add(it.path); img.classList.add('loaded'); };
      c.addEventListener('click', (e) => this.onClick(e, it));
      c.addEventListener('contextmenu', (e) => { e.preventDefault(); toggleSel(it.path); });
      el.appendChild(c);
    }
    return el;
  }

  onClick(e, it) {
    const idx = this.index.get(it.path);
    if (e.target.closest('.check') || e.ctrlKey || S.sel.size) {
      if (e.shiftKey && this.lastIdx != null) {
        const [a, b] = [Math.min(this.lastIdx, idx), Math.max(this.lastIdx, idx)];
        for (let i = a; i <= b; i++) S.sel.add(this.items[i].path);
        selectionChanged();
      } else toggleSel(it.path);
      this.lastIdx = idx;
      return;
    }
    openViewer(this.items, idx);
  }

  refreshSelection() {
    this.el.classList.toggle('selecting', S.sel.size > 0);
    this.el.querySelectorAll('.cell').forEach((c) => c.classList.toggle('selected', S.sel.has(c.dataset.p)));
  }

  destroy() { this.ro.disconnect(); this.scrub?.remove(); }
}

// ---------------------------------------------------------------- sort & group
const SORTS = { taken: 'Date taken', added: 'Date added', name: 'Name', size: 'File size' };
const GROUPS = { auto: 'Auto', day: 'Day', month: 'Month', year: 'Year', album: 'Album', none: 'None' };
const isDateSort = () => S.sortBy === 'taken' || S.sortBy === 'added';
const sortDateOf = () => (S.sortBy === 'added' ? (it) => it.mtime : (it) => it.date);

function effectiveGrouping() {
  if (S.groupBy === 'album') return 'album';
  if (S.groupBy === 'none' || !isDateSort()) return 'none';
  if (S.groupBy === 'auto') return S.cols >= 9 ? 'month' : 'day';
  return S.groupBy;
}

function sortItems(items) {
  const dir = S.sortDesc ? -1 : 1;
  const key = {
    taken: (a, b) => a.date - b.date,
    added: (a, b) => a.mtime - b.mtime,
    name: (a, b) => a.name.localeCompare(b.name, undefined, { numeric: true, sensitivity: 'base' }),
    size: (a, b) => a.size - b.size,
  }[S.sortBy];
  let out = [...items].sort((a, b) => dir * key(a, b));
  if (S.groupBy === 'album') out = out.sort((a, b) => a.album.localeCompare(b.album)); // stable: keeps order inside albums
  return out;
}

function sortMenu(anchor) {
  document.querySelector('.menu')?.remove();
  const r = anchor.getBoundingClientRect();
  const m = document.createElement('div');
  m.className = 'menu';
  m.style.top = r.bottom + 8 + 'px';
  m.style.right = window.innerWidth - r.right + 'px';
  const order = S.sortBy === 'name' ? ['Z → A', 'A → Z'] : S.sortBy === 'size' ? ['Largest first', 'Smallest first'] : ['Newest first', 'Oldest first'];
  const item = (label, on, attrs, disabled = false) => `<button ${attrs} ${disabled ? 'disabled' : ''} class="${on ? 'on' : ''}">${label}${on ? ico('check') : ''}</button>`;
  m.innerHTML = `<h5>Sort by</h5>${Object.entries(SORTS).map(([k, l]) => item(l, S.sortBy === k, `data-sort="${k}"`)).join('')}
    <hr><h5>Order</h5>${item(order[0], S.sortDesc, 'data-desc="1"')}${item(order[1], !S.sortDesc, 'data-desc="0"')}
    <hr><h5>Group by</h5>${Object.entries(GROUPS).map(([k, l]) => item(l, S.groupBy === k, `data-group="${k}"`, !isDateSort() && !['album', 'none'].includes(k))).join('')}`;
  document.body.appendChild(m);
  m.onclick = (e) => {
    const b = e.target.closest('button');
    if (!b || b.disabled) return;
    if (b.dataset.sort) S.sortBy = localStorage.sortBy = b.dataset.sort;
    if (b.dataset.desc) { S.sortDesc = b.dataset.desc === '1'; localStorage.sortDesc = b.dataset.desc; }
    if (b.dataset.group) S.groupBy = localStorage.groupBy = b.dataset.group;
    m.remove();
    render(false);
  };
  setTimeout(() => document.addEventListener('mousedown', function close(ev) {
    if (!m.contains(ev.target)) { m.remove(); document.removeEventListener('mousedown', close); }
  }), 0);
}

function gridView(host, items, opts = {}) {
  if (!opts.noSort) items = sortItems(items);
  if (opts.sortButton !== false && !opts.noSort) {
    const b = document.createElement('button');
    b.className = 'btn';
    b.title = 'Sort & group';
    b.innerHTML = `${ico('sort')}${SORTS[S.sortBy]}${effectiveGrouping() !== 'none' ? ' · by ' + (effectiveGrouping() === 'album' ? 'album' : effectiveGrouping()) : ''}`;
    b.onclick = () => sortMenu(b);
    $('#topActions').prepend(b);
  }
  if (!items.length) {
    const [i, t, s] = opts.empty || ['photo', 'Nothing here yet', 'Photos and videos in your library folders appear here.'];
    host.innerHTML = `<div class="empty"><div><div class="big">${ico(i)}</div><h3>${t}</h3><p>${s}</p></div></div>`;
    return;
  }
  S.grid = new VGrid(host, items, opts);
}

function setCols(n) {
  S.cols = Math.max(3, Math.min(12, n));
  localStorage.cols = S.cols;
  $('#zoom').value = S.cols;
  if (S.grid) {
    const frac = S.grid.el.scrollTop / Math.max(1, S.grid.total);
    S.grid.build();
    S.grid.el.scrollTop = frac * S.grid.total;
    S.grid.render(true);
  }
}

// ---------------------------------------------------------------- selection
function toggleSel(p) { S.sel.has(p) ? S.sel.delete(p) : S.sel.add(p); selectionChanged(); }
function clearSelection(update = true) { S.sel.clear(); if (update) selectionChanged(); else $('#selectionBar').classList.add('hidden'); }
function selectedItems() { return [...S.sel].map((p) => S.byPath.get(p)).filter(Boolean); }

function selectionChanged() {
  S.grid?.refreshSelection();
  const bar = $('#selectionBar');
  if (!S.sel.size) { bar.classList.add('hidden'); return; }
  const items = selectedItems();
  const allFav = items.every((i) => i.fav);
  bar.classList.remove('hidden');
  bar.innerHTML = `<b>${S.sel.size} selected</b>
    <button class="icon-btn" data-a="fav" title="Favorite">${ico(allFav ? 'heart' : 'heartO')}</button>
    <button class="icon-btn" data-a="move" title="Move to album">${ico('move')}</button>
    <button class="icon-btn" data-a="copy" title="Copy to album">${ico('copy')}</button>
    <button class="icon-btn" data-a="folder" title="Show in Explorer">${ico('folder')}</button>
    <button class="icon-btn" data-a="del" title="Delete">${ico('del')}</button>
    <button class="icon-btn" data-a="x" title="Clear (Esc)">${ico('close')}</button>`;
  bar.querySelectorAll('button').forEach((b) => (b.onclick = () => selectionAction(b.dataset.a, items, allFav)));
}

async function selectionAction(a, items, allFav) {
  const paths = items.map((i) => i.path);
  if (a === 'x') return clearSelection();
  if (a === 'fav') { await setFavorite(paths, !allFav); return selectionChanged(); }
  if (a === 'folder') return window.pika.showInFolder(paths[0]);
  if (a === 'del') { if (await deleteItems(paths)) clearSelection(); return; }
  if (a === 'move' || a === 'copy') {
    const dir = await pickAlbum(a === 'move' ? `Move ${paths.length} to…` : `Copy ${paths.length} to…`);
    if (!dir) return;
    const n = await window.pika.moveCopy(paths, dir, a === 'copy');
    toast(`${a === 'move' ? 'Moved' : 'Copied'} ${n} item${n === 1 ? '' : 's'}`);
    clearSelection();
    await refresh();
  }
}

async function setFavorite(paths, value) {
  await window.pika.favorite(paths, value);
  for (const p of paths) { const it = S.byPath.get(p); if (it) it.fav = value; }
  updateNavCounts();
  S.grid?.render(true);
}

async function deleteItems(paths) {
  const ok = await confirmBox('Move to Recycle Bin?', `${paths.length} item${paths.length === 1 ? '' : 's'} will be moved to the Windows Recycle Bin. Google Drive will remove ${paths.length === 1 ? 'it' : 'them'} from the cloud too.`, 'Delete', true);
  if (!ok) return false;
  const n = await window.pika.trash(paths);
  toast(`Moved ${n} to Recycle Bin`);
  await refresh();
  return true;
}

// ---------------------------------------------------------------- albums / places
function albumsView(host) {
  const albums = albumsFrom(S.items);
  setTitle('Albums', `${albums.length} albums`);
  const favs = S.items.filter((i) => i.fav); const vids = S.items.filter((i) => i.kind === 'video');
  const places = placesFrom(S.items);
  host.innerHTML = `<div class="cards">
    <div class="tiles">
      ${tile('favorites', 'heart', 'Favorites', favs.length, 'linear-gradient(135deg,#ff5c8a,#ff9a6f)')}
      ${tile('videos', 'play', 'Videos', vids.length, 'linear-gradient(135deg,#5b4bff,#8f7cff)')}
      ${tile('places', 'place', 'Places', places.length, 'linear-gradient(135deg,#ffb547,#ff7a45)')}
      ${tile('map', 'map', 'Map', S.items.filter((i) => i.lat != null).length, 'linear-gradient(135deg,#1fb58f,#38d6c0)')}
      ${tile('recent', 'recent', 'Recent', '', 'linear-gradient(135deg,#607d8b,#90a4ae)')}
    </div>
    <h2 class="section-title">Albums</h2>
    <div class="card-grid">${albums.map((a, k) => `
      <div class="card" data-k="${k}"><div class="cover"><img loading="lazy" src="${thumbUrl(a.cover.path)}"></div>
      <h4>${esc(a.name)}</h4><p>${countLabel(a.items)}</p></div>`).join('')}</div></div>`;
  host.querySelectorAll('.tile').forEach((t) => (t.onclick = () => go(t.dataset.go)));
  host.querySelectorAll('.card').forEach((c) => (c.onclick = () => go('album', albums[+c.dataset.k].dir)));
}
function tile(id, icon, label, n, bg) {
  return `<div class="tile" data-go="${id}"><div class="t-ico" style="background:${bg}">${ico(icon)}</div><div><b>${label}</b><br><span>${n === '' ? '' : fmt.n(n)}</span></div></div>`;
}

function placesView(host) {
  const places = placesFrom(S.items);
  setTitle('Places', `${places.length} places`);
  if (!places.length) {
    host.innerHTML = `<div class="empty"><div><div class="big">${ico('place')}</div><h3>No places yet</h3><p>Geotagged photos are grouped by city once their locations are looked up.</p></div></div>`;
    return;
  }
  host.innerHTML = `<div class="cards"><div class="card-grid">${places.map((p, k) => `
    <div class="card" data-k="${k}"><div class="cover"><img loading="lazy" src="${thumbUrl(p.cover.path)}"><span class="pin">${p.items.length}</span></div>
    <h4>${esc(p.name)}</h4><p>${countLabel(p.items)}</p></div>`).join('')}</div></div>`;
  host.querySelectorAll('.card').forEach((c) => (c.onclick = () => go('place', places[+c.dataset.k].name)));
}

// ---------------------------------------------------------------- map
const TILES = {
  street: ['https://server.arcgisonline.com/ArcGIS/rest/services/World_Street_Map/MapServer/tile/{z}/{y}/{x}', 19, 'Tiles © Esri — Esri, HERE, Garmin, © OpenStreetMap contributors'],
  satellite: ['https://server.arcgisonline.com/ArcGIS/rest/services/World_Imagery/MapServer/tile/{z}/{y}/{x}', 19, 'Imagery © Esri, Maxar, Earthstar Geographics'],
  dark: ['https://server.arcgisonline.com/ArcGIS/rest/services/Canvas/World_Dark_Gray_Base/MapServer/tile/{z}/{y}/{x}', 16, '© Esri, HERE, Garmin, © OpenStreetMap contributors'],
};
function tileLayer(style) {
  const [url, maxNative, attribution] = TILES[style];
  return L.tileLayer(url, { maxZoom: 20, maxNativeZoom: maxNative, attribution });
}

function mapView(host) {
  const geo = S.items.filter((i) => i.lat != null);
  setTitle('Map', `${fmt.n(geo.length)} photos with location`);
  host.innerHTML = `<div id="map"></div>
    <div class="map-ui" style="top:14px;right:16px;display:flex;gap:10px">
      <div class="map-styles">${Object.keys(TILES).map((k) => `<button data-s="${k}" class="${k === S.mapStyle ? 'on' : ''}">${k[0].toUpperCase() + k.slice(1)}</button>`).join('')}</div>
      <button class="btn" id="fitAll">${ico('focus')}Show all</button>
    </div>
    <div class="map-ui map-strip hidden" id="strip"></div>`;
  const map = L.map('map', { zoomControl: false, worldCopyJump: true, minZoom: 2 }).setView([30, 10], 3);
  S.mapObj = map;
  L.control.zoom({ position: 'bottomright' }).addTo(map);
  let layer = tileLayer(S.mapStyle).addTo(map);
  host.querySelectorAll('.map-styles button').forEach((b) => (b.onclick = () => {
    S.mapStyle = localStorage.mapStyle = b.dataset.s;
    map.removeLayer(layer); layer = tileLayer(S.mapStyle).addTo(map);
    host.querySelectorAll('.map-styles button').forEach((x) => x.classList.toggle('on', x === b));
  }));
  if (!geo.length) return;
  const cluster = L.markerClusterGroup({
    maxClusterRadius: 70, showCoverageOnHover: false, spiderfyOnMaxZoom: true, chunkedLoading: true,
    iconCreateFunction(c) {
      const ms = c.getAllChildMarkers();
      let rep = ms[0].options.item;
      for (const m of ms) if (m.options.item.date > rep.date) rep = m.options.item;
      return L.divIcon({ className: '', iconSize: [62, 62], html: `<div class="photo-marker"><img src="${thumbUrl(rep.path)}"><span class="n">${ms.length > 999 ? '999+' : ms.length}</span></div>` });
    },
  });
  const markers = geo.map((it) => {
    const m = L.marker([it.lat, it.lng], { item: it, icon: L.divIcon({ className: '', iconSize: [62, 62], html: `<div class="photo-marker"><img src="${thumbUrl(it.path)}"></div>` }) });
    m.on('click', () => { const vis = visible(); openViewer(vis, Math.max(0, vis.indexOf(it))); });
    return m;
  });
  cluster.addLayers(markers);
  map.addLayer(cluster);
  const bounds = L.latLngBounds(geo.map((i) => [i.lat, i.lng]));
  map.fitBounds(bounds.pad(0.15));
  $('#fitAll').onclick = () => map.flyToBounds(bounds.pad(0.15), { duration: 0.8 });
  const visible = () => { const b = map.getBounds(); return geo.filter((i) => b.contains([i.lat, i.lng])); };
  const strip = $('#strip');
  const updateStrip = () => {
    const vis = visible();
    strip.classList.toggle('hidden', !vis.length);
    strip.innerHTML = vis.slice(0, 250).map((it, k) => `<img loading="lazy" data-k="${k}" src="${thumbUrl(it.path)}" title="${esc(it.name)}">`).join('');
    strip.querySelectorAll('img').forEach((im) => (im.onclick = () => openViewer(vis, +im.dataset.k)));
    $('#viewSub').textContent = `${fmt.n(geo.length)} with location · ${fmt.n(vis.length)} in view`;
  };
  map.on('moveend', updateStrip);
  updateStrip();
}

// ---------------------------------------------------------------- search
function searchView(host) {
  setTitle('Search');
  const filters = ['All', 'Photos', 'Videos', 'Favorites', 'With location'];
  S.searchQ = S.searchQ || '';
  S.searchF = S.searchF || 'All';
  $('#topActions').innerHTML = `<div class="search-wrap">${ico('search')}<input class="search-input" id="q" placeholder="Places, cameras, months, years, albums, file names…" value="${esc(S.searchQ)}"></div>`;
  host.innerHTML = `<div class="filter-chips">${filters.map((f) => `<button class="chip ${f === S.searchF ? 'on' : ''}" data-f="${f}">${f}</button>`).join('')}</div><div id="sres" style="position:absolute;inset:48px 0 0 0"></div>`;
  const q = $('#q');
  q.focus();
  const run = () => {
    S.searchQ = q.value;
    const res = $('#sres');
    res.innerHTML = '';
    if (S.grid) { S.grid.destroy(); S.grid = null; }
    const tokens = q.value.toLowerCase().split(/[\s,]+/).filter(Boolean);
    if (!tokens.length && S.searchF === 'All') return suggestions(res, q, run);
    const list = S.items.filter((it) => {
      if (S.searchF === 'Photos' && it.kind === 'video') return false;
      if (S.searchF === 'Videos' && it.kind !== 'video') return false;
      if (S.searchF === 'Favorites' && !it.fav) return false;
      if (S.searchF === 'With location' && it.lat == null) return false;
      if (!tokens.length) return true;
      const d = new Date(it.date);
      const hay = `${it.name} ${it.album} ${it.place || ''} ${it.make || ''} ${it.model || ''} ${d.toLocaleDateString('en', { month: 'long' })} ${d.toLocaleDateString(LOC, { month: 'long' })} ${d.getFullYear()} ${it.kind === 'video' ? 'video videos' : 'photo photos'} ${it.fav ? 'favorite' : ''}`.toLowerCase();
      return tokens.every((t) => hay.includes(t));
    });
    $('#viewSub').textContent = `${fmt.n(list.length)} results`;
    gridView(res, list, { sortButton: false, empty: ['search', 'No results', 'Try another place, date or camera.'] });
  };
  q.oninput = () => { clearTimeout(run.t); run.t = setTimeout(run, 180); };
  host.querySelectorAll('.filter-chips .chip').forEach((c) => (c.onclick = () => {
    S.searchF = c.dataset.f;
    host.querySelectorAll('.filter-chips .chip').forEach((x) => x.classList.toggle('on', x === c));
    run();
  }));
  run();
}

function suggestions(res, q, run) {
  const count = (arr) => [...arr.reduce((m, k) => m.set(k, (m.get(k) || 0) + 1), new Map())].sort((a, b) => b[1] - a[1]);
  const places = count(S.items.filter((i) => i.place).map((i) => i.place)).slice(0, 14);
  const cams = count(S.items.filter((i) => i.model).map((i) => i.model)).slice(0, 10);
  const years = count(S.items.map((i) => new Date(i.date).getFullYear())).sort((a, b) => b[0] - a[0]);
  const albums = count(S.items.map((i) => i.album)).slice(0, 12);
  const sec = (t, icon, list) => list.length ? `<h4>${t}</h4><div class="chips">${list.map(([k, n]) => `<button class="chip" data-v="${esc(k)}">${esc(k)} · ${n}</button>`).join('')}</div>` : '';
  res.innerHTML = `<div class="suggest" style="inset:0">${sec('Places', 'place', places)}${sec('Cameras', 'camera', cams)}${sec('Years', 'calendar', years)}${sec('Albums', 'folder', albums)}</div>`;
  res.querySelectorAll('.chip').forEach((c) => (c.onclick = () => { q.value = c.dataset.v; run(); }));
  $('#viewSub').textContent = '';
}

// ---------------------------------------------------------------- settings
async function settingsView(host) {
  setTitle('Settings');
  const st = await window.pika.status();
  host.innerHTML = `<div class="settings">
    <div class="group-title">Library folders</div>
    <div class="group">${st.roots.map((r) => `
      <div class="srow"><div class="ib">${ico('folder')}</div><div class="t"><b>${esc(r)}</b><span>${fmt.n(S.items.filter((i) => i.path.startsWith(r)).length)} items</span></div>
      <button class="btn" data-open="${esc(r)}">Open</button><button class="btn" data-rm="${esc(r)}">Remove</button></div>`).join('')}
      <div class="srow"><div class="t"><b>Add a folder</b><span>Show photos from another folder too</span></div><button class="btn primary" id="addRoot">${ico('folder')}Add folder</button></div>
    </div>
    <div class="group-title">Appearance</div>
    <div class="group">
      <div class="srow"><div class="t"><b>Theme</b><span>Dark or light</span></div>
        <div class="seg"><button data-th="dark" class="${S.theme === 'dark' ? 'on' : ''}">Dark</button><button data-th="light" class="${S.theme === 'light' ? 'on' : ''}">Light</button></div></div>
      <div class="srow"><div class="t"><b>Grid size</b><span>Ctrl + mouse wheel in the grid also works</span></div><input type="range" min="3" max="12" value="${S.cols}" id="colsSet"></div>
    </div>
    <div class="group-title">Sync</div>
    <div class="group">
      <div class="srow"><div class="ib">${ico('cloud')}</div><div class="t"><b>Google Drive for desktop</b>
        <span>${st.roots.some((r) => /photos/i.test(r)) ? 'D:\\PHOTOS is kept in sync with Google Drive by the Drive app — changes here reach your phone and tablet automatically.' : 'Add your Google Drive folder to see the same library as on your phone.'}</span></div></div>
      <div class="srow"><div class="t"><b>Rescan library</b><span>Re-read new or changed files</span></div><button class="btn" id="rescan">${ico('refresh')}Rescan</button></div>
    </div>
    <div class="group-title">Privacy</div>
    <div class="group"><div class="srow"><div class="ib">${ico('lock')}</div><div class="t"><b>PIN lock</b><span>Pika asks for your 4-digit PIN every time it opens</span></div><button class="btn" id="changePin">Change PIN</button></div></div>
    <div class="group-title">About</div>
    <div class="group"><div class="srow"><div class="t"><b>Pika for Windows 1.0</b><span>Maps © Esri & OpenStreetMap contributors · Places by OpenStreetMap Nominatim</span></div></div></div>
  </div>`;
  host.querySelectorAll('[data-open]').forEach((b) => (b.onclick = () => window.pika.openDefault(b.dataset.open)));
  host.querySelectorAll('[data-rm]').forEach((b) => (b.onclick = async () => { await window.pika.removeRoot(b.dataset.rm); await refresh(); go('settings'); }));
  $('#addRoot').onclick = async () => { await window.pika.addRoot(); await refresh(); go('settings'); };
  host.querySelectorAll('[data-th]').forEach((b) => (b.onclick = () => { applyTheme(b.dataset.th); go('settings'); }));
  $('#colsSet').oninput = (e) => setCols(+e.target.value);
  $('#changePin').onclick = () => showLock('change');
  $('#rescan').onclick = async () => { toast('Rescanning…'); await window.pika.rescan(); await refresh(); toast('Library up to date'); };
}

function applyTheme(t) {
  S.theme = localStorage.theme = t;
  document.documentElement.dataset.theme = t;
  window.pika.setTheme(t);
}

// ---------------------------------------------------------------- modal helpers
function modal(html) {
  const m = $('#modal');
  m.innerHTML = `<div class="dialog">${html}</div>`;
  m.classList.remove('hidden');
  return m;
}
function closeModal() { $('#modal').classList.add('hidden'); $('#modal').innerHTML = ''; }

function confirmBox(title, text, ok = 'OK', danger = false) {
  return new Promise((resolve) => {
    const m = modal(`<h3>${esc(title)}</h3><p style="color:var(--text2)">${esc(text)}</p>
      <div class="actions"><button class="btn" id="mc">Cancel</button><button class="btn ${danger ? 'danger' : 'primary'}" id="mo">${esc(ok)}</button></div>`);
    $('#mc', m).onclick = () => { closeModal(); resolve(false); };
    $('#mo', m).onclick = () => { closeModal(); resolve(true); };
  });
}

function promptBox(title, value, ok = 'Save') {
  return new Promise((resolve) => {
    const m = modal(`<h3>${esc(title)}</h3><input type="text" id="mi" value="${esc(value)}">
      <div class="actions"><button class="btn" id="mc">Cancel</button><button class="btn primary" id="mo">${esc(ok)}</button></div>`);
    const i = $('#mi', m); i.focus(); i.select();
    const done = (v) => { closeModal(); resolve(v); };
    $('#mc', m).onclick = () => done(null);
    $('#mo', m).onclick = () => done(i.value.trim() || null);
    i.onkeydown = (e) => { if (e.key === 'Enter') done(i.value.trim() || null); if (e.key === 'Escape') done(null); };
  });
}

function pickAlbum(title) {
  return new Promise((resolve) => {
    const albums = albumsFrom(S.items);
    const root = S.items[0]?.path.split('\\').slice(0, -2).join('\\') || '';
    const m = modal(`<h3>${esc(title)}</h3>
      <div style="display:flex;gap:8px"><input type="text" id="na" placeholder="New album name"><button class="btn primary" id="nb">Create</button></div>
      <div class="list">${albums.map((a, k) => `<button data-k="${k}">${ico('folder')}<span><b>${esc(a.name)}</b><br><small style="color:var(--text2)">${esc(a.dir)}</small></span></button>`).join('')}</div>
      <div class="actions"><button class="btn" id="other">${ico('folder')}Other folder…</button><button class="btn" id="mc">Cancel</button></div>`);
    const done = (v) => { closeModal(); resolve(v); };
    m.querySelectorAll('.list button').forEach((b) => (b.onclick = () => done(albums[+b.dataset.k].dir)));
    $('#nb', m).onclick = () => { const n = $('#na', m).value.replace(/[\\/:*?"<>|]/g, '').trim(); if (n) done(root + '\\' + n); };
    $('#other', m).onclick = async () => done(await window.pika.pickFolder());
    $('#mc', m).onclick = () => done(null);
  });
}

// ---------------------------------------------------------------- viewer
const V = { list: [], i: 0, scale: 1, fit: 1, x: 0, y: 0, info: localStorage.info === '1', slide: null, idleT: null };

function openViewer(list, i) {
  if (!list.length) return;
  V.list = list; V.i = i;
  const el = $('#viewer');
  el.classList.remove('hidden');
  el.innerHTML = `
    <div class="v-stage" id="vs"></div>
    <div class="v-top">
      <button class="icon-btn" id="vClose" title="Back (Esc)">${ico('back')}</button>
      <div class="v-title" id="vTitle"></div>
      <div class="spacer"></div>
      <button class="icon-btn" id="vSlide" title="Slideshow (Space)">${ico('slideshow')}</button>
      <button class="icon-btn" id="vFav" title="Favorite (F)"></button>
      <button class="icon-btn" id="vEdit" title="Edit (E)">${ico('edit')}</button>
      <button class="icon-btn" id="vInfo" title="Info (I)">${ico('info')}</button>
      <button class="icon-btn" id="vDel" title="Delete (Del)">${ico('del')}</button>
      <button class="icon-btn" id="vMore" title="More">${ico('more')}</button>
    </div>
    <button class="v-nav prev" id="vPrev">${ico('chevL')}</button>
    <button class="v-nav next" id="vNext">${ico('chevR')}</button>`;
  $('#vClose').onclick = closeViewer;
  $('#vPrev').onclick = () => step(-1);
  $('#vNext').onclick = () => step(1);
  $('#vInfo').onclick = () => { V.info = !V.info; localStorage.info = V.info ? '1' : '0'; renderInfo(); fitImage(); };
  $('#vFav').onclick = toggleFavViewer;
  $('#vDel').onclick = deleteViewer;
  $('#vEdit').onclick = () => openEditor(cur());
  $('#vSlide').onclick = toggleSlideshow;
  $('#vMore').onclick = moreMenu;
  el.onmousemove = () => { el.classList.remove('idle'); clearTimeout(V.idleT); V.idleT = setTimeout(() => el.classList.add('idle'), 2600); };
  setupStage();
  showItem();
}

const cur = () => V.list[V.i];

function closeViewer() {
  stopSlideshow();
  const el = $('#viewer');
  el.querySelector('video')?.pause();
  el.classList.add('hidden');
  el.innerHTML = '';
  if (V.dirty) { V.dirty = false; refresh(true); }
}

function step(d) {
  const n = V.i + d;
  if (n < 0 || n >= V.list.length) return false;
  V.i = n;
  showItem();
  return true;
}

// Decoded-image cache: next/previous photos are ready before you press the arrow.
const imgCache = new Map();
function viewUrl(it) { return needsPreview(it) ? previewUrl(it.path) : fileUrl(it.path); }
function loadImg(url) {
  if (imgCache.has(url)) {
    const p = imgCache.get(url);
    imgCache.delete(url); imgCache.set(url, p); // LRU bump
    return p;
  }
  const im = new Image();
  im.decoding = 'async';
  im.draggable = false;
  im.src = url;
  const p = im.decode().then(() => im).catch((e) => { imgCache.delete(url); throw e; });
  imgCache.set(url, p);
  while (imgCache.size > 10) imgCache.delete(imgCache.keys().next().value);
  return p;
}

async function showItem() {
  const it = cur();
  const token = (V.token = (V.token || 0) + 1);
  const stage = $('#vs');
  stage.querySelector('video')?.pause();
  $('#vTitle').innerHTML = `<b>${fmt.day(it.date)}</b><span>${fmt.time(it.date)}${it.place ? ' · ' + esc(it.place) : ''} · ${V.i + 1} / ${V.list.length}</span>`;
  $('#vFav').innerHTML = ico(it.fav ? 'heart' : 'heartO');
  $('#vFav').classList.toggle('on', !!it.fav);
  $('#vPrev').style.visibility = V.i > 0 ? 'visible' : 'hidden';
  $('#vNext').style.visibility = V.i < V.list.length - 1 ? 'visible' : 'hidden';
  clearTimeout(V.infoT);
  V.infoT = setTimeout(() => { if (token === V.token) renderInfo(); }, 120);
  if (it.kind === 'video') {
    V.img = null;
    const v = document.createElement('video');
    v.src = fileUrl(it.path); v.controls = true; v.autoplay = true; v.poster = thumbUrl(it.path);
    v.onerror = () => { stage.innerHTML = `<div class="empty" style="color:#ccc"><div><h3 style="color:#fff">Can't play this video here</h3><p>${esc(it.name)}</p><button class="btn primary" id="ext">${ico('open')}Open in default player</button></div></div>`; $('#ext').onclick = () => window.pika.openDefault(it.path); };
    stage.replaceChildren(v);
  } else {
    // Keep the current picture on screen until the next one is fully decoded — no black flash.
    const spin = setTimeout(() => { if (token === V.token) stage.classList.add('loading'); }, 180);
    try {
      const im = await loadImg(viewUrl(it));
      if (token !== V.token) return;
      V.img = im;
      im.classList.remove('shown');
      fitImage();                 // position before it becomes visible
      stage.replaceChildren(im);
      requestAnimationFrame(() => im.classList.add('shown'));
    } catch (_) {
      if (token === V.token) stage.innerHTML = `<div class="empty" style="color:#ccc"><div><h3 style="color:#fff">Can't show this image</h3><p>${esc(it.name)}</p></div></div>`;
    } finally {
      clearTimeout(spin);
      stage.classList.remove('loading');
    }
  }
  preload(token);
}

function preload(token) {
  // Warm up neighbours (next two, previous one) once the current image is shown.
  setTimeout(() => {
    if (token !== V.token) return;
    for (const d of [1, 2, -1]) {
      const n = V.list[V.i + d];
      if (n && n.kind !== 'video') loadImg(viewUrl(n)).catch(() => {});
    }
  }, 60);
}

function setupStage() {
  const st = $('#vs');
  let drag = null;
  st.addEventListener('wheel', (e) => {
    if (!V.img || cur().kind === 'video') return;
    e.preventDefault();
    const r = st.getBoundingClientRect();
    const mx = e.clientX - r.left, my = e.clientY - r.top;
    const old = V.scale;
    V.scale = Math.min(V.fit * 12, Math.max(V.fit, V.scale * (e.deltaY < 0 ? 1.18 : 1 / 1.18)));
    V.x = mx - ((mx - V.x) * V.scale) / old;
    V.y = my - ((my - V.y) * V.scale) / old;
    clampPan(); applyTransform();
  }, { passive: false });
  st.addEventListener('mousedown', (e) => { if (V.scale > V.fit + 0.001) { drag = { x: e.clientX - V.x, y: e.clientY - V.y }; st.classList.add('dragging'); } });
  window.addEventListener('mousemove', (e) => { if (drag) { V.x = e.clientX - drag.x; V.y = e.clientY - drag.y; clampPan(); applyTransform(); } });
  window.addEventListener('mouseup', () => { drag = null; st.classList.remove('dragging'); });
  st.addEventListener('dblclick', (e) => {
    if (!V.img || cur().kind === 'video') return;
    if (V.scale > V.fit + 0.001) return fitImage();
    const r = st.getBoundingClientRect();
    const mx = e.clientX - r.left, my = e.clientY - r.top;
    const old = V.scale; V.scale = Math.max(V.fit * 2.5, 1);
    V.x = mx - ((mx - V.x) * V.scale) / old; V.y = my - ((my - V.y) * V.scale) / old;
    clampPan(); applyTransform();
  });
  new ResizeObserver(() => fitImage()).observe(st);
}

function fitImage() {
  const st = $('#vs');
  if (!st || !V.img || !V.img.naturalWidth || cur()?.kind === 'video') return;
  const W = st.clientWidth, H = st.clientHeight;
  V.fit = Math.min(W / V.img.naturalWidth, H / V.img.naturalHeight, 1.5);
  V.scale = V.fit;
  V.x = (W - V.img.naturalWidth * V.scale) / 2;
  V.y = (H - V.img.naturalHeight * V.scale) / 2;
  applyTransform();
}
function clampPan() {
  const st = $('#vs'); const W = st.clientWidth, H = st.clientHeight;
  const w = V.img.naturalWidth * V.scale, h = V.img.naturalHeight * V.scale;
  V.x = w <= W ? (W - w) / 2 : Math.min(0, Math.max(W - w, V.x));
  V.y = h <= H ? (H - h) / 2 : Math.min(0, Math.max(H - h, V.y));
}
function applyTransform() {
  if (V.img) { V.img.style.left = '0'; V.img.style.top = '0'; V.img.style.transform = `translate(${V.x}px,${V.y}px) scale(${V.scale})`; }
}

async function toggleFavViewer() {
  const it = cur();
  await setFavorite([it.path], !it.fav);
  $('#vFav').innerHTML = ico(it.fav ? 'heart' : 'heartO');
  $('#vFav').classList.toggle('on', !!it.fav);
}

async function deleteViewer() {
  const it = cur();
  if (!(await deleteItems([it.path]))) return;
  V.list = V.list.filter((x) => x.path !== it.path);
  if (!V.list.length) return closeViewer();
  V.i = Math.min(V.i, V.list.length - 1);
  showItem();
}

function moreMenu() {
  const it = cur();
  const m = modal(`<h3>${esc(it.name)}</h3><div class="list">
    <button data-a="explorer">${ico('folder')}Show in Explorer</button>
    <button data-a="default">${ico('open')}Open with default app</button>
    <button data-a="rename">${ico('edit')}Rename</button>
    <button data-a="move">${ico('move')}Move to album…</button>
    <button data-a="copy">${ico('copy')}Copy to album…</button>
    ${it.lat != null ? `<button data-a="gmaps">${ico('map')}Open location in Google Maps</button>` : ''}
    </div><div class="actions"><button class="btn" id="mc">Close</button></div>`);
  $('#mc', m).onclick = closeModal;
  m.querySelectorAll('.list button').forEach((b) => (b.onclick = async () => {
    closeModal();
    const a = b.dataset.a;
    if (a === 'explorer') window.pika.showInFolder(it.path);
    if (a === 'default') window.pika.openDefault(it.path);
    if (a === 'gmaps') window.open(`https://www.google.com/maps?q=${it.lat},${it.lng}`);
    if (a === 'rename') {
      const base = it.name.replace(/\.[^.]+$/, '');
      const v = await promptBox('Rename', base, 'Rename');
      if (v && v !== base) {
        const np = await window.pika.rename(it.path, v);
        if (np) { toast('Renamed'); await refresh(true); V.list[V.i] = S.byPath.get(np) || V.list[V.i]; showItem(); } else toast("Couldn't rename (name taken?)");
      }
    }
    if (a === 'move' || a === 'copy') {
      const dir = await pickAlbum(a === 'move' ? 'Move to…' : 'Copy to…');
      if (!dir) return;
      await window.pika.moveCopy([it.path], dir, a === 'copy');
      toast(a === 'move' ? 'Moved' : 'Copied');
      if (a === 'move') { V.list.splice(V.i, 1); await refresh(true); if (!V.list.length) return closeViewer(); V.i = Math.min(V.i, V.list.length - 1); showItem(); } else refresh(true);
    }
  }));
}

function toggleSlideshow() { V.slide ? stopSlideshow() : startSlideshow(); }
function startSlideshow() {
  $('#viewer').classList.add('idle');
  V.slide = setInterval(() => { if (!step(1)) stopSlideshow(); }, 3500);
  toast('Slideshow — press Space or Esc to stop');
}
function stopSlideshow() { if (V.slide) { clearInterval(V.slide); V.slide = null; } }

function irow(icon, title, sub) {
  return `<div class="irow"><div class="ib">${ico(icon)}</div><div><b>${esc(title)}</b>${sub ? `<span>${esc(sub)}</span>` : ''}</div></div>`;
}

async function renderInfo() {
  const el = $('#viewer');
  el.querySelector('.v-info')?.remove();
  if (V.miniMap) { V.miniMap.remove(); V.miniMap = null; }
  if (!V.info) return;
  const it = cur();
  const p = document.createElement('div');
  p.className = 'v-info';
  const mp = it.width && it.height && it.kind !== 'video' ? ` · ${(it.width * it.height / 1e6).toFixed(1)} MP` : '';
  const cam = [it.make && !(it.model || '').toLowerCase().startsWith(it.make.toLowerCase()) ? it.make : '', it.model].filter(Boolean).join(' ');
  const pills = [
    it.fNumber && `ƒ/${(+it.fNumber).toFixed(1)}`, it.exposure && fmt.exp(it.exposure), it.iso && `ISO ${it.iso}`,
    it.focal && `${(+it.focal).toFixed(1)} mm`, it.focal35 && `${it.focal35} mm eq.`, it.flash != null && (it.flash ? 'Flash' : 'No flash'),
  ].filter(Boolean);
  p.innerHTML = `<h2>${fmt.full(it.date)}</h2><div class="sub">${fmt.time(it.date)}${it.offset ? ' · GMT' + esc(it.offset) : ''}</div>
    <div class="sec">Details</div>
    ${irow(it.kind === 'video' ? 'video' : 'photo', it.name, [fmt.size(it.size), it.width ? `${it.width} × ${it.height}` : '', mp.slice(3)].filter(Boolean).join(' · '))}
    ${irow('folder', it.album, it.path)}
    ${cam || pills.length ? `<div class="sec">Camera</div>${irow('camera', cam || 'Camera', it.lens || it.software || '')}${pills.length ? `<div class="pills">${pills.map((x) => `<span class="pill">${x}</span>`).join('')}</div>` : ''}` : ''}
    ${it.kind === 'video' ? `<div class="sec">Video</div>${irow('play', fmt.dur(it.duration), [it.codec && it.codec.toUpperCase(), it.fps && Math.round(it.fps) + ' fps', it.bitrate && (it.bitrate / 1e6).toFixed(1) + ' Mbps'].filter(Boolean).join(' · '))}` : ''}
    <div class="sec">Location</div>
    ${it.lat != null ? `${irow('place', it.place || 'Location', '…')}${it.alt != null ? irow('alt', 'Altitude', Math.round(it.alt) + ' m') : ''}${irow('ruler', `${it.lat.toFixed(6)}, ${it.lng.toFixed(6)}`, 'Coordinates')}<div class="mini-map" id="miniMap"></div>`
      : irow('place', 'No location data', "This item wasn't geotagged when it was captured")}`;
  el.appendChild(p);
  if (it.lat != null) {
    const mm = L.map('miniMap', { zoomControl: false, attributionControl: false, dragging: false, scrollWheelZoom: false, doubleClickZoom: false })
      .setView([it.lat, it.lng], 14);
    tileLayer(S.theme === 'dark' ? 'dark' : 'street').addTo(mm);
    L.marker([it.lat, it.lng], { icon: L.divIcon({ className: '', iconSize: [44, 44], html: `<div class="photo-marker" style="width:44px;height:44px;border-radius:12px"><img src="${thumbUrl(it.path)}"></div>` }) }).addTo(mm);
    V.miniMap = mm;
    $('#miniMap').onclick = () => window.open(`https://www.google.com/maps?q=${it.lat},${it.lng}`);
    const addr = await window.pika.address(it.lat, it.lng);
    if (cur() === it) {
      const rows = p.querySelectorAll('.irow');
      const locRow = [...rows].find((r) => r.textContent.includes('…'));
      if (locRow) locRow.querySelector('span').textContent = addr || 'Address unavailable';
    }
  }
}

// ---------------------------------------------------------------- editor
const LOOKS = {
  Original: '', Vivid: 'saturate(1.45) contrast(1.1)', Warm: 'sepia(.22) saturate(1.2)', Cool: 'hue-rotate(-12deg) saturate(1.05) brightness(1.03)',
  Mono: 'grayscale(1)', Noir: 'grayscale(1) contrast(1.45)', Sepia: 'sepia(.85)', Fade: 'saturate(.75) contrast(.82) brightness(1.08)',
};
const E = {};

function editFilter() {
  const a = E.adj;
  const parts = [LOOKS[E.look]];
  if (a.brightness) parts.push(`brightness(${1 + a.brightness * 0.6})`);
  if (a.contrast) parts.push(`contrast(${1 + a.contrast * 0.8})`);
  if (a.saturation) parts.push(`saturate(${1 + a.saturation})`);
  if (a.warmth > 0) parts.push(`sepia(${a.warmth * 0.35})`);
  if (a.warmth < 0) parts.push(`hue-rotate(${a.warmth * 20}deg)`);
  return parts.filter(Boolean).join(' ') || 'none';
}

async function openEditor(it) {
  if (it.kind === 'video') return toast('Videos open in your default editor'), window.pika.openDefault(it.path);
  stopSlideshow();
  const src = new Image();
  src.crossOrigin = 'anonymous';
  src.src = (needsPreview(it) ? previewUrl(it.path) : fileUrl(it.path)) + '&edit=1';
  try { await src.decode(); } catch (_) { return toast("Can't open this image for editing"); }
  // working canvas (max 4096 px)
  const k = Math.min(1, 4096 / Math.max(src.naturalWidth, src.naturalHeight));
  E.base = document.createElement('canvas');
  E.base.width = Math.round(src.naturalWidth * k); E.base.height = Math.round(src.naturalHeight * k);
  E.base.getContext('2d').drawImage(src, 0, 0, E.base.width, E.base.height);
  Object.assign(E, { it, tab: 'crop', crop: { l: 0, t: 0, r: 1, b: 1 }, ratio: null, ratioLabel: 'Free', adj: { brightness: 0, contrast: 0, saturation: 0, warmth: 0 }, adjKind: 'brightness', look: 'Original' });
  const el = $('#editor');
  el.classList.remove('hidden');
  el.innerHTML = `<div class="e-wrap">
    <div class="e-top">
      <button class="icon-btn" id="eClose" title="Cancel">${ico('close')}</button><b style="font-size:18px">Edit</b><div class="spacer"></div>
      <button class="icon-btn" id="eCompare" title="Hold to compare">${ico('compare')}</button>
      <button class="btn" id="eCopy">Save as copy</button>
      ${/\.jpe?g$/i.test(it.name) ? '<button class="btn primary" id="eSave">Save</button>' : ''}
    </div>
    <div class="e-stage" id="eStage"><div class="e-canvas-wrap" id="eWrap"><canvas id="eCanvas"></canvas></div></div>
    <div class="e-panel"><div class="e-tools" id="eTools"></div>
      <div class="e-tabs">
        <button data-t="crop">${ico('crop')}Crop</button><button data-t="adjust">${ico('tune')}Adjust</button><button data-t="filters">${ico('filter')}Filters</button>
      </div></div></div>`;
  $('#eClose').onclick = closeEditor;
  $('#eCopy').onclick = () => saveEdit(false);
  if ($('#eSave')) $('#eSave').onclick = () => saveEdit(true);
  const cmp = $('#eCompare');
  cmp.onmousedown = () => ($('#eCanvas').style.filter = 'none');
  cmp.onmouseup = cmp.onmouseleave = () => ($('#eCanvas').style.filter = editFilter());
  el.querySelectorAll('.e-tabs button').forEach((b) => (b.onclick = () => { E.tab = b.dataset.t; drawEditor(); }));
  new ResizeObserver(() => drawEditor()).observe($('#eStage'));
  drawEditor();
}

function closeEditor() { $('#editor').classList.add('hidden'); $('#editor').innerHTML = ''; }

function transformBase(rotate, flip) {
  const c = document.createElement('canvas');
  const sw = E.base.width, sh = E.base.height;
  const swap = rotate % 180 !== 0;
  c.width = swap ? sh : sw; c.height = swap ? sw : sh;
  const ctx = c.getContext('2d');
  ctx.translate(c.width / 2, c.height / 2);
  ctx.rotate((rotate * Math.PI) / 180);
  if (flip) ctx.scale(-1, 1);
  ctx.drawImage(E.base, -sw / 2, -sh / 2);
  E.base = c;
}

function fitAspect(ratio) {
  if (!ratio) return { l: 0, t: 0, r: 1, b: 1 };
  const ir = E.base.width / E.base.height;
  if (ratio > ir) { const hn = ir / ratio; return { l: 0, t: (1 - hn) / 2, r: 1, b: (1 + hn) / 2 }; }
  const wn = ratio / ir; return { l: (1 - wn) / 2, t: 0, r: (1 + wn) / 2, b: 1 };
}

function drawEditor() {
  const stage = $('#eStage'); if (!stage) return;
  const cv = $('#eCanvas');
  const maxW = stage.clientWidth - 48, maxH = stage.clientHeight - 48;
  const s = Math.min(maxW / E.base.width, maxH / E.base.height, 1);
  cv.width = Math.round(E.base.width * s); cv.height = Math.round(E.base.height * s);
  cv.getContext('2d').drawImage(E.base, 0, 0, cv.width, cv.height);
  cv.style.filter = editFilter();
  document.querySelectorAll('.e-tabs button').forEach((b) => b.classList.toggle('on', b.dataset.t === E.tab));
  const wrap = $('#eWrap');
  wrap.querySelector('.crop-box')?.remove();
  const tools = $('#eTools');
  if (E.tab === 'crop') {
    const box = document.createElement('div');
    box.className = 'crop-box';
    box.innerHTML = '<span class="h tl"></span><span class="h tr"></span><span class="h bl"></span><span class="h br"></span>';
    wrap.appendChild(box);
    const place = () => { box.style.left = E.crop.l * cv.width + 'px'; box.style.top = E.crop.t * cv.height + 'px'; box.style.width = (E.crop.r - E.crop.l) * cv.width + 'px'; box.style.height = (E.crop.b - E.crop.t) * cv.height + 'px'; };
    place();
    box.onmousedown = (e) => {
      e.preventDefault();
      const mode = e.target.classList.contains('h') ? [...e.target.classList].find((c) => c !== 'h') : 'move';
      const start = { x: e.clientX, y: e.clientY, c: { ...E.crop } };
      const ratioN = E.ratio ? (E.ratio * E.base.height) / E.base.width : null;
      const mm = (ev) => {
        const dx = (ev.clientX - start.x) / cv.width, dy = (ev.clientY - start.y) / cv.height;
        let { l, t, r, b } = start.c; const MIN = 0.06;
        if (mode === 'move') { const w = r - l, h = b - t; l = Math.min(1 - w, Math.max(0, l + dx)); t = Math.min(1 - h, Math.max(0, t + dy)); r = l + w; b = t + h; }
        else {
          if (mode.includes('l')) l += dx; if (mode.includes('r')) r += dx; if (mode.includes('t')) t += dy; if (mode.includes('b')) b += dy;
          l = Math.max(0, Math.min(l, r - MIN)); r = Math.min(1, Math.max(r, l + MIN)); t = Math.max(0, Math.min(t, b - MIN)); b = Math.min(1, Math.max(b, t + MIN));
          if (ratioN) {
            let w = r - l, h = w / ratioN;
            const maxH = mode.includes('t') ? b : 1 - t;
            if (h > maxH) { h = maxH; w = h * ratioN; }
            if (mode.includes('l')) l = r - w; else r = l + w;
            if (mode.includes('t')) t = b - h; else b = t + h;
          }
        }
        E.crop = { l, t, r, b }; place();
      };
      const mu = () => { window.removeEventListener('mousemove', mm); window.removeEventListener('mouseup', mu); };
      window.addEventListener('mousemove', mm); window.addEventListener('mouseup', mu);
    };
    const ratios = [['Free', null], ['Original', E.base.width / E.base.height], ['1:1', 1], ['4:3', 4 / 3], ['3:4', 3 / 4], ['16:9', 16 / 9], ['9:16', 9 / 16]];
    tools.innerHTML = `<button class="chip" id="eRot">↻ Rotate</button><button class="chip" id="eFlip">⇋ Flip</button><button class="chip" id="eReset">Reset</button><span style="width:16px"></span>
      ${ratios.map(([l]) => `<button class="chip ${E.ratioLabel === l ? 'on' : ''}" data-r="${l}">${l}</button>`).join('')}`;
    $('#eRot').onclick = () => { transformBase(90, false); E.crop = { l: 0, t: 0, r: 1, b: 1 }; E.ratio = null; E.ratioLabel = 'Free'; drawEditor(); };
    $('#eFlip').onclick = () => { transformBase(0, true); E.crop = { l: 1 - E.crop.r, t: E.crop.t, r: 1 - E.crop.l, b: E.crop.b }; drawEditor(); };
    $('#eReset').onclick = () => { E.crop = { l: 0, t: 0, r: 1, b: 1 }; E.ratio = null; E.ratioLabel = 'Free'; drawEditor(); };
    tools.querySelectorAll('[data-r]').forEach((b) => (b.onclick = () => { const r = ratios.find((x) => x[0] === b.dataset.r); E.ratioLabel = r[0]; E.ratio = r[1]; E.crop = fitAspect(r[1]); drawEditor(); }));
  } else if (E.tab === 'adjust') {
    const kinds = ['brightness', 'contrast', 'saturation', 'warmth'];
    tools.innerHTML = `<div style="display:flex;flex-direction:column;gap:12px;align-items:center">
      <div>${kinds.map((k) => `<button class="chip ${E.adjKind === k ? 'on' : ''}" data-k="${k}">${k[0].toUpperCase() + k.slice(1)}${E.adj[k] ? ' ' + Math.round(E.adj[k] * 100) : ''}</button>`).join(' ')}
      <button class="chip" id="eAdjReset">Reset</button></div>
      <div class="slider-row"><span>−</span><input type="range" min="-100" max="100" value="${Math.round(E.adj[E.adjKind] * 100)}" id="eSl"><span>+</span></div></div>`;
    tools.querySelectorAll('[data-k]').forEach((b) => (b.onclick = () => { E.adjKind = b.dataset.k; drawEditor(); }));
    $('#eAdjReset').onclick = () => { E.adj = { brightness: 0, contrast: 0, saturation: 0, warmth: 0 }; drawEditor(); };
    $('#eSl').oninput = (e) => { E.adj[E.adjKind] = +e.target.value / 100; cv.style.filter = editFilter(); };
    $('#eSl').onchange = () => drawEditor();
  } else {
    const thumb = cv.toDataURL('image/jpeg', 0.6);
    tools.innerHTML = `<div class="filters">${Object.keys(LOOKS).map((l) => `<div class="f ${E.look === l ? 'on' : ''}" data-l="${l}"><img src="${thumb}" style="filter:${LOOKS[l] || 'none'}">${l}</div>`).join('')}</div>`;
    tools.querySelectorAll('.f').forEach((f) => (f.onclick = () => { E.look = f.dataset.l; drawEditor(); }));
  }
}

async function saveEdit(overwrite) {
  if (overwrite && !(await confirmBox('Replace the original?', 'The original photo will be overwritten. Date, camera and location info are kept.', 'Replace'))) return;
  const { l, t, r, b } = E.crop;
  const sx = Math.round(l * E.base.width), sy = Math.round(t * E.base.height);
  const sw = Math.max(1, Math.round((r - l) * E.base.width)), sh = Math.max(1, Math.round((b - t) * E.base.height));
  const out = document.createElement('canvas');
  out.width = sw; out.height = sh;
  const ctx = out.getContext('2d');
  ctx.filter = editFilter();
  ctx.drawImage(E.base, sx, sy, sw, sh, 0, 0, sw, sh);
  const target = await window.pika.saveEdited(E.it.path, out.toDataURL('image/jpeg', 0.93), overwrite);
  toast(overwrite ? 'Saved' : 'Saved as ' + target.split('\\').pop());
  closeEditor();
  await refresh(true);
  if (!$('#viewer').classList.contains('hidden')) {
    const fresh = S.byPath.get(target);
    if (fresh) { if (overwrite) V.list[V.i] = fresh; else { V.list.splice(V.i + 1, 0, fresh); V.i++; } }
    showItem();
  }
}

// ---------------------------------------------------------------- keyboard
document.addEventListener('keydown', (e) => {
  if (e.target.tagName === 'INPUT') return;
  const viewerOpen = !$('#viewer').classList.contains('hidden');
  const editorOpen = !$('#editor').classList.contains('hidden');
  if (!$('#modal').classList.contains('hidden')) { if (e.key === 'Escape') closeModal(); return; }
  if (editorOpen) { if (e.key === 'Escape') closeEditor(); return; }
  if (viewerOpen) {
    if (e.key === 'Escape') { if (V.slide) stopSlideshow(); else closeViewer(); }
    else if (e.key === 'ArrowRight') step(1);
    else if (e.key === 'ArrowLeft') step(-1);
    else if (e.key.toLowerCase() === 'i') $('#vInfo').click();
    else if (e.key.toLowerCase() === 'f') toggleFavViewer();
    else if (e.key.toLowerCase() === 'e') openEditor(cur());
    else if (e.key === 'Delete') deleteViewer();
    else if (e.key === ' ') { e.preventDefault(); toggleSlideshow(); }
    return;
  }
  if (e.key === 'Escape' && S.sel.size) clearSelection();
  if (e.key === 'Delete' && S.sel.size) selectionAction('del', selectedItems());
  if ((e.ctrlKey && e.key.toLowerCase() === 'a') && S.grid) { e.preventDefault(); S.grid.items.forEach((i) => S.sel.add(i.path)); selectionChanged(); }
  if (e.ctrlKey && e.key.toLowerCase() === 'f') { e.preventDefault(); go('search'); }
});

// ---------------------------------------------------------------- status / init
function renderStatus(s) {
  S.status = { ...S.status, ...s };
  const st = S.status;
  const el = $('#libStatus');
  if (st.scanning) {
    const pct = st.total ? Math.round((st.done / st.total) * 100) : 0;
    el.innerHTML = `<b>Indexing library…</b><br>${fmt.n(st.done || 0)} / ${fmt.n(st.total || 0)}<div class="bar"><i style="width:${pct}%"></i></div>`;
  } else if (st.thumbs > 0) {
    el.innerHTML = `<b>${fmt.n(S.items.length)} items</b><br>Preparing thumbnails · ${fmt.n(st.thumbs)} left`;
  } else {
    el.innerHTML = `<b>${fmt.n(S.items.length)} items</b><br>${esc((st.roots || []).join(', ') || 'No folder')}<br><span style="color:#38c98f">● Synced via Google Drive</span>`;
  }
}

function librarySignature() {
  let s = S.items.length, f = 0, p = 0;
  for (const it of S.items) { s = (s * 31 + (it.mtime % 100000) + it.path.length) % 1e15; if (it.fav) f++; if (it.place) p++; }
  return `${S.items.length}|${s}|${f}|${p}`;
}

async function refresh(keepScroll = true) {
  await loadItems();
  const sig = librarySignature();
  const unchanged = sig === S.sig;
  S.sig = sig;
  if (unchanged && keepScroll) { renderStatus({}); return; } // nothing new: don't rebuild the grid (no flicker)
  if ($('#viewer').classList.contains('hidden') && $('#editor').classList.contains('hidden') && S.view !== 'map' && S.view !== 'search') render(keepScroll);
  else if (S.view === 'search' && $('#viewer').classList.contains('hidden')) render(keepScroll);
  renderStatus({});
}

async function init() {
  applyTheme(S.theme);
  buildNav();
  $('#zoom').value = S.cols;
  $('#zoom').oninput = (e) => setCols(+e.target.value);
  renderStatus(await window.pika.status());
  await loadItems();
  S.sig = librarySignature();
  go('photos');
  window.pika.onStatus(renderStatus);
  let t;
  window.pika.onChanged(() => { clearTimeout(t); t = setTimeout(() => refresh(true), 800); });
}

// ---------------------------------------------------------------- PIN lock
let started = false;
let lockOpen = false;

/** mode: 'unlock' | 'create' | 'change' */
function showLock(mode) {
  if (lockOpen) return;
  lockOpen = true;
  const el = $('#lock');
  let pin = '', first = null, busy = false, timer = null;
  const titles = { unlock: 'Enter your PIN', create: 'Create a 4-digit PIN', change: 'Choose a new PIN' };
  const keys = ['1', '2', '3', '4', '5', '6', '7', '8', '9', mode === 'change' ? 'cancel' : '', '0', 'del'];
  el.innerHTML = `<div class="lock-card">
    <div class="lock-logo">${ico('lock')}</div>
    <h2 id="lockTitle"></h2><p id="lockSub">&nbsp;</p>
    <div class="dots" id="dots">${'<i></i>'.repeat(4)}</div>
    <div class="pad">${keys.map((k) => (k === '' ? '<span></span>'
      : `<button data-k="${k}" class="${k.length > 1 ? 'plain' : ''}">${k === 'del' ? '⌫' : k === 'cancel' ? 'Cancel' : k}</button>`)).join('')}</div>
  </div>`;
  el.classList.add('show');
  const title = (t) => ($('#lockTitle').textContent = t);
  const sub = (t, err) => { const s = $('#lockSub'); s.textContent = t || ' '; s.classList.toggle('err', !!err); };
  const dots = () => $('#dots').querySelectorAll('i').forEach((d, i) => d.classList.toggle('on', i < pin.length));
  title(titles[mode]);
  sub(mode === 'unlock' ? '' : 'You will need it every time you open Pika');

  const fail = (msg) => {
    sub(msg, true);
    const d = $('#dots');
    d.classList.add('err', 'shake');
    setTimeout(() => { d.classList.remove('err', 'shake'); pin = ''; dots(); busy = false; }, 420);
  };
  const countdown = (s) => {
    clearInterval(timer); busy = true; pin = ''; dots();
    const tick = () => {
      if (s <= 0) { clearInterval(timer); busy = false; sub(''); return; }
      sub(`Too many tries — wait ${s--} s`, true);
    };
    tick(); timer = setInterval(tick, 1000);
  };
  const close = () => {
    clearInterval(timer);
    document.removeEventListener('keydown', onKey, true);
    lockOpen = false;
    el.classList.remove('show');
    setTimeout(() => { if (!lockOpen) el.innerHTML = ''; }, 200);
    if (!started) { started = true; init(); }
  };
  const submit = async () => {
    busy = true;
    if (mode === 'unlock') {
      const r = await window.pika.checkPin(pin);
      if (r.ok) return close();
      if (r.wait) return countdown(r.wait);
      return fail(`Wrong PIN · ${r.left} ${r.left === 1 ? 'try' : 'tries'} left`);
    }
    if (first === null) { first = pin; pin = ''; dots(); busy = false; title('Type it again to confirm'); sub(''); return; }
    if (first !== pin) { first = null; title(titles[mode]); return fail('PINs did not match — start again'); }
    await window.pika.setPin(pin);
    if (mode === 'change') toast('PIN changed');
    close();
  };
  const press = (k) => {
    if (k === 'cancel') return close();
    if (k === 'del') { if (!busy) { pin = pin.slice(0, -1); dots(); } return; }
    if (busy || pin.length >= 4) return;
    pin += k; dots();
    if (pin.length === 4) submit();
  };
  const onKey = (e) => {
    if (/^[0-9]$/.test(e.key)) press(e.key);
    else if (e.key === 'Backspace') press('del');
    else if (e.key === 'Escape' && mode === 'change') press('cancel');
    else return;
    e.preventDefault(); e.stopPropagation();
  };
  document.addEventListener('keydown', onKey, true);
  el.querySelectorAll('[data-k]').forEach((b) => (b.onclick = () => press(b.dataset.k)));
  if (mode === 'unlock') window.pika.lockInfo().then((i) => { if (i.wait) countdown(i.wait); });
}

async function boot() {
  applyTheme(S.theme);
  const info = await window.pika.lockInfo();
  if (info.unlocked) { started = true; init(); return; }
  showLock(info.hasPin ? 'unlock' : 'create');
}
window.pika.onLocked(() => showLock('unlock'));

boot();
