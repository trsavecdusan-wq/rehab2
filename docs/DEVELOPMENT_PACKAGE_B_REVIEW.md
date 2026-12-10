# Paket B – stabilizacija klicev (v delu)

Osnova: `36dbd985ed87655d11f7ce1fae3e52a4eb89ea67`, paket A, 1.2.874 / 11062. Veja `codex/development-package-b`; kandidat 1.2.876 / 11064. Produkcijska izdaja ni dovoljena, dokler zahtevana praktična matrika ni uspešna.

## Ugotovljeni vzroki in popravki

- Domači AAC je začel predvajati pred izvedbo asinhronega `localSpeech(true)` v WebView. Zdaj čaka na potrditev konkretne generacije utišanja zvočnih skladb. Stari potrditveni dogodki in preklici se zavrnejo, ročno izključen mikrofon ostane izključen. Dve neodvisni zapori varujeta domači in prejeti govor, video se ne ustavlja. Časovna omejitev neuspele zapore zapre medije, namesto da bi predvajala v odprt mikrofon. To še ni fizični dokaz odprave odmeva.
- AAC med klicem ne zahteva dodatnega medijskega audio focus. Klicna seja prevzame `MODE_IN_COMMUNICATION`, zvočnik oziroma obstoječe slušalke in obnovi prejšnjo pot. Sistemske glasnosti ter radijske nastavitve niso spremenjene.
- Asinhrono branje predpomnilnika prejetega AAC je dopuščalo prehitevanje paketov. Obdelava je zaporedna, preklic obide čakanje, delni prenosi imajo identiteto in generacijo. Nova izbira prekine staro čakanje na potrditev ter stare prenose.
- ICE preverja generacijo in ufrag. Ponovni sprejem je idempotenten. Lokalni predogled se pripravi že med čakanjem na sprejem. Oddaljeni prostor je črn, sprejem zelen, zavrnitev/prekinitev rdeča. Položaji komunikacijskih ikon in meni VIDEO niso preurejeni.
- Stara strežniška koda zahteva `relay` in vsebuje javni rezervni TURN. Render ima dejansko zasebni `eu.relay.metered.ca`; zato javni rezervni naslov sam po sebi ni dokazan vzrok fizične napake. Nova koda ne uporablja javnega testnega TURN-a; privzeti `all` dopušča neposredne povezave, zasebni TURN ostane na voljo. Izrecni `relay` je še podprt. Poverilnice se ob obnovitvi osvežijo.
- Zaključeni prepisi so bili samo v RAM pet minut in so se po prevzemu izbrisali pred potrditvijo tablice. Nova zasebna zbirka Firestore ima preverjanje različice zapisa, obnovljivo procesno zaporo, nespremenljiv pripravljen rezultat in potrditev prevzema. Vmesni potrjeni prepisi se shranijo pred odgovorom. Po prekinitvi strežnika je čas konca izrecno označen kot nepotrjen. Stare zgodovine ne brišemo; izgubljenih starih prepisov ni mogoče rekonstruirati.
- Tablica vodi zasebno vrsto poročil po UUID, z obnovitvijo po ponovnem zagonu. Potrditev strežniku sledi šele trajnemu zapisu v obstoječo e-poštno vrsto. Odloženi rezultat drugega profila se ne pošlje. Napake ostanejo vidne. Glasovni/video posnetki klica se ne shranjujejo.
- Slika za prenos je ločena kopija do 512 px in 240 KiB. Upošteva EXIF zasuk/zrcaljenje, razmerje in prosojnost, odstrani metapodatke in nastane na ozadni niti. Izvirnik ostane nedotaknjen. Predlog sam ne sproži govora.

## Dosedanja preverjanja

- VERIFIED: 3013 determinističnih preverjanj potrjevanja začetka govora in podedovani testi A.
- VERIFIED: 124 strežniških/medijskih testov prvega sklopa. Nato dodanih 6 testov trajnih poročil; celotna končna ponovitev še teče.
- VERIFIED: lokalni prevajanji Androidove kode; podpisana CI gradnja prvega sklopa `a235178`, [48575017266](https://github.com/trsavecdusan-wq/rehab2/actions/runs/48575017266). Kasnejši popravki zahtevajo novo gradnjo.
- VERIFIED: lokalni Chromium, dve sintetični kameri/mikrofona: pacient → sogovornik s prepisom; sogovornik → pacient brez prepisa. Dvosmerni zvočni paketi in dekodirane slike, enosmerni AAC, predpomnilnik, ICE restart po izgubljenem obvestilu, sproščanje medijev. To ni poslušanje ali fizično mobilno omrežje.
- VERIFIED: resnični zasebni Firestore, izključno sintetični zapis: zapis/branje po novi povezavi, ločitev lastnikov in pogojno odstranjevanje potečenega testnega zapisa.
- VERIFIED: ADB še vidi SM-T575 (Android 13) in VOG-L29 (Android 10); nameščena osnova pred testom je 874.
- FAILED_TEST, odpravljeno v testnem okolju: lokalni Playwright ni našel modula/privzetega Chromiuma; test uporablja že nameščeni Playwright in ločeno sintetično sejo Chroma. Ne uporablja uporabnikovega profila.
- FAILED_TEST, popravljeno: HTTP test je po dodatku trajne shrambe še uporabljal star nepopoln testni adapter; priklopljen je izolirani pomnilniški adapter. Končna ponovitev mora biti uspešna.

## Še nepreverjeno

Fizični zvok/odmev in video novega APK, vse štiri omrežne kombinacije, zaklenjeni zaslon/ozadje, radio, prekinitev in ponovni klic, nadgradnja/ohranitev datotek končnega kandidata, n/mediana/p95 odzivnosti. Brez izmerjenih podatkov ni številčnih trditev. Telefon je bil podan brez SIM; mobilni matriki lahko potrebujeta uporabnikovo posredovanje.

## Uvedba in omejitve

Produkcijski Render ob pregledu uporablja commit `41f603e0b5c376e7589fc6129ae8668ccc42f874`, ročno nameščen, samodejna namestitev izklopljena. V tem poročilu še ni potrjena uvedba B. Obstoječa dovoljenja Firestore zadoščajo za novo zasebno zbirko; ni novega ključa, računa, naročnine ali spremembe podpisovanja/OTA/rollbacka. Vsebina poročila je nedostopna po sedmih dneh; pogojni izbris poteka ob naslednji overjeni uporabi, zato lahko mirovanje podaljša fizično hrambo. Po prevzemu se vsebina odstrani, ostane potrdilo. Zasebnost je pojasnjena v obstoječem razdelku.

Strojni vzrok odmeva se mora potrditi s poslušanjem; popravljena programska dirka in uspešna gradnja tega ne dokazujeta.
