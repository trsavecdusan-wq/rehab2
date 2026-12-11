import {test} from 'node:test';
import assert from 'node:assert/strict';
import {readFile,mkdtemp,copyFile,rm,cp} from 'node:fs/promises';
import {tmpdir} from 'node:os';
import {join} from 'node:path';
import {pathToFileURL} from 'node:url';

test('production Docker COPY set contains every runtime module and can start the HTTP server',async()=>{
 const docker=await readFile(new URL('Dockerfile',import.meta.url),'utf8');
 const files=docker.split(/\r?\n/).filter(x=>x.startsWith('COPY ')).flatMap(x=>x.trim().split(/\s+/).slice(1,-1)).filter(x=>x.endsWith('.mjs'));
 const dir=await mkdtemp(join(tmpdir(),'rehab-container-test-'));
 let server;
 try{
  for(const file of files)await copyFile(new URL(file,import.meta.url),join(dir,file));
  for(const line of docker.split(/\r?\n/).filter(x=>x.startsWith('COPY '))){const fields=line.trim().split(/\s+/);if(fields[1].endsWith('/')&&fields.length===3)await cp(new URL(fields[1],import.meta.url),join(dir,fields[2]),{recursive:true});}
  const {createBackend}=await import(pathToFileURL(join(dir,'server.mjs')).href);
  server=createBackend({deviceHashes:[],apiKey:''});await new Promise(r=>server.listen(0,'127.0.0.1',r));
  const response=await fetch('http://127.0.0.1:'+server.address().port+'/');assert.equal(response.status,200);
  assert.match(await response.text(),/REHAB/i);
 }finally{if(server){server.closeAllConnections();await new Promise(r=>server.close(r));}await rm(dir,{recursive:true,force:true});}
});
