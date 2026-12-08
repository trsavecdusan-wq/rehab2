// Only bounded generated JPEG drafts, never arbitrary files or remote URLs.
export function draftAttachments(value,kind){
 const invalid=()=>{throw Object.assign(new Error('Invalid draft attachments'),{status:400});};
 if(value===undefined)return [];
 if(!Array.isArray(value)||value.length>3||(value.length&&kind!=='call'))invalid();
 const names=new Set();
 return value.map(a=>{
  if(!a||!/^(draft-[1-3]|uporabljene-ikone)\.jpg$/.test(a.filename)||names.has(a.filename)||typeof a.content!=='string'||a.content.length>280000||! /^[A-Za-z0-9+/]+={0,2}$/.test(a.content))invalid();
  const b=Buffer.from(a.content,'base64');
  if(b.length<4||b[0]!==255||b[1]!==216||b[b.length-2]!==255||b[b.length-1]!==217)invalid();
  names.add(a.filename);return {filename:a.filename,content:b.toString('base64')};
 });
}
