import test from 'node:test';
import assert from 'node:assert/strict';
import {readFileSync} from 'node:fs';
import vm from 'node:vm';

const assets=new URL('../app/src/main/assets/calls/',import.meta.url);
function fixture(){
 const nodes=new Map();const node=id=>{if(!nodes.has(id))nodes.set(id,{textContent:'',style:{},muted:false});return nodes.get(id);};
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
