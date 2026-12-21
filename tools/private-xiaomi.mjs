// Private HTTPS adapter. No listener, key storage, user login or public OTA route.
// The host authenticates the user and installation separately. The live lookup
// is server-side and must not accept client-supplied identity headers.
import {createHash} from 'node:crypto';
import {privateHandler} from './private-distribution.mjs';

const fingerprint=v=>typeof v==='string' && /^[a-f0-9]{64}$/.test(v);
const hash=v=>createHash('sha256').update(v).digest('hex');
const source='1f3d84f73c22f4e82ffe8f071a0dadab63ce4ab3';
const archives=new Map([[11046,'4b3316f79443a435db291c885b3d46d2634faec44d29587869d8ff30bcb5f595'],
  [11056,'095fa1d122cb80d7fa91db755b234305792970a165048eeaf1c275493a73279f']]);
const signer='b253edef6ab6de917e70961c65d4d8b3cbc4727cbab109c6e9319e521583c51b';
function check(ok){if(!ok)throw Error('Remote delivery on hold')}

export function xiaomiHandler(input,{origin,sessionLookup,review,clock=Date.now,privateOta=false}){
  const host=new URL(origin);
  check(host.protocol==='https:' && origin===host.origin && typeof sessionLookup==='function');
  const prior=archives.get(input.lastCode);
  check(prior && review.originCode===input.lastCode && review.originSha256===prior);
  check(input.source===source && input.version==='1.2.1100' && input.code===11288 &&
    input.certificate===signer && input.inspection.installedSha256===prior);
  // Pin the exact independent intake decision in the signed offer.
  const offer=JSON.parse(input.approval.payload);
  const {subject,installationBinding,deviceReview,from,until}=offer;
  check(fingerprint(subject) && fingerprint(installationBinding) && subject!==installationBinding &&
    review.consistent===true && review.fleetApproved===false && review.approvedForInstall===false &&
    review.physicallyVerified===false && review.subject===subject &&
    review.deviceReview===deviceReview && review.installationBinding===installationBinding &&
    review.minSdk===input.minSdk && review.payloadCount===input.inspection.payloadCount &&
    review.payloadDigest===input.inspection.payloadDigest &&
    review.recoveryDifference===offer.recoveryDifference &&
    review.candidate===offer.sha256 && review.recovery===offer.recovery &&
    Number.isSafeInteger(review.checkedAt) && Number.isSafeInteger(review.expiresAt) &&
    review.checkedAt>0 && review.expiresAt-review.checkedAt<=900000 &&
    from>=review.checkedAt && until<=review.expiresAt && until-from<=900000);
  return privateHandler(input,async(req,scope)=>{
    const h=req.headers;
    if(h.host!==host.host || h.authorization!==undefined || h.range!==undefined ||
       (h.origin!==undefined && h.origin!==origin) ||
       (h['sec-fetch-site']!==undefined && !['same-origin','none'].includes(h['sec-fetch-site'])))return false;
    const tokens=(h.cookie||'').split(';').map(x=>x.trim()).filter(x=>x.startsWith('__Host-rehab='));
    if(tokens.length!==1)return false;
    const token=tokens[0].slice('__Host-rehab='.length);
    if(!/^[A-Za-z0-9_-]{43}$/.test(token) || Buffer.from(token,'base64url').toString('base64url')!==token)return false;
    const grant=await sessionLookup(hash(token));
    const now=clock();
    return grant?.active===true && grant.subject===subject && grant.installationBinding===installationBinding &&
      grant.deviceReview===deviceReview && grant.artifact===scope.artifact && grant.prior===scope.prior &&
      grant.recovery===scope.recovery && grant.audience===origin &&
      Number.isSafeInteger(grant.validFrom) && Number.isSafeInteger(grant.expiresAt) &&
      grant.validFrom>=from && grant.validFrom<=now && now<grant.expiresAt && grant.expiresAt<=until &&
      (scope.download?grant.download===true:grant.view===true);
  },clock,privateOta===true ? origin : null);
}
