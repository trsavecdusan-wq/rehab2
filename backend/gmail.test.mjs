import {test} from 'node:test';
import assert from 'node:assert/strict';
import {createGmail,gmailRaw} from './gmail.mjs';
import {createDelivery} from './delivery.mjs';
const env={MAIL_PROVIDER:'gmail',GMAIL_CLIENT_ID:'test-client',GMAIL_CLIENT_SECRET:'test-secret',GMAIL_REFRESH_TOKEN:'test-refresh',REPORT_FROM:'sender@example.invalid'};
const report={id:'gmail-test',patient:'synthetic',createdAt:100000,kind:'test',to:['one@example.invalid','two@example.invalid'],text:'Preizkus: čšž. Українська: дякую.'};
const memory=()=>{const records=new Map();return {records,async get(k){return records.has(k)?structuredClone(records.get(k)):null;},async put(k,v,newOnly=false){if(newOnly&&records.has(k))return false;records.set(k,structuredClone(v));return true;}};};
const tokenResponse=()=>({ok:true,json:async()=>({access_token:'test-access',expires_in:3600})});
test('draft MIME preserves image bytes and rejects unsafe attachments',()=>{
 const image={filename:'draft-1.jpg',content:'/9j/2Q=='};
 const args={from:env.REPORT_FROM,...report,kind:'call',messageId:'b'.repeat(64),attachments:[image]};
 const mime=Buffer.from(gmailRaw(args),'base64url').toString();
 assert(mime.includes('multipart/mixed'));assert(mime.includes('filename="draft-1.jpg"'));assert(mime.includes(image.content));
 for(const attachments of [[{...image,filename:'../key.json'}],[{...image,content:'bad'}],[image,image]])assert.throws(()=>gmailRaw({...args,attachments}),{status:400});
 assert.throws(()=>gmailRaw({...args,kind:'test'}),{status:400});
});
test('image report survives restart without duplicate email; altered attachment conflicts',async()=>{
 const storage=memory();let sends=0;
 const args={...report,kind:'call',attachments:[{filename:'draft-1.jpg',content:'/9j/2Q=='}]};
 const config={env,storage,now:()=>100000,fetcher:async(url)=>{if(url.includes('oauth2'))return tokenResponse();sends++;return {ok:true,json:async()=>({id:'image-receipt'})};}};
 await createDelivery(config)('/v1/delivery/report','POST',args,'owner');
 assert.equal((await createDelivery(config)('/v1/delivery/report','POST',args,'owner')).data.duplicate,true);
 await assert.rejects(createDelivery(config)('/v1/delivery/report','POST',{...args,attachments:[]},'owner'),{status:409});assert.equal(sends,1);
});

test('Gmail MIME preserves Slovenian/Ukrainian text and rejects recipient header injection',()=>{
 const args={from:env.REPORT_FROM,...report,messageId:'a'.repeat(64)};
 const mime=Buffer.from(gmailRaw(args),'base64url').toString('utf8');
 assert(mime.includes('To: one@example.invalid, two@example.invalid\r\n'));
 assert.equal(Buffer.from(mime.split('\r\n\r\n')[1].replace(/\r\n/g,''),'base64').toString('utf8'),report.text);
 assert(mime.includes(Buffer.from('NovaRehab — test').toString('base64')));
 for(const to of [['one@example.invalid\r\nBcc: other@example.invalid'],['one@example.invalid,other@example.invalid']])assert.throws(()=>gmailRaw({...args,to}),e=>e.status===400);
});

test('Gmail refresh is cached and renewed without logging or exposing credentials in errors',async()=>{
 let time=100000,calls=0;
 const gmail=createGmail({env,now:()=>time,fetcher:async(url,options)=>{calls++;assert.equal(url,'https://oauth2.googleapis.com/token');assert.equal(new URLSearchParams(options.body).get('grant_type'),'refresh_token');return tokenResponse();}});
 assert.deepEqual(await Promise.all([gmail.accessToken(),gmail.accessToken()]),['test-access','test-access']);assert.equal(calls,1);
 time+=3600000;await gmail.accessToken();assert.equal(calls,2);
 const bad=createGmail({env,fetcher:async()=>({ok:false,json:async()=>({error:'test-secret'})})});
 await assert.rejects(bad.accessToken(),e=>e.status===503&&!e.message.includes('test-secret'));
});

