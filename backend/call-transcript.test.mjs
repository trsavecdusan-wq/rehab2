import test from 'node:test';
import assert from 'node:assert/strict';
import {createHash} from 'node:crypto';
import {createCalls} from './call-test-fixture.mjs';
import {pcmWav,createCallReviewer,createDraftIllustrator,createCallTranscriber} from './call-transcript.mjs';
const draft={question:'Želim odejo.',labelSl:'ODEJA',labelUk:'КОВДРА',speechSl:'Prosim odejo.',speechUk:'Прошу ковдру.',motif:'Zložena modra odeja.',reason:'Izrecno omenjena odeja.',placementSl:'Predlog pod ŽELIM; umestitev preveri skrbnik.',meaningSl:'Z izbiro bi lahko prosila za odejo.'};
const providerDraft={question:draft.question,content:{
 sl:{label:draft.labelSl,speech:draft.speechSl,motif:draft.motif,reason:draft.reason,placement:draft.placementSl,meaning:draft.meaningSl},
 uk:{label:draft.labelUk,speech:draft.speechUk,motif:'Складена синя ковдра.',reason:'Ковдру прямо згадано.',placement:'Пропозиція до меню «БАЖАЮ»; опікун перевіряє розміщення.',meaning:'Цим вибором можна попросити ковдру.'}
}};
test('review supplies placement, meaning and illustration, excluding duplicate concepts',async()=>{
 let illustrations=0;
 const reviewer=createCallReviewer({apiKey:'synthetic',illustrate:async motif=>{assert.equal(motif,draft.motif);illustrations++;return '/9j/2Q==';},fetcher:async(url,request)=>{
  const body=JSON.parse(request.body);assert.deepEqual(body.text.format.schema.properties.proposals.items.properties.content.required,['sl','uk']);
  assert.deepEqual(JSON.parse(body.input).languages.map(x=>x.code),['sl','uk']);
  assert(!body.instructions.includes('Lana'));assert(!body.instructions.includes('Use feminine first person'));assert(body.instructions.includes('original speech'));
  return {ok:true,json:async()=>({output:[{content:[{type:'output_text',text:JSON.stringify({translations:[],proposals:[providerDraft,providerDraft]})}]}]})};
 }});
 const args={rows:[{seq:1,text:draft.question}],catalog:[],signal:new AbortController().signal};
 const result=await reviewer(args);assert.equal(result.length,1);assert.equal(illustrations,1);
 assert.equal(result[0].meaningSl,draft.meaningSl);assert.equal(result[0].imageJpeg,'/9j/2Q==');
 assert.deepEqual(result[0].content,providerDraft.content);assert.equal(result[0].question,draft.question);
 assert.deepEqual(await reviewer({...args,catalog:['odeja']}),[]);assert.equal(illustrations,1);
});
test('failed illustration retains a clearly marked text draft and source text',async()=>{
 const reviewer=createCallReviewer({apiKey:'synthetic',illustrate:async()=>{throw Error('offline');},fetcher:async()=>({ok:true,json:async()=>({output:[{content:[{type:'output_text',text:JSON.stringify({translations:[],proposals:[providerDraft]})}]}]})})});
 const rows=[{seq:1,text:draft.question}];const result=await reviewer({rows,catalog:[],signal:new AbortController().signal});
 assert.equal(result[0].imageUnavailable,true);assert.equal(result[0].imageJpeg,undefined);assert.equal(rows[0].text,draft.question);
});
test('illustration sends only motif, bounds output and rejects non-image provider output',async()=>{
 let body;const illustrator=createDraftIllustrator({apiKey:'synthetic',fetcher:async(url,request)=>{body=JSON.parse(request.body);return {ok:true,json:async()=>({data:[{b64_json:Buffer.from('not an image').toString('base64')}]})};}});
 await assert.rejects(illustrator(draft.motif,new AbortController().signal),{status:502});
 assert.equal(body.n,1);assert.equal(body.output_format,'jpeg');assert(!body.prompt.includes(draft.question));
});
test('image diagnostics expose status and code but never provider messages or keys',async()=>{
 const logs=[],warn=console.warn;console.warn=x=>logs.push(x);
 try{
  const illustrate=createDraftIllustrator({apiKey:'synthetic-secret',fetcher:async()=>({ok:false,status:401,json:async()=>({error:{code:'insufficient_permissions',message:'Missing scopes: image.write; synthetic-secret'}})})});
  await assert.rejects(illustrate('symbol',new AbortController().signal),e=>e.providerStatus===401);
  assert.equal(JSON.parse(logs[0]).code,'insufficient_permissions');assert.equal(JSON.parse(logs[0]).reason,'missing_permission');assert(!logs.join('').includes('synthetic-secret'));assert(!logs.join('').includes('image.write'));
 }finally{console.warn=warn;}
});
function audio(){const b=Buffer.alloc(364);b.write('RIFF');b.writeUInt32LE(356,4);b.write('WAVEfmt ',8);b.writeUInt32LE(16,16);b.writeUInt16LE(1,20);b.writeUInt16LE(1,22);b.writeUInt32LE(16000,24);b.writeUInt32LE(32000,28);b.writeUInt16LE(2,32);b.writeUInt16LE(16,34);b.write('data',36);b.writeUInt32LE(320,40);return b.toString('base64');}
test('review preserves multilingual originals and attaches only matched language-keyed translations',async()=>{
 const rows=[{seq:1,text:'Не хочу чаю.',source:'peer_microphone'},{seq:2,text:'Boli me.',source:'communicator_text'},{seq:3,text:'No coffee?',source:'peer_microphone'}];
 const original=rows.map(r=>r.text);
 const reviewer=createCallReviewer({apiKey:'synthetic',fetcher:async(url,request)=>{
  const body=JSON.parse(request.body);assert.equal(body.store,false);
  assert.deepEqual(JSON.parse(body.input).transcripts.map(r=>r.seq),[1,2,3]);
  return {ok:true,json:async()=>({output:[{content:[{type:'output_text',text:JSON.stringify({proposals:[],translations:[
   {seq:1,language:'uk',translations:{sl:'Nočem čaja.',uk:'PROVIDER MUST NOT REWRITE ORIGINAL'}},{seq:2,language:'sl',translations:{sl:'CHANGED',uk:'Мені боляче.'}},
   {seq:3,language:'en',translations:{sl:'Brez kave?',uk:'Без кави?'}},{seq:3,language:'en',translations:{sl:'ambiguous duplicate'}},
   {seq:999,language:'en',translations:{sl:'must not appear'}}]})}]}]})};
 }});
 assert.deepEqual(await reviewer({rows,catalog:[],signal:new AbortController().signal}),[]);
 assert.deepEqual(rows.map(r=>r.text),original);assert.equal(rows[0].translationSl,'Nočem čaja.');
 assert.equal(rows[1].language,'sl');assert.equal(rows[2].translationSl,undefined);assert.equal(rows.length,3);
 assert.equal(rows[0].translations.uk,original[0]);assert.equal(rows[1].translationSl,original[1]);
 assert.equal(rows[1].translations.uk,'Мені боляче.');assert.equal(rows[2].translations,undefined);
});
test('draft localization rejects incomplete language sets and translated quotes without losing originals',async()=>{
 const incomplete=structuredClone(providerDraft);delete incomplete.content.uk.meaning;
 const changedQuote={...providerDraft,question:'Прошу ковдру.'};let illustrations=0;
 const reviewer=createCallReviewer({apiKey:'synthetic',illustrate:async()=>{illustrations++;return '/9j/2Q==';},fetcher:async()=>({ok:true,json:async()=>({output:[{content:[{type:'output_text',text:JSON.stringify({translations:[{seq:1,language:'sl',translations:{uk:' ',sl:'Changed'}}],proposals:[incomplete,changedQuote,providerDraft]})}]}]})})});
 const rows=[{seq:1,text:draft.question}];const result=await reviewer({rows,catalog:[],signal:new AbortController().signal});
 assert.equal(result.length,1);assert.equal(illustrations,1);assert.equal(rows[0].text,draft.question);
 assert.equal(rows[0].translations.sl,draft.question);assert.equal(rows[0].translations.uk,undefined);
});
async function fixture(options={}){
 let record={contacts:{}},time=100000;
 const api=createCalls({store:{get:async()=>structuredClone(record),put:async(k,v)=>{record=structuredClone(v)}},now:()=>time,...options});
 const owner='synthetic-device',secret='a'.repeat(64),token=createHash('sha256').update(owner).digest('hex')+'.'+secret;
 let id;const patient=(a,b={})=>api(a,{contact:'friend',id,...b},owner,true),peer=(a,b={})=>api(a,{id,...b},token,false);
 await patient('configure',{incoming:true,outgoing:true,language:'uk'});const invitation=await patient('invite');await peer('claim',{invite:invitation.invite,secret});id=(await patient('start')).id;await peer('accept');
 return {patient,peer,advance:ms=>time+=ms};
}
test('synthetic caregiver review is device-only, bounded and never takes patient input',async()=>{
 let hits=0;
 const f=await fixture({review:async({rows,catalog})=>{hits++;assert.equal(rows[0].source,'synthetic_test');assert(!rows[0].text.includes('PRIVATE'));assert(catalog.includes('ŽELIM'));return [draft];}});
 await assert.rejects(f.peer('testReview'),{status:403});
 const result=await f.patient('testReview',{text:'PRIVATE'});assert.equal(result.synthetic,true);assert.equal(hits,1);
 await assert.rejects(f.patient('testReview'),{status:429});assert.equal(hits,1);
 assert.deepEqual((await f.patient('poll')).transcripts,[]);
});
test('call audio is bounded PCM and requires consent from both parties',async()=>{
 let hits=0;const f=await fixture({transcribe:async({language})=>{hits++;assert.equal(language,'uk');return 'Хочу чай.';},review:async()=>[]});
 await assert.rejects(f.patient('transcribe',{audio:audio()}),{status:403});await f.patient('consent',{enabled:true});await assert.rejects(f.patient('transcribe',{audio:audio()}),{status:403});await f.peer('consent',{enabled:true});
 await assert.rejects(f.patient('transcribe',{audio:'bad'}),{status:400});assert.equal(hits,0);
 await f.peer('transcribe',{audio:audio()});const poll=await f.patient('poll');assert.equal(poll.transcripts[0].text,'Хочу чай.');assert.equal(poll.transcripts[0].source,'peer_microphone');assert.deepEqual((await f.peer('poll')).transcripts,[]);
 assert.equal((await f.patient('poll',{transcriptAfter:1})).transcripts.length,0);
 await assert.rejects(f.peer('review',{catalog:[]}),{status:403});const result=await f.patient('review',{catalog:['ЧАЙ']});assert.equal(result.rows.length,1);
 await f.peer('consent',{enabled:false});assert.equal((await f.patient('poll')).transcripts.length,0);await assert.rejects(f.patient('transcribe',{audio:audio()}),{status:403});
});
for(const action of ['end','revoke','consent'])test(`slow AI cannot block ${action}; late result is discarded`,async()=>{
 let resolve,signal;let started;const ready=new Promise(r=>started=r);
 const f=await fixture({transcribe:async args=>{signal=args.signal;started();return new Promise(r=>resolve=r);}});
 await f.patient('consent',{enabled:true});await f.peer('consent',{enabled:true});
 const pending=f.peer('transcribe',{audio:audio()});await ready;
 await f.patient(action,{enabled:false});assert.equal(signal.aborted,true);resolve('Do not retain this');await assert.rejects(pending,{status:409});
});
test('strict PCM rejects malformed headers and oversized audio',()=>{
 assert.equal(pcmWav(audio()).length,364);const b=Buffer.from(audio(),'base64');b.writeUInt16LE(2,22);assert.throws(()=>pcmWav(b.toString('base64')),{status:400});assert.throws(()=>pcmWav('A'.repeat(350001)),{status:400});
});
test('end keeps bounded text for patient-only final review without holding the call open',async()=>{
 let resolve;const f=await fixture({transcribe:async()=> 'Prosim novo besedo.',review:async()=>new Promise(r=>resolve=r)});
 await f.patient('consent',{enabled:true});await f.peer('consent',{enabled:true});await f.peer('transcribe',{audio:audio()});
 await f.peer('end');assert.equal((await f.patient('poll')).state,'idle');
 await assert.rejects(f.peer('finishReview',{catalog:[]}),{status:403});
 const pending=f.patient('finishReview',{catalog:[]});await new Promise(r=>setImmediate(r));
 assert.equal((await f.patient('poll')).state,'idle');resolve([]);assert.equal((await pending).rows[0].text,'Prosim novo besedo.');
 assert.equal((await f.patient('finishReview',{catalog:[]})).rows[0].text,'Prosim novo besedo.');
 await f.patient('ackReview');assert.equal((await f.patient('finishReview',{catalog:[]})).delivered,true);
});
test('failed AI review still returns recognized text, never invented proposals',async()=>{
 const f=await fixture({transcribe:async()=> 'Vprašanje.',review:async()=>{throw Error('offline')}});
 await f.patient('consent',{enabled:true});await f.peer('consent',{enabled:true});await f.peer('transcribe',{audio:audio()});
 const r=await f.patient('review',{catalog:[]});assert.equal(r.reviewUnavailable,true);assert.equal(r.rows[0].text,'Vprašanje.');assert.deepEqual(r.proposals,[]);
});
test('communicator text is explicit evidence, separate from microphone speech and not accepted from peer',async()=>{
 const f=await fixture();await assert.rejects(f.patient('selection',{text:'Boli me.'}),{status:403});
 await f.patient('consent',{enabled:true});await f.peer('consent',{enabled:true});
 await assert.rejects(f.peer('selection',{text:'not allowed'}),{status:403});await f.patient('selection',{text:'Boli me.'});
 const row=(await f.patient('poll')).transcripts[0];assert.equal(row.text,'Boli me.');assert.equal(row.source,'communicator_text');
});

