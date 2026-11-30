const fs=require('fs'),path=require('path'),exifr=require('exifr'),sharp=require('sharp');const {execFileSync}=require('child_process');
const FFPROBE=require('ffprobe-static').path;
(async()=>{const root=process.argv[2];
 for(const d of fs.readdirSync(root)){for(const f of fs.readdirSync(path.join(root,d))){const p=path.join(root,d,f);const st=fs.statSync(p);
  if(/\.(jpe?g|png)$/i.test(f)){const x=await exifr.parse(p,{gps:true}).catch(()=>null);let m={};try{m=await sharp(p).metadata();await sharp(p).stats();}catch(e){m={err:e.message}}
   console.log(f,'| taken',x?.DateTimeOriginal?.toLocaleString?.()||x?.DateTimeOriginal,'| gps',x?.latitude?.toFixed(4),x?.longitude?.toFixed(4),'|',x?.Model||'','|',m.width+'x'+m.height,'orient',m.orientation,'|',(st.size/1e6).toFixed(1)+'MB | mtime',st.mtime.toLocaleString());}
  else {const t=JSON.parse(execFileSync(FFPROBE,['-v','quiet','-print_format','json','-show_format','-show_streams',p]));const tg=t.format.tags||{};
   console.log(f,'| created',tg.creation_time,'| loc',tg.location||tg['com.apple.quicktime.location.ISO6709'],'| codec',t.streams.map(s=>s.codec_name+(s.codec_tag_string?'/'+s.codec_tag_string:'')).join(','),'| dur',(+t.format.duration).toFixed(1),'| mtime',st.mtime.toLocaleString());}
 }}})();
