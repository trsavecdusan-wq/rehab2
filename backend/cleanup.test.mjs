import {test} from 'node:test';
import assert from 'node:assert/strict';
import {cleanupExpired} from './cleanup.mjs';
test('capture-age cleanup dry run, deletion, restart and failed delete retry',async()=>{
 const root='novarehab/'+'a'.repeat(64)+'/patient/';
 const rows=new Map([[root+'old/clip.json',{expires:10,createdAt:1}],[root+'young/clip.json',{expires:200}]]);
 const blobs=new Set([root+'old/event.zip',root+'young/event.zip']);let fail=true,puts=0;
 const storage={async *keys(){yield*rows.keys();},async get(k){return rows.get(k);},async put(k,v){puts++;rows.set(k,v);},
   async remove(k){if(fail)throw Error('offline');blobs.delete(k);},async exists(k){return blobs.has(k);}};
 const dry=await cleanupExpired({storage,now:()=>100});assert.equal(dry.eligible,1);assert.equal(blobs.size,2);
 const interrupted=await cleanupExpired({storage,now:()=>100,dryRun:false});assert.equal(interrupted.failed,1);assert.equal(rows.get(root+'old/clip.json').deleted,true);
 fail=false;const retried=await cleanupExpired({storage,now:()=>100,dryRun:false});assert.equal(retried.deleted,1);assert.equal(blobs.size,1);assert(blobs.has(root+'young/event.zip'));
 const repeated=await cleanupExpired({storage,now:()=>150,dryRun:false});assert.equal(repeated.failed,0);assert.equal(blobs.size,1);
 assert.equal(repeated.deleted,0);assert.equal(puts,1);assert.equal(rows.get(root+'old/clip.json').cleanupAt,100);
});
