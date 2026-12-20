import {test} from 'node:test';
import assert from 'node:assert/strict';
import {generateKeyPairSync,sign} from 'node:crypto';
import {ProfileAccess} from './profile-access.mjs';

async function fixture(){
  let clock=1000;
  const state={};
  const {publicKey,privateKey}=generateKeyPairSync('ed25519');
  const api=new ProfileAccess(fn=>fn(state),{issuer:publicKey,now:()=>clock});
  for(const p of ['p1','p2','p3']){
    await api.provision(p,'guardian',['caregiver']);
    await api.grantRoles(p,'guardian',p,['patient']);
    await api.grantRoles(p,'guardian','visitor',['contact']);
  }
  const signed=data=>{
    const packet=JSON.stringify(data);
    return [packet,sign(null,Buffer.from('NovaRehab/entitlement/v1\n'+packet),privateKey).toString('base64url')];
  };
  return {api,signed,advance:n=>clock+=n};
}

test('verification per profile, free invited roles, original access after expiry and no grant replay',async t=>{
  const {api,signed,advance}=await fixture(t);
  const invite=await api.invitation('p1','guardian','Tablet');
  const d=await api.enroll('p1',invite.code);
  await api.rename('p1','guardian',d.id,'Screen');
  const alt=await api.enroll('p1',(await api.invitation('p1','guardian','Phone')).code);
  const grant={patient:'p1',generation:1,plan:'PRO',kind:'term',start:500,end:1500,revision:1,features:['learn','review']};
  const packet=signed(grant);
  await assert.rejects(api.applyGrant('p2',...packet));
  await assert.rejects(api.applyGrant('p1',packet[0].replace('PRO','PROFESSIONAL'),packet[1]));
  await api.applyGrant('p1',...packet);
  await assert.rejects(api.applyGrant('p1',...packet));
  for(const device of [d,alt])await api.authorize('p1','p1','patient',device,'learn');
  await assert.rejects(api.menu('p2','p2','patient',d));
  await assert.rejects(api.menu('p1','visitor','caregiver'));
  assert.equal((await api.profiles('visitor')).length,3);
  assert.deepEqual((await api.menu('p1','visitor','contact')).capabilities,['call','sharedActivity']);
  advance(600);
  assert.deepEqual((await api.menu('p1','p1','patient',d)).capabilities,['communicate','emergency','ownData','call']);
  await api.applyGrant('p1',...signed({...grant,kind:'lifetime',revision:2,end:null}));
  await api.revoke('p1','guardian',d.id);
  await assert.rejects(api.menu('p1','p1','patient',d));
  await api.authorize('p1','p1','patient',alt,'learn');
});

test('plan names alone do not enable modules or grant roles',async()=>{
  for(const plan of ['DEMO','BASIC','PRO','PROFESSIONAL']){
    const {api,signed}=await fixture();
    const grant={patient:'p1',generation:1,plan,kind:'term',start:500,end:1500,revision:1,features:['learn']};
    await api.applyGrant('p1',...signed(grant));
    await assert.rejects(api.authorize('p1','guardian','caregiver',null,'review'));
    await assert.rejects(api.authorize('p1','guardian','caregiver',null,'learn'));
    await api.applyGrant('p1',...signed({...grant,revision:2,features:['review']}));
    await api.authorize('p1','guardian','caregiver',null,'review');
    await assert.rejects(api.authorize('p1','visitor','contact',null,'review'));
    await assert.rejects(api.authorize('p2','guardian','caregiver',null,'review'));
    await api.grantRoles('p1','guardian','visitor',[]);
    await assert.rejects(api.menu('p1','visitor','contact'));
  }
});
