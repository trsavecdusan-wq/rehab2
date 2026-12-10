// Test-only adapter; production always uses the private Firestore report store.
import {createCalls as realCalls} from './calls.mjs';
const stores=new WeakMap();
export function memoryReports(){const rows=new Map();let revision=0;return {
 async get(owner,id){return structuredClone(rows.get(owner+':'+id)||null)},
 async put(owner,id,value){const k=owner+':'+id,old=rows.get(k);if(old?.revision!==value.revision)throw Object.assign(Error('conflict'),{status:409});const r=String(++revision);rows.set(k,structuredClone({...value,revision:r}));return r;}
};}
export function createCalls(options){let reports=options.reports||stores.get(options.store);if(!reports){reports=memoryReports();stores.set(options.store,reports);}return realCalls({...options,reports});}
