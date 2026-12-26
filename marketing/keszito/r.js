// node r.js <n> [t,t,...]  -> mp4, or stills when times are given
const {chromium}=require('playwright'),{spawn}=require('child_process'),fs=require('fs');const [n,ts]=[+process.argv[2],process.argv[3]];
(async()=>{const b=await chromium.launch({args:['--allow-file-access-from-files']});const p=await b.newPage();p.on('console',m=>console.log(n,m.text()));p.on('pageerror',e=>console.log(n,'ERR',e.message));await p.goto('file://'+__dirname+'/v.html');await p.evaluate(()=>Promise.all(['600 80px Fr','500 80px Fr','600 40px Nu','800 40px Nu','700 40px Nu'].map(f=>document.fonts.load(f,'őűA'))));
const get=async t=>Buffer.from(await p.evaluate(([n,t])=>frame(n,t),[n,t]),'base64');
if(ts){let i=0;for(const t of ts.split(','))fs.writeFileSync(`st/${n}-${String(i++).padStart(2,'0')}.jpg`,await get(+t))}
else{const {dur,sfx}=await p.evaluate(n=>({dur:V[n].dur,sfx:V[n].sfx}),n);fs.writeFileSync(`o/${n}.json`,JSON.stringify({dur,sfx}));const f=spawn('ffmpeg',['-y','-loglevel','error','-f','image2pipe','-framerate','30','-c:v','mjpeg','-i','-','-c:v','libx264','-preset','medium','-crf','19','-pix_fmt','yuv420p','-vf','scale=out_color_matrix=bt709:out_range=tv','-colorspace','bt709','-color_primaries','bt709','-color_trc','bt709','-threads','1',`o/${n}-silent.mp4`],{stdio:['pipe','inherit','inherit']});
for(let i=0;i<dur*30;i++){if(!f.stdin.write(await get(i/30)))await new Promise(r=>f.stdin.once('drain',r))}f.stdin.end();await new Promise(r=>f.on('close',r))}
await b.close()})()
