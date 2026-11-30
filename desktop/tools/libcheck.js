const fs=require('fs');const lib=JSON.parse(fs.readFileSync(process.env.APPDATA+'/Pika/library/library.json','utf8'));
const B=String.fromCharCode(92);const pre={};for(const i of lib.items){const k=i.path.split(B).slice(0,3).join(B);pre[k]=(pre[k]||0)+1;}console.log(pre);
const root=lib.roots[0];const items=lib.items.filter(i=>i.path.startsWith(root));
const fb=items.filter(i=>Math.abs(i.date-i.mtime)<2000);console.log('items',items.length,'using file-time fallback',fb.length);
const byExt={};for(const i of fb){const e=i.name.split('.').pop().toLowerCase();byExt[e]=(byExt[e]||0)+1;}console.log(byExt);
console.log(fb.slice(0,6).map(i=>i.name+' -> '+new Date(i.date).toLocaleString()));
