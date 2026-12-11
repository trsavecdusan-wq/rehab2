// Static localized information. No account data, forms or credentials.
import {text,supportedLanguages} from './localization.mjs';
export const escapeHtml=value=>String(value).replace(/[&<>"']/g,c=>({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#39;'}[c]));
export function languageLinks(path,language){
  return `<nav aria-label="${escapeHtml(text('web.public.language',language))}">${supportedLanguages.map(code=>`<a data-language="${escapeHtml(code)}" lang="${escapeHtml(code)}" href="${path}?lang=${encodeURIComponent(code)}"${code===language?' aria-current="page"':''}>${escapeHtml(new Intl.DisplayNames([code],{type:'language'}).of(code))}</a>`).join(' · ')}</nav>`;
}
const pages=new Map();
for(const language of supportedLanguages){
  const t=(key,args)=>escapeHtml(text('web.public.'+key,language,args));
  const p=key=>`<p>${t(key)}</p>`;
  const support=`<p>${t('support')}: <a href="mailto:svitlanakulieshova79@gmail.com">svitlanakulieshova79@gmail.com</a></p>`;
  const layout=(path,title,body)=>`<!doctype html><html lang="${language}"><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1"><title>${title} — NovaRehab</title><body><main>${languageLinks(path,language)}<h1>${title}</h1>${body}<nav><a href="/?lang=${language}">NovaRehab</a> · <a href="/privacy?lang=${language}">${t('privacy')}</a> · <a href="/terms?lang=${language}">${t('terms')}</a></nav></main></body></html>`;
  const date=new Intl.DateTimeFormat(language,{dateStyle:'long',timeZone:'UTC'}).format(new Date('2026-12-06T00:00:00Z'));
  pages.set(language,new Map([
    ['/',layout('/','NovaRehab',p('intro')+p('gmailIntro')+support)],
    ['/privacy',layout('/privacy',t('privacy'),`<p>${t('effective',{date})}</p><h2>${t('gmailHeading')}</h2>${p('gmailData')}${p('credentials')}<h2>${t('storageHeading')}</h2>${p('storage')}${p('processing')}<h2>${t('transcriptionHeading')}</h2>${p('transcription')}<h2>${t('controlHeading')}</h2>${p('control')}<p><a href="https://developers.google.com/terms/api-services-user-data-policy">Google API Services User Data Policy</a></p>${p('deletion')}${support}`)],
    ['/terms',layout('/terms',t('terms'),p('termsIntro')+p('termsLimits')+p('termsSubscription')+support)]
  ]));
}
export const publicPaths=new Set(['/','/privacy','/terms']);
export function publicPage(path,language){return pages.get(language)?.get(path);}
