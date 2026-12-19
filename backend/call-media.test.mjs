import test from 'node:test';
import assert from 'node:assert/strict';
import vm from 'node:vm';
import {readFileSync} from 'node:fs';
const code=readFileSync(new URL('../app/src/main/assets/calls/call-l10n.js',import.meta.url),'utf8')+'\nconst REHAB_TEST_UI = "sl";\n'+readFileSync(new URL('../app/src/main/assets/calls/call.js',import.meta.url),'utf8');
function fixture(){
 const timers=new Map();let timerId=0;
 const tick=delay=>{for(const [id,t] of [...timers])if(t.delay===delay){timers.delete(id);t.f();}};
 const events=[],nodes=Object.fromEntries(['end','local','remote','status','captureBar','capture','captureStatus','aac','label','symbol'].map(id=>[id,{textContent:'',srcObject:null,play:async()=>{},style:{}}]));
 const c=vm.createContext({document:{getElementById:id=>nodes[id],documentElement:{}},NativeCall:{diagnostic:(n,s)=>events.push([n,JSON.parse(s)]),speechGateReady:(token,allowed)=>events.push(['ACK',{token,allowed}]),ended(){}},Map,Promise,Date,setTimeout:(f,delay)=>{timers.set(++timerId,{f,delay});return timerId;},clearTimeout:id=>timers.delete(id),setInterval:()=>1,clearInterval(){},URL:{revokeObjectURL(){}},navigator:{mediaDevices:{}},MediaStream:class{getTracks(){return []}addTrack(){}},events});
 vm.runInContext(code,c);vm.runInContext("cfg={uiLanguage:REHAB_TEST_UI,id:'call',role:'peer',caller:'patient',microphone:true,camera:true,transcription:false};setupAt=Date.now();",c);
 return {c,events,nodes,tick,run:s=>vm.runInContext(s,c)};
}
test('AAC microphone gate restores capture after interruption without enabling a disabled microphone',()=>{
 const {run,events,tick}=fixture();run("track={enabled:true};stream={getAudioTracks:()=>[track]};prepareNativeSpeech(1)");
 assert.equal(run('track.enabled'),false);run('releaseNativeSpeech(1)');assert.equal(run('track.enabled'),false);tick(250);assert.equal(run('track.enabled'),true);
 run('cfg.microphone=false;prepareNativeSpeech(2);releaseNativeSpeech(2)');assert.equal(run('track.enabled'),false);
 assert.deepEqual(events.filter(([e])=>e==='ACK').map(([,d])=>d.allowed),[true,true]);
});

test('stale release and stale prepare cannot reopen or close a newer microphone lease',()=>{
 const {run,events,tick}=fixture();run("track={enabled:true};stream={getAudioTracks:()=>[track]};prepareNativeSpeech(1);prepareNativeSpeech(2);releaseNativeSpeech(1)");
 assert.equal(run('track.enabled'),false);run('releaseNativeSpeech(2);prepareNativeSpeech(1);prepareNativeSpeech(2)');
 assert.equal(run('track.enabled'),false);assert.equal(events.at(-1)[1].allowed,false);tick(250);assert.equal(run('track.enabled'),true);
});

test('native and received speech have independent leases and do not touch video',()=>{
 const {run,tick}=fixture();run("track={enabled:true};video={enabled:true};stream={getAudioTracks:()=>[track],getVideoTracks:()=>[video]};prepareNativeSpeech(1);microphoneGate.hold('remote',1);releaseNativeSpeech(1)");
 assert.equal(run('track.enabled'),false);assert.equal(run('video.enabled'),true);
 run("microphoneGate.release('remote',1)");tick(250);assert.equal(run('track.enabled'),true);
});

test('late microphone acquisition inherits an existing lease; shutdown never re-enables it',()=>{
 const {run,tick}=fixture();run("prepareNativeSpeech(1);track={enabled:true};stream={getAudioTracks:()=>[track]};microphoneGate.refresh()");
 assert.equal(run('track.enabled'),false);run('stopped=true;releaseNativeSpeech(1)');tick(250);assert.equal(run('track.enabled'),false);
});

