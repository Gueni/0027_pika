// Media helpers: metadata (EXIF / video tags), thumbnails and previews (incl. HEIC + video).
const fs = require('fs');
const fsp = fs.promises;
const path = require('path');
const crypto = require('crypto');
const { execFile } = require('child_process');
const exifr = require('exifr');
const sharp = require('sharp');
const decodeHeic = require('heic-decode');

const unpacked = (p) => p.replace('app.asar', 'app.asar.unpacked');
const FFMPEG = unpacked(require('ffmpeg-static'));
const FFPROBE = unpacked(require('ffprobe-static').path);

sharp.cache(false);
sharp.concurrency(2);

const IMAGE_EXT = new Set(['.jpg', '.jpeg', '.png', '.heic', '.heif', '.webp', '.gif', '.bmp']);
const VIDEO_EXT = new Set(['.mp4', '.mov', '.m4v', '.3gp', '.mkv', '.webm', '.avi']);

function kindOf(file) {
  const ext = path.extname(file).toLowerCase();
  if (IMAGE_EXT.has(ext)) return ext === '.heic' || ext === '.heif' ? 'heic' : 'image';
  if (VIDEO_EXT.has(ext)) return 'video';
  return null;
}

function hashFor(file, stat) {
  return crypto.createHash('sha1').update(`${file}|${stat.size}|${Math.round(stat.mtimeMs)}`).digest('hex');
}

function run(bin, args, timeout = 60000) {
  return new Promise((resolve, reject) => {
    execFile(bin, args, { timeout, maxBuffer: 32 * 1024 * 1024, windowsHide: true }, (err, stdout, stderr) => {
      if (err) reject(Object.assign(err, { stderr }));
      else resolve(stdout);
    });
  });
}

// --- dates from file names: 20261128_195613.jpg, IMG-20261128-WA0039.jpg, VID_20170529_152053.mp4 ...
function dateFromName(name) {
  let m = name.match(/(19|20)(\d{2})(\d{2})(\d{2})[_\-T ]?(\d{2})(\d{2})(\d{2})/);
  if (m) {
    const d = new Date(+(m[1] + m[2]), +m[3] - 1, +m[4], +m[5], +m[6], +m[7]);
    if (!isNaN(d)) return d.getTime();
  }
  m = name.match(/(19|20)(\d{2})(\d{2})(\d{2})/);
  if (m) {
    const d = new Date(+(m[1] + m[2]), +m[3] - 1, +m[4], 12, 0, 0);
    if (!isNaN(d) && +m[3] >= 1 && +m[3] <= 12) return d.getTime();
  }
  return null;
}

function parseIso6709(s) {
  if (!s) return null;
  const m = String(s).match(/([+-]\d{1,2}\.\d+)([+-]\d{1,3}\.\d+)/);
  if (!m) return null;
  const lat = parseFloat(m[1]);
  const lng = parseFloat(m[2]);
  if (!isFinite(lat) || !isFinite(lng) || (lat === 0 && lng === 0)) return null;
  return { lat, lng };
}

async function imageMeta(file, kind) {
  const out = {};
  try {
    const d = await exifr.parse(file, {
      tiff: true, exif: true, gps: true, ifd1: false, xmp: false, icc: false, iptc: false, jfif: false,
      reviveValues: true,
    });
    if (d) {
      const date = d.DateTimeOriginal || d.CreateDate || d.ModifyDate;
      if (date instanceof Date && !isNaN(date)) out.date = date.getTime();
      if (typeof d.latitude === 'number' && typeof d.longitude === 'number' && !(d.latitude === 0 && d.longitude === 0)) {
        out.lat = d.latitude;
        out.lng = d.longitude;
      }
      if (typeof d.GPSAltitude === 'number') out.alt = d.GPSAltitude;
      out.make = d.Make?.trim() || undefined;
      out.model = d.Model?.trim() || undefined;
      out.lens = d.LensModel?.trim() || undefined;
      out.fNumber = d.FNumber;
      out.exposure = d.ExposureTime;
      out.iso = d.ISO || d.ISOSpeedRatings;
      out.focal = d.FocalLength;
      out.focal35 = d.FocalLengthIn35mmFormat;
      out.flash = typeof d.Flash === 'string' ? /fired/i.test(d.Flash) && !/did not/i.test(d.Flash) : undefined;
      out.software = d.Software;
      out.offset = d.OffsetTimeOriginal || d.OffsetTime;
      out.width = d.ExifImageWidth || d.ImageWidth;
      out.height = d.ExifImageHeight || d.ImageHeight;
      out.orientation = d.Orientation;
    }
  } catch (_) { /* no exif */ }
  if (!out.date && /\.jpe?g$/i.test(file)) {
    // Damaged EXIF that the parser rejects often still contains the date as text.
    try {
      const fd = await fsp.open(file, 'r');
      const buf = Buffer.alloc(262144);
      const { bytesRead } = await fd.read(buf, 0, buf.length, 0);
      await fd.close();
      const m = buf.subarray(0, bytesRead).toString('latin1').match(/(19[89]\d|20[0-3]\d):([01]\d):([0-3]\d) ([0-2]\d):([0-5]\d):([0-5]\d)/);
      if (m) out.date = new Date(+m[1], +m[2] - 1, +m[3], +m[4], +m[5], +m[6]).getTime();
    } catch (_) {}
  }
  if (!out.width && kind === 'image') {
    try {
      const md = await sharp(file).metadata();
      out.width = md.width; out.height = md.height;
    } catch (_) {}
  }
  if (out.width && out.height && /rotate 90|rotate 270|^[5-8]$/i.test(String(out.orientation || ''))) {
    [out.width, out.height] = [out.height, out.width];
  }
  delete out.orientation;
  return out;
}

