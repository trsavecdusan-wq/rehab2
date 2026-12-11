# Paket E – razvojno poročilo

Stanje: **IMPLEMENTED / PARTIAL – testna predaja**. Osnova `6fec8f43`, veja `codex/development-package-e`, testna 1.2.882 / 11070. Produkcijske izdaje ni. Prejšnje neizvedene naloge D in H ostajajo odprte. To ni potrditev primernosti vseh vaj za pacienta.

## Izvedena koda

- Skupni ActivitySession ima predlagano/čaka/sprejeto/aktivno/premor/zaključeno/odklonjeno/prekinjeno, UUID in generacije. Klic/odhod iz učenja prekine govor ter ustavi aktivnost; nadaljevanje je izrecno.
- UČENJE: odraslim namenjeni predmeti, črke, številke, barve, oblike, dnevi, datum, ura in začetni pojmi zaporedja. Načini beseda–slika, slušna izbira, slika–beseda, dve enaki sliki in predmet–osebna fotografija. To so naloge prepoznavanja, ne dokaz prepisovanja ali samostojnega tvorjenja.
- SL/UK učna beseda/rezultati in navodila so ločeni od komunikacijskega govora. Pripravljeni sintetizirani posnetki se samo berejo; lokalni Androidovi glasovi se shranjujejo ločeno; izrecno uvožen osebni posnetek nikoli ne gre v oblak. Razpoložljivost offline SL/UK glasu je odvisna od naprave; manjkajoč glas pokaže obvestilo, ne navideznega uspeha.
- Predlog zahtevnosti temelji na treh zaključenih nalogah iste vrste, jezika in stopnje; pomoč/ponovitve preprečijo zvišanje. Skrbnik lahko določi stopnjo, zgornjo mejo in povrne prejšnjo. Zavrnitev in prekinitev nista napačen odgovor.
- Obstoječa RehabDatabase hrani šifrirane rezultate, nastavitve, program in opažanja. Nova vzporedna baza ni ustvarjena. Galerija uporablja delovno kopijo pravilnega UUID; izvirnik ostane.
- Zaščiten strokovni pogled omogoča potrditev/urejanje dnevnega programa, jezike, izvoz obstoječe terapevtske baze, rezultate in opažanja. Obsežna poročila ostajajo G.
- CALL/LANG: lokalna fotografija in nevtralni nadomestni prikaz, preklop šele po prvi videosličici; zastava v ločeni glavi, možnost levega položaja, klicna sprememba jezika ne spreminja kontakta ali kamere. Za uskladitev obeh naprav in predpomnjenje fotografije je uvedena spodaj navedena preverjena strežniška razširitev.

## Trenutni rezultati

