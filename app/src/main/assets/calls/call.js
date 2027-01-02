'use strict';
let cfg,pc,stream,channel,after=0,stopped=false,busy=false,started=false,timer,seq=0,lastSeq=-1,failedAt=0,ice=[],assetQueue=Promise.resolve(),incoming=null,lastRestart=0;
let booted=false,mediaPromise=null,epoch=0,retries=0,generation=0,negotiating=false,captureUpdating=false,watchdog,statsTimer,setupAt=0,lastStats=0;
const MAX_RETRIES=3,SETUP_LIMIT=60000;
let awaitingAnswerSince=0,refreshing=false;
function restartDue(now){
 // Cold Android WebView startup after accepting a notification can take
 // longer than 10s. Don't roll back a live offer as its answer is being polled.
 if(!failedAt||!started||busy||negotiating||now-lastRestart<10000)return false;
 return awaitingAnswerSince && pc?.signalingState==='have-local-offer'
   ? now-awaitingAnswerSince>=25000 : now-failedAt>=10000;
}
function diag(event,details={}){try{NativeCall.diagnostic?.(event,JSON.stringify(details));}catch{}}
function errorCode(e){const name=e?.name;return /^(NotAllowedError|NotReadableError|NotFoundError|OverconstrainedError|SecurityError|AbortError|InvalidStateError|OperationError|TypeError|ReferenceError|SyntaxError|InvalidAccessError|RTCError|TimeoutError)$/.test(name)?name:/^(HTTP_[1-5][0-9]{2}|BACKEND_FAILURE)$/.test(e?.code)?e.code:'UNKNOWN';}
function permanent(e){return ['NotAllowedError','NotReadableError','NotFoundError','OverconstrainedError','SecurityError','TypeError'].includes(e?.name)||/^HTTP_(400|401|403|404|409|410|422)$/.test(e?.code);}
function fatal(code){if(stopped)return;diag('TERMINAL_ERROR',{error:code,attempt:retries,ms:Date.now()-setupAt});api('end').catch(()=>{});shutdown();status('web.failed',{code});}
const pending=new Map(),assets=new Map(),acknowledgements=new Map();let ticket=0,transfer=0,speechGeneration=0,remoteGeneration=0,remoteSound=null;
let remotePlaybackToken=0,remoteOutputTimer,remoteLoadTimer,remoteOutputHeld=false,remoteOutputWasMuted=false,completedRemoteGeneration=-1,startedRemoteGeneration=-1;
// Device output buffers may still be audible after the media ended callback.
// This only delays restoring capture; video and a new AAC selection never wait.
const SPEECH_OUTPUT_TAIL_MS=250;
// Separate leases: an old end/error/cancel cannot unmute a newer or overlapping utterance.
function createMicrophoneGate(read){
 const versions=new Map(),holds=new Map(),ending=new Map();
 function refresh(){const s=read(),enabled=!s.stopped&&!!s.microphone&&holds.size===0;
  globalThis.GroupCall?.microphone(enabled);
  try{for(const t of s.tracks)t.enabled=enabled;return s.tracks.every(t=>t.enabled===enabled);}catch{return false;}}
 return {refresh,isHeld:()=>holds.size>0,
  hold(kind,token){if(!Number.isSafeInteger(token)||token<1)return false;const last=versions.get(kind)||0;
   if(token<=last)return holds.get(kind)===token&&ending.get(kind)!==token&&refresh();versions.set(kind,token);ending.delete(kind);holds.set(kind,token);return refresh();},
  release(kind,token){if(!Number.isSafeInteger(token)||token<1||token<(versions.get(kind)||0))return false;
   versions.set(kind,token);ending.delete(kind);holds.delete(kind);return refresh();},
  releaseAfter(kind,token,delay){if(!Number.isSafeInteger(token)||token<1||token<(versions.get(kind)||0))return false;
   versions.set(kind,token);ending.set(kind,token);
   setTimeout(()=>{if(versions.get(kind)!==token||ending.get(kind)!==token)return;ending.delete(kind);holds.delete(kind);refresh();},delay);return true;}
 };
}
const microphoneGate=createMicrophoneGate(()=>({tracks:stream?.getAudioTracks?.()||[],microphone:cfg?.microphone,stopped}));
// Used only when this page is a tile inside a shared call. The parent page owns
// the microphone and speech decisions; this page only applies them to its link.
let groupMicrophoneToken=0;
function groupMicrophone(on){++groupMicrophoneToken;if(on)microphoneGate.release('group',groupMicrophoneToken);else microphoneGate.hold('group',groupMicrophoneToken);}
// The frame forwards game messages; the parent page owns the game.
function groupPlay(m){
 if(stopped||channel?.readyState!=='open'||channel.bufferedAmount>131072)return false;
 try{channel.send(JSON.stringify({...m,call:cfg.id,type:'playV1'}));return true;}catch{return false;}
}
function groupSpeech(meaning){sendSpeechMeaning({...meaning,heardEpoch:peerHeardEpoch});}
function prepareNativeSpeech(token){const allowed=!stopped&&microphoneGate.hold('native',token);diag('AAC_MIC_GATE',{audio:false,generation:token});NativeCall.speechGateReady(token,allowed);}
function releaseNativeSpeech(token){microphoneGate.releaseAfter('native',token,SPEECH_OUTPUT_TAIL_MS);diag('AAC_MIC_RELEASE',{generation:token});}
function clearRemoteSymbol(){$('aac').style.display='none';$('symbol').src='';$('label').textContent='';}
function holdRemoteOutput(){
 clearTimeout(remoteOutputTimer);clearTimeout(remoteLoadTimer);
 if(!remoteOutputHeld){remoteOutputWasMuted=!!$('remote').muted;remoteOutputHeld=true;}
 // The received AAC file and incoming microphone audio must not play together.
 // Mute the element's audio only: the remote camera remains visible and live.
 $('remote').muted=true;
}
function releaseRemoteOutput(token){clearTimeout(remoteOutputTimer);remoteOutputTimer=setTimeout(()=>{
 if(token!==remotePlaybackToken||remoteSound)return;
 if(remoteOutputHeld)$('remote').muted=remoteOutputWasMuted;remoteOutputHeld=false;
 diag('AAC_OUTPUT_RESTORED',{audio:!$('remote').muted,local:!!stream?.getAudioTracks?.().every(t=>t.enabled)});
},SPEECH_OUTPUT_TAIL_MS);}
function stopRemoteSpeech(){const token=remotePlaybackToken;clearTimeout(remoteLoadTimer);remoteSound?.pause();remoteSound=null;
 microphoneGate.releaseAfter('remote',token,SPEECH_OUTPUT_TAIL_MS);releaseRemoteOutput(token);}
