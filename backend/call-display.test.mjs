import test from 'node:test';
import assert from 'node:assert/strict';
import {readFileSync} from 'node:fs';
import vm from 'node:vm';
import {webcrypto} from 'node:crypto';

test('recipient can hide both visual channels without suppressing speech',async()=>{
  const nodes=Object.fromEntries(['end','aac','symbol','label','remote','capture','captureStatus'].map(id=>[id,{style:{},textContent:'',src:''}]));
  let plays=0;
  const context=vm.createContext({document:{getElementById:id=>nodes[id]},URL:{createObjectURL:()=> 'blob:test',revokeObjectURL(){}},Blob,crypto:webcrypto,Uint8Array,Map,Promise,setTimeout,clearTimeout,Audio:class{play(){plays++;return Promise.resolve()}pause(){}}});
  vm.runInContext(readFileSync(new URL('../app/src/main/assets/calls/call-l10n.js',import.meta.url),'utf8')+'\nconst REHAB_TEST_UI = "sl";\n'+readFileSync(new URL('../app/src/main/assets/calls/call.js',import.meta.url),'utf8'),context);
  vm.runInContext("cfg={uiLanguage:REHAB_TEST_UI,id:'test',role:'peer',showSymbols:false};bind({});",context);
  await vm.runInContext("channel.onmessage({data:JSON.stringify({call:'test',seq:1,type:'label',text:'Boli me.'})})",context);
  await vm.runInContext("displayAsset('image',new Uint8Array([1]),'image')",context);
  assert.equal(nodes.symbol.src,'');assert.equal(nodes.label.textContent,'');assert.notEqual(nodes.aac.style.display,'flex');
  await vm.runInContext("displayAsset('audio',new Uint8Array([82,73]),'audio')",context);
  assert.equal(plays,1);
  vm.runInContext('cfg.showSymbols=true',context);
  await vm.runInContext("channel.onmessage({data:JSON.stringify({call:'test',seq:2,type:'label',text:'Boli me.'})})",context);
  assert.equal(nodes.label.textContent,'Boli me.');
});


test('automatic transcription honors persisted opt-out and has no modal confirmation',async()=>{
 const nodes=Object.fromEntries(['end','capture','captureStatus'].map(id=>[id,{textContent:''}]));
 const requests=[];
 const context=vm.createContext({document:{getElementById:id=>nodes[id]},Map,Promise,setTimeout,clearTimeout,NativeCall:{}});
 vm.runInContext(readFileSync(new URL('../app/src/main/assets/calls/call-l10n.js',import.meta.url),'utf8')+'\nconst REHAB_TEST_UI = "sl";\n'+readFileSync(new URL('../app/src/main/assets/calls/call.js',import.meta.url),'utf8'),context);
 context.requested=requests;
 vm.runInContext("cfg={uiLanguage:REHAB_TEST_UI,role:'patient',transcription:false};api=async(a,b)=>{requested.push(b.enabled);return {consent:{patient:b.enabled,peer:false}};};",context);
 await vm.runInContext('captureState({consent:{patient:false,peer:false}})',context);
 assert.deepEqual(requests,[false]);
 assert.equal(nodes.capture.onclick,undefined); // Call UI cannot enable the caregiver's setting.
 // Even an old affirmative poll cannot override this view's persisted opt-out.
 await vm.runInContext('captureState({consent:{patient:true,peer:true}})',context);
 assert.equal(nodes.capture.onclick,undefined);
 assert.equal(nodes.capture.hidden,true);
 assert.equal(vm.runInContext('captureEnabled',context),false);
 assert.deepEqual(requests,[false]);
 vm.runInContext('preferenceSent=false;cfg={uiLanguage:REHAB_TEST_UI,role:"patient",transcription:true};',context);
 await vm.runInContext('captureState({consent:{patient:false,peer:false}})',context);
 assert.deepEqual(requests,[false,true]);
});