- VERIFIED: 1827 kontrol učne politike; vseh 149 strežniških testov uspe. Lokalni Kotlin uspešno preveden tudi po zaključnem pregledu `295a38cb`.
- VERIFIED: [štirje sintetični WebRTC klici](https://github.com/trsavecdusan-wq/rehab2/actions/runs/48673739452) – obe smeri × prepis vključen/izključen; dejanske dekodirane videosličice in prejeti zvočni paketi v Chromiumu, fotografija do prve sličice, preklapljanje jezika v obe smeri brez nove kamere/PeerConnection, AAC in ponovna povezava. To niso fizične mobilne povezave ali poslušanje človeka.
- VERIFIED: nameščena koda učnega repozitorija na emulatorju v ločenem testnem UID: dva sintetična UUID, SL/UK in levo/desno upravljanje v konfiguraciji, ločeni rezultati, predlog višje stopnje, idempotentni/terminalni/zastareli zapisi, ponovni zagon brez povezave, lastništvo galerije, nespremenjen izvirnik, šifrirani podatki.
- FAILED_TEST → VERIFIED po popravku orodja: [prvi emulator](https://github.com/trsavecdusan-wq/rehab2/actions/runs/48673745617) je prestal C/D, tri učne odgovore, premor, nadaljevanje, pomoč, prekinitev in zavrnitev. Nato ni našel komunikatorja, ker je ukaz `am start` v testu ustvaril drugi LearningActivity nad prvim. Popravek `e80c94af` izvede pravi ponovni zagon in obnovitev shranjenega premora; končna ponovitev je uspešna. Prvi zagon končne ponovitve se je ustavil, ker podpisana gradnja še ni bila končana; ponovljen je bil po njenem uspehu, brez zamenjave kode APK.
- VERIFIED: Render je uvedel `553158de`, namestitev `dep-dcdjga8u01pc73almam0` je uspešna. Edina sprememba strežniške izvajalne kode glede na prej uvedeni `650eea89` je razširitev `calls.mjs` za overjeno fotografijo in začasni klicni jezik. Docker, skrivnosti, paketi, podpisovanje, samodejna namestitev in poti D se niso spremenili. Dodatna namestitev je nujna za uskladitev obeh naprav; zasebni podatki učenja ostanejo lokalni.
- VERIFIED: SM-T575/Android 13 in VOG-L29/Android 10 nadgrajena iz 880 na 882 z `install -r` in istim certifikatom. Vseh 1052 oziroma 1013 dostopnih zunanjih datotek je nespremenjenih, nič manjka; primerjana celotna glavna mreža 5 × 5 z istimi položaji in napisi. Oba zagona uspešna, tablica na mreži, telefon v vlogi sogovornika.
- VERIFIED na obeh fizičnih napravah: koda učnega repozitorija iz nameščenega APK v ločenem UID pregledovalnika je uspešno preverila dva sintetična UUID, ločitev SL/UK/levih-desnih nastavitev, prilagajanje, idempotenco, zavrnitev zastarelih/terminalnih zapisov, ponovno odprtje baze, zaščito lastništva fotografije in nespremenjen izvirnik. To ni pisanje v pravo pacientovo bazo; pravih testnih odgovorov Lani nismo dodali. Fizični zasebni UUID ni neposredno prebran; njegovo ohranitev preveri sintetični emulator.
- VERIFIED fizični UI: UČENJE se odpre z velikimi gumbi v pokončni orientaciji in se vrne na komunikator. To je pregled začetnega zaslona; fizičnih učnih odgovorov nismo vpisovali. Celoten potek naloge je preverjen na emulatorju.
- VERIFIED z omejitvami: kratek fizični Wi-Fi klic telefon → tablica, sprejem in povezava. Sprememba jezika na telefonu doseže tablično UK zastavo/napise, konec povrne SL in domačo mrežo. Obe kameri sta po klicu sproščeni, tablični zvočni način je MODE_NORMAL. Telefonski prepis, začasno izključen za test, je po ponovnem priklopu preverjeno obnovljen na vključen. Telefonski USB je med preklopom odpovedal, zato ni popolnega vmesnega zajema stanja kamere ali potrditve naslednjega klica z jezikom kontakta. Oddaljena slika je v zajemu temna; kakovost slike in zvoka v tej seji ni ocenjena. Na začetku je preverjen nevtralni nadomestni prikaz, ne stvarna fotografija drugega pacienta.
- NOT_IMPLEMENTED: zaznavanje prisotnosti za proaktivne učne predloge. Modul E kamere ne odpira in ne dodaja snemanja ali oblačnega opazovanja. Obstoječe dovoljenje spremljanja in prednost klica/ogledala sta ohranjena.
- PARTIAL: začetni nabor pojmov in primerov; napredni učni programi, strokovna vsebinska validacija vseh nalog ter polna statistična poročila še niso zaključeni.
- NOT_IMPLEMENTED: polna prenosna kopija fotografij/govora/učenja; obstoječa terapevtska kopija zajame zapise, ne medijskih datotek. Oddaljena sinhronizacija D ostaja izključena.

## Končna gradnja in ponovljivi testi

- Koda APK: `295a38cbc210c83fa6b94780698d695232c23a7b`; testni popravek `e80c94af` spreminja samo test, ne APK. [Podpisana/debug gradnja in programska preverjanja](https://github.com/trsavecdusan-wq/rehab2/actions/runs/48675873805): **VERIFIED**.
- APK SHA-256: `e51d42b7f32223078e15bf8711819b2ce18f2513441a020f3af9050f57a5a834`.
- Certifikat SHA-256: `b253edef6ab6de917e70961c65d4d8b3cbc4727cbab109c6e9319e521583c51b`, enak nameščeni 880. Artefakt je `rehab2-main-release-apk` / `rehab-release.apk`, brez produkcijske oznake ali izdaje.
- [Končni emulator](https://github.com/trsavecdusan-wq/rehab2/actions/runs/48676097534), druga izvedba, uporablja točen podpisani APK zgornje gradnje: **14 uspešnih sklopov**. Vključuje ohranitev sintetičnega UUID/datoteke/kontakta po nadgradnji 880, VIDEO, Androidove slikovne kodeke, šifrirano bazo, ogledalo, takojšnje SL/UK napise, preklic kamere, celotno zaščiteno C/D evidenco in PDF/CSV/šifrirano obnovo, štiri učne sklope ter obe regresiji povabila.
- Učni UI: trije pravilni odgovori; premor po odhodu v ozadje in pravem ponovnem zagonu; izrecno nadaljevanje brez podvojenega odgovora; pomoč, premor, prostovoljni konec, zavrnitev brez napačnega odgovora; rezultat `3 / 0 / 0 / 0`; dodano sintetično opažanje; potrjeni dnevni program ohranjen po ponovnem zagonu, pacient ga lahko odloži; UK izbira in vrnitev na SL. Omrežje aplikacije je na testnem emulatorju blokirano.
- [Chromium/WebRTC matrika](https://github.com/trsavecdusan-wq/rehab2/actions/runs/48673739452) uporablja `61597cb4`; `backend/` in `assets/calls/` do končne kode APK nimata razlik. Štirje klici z dekodiranimi sintetičnimi mediji niso fizično poslušanje ali mobilna matrika. Poznejša Androidova izboljšava najprej pokaže lokalno predpomnjeno fotografijo, ne čaka na strežnik.
- Zasebna lokalna dokazila: `build/package-e-ui-final/`, `build/package-e-transport/`, `build/package-e-device-integrity/`, `build/device-tests/20261211-005810/`. Ne objavljamo posnetkov resničnega pacientovega zaslona ali zasebnih datotek na GitHub.

## Obseg prve uporabne različice

| Zahteva | Izvedba in praktična meja |
| --- | --- |
| E-001 | IMPLEMENTED: skupni ActivitySession/ExerciseResult, generacije, trajen premor in izrecno nadaljevanje. Zaporedna številka zapisa in terminalna zapora preprečita pozno prepisovanje. Menjava UUID zavrne povratne klice. |
| E-002/003 | IMPLEMENTED: ločeni rezultati po UUID, jeziku, načinu in stopnji; pomoč, ponovitve, odzivni čas brez premora, trajanje, zavrnitev/ustavitev. Tri zaključene aktivnosti, ne en uspeh, določijo razložljiv predlog. Ročna stopnja, meja in povrnitev so v zaščitenih nastavitvah. |
| E-004/007 | IMPLEMENTED: šest načinov, vključno s »Kaj sledi?« za jutro–dan–večer–noč, začetni pojmi devetih sklopov ter osebne fotografije. Naloge označene kot prepoznavanje; prepisovanja/samostojnega tvorjenja ne predstavljajo. Nabor je začetni, strokovni pregled vsebin/prevodov je še potreben. |
| E-005/006 | IMPLEMENTED: jezik UI, navodil, besed/rezultatov in komunikacije ločen; lokalni glas ali lastni posnetki posameznih pojmov. Komunikacijski predpomnilnik samo bere, osebnih posnetkov ne pošilja. Razpoložljivost in izgovorjava glasov SL/UK na vsaki napravi še nista potrjeni. |
| E-008 | IMPLEMENTED: dovoljene razpoložljive vsebine, cilji/interesi, nato najmanj vadene vsebine istega jezika; skrbniška potrditev, vrstni red, odstranjevanje, trajanje, preklic. Pacient sprejme/odloži. Pravila delujejo brez AI-storitve. |
| E-009 | PARTIAL: nastavljiv nevsiljiv predlog ob odprtju učenja, GLASBA/POČITEK/NE ZDAJ, štiriurni odlog. Samodejnega pojavljanja nad komunikatorjem ali kamernih ocen ni. |
| E-010/011 | IMPLEMENTED: velik izhod, pomoč, beseda/navodilo, premor/konec, pokončno, levo/desno razporejanje možnosti, nastavljiva zaščita pred nenamernim dotikom. Modul ne prevzema kamere in ne izvaja novega opazovanja. Fizična uporabnost z eno roko ostaja za uporabniški pregled. |
| E-012/013 | IMPLEMENTED: zasebna delovna kopija, preverjen lastnik, izvirnik ohranjen; rezultati/filtri/časovni vrstni red/število aktivnosti/opažanja v isti šifrirani RehabDatabase. Celovita strokovna poročila ostajajo G. |
| CALL-006 | IMPLEMENTED: takojšnja lokalna fotografija, overjena osvežitev, nevtralni nadomestni prikaz, pravilno razmerje, prehod po dejanski videosličici. Stara skupna fotografija profila se sme poslati samo za izvirnega lastnika, pri drugem UUID je uporabljena nevtralna slika. |
| LANG-001/002 | IMPLEMENTED: zastava v ločeni glavi, možnost leve strani, privzeti jezik kontakta in začasna ročna sprememba. Preklic starih govornih rezultatov; isti PeerConnection/kamera potrjena v Chromiumu. Fizično preverjena sprememba telefon → tablica in tablična obnova SL ob koncu; celotna fizična matrika ostaja nepreverjena. |

## Datoteke in meja posegov

- `LearningActivity.kt`, `LearningSettingsActivity.kt`, `rehabilitation/LearningRepository.kt`, `LearningSpeech.kt`, `LearningPolicy.java`, `LearningCatalog.kt`; razširjena obstoječa `ActivitySession.java` in `ExerciseResult.kt`.
- Povezava prek `camera/PatientModules.kt`, `TherapyActivity.kt` in neizvoženih aktivnosti v manifestu. Glavne mreže ne preureja.
- Klicna integracija: `calls/CallPortrait.kt`, `CallIdentity.kt`, `CallNetwork.kt`, `CallMediaView.kt`, `CallIncomingActivity.kt`, `MainActivity.kt`, `assets/calls/call.html`, `call.js`, `backend/calls.mjs`.
- Testi: `tests/package-e/`, razširjeni ločeni Androidov pregledovalnik in `tests/video-calls/`, `backend/package-e.test.mjs`, gradnja/emulator v obstoječih Actions. Noben test ne vpisuje odgovorov v dejanski Lanin profil.
- [Kratka navodila za skrbnika in pacienta](PACKAGE_E_QUICK_START_SL.md).

## Nadaljevanje

Paket F naj uporablja isti življenjski cikel, šifrirano evidenco in izrecno pacientovo izbiro; priporočena zahtevnost **EXTRA HIGH**. D ostajajo odprti: popolna kopija, migracija, več naprav, produkcijska avtentikacija/vloge, aktivacija vsebinskih paketov ter OBF/OBZ. H ostajajo odprti: fizično hreščanje/glasnost in neizvedena mobilna matrika. E teh sklopov ne označuje kot dokončanih.

## Varovane meje

Glavne ikone se ne premikajo, podpis/OTA/rollback ostanejo; ni sprememb ojačenja ali radijskega drsnika. Testni pacienti in lokalna dokazila se ne objavijo kot podatki pravega pacienta. Uspešna gradnja ni potrditev fizične izgovorjave.

Končno stanje je vezano na zgoraj navedene commite, gradnje in zasebna dokazila; njihove časovne oznake so ohranjene.