function awaitingRemoteAudio(g){holdRemoteOutput();const token=remotePlaybackToken;
 // A missing/corrupt transfer must never leave the conversation muted forever.
 remoteLoadTimer=setTimeout(()=>{if(!stopped&&g>=remoteGeneration&&token===remotePlaybackToken&&!remoteSound){clearRemoteSymbol();releaseRemoteOutput(token);diag('REMOTE_AUDIO_FAILED');}},15000);
}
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
function api(action,body={}){return new Promise((resolve,reject)=>{const n=++ticket;const t=setTimeout(()=>{pending.delete(n);reject(Object.assign(Error('timeout'),{name:'TimeoutError'}));},action==='review'?165000:40000);pending.set(n,{resolve,reject,t});NativeCall.request(n,action,JSON.stringify(body));});}
function reply(n,value,error){const p=pending.get(n);if(!p)return;clearTimeout(p.t);pending.delete(n);if(error){const e=Error('request');e.code=typeof error==='object'?error.code:'BACKEND_FAILURE';p.reject(e);}else p.resolve(value);}
let lastStatus={key:'web.connecting',args:{}},portraitEpoch=0,heardEpoch=1,peerHeardEpoch=0,speechProtocol=0;
function t(key,args={}){const pack=globalThis.REHAB_CALL_I18N.packs[cfg.uiLanguage];const value=pack?.[key];if(typeof value!=='string')throw Error('MISSING_TRANSLATION');return value.replace(/\{([a-zA-Z][a-zA-Z0-9_]*)\}/g,(_,name)=>{if(!(name in args))throw Error('MISSING_TRANSLATION_ARGUMENT');return String(args[name]);});}
function status(key,args={}){lastStatus={key,args};$('status').textContent=t(key,args);}
function setPortrait(url){if(stopped||typeof url!=='string'||!url.startsWith(location.origin+'/asset/'))return;$('portraitImage').src=url;$('portraitImage').hidden=false;$('neutral').hidden=true;}
function showPortrait(){portraitEpoch++;$('portrait').hidden=false;}
function awaitRemoteFrame(owner){const token=portraitEpoch,video=$('remote');const before=video.currentTime;
 const valid=()=>!stopped&&owner===pc&&token===portraitEpoch;
 const ready=()=>{if(valid()&&video.videoWidth>0&&video.videoHeight>0){$('portrait').hidden=true;diag('FIRST_REMOTE_VIDEO_FRAME',{ms:Date.now()-setupAt});}};
 if(video.requestVideoFrameCallback)video.requestVideoFrameCallback(()=>ready());
 else {const check=()=>{if(!valid())return;if(video.readyState>=2&&video.currentTime>before)ready();else setTimeout(check,150);};setTimeout(check,150);}
}
function callLanguages(){return Object.keys(globalThis.REHAB_CALL_I18N.languages).filter(code=>globalThis.REHAB_CALL_I18N.packs[code]);}
function applyLanguage(language){if(!callLanguages().includes(language))return false;const changed=cfg.language!==language;cfg.language=language;
 document.documentElement.lang=cfg.uiLanguage;$('language').className=cfg.leftControls?'left':'';$('language').textContent=globalThis.REHAB_CALL_I18N.languages[language]||language;$('end').textContent='📵';$('end').setAttribute?.('aria-label',t('web.end'));status(lastStatus.key,lastStatus.args);
 if(changed){if(cfg.role==='peer'){heardEpoch++;incoming=null;stopRemoteSpeech();clearRemoteSymbol();}
  try{NativeCall.language?.(language);}catch{}}return true;
}
async function chooseLanguage(selected){if(stopped||!cfg)return;const languages=callLanguages();if(!languages.length||(typeof selected==='string'&&!languages.includes(selected)))return false;
 const language=typeof selected==='string'?selected:languages[(languages.indexOf(cfg.language)+1)%languages.length];
 applyLanguage(language);sendHeardPreference();if(cfg.role==='peer'&&channel?.readyState==='open'&&speechProtocol!==2)status('web.languageUnconfirmed');return true;
}
function sendHeardPreference(){if(cfg.role==='peer'&&channel?.readyState==='open'&&speechProtocol===2)
 channel.send(JSON.stringify({call:cfg.id,type:'heardLanguage',version:2,language:cfg.language,heardEpoch}));}