test('call transcription includes the selected language and central packs without translating originals',async()=>{
 let form;
 const transcribe=createCallTranscriber({apiKey:'synthetic',fetcher:async(url,request)=>{
  form=request.body;return {ok:true,json:async()=>({text:'Je veux du thé.'})};
 }});
 const original=await transcribe({wav:pcmWav(audio()),language:'fr-FR',signal:new AbortController().signal});
 assert.equal(original,'Je veux du thé.');assert.deepEqual(form.getAll('languages[]'),['fr','sl','uk']);
 assert(!form.get('prompt').includes('Translate'));
 await transcribe({wav:pcmWav(audio()),language:'uk',signal:new AbortController().signal});
 assert.deepEqual(form.getAll('languages[]'),['uk','sl']);
});

test('duplicate illustration is charged once inside a review, never shared across reviews',async()=>{
 let illustrations=0;
 const other=structuredClone(providerDraft);
 other.content.sl.label='TOPLA ODEJA';other.content.uk.label='ТЕПЛА КОВДРА';
 const output=[{content:[{type:'output_text',text:JSON.stringify({translations:[],proposals:[providerDraft,other]})}]}];
 const review=createCallReviewer({apiKey:'synthetic',fetcher:async()=>({ok:true,json:async()=>({output})}),
  illustrate:async()=>{illustrations++;return 'synthetic image';}});
 for(const owner of ['a','b']){
  const rows=await review({owner,rows:[{seq:1,text:draft.question}],catalog:[],signal:AbortSignal.timeout(1000)});
  assert.equal(rows.length,2);
  assert.equal(rows[0].imageJpeg,rows[1].imageJpeg);
 }
 assert.equal(illustrations,2);
});

