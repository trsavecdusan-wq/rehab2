import test from 'node:test';
import assert from 'node:assert/strict';
import {readFileSync} from 'node:fs';
import vm from 'node:vm';
import {webcrypto} from 'node:crypto';

test('recipient can hide both visual channels without suppressing speech',async()=>{
  const nodes=Object.fromEntries(['end','aac','symbol','label','remote','capture','captureStatus'].map(id=>[id,{style:{},textContent:'',src:''}]));
  let plays=0;
  const context=vm.createContext({document:{getElementById:id=>nodes[id]},URL:{createObjectURL:()=> 'blob:test',revokeObjectURL(){}},Blob,crypto:webcrypto,Uint8Array,Map,Promise,setTimeout,clearTimeout,Audio:class{play(){plays++;return Promise.resolve()}pause(){}}});
  vm.runInContext(readFileSync(new URL('../app/src/main/assets/calls/call.js',import.meta.url),'utf8'),context);
  vm.runInContext("cfg={id:'test',role:'peer',showSymbols:false};bind({});",context);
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
 vm.runInContext(readFileSync(new URL('../app/src/main/assets/calls/call.js',import.meta.url),'utf8'),context);
 context.requested=requests;
 vm.runInContext("cfg={role:'patient',transcription:false};api=async(a,b)=>{requested.push(b.enabled);return {consent:{patient:b.enabled,peer:false}};};",context);
 await vm.runInContext('captureState({consent:{patient:false,peer:false}})',context);
 assert.deepEqual(requests,[false]);
 assert.equal(nodes.capture.onclick,undefined); // Call UI cannot enable the caregiver's setting.
 vm.runInContext('preferenceSent=false;cfg={role:"patient",transcription:true};',context);
 await vm.runInContext('captureState({consent:{patient:false,peer:false}})',context);
 assert.deepEqual(requests,[false,true]);
});

test('icon speech mutes only the local microphone and restores it on end or failure',async()=>{
 const nodes=Object.fromEntries(['end','aac','symbol','label','remote','capture','captureStatus'].map(id=>[id,{style:{},textContent:'',src:'',muted:false}]));
 const track={enabled:true};let sound;
 const context=vm.createContext({document:{getElementById:id=>nodes[id]},URL:{createObjectURL:()=> 'blob:test',revokeObjectURL(){}},Blob,crypto:webcrypto,Uint8Array,Map,Promise,setTimeout,clearTimeout,Audio:class{constructor(){sound=this}play(){return Promise.resolve()}pause(){}}});
 vm.runInContext(readFileSync(new URL('../app/src/main/assets/calls/call.js',import.meta.url),'utf8'),context);
 context.track=track;vm.runInContext("cfg={id:'test',role:'peer',microphone:true};stream={getAudioTracks:()=>[track]};",context);
 await vm.runInContext("displayAsset('audio',new Uint8Array([82,73]),'audio')",context);
 assert.equal(track.enabled,false);assert.equal(nodes.remote.muted,false);
 sound.onended();assert.equal(track.enabled,true);
 await vm.runInContext("displayAsset('audio',new Uint8Array([82,73]),'audio')",context);sound.onerror();assert.equal(track.enabled,true);
 vm.runInContext('cfg.microphone=false',context);await vm.runInContext("displayAsset('audio',new Uint8Array([82,73]),'audio')",context);sound.onended();assert.equal(track.enabled,false);
});
