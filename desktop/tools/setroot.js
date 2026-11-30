const fs=require('fs');const f=process.env.APPDATA+'/Pika/library/library.json';
const lib=JSON.parse(fs.readFileSync(f,'utf8'));
const B=String.fromCharCode(92);const root='D:'+B+'PHOTOS';
lib.roots=[root];
// drop stale entries so the folder is re-read with the fixed files
lib.items=lib.items.filter(i=>i.path.startsWith(root));
fs.writeFileSync(f,JSON.stringify(lib));console.log('roots',lib.roots,'cached items kept',lib.items.length);
