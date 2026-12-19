import {createHash} from 'node:crypto';
import {createGmail,gmailConfigured,gmailRaw} from './gmail.mjs';
import {createMailLedger} from './mail-ledger.mjs';
import {draftAttachments} from './mail-attachments.mjs';
import {mailSubject,supportedLanguages} from './localization.mjs';
const digest=x=>createHash('sha256').update(x).digest('hex');
const validId=x=>typeof x==='string' && /^[a-zA-Z0-9_-]{1,80}$/.test(x);
const fail=(status,message)=>Object.assign(new Error(message),{status});

/** Durable storage is mandatory, including for delivery deduplication. No Render local files. */
export function createDelivery({env=process.env,fetcher=fetch,now=Date.now,storage=null,mailLedger=null}={}) {
  const provider=env.MAIL_PROVIDER||'resend';
  const mailConfigured=()=>provider==='gmail'?gmailConfigured(env):provider==='resend'&&!!env.RESEND_API_KEY&&!!env.REPORT_FROM;
  const gmail=createGmail({env,fetcher,now});
  let cachedStorage;
  let ledger;
  async function mailStore() {
    if(mailLedger)return mailLedger;
    if(env.MAIL_LEDGER!=='firestore')return store();
    // Never silently switch away from existing S3 receipts and replay mail.
    if(env.PRIVATE_S3_BUCKET||storage)throw fail(503,'Mail ledger migration requires review');
    if(!ledger)ledger=createMailLedger({env,fetcher,now});
    await ledger.ready();return ledger;
  }
  async function store() {
    if(storage)return storage;
    if(!env.PRIVATE_S3_BUCKET || !env.AWS_REGION || env.PRIVATE_STORAGE_RETENTION_DAYS!=='7') throw fail(503,'Service not configured');
    if(!cachedStorage)cachedStorage=(async()=>{
      const sdk=await import('@aws-sdk/client-s3');
      const {getSignedUrl}=await import('@aws-sdk/s3-request-presigner');
      const client=new sdk.S3Client({region:env.AWS_REGION, ...(env.PRIVATE_S3_ENDPOINT?{endpoint:env.PRIVATE_S3_ENDPOINT,forcePathStyle:true}:{})});
      const Bucket=env.PRIVATE_S3_BUCKET;
      // Deployment must explicitly configure private access and a seven-day lifecycle first.
      const access=await client.send(new sdk.GetPublicAccessBlockCommand({Bucket}));
      if(!['BlockPublicAcls','IgnorePublicAcls','BlockPublicPolicy','RestrictPublicBuckets'].every(k=>access.PublicAccessBlockConfiguration?.[k]))throw fail(503,'Private storage protection missing');
      const versioning=await client.send(new sdk.GetBucketVersioningCommand({Bucket}));
      if(versioning.Status)throw fail(503,'A never-versioned dedicated bucket is required for verified media deletion');
      const lifecycle=await client.send(new sdk.GetBucketLifecycleConfigurationCommand({Bucket}));
      if(!lifecycle.Rules?.some(r=>r.Status==='Enabled' && (r.Filter?.Prefix??r.Prefix)==='novarehab/' && r.Expiration?.Days===7))throw fail(503,'Storage expiry not configured');
      return {
        async get(Key){try{return JSON.parse(await (await client.send(new sdk.GetObjectCommand({Bucket,Key}))).Body.transformToString());}catch(e){if(e.$metadata?.httpStatusCode===404)return null;throw e;}},
        async put(Key,value,onlyNew=false){try{await client.send(new sdk.PutObjectCommand({Bucket,Key,Body:JSON.stringify(value),ContentType:'application/json',ServerSideEncryption:'AES256',...(onlyNew?{IfNoneMatch:'*'}:{})}));return true;}catch(e){if(onlyNew&&e.$metadata?.httpStatusCode===412)return false;throw e;}},
        async blob(Key,Body){await client.send(new sdk.PutObjectCommand({Bucket,Key,Body,ContentType:'application/zip',ContentDisposition:'attachment; filename="novarehab-event.zip"',ServerSideEncryption:'AES256',IfNoneMatch:'*'})).catch(e=>{if(e.$metadata?.httpStatusCode!==412)throw e;});},
        async remove(Key){await client.send(new sdk.DeleteObjectCommand({Bucket,Key}));},
        async link(Key,seconds=900){return getSignedUrl(client,new sdk.GetObjectCommand({Bucket,Key}),{expiresIn:seconds});}
      };
    })().catch(e=>{cachedStorage=null;throw e;});
    return cachedStorage;
  }
  const pending=new Map();
  async function once(key,body,action){
    const fingerprint=digest(JSON.stringify([body.to,body.kind,body.text,body.attachments||[],body.language]));
    const other=pending.get(key);
    if(other){
      if(other.fingerprint!==fingerprint)throw fail(409,'Concurrent report content differs');
      return other.task;
    }
    const task=action();pending.set(key,{task,fingerprint});
    try{return await task;}finally{pending.delete(key);}
  }
  return async function handle(path,method,body,owner,checkGrant) {
    if(!path.startsWith('/v1/delivery/'))return null;
    if(method!=='POST')throw fail(405,'POST required');
    if(path==='/v1/delivery/status') {
      let privateStorage=false;try{await store();privateStorage=true;}catch{}
      let mail=false;try{if(mailConfigured()){await mailStore();mail=true;}}catch{}
      return {code:200,data:{protocol:1,mail,localizedMail:1,reportLanguages:supportedLanguages,privateStorage,retentionDays:7,linkSeconds:900}};
    }
    if(!validId(body.id)||!validId(body.patient))throw fail(400,'Invalid record identity');
    const root=`novarehab/${owner}/${body.patient}/${body.id}`;
    const s=await (path==='/v1/delivery/report'?mailStore():store());
    if(path==='/v1/delivery/report')return once(root,body,async()=>{
      if(!mailConfigured())throw fail(503,'Mail service not configured');
      if(!Array.isArray(body.to)||body.to.length<1||body.to.length>3||body.to.some(a=>typeof a!=='string'||a.length>254||!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(a)))throw fail(400,'Invalid recipients');
      if(typeof body.text!=='string'||body.text.length>24000||typeof body.kind!=='string'||!['startup','events','test','call'].includes(body.kind))throw fail(400,'Invalid report');
      if(body.language!==undefined&&(!supportedLanguages.includes(body.language)||body.to.length!==1))throw fail(400,'One recipient and supported language required');
      if(!Number.isFinite(body.createdAt)||body.createdAt>now()+60000||now()-body.createdAt>23*3600000)throw fail(410,'Retry window expired; do not resend automatically');
      const attachments=draftAttachments(body.attachments,body.kind);
      // Preserve fingerprints of existing text-only queued mail across upgrades.
      const key=root+'/mail.json', fingerprint=digest(JSON.stringify([body.to,body.kind,body.text,...(attachments.length?[attachments]:[]),...(body.language!==undefined?[body.language]:[])]));
      let record=await s.get(key);
      if(record?.fingerprint!==fingerprint&&record)throw fail(409,'Identity reused with different content');
      if(record?.accepted)return {code:200,data:{state:'accepted',providerId:record.providerId,duplicate:true}};
      if(!record){record={fingerprint,createdAt:body.createdAt,provider};if(!await s.put(key,record,true)){record=await s.get(key);if(record?.fingerprint!==fingerprint)throw fail(409,'Identity conflict');if(record?.accepted)return {code:200,data:{state:'accepted',providerId:record.providerId,duplicate:true}};}}
      if((record.provider||'resend')!==provider)throw fail(409,'Mail provider changed; manual review required');
      // Keep provider choice durable: a configuration change must not replay an
      // uncertain delivery through a different provider. Legacy records are Resend.
      if(provider==='gmail') {
        const raw=gmailRaw({from:env.REPORT_FROM,to:body.to,kind:body.kind,text:body.text,createdAt:body.createdAt,messageId:digest(root),attachments,language:body.language});
        const attemptKey=root+'/gmail-attempt.json';
        if(await s.get(attemptKey))throw fail(409,'Gmail attempt already recorded; manual review required');
        // Token failures are safe to retry: no send has started yet.
        const access=await gmail.accessToken();
        await checkGrant?.();
        if(!await s.put(attemptKey,{createdAt:body.createdAt,fingerprint,state:'attempted'},true))throw fail(409,'Gmail attempt already recorded; manual review required');
        // A revocation after recording the attempt leaves an uncertain
        // receipt for review. Never retry by silently using another sender.
        await checkGrant?.();
        const providerId=await gmail.send(raw,access);
        await s.put(key,{...record,accepted:true,providerId});
        return {code:200,data:{state:'accepted',providerId}};
      }
      await checkGrant?.();
      const r=await fetcher('https://api.resend.com/emails',{method:'POST',signal:AbortSignal.timeout(20000),headers:{Authorization:`Bearer ${env.RESEND_API_KEY}`,'Content-Type':'application/json','Idempotency-Key':digest(root)},body:JSON.stringify({from:env.REPORT_FROM,to:body.to,subject:mailSubject(body.kind,body.language),text:body.text,...(attachments.length?{attachments}:{})})});
      if(!r.ok)throw fail(502,'Mail provider did not accept report');
      const result=await r.json();if(typeof result.id!=='string')throw fail(502,'Invalid mail receipt');
      await s.put(key,{...record,accepted:true,providerId:result.id});
      return {code:200,data:{state:'accepted',providerId:result.id}};
    });
    if(path==='/v1/delivery/clip') {
      if(body.sharingConsent!==true)throw fail(403,'Separate sharing consent required');
      if(typeof body.zip!=='string'||body.zip.length>2_800_000||!/^[A-Za-z0-9+/]*={0,2}$/.test(body.zip))throw fail(400,'Bounded event bundle required');
      const bytes=Buffer.from(body.zip,'base64');if(bytes.length<4||bytes.length>2_000_000||bytes.readUInt32LE(0)!==0x04034b50)throw fail(400,'Bounded private ZIP event bundle required');
      const fingerprint=digest(bytes), key=root+'/clip.json', previous=await s.get(key);
      if(previous?.deleted)throw fail(410,'Clip revoked');
      if(previous&&previous.fingerprint!==fingerprint)throw fail(409,'Clip identity reused');
      if(!Number.isFinite(body.createdAt)||body.createdAt>now()+60000||now()-body.createdAt>=7*86400000)throw fail(410,'Capture expired');
      const metadata=previous||{fingerprint,createdAt:body.createdAt,expires:body.createdAt+7*86400000};
      if(metadata.expires<=now())throw fail(410,'Clip expired');
      if(!await s.put(key,metadata,true)){
        const winner=await s.get(key);if(!winner||winner.deleted)throw fail(410,'Clip revoked');if(winner.fingerprint!==fingerprint)throw fail(409,'Clip identity reused');
      }
      await s.blob(root+'/event.zip',bytes);
      // Deletion wins, including a concurrent upload from another instance.
      if((await s.get(key))?.deleted){await s.remove(root+'/event.zip');throw fail(410,'Clip revoked');}
      return {code:200,data:{state:'stored_private',expires:metadata.expires,format:'Private event bundle; actual audio/photo/video contents are described by its manifest'}};
    }
    if(path==='/v1/delivery/clip-link') {
      const record=await s.get(root+'/clip.json');if(!record||record.deleted||record.expires<=now())throw fail(410,'Clip expired or revoked');
      const seconds=Math.min(900,Math.floor((record.expires-now())/1000));if(seconds<1)throw fail(410,'Capture expiry reached');
      return {code:200,data:{url:await s.link(root+'/event.zip',seconds),expiresIn:seconds}};
    }
    if(path==='/v1/delivery/clip-delete') {
      await s.put(root+'/clip.json',{deleted:true});await s.remove(root+'/event.zip');
      return {code:200,data:{deleted:true}};
    }
    throw fail(404,'Unknown delivery operation');
  };
}
