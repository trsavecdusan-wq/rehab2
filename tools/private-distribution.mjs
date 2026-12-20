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
function review(inventory,packet,issuer,artifact,now,until){
  const rights=signed(packet,issuer,'rights');
  check(rights.artifact===artifact && Array.isArray(rights.rows) && inventory.length>0);
  const items=new Map(inventory.map(r=>[r.id,r]));
  check(items.size===inventory.length && inventory.length===rights.rows.length);
  for(const row of rights.rows){
    const file=items.get(row.id);
    check(file && typeof row.id==='string' && row.id.trim() && digest(file.sha256) && row.sha256===file.sha256);
    check(['owner','source','version','territory','attribution'].every(k=>typeof row[k]==='string'&&row[k].trim()));
    check(digest(row.proof) && Number.isSafeInteger(row.checkedAt)&&row.checkedAt>0&&row.checkedAt<=now &&
      Number.isSafeInteger(row.until)&&row.until>=until);
    check(row.privateDistribution===true && row.reproduce===true && row.personal===false &&
      typeof row.commercial==='boolean' && typeof row.adapt==='boolean' &&
      typeof file.modified==='boolean' && (!file.modified||row.adapt) && file.personal===false &&
      row.attributionComplete===true);
    items.delete(row.id);
  }
  check(!items.size);
}
export function renderPrivateOffer({approval,approver,rights,reviewer,inventory,inspection,
    bytes,source,certificate,version,code,minSdk,lastCode,now}){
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
  review(inventory,rights,reviewer,offer.sha256,now,offer.until);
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
