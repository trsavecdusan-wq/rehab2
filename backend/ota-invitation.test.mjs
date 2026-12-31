import test from 'node:test';
import assert from 'node:assert/strict';
import {createHash} from 'node:crypto';
import {createCalls} from './call-test-fixture.mjs';
import {createBackend} from './server.mjs';

test('a fresh installation invitation keeps the original phone paired after restart',async()=>{
  const records=new Map();
  const store={get:async k=>structuredClone(records.get(k)||{contacts:{}}),put:async(k,v)=>records.set(k,structuredClone(v))};
  const owner='fixture-tablet'.repeat(4),prefix=createHash('sha256').update(owner).digest('hex')+'.';
  let api=createCalls({store});
  const tablet=action=>api(action,{contact:'fixture',incoming:true,outgoing:true},owner,true);
  await tablet('configure');
  for(const secret of ['a'.repeat(64),'b'.repeat(64)]){
    const {invite}=await tablet('invite');
    await api('claim',{invite,secret},prefix+secret,false);
  }
  api=createCalls({store});
  for(const secret of ['a'.repeat(64),'b'.repeat(64)])
    assert.equal((await api('status',{},prefix+secret,false)).approved,true);
});

test('invitation download uses the verified private release only and fails closed',async t=>{
  let current=null;
  const server=createBackend({installation:async()=>current});
  await new Promise(resolve=>server.listen(0,'127.0.0.1',resolve));
  t.after(()=>server.close());
  const base='http://127.0.0.1:'+server.address().port+'/call';
  const page=await (await fetch(base)).text();
  assert.match(page,/href="\/call\/download"/);
  const download=()=>fetch(base+'/download',{redirect:'manual'});
  assert.equal((await download()).status,503);
  current={version:'1.2.1112',url:'https://example.invalid/fixture.apk'};
  const response=await download();
  assert.equal(response.status,302);
  assert.equal(response.headers.get('location'),current.url+'#download');
  assert.equal(response.headers.get('referrer-policy'),'no-referrer');
});
