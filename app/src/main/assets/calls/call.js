'use strict';
let cfg,pc,stream,channel,after=0,stopped=false,busy=false,started=false,timer,seq=0,lastSeq=-1,failedAt=0,ice=[],assetQueue=Promise.resolve(),incoming=null,localAudio=false,lastRestart=0;
const pending=new Map(),assets=new Map(),acknowledgements=new Map();let ticket=0,transfer=0,speechGeneration=0,remoteGeneration=0,remoteSound=null;
// Private WebView origin persists across APK upgrades. Verified immutable hashes
// are scoped to this pairing; quota errors retain previous files and use memory.
async function cacheAsset(hash,bytes,kind){try{
  if(!/^[a-f0-9]{64}$/.test(cfg.pairing||''))return;
  const db=await new Promise((ok,no)=>{const r=indexedDB.open('novarehab-aac-v1',1);r.onupgradeneeded=()=>r.result.createObjectStore('assets');r.onsuccess=()=>ok(r.result);r.onerror=no;});
  try{const existing=await new Promise((ok,no)=>{const r=db.transaction('assets').objectStore('assets').get(cfg.pairing+':'+hash);r.onsuccess=()=>ok(r.result);r.onerror=no;});
    if(!bytes)return existing;
    if(existing && await digest(existing.bytes)===hash)return existing;
    const count=await new Promise((ok,no)=>{const r=db.transaction('assets').objectStore('assets').count();r.onsuccess=()=>ok(r.result);r.onerror=no;});
    if(!existing&&count>=16)return; // At most 16 verified files of at most 8 MiB each.
    await new Promise((ok,no)=>{const t=db.transaction('assets','readwrite');t.objectStore('assets').put({bytes,kind},cfg.pairing+':'+hash);t.oncomplete=ok;t.onerror=no;});
  }finally{db.close();}
}catch{}}
const $=id=>document.getElementById(id);
function api(action,body={}){return new Promise((resolve,reject)=>{const n=++ticket;const t=setTimeout(()=>{pending.delete(n);reject(Error('timeout'));},40000);pending.set(n,{resolve,reject,t});NativeCall.request(n,action,JSON.stringify(body));});}
function reply(n,value,error){const p=pending.get(n);if(!p)return;clearTimeout(p.t);pending.delete(n);error?p.reject(Error('request')):p.resolve(value);}
function status(t){const parts=t.split(' / ');$('status').textContent=parts[cfg?.language==='uk'?1:0]||parts[0];}
function shutdown(){stopped=true;stopCapture();clearTimeout(timer);remoteSound?.pause();stream?.getTracks().forEach(t=>t.stop());pc?.close();for(const url of assets.values())URL.revokeObjectURL(url);assets.clear();}
$('end').onclick=()=>{shutdown();NativeCall.ended();};
async function offer(){if(!pc||pc.signalingState!=='stable')return;await pc.setLocalDescription(await pc.createOffer({iceRestart:true}));await api('signal',{kind:'offer',payload:pc.localDescription});}
async function networkChanged(){if(!pc||stopped||Date.now()-lastRestart<3000)return;lastRestart=Date.now();if(!failedAt)failedAt=Date.now();status('Obnavljam povezavo / Відновлення…');try{if(cfg.role===cfg.caller)await offer();else await api('signal',{kind:'restart',payload:{}});}catch{}}
async function displayAsset(hash,b,kind){if(kind==='image'&&cfg.showSymbols===false)return;const url=URL.createObjectURL(new Blob([b],{type:kind==='audio'?(b[0]===82&&b[1]===73?'audio/wav':'audio/mpeg'):'image/png'}));if(assets.has(hash))URL.revokeObjectURL(assets.get(hash));if(assets.size>=8){const key=assets.keys().next().value;URL.revokeObjectURL(assets.get(key));assets.delete(key);}assets.set(hash,url);
  if(kind==='image'){$('aac').style.display='flex';$('symbol').src=url;}else {remoteSound?.pause();const sound=new Audio(url);remoteSound=sound;$('remote').muted=true;const restore=()=>{if(remoteSound===sound)$('remote').muted=false;};sound.onended=restore;sound.onerror=restore;sound.play().catch(restore);}
}
async function digest(b){return Array.from(new Uint8Array(await crypto.subtle.digest('SHA-256',b)),v=>v.toString(16).padStart(2,'0')).join('');}
function bind(dc){channel=dc;dc.onmessage=async e=>{if(typeof e.data!=='string'||e.data.length>25000)return;try{
  const m=JSON.parse(e.data);if(m.call!==cfg.id)return;
  // The phone may acknowledge cache availability, but may never send an icon or speech.
  if(cfg.role==='patient'){if(['have','need'].includes(m.type)){const p=acknowledgements.get(m.request);if(p&&p.hash===m.hash){acknowledgements.delete(m.request);p.resolve(m.type);}}return;}
  if(!Number.isSafeInteger(m.seq)||m.seq<=lastSeq)return;lastSeq=m.seq;
  if(m.type==='cancel'){remoteGeneration=Math.max(remoteGeneration,Number(m.generation)||0);remoteSound?.pause();$('remote').muted=false;return;}
  if(m.type==='label'){if(cfg.showSymbols===false)return;$('aac').style.display='flex';$('label').textContent=String(m.text).slice(0,2000);return;}
  if(m.type==='begin'){if(!['audio','image'].includes(m.kind)||!Number.isSafeInteger(m.bytes)||m.bytes<1||m.bytes>8*1024*1024||!/^[a-f0-9]{64}$/.test(m.hash))return;
    if(m.kind==='audio'&&m.generation<remoteGeneration){dc.send(JSON.stringify({call:cfg.id,type:'have',hash:m.hash,request:m.request}));return;}
    const cached=await cacheAsset(m.hash);const have=cached?.bytes?.byteLength===m.bytes&&await digest(cached.bytes)===m.hash;
    incoming=have?null:{...m,parts:[],size:0};dc.send(JSON.stringify({call:cfg.id,type:have?'have':'need',hash:m.hash,request:m.request}));
    if(have && !(m.kind==='audio'&&m.generation<remoteGeneration))await displayAsset(m.hash,new Uint8Array(cached.bytes),m.kind);return;}
  if(m.type==='chunk'&&incoming){incoming.size+=m.data.length;if(incoming.size>Math.ceil(incoming.bytes/3)*4+4){incoming=null;return;}incoming.parts.push(m.data);return;}
  if(m.type==='finish'&&incoming){const a=incoming;incoming=null;const b=Uint8Array.from(atob(a.parts.join('')),c=>c.charCodeAt(0));if(b.length!==a.bytes)return;const hash=Array.from(new Uint8Array(await crypto.subtle.digest('SHA-256',b)),v=>v.toString(16).padStart(2,'0')).join('');if(hash!==a.hash||stopped)return;
    await cacheAsset(hash,b,a.kind);if(!(a.kind==='audio'&&a.generation<remoteGeneration))await displayAsset(hash,b,a.kind);
  }
}catch{incoming=null;}};}
async function send(m){if(cfg.role!=='patient'||channel?.readyState!=='open')return false;while(channel.bufferedAmount>131072){if(stopped)return false;await new Promise(r=>setTimeout(r,25));}channel.send(JSON.stringify({...m,call:cfg.id,seq:++seq}));return true;}
function sendLabel(text){send({type:'label',text}).catch(()=>{});}
function cancelSpeech(){speechGeneration++;send({type:'cancel',generation:speechGeneration}).catch(()=>{});}
let imageFetchGeneration=0;
async function queueNativeAsset(kind,url){const generation=speechGeneration,imageGeneration=kind==='image'?++imageFetchGeneration:0;
  try{const r=await fetch(url);const bytes=new Uint8Array(await r.arrayBuffer());if(!bytes.length||bytes.length>8*1024*1024||stopped||(kind==='audio'&&generation!==speechGeneration)||(kind==='image'&&imageGeneration!==imageFetchGeneration))return;
    let text='';for(let i=0;i<bytes.length;i+=16000)text+=String.fromCharCode(...bytes.subarray(i,i+16000));queueAsset(kind,btoa(text));
  }catch{status('Datoteka ni bila prenesena / Файл не передано');}
}
function queueAsset(kind,data){if(cfg.role!=='patient')return;const generation=speechGeneration;assetQueue=assetQueue.then(async()=>{if(channel?.readyState!=='open'||stopped||(kind==='audio'&&generation!==speechGeneration))return;const bytes=Uint8Array.from(atob(data),c=>c.charCodeAt(0));const hash=await digest(bytes),request=++transfer;const ack=new Promise(resolve=>{acknowledgements.set(request,{hash,resolve});setTimeout(()=>{if(acknowledgements.has(request)){acknowledgements.delete(request);resolve('need');}},3000);});await send({type:'begin',kind,bytes:bytes.length,hash,request,generation});if(await ack==='have')return;for(let i=0;i<data.length;i+=16000)if(!await send({type:'chunk',data:data.slice(i,i+16000)}))return;await send({type:'finish'});}).catch(()=>{});}
function localSpeech(active){localAudio=active;stream?.getAudioTracks().forEach(t=>t.enabled=cfg.microphone&&!active);}
async function media(){if(started)return;const servers=await api('ice');pc=new RTCPeerConnection(servers);if(!failedAt)failedAt=Date.now();
  pc.onicecandidate=e=>{if(e.candidate)api('signal',{kind:'ice',payload:e.candidate}).catch(()=>{});};
  pc.ontrack=e=>{$('remote').srcObject=e.streams[0];};
  pc.ondatachannel=e=>bind(e.channel);
  pc.onconnectionstatechange=()=>{if(pc.connectionState==='connected'){status('POVEZANO / З’ЄДНАНО');failedAt=0;}else if(['failed','disconnected'].includes(pc.connectionState)){if(!failedAt)failedAt=Date.now();networkChanged();}};
  if(cfg.microphone||cfg.camera){stream=await navigator.mediaDevices.getUserMedia({audio:cfg.microphone?{echoCancellation:true,noiseSuppression:true}:false,video:cfg.camera?{width:{ideal:480},height:{ideal:360},frameRate:{ideal:15,max:20},facingMode:'user'}:false});$('local').srcObject=stream;stream.getTracks().forEach(t=>pc.addTrack(t,stream));localSpeech(localAudio);}
  else {pc.addTransceiver('audio',{direction:'recvonly'});pc.addTransceiver('video',{direction:'recvonly'});}
  if(cfg.role===cfg.caller){bind(pc.createDataChannel('aac'));await offer();}started=true;
}
async function poll(){if(stopped||busy)return;busy=true;try{const r=await api('poll',{after,transcriptAfter});if(r.state==='idle'){shutdown();NativeCall.ended();return;}
  if(r.state==='accepted'){await media();await captureState(r);for(const e of r.events||[]){
    if(e.kind==='restart'&&cfg.role===cfg.caller)await offer();
    if(e.kind==='offer'){await pc.setRemoteDescription(e.payload);for(const c of ice)await pc.addIceCandidate(c);ice=[];await pc.setLocalDescription(await pc.createAnswer());await api('signal',{kind:'answer',payload:pc.localDescription});if(pc.connectionState==='connected')failedAt=0;}
    if(e.kind==='answer'){await pc.setRemoteDescription(e.payload);for(const c of ice)await pc.addIceCandidate(c);ice=[];if(pc.connectionState==='connected')failedAt=0;}
    if(e.kind==='ice'){if(pc.remoteDescription)await pc.addIceCandidate(e.payload);else ice.push(e.payload);}after=e.seq;
  }}else status(r.pushDelivery==='failed'?'Obvestilo ni dostavljeno / Сповіщення не доставлено':'KLIČEM — čakam na sprejem / ВИКЛИК…');
}catch{status('Povezava ni uspela, ponavljam / Повтор…');if(!started){stream?.getTracks().forEach(t=>t.stop());pc?.close();pc=null;}if(!failedAt)failedAt=Date.now();}finally{busy=false;if(failedAt&&pc&&Date.now()-lastRestart>=5000)networkChanged();if(failedAt&&Date.now()-failedAt>60000){api('end').catch(()=>{});shutdown();NativeCall.ended();}if(!stopped)timer=setTimeout(poll,1500);}}
function boot(config){cfg=config;document.documentElement.lang=cfg.language||'sl';$('end').textContent=cfg.language==='uk'?'ЗАВЕРШИТИ':'KONČAJ KLIC';status('Povezovanje / З’єднання…');poll();}