function validHeard(m){return speechProtocol!==2||(Number.isSafeInteger(m.heardEpoch)&&m.heardEpoch===heardEpoch);}
if($('language'))$('language').onclick=chooseLanguage;
function shutdown(){stopped=true;globalThis.GroupCall?.close();globalThis.RehabPlay?.close();epoch++;stopCapture();clearTimeout(timer);clearTimeout(remoteLoadTimer);clearTimeout(remoteOutputTimer);clearInterval(watchdog);clearInterval(statsTimer);remoteSound?.pause();stream?.getTracks().forEach(t=>t.stop());channel?.close?.();pc?.close();$('local').srcObject=null;$('remote').srcObject=null;for(const url of assets.values())URL.revokeObjectURL(url);assets.clear();ice=[];incoming=null;for(const p of acknowledgements.values())p.resolve('need');acknowledgements.clear();for(const [n,p] of pending){clearTimeout(p.t);p.reject(Object.assign(Error('closed'),{name:'AbortError'}));}pending.clear();diag('MEDIA_RELEASED');}
$('end').onclick=()=>{shutdown();NativeCall.ended();};
async function offer(){
 if(!pc||stopped||negotiating)return;
 const owner=pc,token=epoch,current=()=>!stopped&&epoch===token&&pc===owner;
 negotiating=true;
 try{
  if(owner.signalingState==='have-local-offer')await owner.setLocalDescription({type:'rollback'});
  if(!current()||owner.signalingState!=='stable')return;
  const proposal=await owner.createOffer({iceRestart:started});
  if(!current()||owner.signalingState!=='stable')return;
  generation++;
  await owner.setLocalDescription(proposal);
  if(!current())return;
  await api('signal',{kind:'offer',payload:{type:owner.localDescription.type,sdp:owner.localDescription.sdp,generation}});
  if(!current())return;
  awaitingAnswerSince=Date.now();diag('SDP_SENT',{stage:'offer',generation});
 }finally{negotiating=false;}
}
async function networkChanged(){
 if(!started||!pc||stopped||refreshing||negotiating||Date.now()-lastRestart<5000)return;
 if(retries>=MAX_RETRIES){fatal('RETRY_LIMIT');return;}
 // The native request can outlive several watchdog ticks. Only its owner
 // may apply TURN credentials, spend a retry or signal an ICE restart.
 const owner=pc,token=epoch,current=()=>!stopped&&epoch===token&&pc===owner;
 const wasDown=['failed','disconnected'].includes(owner.connectionState);
 refreshing=true;
 try{
  lastRestart=Date.now();retries++;if(!failedAt)failedAt=Date.now();
  diag('RECONNECT',{attempt:retries});status('web.reconnecting',{attempt:retries,maximum:MAX_RETRIES});
  let config;
  try{config=await api('ice');}catch(e){if(current())diag('ICE_REFRESH_FAILED',{error:errorCode(e)});}
  if(!current()||(wasDown&&owner.connectionState==='connected'&&!failedAt))return;
  // A transient failure leaves the existing configuration intact.
  if(Array.isArray(config?.iceServers)){
   try{owner.setConfiguration?.(config);}catch(e){diag('ICE_REFRESH_FAILED',{error:errorCode(e)});}
  }
  if(cfg.role===cfg.caller)await offer();else await api('signal',{kind:'restart',payload:{}});
 }catch(e){if(current()){diag('SIGNAL_ERROR',{error:errorCode(e)});if(permanent(e))fatal(errorCode(e));}}
 finally{refreshing=false;}
}
// Numerical properties of the already verified AAC asset, never microphone data.
// Scan only after playback, in bounded batches; no waveform/text/hash is logged.
// A sample peak is not a true-peak or perceptual distortion measurement.
async function pcm16Levels(b,current=()=>true,pause=()=>new Promise(r=>setTimeout(r,0))){
 if(!b||b.byteLength<44||b.byteLength>8*1024*1024)return null;
 const v=new DataView(b.buffer,b.byteOffset,b.byteLength),tag=p=>String.fromCharCode(...b.subarray(p,p+4));
 if(tag(0)!=='RIFF'||tag(8)!=='WAVE')return null;
 const end=v.getUint32(4,true)+8;if(end>b.byteLength||end<44)return null;
 let channels=0,rate=0,data=-1,bytes=0;
 for(let p=12;p<end;){
  if(p+8>end)return null;const length=v.getUint32(p+4,true),at=p+8,next=at+length+(length%2);
  if(next>end)return null;
  if(tag(p)==='fmt '){
   if(channels||length<16||v.getUint16(at,true)!==1||v.getUint16(at+14,true)!==16)return null;
   channels=v.getUint16(at+2,true);rate=v.getUint32(at+4,true);
   if(![1,2].includes(channels)||rate<8000||rate>192000||v.getUint16(at+12,true)!==channels*2||v.getUint32(at+8,true)!==rate*channels*2)return null;
  }else if(tag(p)==='data'){if(data>=0)return null;data=at;bytes=length;}
  p=next;
 }
 if(!channels||data<0||!bytes||bytes%(channels*2))return null;
 let peak=0,energy=0,clipped=0;const sums=new Array(channels).fill(0),count=bytes/2;
 for(let start=0;start<count;start+=32768){
  if(!current())return null;
  for(let i=start;i<Math.min(count,start+32768);i++){const n=v.getInt16(data+i*2,true);peak=Math.max(peak,Math.abs(n));energy+=n*n;sums[i%channels]+=n;if(n===32767||n===-32768)clipped++;}
  await pause();
 }
 if(!current())return null;
 const ppm=x=>Math.round(x/32768*1000000);
 return {sampleRate:rate,channels,samples:count,ms:Math.round(count/channels/rate*1000),peakPpm:ppm(peak),rmsPpm:ppm(Math.sqrt(energy/count)),dcPpm:ppm(Math.max(...sums.map(n=>Math.abs(n)/(count/channels)))),clippedSamples:clipped};
}
async function displayAsset(hash,b,kind,g=remoteGeneration,playbackRate=1){if(!Number.isFinite(playbackRate)||playbackRate<0.25||playbackRate>4)return;if(kind==='image'&&(cfg.showSymbols===false||g<=completedRemoteGeneration))return;if(kind==='audio'&&g<=startedRemoteGeneration)return;const url=URL.createObjectURL(new Blob([b],{type:kind==='audio'?(b[0]===82&&b[1]===73?'audio/wav':'audio/mpeg'):'image/png'}));if(assets.has(hash))URL.revokeObjectURL(assets.get(hash));if(assets.size>=8){const key=assets.keys().next().value;URL.revokeObjectURL(assets.get(key));assets.delete(key);}assets.set(hash,url);
  if(kind==='image'){$('aac').style.display='flex';$('symbol').src=url;}else {
    startedRemoteGeneration=g;stopRemoteSpeech();const token=++remotePlaybackToken,sound=new Audio(url);remoteSound=sound;sound.playbackRate=playbackRate;sound.preservesPitch=true;holdRemoteOutput();
    if(!microphoneGate.hold('remote',token)){stopRemoteSpeech();clearRemoteSymbol();diag('REMOTE_AUDIO_FAILED');return;}
    const restore=failed=>{if(remoteSound===sound){remoteSound=null;completedRemoteGeneration=Math.max(completedRemoteGeneration,g);clearRemoteSymbol();microphoneGate.releaseAfter('remote',token,SPEECH_OUTPUT_TAIL_MS);releaseRemoteOutput(token);
      diag(failed?'REMOTE_AUDIO_FAILED':'REMOTE_AAC_FINISHED',failed?{code:sound.error?.code||0}:{});
      if(!failed)pcm16Levels(b,()=>!stopped&&token===remotePlaybackToken).then(levels=>{if(levels)diag('REMOTE_AAC_PCM',levels);}).catch(()=>{});
    }};
    sound.onended=()=>restore(false);sound.onerror=()=>restore(true);try{await sound.play();if(remoteSound!==sound||stopped)return;diag('REMOTE_AAC_STARTED',{audio:!$('remote').muted,local:microphoneGate.isHeld(),volumePermille:Math.round(sound.volume*1000),ratePermille:Math.round(sound.playbackRate*1000)});}catch{restore(true);}
  }
}
async function digest(b){return Array.from(new Uint8Array(await crypto.subtle.digest('SHA-256',b)),v=>v.toString(16).padStart(2,'0')).join('');}
function bind(dc){channel=dc;let receiveQueue=Promise.resolve(),queued=0;
 const opened=()=>{if(stopped||dc!==channel)return;globalThis.RehabPlay?.opened();if(cfg.role==='patient')send({type:'speechHello',version:2}).catch(()=>{});else sendHeardPreference();};
 dc.onclose=()=>{if(dc===channel&&!stopped)globalThis.RehabPlay?.connection(false);};dc.onopen=opened;if(dc.readyState==='open')opened();
 async function receive(m){try{
  if(stopped||dc!==channel||!validHeard(m))return;
  if(m.generation<remoteGeneration)return;
  if(m.type==='label'){if(cfg.showSymbols===false||m.generation<=completedRemoteGeneration)return;$('aac').style.display='flex';$('label').textContent=String(m.text).slice(0,2000);return;}
  if(m.type==='speechMeaning'){
    if(typeof m.text!=='string'||!m.text.trim()||m.text.length>2000||!callLanguages().includes(m.sourceLanguage)||!callLanguages().includes(m.language)||!/^[a-f0-9]{64}$/.test(m.catalogRevision)||typeof m.semantic!=='string'||m.semantic.length>150||typeof m.originalFallback!=='boolean')return;
    if(m.language!==cfg.language&&(!m.originalFallback||m.language!==m.sourceLanguage))return;
    if(m.originalFallback)status('web.originalSpeech');
    if(cfg.showSymbols!==false&&m.showSymbols!==false&&m.generation>completedRemoteGeneration){$('aac').style.display='flex';$('label').textContent=m.text;}
    return;
  }
  if(m.type==='begin'){if(!['audio','image'].includes(m.kind)||!Number.isSafeInteger(m.bytes)||m.bytes<1||m.bytes>8*1024*1024||!/^[a-f0-9]{64}$/.test(m.hash))return;
    if(m.playbackRate!==undefined&&(!Number.isFinite(m.playbackRate)||m.playbackRate<0.25||m.playbackRate>4))return;
    if(m.kind==='audio')awaitingRemoteAudio(m.generation??remoteGeneration);
    const cached=await Promise.race([cacheAsset(m.hash),new Promise(r=>setTimeout(r,500))]);
    const have=cached?.bytes?.byteLength===m.bytes&&await digest(cached.bytes)===m.hash;
    if(stopped||dc!==channel||m.generation<remoteGeneration||!validHeard(m))return;
    incoming=have?null:{...m,parts:[],size:0};dc.send(JSON.stringify({call:cfg.id,type:have?'have':'need',hash:m.hash,request:m.request}));
    if(have)await displayAsset(m.hash,new Uint8Array(cached.bytes),m.kind,m.generation??remoteGeneration,m.playbackRate??1);return;}
  if(m.type==='chunk'&&incoming&&(m.request===undefined||m.request===incoming.request)){if(typeof m.data!=='string')return;incoming.size+=m.data.length;if(incoming.size>Math.ceil(incoming.bytes/3)*4+4){incoming=null;return;}incoming.parts.push(m.data);return;}
  if(m.type==='finish'&&incoming&&(m.request===undefined||m.request===incoming.request)){const a=incoming;incoming=null;const b=Uint8Array.from(atob(a.parts.join('')),c=>c.charCodeAt(0));if(b.length!==a.bytes)return;const hash=await digest(b);if(hash!==a.hash||stopped||a.generation<remoteGeneration||!validHeard(a))return;
    // Saving is optional; a slow IndexedDB transaction must not delay speech.
    cacheAsset(hash,b,a.kind).catch(()=>{});await displayAsset(hash,b,a.kind,a.generation??remoteGeneration,a.playbackRate??1);
  }
 }catch{incoming=null;}}
 dc.onmessage=e=>{if(typeof e.data!=='string'||e.data.length>25000||stopped||dc!==channel)return;try{
  const m=JSON.parse(e.data);if(m.call!==cfg.id)return;
  if(m.type==='groupV1'){globalThis.GroupCall?.receive(m);return;}
  if(m.type==='playV1'){globalThis.RehabPlay?.receive(m);return;}
  // The phone may acknowledge cache availability, but may never send an icon or speech.
  if(cfg.role==='patient'){
   if(m.type==='heardLanguage'&&m.version===2&&Number.isSafeInteger(m.heardEpoch)&&m.heardEpoch>peerHeardEpoch&&m.heardEpoch<=2147483647&&callLanguages().includes(m.language)){
    speechProtocol=2;peerHeardEpoch=m.heardEpoch;cancelSpeech();try{NativeCall.peerLanguage?.(m.language,m.heardEpoch);}catch{}return;
   }
   if(['have','need'].includes(m.type)){const p=acknowledgements.get(m.request);if(p&&p.hash===m.hash){acknowledgements.delete(m.request);p.resolve(m.type);}}return;}
  if(!Number.isSafeInteger(m.seq)||m.seq<=lastSeq)return;lastSeq=m.seq;
  if(m.type==='speechHello'&&m.version===2){speechProtocol=2;incoming=null;stopRemoteSpeech();clearRemoteSymbol();sendHeardPreference();return;}
  if(m.type==='cancel'){if(!Number.isSafeInteger(m.generation)||m.generation<remoteGeneration)return;remoteGeneration=m.generation;incoming=null;stopRemoteSpeech();clearRemoteSymbol();return;}
  if(++queued>1024){queued--;diag('ASSET_QUEUE_FULL');return;}
  receiveQueue=receiveQueue.then(()=>receive(m)).finally(()=>queued--);
}catch{incoming=null;}};}
async function send(m){const dc=channel,deadline=Date.now()+5000;const valid=()=>!stopped&&dc===channel&&dc?.readyState==='open'&&(m.generation===undefined||m.generation===speechGeneration);if(cfg.role!=='patient'||!valid())return false;while(m.type!=='cancel'&&dc.bufferedAmount>32768){if(!valid()||Date.now()>deadline){diag('ASSET_SEND_TIMEOUT');return false;}await new Promise(r=>setTimeout(r,25));}if(!valid())return false;dc.send(JSON.stringify({...m,call:cfg.id,seq:++seq}));return true;}
function sendLabel(text){send({type:'label',text,generation:speechGeneration,heardEpoch:peerHeardEpoch}).catch(()=>{});}
function sendSpeechMeaning(meaning){if(meaning.heardEpoch!==peerHeardEpoch)return;if(speechProtocol!==2){if(meaning.showSymbols!==false)sendLabel(meaning.text);return;}send({...meaning,type:'speechMeaning',generation:speechGeneration}).catch(()=>{});}
function cancelSpeech(){speechGeneration++;for(const p of acknowledgements.values())p.resolve('cancel');acknowledgements.clear();send({type:'cancel',generation:speechGeneration}).catch(()=>{});}
let imageFetchGeneration=0;
async function queueNativeAsset(kind,url,version=peerHeardEpoch,playbackRate=1){const generation=speechGeneration,imageGeneration=kind==='image'?++imageFetchGeneration:0;
  try{const r=await fetch(url);const bytes=new Uint8Array(await r.arrayBuffer());if(!bytes.length||bytes.length>8*1024*1024||stopped||generation!==speechGeneration||version!==peerHeardEpoch||(kind==='image'&&imageGeneration!==imageFetchGeneration))return;
    let text='';for(let i=0;i<bytes.length;i+=16000)text+=String.fromCharCode(...bytes.subarray(i,i+16000));queueAsset(kind,btoa(text),version,playbackRate);
  }catch{status('web.fileFailed');}
}
function queueAsset(kind,data,version=peerHeardEpoch,playbackRate=1){if(cfg.role!=='patient'||!Number.isFinite(playbackRate)||playbackRate<0.25||playbackRate>4)return;const generation=speechGeneration;assetQueue=assetQueue.then(async()=>{if(channel?.readyState!=='open'||stopped||generation!==speechGeneration||version!==peerHeardEpoch)return;const bytes=Uint8Array.from(atob(data),c=>c.charCodeAt(0));if(!bytes.length||bytes.length>8*1024*1024)return;const hash=await digest(bytes),request=++transfer;if(stopped||generation!==speechGeneration||version!==peerHeardEpoch)return;
 const ack=new Promise(resolve=>{acknowledgements.set(request,{hash,resolve});setTimeout(()=>{if(acknowledgements.has(request)){acknowledgements.delete(request);resolve('need');}},3000);});
 if(!await send({type:'begin',kind,bytes:bytes.length,hash,request,generation,heardEpoch:version,playbackRate})){acknowledgements.delete(request);return;}
 if(await ack==='have'||stopped||generation!==speechGeneration)return;
 for(let i=0;i<data.length;i+=16000)if(!await send({type:'chunk',data:data.slice(i,i+16000),request,generation,heardEpoch:version}))return;
 await send({type:'finish',request,generation,heardEpoch:version});}).catch(()=>{diag('ASSET_SEND_FAILED');});}
