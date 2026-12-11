import {readFileSync} from 'node:fs';
const read=name=>JSON.parse(readFileSync(new URL('./localization/'+name,import.meta.url),'utf8'));
export const supportedLanguages=Object.freeze(read('manifest.json').languages);
/** Public pages accept an explicit supported preference, then the browser's weighted list. */
export function pageLanguage(explicit,accept=''){
 const match=value=>{
  let tag=String(value||'').trim().toLowerCase();if(!/^[a-z]{2,8}(-[a-z0-9]{1,8})*$/.test(tag))return;
  while(tag){const code=supportedLanguages.find(code=>code.toLowerCase()===tag);if(code)return code;tag=tag.includes('-')?tag.slice(0,tag.lastIndexOf('-')):'';}
 };
 const selected=match(explicit);if(selected)return selected;
 const requested=String(accept).slice(0,2048).split(',').map((part,index)=>{
  const [language,...parameters]=part.trim().split(';');const quality=parameters.find(p=>p.trim().startsWith('q='));
  const q=quality===undefined?1:Number(quality.trim().slice(2));return {language,q,index};
 }).filter(row=>Number.isFinite(row.q)&&row.q>0&&row.q<=1).sort((a,b)=>b.q-a.q||a.index-b.index);
 return requested.map(row=>match(row.language)).find(Boolean)||supportedLanguages[0];
}
const packs=new Map(supportedLanguages.map(language=>[language,read(language+'.json')]));
const keys=Object.keys(packs.get('sl')).sort().join('\n');
for(const pack of packs.values())if(Object.keys(pack).sort().join('\n')!==keys||Object.values(pack).some(v=>typeof v!=='string'||!v.trim()))throw new Error('INCOMPLETE_LANGUAGE_PACK');
export function text(key,language,values={}){
 if(!packs.has(language))throw Object.assign(new Error('Unsupported report language'),{status:400});
 const template=packs.get(language)[key];if(typeof template!=='string')throw new Error('MISSING_TRANSLATION:'+key);
 return template.replace(/\{([a-zA-Z][a-zA-Z0-9_]*)\}/g,(_,name)=>{if(!Object.hasOwn(values,name))throw new Error('MISSING_TRANSLATION_ARGUMENT:'+name);return String(values[name]);});
}
export function mailSubject(kind,language){
 if(!['startup','events','test','call'].includes(kind))throw Object.assign(new Error('Invalid mail kind'),{status:400});
 // Already-queued legacy messages preserve their original fingerprints and subjects.
 return language===undefined?`NovaRehab — ${kind}`:text('mail.subject.'+kind,language);
}
