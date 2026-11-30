// Fixes D:\PHOTOS: writes the real "date taken" into files, converts HEIC -> JPEG and MOV -> MP4.
// Every changed/replaced original is moved to BACKUP first. Usage: node tools/fix-library.js [--apply]
const fs = require('fs');
const fsp = fs.promises;
const path = require('path');
const { execFile } = require('child_process');
const exifr = require('exifr');
const sharp = require('sharp');
const piexif = require('piexifjs');
const decodeHeic = require('heic-decode');
const FFMPEG = require('ffmpeg-static');
const FFPROBE = require('ffprobe-static').path;

const ROOT = process.env.FIX_ROOT || 'D:/PHOTOS';
const BACKUP = process.env.FIX_BACKUP || 'D:/PHOTOS_originals';
const APPLY = process.argv.includes('--apply');
const LOG = path.join(BACKUP, 'fix-log.txt');

const run = (bin, args) => new Promise((res, rej) => execFile(bin, args, { maxBuffer: 64 << 20, windowsHide: true }, (e, out, err) => (e ? rej(new Error(err || e.message)) : res(out))));
const pad = (n) => String(n).padStart(2, '0');
const exifStr = (d) => `${d.getFullYear()}:${pad(d.getMonth() + 1)}:${pad(d.getDate())} ${pad(d.getHours())}:${pad(d.getMinutes())}:${pad(d.getSeconds())}`;
const RAW_DATE = /(19[89]\d|20[0-3]\d):([01]\d):([0-3]\d) ([0-2]\d):([0-5]\d):([0-5]\d)/;

function log(line) {
  console.log(line);
  if (APPLY) fs.appendFileSync(LOG, line + '\n');
}

function dateFromName(name) {
  let m = name.match(/(19|20)(\d{2})(\d{2})(\d{2})[_\-T ]?(\d{2})(\d{2})(\d{2})/);
  if (m) { const d = new Date(+(m[1] + m[2]), +m[3] - 1, +m[4], +m[5], +m[6], +m[7]); if (!isNaN(d) && +m[3] <= 12 && +m[4] <= 31) return d; }
  m = name.match(/(19|20)(\d{2})(\d{2})(\d{2})/);
  if (m && +m[3] >= 1 && +m[3] <= 12 && +m[4] >= 1 && +m[4] <= 31) return new Date(+(m[1] + m[2]), +m[3] - 1, +m[4], 12, 0, 0);
  return null;
}

async function videoInfo(f) {
  try {
    const j = JSON.parse(await run(FFPROBE, ['-v', 'quiet', '-print_format', 'json', '-show_format', '-show_streams', f]));
    const tags = Object.fromEntries(Object.entries(j.format?.tags || {}).map(([k, v]) => [k.toLowerCase(), v]));
    const v = (j.streams || []).find((s) => s.codec_type === 'video');
    let date = null;
    for (const k of ['com.apple.quicktime.creationdate', 'creation_time']) {
      const t = Date.parse(tags[k] || '');
      if (!isNaN(t) && new Date(t).getFullYear() > 1990) { date = new Date(t); break; }
    }
    const loc = tags['com.apple.quicktime.location.iso6709'] || tags['location'] || null;
    return { date, loc, codec: v?.codec_name, duration: parseFloat(j.format?.duration || '0') };
  } catch (_) {
    return { date: null };
  }
}

/** Best real "date taken" for a file + where it came from. */
async function trueDate(f, kind) {
  if (kind === 'video') {
    const vi = await videoInfo(f);
    if (vi.date) return { date: vi.date, source: 'video', vi };
    const n = dateFromName(path.basename(f));
    return n ? { date: n, source: 'name', vi } : { date: null, source: null, vi };
  }
  try {
    const x = await exifr.parse(f, { tiff: true, exif: true, gps: false, xmp: true });
    const d = x && (x.DateTimeOriginal || x.CreateDate || x.DateCreated);
    if (d instanceof Date && !isNaN(d) && d.getFullYear() > 1990) return { date: d, source: 'exif' };
  } catch (_) {}
  if (kind !== 'png') {
    const head = (await fsp.readFile(f)).subarray(0, 262144).toString('latin1');
    const m = head.match(RAW_DATE);
    if (m) return { date: new Date(+m[1], +m[2] - 1, +m[3], +m[4], +m[5], +m[6]), source: 'raw-exif' };
  }
  const n = dateFromName(path.basename(f));
  return n ? { date: n, source: 'name' } : { date: null, source: null };
}