test('failed capture mute is not acknowledged as ready for native playback',()=>{
 const {run,events}=fixture();run("track={get enabled(){return true},set enabled(v){throw Error('unavailable')}};stream={getAudioTracks:()=>[track]};prepareNativeSpeech(1)");
 assert.equal(events.at(-1)[1].allowed,false);
});

test('permanent microphone startup failure terminates once, before ICE and without repeated acquisition',async()=>{
 const {run,events}=fixture();run("attempts=0;requests=[];api=async(a)=>{requests.push(a);return {id:'call',state:'accepted',events:[]}};navigator.mediaDevices.getUserMedia=async()=>{attempts++;throw Object.assign(Error('private content must never be logged'),{name:'NotReadableError'})};");
 await run('poll()');await run('poll()');assert.equal(run('attempts'),1);assert.equal(run('stopped'),true);assert.equal(run("requests.includes('ice')"),false);
 assert(events.some(([e,d])=>e==='TERMINAL_ERROR'&&d.error==='NotReadableError'));assert(!JSON.stringify(events).includes('private content'));
});
test('late media acquisition after hangup is released and cannot create a peer connection',async()=>{
 const {run}=fixture();run("released=0;created=0;navigator.mediaDevices.getUserMedia=()=>new Promise(r=>resolveMedia=r);RTCPeerConnection=class{constructor(){created++}};api=async()=>({iceServers:[]});work=media();shutdown();resolveMedia({getTracks:()=>[{stop(){released++}}]});");
 await run('work');assert.equal(run('released'),1);assert.equal(run('created'),0);
});
test('hung transcription consent cannot delay SDP answer or polling',async()=>{
 const {run}=fixture();run("sent=[];started=true;media=async()=>{};pc={connectionState:'connected',signalingState:'stable',remoteDescription:null,setRemoteDescription:async x=>{pc.remoteDescription=x},createAnswer:async()=>({type:'answer',sdp:'synthetic'}),setLocalDescription:async x=>{pc.localDescription=x}};captureState=()=>new Promise(()=>{});api=async(a,b)=>{if(a==='poll')return {id:'call',state:'accepted',events:[{seq:1,kind:'offer',payload:{type:'offer',sdp:'synthetic',generation:1}}]};sent.push(b.kind);return {}};");
 await run('poll()');assert.equal(run("sent.includes('answer')"),true);assert.equal(run('after'),1);assert.equal(run('busy'),false);assert.equal(run('captureUpdating'),true);
});
test('recovery is bounded and closes old resources at the retry limit',async()=>{
 const {run}=fixture();run("started=true;closed=0;released=0;requests=[];stream={getTracks:()=>[{stop(){released++}}]};pc={close(){closed++}};api=async(a,b)=>{requests.push(a);return {}};");
 for(let i=0;i<5;i++){run('lastRestart=0');await run('networkChanged()');}
 assert.equal(run('retries'),3);assert.equal(run('stopped'),true);assert.equal(run('closed'),1);assert.equal(run('released'),1);assert.equal(run("requests.filter(a=>a==='signal').length"),3);
});
test('stale SDP answer from a previous ICE generation cannot replace the current one',async()=>{
 const {run}=fixture();run("generation=2;started=true;media=async()=>{};applied=0;pc={connectionState:'connecting',signalingState:'have-local-offer',setRemoteDescription:async()=>{applied++}};api=async()=>({id:'call',state:'accepted',events:[{seq:4,kind:'answer',payload:{generation:1,sdp:'old',type:'answer'}}]});");
 await run('poll()');assert.equal(run('applied'),0);assert.equal(run('after'),4);
});
test('events for another call are rejected before media acquisition',async()=>{
 const {run}=fixture();run("created=0;media=async()=>{created++};api=async()=>({id:'other',state:'accepted'});");await run('poll()');assert.equal(run('created'),0);assert.equal(run('stopped'),true);
});

test('old ICE generations and mismatched ufrags are discarded; future generations wait',async()=>{
 const {run}=fixture();run("generation=2;added=[];pc={remoteDescription:{sdp:'a=ice-ufrag:new\\r\\n'},addIceCandidate:async c=>added.push(c)}");
 await run("candidate({generation:1,usernameFragment:'old'})");await run("candidate({generation:2,usernameFragment:'old'})");
 await run("candidate({generation:3,usernameFragment:'future'})");await run("candidate({generation:2,usernameFragment:'new'})");
 assert.equal(run('added.length'),1);assert.equal(run('ice.length'),1);
});

