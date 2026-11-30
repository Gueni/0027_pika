const fs=require('fs'),path=require('path'),exifr=require('exifr');
const root='D:/PHOTOS';const out=[];
(function walk(d){for(const e of fs.readdirSync(d,{withFileTypes:true})){const p=path.join(d,e.name);if(e.isDirectory())walk(p);else out.push(p);}})(root);
(async()=>{
 const byFolder={};const samples=[];
 for(const f of out){const ext=path.extname(f).toLowerCase(); if(!['.jpg','.png','.jpeg'].includes(ext))continue;
  let x=null;try{x=await exifr.parse(f,true);}catch(e){}
  const d=x&&(x.DateTimeOriginal||x.CreateDate||x.DateCreated||x.ModifyDate||x.DateTime);
  if(d|| /(19|20)\d{6}/.test(path.basename(f)))continue;
  const st=fs.statSync(f);const k=path.basename(path.dirname(f));byFolder[k]=(byFolder[k]||0)+1;
  if(samples.length<25) samples.push([path.relative(root,f), st.size, st.mtime.toISOString().slice(0,10), x?Object.keys(x).slice(0,8).join(','):'no-exif']);
 }
 console.log(byFolder);console.log(samples.map(s=>s.join(' | ')).join('\n'));
 // garbled names
 for(const f of fs.readdirSync(root+'/Tree')){ if(/^[\x20-\x7e]+$/.test(f))continue; const b=fs.readFileSync(path.join(root,'Tree',f)).subarray(0,12); console.log('ODD',JSON.stringify(f),fs.statSync(path.join(root,'Tree',f)).size,b.toString('hex')); }
})();