async function backup(f) {
  const rel = path.relative(ROOT, f);
  let target = path.join(BACKUP, rel);
  await fsp.mkdir(path.dirname(target), { recursive: true });
  for (let i = 1; fs.existsSync(target); i++) target = path.join(BACKUP, path.dirname(rel), `${path.parse(rel).name} (${i})${path.extname(rel)}`);
  await fsp.copyFile(f, target);
  const st = await fsp.stat(f);
  await fsp.utimes(target, st.atime, st.mtime);
  return target;
}

/** Google Drive may hold a file open while uploading it: retry deletes/renames for up to ~30 s. */
async function retry(fn) {
  for (let i = 0; ; i++) {
    try { return await fn(); } catch (e) {
      if (i >= 15 || !['EBUSY', 'EPERM', 'EACCES'].includes(e.code)) throw e;
      await new Promise((r) => setTimeout(r, 2000));
    }
  }
}

function freeName(dir, base, ext) {
  let p = path.join(dir, base + ext);
  if (!fs.existsSync(p)) return p;
  for (let i = 1; ; i++) { p = path.join(dir, `${base} (${i})${ext}`); if (!fs.existsSync(p)) return p; }
}

// ---------- writers ----------

function setJpegDate(buf, date) {
  const data = buf.toString('binary');
  const s = exifStr(date);
  let obj;
  try { obj = piexif.load(data); } catch (_) { obj = { '0th': {}, Exif: {}, GPS: {}, '1st': {}, thumbnail: null }; }
  obj.Exif[piexif.ExifIFD.DateTimeOriginal] = s;
  obj.Exif[piexif.ExifIFD.DateTimeDigitized] = s;
  obj['0th'][piexif.ImageIFD.DateTime] = s;
  let bytes;
  try { bytes = piexif.dump(obj); } catch (_) {
    obj['1st'] = {}; obj.thumbnail = null;
    try { bytes = piexif.dump(obj); } catch (__) {
      bytes = piexif.dump({ '0th': { [piexif.ImageIFD.DateTime]: s }, Exif: { [piexif.ExifIFD.DateTimeOriginal]: s, [piexif.ExifIFD.DateTimeDigitized]: s } });
    }
  }
  return Buffer.from(piexif.insert(bytes, data), 'binary');
}

/** Pulls the raw EXIF (TIFF) block out of a HEIC so it can be carried into the JPEG. */
function heicExif(buf) {
  for (const sig of ['Exif\0\0MM\0*', 'Exif\0\0II*\0']) {
    const i = buf.indexOf(Buffer.from(sig, 'binary'));
    if (i >= 0) {
      try { return piexif.load(buf.subarray(i, i + 256 * 1024).toString('binary')); } catch (_) {}
    }
  }
  return null;
}