test('cancel bypasses slow cache and prevents a stale cached utterance from playing',async()=>{
 const {run}=fixture();run("played=[];digest=async()=> 'a'.repeat(64);cacheAsset=()=>new Promise(r=>resolveCache=r);displayAsset=async(...a)=>played.push(a);dc={send(){}};bind(dc);dc.onmessage({data:JSON.stringify({call:'call',seq:1,type:'begin',kind:'audio',bytes:1,hash:'a'.repeat(64),request:1,generation:0})})");
 await new Promise(r=>setImmediate(r));run("dc.onmessage({data:JSON.stringify({call:'call',seq:2,type:'cancel',generation:1})});resolveCache({bytes:new Uint8Array([1])})");
 await new Promise(r=>setImmediate(r));assert.equal(run('played.length'),0);assert.equal(run('incoming'),null);
});

test('ordered receive queue retains chunks arriving during asynchronous cache lookup',async()=>{
 const {run}=fixture();run("atob=s=>s==='AQ=='?'\\x01':'';played=[];digest=async()=> 'a'.repeat(64);cacheAsset=(h,b)=>b?Promise.resolve():new Promise(r=>resolveCache=r);displayAsset=async(...a)=>played.push(a);dc={send(){}};bind(dc);messages=[{type:'begin',kind:'audio',bytes:1,hash:'a'.repeat(64),request:1,generation:0},{type:'chunk',data:'AQ==',request:1,generation:0},{type:'finish',request:1,generation:0}];messages.forEach((m,i)=>dc.onmessage({data:JSON.stringify({...m,call:'call',seq:i+1})}))");
 await new Promise(r=>setImmediate(r));run('resolveCache(null)');await new Promise(r=>setImmediate(r));assert.equal(run('played.length'),1);
});

test('transcription sample filter uses the same acknowledged microphone leases',()=>{
 const {run,tick}=fixture();assert.equal(run('microphoneGate.isHeld()'),false);run('prepareNativeSpeech(1)');assert.equal(run('microphoneGate.isHeld()'),true);run('releaseNativeSpeech(1)');assert.equal(run('microphoneGate.isHeld()'),true);tick(250);assert.equal(run('microphoneGate.isHeld()'),false);
});

test('a pending output tail cannot reopen a newer speech lease or a manually disabled microphone',()=>{
 const {run,tick}=fixture();run("track={enabled:true};stream={getAudioTracks:()=>[track]};prepareNativeSpeech(1);releaseNativeSpeech(1);prepareNativeSpeech(2)");
 tick(250);assert.equal(run('track.enabled'),false);
 run('cfg.microphone=false;releaseNativeSpeech(2)');tick(250);assert.equal(run('track.enabled'),false);
});

