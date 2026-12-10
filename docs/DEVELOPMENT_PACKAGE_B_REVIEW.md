# Paket B – preverjanje in predaja

Posodobljeno 2026-12-10, Europe/Ljubljana. Osnova `36dbd985ed87655d11f7ce1fae3e52a4eb89ea67`, paket A, 1.2.874 / 11062. Veja `codex/development-package-b`; pred razvejitvijo čisto drevo in preverjen oddaljeni A. `main`, arhiv A, podpisovanje, OTA/rollback in osebni razpored niso spremenjeni.

**Testna različica 1.2.876 / 11064. Produkcijska objava je BLOCKED do zaključka fizične matrike. Paket ni READY_FOR_NEXT_PACKAGE.**

## Dejanski vzroki in popravki

- **Dokazana dirka AAC:** domače predvajanje je lahko prehitelo asinhroni `localSpeech(true)` v WebView. Zdaj čaka na potrditev konkretne generacije utišanja zvočnih skladb. Stari/ponovljeni ACK in preklici se zavrnejo. Ločeni zapori domačega/prejetega govora ohranita ročno izključen mikrofon. Video ostane aktiven. Ob neuspešni potrditvi se mediji zaprejo, namesto da bi govor stekel v odprt mikrofon. To še ni fizični dokaz odprave akustičnega odmeva.
- **Zvočna pot:** klicna seja upravlja `MODE_IN_COMMUNICATION`, zvočnik oziroma obstoječe slušalke in obnovi prejšnjo pot. AAC med klicem ne zahteva dodatnega medijskega fokusa. WebRTC zahteva preprečevanje odmeva; dejansko učinkovitost je treba poslušati. Sistemske glasnosti in radijske nastavitve niso spremenjene.
- **Vrstni red AAC:** asinhrono branje predpomnilnika je dopuščalo prehitevanje paketov. Obdelava je zaporedna, preklic obide čakanje. Prenosi imajo identiteto/generacijo; stare datoteke po novi izbiri ne smejo več začeti predvajanja. Čakanje na podatkovni kanal je omejeno.
- **ICE:** generacija in `ufrag` zavračata stare kandidate/odgovore; sprejem je idempotenten. Poverilnice se ob obnovitvi osvežijo. Obnova ima največ tri poskuse in skupno časovno omejitev; trajna napaka sprosti medije. Lokalni predogled nastane že pred sprejemom. Oddaljeni prostor je črn, sprejem zelen, prekinitev rdeča. Meni VIDEO in položaji ikon ostanejo.
- **TURN:** prejšnji `relay` je vsak klic vezal na razpoložljivost TURN-a. Odstranjen je javni testni rezervni strežnik; privzeti `all` dopušča neposredne povezave, zasebni evropski TURN ostane. Izrecni `relay` je podprt. Zasebni TURN je bil dejansko nastavljen, zato javni rezervni naslov sam po sebi ni dokazan vzrok uporabnikove fizične napake.
- **Poročila:** zaključeni prepisi so bili samo v RAM pet minut in so se izbrisali pred potrditvijo tablice. Nova zasebna zbirka Firestore ima preverjanje različice zapisa, obnovljivo procesno zaporo, nespremenljiv pripravljen rezultat in potrditev prevzema. Vmesni potrjeni prepisi se shranijo pred odgovorom. Po prekinitvi strežnika je čas konca označen kot nepotrjen. Stare zgodovine ne brišemo; izgubljenih starih prepisov ni mogoče rekonstruirati.
- **Dostava:** zasebna tablična vrsta po UUID preživi ponovni zagon. Potrditev strežniku sledi trajnemu zapisu v obstoječo idempotentno e-poštno vrsto. Odloženi rezultat drugega profila se ne pošlje. Napake in ponovitve ostanejo vidne. Zvočnih/video posnetkov klica ne shranjujemo.
- **Velike slike:** transportna kopija do 512 px/240 KiB upošteva vseh osem EXIF orientacij, razmerje in prosojnost, odstrani metapodatke in nastane v ozadju. Izvirnik ostane nedotaknjen. Predlog sam ne sproži govora.
- **Napaki povabila iz emulatorja:** `eligible=true` je po prvi namestitvi ostal shranjen; poznejše odložišče je lahko preusmerilo obstoječi profil. `18c59966` omeji avtomatski prevzem na prvi fokus prvega zagona. Nato je test sveže namestitve odkril dvojno inicializacijo iz Application in MainActivity; `736b656c` naredi inicializacijo enkratno na proces. Obe regresiji sta na podpisanem APK preverjeni. Ročno odprta osebna povezava ostane na voljo.
- **VIDEO na fizični tablici:** obstoječi napis ni imel poslušalca dotika. `c5fd8e05` ga poveže z obstoječim seznamom dovoljenih kontaktov in potrditvijo POKLIČI/PREKLIČI. Položaj gumba in osebnih ikon ostane enak.
- **Drugi zvočni popravek po dejanskem poslušanju:** na `c5fd8e05` je uporabnik potrdil rahel odmev/podvajanje in hreščanje ter nezapiranje HVALA. To je FAILED_TEST. Pregled je našel hkratno omogočen dohodni mikrofonski zvok in lokalno predvajanje prejete datoteke ter takojšnjo obnovo mikrofona ob medijskem dogodku konca. `cdd47c82` med prejetim AAC utiša samo zvok oddaljenega video elementa, ohrani kamero, doda generacijsko varno 250-ms zaščito izhodnega repa in ob koncu/napaki/preklicu skrije ikono. Pozna slika ne sme znova odpreti zaključenega prikaza; izgubljen prenos ima omejeno čakanje. Glasnost in izvirni govor nista spremenjena. To je tehnično utemeljena odprava dodatne poti podvajanja, **ne še dokaz odprave slišnega hreščanja/odmeva**.

