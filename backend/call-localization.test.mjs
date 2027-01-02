import test from 'node:test';
import assert from 'node:assert/strict';
import {readFileSync} from 'node:fs';
import vm from 'node:vm';

const assets=new URL('../app/src/main/assets/calls/',import.meta.url);
function fixture(){
 const nodes=new Map();const node=id=>{if(!nodes.has(id))nodes.set(id,{textContent:'',style:{},muted:false,setAttribute(k,v){this[k]=v;}});return nodes.get(id);};
 const context=vm.createContext({document:{getElementById:node,documentElement:{}},Map,Promise,setTimeout,clearTimeout,NativeCall:{}});
 vm.runInContext(readFileSync(new URL('call-l10n.js',assets),'utf8')+'\n'+readFileSync(new URL('call.js',assets),'utf8'),context);
 return {nodes,run:s=>vm.runInContext(s,context)};
}
test('call labels use each device UI language independently of speech and do not rewrite source text',()=>{
 const {nodes,run}=fixture();
 run("cfg={uiLanguage:'uk',language:'sl'};status('web.connected')");assert.equal(nodes.get('status').textContent,'З’ЄДНАНО');
 run("cfg.language='uk';cfg.uiLanguage='sl';status('web.connected')");assert.equal(nodes.get('status').textContent,'POVEZANO');
 const original='ČŠŽ Її Єє Ґґ {original}';
 assert.equal(run(`t('web.failed',{code:${JSON.stringify(original)}})`),'Klic ni vzpostavljen: '+original+' — odprite diagnostiko');
 run("cfg.uiLanguage='uk';status('web.reconnecting',{attempt:2,maximum:3})");assert.equal(nodes.get('status').textContent,'Відновлення з’єднання 2/3');
});
test('missing call translation or unsupported UI locale fails explicitly instead of mixing languages',()=>{
 const {run}=fixture();run("cfg={uiLanguage:'uk'}");
 assert.throws(()=>run("t('web.missing')"),/MISSING_TRANSLATION/);
 assert.throws(()=>run("t('web.failed')"),/MISSING_TRANSLATION_ARGUMENT/);
 run("cfg.uiLanguage='de'");assert.throws(()=>run("t('web.connected')"),/MISSING_TRANSLATION/);
});
test('a third language pack extends the call selector without replacing the UI or the media connection',async()=>{
 const {nodes,run}=fixture();
 // Synthetic translation pack, not a claim that German is shipped or translated.
 run("REHAB_CALL_I18N.languages.de='DE';REHAB_CALL_I18N.packs.de={...REHAB_CALL_I18N.packs.sl};cfg={uiLanguage:'uk',language:'uk'};pc={};const originalPc=pc;let chosen=[];api=async(action,body)=>{chosen.push(body.language);return {language:body.language,languageRevision:chosen.length}};");
 await run('chooseLanguage()');assert.equal(run('cfg.language'),'de');assert.equal(nodes.get('language').textContent,'DE');
 assert.equal(nodes.get('end').textContent,'📵');assert.equal(nodes.get('end')['aria-label'],'ЗАВЕРШИТИ ДЗВІНОК');assert.equal(run('cfg.uiLanguage'),'uk');assert.equal(run('pc===originalPc'),true);
 await run('chooseLanguage()');assert.equal(run('cfg.language'),'sl');
 assert.equal(run('chosen.length'),0); // Listening preference must never change the other device via the server.
});
test('unsupported explicit call language does not silently toggle or send a request',async()=>{
 const {run}=fixture();run("cfg={uiLanguage:'uk',language:'uk'};let requests=0;api=async()=>{requests++;return {language:'sl'}};");
 assert.equal(await run("chooseLanguage('unsupported')"),false);assert.equal(run('cfg.language'),'uk');assert.equal(run('requests'),0);assert.equal(run('speechGeneration'),0);
});
test('heard language does not issue a shared server update or change recognition and UI language',async()=>{
 const {run}=fixture();run("cfg={role:'peer',uiLanguage:'uk',language:'uk',recognitionLanguage:'uk'};let requests=0;api=async()=>{requests++;throw Error('must not send')}" );
 await run("chooseLanguage('sl')");assert.equal(run('cfg.language'),'sl');assert.equal(run('cfg.recognitionLanguage'),'uk');assert.equal(run('cfg.uiLanguage'),'uk');assert.equal(run('requests'),0);
});

test('a peer preference changes only remote delivery and rejects stale or unsupported preferences',()=>{
 const {run}=fixture();run("cfg={id:'test',role:'patient',language:'sl',uiLanguage:'sl'};let changed=[];NativeCall.peerLanguage=(...args)=>changed.push(args);let messages=[];const dc={readyState:'open',bufferedAmount:0,send:s=>messages.push(JSON.parse(s))};bind(dc)");
 const inject=m=>run(`dc.onmessage({data:${JSON.stringify(JSON.stringify({call:'test',...m}))}})`);
 inject({type:'heardLanguage',version:2,language:'uk',heardEpoch:2});
 inject({type:'heardLanguage',version:2,language:'sl',heardEpoch:1});
 inject({type:'heardLanguage',version:2,language:'de',heardEpoch:3});
 inject({type:'heardLanguage',version:1,language:'sl',heardEpoch:4});
 assert.equal(run('changed.length'),1);assert.equal(run('changed[0].join(",")'),'uk,2');assert.equal(run('cfg.language'),'sl');assert.equal(run('peerHeardEpoch'),2);
});

test('rapid local language changes reject delayed received files without changing camera or manual microphone preference',async()=>{
 const {run}=fixture();run("cfg={id:'test',role:'peer',language:'sl',uiLanguage:'uk',recognitionLanguage:'uk',microphone:false};pc={};const before=pc;let prefs=[];const dc={readyState:'open',send:s=>prefs.push(JSON.parse(s))};bind(dc);dc.onmessage({data:JSON.stringify({call:'test',type:'speechHello',version:2,seq:1})})");
 const old=run('heardEpoch');
 for(const lang of ['uk','sl','uk'])await run(`chooseLanguage('${lang}')`);
 assert.equal(run('cfg.language'),'uk');assert.equal(run('heardEpoch'),old+3);assert.equal(run(`validHeard({heardEpoch:${old}})`),false);assert.equal(run('validHeard({heardEpoch})'),true);
 assert.equal(run('cfg.microphone'),false);assert.equal(run('pc===before'),true);assert.equal(run('cfg.recognitionLanguage'),'uk');assert.equal(run('cfg.uiLanguage'),'uk');assert.equal(run('prefs.at(-1).language'),'uk');
});