function connected(){if(pc?.connectionState!=='connected')return;globalThis.RehabPlay?.opened();status('web.connected');if(failedAt)diag('CONNECTED',{ms:Date.now()-setupAt,attempt:retries});failedAt=0;retries=0;if($('portrait')&&!$('portrait').hidden)awaitRemoteFrame(pc);}
let capturePromise=null;
async function localPreview(){if(stream||stopped)return;if(capturePromise)return capturePromise;const token=epoch;
 capturePromise=(async()=>{diag('MEDIA_REQUEST',{audio:cfg.microphone,video:cfg.camera});
  if(cfg.microphone||cfg.camera){
   if(!navigator.mediaDevices?.getUserMedia)throw Object.assign(Error('media unavailable'),{name:'TypeError'});
   const acquired=await navigator.mediaDevices.getUserMedia({audio:cfg.microphone?{echoCancellation:true,noiseSuppression:true}:false,video:cfg.camera?{width:{ideal:480},height:{ideal:360},frameRate:{ideal:15,max:20},facingMode:'user'}:false});
   if(stopped||token!==epoch){acquired.getTracks().forEach(t=>t.stop());return;}
   stream=acquired;
  const mic=$('micToggle'),cam=$('camToggle');
  if(mic && cfg.microphone && stream.getAudioTracks().length){
    mic.hidden=false;mic.setAttribute('aria-label',t('web.microphone'));
    let muted=false,token=0;
    mic.onclick=()=>{if(stopped)return;muted=!muted;
      if(muted)microphoneGate.hold('manual',++token);else microphoneGate.release('manual',token);
      mic.textContent=muted?'🔇':'🎙️';mic.setAttribute('aria-pressed',String(muted));};
  }
  if(cam && cfg.camera && stream.getVideoTracks().length){
    cam.hidden=false;cam.setAttribute('aria-label',t('web.camera'));
    cam.onclick=()=>{if(stopped)return;const off=stream.getVideoTracks().some(track=>track.enabled);
      for(const track of stream.getVideoTracks())track.enabled=!off;
      cam.textContent=off?'🚫':'📷';cam.setAttribute('aria-pressed',String(off));};
  }
  $('local').srcObject=stream;microphoneGate.refresh();diag('LOCAL_MEDIA',{audio:stream.getAudioTracks().length,video:stream.getVideoTracks().length,ms:Date.now()-setupAt});
   for(const t of stream.getTracks())t.onended=()=>{diag('LOCAL_TRACK_ENDED',{stage:t.kind});if(!stopped)fatal('MEDIA_UNAVAILABLE');};
  }
 })();try{await capturePromise;}finally{capturePromise=null;}
}
async function media(){if(started)return;if(mediaPromise)return mediaPromise;const token=epoch;
 mediaPromise=(async()=>{await localPreview();if(stopped||token!==epoch)return;
  const servers=await api('ice');if(stopped||token!==epoch)return;
  if(!Array.isArray(servers.iceServers))throw Object.assign(Error('ice config'),{name:'TypeError'});
  diag('ICE_CONFIG',{turn:servers.iceServers.some(s=>[].concat(s.urls||[]).some(u=>/^turns?:/.test(u))),state:servers.iceTransportPolicy||'all'});
  pc=new RTCPeerConnection(servers);const owner=pc;
  pc.onicecandidate=e=>{if(e.candidate&&!stopped&&owner===pc){diag('LOCAL_CANDIDATE',{state:e.candidate.type,protocol:e.candidate.protocol});api('signal',{kind:'ice',payload:{...e.candidate.toJSON(),generation}}).catch(e=>{diag('SIGNAL_ERROR',{error:errorCode(e)});if(!failedAt)failedAt=Date.now();});}};
  pc.onicecandidateerror=e=>diag('ICE_ERROR',{code:e.errorCode});
  pc.onsignalingstatechange=()=>diag('SIGNALING_STATE',{signaling:owner.signalingState});
  pc.onicegatheringstatechange=()=>diag('ICE_GATHERING',{gathering:owner.iceGatheringState});
  pc.oniceconnectionstatechange=()=>{if(stopped||owner!==pc)return;diag('ICE_STATE',{ice:owner.iceConnectionState});if(['connected','completed'].includes(owner.iceConnectionState))connected();};
  pc.ontrack=e=>{if(stopped||owner!==pc)return;let remote=$('remote').srcObject;if(!remote){remote=new MediaStream();$('remote').srcObject=remote;}if(!remote.getTracks().some(t=>t.id===e.track.id))remote.addTrack(e.track);$('remote').play().catch(e=>diag('PLAYBACK_ERROR',{error:errorCode(e)}));diag('REMOTE_TRACK',{stage:e.track.kind,state:e.track.readyState,ms:Date.now()-setupAt});
   if(e.track.kind==='video'){awaitRemoteFrame(owner);e.track.onunmute=()=>{if(owner===pc&&!stopped)awaitRemoteFrame(owner);};}
  };
  pc.ondatachannel=e=>{if(owner===pc&&!stopped)bind(e.channel);else e.channel.close?.();};
  pc.onconnectionstatechange=()=>{diag('PEER_STATE',{state:owner.connectionState});if(owner!==pc||stopped)return;if(owner.connectionState==='connected')connected();else if(['failed','disconnected'].includes(owner.connectionState)){globalThis.RehabPlay?.connection(false);showPortrait();if(!failedAt)failedAt=Date.now();networkChanged();}};
  stream?.getTracks().forEach(t=>pc.addTrack(t,stream));
  if(!stream?.getAudioTracks().length)pc.addTransceiver('audio',{direction:'recvonly'});
  if(!stream?.getVideoTracks().length)pc.addTransceiver('video',{direction:'recvonly'});
  if(cfg.role===cfg.caller){bind(pc.createDataChannel('aac'));await offer();}if(!stopped&&token===epoch&&pc===owner)started=true;
 })();try{await mediaPromise;}finally{mediaPromise=null;}
}
async function candidate(c){if(c.generation!==undefined&&(!Number.isSafeInteger(c.generation)||c.generation<generation))return;
 if(!pc.remoteDescription||pc.signalingState==='have-local-offer'||(c.generation!==undefined&&c.generation>generation)){if(ice.length<256)ice.push(c);return;}
 // Candidates may be delivered after a restart. Never feed an old ICE ufrag
 // into the new remote SDP, even if a legacy sender omitted its generation.
 const ufrags=[...String(pc.remoteDescription.sdp||'').matchAll(/^a=ice-ufrag:([^\r\n]+)/gm)].map(x=>x[1]);
 if(c.usernameFragment&&ufrags.length&&!ufrags.includes(c.usernameFragment)){diag('STALE_ICE');return;}
 // A rejected path is not a rejected call. Consume it once, so later
 // candidates and the next SDP generation cannot get stuck behind it.
 try{await pc.addIceCandidate(c);}
 catch(e){if(stopped)return;diag('ICE_REJECTED',{error:errorCode(e),generation});}
}
async function flushIce(){const queued=ice;ice=[];for(const c of queued)await candidate(c);}
async function mediaStats(){if(stopped||!pc||pc.connectionState!=='connected')return;try{
 const stats=await pc.getStats();const pair=[...stats.values()].find(x=>x.type==='candidate-pair'&&x.nominated&&x.state==='succeeded');
 if(pair)diag('SELECTED_PAIR',{local:stats.get(pair.localCandidateId)?.candidateType,remote:stats.get(pair.remoteCandidateId)?.candidateType,bytesSent:pair.bytesSent,bytesReceived:pair.bytesReceived,rtt:Math.round((pair.currentRoundTripTime||0)*1000)});
 for(const r of stats.values())if(r.type==='inbound-rtp')diag('RECEIVED_MEDIA',{stage:r.kind,bytesReceived:r.bytesReceived,frames:r.framesDecoded||0,packetsLost:r.packetsLost,jitterMs:Math.round((r.jitter||0)*1000),concealedSamples:r.concealedSamples,totalSamplesReceived:r.totalSamplesReceived});
 }catch(e){diag('STATS_ERROR',{error:errorCode(e)});}}