async function heicToJpeg(src, dst, date) {
  const buf = await fsp.readFile(src);
  const { width, height, data } = await decodeHeic({ buffer: buf });
  const jpeg = await sharp(Buffer.from(data.buffer, data.byteOffset, data.byteLength), { raw: { width, height, channels: 4 } })
    .removeAlpha().jpeg({ quality: 93, chromaSubsampling: '4:4:4', mozjpeg: true }).toBuffer();
  let obj = heicExif(buf) || { '0th': {}, Exif: {}, GPS: {}, '1st': {}, thumbnail: null };
  obj['0th'][piexif.ImageIFD.Orientation] = 1;  // pixels are already upright
  obj['1st'] = {}; obj.thumbnail = null;
  obj.Exif[piexif.ExifIFD.PixelXDimension] = width;
  obj.Exif[piexif.ExifIFD.PixelYDimension] = height;
  if (date) {
    const s = exifStr(date);
    obj.Exif[piexif.ExifIFD.DateTimeOriginal] = obj.Exif[piexif.ExifIFD.DateTimeOriginal] || s;
    obj.Exif[piexif.ExifIFD.DateTimeDigitized] = obj.Exif[piexif.ExifIFD.DateTimeDigitized] || s;
  }
  delete obj.Exif[piexif.ExifIFD.MakerNote]; // Apple maker notes are huge and HEIC-specific
  let out;
  try { out = Buffer.from(piexif.insert(piexif.dump(obj), jpeg.toString('binary')), 'binary'); } catch (_) { out = jpeg; }
  await fsp.writeFile(dst, out);
}

async function remuxToMp4(src, dst, date, vi) {
  const args = ['-y', '-loglevel', 'error', '-i', src, '-map', '0:v:0', '-map', '0:a?', '-c', 'copy', '-map_metadata', '0',
    '-movflags', '+faststart+use_metadata_tags'];
  if (vi?.codec === 'hevc') args.push('-tag:v', 'hvc1');
  if (date) args.push('-metadata', `creation_time=${date.toISOString()}`);
  if (vi?.loc) args.push('-metadata', `location=${vi.loc}`, '-metadata', `com.apple.quicktime.location.ISO6709=${vi.loc}`);
  args.push(dst);
  await run(FFMPEG, args);
  const check = await videoInfo(dst);
  if (vi?.duration && Math.abs(check.duration - vi.duration) > 1) throw new Error(`duration mismatch ${check.duration} vs ${vi.duration}`);
}

async function setPngDate(src, dst, date) {
  const s = exifStr(date);
  await sharp(src).withExif({ IFD0: { DateTime: s }, IFD2: { DateTimeOriginal: s, DateTimeDigitized: s } }).png().toFile(dst);
}

// ---------- main ----------