function pcmFixture(samples,channels=1,junk=false){
 const extra=junk?10:0,b=new Uint8Array(44+extra+samples.length*2),v=new DataView(b.buffer);
 const tag=(p,s)=>{for(let i=0;i<s.length;i++)b[p+i]=s.charCodeAt(i);};
 tag(0,'RIFF');v.setUint32(4,b.length-8,true);tag(8,'WAVEfmt ');v.setUint32(16,16,true);
 v.setUint16(20,1,true);v.setUint16(22,channels,true);v.setUint32(24,16000,true);v.setUint32(28,32000*channels,true);v.setUint16(32,channels*2,true);v.setUint16(34,16,true);
 if(junk){tag(36,'JUNK');v.setUint32(40,1,true);b[44]=123;}
 tag(36+extra,'data');v.setUint32(40+extra,samples.length*2,true);samples.forEach((n,i)=>v.setInt16(44+extra+2*i,n,true));return b;
}
test('received PCM diagnostics measure exact samples without changing the source or exposing content',async()=>{
 const f=fixture(),b=pcmFixture([-16384,16384,-16384,16384],1,true),before=b.slice();f.c.pcm=b;
 const levels=JSON.parse(JSON.stringify(await f.run('pcm16Levels(pcm,()=>true,async()=>{})')));
 assert.deepEqual(levels,{sampleRate:16000,channels:1,samples:4,ms:0,peakPpm:500000,rmsPpm:500000,dcPpm:0,clippedSamples:0});assert.deepEqual(b,before);
 assert(!('bytes' in levels));assert(!('hash' in levels));assert(!('text' in levels));
});
test('PCM diagnostics retain per-channel DC and distinguish full scale from normal peaks',async()=>{
 const f=fixture();f.c.pcm=pcmFixture([32767,-32768,32767,-32768],2);
 const levels=await f.run('pcm16Levels(pcm,()=>true,async()=>{})');
 assert.equal(levels.clippedSamples,4);assert.equal(levels.peakPpm,1000000);assert.equal(levels.dcPpm,1000000);assert.equal(levels.channels,2);
});
test('PCM diagnostics reject malformed chunks, unsupported encoding and oversized assets',async()=>{
 const f=fixture(),valid=pcmFixture([1,2]);
 const truncated=valid.slice(0,-1),format=valid.slice(),align=valid.slice(),hugeChunk=valid.slice(),trailer=valid.slice();
 new DataView(format.buffer).setUint16(20,3,true);new DataView(align.buffer).setUint16(32,4,true);new DataView(hugeChunk.buffer).setUint32(40,0xffffffff,true);new DataView(trailer.buffer).setUint32(4,37,true);
 for(const b of [truncated,format,align,hugeChunk,trailer,new Uint8Array(8*1024*1024+1)]){f.c.pcm=b;assert.equal(await f.run('pcm16Levels(pcm,()=>true,async()=>{})'),null);}
});
test('PCM diagnostics yield bounded work and abandon stale playback analysis',async()=>{
 const f=fixture();f.c.pcm=pcmFixture(new Array(70000).fill(100));
 const result=await f.run('analysisCurrent=true;analysisBatches=0;pcm16Levels(pcm,()=>analysisCurrent,async()=>{analysisBatches++;analysisCurrent=false})');
 assert.equal(result,null);assert.equal(f.run('analysisBatches'),1);
});
function audioFixture(){
 const f=fixture();f.c.Blob=Blob;f.c.URL.createObjectURL=()=> 'blob:synthetic';
 f.c.Audio=class{volume=1;playbackRate=1;error={code:3};async play(){}pause(){}};
 f.run('track={enabled:true};stream={getAudioTracks:()=>[track]};');return f;
}

test('received speech uses the tablet playback factor once and preserves pitch',async()=>{
 for(const rate of [0.75,1,1.25]){
  const f=audioFixture();f.c.pcm=pcmFixture([1,2]);
  await f.run(`displayAsset('synthetic',pcm,'audio',1,${rate})`);
  assert.equal(f.run('remoteSound.playbackRate'),rate);
  assert.equal(f.run('remoteSound.preservesPitch'),true);
  assert.equal(f.run('track.enabled'),false);
  f.run('remoteSound.onended()');f.tick(250);assert.equal(f.run('track.enabled'),true);
 }
});

test('invalid playback metadata cannot start or hold remote audio',async()=>{
 for(const rate of [0,-1,4.1,NaN,Infinity,'0.75']){
  const f=audioFixture();f.c.pcm=pcmFixture([1,2]);f.c.invalidRate=rate;
  await f.run("displayAsset('synthetic',pcm,'audio',1,invalidRate)");
  assert.equal(f.run('remoteSound'),null);assert.equal(f.run('track.enabled'),true);
  assert.equal(f.events.filter(([e])=>e==='REMOTE_AAC_STARTED').length,0);
 }
});
test('decoder error restores audio and clears the icon without reporting successful completion',async()=>{
 const f=audioFixture();f.c.pcm=pcmFixture([1,2]);await f.run("displayAsset('synthetic',pcm,'audio',1)");
 f.run('remoteSound.onerror()');assert.equal(f.nodes.aac.style.display,'none');assert.equal(f.nodes.remote.muted,true);f.tick(250);
 assert.equal(f.run('track.enabled'),true);assert.equal(f.nodes.remote.muted,false);
 assert.equal(f.events.filter(([e])=>e==='REMOTE_AUDIO_FAILED').length,1);assert.equal(f.events.filter(([e])=>e==='REMOTE_AAC_FINISHED').length,0);
 assert(f.events.some(([e,d])=>e==='AAC_OUTPUT_RESTORED'&&d.audio&&d.local));
});
test('a late successful play promise after cancellation cannot log a new active utterance',async()=>{
 const f=audioFixture();f.c.Audio=class{play(){return new Promise(r=>f.c.finishPlay=r);}pause(){}};f.c.pcm=pcmFixture([1,2]);
 const work=f.run("displayAsset('synthetic',pcm,'audio',1)");f.run('stopRemoteSpeech();finishPlay()');await work;
 assert.equal(f.events.filter(([e])=>e==='REMOTE_AAC_STARTED').length,0);
});