async function poll(){if(stopped||busy)return;busy=true;let stage='poll';try{const r=await api('poll',{after,transcriptAfter});if(stopped)return;if(r.state==='idle'){shutdown();NativeCall.ended();return;}
 if(r.id!==cfg.id){fatal('SESSION_MISMATCH');return;}
 // Revocations invalidate work even while media(), resume() or a prior review is pending.
 if(r.state==='accepted')observeCaptureScope(r);
 if(r.state==='accepted'){if(!failedAt&&!started)failedAt=Date.now();stage='media';await media();if(stopped)return;
  for(const e of r.events||[]){if(e.seq<=after)continue;
   stage=e.kind;
   // A bad event must never poison the entire history. Transient transport
   // errors are retried, but rejected SDP is superseded by a fresh offer.
   try{
   if(e.kind==='restart'&&cfg.role===cfg.caller)await networkChanged();
   if(e.kind==='offer'){
    const g=e.payload.generation??0;
    if(Number.isSafeInteger(g)&&g>=generation){generation=g;if(pc.remoteDescription?.sdp!==e.payload.sdp){await pc.setRemoteDescription({type:'offer',sdp:e.payload.sdp});await flushIce();await pc.setLocalDescription(await pc.createAnswer());}
     await api('signal',{kind:'answer',payload:{type:pc.localDescription.type,sdp:pc.localDescription.sdp,generation}});diag('SDP_SENT',{stage:'answer',generation});}
   }
   if(e.kind==='answer'&&(e.payload.generation===undefined||e.payload.generation===generation)&&pc.signalingState==='have-local-offer'){await pc.setRemoteDescription({type:'answer',sdp:e.payload.sdp});awaitingAnswerSince=0;await flushIce();diag('SDP_RECEIVED',{stage:'answer',generation});}
   if(e.kind==='ice')await candidate(e.payload);
   }catch(error){
    if(!['answer','offer','ice'].includes(e.kind)||error?.code==='BACKEND_FAILURE'||typeof error?.code==='string'&&error.code.startsWith('HTTP_')||error?.name==='TimeoutError')throw error;
    diag('SIGNAL_REJECTED',{stage,error:errorCode(error),generation});
    if(!failedAt)failedAt=Date.now();
   }
   after=e.seq;
  }
  // AI/consent is optional and never awaited by SDP, ICE or the polling loop.
  if(pc.connectionState==='connected'&&!captureUpdating){captureUpdating=true;Promise.resolve().then(()=>captureState(r)).catch(e=>diag('TRANSCRIPTION_ERROR',{error:errorCode(e)})).finally(()=>{captureUpdating=false;});}
 }else status(r.pushDelivery==='failed'?'web.notificationFailed':'web.calling');
 }catch(e){diag('CALL_ERROR',{stage,error:errorCode(e),attempt:retries});if(permanent(e)){fatal(errorCode(e));return;}
  if(!started){stopCapture();stream?.getTracks().forEach(t=>t.stop());stream=null;pc?.close();pc=null;retries++;if(retries>=MAX_RETRIES){fatal('RETRY_LIMIT');return;}}
  if(!failedAt)failedAt=Date.now();status('web.temporaryFailure');
 }finally{busy=false;if(!stopped)timer=setTimeout(poll,1500);}}
