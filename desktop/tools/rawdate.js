const fs=require('fs'),path=require('path'),exifr=require('exifr'),sharp=require('sharp');
const root='D:/PHOTOS';const files=[];
(function walk(d){for(const e of fs.readdirSync(d,{withFileTypes:true})){const p=path.join(d,e.name);if(e.isDirectory())walk(p);else files.push(p);}})(root);
(async()=>{
 const res={rawDate:0,validNoDate:0,broken:0,tailGarbage:0};const ex={rawDate:[],validNoDate:[],broken:[]};
 for(const f of files){const ext=path.extname(f).toLowerCase(); if(!['.jpg','.png','.jpeg'].includes(ext))continue;
  let x=null;try{x=await exifr.parse(f,true);}catch(e){}
  if((x&&(x.DateTimeOriginal||x.CreateDate||x.DateTime))|| /(19|20)\d{6}/.test(path.basename(f)))continue;
  const buf=fs.readFileSync(f);const head=buf.subarray(0,262144).toString('latin1');
  const m=head.match(/(19[89]\d|20[0-3]\d):[01]\d:[0-3]\d [0-2]\d:[0-5]\d:[0-5]\d/);
  let ok=true;try{await sharp(buf).stats();}catch(e){ok=false;}
  // trailing zero padding?
  let z=0;for(let i=buf.length-1;i>=0&&buf[i]===0;i--)z++;
  if(z>1024)res.tailGarbage++;
  if(!ok){res.broken++;ex.broken.length<5&&ex.broken.push(path.relative(root,f)+' '+buf.length);}
  else if(m){res.rawDate++;ex.rawDate.length<8&&ex.rawDate.push(path.relative(root,f)+' '+m[0]);}
  else {res.validNoDate++;ex.validNoDate.length<8&&ex.validNoDate.push(path.relative(root,f));}
 }
 console.log(res);console.log(JSON.stringify(ex,null,1));
})();
