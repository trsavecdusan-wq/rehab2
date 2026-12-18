// Separate durable pairing collection; never stores media, SDP or transcripts.
import {createSign} from 'node:crypto';
import {gzipSync,gunzipSync} from 'node:zlib';
export function createCallStore({env=process.env,fetcher=fetch,now=Date.now}={}) {
  const access=firestoreAccess({env,fetcher,now});
  const project=env.FIRESTORE_MAIL_PROJECT;
  const base=`https://firestore.googleapis.com/v1/projects/${project}/databases/(default)/documents/novarehab_call_pairings`;
  async function request(owner,method,body,revision,collection=base){
    if(!/^[a-f0-9]{64}$/.test(owner))throw new Error('Invalid owner');
    const query=method==='PATCH'?(revision?'?currentDocument.updateTime='+encodeURIComponent(revision):'?currentDocument.exists=false'):'';
    return fetcher(collection+'/'+owner+query,{method,signal:AbortSignal.timeout(20000),headers:{Authorization:'Bearer '+await access(),'Content-Type':'application/json'},...(body?{body:JSON.stringify(body)}:{})});
  }
  const reportBase=base.replace('/novarehab_call_pairings','/novarehab_call_reports');
  let nextCleanup=0,cleaning;
  async function reportRequest(owner,id,method,body,revision){
    if(!/^[a-f0-9]{64}$/.test(owner)||!/^[a-f0-9]{48}$/.test(id))throw new Error('Invalid report identity');
    const query=['PATCH','DELETE'].includes(method)?(revision?'?currentDocument.updateTime='+encodeURIComponent(revision):'?currentDocument.exists=false'):'';
    return fetcher(reportBase+'/'+owner+'_'+id+query,{method,signal:AbortSignal.timeout(20000),headers:{Authorization:'Bearer '+await access(),'Content-Type':'application/json'},...(body?{body:JSON.stringify(body)}:{})});
  }
  return {
    usage:{
      async get(key){
        const r=await request(key,'GET',null,null,base.replace('novarehab_call_pairings','novarehab_ai_usage'));
        if(r.status===404)return null;
        if(!r.ok)throw Object.assign(new Error('Meter unavailable'),{status:503});
        const d=await r.json();
        return {revision:d.updateTime,record:JSON.parse(d.fields.record.stringValue)};
      },
      async put(key,record,revision){
        const r=await request(key,'PATCH',{fields:{record:{stringValue:JSON.stringify(record)}}},revision,
          base.replace('novarehab_call_pairings','novarehab_ai_usage'));
        if(!r.ok)throw Object.assign(new Error('Meter unavailable'),{status:[409,412].includes(r.status)?409:503});
      }
    },
    reports:{
      async cleanup(){
        if(now()<nextCleanup)return;if(cleaning)return cleaning;
        cleaning=(async()=>{
          const query=await fetcher(base.substring(0,base.lastIndexOf('/'))+':runQuery',{method:'POST',signal:AbortSignal.timeout(20000),headers:{Authorization:'Bearer '+await access(),'Content-Type':'application/json'},body:JSON.stringify({structuredQuery:{from:[{collectionId:'novarehab_call_reports'}],select:{fields:[{fieldPath:'expiresAt'}]},where:{fieldFilter:{field:{fieldPath:'expiresAt'},op:'LESS_THAN',value:{timestampValue:new Date(now()).toISOString()}}},limit:25}})});
          if(!query.ok)throw new Error('Report cleanup unavailable');const rows=await query.json();
          for(const row of rows){const d=row.document;if(!d)continue;const identity=d.name?.split('/').pop();
            if(!/^[a-f0-9]{64}_[a-f0-9]{48}$/.test(identity||'')||!d.updateTime)throw new Error('Invalid cleanup identity');
            const r=await reportRequest(identity.slice(0,64),identity.slice(65),'DELETE',null,d.updateTime);
            if(!r.ok&&![404,409,412].includes(r.status))throw new Error('Report cleanup unavailable');
          }
          nextCleanup=now()+(rows.length>=25?60000:3600000);
        })().finally(()=>{cleaning=null});return cleaning;
      },
      async get(owner,id){
        const r=await reportRequest(owner,id,'GET');if(r.status===404)return null;
        if(!r.ok)throw Object.assign(new Error('Report storage unavailable'),{status:503});const d=await r.json();
        if(Date.parse(d.fields.expiresAt.timestampValue)<=now()) {await reportRequest(owner,id,'DELETE',null,d.updateTime);return null;}
        const value=JSON.parse(gunzipSync(Buffer.from(d.fields.payload.bytesValue,'base64'),{maxOutputLength:2*1024*1024}));
        return {...value,revision:d.updateTime};
      },
      async put(owner,id,value){
        const {revision,...record}=value,payload=gzipSync(JSON.stringify(record));
        if(payload.length>900000)throw Object.assign(new Error('Report size limit'),{status:413});
        const r=await reportRequest(owner,id,'PATCH',{fields:{payload:{bytesValue:payload.toString('base64')},expiresAt:{timestampValue:new Date(record.expires).toISOString()}}},revision);
        if([409,412].includes(r.status))throw Object.assign(new Error('Report changed; retry'),{status:409});
        if(!r.ok)throw Object.assign(new Error('Report storage unavailable'),{status:503});return (await r.json()).updateTime;
      }
    },
    async get(owner){const r=await request(owner,'GET');if(r.status===404)return {contacts:{},history:[],revision:null};if(!r.ok)throw new Error('Pairing read failed');const d=await r.json();return {contacts:JSON.parse(d.fields.record.stringValue),history:JSON.parse(d.fields.history?.stringValue||'[]'),revision:d.updateTime};},
    async put(owner,record){const r=await request(owner,'PATCH',{fields:{record:{stringValue:JSON.stringify(record.contacts)},history:{stringValue:JSON.stringify(record.history||[])}}},record.revision);if([409,412].includes(r.status))throw Object.assign(new Error('Retry pairing update'),{status:409});if(!r.ok)throw new Error('Pairing write failed');return (await r.json()).updateTime;}
  };
}

export function firestoreAccess({env,fetcher,now}){
  let token='', expires=0;
  const project=env.FIRESTORE_MAIL_PROJECT;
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
  return access;
}
