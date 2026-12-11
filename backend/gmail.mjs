// Server-only Gmail transport. Never place OAuth credentials in the Android APK.
import {draftAttachments} from './mail-attachments.mjs';
import {mailSubject} from './localization.mjs';
const fail=(status,message)=>Object.assign(new Error(message),{status});
const mailbox=x=>typeof x==='string' && x.length<=254 && /^[A-Za-z0-9.!#$%&'*+/=?^_`{|}~-]+@[A-Za-z0-9-]+(?:\.[A-Za-z0-9-]+)+$/.test(x);
export const gmailConfigured=env=>!!(env.GMAIL_CLIENT_ID && env.GMAIL_CLIENT_SECRET && env.GMAIL_REFRESH_TOKEN && mailbox(env.REPORT_FROM));

export function gmailRaw({from,to,kind,text,createdAt,messageId,attachments,language}) {
  if(!mailbox(from)||!Array.isArray(to)||!to.length||to.length>3||!to.every(mailbox))throw fail(400,'Invalid mail address');
  if(!['startup','events','test','call'].includes(kind)||typeof text!=='string'||text.length>24000||!Number.isFinite(createdAt)||!/^[a-f0-9]{64}$/.test(messageId))throw fail(400,'Invalid mail content');
  const subject=Buffer.from(mailSubject(kind,language)).toString('base64');
  const content=Buffer.from(text,'utf8').toString('base64').match(/.{1,76}/g)?.join('\r\n')||'';
  const images=draftAttachments(attachments,kind),boundary='novarehab-'+messageId;
  const plain=['Content-Type: text/plain; charset=UTF-8','Content-Transfer-Encoding: base64','',content,''];
  const parts=images.length?['Content-Type: multipart/mixed; boundary="'+boundary+'"','', '--'+boundary,...plain,
    ...images.flatMap(a=>['--'+boundary,'Content-Type: image/jpeg','Content-Disposition: attachment; filename="'+a.filename+'"','Content-Transfer-Encoding: base64','',a.content.match(/.{1,76}/g).join('\r\n'), '']), '--'+boundary+'--','']:plain;
  const mime=[`From: ${from}`,`To: ${to.join(', ')}`,`Subject: =?UTF-8?B?${subject}?=`,
    `Date: ${new Date(createdAt).toUTCString()}`,`Message-ID: <${messageId}@novarehab.invalid>`,
    'MIME-Version: 1.0',...(language===undefined?[]:[`Content-Language: ${language}`]),...parts].join('\r\n');
  return Buffer.from(mime).toString('base64url');
}

export function createGmail({env,fetcher=fetch,now=Date.now}) {
  let token,expires=0,refresh;
  async function accessToken() {
    if(token&&now()<expires)return token;
    if(!refresh)refresh=(async()=>{
      if(!gmailConfigured(env))throw fail(503,'Gmail is not configured');
      let response;
      try { response=await fetcher('https://oauth2.googleapis.com/token',{method:'POST',signal:AbortSignal.timeout(20000),headers:{'Content-Type':'application/x-www-form-urlencoded'},body:new URLSearchParams({client_id:env.GMAIL_CLIENT_ID,client_secret:env.GMAIL_CLIENT_SECRET,refresh_token:env.GMAIL_REFRESH_TOKEN,grant_type:'refresh_token'}).toString()}); }
      catch {throw fail(503,'Gmail authorization unavailable');}
      if(!response.ok)throw fail(503,'Gmail authorization needs attention');
      let data;try{data=await response.json();}catch{throw fail(503,'Invalid Gmail authorization response');}
      if(typeof data.access_token!=='string'||!data.access_token||!Number.isFinite(data.expires_in)||data.expires_in<=60)throw fail(503,'Invalid Gmail authorization response');
      token=data.access_token;expires=now()+(Math.min(data.expires_in,3600)-60)*1000;return token;
    })().finally(()=>{refresh=null;});
    return refresh;
  }
  return {accessToken,async send(raw,access) {
    // Gmail has no documented idempotency key. Caller must durably claim the
    // attempt BEFORE this request and must not retry an uncertain outcome.
    let response;
    try {response=await fetcher('https://gmail.googleapis.com/gmail/v1/users/me/messages/send',{method:'POST',signal:AbortSignal.timeout(20000),headers:{Authorization:`Bearer ${access}`,'Content-Type':'application/json'},body:JSON.stringify({raw})});}
    catch {throw fail(502,'Gmail outcome uncertain; manual review required');}
    if(!response.ok)throw fail(502,'Gmail did not confirm acceptance; manual review required');
    let data;try{data=await response.json();}catch{throw fail(502,'Gmail receipt missing; manual review required');}
    if(typeof data.id!=='string'||!data.id)throw fail(502,'Gmail receipt missing; manual review required');
    return data.id;
  }};
}
