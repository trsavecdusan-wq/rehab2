// Server-only Firestore ledger: hashed identities and receipts, never mail bodies.
import {createHash,createSign} from 'node:crypto';
const fail=()=>Object.assign(new Error('Mail ledger unavailable'),{status:503});
const hash=s=>createHash('sha256').update(s).digest('hex');
const encoded=o=>Buffer.from(JSON.stringify(o)).toString('base64url');
export function createMailLedger({env=process.env,fetcher=fetch,now=Date.now}={}) {
  const project=env.FIRESTORE_MAIL_PROJECT, email=env.FIRESTORE_MAIL_CLIENT_EMAIL;
  if(!/^[a-z][a-z0-9-]{4,28}[a-z0-9]$/.test(project||'') ||
    !email?.endsWith(`@${project}.iam.gserviceaccount.com`) || !env.FIRESTORE_MAIL_PRIVATE_KEY_B64)throw fail();
  const key=Buffer.from(env.FIRESTORE_MAIL_PRIVATE_KEY_B64,'base64').toString('utf8');
  const base=`https://firestore.googleapis.com/v1/projects/${project}/databases/(default)/documents`;
  const collection='novarehab_mail_receipts';
  let token,expires=0,refresh,maintenance,nextMaintenance=0;
  async function access() {
    if(token&&now()<expires)return token;
    if(!refresh)refresh=(async()=>{
      const iat=Math.floor(now()/1000);
      const unsigned=encoded({alg:'RS256',typ:'JWT'})+'.'+encoded({iss:email,
        scope:'https://www.googleapis.com/auth/datastore',aud:'https://oauth2.googleapis.com/token',iat,exp:iat+3600});
      let signature;try{signature=createSign('RSA-SHA256').update(unsigned).sign(key,'base64url');}catch{throw fail();}
      const r=await fetcher('https://oauth2.googleapis.com/token',{method:'POST',signal:AbortSignal.timeout(20000),
        headers:{'Content-Type':'application/x-www-form-urlencoded'},body:new URLSearchParams({grant_type:'urn:ietf:params:oauth:grant-type:jwt-bearer',assertion:unsigned+'.'+signature}).toString()});
      if(!r.ok)throw fail();const d=await r.json();
      if(typeof d.access_token!=='string'||!d.access_token||!Number.isFinite(d.expires_in)||d.expires_in<=60)throw fail();
      token=d.access_token;expires=now()+(Math.min(d.expires_in,3600)-60)*1000;return token;
    })().catch(()=>{throw fail();}).finally(()=>{refresh=null;});
    return refresh;
  }
  async function call(url,method='GET',body) {
    try {return await fetcher(url,{method,signal:AbortSignal.timeout(20000),headers:{Authorization:`Bearer ${await access()}`,'Content-Type':'application/json'},...(body?{body:JSON.stringify(body)}:{})});}
    catch{throw fail();}
  }
  const address=k=>`${base}/${collection}/${hash(k)}`;
  async function cleanup() {
    if(now()<nextMaintenance)return;
    if(!maintenance)maintenance=(async()=>{
      const r=await call(base+':runQuery','POST',{structuredQuery:{from:[{collectionId:collection}],where:{fieldFilter:{field:{fieldPath:'expiresAt'},op:'LESS_THAN',value:{timestampValue:new Date(now()).toISOString()}}},limit:50}});
      if(!r.ok)throw fail();const rows=await r.json();if(!Array.isArray(rows))throw fail();
      for(const row of rows){const d=row.document;if(!d)continue;
        if(!d.name?.startsWith(`projects/${project}/databases/(default)/documents/${collection}/`)||!d.updateTime)throw fail();
        const r=await call('https://firestore.googleapis.com/v1/'+d.name+'?currentDocument.updateTime='+encodeURIComponent(d.updateTime),'DELETE');
        if(!r.ok&&![404,409,412].includes(r.status))throw fail();
      }
      // Bounded opportunistic cleanup; no paid TTL or cron job. Idle services
      // retain only hashed receipt metadata until their next authenticated use.
      nextMaintenance=now()+(rows.length>=50?60000:3600000);
    })().finally(()=>{maintenance=null;});
    return maintenance;
  }
  return {
    async ready(){
      const r=await call(`${base}/${collection}?pageSize=1`);if(!r.ok)throw fail();
      await cleanup();return true;
    },
    async get(k){
      const r=await call(address(k));if(r.status===404)return null;if(!r.ok)throw fail();
      try{return JSON.parse((await r.json()).fields.record.stringValue);}catch{throw fail();}
    },
    async put(k,v,onlyNew=false){
      // Restrict the adapter to the established mail receipt schema.
      if(Object.keys(v).some(k=>!['fingerprint','createdAt','provider','accepted','providerId','state'].includes(k)))throw fail();
      const r=await call(address(k)+(onlyNew?'?currentDocument.exists=false':''),'PATCH',{fields:{record:{stringValue:JSON.stringify(v)},expiresAt:{timestampValue:new Date(now()+7*86400000).toISOString()}}});
      if(onlyNew&&[409,412].includes(r.status))return false;if(!r.ok)throw fail();return true;
    }
  };
}
