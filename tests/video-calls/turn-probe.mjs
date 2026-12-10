// Actual authenticated TURN allocation probe. Never prints credential/address material.
import net from 'node:net';
import tls from 'node:tls';
import {readFileSync} from 'node:fs';
import {callIce} from '../../backend/call-ice.mjs';
import {randomBytes,createHmac} from 'node:crypto';
const env={...process.env};if(process.argv[2])for(const line of readFileSync(process.argv[2],'utf8').split(/\r?\n/)){const i=line.indexOf('=');if(i>0&&line.startsWith('CALL_'))env[line.slice(0,i)]=line.slice(i+1).trim().replace(/^"|"$/g,'');}
const config=callIce({env}),entry=config.iceServers[0];
if(!entry)throw Error('Private TURN must be configured; no public fallback');
const username=entry.username,password=entry.credential;
const address=entry.urls.find(u=>u.includes('transport=tcp'));
if(!address)throw Error('Configure a private TCP or TLS TURN endpoint for this probe');
const secure=address.startsWith('turns:'),endpoint=new URL('https://'+address.replace(/^turns?:/,''));
const attr=(type,value)=>{const b=Buffer.alloc(4+Math.ceil(value.length/4)*4);b.writeUInt16BE(type);b.writeUInt16BE(value.length,2);value.copy(b,4);return b;};
function packet(type,attributes,key){const id=randomBytes(12),body=Buffer.concat(attributes),header=Buffer.alloc(20);header.writeUInt16BE(type);header.writeUInt16BE(body.length+(key?24:0),2);header.writeUInt32BE(0x2112a442,4);id.copy(header,8);const prefix=Buffer.concat([header,body]);return key?Buffer.concat([prefix,attr(8,createHmac('sha1',key).update(prefix).digest())]):prefix;}
function parse(b){const a=new Map();for(let i=20;i+4<=b.length;){const n=b.readUInt16BE(i+2);a.set(b.readUInt16BE(i),b.subarray(i+4,i+4+n));i+=4+Math.ceil(n/4)*4;}return a;}
async function probe(){
  const options={host:endpoint.hostname,port:Number(endpoint.port||(secure?5349:3478))};
  const socket=secure?tls.connect({...options,servername:endpoint.hostname}):net.connect(options);socket.setTimeout(15000,()=>socket.destroy(Error('timeout')));
  let buffer=Buffer.alloc(0),waiter;
  const receive=()=>new Promise((resolve,reject)=>{waiter={resolve,reject};});
  socket.on('error',()=>waiter?.reject(Error('TURN unavailable')));
  socket.on('data',data=>{buffer=Buffer.concat([buffer,data]);while(buffer.length>=20&&buffer.length>=20+buffer.readUInt16BE(2)){const size=20+buffer.readUInt16BE(2),b=buffer.subarray(0,size);buffer=buffer.subarray(size);waiter?.resolve(b);waiter=null;}});
  try{
    await new Promise((resolve,reject)=>{socket.once('connect',resolve);socket.once('error',reject);});
    let response=receive();socket.write(packet(3,[attr(0x19,Buffer.from([17,0,0,0]))]));let b=await response;const a=parse(b);
    if(b.readUInt16BE(0)!==0x113||!a.has(0x14)||!a.has(0x15))throw Error('TURN challenge unavailable');
    const {createHash}=await import('node:crypto');const key=createHash('md5').update(username+':'+a.get(0x14).toString()+':'+password).digest();
    response=receive();socket.write(packet(3,[attr(0x19,Buffer.from([17,0,0,0])),attr(6,Buffer.from(username)),attr(0x14,a.get(0x14)),attr(0x15,a.get(0x15))],key));b=await response;
    if(b.readUInt16BE(0)!==0x103 || !parse(b).has(0x16))throw Error('TURN allocation rejected');
    console.log('VERIFIED: authenticated private TURN allocation returned a relay candidate; no mobile handover or media claim.');
  }finally{socket.destroy();}
}
probe().catch(e=>{console.error('FAILED_TEST: private TURN allocation unavailable; stage='+(['TURN challenge unavailable','TURN allocation rejected','timeout','TURN unavailable'].includes(e.message)?e.message:e.code||'transport'));process.exitCode=1;});
