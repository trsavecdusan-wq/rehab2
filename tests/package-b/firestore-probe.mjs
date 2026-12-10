// Explicit opt-in integration probe. Reads existing server env locally, prints no credentials/content.
import {readFileSync} from 'node:fs';
import {randomBytes} from 'node:crypto';
import {createCallStore} from '../../backend/call-store.mjs';
const path=process.argv[2];if(!path)throw Error('Provide the existing private Firestore env file');
const env={};for(const line of readFileSync(path,'utf8').split(/\r?\n/)){const i=line.indexOf('=');if(i>0&&line.startsWith('FIRESTORE_MAIL_'))env[line.slice(0,i)]=line.slice(i+1).trim();}
const owner=randomBytes(32).toString('hex'),id=randomBytes(24).toString('hex');let stage='write';
try{
 const a=createCallStore({env}).reports;let value={state:'pending',rows:[{text:'SYNTHETIC INTEGRATION TEST'}],expires:Date.now()+60000};
 value.revision=await a.put(owner,id,value);stage='restart-read';const b=createCallStore({env}).reports,saved=await b.get(owner,id);
 if(saved.rows[0].text!==value.rows[0].text)throw Error('mismatch');stage='isolation';if(await b.get(randomBytes(32).toString('hex'),id)!==null)throw Error('isolation');
 stage='expired-cleanup';await b.put(owner,id,{...saved,expires:Date.now()-1});if(await b.get(owner,id)!==null)throw Error('expiry');
 console.log('VERIFIED: real private Firestore write/read across client restart, owner isolation, conditional expired-fixture deletion. No real patient records accessed.');
}catch(e){console.error('FAILED_TEST: Firestore integration stage='+stage+' status='+(e.status||'unavailable'));process.exitCode=1;}
