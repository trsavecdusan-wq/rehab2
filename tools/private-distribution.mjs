// DIST01 / LIC04. Offline rendering only. Caller supplies an independently
// reviewed inventory, APK inspection and trusted review keys. No network or writes.
import {readFileSync} from 'node:fs';
const template=readFileSync(new URL('../docs/distribution/preview.html',import.meta.url),'utf8');
import {verify,createHash} from 'node:crypto';
const hash=v=>createHash('sha256').update(v).digest('hex');
const digest=v=>typeof v==='string' && /^[a-f0-9]{64}$/.test(v);
function check(ok){if(!ok)throw Error('Private distribution on hold')}
function signed(envelope,issuer,context){
  const {payload,signature}=envelope;
  check(issuer.type==='public' && issuer.asymmetricKeyType==='ed25519' &&
    typeof payload==='string' && Buffer.byteLength(payload)<=8*1024*1024 &&
    typeof signature==='string' && /^[a-zA-Z0-9_-]{86}$/.test(signature));
  const bytes=Buffer.from(signature,'base64url');
  check(bytes.toString('base64url')===signature &&
    verify(null,Buffer.from('NovaRehab/'+context+'/v1\n'+payload),issuer,bytes));
  const value=JSON.parse(payload);
  check(JSON.stringify(value)===payload);
  return value;
}
function review(inventory,packet,issuer,artifact,now,until,inspection,proofs){
  check(Array.isArray(inventory) && inventory.length===inspection.payloadCount);
  const rows=inventory.map(file=>{
    check(digest(file.id) && digest(file.sha256));
    return file.id+':'+file.sha256+'\n';
  }).sort();
  check(hash(rows.join(''))===inspection.payloadDigest);
  const rights=signed(packet,issuer,'rights');
  check(rights.artifact===artifact && Array.isArray(rights.rows) && inventory.length>0);
  const items=new Map(inventory.map(r=>[r.id,r]));
  check(items.size===inventory.length && inventory.length===rights.rows.length);
  check(proofs instanceof Map);
  const seen=new Set();
  for(const row of rights.rows){
    const file=items.get(row.id);
    check(file && row.modified===file.modified && typeof row.id==='string' && row.id.trim() && digest(file.sha256) && row.sha256===file.sha256);
    check(['owner','source','version','territory','attribution'].every(k=>typeof row[k]==='string'&&row[k].trim()));
    check(digest(row.proof) && Number.isSafeInteger(row.checkedAt)&&row.checkedAt>0&&row.checkedAt<=now &&
      Number.isSafeInteger(row.until)&&row.until>=until);
    check(row.privateDistribution===true && row.reproduce===true && row.personal===false &&
      typeof row.commercial==='boolean' && typeof row.adapt==='boolean' &&
      typeof file.modified==='boolean' && (!file.modified||row.adapt) && file.personal===false &&
      row.attributionComplete===true);
    if(!seen.has(row.proof)){
      const receipt=proofs.get(row.proof);
      check(Buffer.isBuffer(receipt) && receipt.length>0 && hash(receipt)===row.proof);
      seen.add(row.proof);
    }
    items.delete(row.id);
  }
  check(!items.size);
}
export function renderPrivateOffer({approval,approver,rights,reviewer,inventory,inspection,
    bytes,source,certificate,version,code,minSdk,lastCode,now,proofs}){
  check(!approver.equals(reviewer));
  check(typeof source==='string' && typeof version==='string');
  const offer=signed(approval,approver,'private-offer');
  check(Number.isSafeInteger(now)&&Number.isSafeInteger(offer.from)&&Number.isSafeInteger(offer.until)&&
    offer.from>0&&offer.from<=now&&now<offer.until);
  check(offer.channel==='private'&&offer.approved===true&&offer.package==='com.rehab2'&&
    /^[0-9a-f]{40}$/.test(source)&&offer.source===source&&offer.version===version&&/^1\.2\.[0-9]+$/.test(version)&&
    Number.isSafeInteger(code)&&code%2===0&&code===10188+Number(version.split('.')[2])&&
    offer.code===code&&Number.isSafeInteger(lastCode)&&lastCode>=0&&code>lastCode&&
    Number.isSafeInteger(minSdk)&&minSdk>=21&&offer.minSdk===minSdk);
  check(digest(certificate)&&offer.certificate===certificate&&inspection.certificate===certificate&&
    inspection.signed===true&&inspection.source===source&&inspection.recoveryMetadata===true&&
    JSON.stringify(inspection.target)===JSON.stringify([offer.package,version,code]));
  check(Buffer.isBuffer(bytes)&&bytes.length>0&&offer.size===bytes.length&&offer.sha256===hash(bytes)&&
    inspection.signedSha256===offer.sha256&&offer.rights===hash(rights.payload));
  check(inspection.minSdk===minSdk && inspection.installed?.[0]===offer.package &&
    /^1\.2\.[0-9]+$/.test(inspection.installed[1]) &&
    lastCode===10188+Number(inspection.installed[1].slice(4)) && inspection.installed[2]===lastCode && lastCode>0 && lastCode%2===0 &&
    inspection.recovery?.[0]===offer.package && inspection.recovery[1]===inspection.installed[1] &&
    inspection.recovery[2]===code+1 && digest(inspection.installedSha256) && digest(inspection.recoverySha256) &&
    new Set([inspection.installedSha256,inspection.recoverySha256,offer.sha256]).size===3);
  review(inventory,rights,reviewer,offer.sha256,now,offer.until,inspection,proofs);
  // Only digits and a verified hash enter this static template. Distribution
  // host must authenticate every request, expire access and prohibit redirects.
  const link='artifacts/'+offer.sha256+'/rehab.apk';
  const labels=[['Namestitev na telefon ali tablico','Prenesi za Android','Namestitev potrdite sami.'],
                ['Встановлення на телефон або планшет','Завантажити для Android','Підтвердьте встановлення самостійно.']];
  let i=0;
  const html=template.replace(/<h1>[^<]*<\/h1>\s*<p>[^<]*<\/p>\s*<button [^>]+disabled>[^<]*<\/button>/g,()=>{
    const [title,label,instructions]=labels[i++];
    return '<h1>'+title+'</h1><p>'+version+' · '+code+' · SDK ≥ '+minSdk+'</p>'+
      '<a download href="'+link+'">'+label+'</a><p>'+instructions+'</p><p style="overflow-wrap:anywhere">SHA-256 '+offer.sha256+'</p>';
  });
  check(i===2);
  return {html,link,expires:offer.until,published:false,approvedForInstall:false};
}

