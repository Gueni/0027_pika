// Second pass for files whose name says .jpg but contain WebP/PNG data.
// WebP -> real JPEG (PNG if transparent); PNG-in-.jpg -> .png. Date written into the file and its mtime.
const fs = require('fs');
const fsp = fs.promises;
const path = require('path');
const sharp = require('sharp');
const exifr = require('exifr');
sharp.cache(false);

const ROOT = 'D:/PHOTOS';
const BACKUP = 'D:/PHOTOS_originals';
const B = String.fromCharCode(92);
const pad = (n) => String(n).padStart(2, '0');
const exifStr = (d) => `${d.getFullYear()}:${pad(d.getMonth() + 1)}:${pad(d.getDate())} ${pad(d.getHours())}:${pad(d.getMinutes())}:${pad(d.getSeconds())}`;

function dateFromName(name) {
  let m = name.match(/(19|20)(\d{2})(\d{2})(\d{2})[_\-T ]?(\d{2})(\d{2})(\d{2})/);
  if (m) return new Date(+(m[1] + m[2]), +m[3] - 1, +m[4], +m[5], +m[6], +m[7]);
  return null;
}

/** Date of the nearest numbered neighbour (same folder) that has a real EXIF date. */
async function neighbourDate(file) {
  const m = path.basename(file).match(/^(\d{3,5})/);
  if (!m) return null;
  const n = +m[1];
  const dir = path.dirname(file);
  for (let d = 1; d < 400; d++) {
    for (const k of [n - d, n + d]) {
      if (k < 0) continue;
      for (const ext of ['.jpg', '.JPG', '.jpeg', '.png']) {
        const p = path.join(dir, String(k).padStart(m[1].length, '0') + ext);
        if (!fs.existsSync(p)) continue;
        try {
          const x = await exifr.parse(p, { tiff: true, exif: true });
          if (x?.DateTimeOriginal instanceof Date) return x.DateTimeOriginal;
        } catch (_) {}
      }
    }
  }
  return null;
}

function freeName(dir, base, ext) {
  let p = path.join(dir, base + ext);
  if (!fs.existsSync(p)) return p;
  for (let i = 1; ; i++) { p = path.join(dir, `${base} (${i})${ext}`); if (!fs.existsSync(p)) return p; }
}

(async () => {
  const list = fs.readFileSync(path.join(__dirname, 'failed.txt'), 'utf8').trim().split('\n').map((l) => l.trim())
    .filter((rel) => fs.existsSync(path.join(ROOT, ...rel.split(B))));
  let ok = 0, failed = 0;
  for (const rel of list) {
    const f = path.join(ROOT, ...rel.split(B));
    try {
      if (!fs.existsSync(path.join(BACKUP, ...rel.split(B)))) await fsp.copyFile(f, path.join(BACKUP, ...rel.split(B)));
      const date = dateFromName(path.basename(f)) || (await neighbourDate(f));
      const input = await fsp.readFile(f);
      const meta = await sharp(input).metadata();
      // remove the stray copy a previous attempt left behind
      for (const e of ['.jpg', '.png']) { const stray = path.join(path.dirname(f), path.parse(f).name + ' (1)' + e); if (fs.existsSync(stray) && Date.now() - fs.statSync(stray).mtimeMs < 3 * 3600e3) await fsp.unlink(stray); }
      const base = path.parse(f).name;
      const toPng = meta.format === 'png' || meta.hasAlpha;
      const finalExt = toPng ? '.png' : '.jpg';
      const tmp = path.join(path.dirname(f), base + '.pika-tmp' + finalExt);
      const exif = date ? { IFD0: { DateTime: exifStr(date) }, IFD2: { DateTimeOriginal: exifStr(date), DateTimeDigitized: exifStr(date) } } : {};
      let img = sharp(input, { animated: false }).rotate();
      if (date) img = img.withExif(exif);
      if (toPng) await img.png().toFile(tmp); else await img.jpeg({ quality: 92, mozjpeg: true }).toFile(tmp);
      await fsp.unlink(f);
      const out = freeName(path.dirname(f), base, finalExt);
      await fsp.rename(tmp, out);
      if (date) await fsp.utimes(out, date, date);
      ok++;
      console.log(`ok ${rel} (${meta.format}) -> ${path.basename(out)} date=${date ? exifStr(date) : '-'}`);
    } catch (e) {
      failed++;
      console.log(`FAILED ${rel}: ${e.message}`);
    }
  }
  console.log(`done: ${ok} fixed, ${failed} failed`);
})();
