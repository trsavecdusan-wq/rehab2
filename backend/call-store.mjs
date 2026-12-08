// Separate durable pairing collection; never stores media, SDP or transcripts.
import {createSign} from 'node:crypto';
export function createCallStore({env=process.env,fetcher=fetch,now=Date.now}={}) {
  let token='', expires=0;
  const project=env.FIRESTORE_MAIL_PROJECT;
  const base=`https://firestore.googleapis.com/v1/projects/${project}/databases/(default)/documents/novarehab_call_pairings`;
  async function access(){
    if(token && now()<expires)return token;
    if(!project || !env.FIRESTORE_MAIL_CLIENT_EMAIL || !env.FIRESTORE_MAIL_PRIVATE_KEY_B64)throw new Error('Pairing storage unavailable');
    const enc=x=>Buffer.from(JSON.stringify(x)).toString('base64url'), iat=Math.floor(now()/1000);
    const unsigned=enc({alg:'RS256',typ:'JWT'})+'.'+enc({iss:env.FIRESTORE_MAIL_CLIENT_EMAIL,scope:'https://www.googleapis.com/auth/datastore',aud:'https://oauth2.googleapis.com/token',iat,exp:iat+3600});
    const signature=createSign('RSA-SHA256').update(unsigned).sign(Buffer.from(env.FIRESTORE_MAIL_PRIVATE_KEY_B64,'base64').toString(),'base64url');
    const r=await fetcher('https://oauth2.googleapis.com/token',{method:'POST',signal:AbortSignal.timeout(20000),body:new URLSearchParams({grant_type:'urn:ietf:params:oauth:grant-type:jwt-bearer',assertion:unsigned+'.'+signature})});
    if(!r.ok)throw new Error('Pairing storage unavailable'); const d=await r.json();
    if(!d.access_token)throw new Error('Pairing storage unavailable'); token=d.access_token;expires=now()+3000000;return token;
  }
  async function request(owner,method,body,revision){
    if(!/^[a-f0-9]{64}$/.test(owner))throw new Error('Invalid owner');
    const query=method==='PATCH'?(revision?'?currentDocument.updateTime='+encodeURIComponent(revision):'?currentDocument.exists=false'):'';
    return fetcher(base+'/'+owner+query,{method,signal:AbortSignal.timeout(20000),headers:{Authorization:'Bearer '+await access(),'Content-Type':'application/json'},...(body?{body:JSON.stringify(body)}:{})});
  }
  return {
    async get(owner){const r=await request(owner,'GET');if(r.status===404)return {contacts:{},history:[],revision:null};if(!r.ok)throw new Error('Pairing read failed');const d=await r.json();return {contacts:JSON.parse(d.fields.record.stringValue),history:JSON.parse(d.fields.history?.stringValue||'[]'),revision:d.updateTime};},
    async put(owner,record){const r=await request(owner,'PATCH',{fields:{record:{stringValue:JSON.stringify(record.contacts)},history:{stringValue:JSON.stringify(record.history||[])}}},record.revision);if([409,412].includes(r.status))throw Object.assign(new Error('Retry pairing update'),{status:409});if(!r.ok)throw new Error('Pairing write failed');return (await r.json()).updateTime;}
  };
}