test('duplicate received audio for one patient selection is never spoken twice',async()=>{
 const f=audioFixture();f.c.pcm=pcmFixture([1,2]);await f.run("displayAsset('synthetic',pcm,'audio',1)");
 await f.run("displayAsset('synthetic',pcm,'audio',1)");assert.equal(f.events.filter(([e])=>e==='REMOTE_AAC_STARTED').length,1);
 f.run('remoteSound.onended()');await f.run("displayAsset('synthetic',pcm,'audio',1)");assert.equal(f.events.filter(([e])=>e==='REMOTE_AAC_STARTED').length,1);
 await f.run("displayAsset('synthetic',pcm,'audio',2)");assert.equal(f.events.filter(([e])=>e==='REMOTE_AAC_STARTED').length,2);
});

test('old data channel cannot submit a late language preference to the current call',()=>{
 const {run}=fixture();run("cfg.role='patient';let changes=0;NativeCall.peerLanguage=()=>changes++;let first={send(){}},second={send(){}};bind(first);bind(second);first.onmessage({data:JSON.stringify({call:'call',type:'heardLanguage',version:2,language:'uk',heardEpoch:99})})");
 assert.equal(run('changes'),0);assert.equal(run('peerHeardEpoch'),0);
});

test('A rejected early candidate must not block an answer or keep replaying the same poll',async()=>{
 const {run,events}=fixture();
 run(`started=true;generation=1;let received=[];pc={remoteDescription:{sdp:'previous'},connectionState:'checking',
    signalingState:'have-local-offer',addIceCandidate:async c=>{if(c.candidate==='bad')throw Object.assign(Error(),{name:'OperationError'});received.push(c.candidate)},
    setRemoteDescription:async d=>{pc.remoteDescription=d;pc.signalingState='stable'}};
    api=async()=>({id:'call',state:'accepted',events:[
      {seq:1,kind:'ice',payload:{generation:1,candidate:'bad'}},
      {seq:2,kind:'answer',payload:{generation:1,sdp:'fresh'}},
      {seq:3,kind:'ice',payload:{generation:1,candidate:'working'}}]})`);
 await run('poll()');await run('poll()');
 assert.equal(run('after'),3);
 assert.equal(run('pc.remoteDescription.sdp'),'fresh');
 assert.equal(run("received.join()"),'working');
 assert.equal(events.filter(([e])=>e==='ICE_REJECTED').length,1);
});

test('cold launch: answer arriving on the 10s boundary still completes the original negotiation',async()=>{
 const {run}=fixture();
 run(`started=true;generation=1;failedAt=100000;awaitingAnswerSince=100000;
 pc={signalingState:'have-local-offer',setRemoteDescription:async d=>{pc.remoteDescription=d;pc.signalingState='stable'}};
 api=async()=>({id:'call',state:'accepted',events:[{seq:1,kind:'answer',payload:{sdp:'ok',generation:1}}]})`);
 assert.equal(run("restartDue(110000)"),false);
 assert.equal(run("restartDue(125000)"),true);
 assert.equal(run("busy=true;restartDue(125000)"),false);
 await run('busy=false;poll()');
 assert.equal(run('awaitingAnswerSince'),0);assert.equal(run('after'),1);assert.equal(run('generation'),1);
});
test('a rejected SDP does not starve a valid later generation or leak private contents',async()=>{
 const {run,events}=fixture();
 run(`started=true;pc={signalingState:'stable',setRemoteDescription:async d=>{if(d.sdp==='bad')throw Error('private data');pc.remoteDescription=d},
 createAnswer:async()=>({type:'answer',sdp:'safe'}),setLocalDescription:async d=>pc.localDescription=d};
 api=async()=>({id:'call',state:'accepted',events:[{seq:1,kind:'offer',payload:{generation:1,sdp:'bad'}},{seq:2,kind:'offer',payload:{generation:2,sdp:'good'}}]})`);
 await run('poll()');assert.equal(run('after'),2);assert.equal(run('generation'),2);
 assert(events.some(([e])=>e==='SIGNAL_REJECTED'));assert(!JSON.stringify(events).includes('private data'));
});