function playbackFixture(){
 const nodes=Object.fromEntries(['end','aac','symbol','label','remote','capture','captureStatus'].map(id=>[id,{style:{},textContent:'',src:'',muted:false}]));
 const track={enabled:true},video={enabled:true},sounds=[],timers=new Map();let timerId=0;
 const tick=delay=>{for(const [id,t] of [...timers])if(t.delay===delay){timers.delete(id);t.f();}};
 const context=vm.createContext({document:{getElementById:id=>nodes[id]},URL:{createObjectURL:()=> 'blob:test',revokeObjectURL(){}},Blob,crypto:webcrypto,Uint8Array,Map,Promise,setTimeout:(f,delay)=>{timers.set(++timerId,{f,delay});return timerId;},clearTimeout:id=>timers.delete(id),Audio:class{constructor(){sounds.push(this)}play(){return Promise.resolve()}pause(){this.paused=true;}}});
 vm.runInContext(readFileSync(new URL('../app/src/main/assets/calls/call-l10n.js',import.meta.url),'utf8')+'\nconst REHAB_TEST_UI = "sl";\n'+readFileSync(new URL('../app/src/main/assets/calls/call.js',import.meta.url),'utf8'),context);
 context.track=track;context.video=video;vm.runInContext("cfg={uiLanguage:REHAB_TEST_UI,id:'test',role:'peer',microphone:true};stream={getAudioTracks:()=>[track],getVideoTracks:()=>[video]};",context);
 return {nodes,track,video,sounds,tick,run:s=>vm.runInContext(s,context)};
}

test('received AAC exclusively owns audio output, hides its icon on end and restores capture after output tail',async()=>{
 const {run,nodes,track,video,sounds,tick}=playbackFixture();
 await run("displayAsset('image',new Uint8Array([1]),'image',0)");
 await run("displayAsset('audio',new Uint8Array([82,73]),'audio',0)");
 assert.equal(track.enabled,false);assert.equal(nodes.remote.muted,true);assert.equal(video.enabled,true);
 sounds[0].onended();assert.equal(nodes.aac.style.display,'none');assert.equal(nodes.symbol.src,'');
 assert.equal(track.enabled,false);assert.equal(nodes.remote.muted,true);
 tick(250);assert.equal(track.enabled,true);assert.equal(nodes.remote.muted,false);
 await run("displayAsset('late-image',new Uint8Array([1]),'image',0)");assert.equal(nodes.aac.style.display,'none');
});

test('old audio completion and output-tail timers cannot clear or unmute a newer selection',async()=>{
 const {run,nodes,track,sounds,tick}=playbackFixture();
 await run("displayAsset('audio1',new Uint8Array([82,73]),'audio',0)");sounds[0].onended();
 await run("displayAsset('image2',new Uint8Array([1]),'image',1)");
 await run("displayAsset('audio2',new Uint8Array([82,73]),'audio',1)");
 tick(250);sounds[0].onended();assert.equal(track.enabled,false);assert.equal(nodes.remote.muted,true);assert.equal(nodes.aac.style.display,'flex');
 sounds[1].onended();tick(250);assert.equal(track.enabled,true);assert.equal(nodes.remote.muted,false);
});

test('audio failure and cancellation restore output without overriding manual microphone mute',async()=>{
 const {run,nodes,track,sounds,tick}=playbackFixture();
 run('cfg.microphone=false');await run("displayAsset('audio',new Uint8Array([82,73]),'audio',0)");
 sounds[0].onerror();tick(250);assert.equal(track.enabled,false);assert.equal(nodes.remote.muted,false);
 await run("displayAsset('audio2',new Uint8Array([82,73]),'audio',1)");run('stopRemoteSpeech();clearRemoteSymbol()');
 assert.equal(sounds[1].paused,true);tick(250);assert.equal(nodes.remote.muted,false);assert.equal(track.enabled,false);assert.equal(nodes.aac.style.display,'none');
});

test('a missing audio transfer restores output after a bounded timeout and keeps a pre-existing mute',()=>{
 const {run,nodes,tick}=playbackFixture();run('awaitingRemoteAudio(0)');assert.equal(nodes.remote.muted,true);
 tick(15000);tick(250);assert.equal(nodes.remote.muted,false);
 nodes.remote.muted=true;run('awaitingRemoteAudio(0)');tick(15000);tick(250);assert.equal(nodes.remote.muted,true);
});
