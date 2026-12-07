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