function boot(config){if(booted)return;booted=true;cfg=config;cfg.recognitionLanguage=config.recognitionLanguage||config.language;if(!globalThis.REHAB_CALL_I18N.packs[cfg.uiLanguage])throw Error('UNSUPPORTED_UI_LANGUAGE');for(const [id,key,attribute] of [['language','web.changeLanguage','aria-label'],['remote','web.peer','aria-label'],['local','web.camera','aria-label'],['symbol','web.receivedSymbol','alt']])$(id).setAttribute(attribute,t(key));$('capture').textContent=t('web.transcription');setupAt=Date.now();$('remoteName').textContent=cfg.name||'REHAB';$('callHead').className=cfg.leftControls?'left':'';globalThis.RehabPlay?.boot();showPortrait();applyLanguage(cfg.language||'sl');status('web.connecting');diag('BOOT',{state:cfg.role});
 if(cfg.groupCalls===true&&window.parent===window){const extra=document.createElement('script');extra.src='group.js';extra.onload=()=>globalThis.GroupCall?.boot();document.head.append(extra);}
 watchdog=setInterval(()=>{if(stopped)return;if((failedAt&&Date.now()-failedAt>SETUP_LIMIT)||(!started&&Date.now()-setupAt>90000)){fatal('CONNECT_TIMEOUT');return;}if(restartDue(Date.now()))networkChanged();},1000);
 statsTimer=setInterval(mediaStats,10000);
 // Show the caller's preview while ringing; one shared acquisition promise.
 localPreview().catch(e=>{diag('PREVIEW_ERROR',{error:errorCode(e)});if(permanent(e))fatal(errorCode(e));});poll();}


