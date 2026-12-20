// Run on a hosted Node 24 runner with --experimental-vm-modules.
// Parse ESM statically. Never evaluate backend code to inspect the graph.
import vm from 'node:vm';
import {readFileSync,readdirSync} from 'node:fs';
import {pathToFileURL} from 'node:url';
import assert from 'node:assert/strict';

const read=file=>readFileSync(new URL('../'+file,import.meta.url),'utf8');

export function verifyGraph(modules){
  const done=new Set();
  function visit(id,path){
    assert.ok(Object.hasOwn(modules,id),'Unregistered module '+id);
    assert.ok(!path.includes(id),'Cycle '+[...path,id].join(' -> '));
    if(done.has(id))return;
    const m=modules[id];
    for(const child of m.uses){
      visit(child,[...path,id]);
      if(m.target==='runtime')assert.equal(modules[child].target,'runtime','Isolated import by '+id);
    }
    done.add(id);
  }
  for(const id of Object.keys(modules))visit(id,[]);
}

export function inspect(){
  const {schema,modules}=JSON.parse(read('docs/MODULES.json'));
  assert.equal(schema,1);
  verifyGraph(modules);
  const files=readdirSync(new URL('../backend/',import.meta.url),{recursive:true})
    .map(x=>x.replaceAll('\\','/')).filter(x=>!x.split('/').includes('node_modules'));
  const production=files.filter(x=>x.endsWith('.mjs')&&!x.endsWith('.test.mjs')&&
    !['test.mjs','call-test-fixture.mjs'].includes(x));
  assert.deepEqual(production.sort(),Object.keys(modules).map(id=>id+'.mjs').sort());
  const docker=read('backend/Dockerfile').split(/\r?\n/).filter(x=>x.startsWith('COPY '))
    .flatMap(x=>x.trim().split(/\s+/).slice(1,-1)).filter(x=>x.endsWith('.mjs'));
  assert.deepEqual(docker.sort(),Object.keys(modules).filter(id=>modules[id].target==='runtime')
    .map(id=>id+'.mjs').sort());
  for(const [id,m] of Object.entries(modules)){
    assert.ok(m.responsibility && m.api.length && Number.isSafeInteger(m.version) && m.version>0);
    assert.ok(['runtime','isolated'].includes(m.target) && files.includes(m.test) && m.test.endsWith('.test.mjs'),id);
    const code=read('backend/'+id+'.mjs');
    assert.ok(code.split('\n').length<=m.maxLines,'Review module size '+id);
    const esm=new vm.SourceTextModule(code,{identifier:id});
    const imports=esm.moduleRequests?.map(x=>x.specifier)??esm.dependencySpecifiers;
    const local=imports.filter(x=>!x.startsWith('node:'));
    assert.deepEqual([...new Set(local)].sort(),m.uses.map(x=>'./'+x+'.mjs').sort(),id);
    // Only the two existing late-loaded cloud SDK clients may use import().
    const fixed=code.replace(/\bimport\s*\(\s*['"]@aws-sdk\/(?:client-s3|s3-request-presigner)['"]\s*\)/g,'');
    assert.ok(!/\b(?:import|require)\s*\(/.test(fixed),'Review dynamic dependency '+id);
  }
  return modules;
}

export function impact(modules,ids){
  const changed=new Set(ids.length?ids:Object.keys(modules));
  for(const id of changed)assert.ok(Object.hasOwn(modules,id),'Unknown module '+id);
  for(const source of changed)for(const [id,m] of Object.entries(modules))if(m.uses.includes(source))changed.add(id);
  return {affected:[...changed].sort(),tests:[...new Set([...changed].map(id=>modules[id].test))].sort()};
}

if(process.argv[1] && import.meta.url===pathToFileURL(process.argv[1]).href)
  console.log(JSON.stringify(impact(inspect(),process.argv.slice(2))));