(async () => {
  if (APPLY) { await fsp.mkdir(BACKUP, { recursive: true }); log(`=== fix-library ${new Date().toISOString()} ===`); }
  const files = [];
  (function walk(d) { for (const e of fs.readdirSync(d, { withFileTypes: true })) { const p = path.join(d, e.name); if (e.isDirectory()) walk(p); else files.push(p); } })(ROOT);

  // Pass 1: classify + find real dates.
  const recs = [];
  let i = 0;
  for (const f of files) {
    i++;
    const ext = path.extname(f).toLowerCase();
    const st = fs.statSync(f);
    if (st.size === 0) { recs.push({ f, action: 'junk' }); continue; }
    const kind = ext === '.heic' || ext === '.heif' ? 'heic' : ['.jpg', '.jpeg'].includes(ext) ? 'jpeg' : ext === '.png' ? 'png'
      : ['.mov', '.mp4', '.m4v', '.3gp'].includes(ext) ? 'video' : null;
    if (!kind) continue; // gif, desktop.ini, ...
    const td = await trueDate(f, kind);
    recs.push({ f, ext, kind, ...td });
    if (i % 250 === 0) process.stdout.write(`  scanned ${i}/${files.length}\r`);
  }

  // Pass 2: estimate dates for undated numbered files from the nearest dated file in the same series.
  const byDir = {};
  for (const r of recs) {
    const m = path.basename(r.f).match(/^(\d{3,5})(?: \(\d+\))?\.\w+$/);
    if (m && r.kind) (byDir[path.dirname(r.f)] ||= []).push({ r, n: +m[1] });
  }
  for (const list of Object.values(byDir)) {
    list.sort((a, b) => a.n - b.n);
    for (let k = 0; k < list.length; k++) {
      if (list[k].r.date) continue;
      let best = null;
      for (let d = 1; d < list.length && !best; d++) {
        const prev = list[k - d]?.r; const next = list[k + d]?.r;
        if (prev?.date && prev.source !== 'estimate') best = prev; else if (next?.date && next.source !== 'estimate') best = next;
      }
      if (best) { list[k].r.date = best.date; list[k].r.source = 'estimate'; }
    }
  }

  // Decide actions.
  for (const r of recs) {
    if (r.action) continue;
    if (r.kind === 'heic') r.action = 'heic→jpg';
    else if (r.f.toLowerCase().endsWith('.mov')) r.action = 'mov→mp4';
    else if (!r.date) r.action = 'no-date';
    else if (r.source === 'exif' || r.source === 'video') r.action = 'ok';
    else r.action = r.kind === 'video' ? 'set-video-date' : r.kind === 'png' ? 'set-png-date' : 'set-jpeg-date';
  }
  const count = {};
  for (const r of recs) count[`${r.action}${r.source && !['ok'].includes(r.action) ? ' (' + r.source + ')' : ''}`] = (count[`${r.action}${r.source && !['ok'].includes(r.action) ? ' (' + r.source + ')' : ''}`] || 0) + 1;
  console.log('\nPlan:', count);

  if (!APPLY) {
    for (const a of ['set-jpeg-date', 'set-png-date', 'set-video-date', 'heic→jpg', 'mov→mp4', 'junk', 'no-date']) {
      const ex = recs.filter((r) => r.action === a).slice(0, 3);
      for (const r of ex) console.log(`  ${a.padEnd(15)} ${path.relative(ROOT, r.f)}  ->  ${r.date ? r.date.toLocaleString() : '-'} [${r.source || ''}]`);
    }
    console.log('\nDry run only. Re-run with --apply to change files.');
    return;
  }

  // Apply.
  let done = 0, failed = 0;
  const todo = recs.filter((r) => !['ok', 'no-date'].includes(r.action));
  for (const r of todo) {
    done++;
    const rel = path.relative(ROOT, r.f);
    try {
      const saved = await backup(r.f);
      const dir = path.dirname(r.f);
      const base = path.parse(r.f).name;
      let out = r.f;
      if (r.action === 'junk') {
        await retry(() => fsp.unlink(r.f)); out = null;
      } else if (r.action === 'heic→jpg') {
        out = freeName(dir, base, '.jpg');
        await heicToJpeg(r.f, out, r.date);
        try { await retry(() => fsp.unlink(r.f)); } catch (e) { await fsp.rm(out, { force: true }); throw e; }
      } else if (r.action === 'mov→mp4') {
        out = freeName(dir, base, '.mp4');
        await remuxToMp4(r.f, out, r.date, r.vi);
        try { await retry(() => fsp.unlink(r.f)); } catch (e) { await fsp.rm(out, { force: true }); throw e; }
      } else if (r.action === 'set-jpeg-date') {
        { const buf = setJpegDate(await fsp.readFile(r.f), r.date); await retry(() => fsp.writeFile(r.f, buf)); }
      } else if (r.action === 'set-png-date') {
        const tmp = r.f + '.pika.tmp.png';
        await setPngDate(r.f, tmp, r.date);
        await retry(() => fsp.rename(tmp, r.f));
      } else if (r.action === 'set-video-date') {
        const tmp = path.join(dir, base + '.pika.tmp.mp4');
        await remuxToMp4(r.f, tmp, r.date, r.vi);
        await retry(() => fsp.rm(r.f));
        await retry(() => fsp.rename(tmp, r.f));
      }
      if (out && r.date) await fsp.utimes(out, r.date, r.date);
      log(`[${done}/${todo.length}] ${r.action} ${rel} -> ${out ? path.relative(ROOT, out) : '(removed)'} date=${r.date ? exifStr(r.date) : '-'} (${r.source || ''}) backup=${path.relative(BACKUP, saved)}`);
    } catch (e) {
      failed++;
      log(`[${done}/${todo.length}] FAILED ${r.action} ${rel}: ${e.message}`);
    }
  }
  log(`=== done: ${todo.length - failed} changed, ${failed} failed ===`);
})();