// Tap the existing WebRTC microphone; never open a competing recorder.
let audioContext,processor,audioSource,silentGain,samples=[],sampleCount=0,captureEnabled=false,myConsent=false,transcriptAfter=0,captureSending=false,lastReview=0,reviewSending=false,lastReviewed=0,queuedAudio=null;
function clearSamples(){samples=[];sampleCount=0;}
function stopCapture(){captureEnabled=false;queuedAudio=null;clearSamples();processor?.disconnect();audioSource?.disconnect();silentGain?.disconnect();audioContext?.close().catch(()=>{});processor=null;audioSource=null;audioContext=null;silentGain=null;}
function wav16(parts,length,rate){
 const input=new Float32Array(length);let off=0;for(const p of parts){input.set(p,off);off+=p.length;}
 const count=Math.floor(length*16000/rate),out=new ArrayBuffer(44+count*2),v=new DataView(out);
 function str(at,t){for(let i=0;i<t.length;i++)v.setUint8(at+i,t.charCodeAt(i));}
 str(0,'RIFF');v.setUint32(4,36+count*2,true);str(8,'WAVE');str(12,'fmt ');v.setUint32(16,16,true);v.setUint16(20,1,true);v.setUint16(22,1,true);v.setUint32(24,16000,true);v.setUint32(28,32000,true);v.setUint16(32,2,true);v.setUint16(34,16,true);str(36,'data');v.setUint32(40,count*2,true);
 let energy=0;for(let i=0;i<count;i++){const start=Math.floor(i*rate/16000),end=Math.max(start+1,Math.floor((i+1)*rate/16000));let sum=0;for(let j=start;j<end&&j<input.length;j++)sum+=input[j];const x=Math.max(-1,Math.min(1,sum/(end-start)));energy+=x*x;v.setInt16(44+i*2,x<0?x*32768:x*32767,true);}
 if(Math.sqrt(energy/count)<0.008)return null;
 const bytes=new Uint8Array(out);let text='';for(let i=0;i<bytes.length;i+=16000)text+=String.fromCharCode(...bytes.subarray(i,i+16000));return btoa(text);
}
async function pumpAudio(){
 if(captureSending||!queuedAudio||!captureEnabled||stopped)return;
 const audio=queuedAudio;queuedAudio=null;captureSending=true;
 try{await api('transcribe',{audio});if(captureEnabled)$('captureStatus').textContent=cfg.language==='uk'?'Транскрипція активна':'Prepisovanje vključeno';}
 catch{if(captureEnabled)$('captureStatus').textContent=cfg.language==='uk'?'Частину не транскрибовано':'Dela govora ni bilo mogoče prepisati';}
 finally{captureSending=false;if(captureEnabled)pumpAudio();}
}
async function startCapture(){
 if(audioContext||!stream?.getAudioTracks().length)return;
 audioContext=new AudioContext();await audioContext.resume();audioSource=audioContext.createMediaStreamSource(stream);processor=audioContext.createScriptProcessor(4096,1,1);silentGain=audioContext.createGain();silentGain.gain.value=0;
 processor.onaudioprocess=e=>{
  if(!captureEnabled||stopped||localAudio||(remoteSound&&!remoteSound.paused)){clearSamples();return;}
  const data=new Float32Array(e.inputBuffer.getChannelData(0));samples.push(data);sampleCount+=data.length;
  if(sampleCount>=audioContext.sampleRate*7){const audio=wav16(samples,sampleCount,audioContext.sampleRate);clearSamples();if(audio){queuedAudio=audio;pumpAudio();}}

 };
 audioSource.connect(processor);processor.connect(silentGain);silentGain.connect(audioContext.destination);
}
async function captureState(r){
 myConsent=r.consent?.[cfg.role]===true;const enabled=r.consent?.patient===true&&r.consent?.peer===true;
 $('capture').textContent=myConsent?(cfg.language==='uk'?'ЗУПИНИТИ ТРАНСКРИПЦІЮ':'USTAVI PREPIS'):(cfg.language==='uk'?'ДОЗВОЛИТИ ТРАНСКРИПЦІЮ':'DOVOLI PREPIS');
 if(enabled&&!captureEnabled){captureEnabled=true;try{await startCapture();}catch{stopCapture();$('captureStatus').textContent='Prepis mikrofona ni na voljo / Транскрипція недоступна';}}
 else if(!enabled&&captureEnabled)stopCapture();
 if(!enabled)$('captureStatus').textContent=myConsent?'Čakam sogovornikovo dovoljenje / Очікування згоди':'Prepis izključen / Транскрипцію вимкнено';
 for(const row of r.transcripts||[])transcriptAfter=Math.max(transcriptAfter,row.seq);
 if(enabled&&cfg.role==='patient'&&transcriptAfter>lastReviewed&&Date.now()-lastReview>=300000&&!reviewSending){lastReview=Date.now();reviewSending=true;api('review',{after:lastReviewed}).then(r=>{for(const row of r.rows||[])lastReviewed=Math.max(lastReviewed,row.seq);if(captureEnabled)$('captureStatus').textContent='Prepis pripravljen za pregled in e-pošto / Текст підготовлено для перегляду й пошти';}).catch(()=>{if(captureEnabled)$('captureStatus').textContent='Pregled še ni uspel; ponovim / Повторю перевірку';}).finally(()=>{reviewSending=false;});}
}
$('capture').onclick=async()=>{
 if(stopped)return;
 if(!myConsent&&!confirm(cfg.language==='uk'?'Звук мікрофона буде надіслано OpenAI для транскрипції. Текст і чернетки нових піктограм буде збережено для опікуна й надіслано на налаштовані адреси. Аудіозаписи не зберігаються в NovaRehab. Обидва учасники мають погодитися. Дозволити?':'Zvok mikrofona bo poslan OpenAI za prepis. Besedilo in osnutki novih ikon se shranijo za skrbnikov pregled in pošljejo na nastavljene e-poštne naslove. NovaRehab ne shranjuje zvočnih posnetkov klica. Potrebno je dovoljenje obeh udeležencev. Dovolite?'))return;
 const enabled=!myConsent;if(!enabled)stopCapture();$('capture').disabled=true;
 try{await api('consent',{enabled});myConsent=enabled;}catch{$('captureStatus').textContent='Sprememba ni potrjena / Зміну не підтверджено';}finally{$('capture').disabled=false;}
};

function recordCommunicatorText(text){if(captureEnabled&&cfg.role==='patient')api('selection',{text}).catch(()=>{});}
