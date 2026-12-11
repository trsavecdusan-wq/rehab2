import {test} from 'node:test';
import assert from 'node:assert/strict';
import {text,mailSubject,supportedLanguages,pageLanguage} from './localization.mjs';
import {gmailRaw} from './gmail.mjs';
import {createDelivery} from './delivery.mjs';
test('public language selection handles preferences and regions without trusting arbitrary HTML',()=>{
 assert.equal(pageLanguage('uk','sl'),'uk');assert.equal(pageLanguage('UK-UA','sl'),'uk');
 assert.equal(pageLanguage('de','uk-UA;q=0.8,sl;q=0.4'),'uk');
 assert.equal(pageLanguage(null,'uk;q=0,sl;q=0.1'),'sl');
 assert.equal(pageLanguage(null,'sl;q=0.2,uk;q=0.9'),'uk');
 assert.equal(pageLanguage('<script>','uk;q=NaN,sl;q=2'),'sl');
 assert.equal(pageLanguage(null,'fr'),'sl');
});
test('one catalog renders SL/UK subjects; unsupported language never silently falls back',()=>{
 assert.deepEqual(supportedLanguages,['sl','uk']);
 assert.equal(mailSubject('test','sl'),'REHAB — preizkus');assert.equal(mailSubject('test','uk'),'REHAB — перевірка');
 assert.equal(mailSubject('test',undefined),'NovaRehab — test');assert.throws(()=>mailSubject('test','de'),{status:400});
 assert.throws(()=>text('nonexistent','uk'),/MISSING_TRANSLATION/);
});
test('MIME language and Unicode subject match recipient; source statements are unmodified',()=>{
 for(const language of supportedLanguages){
  const original='Čšž: izvirnik. Її, Єє, Ґґ; власний текст. {not_a_template}';
  const raw=gmailRaw({from:'sender@example.invalid',to:['recipient@example.invalid'],kind:'call',text:original,createdAt:1,messageId:'a'.repeat(64),language});
  const mime=Buffer.from(raw,'base64url').toString('utf8');assert(mime.includes('Content-Language: '+language));
  assert(mime.includes(Buffer.from(mailSubject('call',language)).toString('base64')));
  assert.equal(Buffer.from(mime.split('\r\n\r\n')[1].replace(/\r\n/g,''),'base64').toString('utf8'),original);
 }
});
test('per-recipient language is immutable, isolated and idempotent through restart',async()=>{
 const records=new Map(),sent=[];const storage={async get(k){return records.has(k)?structuredClone(records.get(k)):null;},async put(k,v,newOnly=false){if(newOnly&&records.has(k))return false;records.set(k,structuredClone(v));return true;}};
 const config={env:{MAIL_PROVIDER:'resend',RESEND_API_KEY:'synthetic',REPORT_FROM:'sender@example.invalid'},storage,now:()=>1000,fetcher:async(url,request)=>{sent.push(JSON.parse(request.body));return {ok:true,json:async()=>({id:'simulated-'+sent.length})};}};
 const body={patient:'synthetic',createdAt:1000,kind:'test'};
 const sl={...body,id:'report-sl',to:['sl@example.invalid'],language:'sl',text:'Slovensko poročilo.'};const uk={...body,id:'report-uk',to:['uk@example.invalid'],language:'uk',text:'Український звіт.'};
 for(const payload of [sl,uk,sl,uk])await createDelivery(config)('/v1/delivery/report','POST',payload,'owner');
 assert.equal(sent.length,2);assert.equal(sent[0].subject,mailSubject('test','sl'));assert.equal(sent[1].subject,mailSubject('test','uk'));assert.deepEqual(sent[0].to,sl.to);assert.deepEqual(sent[1].to,uk.to);
 await assert.rejects(createDelivery(config)('/v1/delivery/report','POST',{...sl,language:'uk'},'owner'),{status:409});
 await assert.rejects(createDelivery(config)('/v1/delivery/report','POST',{...sl,id:'bad',language:'de'},'owner'),{status:400});
 await assert.rejects(createDelivery(config)('/v1/delivery/report','POST',{...sl,id:'bad',to:[...sl.to,...uk.to]},'owner'),{status:400});
});
