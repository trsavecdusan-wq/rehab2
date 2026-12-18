import {test} from 'node:test';
import assert from 'node:assert/strict';
import {createHash} from 'node:crypto';
import {createCalls} from './calls.mjs';
import {callProfiles} from './call-profiles.mjs';
const hash=v=>createHash('sha256').update(v).digest('hex');
const a='A'.repeat(48),b='B'.repeat(48),peerKey='c'.repeat(64),phone=hash(a)+'.'+peerKey;
const group=[{owner:hash(a),profile:'first'},{owner:hash(b),profile:'second'}];
const tick=()=>new Promise(resolve=>setImmediate(resolve));
async function setup(offline=false){
 const records=new Map(),reports=new Map(),sent=[];
 const store={get:async k=>structuredClone(records.get(k)||{contacts:{}}),put:async(k,v)=>records.set(k,structuredClone(v)),
 reports:{get:async(k,id)=>reports.get(k+id),put:async(k,id,v)=>reports.set(k+id,v)}};
 const api=createCalls({groups:[group],store,push:async(token,id,event)=>{
    sent.push([token,id,event]);if(offline&&token==='a'.repeat(32))return new Promise(()=>{});return {sent:true}
 }});
 const tablet=(i)=>(action,params={})=>api(action,{profile:group[i].profile,contact:group[i].profile+'_friend',...params},i?b:a,true);
 const first=tablet(0),second=tablet(1),peer=(action,p={})=>api(action,p,phone,false);
 await first('configure',{incoming:true,outgoing:true});
 const {invite}=await first('invite');await peer('claim',{invite,secret:peerKey});
 for(const [client,key] of [[first,'a'],[second,'b'],[peer,'p']])await client('registerPush',{token:key.repeat(32)});
 return {api,first,second,peer,sent};
}
for(const index of [0,1])test('First answer wins, including simultaneous taps, winner '+index,async()=>{
 const {first,second,peer,sent}=await setup();
 const [winner,other]=index?[second,first]:[first,second];
 const {id}=await peer('start');await tick();
 assert.deepEqual(sent.map(([t,k,e])=>[t[0],k,e]),[['a',id,'ring'],['b',id,'ring']]);
 assert.equal((await second('poll',{id})).contact,'second_friend');
 const answers=await Promise.allSettled([winner('accept',{id}),other('accept',{id})]);
 assert.equal(answers[0].value.accepted,true);assert.equal(answers[1].reason.status,409);
 await tick();assert.deepEqual(sent.map(([t,,e])=>t[0]+e),['aring','bring',index?'aend':'bend']);
 assert.equal((await winner('accept',{id})).accepted,true);
 assert.deepEqual(await other('poll',{id}),{state:'idle'});
 for(const action of ['end','signal','language','consent','selection'])await assert.rejects(other(action,{id}),{status:409});
 await winner('signal',{id,kind:'answer',payload:{sdp:'synthetic'}});
 assert.equal((await peer('poll',{id})).events.length,1);
 await winner('end',{id});await assert.rejects(other('finishReview',{id}),{status:403});
 assert.equal((await second('history')).history[0].contact,'second_friend');
 assert.ok(!JSON.stringify(await peer('history')).includes(hash(b)));
});
test('An unreachable first tablet does not delay answering, and tokens rotate',async()=>{
 const {peer,second,sent}=await setup(true);
 await second('registerPush',{token:'z'.repeat(32)});
 const {id}=await peer('start');await tick();
 assert.deepEqual(sent.map(([t])=>t[0]),['a','z']);
 assert.equal((await peer('poll',{id})).pushDelivery,'submitted');
 assert.equal((await second('accept',{id})).accepted,true);await peer('end',{id});
});
test('Secondary calls the same peer without changing the original grant',async()=>{
 const {peer,first,second,api}=await setup();
 await assert.rejects(second('invite'),{status:403});
 await assert.rejects(second('revoke'),{status:403});
 await assert.rejects(second('poll',{profile:'first'}),{status:403});
 await assert.rejects(second('configure',{contact:'second_other',outgoing:true}),{status:403});
 const {id}=await second('start');assert.equal((await peer('accept',{id})).accepted,true);
 assert.deepEqual(await first('poll',{id}),{state:'idle'});
 await assert.rejects(api('poll',{id},'D'.repeat(48),true),{status:403});
 await peer('end',{id});
 const next=await peer('start');assert.equal((await first('poll')).id,next.id);
 await second('end',{id:next.id});assert.deepEqual(await peer('poll'),{state:'idle'});
});
test('Duplicate credentials cannot identify independent devices',()=>assert.throws(()=>callProfiles([group,group])));
