import test from 'node:test';
import assert from 'node:assert/strict';
import vm from 'node:vm';
import {readFileSync} from 'node:fs';
const code=readFileSync(new URL('../app/src/main/assets/calls/call.js',import.meta.url),'utf8');
function fixture(){
 const events=[],nodes=Object.fromEntries(['end','local','remote','status','capture','captureStatus'].map(id=>[id,{textContent:'',srcObject:null,play:async()=>{},style:{}}]));
 const c=vm.createContext({document:{getElementById:id=>nodes[id],documentElement:{}},NativeCall:{diagnostic:(n,s)=>events.push([n,JSON.parse(s)]),ended(){}},Map,Promise,Date,setTimeout:()=>1,clearTimeout(){},setInterval:()=>1,clearInterval(){},URL:{revokeObjectURL(){}},navigator:{mediaDevices:{}},MediaStream:class{getTracks(){return []}addTrack(){}},events});
 vm.runInContext(code,c);vm.runInContext("cfg={id:'call',role:'peer',caller:'patient',microphone:true,camera:true,transcription:false};setupAt=Date.now();",c);
 return {c,events,nodes,run:s=>vm.runInContext(s,c)};
}
test('AAC microphone gate restores capture after interruption without enabling a disabled microphone',()=>{
 const {run,events}=fixture();run("track={enabled:true};stream={getAudioTracks:()=>[track]};localSpeech(true)");
 assert.equal(run('track.enabled'),false);run('localSpeech(false)');assert.equal(run('track.enabled'),true);
 run('cfg.microphone=false;localSpeech(true);localSpeech(false)');assert.equal(run('track.enabled'),false);
 assert(events.filter(([e])=>e==='AAC_MIC_GATE').length===4);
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