// Tap the existing WebRTC microphone; never open a competing recorder.
let audioContext,processor,audioSource,silentGain,samples=[],sampleCount=0,captureEnabled=false,myConsent=false,transcriptAfter=0,captureSending=false,lastReview=0,reviewSending=false,lastReviewed=0,queuedAudio=null,preferenceSent=false;
function clearSamples(){samples=[];sampleCount=0;}
let captureGeneration=0,captureEpoch,stopRequested=false,stopPending=false,stopConfirmed=false;
function captureIndicator(show,canStop){
 const bar=$('captureBar');
 if(bar)bar.hidden=!show;
 const control=$('capture');
 control.hidden=!canStop;
 if(canStop)control.onclick=requestTranscriptionStop;
 else if(control.onclick)control.onclick=null;
}
async function withdrawCapture(){
 if(stopPending||stopConfirmed||stopped)return;
 stopPending=true;
 try{
  const result=await api('consent',{enabled:false,stopForCall:true});
  if(stopped)return;
  stopConfirmed=result?.consent?.[cfg.role]===false;
  if(stopConfirmed)$('captureStatus').textContent=t('web.transcriptionOff');
 }catch{ /* retry on an accepted poll, never restore capture on error */ }
 finally{stopPending=false;}
}
function requestTranscriptionStop(){
 if(stopped||stopRequested||!myConsent)return;
 stopRequested=true;
 stopCapture();NativeCall.stopTranscription?.();
 if(cfg.role==='patient')NativeCall.question?.('',-1);
 captureIndicator(true,false);
 $('captureStatus').textContent=t('web.transcriptionUnavailable');
 void withdrawCapture();
}
function observeCaptureScope(r){
 if(stopRequested){void withdrawCapture();return;}
 const active=cfg.transcription===true&&r.consent?.patient===true&&r.consent?.peer===true;
 if((captureEnabled&&!active)||captureEpoch!==r.captureEpoch){
  stopCapture();
  if(cfg.role==='patient')NativeCall.question?.('',-1);
 }
 captureEpoch=r.captureEpoch;
}
function stopCapture(){captureGeneration++;captureEnabled=false;queuedAudio=null;clearSamples();processor?.disconnect();audioSource?.disconnect();silentGain?.disconnect();audioContext?.close().catch(()=>{});processor=null;audioSource=null;audioContext=null;silentGain=null;}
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
 const token=captureGeneration;
 const audio=queuedAudio;queuedAudio=null;captureSending=true;
 try{await api('transcribe',{audio,language:cfg.recognitionLanguage,captureEpoch});if(captureEnabled&&token===captureGeneration)$('captureStatus').textContent=t('web.transcriptionActive');}
 catch{if(captureEnabled&&token===captureGeneration)$('captureStatus').textContent=t('web.transcriptionPartFailed');}
 finally{captureSending=false;if(captureEnabled)pumpAudio();}
}
async function startCapture(){
 if(stopped||audioContext||!stream?.getAudioTracks().length)return;
 const token=captureGeneration,context=audioContext=new AudioContext();
 await context.resume();
 if(stopped||!captureEnabled||token!==captureGeneration||audioContext!==context)return;
 audioSource=audioContext.createMediaStreamSource(stream);processor=audioContext.createScriptProcessor(4096,1,1);silentGain=audioContext.createGain();silentGain.gain.value=0;
 processor.onaudioprocess=e=>{
  if(token!==captureGeneration)return;
  if(!captureEnabled||stopped||microphoneGate.isHeld()||(remoteSound&&!remoteSound.paused)){clearSamples();return;}
  const data=new Float32Array(e.inputBuffer.getChannelData(0));samples.push(data);sampleCount+=data.length;
  if(sampleCount>=audioContext.sampleRate*7){const audio=wav16(samples,sampleCount,audioContext.sampleRate);clearSamples();if(audio){queuedAudio=audio;pumpAudio();}}

 };
 audioSource.connect(processor);processor.connect(silentGain);silentGain.connect(audioContext.destination);
}
async function captureState(r){
 if(stopped)return;
 if(stopRequested){void withdrawCapture();return;}
 if(!preferenceSent){
  await api('consent',{enabled:cfg.transcription===true});
  preferenceSent=true;
  // Only a subsequent poll can bind consent to the rows it authorizes.
  return;
 }
 const token=captureGeneration;
 myConsent=cfg.transcription===true&&r.consent?.[cfg.role]===true;
 const enabled=myConsent&&r.consent?.patient===true&&r.consent?.peer===true;
 captureIndicator(myConsent,myConsent);
 $('capture').textContent=t('web.transcriptionStop');
 if(enabled&&!captureEnabled)$('captureStatus').textContent=t('web.transcriptionActive');
 if(enabled&&!captureEnabled){captureEnabled=true;try{await startCapture();}catch{
  if(stopped||token!==captureGeneration)return;
  stopCapture();$('captureStatus').textContent=t('web.transcriptionUnavailable');return;
 }}
 else if(!enabled&&captureEnabled)stopCapture();
 if(stopped||token!==captureGeneration)return;
 if(!enabled)$('captureStatus').textContent=t(myConsent?'web.transcriptionPeerOff':'web.transcriptionOff');
 if(cfg.role==='patient'&&!enabled)NativeCall.question?.('',-1);
 for(const row of r.transcripts||[]){
  if(enabled&&cfg.role==='patient'&&row.source==='peer_microphone'&&row.seq>transcriptAfter&&typeof row.text==='string')
   NativeCall.question?.(row.text.length<=512?row.text:'',captureEpoch);
  transcriptAfter=Math.max(transcriptAfter,row.seq);
 }
 if(enabled&&cfg.role==='patient'&&transcriptAfter>lastReviewed&&Date.now()-lastReview>=300000&&!reviewSending){lastReview=Date.now();reviewSending=true;api('review',{after:lastReviewed,captureEpoch}).then(r=>{if(stopped||token!==captureGeneration)return;for(const row of r.rows||[])lastReviewed=Math.max(lastReviewed,row.seq);if(captureEnabled&&token===captureGeneration)$('captureStatus').textContent=t('web.reviewReady');}).catch(()=>{if(captureEnabled&&token===captureGeneration)$('captureStatus').textContent=t('web.reviewRetry');}).finally(()=>{reviewSending=false;});}
}