test('Gmail accepted receipt survives restart and repeated request sends once',async()=>{
 const storage=memory();let sends=0;
 const config={env,storage,now:()=>100000,fetcher:async(url)=>{if(url.includes('oauth2'))return tokenResponse();sends++;return {ok:true,json:async()=>({id:'simulated-gmail-id'})};}};
 let handle=createDelivery(config);
 const results=await Promise.all([handle('/v1/delivery/report','POST',report,'owner'),handle('/v1/delivery/report','POST',report,'owner')]);
 assert(results.every(x=>x.data.state==='accepted'));assert.equal(sends,1);
 handle=createDelivery(config);assert.equal((await handle('/v1/delivery/report','POST',report,'owner')).data.duplicate,true);assert.equal(sends,1);
});

test('Gmail uncertain send is never replayed after restart or on another instance',async()=>{
 const storage=memory();let sends=0;
 const config={env,storage,now:()=>100000,fetcher:async(url)=>{if(url.includes('oauth2'))return tokenResponse();sends++;throw new Error('simulated timeout AFTER acceptance');}};
 await assert.rejects(createDelivery(config)('/v1/delivery/report','POST',report,'owner'),e=>e.status===502);
 await assert.rejects(createDelivery(config)('/v1/delivery/report','POST',report,'owner'),e=>e.status===409);assert.equal(sends,1);
});

test('Gmail concurrent independent server instances cannot send the same report twice',async()=>{
 const storage=memory();let sends=0;
 const config={env,storage,now:()=>100000,fetcher:async(url)=>{if(url.includes('oauth2'))return tokenResponse();sends++;return {ok:true,json:async()=>({id:'receipt'})};}};
 const results=await Promise.allSettled([createDelivery(config)('/v1/delivery/report','POST',report,'owner'),createDelivery(config)('/v1/delivery/report','POST',report,'owner')]);
 assert.equal(sends,1);assert(results.some(x=>x.status==='fulfilled'&&x.value.data.state==='accepted'));
});

test('Gmail authorization failure permits safe retry before any send attempt',async()=>{
 const storage=memory();let ready=false,sends=0;
 const config={env,storage,now:()=>100000,fetcher:async(url)=>{if(url.includes('oauth2'))return ready?tokenResponse():{ok:false};sends++;return {ok:true,json:async()=>({id:'receipt'})};}};
 await assert.rejects(createDelivery(config)('/v1/delivery/report','POST',report,'owner'),e=>e.status===503);assert.equal(sends,0);
 ready=true;assert.equal((await createDelivery(config)('/v1/delivery/report','POST',report,'owner')).data.state,'accepted');assert.equal(sends,1);
});

test('Gmail lost durable receipt fails closed instead of sending again',async()=>{
 const storage=memory(),put=storage.put;let sends=0;
 storage.put=async(k,v,n)=>{if(v.accepted)throw new Error('simulated storage outage');return put(k,v,n);};
 const config={env,storage,now:()=>100000,fetcher:async(url)=>{if(url.includes('oauth2'))return tokenResponse();sends++;return {ok:true,json:async()=>({id:'receipt'})};}};
 await assert.rejects(createDelivery(config)('/v1/delivery/report','POST',report,'owner'));
 storage.put=put;await assert.rejects(createDelivery(config)('/v1/delivery/report','POST',report,'owner'),e=>e.status===409);assert.equal(sends,1);
});

test('Changing provider does not replay a pending legacy Resend report through Gmail',async()=>{
 const storage=memory();const resend={RESEND_API_KEY:'test',REPORT_FROM:env.REPORT_FROM};
 await assert.rejects(createDelivery({env:resend,storage,now:()=>100000,fetcher:async()=>({ok:false})})('/v1/delivery/report','POST',report,'owner'));
 for(const row of storage.records.values())delete row.provider; // pre-upgrade record
 let called=false;
 await assert.rejects(createDelivery({env,storage,now:()=>100000,fetcher:async()=>{called=true;}})('/v1/delivery/report','POST',report,'owner'),e=>e.status===409);assert.equal(called,false);
});

test('Gmail without configuration or durable storage never advertises mail readiness',async()=>{
 for(const config of [{env,now:()=>100000},{env:{...env,GMAIL_REFRESH_TOKEN:''},storage:memory()}])assert.equal((await createDelivery(config)('/v1/delivery/status','POST',{},'owner')).data.mail,false);
});
