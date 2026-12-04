/* Reproducible 57-second product demo, composed from actual Compose UI renders. */
const fs = require('node:fs');
const path = require('node:path');
const { spawn, spawnSync } = require('node:child_process');
const { once } = require('node:events');
const { createRequire } = require('node:module');
const dep = process.env.DRIVESAFE_VIDEO_NODE_MODULES
  ? createRequire(path.join(process.env.DRIVESAFE_VIDEO_NODE_MODULES, '../package.json')) : require;
const { createCanvas, loadImage, GlobalFonts } = dep('@napi-rs/canvas');
const ffmpeg = dep('ffmpeg-static');
const ffprobe = dep('ffprobe-static').path;
const root = path.resolve(__dirname, '../..');
const out = path.join(root, 'docs/demo');
const source = path.join(out, 'source');
const screens = path.join(source, 'screens');
fs.mkdirSync(source, { recursive: true });
GlobalFonts.registerFromPath(path.join(root, 'shared/src/commonMain/composeResources/font/inter.ttf'), 'Inter');
const W = 1920, H = 1080, FPS = 30, DURATION = 57;
const scenes = [
  { start: 0, end: 4, tag: 'FOR THE RIDE THAT DOESN’T GO TO PLAN', title: ['A solo ride.', 'A sudden crash.'], accent: 'Who knows?', body: 'Meet your connected safety companion.', chips: ['APP + ESP32 DEVICE'], image: '06-home', voice: 'A solo ride. An unexpected crash.' },
  { start: 4, end: 10, tag: '01 / CONNECT', title: ['Your ride.', 'Your safety device.'], accent: 'One connection.', body: 'Pair over Bluetooth. Choose your vehicle.', chips: ['BLUETOOTH LE', 'BIKE · MOTORBIKE · CAR'], image: '01-pair', voice: 'Meet DriveSafe. Pair your safety device over Bluetooth and choose your vehicle.' },
  { start: 10, end: 16, tag: '02 / CHOOSE YOUR PEOPLE', title: ['Keep your people', 'in the loop.'], accent: 'Up to five contacts.', body: 'Add family. Set priority. Save to the device.', chips: ['5 EMERGENCY CONTACTS', 'DEVICE SYNC'], image: '04-contacts', voice: 'Add up to five emergency contacts, prioritize family, and save them to the device.' },
  { start: 16, end: 22, tag: '03 / RIDE WITH VISIBILITY', title: ['Know your status.', 'At a glance.'], accent: 'Ready to ride.', body: 'Battery, signal, detection, GPS and live speed.', chips: ['LIVE DEVICE STATUS', 'FOREGROUND MONITORING'], image: 'home-speed-42', voice: 'Before you ride, check battery, signal, GPS, and live speed in one dashboard.' },
  { start: 22, end: 27, tag: '04 / REACH OUT', title: ['Need help', 'right now?'], accent: 'Hold SOS.', body: 'Hold for 3 seconds, confirm, then open the dialer.', chips: ['PRIMARY CONTACT', 'CALL CONFIRMATION'], image: '06-home', voice: 'Hold SOS, then confirm a call to your primary contact.' },
  { start: 27, end: 34, tag: '05 / ACCIDENT RESPONSE', title: ['An impact.', 'A clear alert.'], accent: 'Time to respond.', body: 'The device detects. The app shows the countdown.', chips: ['DEVICE-TRIGGERED ALERT', 'CUSTOM COUNTDOWN'], image: 'countdown-12', color: '#ff666c', voice: 'When the device detects an accident, the app shows an emergency countdown.' },
  { start: 34, end: 38, tag: '06 / FALSE ALARM', title: ['You’re okay.'], accent: 'Let it know.', body: 'Cancel the alarm. Wait for device confirmation.', chips: ['CONFIRMED CANCELLATION'], image: '09-cancelled', color: '#61e6ae', voice: 'False alarm? Cancel, and wait for confirmation.' },
  { start: 38, end: 46, tag: '07 / IF THE ALERT IS NOT CANCELLED', title: ['Help starts with', 'the right details.'], accent: 'Location. Impact.', body: 'The device sends emergency SMS with GPS coordinates.', chips: ['GPS LOCATION', 'IMPACT DETAILS', 'CONTACT PRIORITY'], image: '10-incident', color: '#ff8b84', voice: 'If the countdown expires, the device sends emergency SMS with GPS coordinates. Review impact and location in the app.' },
  { start: 46, end: 52, tag: '08 / STAY PREPARED', title: ['Check it.', 'Test it.'], accent: 'Keep it ready.', body: 'SIM credit, sensor calibration and controlled tests.', chips: ['SIM BALANCE', 'CALIBRATION', 'TEST SMS'], image: '08-tools-long', voice: 'Check SIM credit, recalibrate sensors, and run controlled emergency tests.' },
  { start: 52, end: 57, tag: 'DRIVESAFE / APP + CONNECTED DEVICE', title: ['Connected to', 'your ride.'], accent: 'Ready when it matters.', body: 'For daily commutes, solo trips and the people waiting.', chips: ['DriveSafe'], image: '06-home', voice: 'DriveSafe. Ready when it matters.' },
];
function command(exe, args, opts = {}) {
  const r = spawnSync(exe, args, { encoding: 'utf8', ...opts });
  if (r.status !== 0) throw new Error(`${exe}: ${r.stderr || r.error || r.stdout}`);
  return r.stdout;
}
function duration(file) { return +command(ffprobe, ['-v','error','-show_entries','format=duration','-of','csv=p=0',file]).trim(); }
function stamp(t, sep = ',') {
  const ms = Math.round(t * 1000);
  return `00:${String(Math.floor(ms / 60000)).padStart(2,'0')}:${String(Math.floor(ms / 1000) % 60).padStart(2,'0')}${sep}${String(ms % 1000).padStart(3,'0')}`;
}
const clamp = (v,a=0,b=1) => Math.min(b,Math.max(a,v));
const ease = t => 1 - (1-clamp(t)) ** 3;
const mix = (a,b,t) => a+(b-a)*t;
const canvas = createCanvas(W,H), ctx = canvas.getContext('2d');
function rr(x,y,w,h,r,fill,stroke) {
  ctx.beginPath(); ctx.roundRect(x,y,w,h,r);
  if(fill){ctx.fillStyle=fill;ctx.fill();}
  if(stroke){ctx.strokeStyle=stroke;ctx.lineWidth=1.5;ctx.stroke();}
}
function text(s,x,y,size=30,color='#fff',weight=500) {
  ctx.fillStyle=color;ctx.font=`${weight} ${size}px Inter`;ctx.fillText(s,x,y);
}
function shield(x,y,size,color='#62c8ff') {
  ctx.save();ctx.translate(x,y);ctx.scale(size/32,size/32);
  ctx.beginPath();ctx.moveTo(16,2);ctx.lineTo(28,7);ctx.lineTo(28,17);
  ctx.bezierCurveTo(28,25,21,29,16,32);ctx.bezierCurveTo(11,29,4,25,4,17);
  ctx.lineTo(4,7);ctx.closePath();ctx.strokeStyle=color;ctx.lineWidth=2.2;ctx.stroke();ctx.restore();
}
function pill(s,x,y,color='#65ceff') {
  ctx.font='600 17px Inter';const width=ctx.measureText(s).width+34;
  rr(x,y,width,40,20,'#132940','#30445a');text(s,x+17,y+26,17,color,600);return width;
}
const imageCache = {};
function phone(img,cx,cy,h,rot=0,scroll=0) {
  const w=h*390/844;
  ctx.save();ctx.translate(cx,cy);ctx.rotate(rot);
  ctx.shadowColor='#00000090';ctx.shadowBlur=45;ctx.shadowOffsetY=22;
  rr(-w/2-13,-h/2-13,w+26,h+26,44,'#142131');ctx.shadowColor='transparent';
  rr(-w/2-13,-h/2-13,w+26,h+26,44,null,'#587086');
  rr(-w/2-5,-h/2-5,w+10,h+10,36,'#050e19');
  rr(w/2+13,-h*.24,4,64,2,'#53667c');
  ctx.save();ctx.beginPath();ctx.roundRect(-w/2,-h/2,w,h,31);ctx.clip();
  const ratio=w/img.width, visible= h/ratio;
  const sy = clamp(scroll,0,Math.max(0,img.height-visible));
  ctx.drawImage(img,0,sy,img.width,Math.min(visible,img.height),-w/2,-h/2,w,h);
  ctx.restore();ctx.restore();
  return {x:cx-w/2,y:cy-h/2,w,h};
}
function tap(x,y,phase,color='#70ddff') {
  const p=clamp(phase);if(p<=0||p>=1)return;
  ctx.save();ctx.globalAlpha=Math.sin(p*Math.PI)*.9;
  ctx.beginPath();ctx.arc(x,y,12+p*35,0,Math.PI*2);ctx.strokeStyle=color;ctx.lineWidth=3;ctx.stroke();
  ctx.beginPath();ctx.arc(x,y,10,0,Math.PI*2);ctx.fillStyle=color;ctx.fill();ctx.restore();
}
function floating(label,value,x,y,t,color='#73d9ff') {
  ctx.save();ctx.globalAlpha=ease(t/.5);ctx.translate(0,14*(1-ease(t/.5)));
  rr(x,y,265,92,18,'#13263bef','#36516c');
  ctx.fillStyle=color;ctx.beginPath();ctx.arc(x+23,y+27,4,0,7);ctx.fill();
  text(label,x+38,y+33,16,'#9bb2c9',600);
  ctx.font='650 25px Inter';const fontSize=Math.min(25,25*225/ctx.measureText(value).width);
  text(value,x+20,y+69,fontSize,color,650);ctx.restore();
}
function background(t,color) {
  ctx.fillStyle='#071321';ctx.fillRect(0,0,W,H);
  const g=ctx.createRadialGradient(1450,420,0,1450,420,850);
  g.addColorStop(0,color==='red'?'#59212d80':'#104d8155');g.addColorStop(1,'#07132100');
  ctx.fillStyle=g;ctx.fillRect(0,0,W,H);
  ctx.strokeStyle='#24415c35';ctx.lineWidth=1;
  for(let x=40;x<W;x+=80){ctx.beginPath();ctx.moveTo(x,0);ctx.lineTo(x,H);ctx.stroke();}
  for(let y=20;y<H;y+=80){ctx.beginPath();ctx.moveTo(0,y);ctx.lineTo(W,y);ctx.stroke();}
  ctx.save();ctx.beginPath();ctx.moveTo(900,1080);ctx.bezierCurveTo(900,650,1850,900,1700,0);
  ctx.strokeStyle='#2f98da23';ctx.lineWidth=110;ctx.stroke();ctx.strokeStyle='#6fcaff38';ctx.lineWidth=2;
  ctx.setLineDash([14,23]);ctx.lineDashOffset=-t*35;ctx.stroke();ctx.restore();
}
function render(t) {
  const i=scenes.findIndex(s=>t>=s.start&&t<s.end);const s=scenes[Math.max(0,i)];
  const local=t-s.start, len=s.end-s.start, a=ease(local/.65), accent=s.color||'#6ed4ff';
  background(t,s.color?'red':'blue');
  shield(96,54,31);text('DriveSafe',142,83,34,'#fff',750);
  text('CONNECTED SAFETY, EVERY RIDE',96,126,14,'#829bb5',600);
  ctx.textAlign='right';text('PRODUCT DEMO',1818,66,16,'#b9cde0',600);
  ctx.textAlign='left';
  text('CURRENT APP UI · SIMULATED DEVICE DATA',96,157,12,'#7891aa',500);
  ctx.save();ctx.globalAlpha=a;ctx.translate(0,24*(1-a));
  text(s.tag,96,230,18,accent,650);
  let y=337;
  for(const line of s.title){text(line,92,y,76,'#f3f8ff',750);y+=87;}
  const accentSize=s.accent.length>24?56:65;
  text(s.accent,92,y+4,accentSize,accent,750);
  text(s.body,96,y+75,26,'#b5c8dc',450);
  let px=96;for(const chip of s.chips){px+=pill(chip,px,y+111,accent)+12;}
  ctx.restore();
  let key=s.image, sc=0;
  if(i===1&&local>2.0)key=local<4.3?'02-scan':'03-settings';
  if(i===2&&local>3.5)key='05-contacts-edit';
  if(i===3)key=`home-speed-${[18,27,34,42,45][Math.min(4,Math.floor(local))]}`;
  if(i===4&&local>3.1)key='07-sos-confirm';
  if(i===5)key=`countdown-${12-Math.floor(local)}`;
  if(i===7&&local>4)key='11-incident-status';
  if(i===8) sc=mix(350,1500,ease(local/len));
  const cx=1455+42*(1-a),cy=493+Math.sin(local*.8)*4;
  const box=phone(imageCache[key],cx,cy,812+(i===0?ease(local/len)*12:0),i===0?-.035:i===9?.028:0,sc);
  const sx=x=>box.x+x/390*box.w,sy=y=>box.y+y/844*box.h;
  if(i===1) {tap(sx(193),sy(620),(local-1.4)/.8);floating('BLUETOOTH LE',local<4.3?'Device discovered':'Device connected',1092,660,local-2.2);}
  if(i===2) {tap(sx(193),sy(496),(local-3)/.8);floating('YOUR EMERGENCY CIRCLE','3 / 5 contacts',1110,685,local-.8);}
  if(i===3)floating('LIVE TELEMETRY','GPS locked · 8 sats',1095,640,local-.8);
  if(i===4&&local<3.15) {
    ctx.beginPath();ctx.arc(sx(195),sy(610),75, -Math.PI/2,-Math.PI/2+Math.PI*2*clamp(local/3));
    ctx.strokeStyle='#72d9ff';ctx.lineWidth=6;ctx.stroke();
  }
  if(i===5){floating('ACCIDENT RESPONSE','Countdown active',1080,683,local-.7,'#ff9294');tap(sx(195),sy(582),(local-6.2)/.8);}
  if(i===6)floating('DEVICE RESPONSE','Cancellation confirmed',1068,682,local-.5,'#74edb7');
  if(i===7){floating('INCIDENT DATA','3.72g · GPS available',1070,710,local-.5,'#ffa69e');
    text('Alternate outcome · no cancellation',96,817,19,'#b7c9da',500);
    text('Device report shown; individual SMS receipt is unverified.',96,852,18,'#829bb5',450);
  }
  if(i===8)floating('PRE-RIDE CHECKS',local<3?'SIM credit & settings':'Calibration & tests',1080,690,local-.6);
  if(i===9){
    shield(936,268,58);text('ANDROID + iOS',96,807,18,'#afc6dc',600);
    text('Current interface · device outcomes simulated for this demo',96,845,17,'#829bb5',450);
  }
  // Chapter markers double as a persistent visual progress indicator.
  for(let j=0;j<scenes.length;j++){
    rr(96+j*69,887,54,4,2,j===i?accent:j<i?'#4c7295':'#24384c');
  }
  // High contrast, always-on English captions, split into readable phrases.
  const caption=captionCues.find(c=>t>=c.start&&t<c.end);
  if(caption){
    ctx.font='500 26px Inter';const tw=ctx.measureText(caption.text).width;
    rr((W-tw-74)/2,966,tw+74,65,16,'#030c16ed','#29415a');
    ctx.textAlign='center';text(caption.text,W/2,1007,26,'#f5f9ff',500);ctx.textAlign='left';
  }
  const intro=clamp(t/.35),ending=clamp((DURATION-t)/.6);
  if(Math.min(intro,ending)<1){ctx.fillStyle=`rgba(7,19,33,${1-Math.min(intro,ending)})`;ctx.fillRect(0,0,W,H);}
}
let captionCues=[];
async function prepareAudio(){
  const audioMeta=[];
  for(let i=0;i<scenes.length;i++){
    const s=scenes[i],raw=path.join(source,`voice-${i}.mp3`),wav=path.join(source,`voice-${i}.wav`);
    if(!fs.existsSync(raw)){
      console.log(`Narration ${i+1}/${scenes.length}`);
      command('uv',['tool','run','--from','edge-tts','edge-tts','--voice','en-US-AriaNeural','--rate=+5%','--text',s.voice,'--write-media',raw],{timeout:90000});
    }
    const available=s.end-s.start-.46, rawDuration=duration(raw);
    const tempo=Math.max(1,rawDuration/available);
    command(ffmpeg,['-hide_banner','-loglevel','error','-y','-i',raw,'-af',`atempo=${tempo},loudnorm=I=-17:TP=-1.5:LRA=8`,'-ar','48000','-ac','1',wav]);
    const dur=duration(wav);audioMeta.push({file:wav,start:s.start+.18,duration:dur});
    // Whole phrases, capped at 75 characters per cue.
    const words=s.voice.split(' '), phrases=[];
    const count=Math.ceil(s.voice.length/75);
    for(let p=0;p<count;p++){
      phrases.push(words.slice(Math.round(p*words.length/count),Math.round((p+1)*words.length/count)).join(' '));
    }
    let at=s.start+.18;
    for(const phrase of phrases){const d=dur*phrase.split(' ').length/words.length;captionCues.push({start:at,end:at+d,text:phrase});at+=d;}
  }
  fs.writeFileSync(path.join(out,'DriveSafe-demo.en.srt'),captionCues.map((c,i)=>`${i+1}\n${stamp(c.start)} --> ${stamp(c.end)}\n${c.text}\n`).join('\n'));
  fs.writeFileSync(path.join(source,'storyboard.json'),JSON.stringify({duration:DURATION,scenes,audioMeta,captionCues},null,2)+'\n');
  makeMusic();
  const args=['-hide_banner','-loglevel','error','-y'];for(const a of audioMeta)args.push('-i',a.file);
  args.push('-i',path.join(source,'music.wav'));
  const filter=audioMeta.map((a,i)=>`[${i}:a]adelay=${Math.round(a.start*1000)}:all=1[v${i}]`);
  filter.push(`[${audioMeta.length}:a]volume=0.16[music]`);
  filter.push(`${audioMeta.map((_,i)=>`[v${i}]`).join('')}[music]amix=inputs=${audioMeta.length+1}:normalize=0,alimiter=limit=0.95,afade=t=in:d=0.4,afade=t=out:st=56:d=1[a]`);
  args.push('-filter_complex',filter.join(';'),'-map','[a]','-t',String(DURATION),'-ar','48000','-ac','2',path.join(source,'soundtrack.wav'));
  command(ffmpeg,args);
}
function makeMusic(){
  // Original, locally synthesized background bed; no third-party music assets.
  const sr=48000,n=sr*DURATION,b=Buffer.alloc(44+n*4);
  b.write('RIFF',0);b.writeUInt32LE(b.length-8,4);b.write('WAVEfmt ',8);b.writeUInt32LE(16,16);
  b.writeUInt16LE(1,20);b.writeUInt16LE(2,22);b.writeUInt32LE(sr,24);b.writeUInt32LE(sr*4,28);
  b.writeUInt16LE(4,32);b.writeUInt16LE(16,34);b.write('data',36);b.writeUInt32LE(n*4,40);
  const chords=[[146.832,220,293.665,369.994],[123.471,185,246.942,293.665],[97.999,146.832,195.998,246.942],[110,164.814,220,277.183]];
  const notes=[587.33,739.99,880,1108.73,880,739.99,659.25,587.33];
  for(let j=0;j<n;j++){
    const t=j/sr,ch=chords[Math.floor(t/4.8)%4],ct=t%4.8;
    const env=Math.min(1,ct/.6)*Math.min(1,(4.8-ct)/.9),beat=t%.6;
    let l=0,r=0;
    ch.forEach((hz,k)=>{l+=Math.sin(2*Math.PI*hz*t+.08*Math.sin(t*.4))*.055*env;r+=Math.sin(2*Math.PI*(hz+.2)*t)*.055*env;});
    const note=notes[Math.floor(t/.6)%8],pluck=Math.exp(-beat*8)*.055;
    l+=Math.sin(2*Math.PI*note*t)*pluck;r+=Math.sin(2*Math.PI*note*t+.08)*pluck;
    const kick=Math.sin(2*Math.PI*(52*beat+2*(1-Math.exp(-beat*30))))*Math.exp(-beat*22)*.14;
    l+=kick;r+=kick;
    if(t>=27&&t<34){const dt=(t-27)%1;const ping=Math.sin(2*Math.PI*880*dt)*Math.exp(-dt*22)*.15;l+=ping;r+=ping;}
    const fade=Math.min(1,t/1.5,(DURATION-t)/1.5);
    b.writeInt16LE(Math.round(clamp(l*fade,-1,1)*32767),44+j*4);b.writeInt16LE(Math.round(clamp(r*fade,-1,1)*32767),46+j*4);
  }
  fs.writeFileSync(path.join(source,'music.wav'),b);
}
async function main(){
  await prepareAudio();
  for(const name of fs.readdirSync(screens).filter(n=>n.endsWith('.png')))imageCache[name.slice(0,-4)]=await loadImage(path.join(screens,name));
  for(const [name,t] of [['poster',18.5],['preview-opening',2],['preview-alert',30],['preview-cancel',36],['preview-incident',43],['preview-tools',49],['preview-closing',54]]){
    render(t);fs.writeFileSync(path.join(out,`${name}.jpg`),canvas.toBuffer('image/jpeg',90));
  }
  if(process.argv.includes('--previews-only'))return;
  const target=path.join(out,'DriveSafe-demo-57s.mp4');
  const proc=spawn(ffmpeg,['-hide_banner','-loglevel','warning','-y','-f','rawvideo','-pixel_format','rgba','-video_size',`${W}x${H}`,'-framerate',String(FPS),'-i','pipe:0','-i',path.join(source,'soundtrack.wav'),'-map','0:v','-map','1:a','-c:v','libx264','-threads','2','-preset','veryfast','-crf','19','-pix_fmt','yuv420p','-c:a','aac','-b:a','192k','-movflags','+faststart','-t',String(DURATION),target],{stdio:['pipe','ignore','inherit']});
  const complete=once(proc,'close');
  for(let frame=0;frame<FPS*DURATION;frame++){
    render(frame/FPS);
    if(!proc.stdin.write(canvas.data()))await once(proc.stdin,'drain');
    if(frame%30===0&&global.gc)global.gc();
    if(frame%150===0)console.log(`Rendered ${(frame/FPS).toFixed(0)} / ${DURATION}s`);
  }
  proc.stdin.end();const [code]=await complete;if(code!==0)throw new Error(`ffmpeg exit ${code}`);
  console.log(`Finished ${target}`);
}
main().catch(e=>{console.error(e);process.exitCode=1;});
