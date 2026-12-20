import {createSign} from 'node:crypto';
// Sends only opaque call/contact IDs and expiry. No names, media or credentials in pushes.
export function createCallPush({env=process.env,fetcher=fetch,now=Date.now}={}){
 let accessToken='',until=0;
 const project=env.CALL_FCM_PROJECT||env.FIRESTORE_MAIL_PROJECT;
 const email=env.CALL_FCM_CLIENT_EMAIL||env.FIRESTORE_MAIL_CLIENT_EMAIL;
 const key=env.CALL_FCM_PRIVATE_KEY_B64||env.FIRESTORE_MAIL_PRIVATE_KEY_B64;
 async function access(){
  if(accessToken&&now()<until)return accessToken;
  if(!project||!email||!key)throw Error('Call push not configured');
  const enc=x=>Buffer.from(JSON.stringify(x)).toString('base64url'),iat=Math.floor(now()/1000);
  const value=enc({alg:'RS256',typ:'JWT'})+'.'+enc({iss:email,scope:'https://www.googleapis.com/auth/firebase.messaging',aud:'https://oauth2.googleapis.com/token',iat,exp:iat+3600});
  const signature=createSign('RSA-SHA256').update(value).sign(Buffer.from(key,'base64').toString(),'base64url');
  const r=await fetcher('https://oauth2.googleapis.com/token',{method:'POST',signal:AbortSignal.timeout(10000),body:new URLSearchParams({grant_type:'urn:ietf:params:oauth:grant-type:jwt-bearer',assertion:value+'.'+signature})});
  if(!r.ok)throw Error('Call push authorization failed');const d=await r.json();if(!d.access_token)throw Error('Call push authorization failed');accessToken=d.access_token;until=now()+3000000;return accessToken;
 }
 return async(token,id,event,expires,contact)=>{
  if(!token)return {sent:false,reason:'unregistered'};
  const ward=event==='ward_refresh'||event==='ward_clear';
  const message={token,data:{type:'novarehab_call',id,event,expires:String(expires),...(typeof contact==='string'&&/^[A-Za-z0-9_-]{1,160}$/.test(contact)?{contact}:{})},android:{priority:'high',ttl:event==='ring'?'45s':'0s',restricted_package_name:'com.rehab2'}};
  if(ward){
    message.data={type:'novarehab_ward',event,expires:String(expires)};
    message.android.ttl='30s';
    message.android.collapse_key='ward';
  }
  const r=await fetcher('https://fcm.googleapis.com/v1/projects/'+encodeURIComponent(project)+'/messages:send',{method:'POST',signal:AbortSignal.timeout(10000),headers:{Authorization:'Bearer '+await access(),'Content-Type':'application/json'},body:JSON.stringify({message})});
  if(!r.ok)throw Error('Call push delivery failed');return {sent:true};
 };
}
