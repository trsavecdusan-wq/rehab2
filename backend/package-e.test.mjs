import test from 'node:test';
import assert from 'node:assert/strict';
import {createCalls} from './call-test-fixture.mjs';
import {createHash} from 'node:crypto';
import {readFileSync} from 'node:fs';
import vm from 'node:vm';

test('call language is session-scoped, idempotent and authorized; portraits are not public URLs',async()=>{
 let record={contacts:{}};const api=createCalls({store:{get:async()=>structuredClone(record),put:async(k,v)=>record=structuredClone(v)}});
 const owner='package-e-synthetic-owner',secret='f'.repeat(64),hash=s=>createHash('sha256').update(s).digest('hex'),credential=hash(owner)+'.'+secret;
 const patient=(a,b={})=>api(a,b,owner,true),peer=(a,b={})=>api(a,b,credential,false);
 await patient('configure',{contact:'friend',incoming:true,outgoing:true,language:'sl',patientPhoto:'aGVsbG8='});
 await assert.rejects(patient('configure',{contact:'friend',patientPhoto:'https://example.test/private.jpg'}),{status:400});
 const invite=await patient('invite',{contact:'friend'});await peer('claim',{invite:invite.invite,secret});
 assert.equal((await peer('status')).patientPhoto,'aGVsbG8=');
 const call=await patient('start',{contact:'friend'});
 const first=await patient('language',{id:call.id,contact:'friend',language:'uk'});assert.equal(first.languageRevision,1);
 assert.equal((await patient('language',{id:call.id,contact:'friend',language:'uk'})).languageRevision,1);
 assert.equal((await peer('poll')).language,'uk');assert.equal((await peer('status')).language,'sl');
 await peer('accept',{id:call.id});await peer('language',{id:call.id,language:'sl'});assert.equal((await patient('poll')).languageRevision,2);
 await assert.rejects(peer('language',{id:call.id,language:'invalid'}),{status:400});
 await patient('end',{id:call.id,contact:'friend'});const next=await peer('start');assert.equal(next.language,'sl');
 await patient('revoke',{contact:'friend'});await assert.rejects(peer('status'),{status:401});
});
function page(){
 const nodes=Object.fromEntries(['end','language','status','capture','captureStatus','portrait','portraitImage','neutral','remote','symbol','label','aac','local','remoteName','callHead'].map(id=>[id,{textContent:'',style:{},hidden:false,muted:false,srcObject:null}]));
 const callbacks=[],native=[];nodes.remote.currentTime=0;nodes.remote.videoWidth=480;nodes.remote.videoHeight=360;nodes.remote.requestVideoFrameCallback=fn=>callbacks.push(fn);
 const context=vm.createContext({document:{getElementById:id=>nodes[id],documentElement:{}},location:{origin:'https://novarehab.invalid'},NativeCall:{language:l=>native.push(l),diagnostic(){}},Map,Set,Promise,setTimeout,clearTimeout,setInterval,clearInterval,URL:{revokeObjectURL(){}},console});
 vm.runInContext(readFileSync(new URL('../app/src/main/assets/calls/call-l10n.js',import.meta.url),'utf8')+'\nconst REHAB_TEST_UI = "sl";\n'+readFileSync(new URL('../app/src/main/assets/calls/call.js',import.meta.url),'utf8'),context);
 const run=code=>vm.runInContext(code,context);run("cfg={uiLanguage:REHAB_TEST_UI,id:'synthetic',role:'patient',language:'sl',microphone:true};pc={connectionState:'connected'};setupAt=Date.now();");
 return {nodes,callbacks,native,run};
}
test('portrait survives connected signaling until a real frame, and ignores stale frames after reconnect/close',()=>{
 const {nodes,callbacks,run}=page();run('showPortrait();connected()');assert.equal(nodes.portrait.hidden,false);
 callbacks.shift()();assert.equal(nodes.portrait.hidden,true);
 run('showPortrait();awaitRemoteFrame(pc);showPortrait()');callbacks.shift()();assert.equal(nodes.portrait.hidden,false);
 run('awaitRemoteFrame(pc)');callbacks.shift()();assert.equal(nodes.portrait.hidden,true);
 run("showPortrait();setPortrait('http://untrusted.test/secret')");assert.equal(nodes.portraitImage.src,undefined);
 run("setPortrait('https://novarehab.invalid/asset/local')");assert.equal(nodes.portraitImage.hidden,false);
 run('awaitRemoteFrame(pc);stopped=true');callbacks.shift()();assert.equal(nodes.portrait.hidden,false);
});
test('rapid call language changes reject delayed replies and preserve PeerConnection/camera',async()=>{
 const {run,native,nodes}=page();run("let originalPeer=pc;let replies=[];api=async()=>new Promise(resolve=>replies.push(resolve));");
 const first=run('chooseLanguage()'),second=run('chooseLanguage()');
 assert.equal(run('cfg.language'),'sl');run("replies[1]({language:'sl',languageRevision:2})");await second;
 run("replies[0]({language:'uk',languageRevision:1})");await first;
 assert.equal(run('cfg.language'),'sl');assert.equal(run('languageRevision'),2);assert.equal(run('pc===originalPeer'),true);
 assert.deepEqual(native,['uk','sl']);assert.equal(nodes.language.textContent,'🇸🇮 SL');
 assert.equal(run('speechGeneration'),2);
});
