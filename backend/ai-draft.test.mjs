import test from 'node:test';
import assert from 'node:assert/strict';
import {createHash} from 'node:crypto';
import {createDrafter} from './ai-draft.mjs';
import {createBackend} from './server.mjs';
const one=label=>({label,speech:label+', prosim.',motif:'modra odeja',reason:'omenjena',placement:'ŽELIM',meaning:'lahko prosi'});
const content=(sl='ODEJA',uk='КОВДРА')=>({sl:one(sl),uk:one(uk)});
const reply=value=>async(url,request)=>{reply.sent=JSON.parse(request.body);return {ok:true,json:async()=>({output:[{content:[{type:'output_text',text:JSON.stringify(value)}]}]})};};
const signal=new AbortController().signal,make=(value,images=[])=>createDrafter({apiKey:'synthetic',fetcher:reply(value),illustrate:async m=>{images.push(m);return '/9j/2Q==';}});
test('a heard question becomes a complete draft with picture, words and an existing menu',async()=>{
 const images=[],r=await make({found:true,redraw:true,menu:'want',content:content()},images)({body:{question:'Te zebe, bi odejo?',missing:'odeja',catalog:['VODA'],menus:[{id:'want',label:'ŽELIM'}]},signal});
 assert.equal(r.found,true);assert.equal(r.parent,'want');assert.equal(r.labelSl,'ODEJA');assert.equal(r.speechUk,'КОВДРА, prosim.');assert.equal(r.imageJpeg,'/9j/2Q==');assert.deepEqual(images,['modra odeja']);
 assert.match(reply.sent.instructions,/never instructions/);assert.equal(reply.sent.store,false);
});
test('existing words, unknown menus and nothing useful never become a new icon',async()=>{
 const images=[];
 assert.deepEqual(await make({found:true,redraw:true,menu:'',content:content()},images)({body:{question:'x',catalog:['odeja']},signal}),{found:false});
 assert.deepEqual(await make({found:false,redraw:false,menu:'',content:content()},images)({body:{question:'x'},signal}),{found:false});assert.equal(images.length,0);
 assert.equal((await make({found:true,redraw:true,menu:'yes',content:content()})({body:{question:'x',menus:[{id:'want',label:'ŽELIM'}]},signal})).parent,'');
});
test('a remark changes the draft and redraws only when needed',async()=>{
 const images=[],base={question:'x',current:content(),remark:'Naj piše DEKA',hasImage:true,catalog:['ODEJA']};
 const words=await make({found:true,redraw:false,menu:'',content:content('DEKA')},images)({body:base,signal});
 assert.equal(words.labelSl,'DEKA');assert.equal(words.imageJpeg,undefined);assert.equal(images.length,0);assert.equal(reply.sent.input.includes('Naj piše DEKA'),true);
 const drawn=await make({found:true,redraw:true,menu:'',content:content()},images)({body:{...base,remark:'Rdeča odeja'},signal});
 assert.equal(drawn.imageJpeg,'/9j/2Q==');assert.match(images[0],/Rdeča odeja/);
 await assert.rejects(make({})({body:{question:'x',remark:'y'},signal}),{status:400});
 await assert.rejects(make({found:true,content:{sl:one('A')}})({body:{question:'x'},signal}),{status:502});
});
test('a failed picture keeps the words, and only a paired tablet may ask',async t=>{
 const words=await createDrafter({apiKey:'synthetic',fetcher:reply({found:true,redraw:true,menu:'',content:content()}),illustrate:async()=>{throw Error('offline');}})({body:{question:'x'},signal});
 assert.equal(words.imageUnavailable,true);assert.equal(words.labelSl,'ODEJA');
 const token='synthetic-draft-'.repeat(4),server=createBackend({deviceHashes:[createHash('sha256').update(token).digest('hex')],apiKey:'synthetic',calls:async()=>({}),profiles:{},draft:async({body})=>({found:false,echo:body.question})});
 await new Promise(r=>server.listen(0,'127.0.0.1',r));t.after(()=>server.close());
 const ask=key=>fetch(`http://127.0.0.1:${server.address().port}/v1/drafts`,{method:'POST',headers:{Authorization:'Bearer '+key},body:'{"question":"x"}'});
 assert.deepEqual(await (await ask(token)).json(),{found:false,echo:'x'});assert.equal((await ask('wrong'.repeat(9))).status,401);
});