async function videoMeta(file) {
  const out = {};
  try {
    const json = JSON.parse(await run(FFPROBE, ['-v', 'quiet', '-print_format', 'json', '-show_format', '-show_streams', file], 30000));
    const tags = Object.fromEntries(Object.entries(json.format?.tags || {}).map(([k, v]) => [k.toLowerCase(), v]));
    const v = (json.streams || []).find((s) => s.codec_type === 'video') || {};
    out.duration = Math.round(parseFloat(json.format?.duration || '0') * 1000) || undefined;
    out.width = v.width; out.height = v.height;
    let rot = parseInt(v.tags?.rotate || '0', 10);
    const sd = (v.side_data_list || []).find((s) => s.rotation !== undefined);
    if (sd) rot = Math.abs(parseInt(sd.rotation, 10));
    if (rot === 90 || rot === 270) [out.width, out.height] = [out.height, out.width];
    out.codec = v.codec_name;
    out.fps = v.avg_frame_rate && v.avg_frame_rate !== '0/0' ? eval(v.avg_frame_rate) : undefined; // "30000/1001"
    out.bitrate = parseInt(json.format?.bit_rate || '0', 10) || undefined;
    const loc = parseIso6709(tags['com.apple.quicktime.location.iso6709'] || tags['location'] || tags['location-eng']);
    if (loc) Object.assign(out, loc);
    const created = tags['com.apple.quicktime.creationdate'] || tags['creation_time'];
    if (created) {
      const t = Date.parse(created);
      if (!isNaN(t)) out.date = t;
    }
    out.make = tags['com.apple.quicktime.make'] || tags['make'] || undefined;
    out.model = tags['com.apple.quicktime.model'] || tags['model'] || undefined;
  } catch (_) {}
  return out;
}

/** Full metadata record for one file. */
async function readMeta(file, stat) {
  const kind = kindOf(file);
  const meta = kind === 'video' ? await videoMeta(file) : await imageMeta(file, kind);
  const name = path.basename(file);
  if (!meta.date) meta.date = dateFromName(name) || stat.mtimeMs;
  return {
    path: file,
    name,
    album: path.basename(path.dirname(file)),
    kind,
    size: stat.size,
    mtime: Math.round(stat.mtimeMs),
    ...meta,
  };
}

// ---------- thumbnails & previews ----------

async function heicToSharp(file) {
  const buffer = await fsp.readFile(file);
  const { width, height, data } = await decodeHeic({ buffer });
  return sharp(Buffer.from(data.buffer, data.byteOffset, data.byteLength), { raw: { width, height, channels: 4 } });
}

async function videoFrame(file, out, size) {
  const vf = size ? `scale=${size}:${size}:force_original_aspect_ratio=increase,crop=${size}:${size}` : 'scale=1920:-2';
  for (const ss of ['1', '0']) {
    try {
      await run(FFMPEG, ['-y', '-loglevel', 'error', '-ss', ss, '-i', file, '-frames:v', '1', '-vf', vf, '-q:v', '4', out], 60000);
      const st = await fsp.stat(out).catch(() => null);
      if (st && st.size > 0) return true;
    } catch (_) {}
  }
  return false;
}

/** Square JPEG thumbnail. */
async function makeThumb(file, kind, out, size = 360) {
  await fsp.mkdir(path.dirname(out), { recursive: true });
  if (kind === 'video') return videoFrame(file, out, size);
  const img = kind === 'heic' ? await heicToSharp(file) : sharp(file, { animated: false, failOn: 'none' }).rotate();
  await img.resize(size, size, { fit: 'cover' }).jpeg({ quality: 78, mozjpeg: true }).toFile(out);
  return true;
}

/** Large JPEG for formats the viewer can't show natively (HEIC). */
async function makePreview(file, kind, out, max = 2560) {
  await fsp.mkdir(path.dirname(out), { recursive: true });
  if (kind === 'video') return videoFrame(file, out, 0);
  const img = kind === 'heic' ? await heicToSharp(file) : sharp(file, { failOn: 'none' }).rotate();
  await img.resize(max, max, { fit: 'inside', withoutEnlargement: true }).jpeg({ quality: 88 }).toFile(out);
  return true;
}

module.exports = { kindOf, hashFor, readMeta, makeThumb, makePreview, parseIso6709, IMAGE_EXT, VIDEO_EXT };