## Avtomatski testi

Daljši prepis fizičnega telefonskega klica je vračal HTTP 413, medijski klic pa je ostal povezan. Androidov JSON zapisuje `/` kot `\/`, zato je veljaven PCM/base64 lahko presegel dotedanjo surovo HTTP mejo 350500 bajtov. Sintetični sedemsekundni WAV z odsekom skorajšnje tišine je napako reproduciral na dejanskem HTTP strežniku. `650eea89` dopušča do 700500 bajtov **samo ovojnice prepisa**; meja base64, dekodiranega WAV in osmih sekund ostane. Test preverja tudi zavrnitev prevelike ovojnice in nespremenjeno omejitev signalizacije. Vsebina fizičnega pogovora ni bila uporabljena za reprodukcijo; odpravo napake na napravi je treba še potrditi.

| Preverjanje | Rezultat |
|---|---|
| Potrjevanje začetka govora | VERIFIED: 3013 determinističnih preverjanj; preklic, stari/ponovljeni ACK, 1000 ponovitev in ponovni vstop iz povratnega klica. |
| Podedovani testi A | VERIFIED: politika zadnje izbire/redakcija, govor, SL/UK slovnica, migracije/slike/varnostne kopije/profili. To ni poslušanje. |
| Backend | VERIFIED: 136/136; zvočne dirke, ročni izklop mikrofona, ohranjeni video, prepis ne blokira SDP, stari ICE, omejena obnova, idempotenten sprejem/poročila, ponovni zagon, ločitev lastnikov, izključevanje dveh izhodnih zvočnih poti in HTTP ovojnica Androidovega prepisa. |
| Pakiranje | VERIFIED: test sestavi samo module iz Docker COPY in zažene njihov dejanski HTTP strežnik. |
| Firestore | VERIFIED: dejanska storitev, izključno sintetični zapis; nova povezava prebere zapis, ločitev lastnikov in pogojno odstranjevanje potečenega testnega zapisa. |
| WebRTC CI | VERIFIED po drugem zvočnem popravku: štiri kombinacije smeri in prepisa vklop/izklop; sintetični zvok/video, enosmerni AAC, predpomnilnik, ICE restart po izgubljenem obvestilu, sproščanje. Dejanski sintetični WAV preveri izključevanje sočasnega oddaljenega zvoka, obnovo mikrofona in skrivanje ikone. [cdd47c82](https://github.com/trsavecdusan-wq/rehab2/actions/runs/48625621546), [650eea89](https://github.com/trsavecdusan-wq/rehab2/actions/runs/48627729015). To ni poslušanje. |
| Zasebni TURN | VERIFIED: overjena dodelitev, nato sintetični Chromium klic z obveznim relay na obeh straneh, dvosmerni video/zvok, AAC, izgubljeno obvestilo ob obnovitvi, izključen prepis in sprostitev. Brez pacientovih podatkov. To ni fizični mobilni preklop. |
| Podpisana gradnja | VERIFIED: [cdd47c82](https://github.com/trsavecdusan-wq/rehab2/actions/runs/48625621529), isti certifikat kot A; tudi [650eea89](https://github.com/trsavecdusan-wq/rehab2/actions/runs/48627729148) uspešen, sprememba v njem je samo strežniška/testna. |
| Androidovi kodeki | VERIFIED na emulatorju API 30 in podpisanem 876: osem EXIF orientacij z barvnimi vogali, vir nad 2 MiB nespremenjen, dimenzije/razmerje/velikost, odstranjeni metapodatki, neveljavna in ista izhodna datoteka zavrnjeni. En veliki vzorec 47 ms, ni meritev fizične tablice. |
| UI / nadgradnja | VERIFIED: [osredotočeni test c5fd8e05](https://github.com/trsavecdusan-wq/rehab2/actions/runs/48620585347), pet sklopov: nadgradnja 874 s sintetičnim UUID/datoteko/kontaktom, VIDEO in vrnitev, kodeki, zaščita obstoječega profila pred odložiščem, prevzem povabila sveže namestitve. Predhodni celotni potek `48615726286` je opravil 12 kontrolnih točk, vključno z diagnostiko, vodiči, prepisom in mrežami 3–6, nato odkril zadnjo regresijo povabila. Teh nespremenjenih razdelkov osredotočeni potek ni ponavljal. |

Vmesni FAILED_TEST niso šteti kot uspešni: `48581095093` ni našel paketa zaradi Android 11 vidnosti v inspectorju (popravljen samo testni manifest); `48610597006` je odkril dejansko napako odložišča (popravljena v `18c59966`). Prvi Renderjev zagon je odpovedal zaradi manjkajočega `call-ice.mjs` v Docker COPY; stara storitev je ostala aktivna. Popravek `619ea9cf` in test pakiranja sta uspešna. Pri lokalni pripravi TURN preizkusa je bila napačna preslikava kopiranih polj zavrnjena pred povezavo; ponovitev s preverjenimi polji je uspešna, produkcijske poverilnice niso bile napačne.

## Fizični napravi in nadgradnja

SM-T575 / Android 13 in VOG-L29 / Android 10 sta dosegljiva prek ADB. `tools/Test-RehabDevices.ps1` je izvedel podpisano nadgradnjo iz 874 na 876 brez odstranitve aplikacije ali brisanja podatkov. Vseh **1052 tabličnih in 1013 telefonskih dostopnih zunanjih datotek** ima enake kontrolne vsote pred/po nadgradnji. Zasebni fizični UUID s tem ni neposredno pregledan; preverja ga sintetična podpisana nadgradnja na emulatorju.

Ponovna primerjava po namestitvi `cdd47c82` ob 20.33–20.34: tablica 1052/1052, telefon 1013/1013; nič spremenjenih ali manjkajočih zunanjih datotek. Tablična osebna mreža in telefonski povezani zaslon sta odprta v pokončni orientaciji. Zajemi ostanejo zasebni v `build/`.

Dejanski klic 10. 12. okoli 19.10–19.13: telefon → tablica, oba Wi-Fi, telefonski prepis izključen. Sprejem je uspel; obe napravi sta prikazali POVEZANO. Telefonska diagnostika potrjuje lokalni skladbi, prvo oddaljeno sliko, dekodirane sličice in prejete zvočne pakete. Izbran je bil neposredni par host/host. En pritisk HVALA je na telefonu prikazal ikono in ustvaril **en** dogodek `REMOTE_AAC_STARTED`. To ne izključuje zvoka, ki bi prišel še po mikrofonu.

Po koncu prvega klica sistemska diagnostika obeh naprav potrjuje odklop kamer aplikacije ter obnovo `MODE_NORMAL`. Telefonski prepis je vrnjen na prvotni VKLOP. Uporabnik prvega preizkusa ni slišal.

Ob 19.49 je telefon klical tablico v Androidovih nastavitvah: ugotovljeno je bilo eno dohodno obvestilo z obema dejanjema. Telefon je ob 19.50.06 prešel v idle in sprostil medije; natančnega razloga konca ne sklepamo samo iz idle.

Ob 19.57–19.59 je `tools/Test-RehabDevices.ps1` oba APK nadgradil na podpisani `c5fd8e05` brez brisanja podatkov. Ob 20.00.57 telefonska diagnostika potrjuje PUSH_RECEIVED in PUSH_NOTIFICATION_POSTED pri klicu iz tablice v ozadni telefon. Poznejši zajem obvestila ni več našel; poteklega obvestila ne štejemo kot dokaz nedostave.

Ponovitev okoli 20.05 je na telefonu v ozadju dejansko prikazala SPREJMI. Sprejem je vzpostavil POVEZANO; zajem prikazuje obe kameri v ustreznem razmerju. Za en pritisk HVALA je uporabnik jasno potrdil **rahel odmev/podvojen govor, hreščanje in nezapiranje ikone**. To ostaja FAILED_TEST do ponovljenega poslušanja dodatnega popravka. Test je tekel z vključeno telefonsko nastavitvijo prepisa; to samo po sebi ne dokazuje nastanka ali točnosti prepisov.

| Zahtevani fizični scenarij | Rezultat |
|---|---|
| Telefon → tablica, oba Wi-Fi, sprejem/prekinitev, prepis izključen | VERIFIED na ravni UI, medijskih števcev in sprostitve; poslušanje/kakovost WAITING_FOR_USER_ACTION. |
| Tablica → telefon, oba Wi-Fi | VERIFIED: VIDEO → dovoljen kontakt → klic, sprejem na ozadnem telefonu, povezan in vidni obe kameri. Kakovost govora FAILED_TEST. |
| Wi-Fi/mobilni, mobilni/Wi-Fi, oba mobilni; obe smeri | Nepreizkušeno, odloženo po izrecnem uporabnikovem navodilu »Za zdaj preveri samo Wi-Fi«. |
| Ozadje / zaklenjeni zaslon / FCM zvonjenje | VERIFIED: dostava obvestila pri obeh ozadnih vlogah; pri telefonu tudi dejanski sprejem. Akustični ton in zaklenjeni zaslon nista posebej potrjena. |
| Zavrnitev, ponovni klic po napaki, dejanski izpad/preklop omrežja | Nepreizkušeno na napravah; sintetični testi so ločeni zgoraj. |
| Prepis vključen med pravim klicem | VERIFIED: medijska povezava deluje z vključeno telefonsko nastavitvijo; dejansko prepoznano besedilo ni pregledano. Sintetična matrika ločeno preverja neodvisnost medijske poti. |
| Zaporedni AAC, ročno izključen mikrofon, poslušanje brez odmeva | FAILED_TEST pri poslušanju c5fd8e05; dodatni popravek pripravljen. Zaporedni fizični dotiki in fizični ročni izklop še niso preverjeni. |
| Radio pred/med/po klicu | Nepreizkušeno v B. Obstoječa logika ustavi radio med klicem; radijskega drsnika nismo spreminjali. |
| Končno poročilo dejanskega klica v e-pošti | VERIFIED: tablična diagnostika po skrbniškem odklepu potrjuje »Poročilo je varno v čakalni vrsti e-pošte.« Dostava prejemniku še ni potrjena. |

### Ponovitev cdd47c82 ob 20.40

**FAILED_TEST: rahlo hreščanje ostaja**, kot ga je opisal uporabnik. Uporabnik še ni primerjal iste besede na tablici zunaj klica. Odsotnosti odmeva in izginotja ikone ni posebej potrdil. Klic je končal sam zaradi odklopljenega USB; to ni napaka povezave, USB pa za sam klic ni potreben.

Telefonska diagnostika po ponovnem priklopu potrjuje:

- Eno `REMOTE_AAC_STARTED` ob 20.40.44,234 z `audio=false` (utišan zvok oddaljenega video elementa) in `local=true` (aktivna zapora mikrofona); `REMOTE_AAC_FINISHED` ob 20.40.45,505. Medij se sprosti šele ob 20.40.50,874 po uporabnikovi prekinitvi.
- Lokalni mediji 765 ms, povezava 4299 ms, prva oddaljena sličica 4724 ms od zagona WebView; n=1, mediana in p95 sta posamezna vzorca. To niso akustične meritve.
- Neposredni Wi-Fi host/host. Ob 20.40.45 je oddaljeni video napredoval na 522 sličic; audio RTP šteje 27 izgubljenih paketov, jitter 10 ms in 51664 nadomeščenih vzorcev od 1712640. AAC se predvaja iz zgoščeno preverjene datoteke prek podatkovnega kanala, zato RTP izgub ne pripisujemo samodejno hreščanju datoteke.
- Ni ponovnega povezovanja ali zabeležene HTTP 413 v tem klicu. To samo po sebi ne dokazuje uspešnega prepisa, saj ni potrjenega dogodka dejanskega prepoznanega odseka.

Za določitev naslednjega popravka dodana diagnostika preverjenega PCM po predvajanju: frekvenca, kanali, število vzorcev, trajanje, vzorčni vrh/RMS/absolutni odmik po kanalu in število vzorcev na polni skali. Analiza odstopi izvajanje vsakih 32768 vzorcev in zavrže rezultat preklicanega predvajanja. Ne analizira mikrofona, ne zapisuje vsebine, identitete datoteke ali pogovora in ne spreminja zvoka. Vzorčni vrh ni true-peak ali dokaz zaznane kakovosti. Dekoderska napaka se zdaj beleži kot napaka, ne kot uspešno zaključen govor; zapis obnove potrdi stanje poti. **142/142 lokalnih testov uspešnih**, med njimi meritve PCM, stereo odmik, poškodovane/prevelike datoteke, preklic analize, napaka predvajanja in zastarela obljuba začetka. Podpisana gradnja in fizični vzorci nove diagnostike še sledijo.

## Meritve odzivnosti

### Dopolnitev po namestitvi ef88b7a6

Obe napravi sta nadgrajeni z istim podpisom na `ef88b7a61a26b3fe3423b3dff063db9dad813e40`. Ponovna primerjava zunanjih datotek: tablica 1052/1052, telefon 1013/1013; nič manjkajočih, dodanih ali spremenjenih. [Podpisana/debug gradnja](https://github.com/trsavecdusan-wq/rehab2/actions/runs/48634533018) in [transportna matrika](https://github.com/trsavecdusan-wq/rehab2/actions/runs/48634532964) sta uspešni. Prvi debug poskus je ustavil zunanji Maven HTTP 429; ponovljen je bil samo neuspešni poskus brez spremembe odvisnosti. APK SHA-256 `11356cb3e3e12ea8b2dee797f8750474918bae9375e25b0f9d693179d6b5e8fc`, 186156492 bajtov. Produkcijska izdaja ni objavljena.

Fizični HVALA ob 21.14.18,993–21.14.20,258: eno predvajanje, glasnost predvajalnika 1, hitrost 1; oddaljeni video zvok utišan, zapora mikrofona aktivna. PCM: 24000 Hz, mono, 28224 vzorcev / 1176 ms, peak 707916 ppm (približno −3 dBFS), RMS 189728 ppm, absolutni DC 54 ppm, polnoskalnih vzorcev 0. Ob 21.14.20,511 sta mikrofon in oddaljeni zvok obnovljena. Uporabnik je potrdil, da ikona izgine. Sprva je še poročal o odmevu; nato je potrdil, da je slišal oba zvočnika v istem prostoru.

Pri naslednjem klicu je bila samo za eno HVALA tablična medijska glasnost začasno 0, nato v `finally` vrnjena in preverjena na prvotnih 15/15. Uporabnik je tokrat telefonski govor ocenil **»Enkrat in čisto«**. To je uspešen izoliran preizkus prejetega govora, ne razlog za trajno utišanje pacientovega povratnega govora. Običajni preizkus obeh delujočih zvočnikov zahteva ločena prostora ali slušalke; celotne matrike ne označujemo kot uspešne.

Ločena težava tabličnega izhoda: uporabnik sliši rahlo hreščanje tudi zunaj klica pri 15/15, pri začasni primerjavi 12/15 pa **»Zdaj je čisto«**. Prvotna glasnost je vedno obnovljena. Digitalni zajem izhoda znane HVALA, brez mikrofona ali klica: 48 kHz stereo, vrh −2,1466 dBFS, polnoskalnih vzorcev 0, RMS aktivnih vzorcev −12,07 dBFS, absolutni DC 0,00000547. To ni meritev zvočnika v prostoru ali dokaz, da je izvirna sinteza brez artefaktov. Prvi način podvojenega zajema je Samsung zavrnil z `registerAudioPolicy() returned -1`; drugi dokumentirani način preusmeritve izhoda je uspel in se pravilno končal.

Za utemeljeno primerjavo pripravljen začasni ločeni predvajalnik iste zajete HVALA z notranjim faktorjem 0,7 pri skupnem 15/15. Gre za približno −3,1 dB, brez spremembe radia, izvirnikov, hitrosti ali vsebine. Ta faktor **še ni v REHAB APK** in uporabnikova ocena še čaka. Testni `AudioLevelProbe` prek javnega Android API samo bere krivuljo. Na tej tablici je API, ki je [dokumentiran v dB](https://developer.android.com/reference/android/media/AudioManager#getStreamVolumeDb(int,int,int)), vrnil 0,2371 / 0,2985 / 0,3758 / 0,5623 / 1 za indekse 11–15. Teh nenavadnih vrednosti ne uporabljamo kot potrjeno pretvorbo dB v produkcijski kodi. Probe nima dovoljenj za snemanje ali dostopa do pacientovih podatkov.

### Predhodne časovne meritve

Pri n=1 sta mediana in najbližji rang p95 enaka vzorcu; tak vzorec **ne opisuje zanesljivosti ali mejne latence**. `tests/package-b/diagnostic-metrics.py` povzema samo dovoljena tehnična polja izvoza, brez prepisov, imen ali ključev.

| Meritev v zgornjem Wi-Fi klicu | Naprava | n | Mediana | p95 | Omejitev |
|---|---|---:|---:|---:|---|
| getUserMedia → razpoložljivi lokalni skladbi | VOG-L29 | 1 | 805 ms | 805 ms | Ni prva izrisana lokalna sličica. |
| Zagon WebView → prva oddaljena sličica | VOG-L29 | 1 | 22809 ms | 22809 ms | Vključuje čakanje na ročni sprejem; ni čas po sprejemu. |
| Zahteva predvajalniku → MediaPlayer.start, izbor HVALA | SM-T575 | 1 | 139 ms | 139 ms | Ni čas od fizičnega dotika ali slišni začetek. |
| Ista zahteva → prvi napredujoči položaj | SM-T575 | 1 | 432 ms | 432 ms | Tehnični približek, ne akustika. |
| Zahteva za zaporo mikrofona → potrjena odločitev, HVALA ob 19.11 in 20.06 | SM-T575 | 2 | 18,5 ms | 21 ms | Uspešna ACK 21/16 ms; ne dokazuje praznega zvočnega medpomnilnika ali odsotnosti odmeva. |
| getUserMedia → skladbi, povezani povratni klic okoli 20.05 | VOG-L29 | 1 | 573 ms | 573 ms | Ločen scenarij od prvega klica. |
| WebView → oddaljena sličica v istem povratnem klicu | VOG-L29 | 1 | 3693 ms | 3693 ms | Začetek WebView na sprejemni strani. |
| getUserMedia → skladbi, isti povratni klic | SM-T575 | 1 | 823 ms | 823 ms | Ni prva lokalna sličica. |
| WebView → oddaljena sličica v istem povratnem klicu | SM-T575 | 1 | 9188 ms | 9188 ms | Vključuje čakanje na sprejem telefona. |
| Dotik → vizualni odziv | — | 0 | — | — | Neizmerjeno. |
| Dotik → podikone | — | 0 | — | — | Neizmerjeno. |
| Prekinitev prejšnjega govora | — | 0 | — | — | Neizmerjeno na napravah. |
| Dotik → pravilen slišni govor | — | 0 | — | — | Neizmerjeno. |
| Čas do zvonjenja | — | 0 | — | — | Ni usklajenega začetnega/končnega vzorca. |
| Čas do dvosmernega slišnega zvoka | — | 0 | — | — | Števci paketov niso zaznani zvok. |

## Strežnik, varnost in omejitve

Render je po popravku pakiranja uvedel `619ea9cf`; nato je preverjeni popravek HTTP 413 **650eea89c54927d73c1d7c30a85586cdb779a6a0** ob 20.29.38 dosegel **Deploy succeeded | Live** (uvedba `dep-dcdfr17b9u1s73bakar0`). Obstoječa shramba in zasebni evropski TURN sta ohranjena. Ni novega računa, ključa, naročnine ali spremembe OTA. Samodejna uvedba ostaja izključena. Brezplačna instanca lahko ob neaktivnosti zaspi in podaljša prvi dostop; ozadnega zvonjenja še ne označujemo za zanesljivo.

Obstoječi `CallPhoneActivity.onStop()` konča aktivni medijski klic, ko aktivnost zapusti zaslon. Neprekinjen aktivni klic v ozadju zato ni implementiran oziroma potrjen; to je ločeno od dohodnega zvonjenja v zaprto aplikacijo. Sprememba tega življenjskega cikla zahteva preverjen način storitve v ospredju in sistemskih dovoljenj, ne samo odstranitev sproščanja kamere/mikrofona.

Poročila varujeta obstoječi IAM in šifriranje ponudnika. Vsebina je nedostopna po sedmih dneh; pogojni izbris poteka ob naslednji overjeni uporabi, zato mirovanje lahko podaljša fizično hrambo. Po prevzemu se vsebina odstrani, ostane potrdilo. Zasebnost je pojasnjena v obstoječem razdelku. Glavni dnevniki imajo samo dovoljena tehnična polja.

Samodejni varnostni pregled je zavrnil predlagan neposreden pregled nedavnih poročil Firestore, ker bi zbirka lahko zajela tudi druge zasebne zdravstvene zapise. Ukaz ni bil izveden. Alternativni pregled prek uporabniško odklenjene diagnostike tablice je uspel in potrdil predajo v e-poštno vrsto. Uspeh sintetične shrambe in predaja vrsti nista dokaz dostave konkretnega poročila prejemniku.

## Testni APK

- Nameščena koda `cdd47c82e85b1148f53b21227ef4bb91a6a69dec`, [gradnja](https://github.com/trsavecdusan-wq/rehab2/actions/runs/48625621529), artefakt `rehab2-main-release-apk`. Oba testna APK nadgrajena ob 20.31–20.33 z `install -r`; glavna aktivnost se zažene.
- APK SHA-256 `2ba809b725cba818912ba58f298bc8b626799e16074e2721f0fc29107903192e`, 186155859 bajtov.
- Certifikat SHA-256 `b253edef6ab6de917e70961c65d4d8b3cbc4727cbab109c6e9319e521583c51b`, enak 874 in že nameščeni prvi gradnji 876.
- Dodatni zvočni popravek `cdd47c82` je programsko preverjen; fizično poslušanje okoli 20.40 je še vedno FAILED_TEST zaradi rahlega hreščanja. Testni APK ni produkcijski tag in ni ponujen stabilnemu OTA.

## Kratki naslednji praktični koraki

1. Skrbniški dostop in pregled tablične diagnostike sta opravljena. Prejemnik naj potrdi dejansko dostavo poročila zadnjega testa; PIN ostane na napravi.
2. Napravi razmakniti v ločena prostora, odkriti kameri. Poslušati obe smeri, en pritisk HVALA in hitro menjavo treh ikon; preveriti enojni govor, prekinitev starega in obnovitev mikrofona. Ponoviti z ročno izključenim mikrofonom.
3. Pred izklopom Wi-Fi potrditi delujoča mobilna podatka. V vseh štirih kombinacijah ponoviti obe smeri; nato zavrnitev/ponovni klic, ozadje/zaklep in izpad/preklop omrežja. Ne brisati profila.
4. Ponoviti s prepisom vklop/izklop, preveriti poročilo tega testa in dostavo brez dvojnika po izpadu.
5. Zbrati vsaj pet ponovitev meritev na scenarij z jasnimi začetki/konci; za zaznavne čase uporabiti zunanjo avdio/video meritev.

Priporočena zahtevnost ostaja **EXTRA HIGH**, z zaključkom stabilizacije B pred novimi rehabilitacijskimi moduli.

## Spremenjene datoteke

- Android pod `app/src/main/java/com/rehab2/`: `MainActivity.kt`, `CallIncomingActivity.kt`, `aac/AacAudioPlayer.kt`, `aac/LiveReporting.kt`; v `calls/`: `SpeechStartGate.java`, `CallAudioSession.kt`, `CallMediaView.kt`, `CallImageTransport.kt`, `CallInstallHandoff.kt`, `CallNetwork.kt`, `CallReportQueue.kt`, `CallReview.kt`, `CallDiagnostics.kt`, `CallTranscription.kt`.
- Mediji/različica: `app/src/main/assets/calls/call.js`, `call.html`, `app/src/main/res/layout/activity_main.xml`, `app/build.gradle`.
- Strežnik: `backend/calls.mjs`, `call-ice.mjs`, `call-store.mjs`, `server.mjs`, `public-pages.mjs`, `Dockerfile`.
- Testi strežnika: `backend/call-history.test.mjs`, `call-ice.test.mjs`, `call-media.test.mjs`, `call-push.test.mjs`, `call-reports.test.mjs`, `call-transcript.test.mjs`, `calls.test.mjs`, `container.test.mjs`, `test.mjs`, `call-test-fixture.mjs`.
- CI: `.github/workflows/android.yml`, `video-call-test.yml`, `video-call-ui.yml`. Testi: `tests/package-b/SpeechStartGateTest.java`, `run.ps1`, `firestore-probe.mjs`, `diagnostic-metrics.py`; `tests/release-850/AndroidManifest.xml`, `DumpInstrumentation.java`, `ui.py`; `tests/video-calls/browser-test.mjs`, `turn-probe.mjs`, `ui.py`.
- Dokumentacija: `DEVELOPMENT_STATUS.md`, to poročilo. Zasebni zajemi, ključi, surovi dnevniki in osebne datoteke ostanejo samo v ignorirani lokalni mapi `build/`.
