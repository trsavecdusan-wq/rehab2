// Localhost only. No Firebase, paid services, persistent profiles or production keys.
import http from 'node:http';
import {randomBytes,createHash} from 'node:crypto';
import {createCalls} from '../../../backend/call-test-fixture.mjs';
const hash=v=>createHash('sha256').update(v).digest('hex');
const unique=()=>randomBytes(32).toString('hex');
const tokens={one:unique(),two:unique()},secret=unique();
tokens.peer=hash(tokens.one)+'.'+secret;
const devices=['one','two'],records=new Map(),locals={};
const api=createCalls({
 groups:[devices.map(profile=>({owner:hash(tokens[profile]),profile}))],
 store:{get:async k=>structuredClone(records.get(k)||{contacts:{}}),put:async(k,v)=>records.set(k,structuredClone(v))},
 push:async(to,id,event)=>{console.log('PUSH',to.slice(0,3),event);return {sent:true}},
 review:async()=>[],transcribe:async()=>{throw Error('disabled')}
});
const run=(d,a,b={})=>api(a,{...b,...(d!=='peer'?{profile:d,contact:d+'_friend'}:{})},tokens[d],d!=='peer');
await run('one','configure',{incoming:true,outgoing:true,patientName:'REHAB LAB'});
const {invite}=await run('one','invite');await run('peer','claim',{secret,invite});
for(const role of Object.keys(tokens))await run(role,'registerPush',{token:role.repeat(12)});
const server=http.createServer(async(req,res)=>{
 const reply=(status,data)=>{res.writeHead(status,{'Content-Type':'application/json'});res.end(JSON.stringify(data))};
 const [,d,a]=req.url.split('/');
 if(req.method!=='POST'||req.headers.origin||!Object.hasOwn(tokens,d)||!['init','poll','status','accept','start','end','signal','ice','language','consent','history','finishReview','ackReview'].includes(a))return reply(403,{});
 try{
  let raw='';for await(const chunk of req){raw+=chunk;if(raw.length>130000)throw Error()}
  const b=JSON.parse(raw);
  if(a==='init'){locals[d]=b.contact;console.log('READY',d);return reply(200,{})}
  if(!locals[d])throw Error();
  if(a==='finishReview')return reply(200,{delivered:true});
  if(a==='ice')return reply(200,{iceServers:[],iceTransportPolicy:'all',turnConfigured:false});
  if(a==='consent')b.enabled=false;
  const r=await run(d,a,b);
  if(d!=='peer'&&r.contact)r.contact=locals[d];
  if(a==='poll'&&r.state==='ringing'&&d!=='peer'&&locals['seen'+d]!==r.id){
    locals['seen'+d]=r.id;console.log('OFFER',d);
  }
  if(['start','accept','end'].includes(a))console.log('ACTION',d,a,r.accepted||r.state||'issued');
  return reply(200,r);
 }catch(e){console.log('ERROR',d,a,e.status||500);return reply(e.status||500,{})}
});
server.listen(39586,'127.0.0.1',()=>console.log('LAB READY'));
setTimeout(()=>server.close(()=>process.exit()),1800000);
