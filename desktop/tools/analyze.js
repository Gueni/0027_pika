const fs=require('fs'),path=require('path'),exifr=require('exifr');const {execFileSync}=require('child_process');
const FFPROBE=require('ffprobe-static').path;
const root='D:/PHOTOS';const files=[];
(function walk(d){for(const e of fs.readdirSync(d,{withFileTypes:true})){const p=path.join(d,e.name);if(e.isDirectory())walk(p);else files.push(p);}})(root);
(async()=>{
 const stats={};const ex={};const add=(k,f)=>{stats[k]=(stats[k]||0)+1;(ex[k]=ex[k]||[]).length<4&&ex[k].push(path.relative(root,f))};
 for(const f of files){const ext=path.extname(f).toLowerCase();const st=fs.statSync(f);
  if(['.jpg','.jpeg','.png','.heic','.heif','.gif','.webp'].includes(ext)){
   let d=null;try{const x=await exifr.parse(f,{tiff:true,exif:true,gps:false,xmp:true});d=x&&(x.DateTimeOriginal||x.CreateDate||x.DateCreated);}catch(e){}
   if(d) add(ext+' exif-date',f); else if(/(19|20)\d{6}/.test(path.basename(f))) add(ext+' name-date-only',f); else add(ext+' NO-DATE',f);
  } else if(['.mp4','.mov','.3gp','.m4v'].includes(ext)){
   let tags={};try{tags=JSON.parse(execFileSync(FFPROBE,['-v','quiet','-print_format','json','-show_format',f])).format.tags||{};}catch(e){}
   const k=Object.keys(tags).map(s=>s.toLowerCase());
   const c=tags.creation_time||tags['com.apple.quicktime.creationdate'];
   if(c && !c.startsWith('1970')) add(ext+' video-date',f); else if(/(19|20)\d{6}/.test(path.basename(f))) add(ext+' name-date-only',f); else add(ext+' NO-DATE',f);
  } else add(ext+' other',f);
 }
 console.log('total',files.length);console.log(stats);console.log(JSON.stringify(ex,null,1));
})();