test('slow ICE refresh spends one attempt despite overlapping watchdog and interface notifications',async()=>{
 const {run}=fixture();
 run("started=true;signals=0;configs=[];pc={setConfiguration:c=>configs.push(c.iceTransportPolicy)};api=a=>a==='ice'?new Promise(r=>resolveIce=r):++signals");
 const first=run('networkChanged()');
 for(let i=0;i<5;i++)await run('lastRestart=0;networkChanged()');
 assert.equal(run('retries'),1);assert.equal(run('stopped'),false);
 run("resolveIce({iceServers:[],iceTransportPolicy:'relay'})");await first;
 assert.equal(run("configs.join()"),'relay');assert.equal(run('signals'),1);
 await run("lastRestart=0;api=async a=>{if(a==='ice')throw Error('offline');signals++};networkChanged()");
 assert.equal(run("configs.length"),1);assert.equal(run('signals'),2);
});
test('late TURN refresh cannot configure a successor, restart a recovered link or signal after hangup',async()=>{
 for(const end of ["pc={setConfiguration(){writes++}}","pc.connectionState='connected';connected()","shutdown()"]){
  const {run}=fixture();
  run("started=true;writes=0;pc={connectionState:'failed',close(){},setConfiguration(){writes++}};api=a=>a==='ice'?new Promise(r=>resolveIce=r):++writes");
  const pending=run("networkChanged()");
  run(end+";resolveIce({iceServers:[]})");await pending;
  assert.equal(run("writes"),0);assert.equal(run('refreshing'),false);
 }
});
test('an SDP operation resolving after hangup cannot publish or restart the session',async()=>{
 for(const stage of ['rollback','create','set']){
  const {run,c}=fixture();c.stage=stage;
  run("calls=0;started=true;api=async()=>calls++;late=()=>new Promise(r=>finish=r);pc={signalingState:stage==='rollback'?'have-local-offer':'stable',close(){},createOffer:()=>stage==='create'?late():{},setLocalDescription:()=>late(),localDescription:{type:'offer',sdp:'synthetic'}}");
  const pending=run("offer()");await new Promise(resolve=>setImmediate(resolve));
  run("shutdown();finish({})");await pending;
  assert.equal(run('calls'),0);assert.equal(run("negotiating"),false);
 }
});

test('a later poll cancels pending capture startup before questions and review, without stopping video',async()=>{
 const {run,events}=fixture();
 run(`cfg.role='patient';cfg.transcription=true;preferenceSent=true;NativeCall.question=q=>events.push(q);
 stream={getAudioTracks:()=>[{}],getTracks:()=>[{stop(){events.push('video stopped')}}]};
 api=async action=>{events.push(action);return {}};
 AudioContext=class{resume(){return new Promise(f=>{resumeAudio=f})}close(){return Promise.resolve()}
 createMediaStreamSource(){events.push('old source')}};
 old={captureEpoch:2,consent:{patient:true,peer:true},transcripts:[{seq:1,source:'peer_microphone',text:'stale'}]};
 observeCaptureScope(old);launch=captureState(old);
 observeCaptureScope({captureEpoch:3,consent:{patient:true,peer:false}});resumeAudio();void 0`);
 await run('launch');
 assert.equal(run('captureEnabled'),false);assert.equal(run('audioContext'),null);
 assert.equal(run('transcriptAfter'),0);assert.deepEqual(events.filter(Boolean),[]);
});
test('grant response cannot authorize text delivered before the grant',async()=>{
 const {run,events}=fixture();
 await run(`cfg.role='patient';NativeCall.question=q=>events.push(q);
 api=async()=>({consent:{patient:true,peer:true}});
 captureState({consent:{},transcripts:[{seq:1,source:'peer_microphone',text:'old'}]})`);
 assert.equal(run('preferenceSent'),true);assert.equal(run('captureEnabled'),false);
 assert.equal(run('transcriptAfter'),0);assert.deepEqual(events,[]);
});
test('a finished review cannot alter a later consent session',async()=>{
 const {run,nodes}=fixture();
 await run(`cfg.role='patient';cfg.transcription=true;preferenceSent=true;captureEpoch=2;captureEnabled=true;transcriptAfter=2;
 api=()=>new Promise(resolve=>{finish=resolve});
 captureState({captureEpoch:2,consent:{patient:true,peer:true}})`);
 run(`observeCaptureScope({captureEpoch:4,consent:{patient:true,peer:true}});captureEnabled=true;
 finish({rows:[{seq:2}]})`);
 await new Promise(resolve=>setImmediate(resolve));
 assert.equal(run('lastReviewed'),0);assert.equal(nodes.captureStatus.textContent,'');
});

