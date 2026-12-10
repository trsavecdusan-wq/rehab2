import test from 'node:test';
import assert from 'node:assert/strict';
import {callIce} from './call-ice.mjs';
test('absent private TURN permits direct ICE and never supplies public test credentials',()=>{
 const r=callIce({env:{}});assert.deepEqual(r.iceServers,[]);assert.equal(r.iceTransportPolicy,'all');assert.equal(r.turnConfigured,false);
});
test('private TURN defaults to all and rotating credentials cover maximum call duration',()=>{
 const env={CALL_TURN_URLS:'turn:relay.example.test:3478?transport=udp,turns:relay.example.test:443?transport=tcp',CALL_TURN_SECRET:'synthetic'};
 const a=callIce({env,now:()=>1000}),b=callIce({env,now:()=>61000});
 assert.equal(a.iceTransportPolicy,'all');assert.equal(a.iceServers[0].urls.length,2);assert(a.credentialExpiresAt>=1000+7200000);assert.notEqual(a.iceServers[0].credential,b.iceServers[0].credential);
});
test('explicit relay and static operator credentials are supported, partial/public configs fail closed',()=>{
 const env={CALL_TURN_URLS:'turn:relay.example.test:3478',CALL_TURN_USERNAME:'synthetic',CALL_TURN_PASSWORD:'synthetic',CALL_ICE_TRANSPORT_POLICY:'relay'};
 assert.equal(callIce({env}).iceTransportPolicy,'relay');
 for(const bad of [{CALL_ICE_TRANSPORT_POLICY:'relay'},{...env,CALL_TURN_PASSWORD:''},{...env,CALL_TURN_URLS:'turn:staticauth.openrelay.metered.ca:443'},{...env,CALL_TURN_URLS:'https://example.test'}])assert.throws(()=>callIce({env:bad}),{status:503});
});