test('a consent cycle rejects queued material from the previous grant',async()=>{
 let hits=0;
 const f=await fixture({transcribe:async()=>{hits++;return 'synthetic';}});
 await f.patient('consent',{enabled:true});await f.peer('consent',{enabled:true});
 const {captureEpoch}=await f.patient('poll');
 assert.ok(Number.isInteger(captureEpoch));
 await f.peer('consent',{enabled:false});await f.peer('consent',{enabled:true});
 await assert.rejects(f.peer('transcribe',{audio:audio(),captureEpoch}),{status:409});
 await assert.rejects(f.patient('selection',{text:'synthetic',captureEpoch}),{status:409});
 assert.equal(hits,0);assert.deepEqual((await f.patient('poll')).transcripts,[]);
 await f.peer('transcribe',{audio:audio(),captureEpoch:(await f.peer('poll')).captureEpoch});
 assert.equal(hits,1);
});
test('revocation on another worker stops queued provider work and polls with unseen text',async()=>{
 let row={contacts:{}},hits=0;
 const store={get:async()=>structuredClone(row),put:async(k,v)=>{row=structuredClone(v)}};
 const f=await fixture({store,review:async()=>{hits++;return []}});
 await f.patient('consent',{enabled:true});await f.peer('consent',{enabled:true});
 await f.patient('selection',{text:'synthetic'});
 const other=createCalls({store,now:()=>100000});
 await other('revoke',{contact:'friend'},'synthetic-device',true);
 assert.equal((await f.patient('poll')).state,'idle');
 await assert.rejects(f.patient('review',{catalog:[]}),{status:403});
 assert.equal(hits,0);
});
test('a new pairing cannot inherit a running call or dispatch AI for an old grant',async()=>{
 let row={contacts:{}},hits=0;
 const store={get:async()=>structuredClone(row),put:async(k,v)=>{row=structuredClone(v)}};
 const f=await fixture({store,transcribe:async()=>{hits++;return 'synthetic';}});
 await f.patient('consent',{enabled:true});await f.peer('consent',{enabled:true});
 row.contacts.friend.peerHash='b'.repeat(64);
 await assert.rejects(f.patient('transcribe',{audio:audio()}),{status:403});
 assert.equal(hits,0);assert.equal((await f.patient('poll')).state,'idle');
});

