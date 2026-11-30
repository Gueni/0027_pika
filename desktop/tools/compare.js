const fs=require('fs'),path=require('path');
const lib=JSON.parse(fs.readFileSync(process.env.APPDATA+'/Pika/library/library.json','utf8'));
console.log('roots',lib.roots,'items',lib.items.length);
const items=lib.items.filter(i=>i.path.startsWith('D:\PHOTOS'));
console.log('in PHOTOS',items.length);
// monotonic check for numbered files with real exif dates per folder
const by={};for(const it of items){const m=it.name.match(/^(\d{4})\.(jpe?g|png|mp4)$/i);if(!m)continue;(by[it.album]=by[it.album]||[]).push({n:+m[1],d:it.date,mt:it.mtime});}
for(const [a,l] of Object.entries(by)){l.sort((x,y)=>x.n-y.n);const dated=l.filter(x=>Math.abs(x.d-x.mt)>864e5);let inv=0;for(let i=1;i<dated.length;i++)if(dated[i].d<dated[i-1].d-864e5)inv++;console.log(a,'numbered',l.length,'with real date',dated.length,'out-of-order',inv);}
// how many items' date == mtime (fallback used)
const fallback=items.filter(i=>Math.abs(i.date-i.mtime)<2000);
console.log('date==file mtime (fallback):',fallback.length);
const ex=fallback.slice(0,5).map(i=>i.name+' '+new Date(i.date).toISOString());console.log(ex);
