// Private F1 channel. A call credential alone is never a distribution grant.
import {createHash} from 'node:crypto';
import {Readable, Transform} from 'node:stream';
import {pipeline} from 'node:stream/promises';

const repo='trsavecdusan-wq/novarehab-trial', api='https://api.github.com/repos/'+repo;
const certificate='b253edef6ab6de917e70961c65d4d8b3cbc4727cbab109c6e9319e521583c51b';
const sha=data=>createHash('sha256').update(data).digest('hex');
const digest=s=>typeof s==='string' && /^[a-f0-9]{64}$/.test(s) && !/^0+$/.test(s);
const regular=n=>Number.isSafeInteger(n) && n>10188 && n<1010188 && n%2===0;
const label=n=>'1.2.'+(n-10188);
const requireOk=(ok,status=502)=>{if(!ok)throw Object.assign(Error('Private channel unavailable'),{status});};
async function bytes(response,limit) {
  requireOk(response.status===200 && response.body);
  let length=0;const chunks=[];
  for await(const part of response.body) {
    length+=part.length;requireOk(length<=limit);chunks.push(part);
  }
  return Buffer.concat(chunks);
}

// GitHub can stream a 200 or redirect to a signed asset. Never forward the
// GitHub credential, redirect URL or another release asset to an Android client.
async function asset(get,fetcher,info,signal){
  let r=await get('/releases/assets/'+info.id,true,signal);
  if(r.status===302){
    await r.body?.cancel();
    const u=new URL(r.headers.get('location'));
    requireOk(u.origin==='https://release-assets.githubusercontent.com' && !u.username && !u.password);
    r=await fetcher(u,{signal,redirect:'error'});
  }
  requireOk(r.status===200 && r.body);return r;
}

export function privateOta({fetcher=fetch,config=process.env}={}) {
  const active=new Set();
  return async function offer(identity,b,download){
    const id=sha('rehab-ota-v1:'+identity);
    const grant=JSON.parse(config.NR_OTA_GRANTS||'{}')?.[id];
    const undo=b.mode==='recovery';
    requireOk(b.mode===undefined || undo,403);
    // Explicit no-offer state for a provisioned device. It never authorizes a download.
    if(grant?.mode==='current'){
      requireOk(!download && !undo && regular(grant.from) && grant.from===b.from &&
        b.version===label(b.from) && digest(b.original) && grant.original===b.original,403);
      return {status:'current',from:b.from,original:b.original};
    }
    const installed=!undo && !download && grant?.mode===undefined && grant?.to===b.from;
    requireOk(grant && (undo ? grant.mode==='recovery' && Number.isSafeInteger(grant.until) &&
      grant.until>Date.now() && grant.until-Date.now()<=86400000 : grant.mode===undefined) && digest(grant.receipt) && regular(grant.from) && regular(grant.to) &&
      grant.to>=11288 && grant.to>grant.from && (undo||installed?grant.to:grant.from)===b.from && digest(b.original) &&
      b.version===label(b.from) && (!download || b.receipt===grant.receipt),403);
    const key=config.NR_OTA_READ;
    requireOk(typeof key==='string' && key.length>=20,503);
    requireOk(!active.has(id),429);active.add(id);
    let streaming=false;
    try {
      const {from,to,receipt}=grant,tag='beta-'+to+'-from-'+from;
      const timeout=AbortSignal.timeout(22000);
      const get=(path,binary=false,signal=timeout)=>fetcher(api+path,{signal,redirect:'manual',
        headers:{Authorization:'Bearer '+key,Accept:binary?'application/octet-stream':'application/vnd.github+json',
          'User-Agent':'NovaRehab-private-ota'}});
      const json=async path=>JSON.parse((await bytes(await get(path),131072)).toString());
      const target=await json('');
      requireOk(target.private===true && target.visibility==='private' && target.id===1504841338 &&
        target.full_name===repo && target.owner.id===275805248 && !target.fork && !target.archived);
      const rel=await json('/releases/tags/'+tag);
      requireOk(rel.tag_name===tag && rel.draft===false && rel.prerelease===true && rel.published_at &&
        Array.isArray(rel.assets) && rel.assets.length===4);
      const take=name=>{
        const item=rel.assets.find(a=>a.name===name);
        requireOk(item?.state==='uploaded' && Number.isSafeInteger(item.id) && item.id>0 &&
          Number.isSafeInteger(item.size) && item.size>0 && item.size<=536870912);
        return item;
      };
      const regularApk=take('rehab-release.apk'), recovery=take('recovery-only.apk');
      const proof=take('package.json'),index=take('private-ota.json');
      requireOk(proof.size<=16384 && proof.digest==='sha256:'+receipt);
      const raw=await bytes(await asset(get,fetcher,proof,timeout),16384);
      requireOk(raw.length===proof.size && sha(raw)===receipt);
      const p=JSON.parse(raw.toString());
      const matches=(row,n,code=n)=>Array.isArray(row)&&row.length===3&&row[0]==='com.rehab2'&&row[1]===label(n)&&row[2]===code;
      requireOk(matches(p.installed,from) && matches(p.target,to) && matches(p.recovery,from,to+1) &&
        p.signed===true && p.certificate===certificate && p.recoveryMetadata===true &&
        digest(p.installedSha256) && (undo||installed?p.signedSha256:p.installedSha256)===b.original && digest(p.signedSha256) && digest(p.recoverySha256) &&
        new Set([p.installedSha256,p.signedSha256,p.recoverySha256]).size===3 &&
        regularApk.digest==='sha256:'+p.signedSha256 && recovery.digest==='sha256:'+p.recoverySha256);
      // Verify the exact private/release.py index without following any URL in the feed.
      const expected=JSON.stringify([{tag_name:'v'+label(to),draft:false,prerelease:false,
        body:'VERSION_NAME='+label(to)+'\nVERSION_CODE='+to+'\nORIGIN_CODE='+from,
        assets:[{name:regularApk.name,browser_download_url:'https://github.com/'+repo+'/releases/download/'+tag+'/'+regularApk.name,digest:regularApk.digest}]}]);
      requireOk(index.digest==='sha256:'+sha(expected) && index.size===Buffer.byteLength(expected));
      if(installed)return {status:'current',from:to,original:b.original};
      const file=undo?recovery:regularApk;
      if(!download)return undo ?
        {from:to,to:to+1,version:label(from),original:b.original,sha256:p.recoverySha256,size:file.size,receipt,recoveryFrom:from} :
        {from,to,version:label(to),original:b.original,sha256:p.signedSha256,size:file.size,receipt};
      const response=await asset(get,fetcher,file,AbortSignal.timeout(600000));
      streaming=true;
      return async res=>{try {
        let count=0;
        res.writeHead(200,{'Content-Type':'application/octet-stream','Content-Length':file.size,
          'Cache-Control':'private, no-store','X-Content-Type-Options':'nosniff'});
        await pipeline(Readable.fromWeb(response.body),new Transform({
          transform(chunk,_,cb){count+=chunk.length;cb(count>file.size?Error('Invalid length'):null,chunk);}
        }),res);
      }finally{active.delete(id);}};
    }finally{if(!streaming)active.delete(id);}
  };
}