// A private HTTPS host supplies trusted receipts and its live authorization
// check. No bearer URL, cookies, file names or query parameters are parsed here.
// A page view never grants download access. No listener is created by this module.
export function privateHandler(input,authorize,clock=Date.now,privateOrigin=null){
  const apk=Buffer.from(input.bytes);
  const {html,link,expires}=renderPrivateOffer({...input,bytes:apk,now:clock()});
  const artifact=hash(apk), prior=input.inspection.installedSha256;
  const approved=JSON.parse(input.approval.payload);
  const start=approved.from;
  // Opt in only at a separately authenticated host. Both requests enter
  // the existing per-installation check. Do not follow a feed-supplied URL.
  let index=null;
  if(privateOrigin!==null){
    const base=new URL(privateOrigin);
    check(base.protocol==='https:' && base.origin===privateOrigin && input.code>=11288);
    index=JSON.stringify([{tag_name:'v'+input.version,draft:false,prerelease:false,
      body:'VERSION_NAME='+input.version+'\nVERSION_CODE='+input.code+'\nORIGIN_CODE='+input.lastCode,
      assets:[{name:'rehab-release.apk',browser_download_url:base.origin+'/'+link,digest:'sha256:'+artifact}]}]);
  }
  const recovery=input.inspection.recoverySha256, deviceReview=input.deviceReview;
  check(digest(deviceReview) && approved.deviceReview===deviceReview);
  check(approved.prior===prior && approved.recovery===recovery);
  if(input.code>=11288)check(digest(approved.recoveryDifference) &&
    approved.recoveryDifference===input.inspection.recoveryDifference);
  check(typeof authorize==='function');
  return async (req,res)=>{
    res.setHeader('Cache-Control','private, no-store');
    res.setHeader('X-Content-Type-Options','nosniff');
    res.setHeader('Referrer-Policy','no-referrer');
    res.setHeader('X-Frame-Options','DENY');
    res.setHeader('Content-Security-Policy',"default-src 'none'; style-src 'unsafe-inline'; frame-ancestors 'none'; base-uri 'none'; form-action 'none'");
    const deny=()=>{res.statusCode=404;res.end()};
    const valid=()=>{const now=clock();return Number.isSafeInteger(now)&&now>=start&&now<expires};
    const download=req.url==='/'+link;
    const listing=index!==null && req.url==='/private-ota.json';
    try {
      if(req.socket?.encrypted!==true || req.method!=='GET' || (!download && !listing && req.url!=='/') || !valid())return deny();
      const allowed=await authorize(req,{artifact,prior,recovery,deviceReview,download});
      if(allowed!==true || !valid() || req.destroyed)return deny();
    } catch {return deny()}
    if(listing){
      res.setHeader('Content-Type','application/json; charset=utf-8');
      return res.end(index);
    }
    res.setHeader('Content-Type',download?'application/vnd.android.package-archive':'text/html; charset=utf-8');
    if(download)res.setHeader('Content-Disposition','attachment; filename="rehab.apk"');
    res.end(download?apk:html);
  };
}

// A separate internal store test has its own authorization. Never trust a
// Play upload certificate as evidence of who signed a delivered installation.
export function verifyInternalTransition({review,releaseKey,sourceKey,privateInstall,delivery,now}){
  check(!releaseKey.equals(sourceKey));
  const permit=signed(review,releaseKey,'internal-transition');
  check(permit.channel==='internal' && permit.approved===true && permit.privateSource===true &&
    Number.isSafeInteger(now) && Number.isSafeInteger(permit.from) && Number.isSafeInteger(permit.until) &&
    permit.from>0 && permit.from<=now && now<permit.until);
  const origin=signed(privateInstall,sourceKey,'installed-inspection');
  const target=signed(delivery,sourceKey,'delivered-inspection');
  check(permit.origin===hash(privateInstall.payload) && permit.target===hash(delivery.payload));
  for(const record of [origin,target]){
    check(record.package==='com.rehab2' && digest(record.certificate) && digest(record.artifact) &&
      record.signed===true && record.debug===false && Number.isSafeInteger(record.code) &&
      record.code%2===0 && record.code>0 && record.certificate===permit.certificate);
  }
  check(digest(permit.upload) && permit.upload!==permit.certificate && origin.code<target.code &&
    origin.artifact!==target.artifact && origin.channel==='private' && target.channel==='internal' &&
    target.upload===permit.upload && target.policyChecked===true && target.recoveryChecked===true);
  return {compatible:true,published:false,approvedForInstall:false};
}
