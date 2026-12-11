import test from 'node:test';
import assert from 'node:assert/strict';
import vm from 'node:vm';
import {callPageFor} from './call-page.mjs';
import {supportedLanguages,text} from './localization.mjs';
import {createHash} from 'node:crypto';
for(const language of supportedLanguages)for(const allowed of [true,false])test(language+' download handoff '+(allowed?'copies invitation':'offers fallback when clipboard denied'),async()=>{
 const callPage=callPageFor(language);
 let click,copied;const nodes={download:{href:'https://example.test/fixture.apk',addEventListener:(e,fn)=>click=fn},steps:{hidden:true},open:{hidden:true},info:{}};
 const code='a'.repeat(64)+'.'+'b'.repeat(48),location={hash:'#'+code};
 const script=callPage.html.match(/<script>([\s\S]*)<\/script>/)[1];assert.ok(callPage.csp.includes(createHash('sha256').update(script).digest('base64')));
 const links=supportedLanguages.map(language=>({href:'/call?lang='+language}));
 vm.runInNewContext(script,{document:{getElementById:id=>nodes[id],querySelectorAll:()=>links},location,navigator:{clipboard:{writeText:async text=>{if(!allowed)throw Error('denied');copied=text;}}}});
 for(const link of links)assert.equal(link.href.split('#')[1],code);
 assert.equal(nodes.open.hidden,false);assert.equal(nodes.open.href,'novarehab://pair?invite='+code);
 const event={currentTarget:nodes.download,preventDefault(){}};const task=click(event);event.currentTarget=null;await task;
 assert.equal(location.href,nodes.download.href);assert.equal(nodes.steps.hidden,false);
 if(allowed)assert.equal(copied,'novarehab://pair?invite='+code);
 assert.equal(nodes.steps.textContent,text('web.install.'+(allowed?'copied':'clipboardDenied'),language));
});
for(const language of supportedLanguages)test(language+' invalid invitation is not copied or exposed in language links',()=>{
 const nodes={download:{addEventListener(){}},open:{hidden:true},info:{}};
 const script=callPageFor(language).html.match(/<script>([\s\S]*)<\/script>/)[1];
 vm.runInNewContext(script,{document:{getElementById:id=>nodes[id],querySelectorAll:()=>{throw Error('invalid fragment must not propagate');}},location:{hash:'#<script>invalid</script>'}});
 assert.equal(nodes.open.hidden,true);assert.equal(nodes.info.textContent,text('web.install.inviteRequired',language));
});
