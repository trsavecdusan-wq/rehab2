import {test} from 'node:test';
import assert from 'node:assert/strict';
import {generateKeyPairSync,createVerify} from 'node:crypto';
import {createMailLedger} from './mail-ledger.mjs';
import {createDelivery} from './delivery.mjs';
const {privateKey,publicKey}=generateKeyPairSync('rsa',{modulusLength:2048});
const env={MAIL_LEDGER:'firestore',FIRESTORE_MAIL_PROJECT:'synthetic-project',FIRESTORE_MAIL_CLIENT_EMAIL:'mail@synthetic-project.iam.gserviceaccount.com',FIRESTORE_MAIL_PRIVATE_KEY_B64:Buffer.from(privateKey.export({type:'pkcs8',format:'pem'})).toString('base64')};
const response=(status,data={})=>({status,ok:status>=200&&status<300,json:async()=>data});
function fixture(){
 const records=new Map(),calls=[];let clock=100000;
 const fetcher=async(url,o)=>{
  calls.push({url,...o});
  if(url.includes('oauth2')){
   const jwt=new URLSearchParams(o.body).get('assertion'),[h,p,s]=jwt.split('.');
   assert(createVerify('RSA-SHA256').update(h+'.'+p).verify(publicKey,s,'base64url'));
   assert.equal(JSON.parse(Buffer.from(p,'base64url')).scope,'https://www.googleapis.com/auth/datastore');
   return response(200,{access_token:'synthetic-token',expires_in:3600});
  }
  assert.equal(o.headers.Authorization,'Bearer synthetic-token');
  if(url.endsWith(':runQuery'))return response(200,[{}]);
  if(url.includes('pageSize='))return response(200,{});
  const id=url.split('?')[0];
  if(o.method==='PATCH'){
   if(url.includes('exists=false')&&records.has(id))return response(409);
   records.set(id,JSON.parse(o.body));return response(200,records.get(id));
  }
  return records.has(id)?response(200,records.get(id)):response(404);
 };
 return {records,calls,fetcher,now:()=>clock,advance:ms=>{clock+=ms;}};
}
test('Firestore ledger uses signed scoped credentials and atomic create across independent instances',async()=>{
 const f=fixture(),a=createMailLedger({env,...f}),b=createMailLedger({env,...f});
 await a.ready();
 const k='novarehab/private-patient/private-report/gmail-attempt.json',v={createdAt:100000,fingerprint:'hash',state:'attempted'};
 const results=await Promise.all([a.put(k,v,true),b.put(k,v,true)]);
 assert.deepEqual(results.sort(),[false,true]);assert.deepEqual(await createMailLedger({env,...f}).get(k),v);
 assert.equal(f.records.size,1);
 for(const [url,body] of f.records){assert(!url.includes('private-patient'));assert(!JSON.stringify(body).includes('private-report'));}
 await assert.rejects(a.put(k,{text:'private message'}),e=>e.status===503);
});
test('Firestore failures do not expose secrets or pretend a lost claim was accepted',async()=>{
 const f=fixture(),a=createMailLedger({env,...f});
 assert.equal(await a.get('absent'),null);
 const denied=createMailLedger({env,fetcher:async()=>response(403,{secret:'hidden'})});
 await assert.rejects(denied.ready(),e=>e.status===503&&!e.message.includes('hidden'));
 const broken=createMailLedger({env,fetcher:async()=>{throw new Error('private-key-or-token');}});
 await assert.rejects(broken.put('claim',{state:'attempted'},true),e=>e.status===503&&!e.message.includes('private-key'));
});
test('Mail-only ledger permits Gmail without enabling private media storage, including restart deduplication',async()=>{
 const f=fixture();let sends=0;
 const config={env:{MAIL_PROVIDER:'gmail',GMAIL_CLIENT_ID:'test',GMAIL_CLIENT_SECRET:'test',GMAIL_REFRESH_TOKEN:'test',REPORT_FROM:'sender@example.invalid'},now:f.now,
  mailLedger:createMailLedger({env,...f}),fetcher:async url=>url.includes('oauth2')?response(200,{access_token:'mail-token',expires_in:3600}):(sends++,response(200,{id:'receipt'}))};
 const report={id:'test',patient:'synthetic',createdAt:f.now(),kind:'test',to:['one@example.invalid'],text:'synthetic'};
 let handle=createDelivery(config);
 const status=await handle('/v1/delivery/status','POST',{},'owner');assert.equal(status.data.mail,true);assert.equal(status.data.privateStorage,false);
 await handle('/v1/delivery/report','POST',report,'owner');
 handle=createDelivery({...config,mailLedger:createMailLedger({env,...f})});
 assert.equal((await handle('/v1/delivery/report','POST',report,'owner')).data.duplicate,true);assert.equal(sends,1);
 await assert.rejects(handle('/v1/delivery/clip','POST',report,'owner'),e=>e.status===503);
});
test('Selecting Firestore cannot silently abandon an existing S3 mail ledger',async()=>{
 const h=createDelivery({env:{...env,PRIVATE_S3_BUCKET:'existing'}});
 await assert.rejects(h('/v1/delivery/report','POST',{id:'a',patient:'b'},'owner'),e=>e.status===503&&e.message.includes('migration'));
});
test('Expired receipt cleanup uses conditional deletion and never deletes unexpired receipts',async()=>{
 const f=fixture(),base='projects/synthetic-project/databases/(default)/documents/novarehab_mail_receipts/';
 const fetcher=async(url,o)=>{
  if(url.endsWith(':runQuery')){
   const q=JSON.parse(o.body).structuredQuery;assert.equal(q.limit,50);assert.equal(q.where.fieldFilter.op,'LESS_THAN');
   assert.equal(Date.parse(q.where.fieldFilter.value.timestampValue),f.now());
   return response(200,[{document:{name:base+'expired-hash',updateTime:'2026-01-01T00:00:00Z'}}]);
  }
  if(o.method==='DELETE'){assert(url.endsWith('expired-hash?currentDocument.updateTime=2026-01-01T00%3A00%3A00Z'));return response(412);}
  return f.fetcher(url,o);
 };
 await createMailLedger({env,fetcher,now:f.now}).ready();
});
