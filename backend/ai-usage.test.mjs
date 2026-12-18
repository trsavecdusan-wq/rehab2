import test from 'node:test';
import assert from 'node:assert/strict';
import {createUsage} from './ai-usage.mjs';
const a='a'.repeat(64),b='b'.repeat(64);
function store(){
 const m=new Map();
 return {get:async k=>m.get(k),put:async(k,record,r)=>{
  if(m.get(k)?.revision!==r)throw Object.assign(new Error(),{status:409});
  m.set(k,{record,revision:(r||0)+1});
 }};
}
test('concurrent limits persist across restart, month and device isolation',async()=>{
 let time=Date.UTC(2026,1,1);
 const opts={env:{AI_MONTHLY_REQUESTS:'2',AI_AUDIO_MICRO_EUR:'200'},store:store(),now:()=>time};
 const result=await Promise.allSettled(Array.from({length:5},()=>createUsage(opts).reserve(a,'audio')));
 assert.equal(result.filter(r=>r.status==='fulfilled').length,2);
 const meter=createUsage(opts);
 assert.equal((await meter.read(a)).micro,400);
 assert.equal((await meter.read(b)).count,0);
 await assert.rejects(meter.reserve(a,'review'),{status:429});
 time=Date.UTC(2026,2,1);
 assert.equal((await meter.read(a)).count,0);
});
test('unknown price never reported as free; configured cap fails closed',async()=>{
 const meter=createUsage({env:{},store:store()});
 await meter.reserve(a,'image');
 assert.equal((await meter.read(a)).unpriced,1);
 const capped=createUsage({env:{AI_MONTHLY_MICRO_EUR:'20',AI_REVIEW_MICRO_EUR:'12'},store:store()});
 await assert.rejects(capped.reserve(a,'image'),{status:429});
 await capped.reserve(a,'review');
 await assert.rejects(capped.reserve(a,'review'),{status:429});
 await assert.rejects(createUsage({env:{AI_MONTHLY_REQUESTS:'50'},store:null}).reserve(a,'audio'),{status:503});
});

test('usage endpoint requires device credential, returns only its aggregate',async()=>{
 const {createBackend}=await import('./server.mjs');
 const {createHash}=await import('node:crypto');
 const token='synthetic-usage-key'.repeat(3),owner=createHash('sha256').update(token).digest('hex');
 const usage=createUsage({env:{},store:store()});
 await usage.reserve(owner,'review');
 await usage.reserve(a,'vision');
 const app=createBackend({deviceHashes:[owner],usage});
 await new Promise(resolve=>app.listen(0,'127.0.0.1',resolve));
 try{
  const read=key=>fetch('http://127.0.0.1:'+app.address().port+'/v1/usage',{method:'POST',headers:{Authorization:'Bearer '+key},body:JSON.stringify({owner:a})});
  assert.equal((await read('foreign')).status,401);
  const v=await (await read(token)).json();
  assert.equal(v.review,1);assert.equal(v.vision,0);assert.equal(v.count,1);
  assert.equal(JSON.stringify(v).includes(owner),false);
 }finally{app.closeAllConnections();app.close();}
});

test('audio rate uses actual mono PCM bytes, rejects over budget before dispatch',async()=>{
 const usage=createUsage({env:{AI_AUDIO_MINUTE_MICRO_EUR:'60000',AI_MONTHLY_MICRO_EUR:'2000'},store:store()});
 const {createCallTranscriber}=await import('./call-transcript.mjs');
 let sent=0;
 const transcribe=createCallTranscriber({apiKey:'synthetic',usage,fetcher:async()=>{
  sent++;return {ok:true,json:async()=>({text:'example'})};
 }});
 const segment={owner:a,wav:Buffer.alloc(48044),language:'uk',signal:AbortSignal.timeout(1000)};
 await transcribe(segment);
 await assert.rejects(transcribe(segment),{status:429});
 const report=await usage.read(a);
 assert.equal(sent,1);assert.equal(report.micro,1500);assert.equal(report.audioMs,1500);
 assert.equal(report.audio,1);assert.equal(report.unpriced,0);
});
