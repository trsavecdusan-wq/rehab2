import {test} from 'node:test';
import assert from 'node:assert/strict';
import {verifyGraph} from '../tools/module-graph.mjs';
import {execFileSync} from 'node:child_process';
import {readFileSync} from 'node:fs';
import {fileURLToPath} from 'node:url';
const {modules}=JSON.parse(readFileSync(new URL('../docs/MODULES.json',import.meta.url)));

test('real ESM graph, tests, size, Docker boundary, transitive impact and negative cases',()=>{
  const script=fileURLToPath(new URL('../tools/module-graph.mjs',import.meta.url));
  const result=JSON.parse(execFileSync(process.execPath,['--experimental-vm-modules',script,'feature-policy'],{encoding:'utf8'}));
  assert.deepEqual(result,{affected:['feature-policy','profile-access','workspace','workspace-host','workspace-inbox'],tests:['profile-access.test.mjs','workspace-host.test.mjs','workspace.test.mjs']});
  assert.throws(()=>verifyGraph({a:{uses:['b']},b:{uses:['a']}}),/Cycle/);
  assert.throws(()=>verifyGraph({a:{uses:['b'],target:'runtime'},b:{uses:[],target:'isolated'}}),/Isolated/);
  assert.throws(()=>verifyGraph({a:{uses:['b']}}),/Unregistered/);
});

test('named v1 module interfaces are present',async()=>{
  for(const [id,m] of Object.entries(modules)){
    const api=await import('./'+id+'.mjs');
    assert.deepEqual(Object.keys(api).sort(),[...m.api].sort(),id);
  }
});