for(const cached of [false,true])test('opt-out before final delivery omits both text and proposals, cached='+cached,async()=>{
 let hits=0;
 const f=await fixture({review:async()=>{hits++;return [draft];}});
 await f.patient('consent',{enabled:true});await f.peer('consent',{enabled:true});
 await f.patient('selection',{text:'synthetic'});
 await f.peer('end');
 if(cached)assert.equal((await f.patient('finishReview',{catalog:[]})).rows.length,1);
 await assert.rejects(f.patient('finishReview',{catalog:[],includeTranscript:'false'}),{status:400});
 for(let retry=0;retry<2;retry++){
  const result=await f.patient('finishReview',{catalog:[],includeTranscript:false});
  assert.equal(result.call.transcription,false);assert.deepEqual(result.rows,[]);assert.deepEqual(result.proposals,[]);
 }
 assert.equal(hits,cached?1:0);
 await f.patient('ackReview');
 assert.equal((await f.patient('finishReview',{catalog:[]})).delivered,true);
});

for(const side of ['patient','peer'])test('a session stop survives WebView consent replay by '+side,async()=>{
 let hits=0;
 const f=await fixture({transcribe:async()=>{hits++;return 'synthetic';}});
 await f.patient('consent',{enabled:true});await f.peer('consent',{enabled:true});
 await f.patient('selection',{text:'synthetic'});
 await f[side]('consent',{stopForCall:true,enabled:false});
 await f.patient('consent',{enabled:true});await f.peer('consent',{enabled:true});
 const poll=await f.patient('poll');
 assert.equal(poll.state,'accepted');assert.deepEqual(poll.transcripts,[]);
 assert.deepEqual(poll.consent,{patient:false,peer:false});
 await assert.rejects(f.peer('transcribe',{audio:audio()}),{status:403});
 assert.equal(hits,0);
 await f.peer('end');
 const report=await f.patient('finishReview',{catalog:[]});
 assert.deepEqual(report.rows,[]);assert.equal(report.call.transcription,false);
});

