import test from 'node:test';
import assert from 'node:assert/strict';
import vm from 'node:vm';
import {readFileSync} from 'node:fs';
const code=readFileSync(new URL('../app/src/main/assets/calls/call.js',import.meta.url),'utf8');
function fixture(){
 const timers=new Map();let timerId=0;
 const tick=delay=>{for(const [id,t] of [...timers])if(t.delay===delay){timers.delete(id);t.f();}};
 const events=[],nodes=Object.fromEntries(['end','local','remote','status','capture','captureStatus','aac','label','symbol'].map(id=>[id,{textContent:'',srcObject:null,play:async()=>{},style:{}}]));
 const c=vm.createContext({document:{getElementById:id=>nodes[id],documentElement:{}},NativeCall:{diagnostic:(n,s)=>events.push([n,JSON.parse(s)]),speechGateReady:(token,allowed)=>events.push(['ACK',{token,allowed}]),ended(){}},Map,Promise,Date,setTimeout:(f,delay)=>{timers.set(++timerId,{f,delay});return timerId;},clearTimeout:id=>timers.delete(id),setInterval:()=>1,clearInterval(){},URL:{revokeObjectURL(){}},navigator:{mediaDevices:{}},MediaStream:class{getTracks(){return []}addTrack(){}},events});
 vm.runInContext(code,c);vm.runInContext("cfg={id:'call',role:'peer',caller:'patient',microphone:true,camera:true,transcription:false};setupAt=Date.now();",c);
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
