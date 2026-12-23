import {createHash} from 'node:crypto';
import {text,supportedLanguages} from './localization.mjs';
import {escapeHtml,languageLinks} from './public-pages.mjs';
const pages=new Map();
const version='__RELEASE_VERSION__';
for(const language of supportedLanguages){
  const t=(key,args)=>text('web.install.'+key,language,args);
  const h=(key,args)=>escapeHtml(t(key,args));
  const messages=JSON.stringify({copied:t('copied'),denied:t('clipboardDenied'),required:t('inviteRequired')}).replace(/</g,'\\u003c');
  const script=`const messages=${messages};const code=location.hash.slice(1);const valid=/^[a-f0-9]{64}\\.[a-f0-9]{48}$/.test(code);if(valid)document.querySelectorAll('[data-language]').forEach(a=>a.href+=location.hash);document.getElementById('download').addEventListener('click',async e=>{const target=e.currentTarget.href;document.getElementById('steps').hidden=false;if(!valid)return;e.preventDefault();try{await navigator.clipboard.writeText('novarehab://pair?invite='+code);document.getElementById('steps').textContent=messages.copied;}catch{document.getElementById('steps').textContent=messages.denied;}location.href=target;});const open=document.getElementById('open');if(valid){open.href='novarehab://pair?invite='+encodeURIComponent(code);open.hidden=false;}else document.getElementById('info').textContent=messages.required;`;
  pages.set(language,{
    csp:`default-src 'none'; script-src 'sha256-${createHash('sha256').update(script).digest('base64')}'; style-src 'unsafe-inline'; base-uri 'none'; frame-ancestors 'none'`,
    html:`<!doctype html><html lang="${language}"><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1"><title>${h('title')}</title><style>body{font:20px sans-serif;max-width:620px;margin:32px auto;padding:20px;line-height:1.6}a{display:block;padding:18px;margin:18px 0;background:#16496a;color:white;border-radius:12px}nav a{display:inline-block;padding:8px;margin:4px}</style>${languageLinks('/call',language)}<h1>${h('heading')}</h1><p>${h('intro')}</p><a id="download" referrerpolicy="no-referrer" href="/call/download">${h('download',{version})}</a><p id="steps" hidden>${h('steps')}</p><p id="info">${h('info')}</p><a id="open" hidden>${h('open')}</a><p>${h('notice')}</p><script>${script}</script></html>`
  });
}
export function callPageFor(language,version=''){
  const page=pages.get(language);
  return {...page,html:page.html.replaceAll('__RELEASE_VERSION__',/^1\.2\.[0-9]+$/.test(version)?version:'')};
}
export const callPage=callPageFor(supportedLanguages[0]);