test('visible stop is immediate, retries a lost reply and never restarts from a stale poll',async()=>{
 const {run,nodes,events}=fixture();
 await run(`cfg.role='patient';cfg.transcription=true;preferenceSent=true;captureEpoch=2;
 NativeCall.stopTranscription=()=>events.push('stop');
 NativeCall.question=q=>events.push(q);
 count=0;api=async(action,body)=>{if(!body.stopForCall||body.enabled)throw Error('wrong request');
 if(++count===1)throw Error('temporarily offline');return {consent:{patient:false,peer:false}}};
 allowed={captureEpoch:2,consent:{patient:true,peer:true}};
 captureState(allowed)`);
 assert.equal(nodes.captureBar.hidden,false);assert.equal(nodes.capture.hidden,false);
 nodes.capture.onclick();
 assert.equal(run('captureEnabled'),false);assert.equal(nodes.capture.hidden,true);
 await new Promise(resolve=>setImmediate(resolve));
 await run(`captureState({...allowed,transcripts:[{seq:1,source:'peer_microphone',text:'old'}]})`);
 assert.equal(run('stopConfirmed'),true);
 await run('captureState(allowed)');
 assert.equal(run('count'),2);assert.equal(run('captureEnabled'),false);
 assert.deepEqual(events.filter(Boolean),['stop']);assert.equal(run('stopped'),false);
});

test('observation needs visible patient control and the same live local front track throughout',()=>{
 const {run,nodes,c}=fixture(),seen=[];
 c.document.visibilityState='visible';
 c.document.createElement=()=>({getContext:()=>({drawImage:(...a)=>seen.push(a)}),toDataURL:()=>'data:image/jpeg;base64,/9j/fixture'});
 nodes.observeLocal={classList:{contains:()=>true},getClientRects:()=>[1]};
 run("pc={connectionState:'connected'};track={readyState:'live',enabled:true,muted:false,getSettings:()=>({facingMode:'user'})};stream={getVideoTracks:()=>[track]}");
 Object.assign(nodes.local,{srcObject:run('stream'),getClientRects:()=>[1],videoWidth:640,videoHeight:480,readyState:2,paused:false});
 assert.equal(run('localObservationFrame(0)'),'');
 assert.equal(run("cfg.role='patient';localObservationFrame(0)"),'/9j/fixture');
 assert.deepEqual(seen,[[nodes.local,0,0,320,240]]);
 for(const change of ["track={...track}","track.muted=true","track.enabled=false","track.getSettings=()=>({facingMode:'environment'})",
 "document.visibilityState='hidden'","document.getElementById('local').srcObject={}","pc.connectionState='closed'"]){
   run(change);assert.equal(run('localObservationFrame(1)'),'');assert.equal(run('localObservationFrame(0)'),change==='track={...track}'?'/9j/fixture':'');
   run("track.muted=false; track.enabled=true; track.getSettings=()=>({facingMode:'user'});document.visibilityState='visible';document.getElementById('local').srcObject=stream");
 }
 assert.equal(seen.length,2);
});