function recordCommunicatorText(text){if(captureEnabled&&cfg.role==='patient')api('selection',{text,captureEpoch}).catch(()=>{});}

let observationTrack=null;
function observationControl(label,observing){
 const control=$('observeLocal');
 observationTrack=null;
 if(!control)return;
 control.hidden=!label;
 control.textContent=label;
 control.classList.toggle('busy',!!observing);
 control.onclick=()=>NativeCall.observeLocal();
}
function observationVisible(){
 const el=$('observeLocal'),video=$('local');
 return !!(!stopped && cfg?.role==='patient' && cfg.camera && pc?.connectionState==='connected'
    && document.visibilityState==='visible' && el && !el.hidden && el.classList.contains('busy')
    && el.getClientRects().length && video?.getClientRects().length && stream && video.srcObject===stream
    && !video.paused && video.readyState>=2 && video.videoWidth && video.videoHeight);
}
function localObservationFrame(index){
 if(!observationVisible())return '';
 const tracks=stream.getVideoTracks(),track=tracks[0];
 if(tracks.length!==1 || track.readyState!=='live' || !track.enabled || track.muted ||
    track.getSettings?.().facingMode!=='user' || (index!==0 && observationTrack!==track))return '';
 observationTrack=track;
 const v=$('local'),out=document.createElement('canvas'),scale=Math.min(1,320/v.videoWidth,240/v.videoHeight);
 try {
   out.width=Math.max(1,Math.round(v.videoWidth*scale));out.height=Math.max(1,Math.round(v.videoHeight*scale));
   out.getContext('2d').drawImage(v,0,0,out.width,out.height);
   const uri=out.toDataURL('image/jpeg',0.65);
   return uri.startsWith('data:image/jpeg;base64,')?uri.slice(23):'';
 } finally {out.width=out.height=0;}
}
