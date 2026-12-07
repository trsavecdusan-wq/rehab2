import test from 'node:test';
import assert from 'node:assert/strict';
import vm from 'node:vm';
import {callPage} from './call-page.mjs';
import {createHash} from 'node:crypto';
for(const allowed of [true,false])test('download handoff '+(allowed?'copies invitation':'offers fallback when clipboard denied'),async()=>{
 let click,copied;const nodes={download:{href:'https://example.test/fixture.apk',addEventListener:(e,fn)=>click=fn},steps:{hidden:true},open:{hidden:true},info:{}};
 const code='a'.repeat(64)+'.'+'b'.repeat(48),location={hash:'#'+code};
 const script=callPage.html.match(/<script>([\s\S]*)<\/script>/)[1];assert.ok(callPage.csp.includes(createHash('sha256').update(script).digest('base64')));
 vm.runInNewContext(script,{document:{getElementById:id=>nodes[id]},location,navigator:{clipboard:{writeText:async text=>{if(!allowed)throw Error('denied');copied=text;}}}});
 assert.equal(nodes.open.hidden,false);assert.equal(nodes.open.href,'novarehab://pair?invite='+code);
 const event={currentTarget:nodes.download,preventDefault(){}};const task=click(event);event.currentTarget=null;await task;
 assert.equal(location.href,nodes.download.href);assert.equal(nodes.steps.hidden,false);
 if(allowed)assert.equal(copied,'novarehab://pair?invite='+code);else assert.match(nodes.steps.textContent,/odprti zavihek/);
});
