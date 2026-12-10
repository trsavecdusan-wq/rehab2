import {createHmac} from 'node:crypto';

/** Private operator TURN only. Direct ICE remains available when TURN is absent. */
export function callIce({env=process.env,now=Date.now}={}) {
  const urls=String(env.CALL_TURN_URLS||'').split(',').map(s=>s.trim()).filter(Boolean);
  if(urls.some(u=>!/^turns?:[a-z0-9.-]+(?::[0-9]{1,5})?(?:\?transport=(?:udp|tcp))?$/i.test(u)||/openrelay\.metered\.ca/i.test(u)))
    throw Object.assign(new Error('Invalid private TURN configuration'),{status:503});
  const lifetime=7200+600,expiresAt=now()+lifetime*1000;
  const username=env.CALL_TURN_SECRET?String(Math.floor(expiresAt/1000)):env.CALL_TURN_USERNAME;
  const credential=env.CALL_TURN_SECRET?createHmac('sha1',env.CALL_TURN_SECRET).update(username).digest('base64'):env.CALL_TURN_PASSWORD;
  const policy=env.CALL_ICE_TRANSPORT_POLICY||'all';
  if(!['all','relay'].includes(policy)||(urls.length&&(!username||!credential))||(policy==='relay'&&!urls.length))
    throw Object.assign(new Error('Incomplete TURN configuration'),{status:503});
  return {iceServers:urls.length?[{urls,username,credential}]:[],iceTransportPolicy:policy,
    turnConfigured:urls.length>0,credentialExpiresAt:env.CALL_TURN_SECRET?expiresAt:null};
}
