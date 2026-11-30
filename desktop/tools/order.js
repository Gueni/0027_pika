const fs=require('fs'),path=require('path'),exifr=require('exifr');
const root='D:/PHOTOS';
(async()=>{
 for(const album of fs.readdirSync(root)){const dir=path.join(root,album);if(!fs.statSync(dir).isDirectory())continue;
  const l=[];for(const f of fs.readdirSync(dir)){const m=f.match(/^(\d{4})\.(jpe?g|png|mp4)$/i);if(!m)continue;
   let d=null;try{const x=await exifr.parse(path.join(dir,f),{tiff:true,exif:true});d=x&&(x.DateTimeOriginal||x.CreateDate);}catch(e){}
   if(!d){const h=fs.readFileSync(path.join(dir,f)).subarray(0,262144).toString('latin1').match(/(19[89]\d|20[0-3]\d):[01]\d:[0-3]\d [0-2]\d:[0-5]\d:[0-5]\d/);if(h)d=new Date(h[0].replace(/^(\d+):(\d+):(\d+)/,'$1-$2-$3'));}
   l.push({n:+m[1],d:d?+d:null});}
  l.sort((a,b)=>a.n-b.n);const dated=l.filter(x=>x.d);let inv=0,maxGapDays=0;
  for(let i=1;i<dated.length;i++){if(dated[i].d<dated[i-1].d-864e5)inv++;}
  // gap between dated neighbours around undated runs
  const gaps=[];for(let i=0;i<l.length;i++){if(l[i].d)continue;let a=i-1;while(a>=0&&!l[a].d)a--;let b=i+1;while(b<l.length&&!l[b].d)b++;if(a>=0&&b<l.length)gaps.push(Math.round(Math.abs(l[b].d-l[a].d)/864e5));}
  gaps.sort((x,y)=>x-y);
  console.log(album.padEnd(8),'numbered',l.length,'dated',dated.length,'out-of-order',inv,'undated',l.length-dated.length,'median gap days',gaps[gaps.length>>1]??'-','90% gap',gaps[Math.floor(gaps.length*.9)]??'-');
 }
})();