test('hangup overtaking stop discards transcript from the final report',async()=>{
 const f=await fixture();
 await f.patient('consent',{enabled:true});await f.peer('consent',{enabled:true});
 await f.patient('selection',{text:'synthetic'});
 await f.peer('end',{stopForCall:true});
 const report=await f.patient('finishReview',{catalog:[]});
 assert.deepEqual(report.rows,[]);assert.equal(report.call.transcription,false);
});

test('regional SL/UK and mixed rows stay separate from translations despite reordering',async()=>{
 const rows=[{seq:5,text:'Ne želim vode.'},{seq:6,text:'Я не хочу води.'},{seq:7,text:'Čaj або кава?'}];
 const translations=[
  {seq:6,language:'uk-Cyrl-UA',translations:{sl:rows[0].text,uk:'Wrong'}},
  {seq:7,language:'mixed',translations:{uk:'Чай або кава?',sl:'Čaj ali kava?'}},
  {seq:5,language:'SL-si',translations:{sl:'Wrong',uk:rows[1].text}}];
 const reviewer=createCallReviewer({apiKey:'synthetic',fetcher:async()=>({ok:true,json:async()=>({
  output:[{content:[{type:'output_text',text:JSON.stringify({translations,proposals:[]})}]}]})})});
 const original=rows.map(r=>r.text);
 await reviewer({rows,catalog:[],signal:new AbortController().signal});
 assert.deepEqual(rows.map(r=>r.text),original);
 assert.deepEqual(rows.map(r=>r.language),['sl','uk','mixed']);
 for(const r of rows.slice(0,2))assert.deepEqual(r.translations,{sl:original[0],uk:original[1]});
 assert.equal(rows[2].translations.uk,'Чай або кава?');
 assert.equal(rows[2].translationSl,'Čaj ali kava?');
});
test('revocation while parsing the review cannot attach a late translation',async()=>{
 const ctl=new AbortController(),rows=[{seq:1,text:'Ne.'}];
 const reviewer=createCallReviewer({apiKey:'synthetic',fetcher:async()=>({ok:true,json:async()=>{
  ctl.abort();
  return {output:[{content:[{type:'output_text',text:JSON.stringify({translations:[{seq:1,language:'sl',translations:{uk:'Ні.'}}],proposals:[]})}]}]};
 }})});
 await assert.rejects(reviewer({rows,catalog:[],signal:ctl.signal}),{name:'AbortError'});
 assert.deepEqual(rows,[{seq:1,text:'Ne.'}]);
});
