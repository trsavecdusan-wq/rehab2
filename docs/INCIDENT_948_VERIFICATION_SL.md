# Preverjanje popravka 1.2.948 / 11136

## Dopolnitev: lokalni govor brez interneta na 962

12. 12. 2026 ob 03:49 UTC je na SM-X306B / Android 16 dejanska javna pot `AacAudioPlayer.speakText` iz podpisane 1.2.962 uspešno končala šest kombinacij: SL in UK pri 0,75 / 1 / 1,25. Testni APK uporablja svoj UID in sintetična stavka; nima internetnega dovoljenja. Dodatno sta bila samo na tej tablici začasno izključena Wi-Fi in mobilni podatki. Pred in po predvajanju ni bilo aktivnega privzetega omrežja; USB ni bil v načinu omrežne delitve. Prvotni nastavitvi `wifi_on=1` in `mobile_data=1` sta obnovljeni v `finally`; naknadni pregled potrdi tudi aktivno omrežje.

Pogon vrne READY in vseh šest predvajanj COMPLETED. Hitrost/višina predvajalnika sta 1, ker hitrost že vsebuje sinteza. Časi dogodkov v ms, n = 1 na kombinacijo: SL 2021 / 1604 / 1298; UK 2273 / 1951 / 1570. To niso akustične meritve, primerjava kakovosti ali potrditev ukrajinske izgovorjave. Poslušanje teh lokalnih glasov ostaja **NOT_TESTED**. Uporabnikova prejšnja potrditev spodaj se nanaša na druge predoglede.

Dokazi: `build/incident-938-second-tablet/speech-962-local-tts-offline.txt`, `offline-962-original-network.json`, `offline-962-network-evidence.json`, `offline-962-restored-network.json`. Pacientove nastavitve in izvirni govorni posnetki niso spreminjani. To ni test klica prek mobilnih podatkov.

## Prvotna kontrolna točka 948

Stanje 12. 12. 2026. APK iz `836c0585841b627e8bd4026e0121923c5c635534` je nameščen samo na drugi tablici SM-X306B / Android 16. Telefon in prva tablica ostajata nespremenjena. Javna izdaja/OTA ostaja 938.

## Vzroki in popravek

Sesutje 938 je dokazano povzročilo branje odsotne/neberljive konfiguracije LiveBackend pri zagonskem `CallPushWork.history`; veljavna kontakta nista dokazan vzrok. Popravek varno preskoči nenastavljen dodatni klicni modul. Poškodovane kontakte ohrani v izvirniku in ne odobri novih dovoljenj.

Pri govoru sta bila ločena zapisa izbire glasu: nastavitve storitve in pacientova govorna vloga. AAC je lahko takoj predvajal star posnetek z neznanim glasom in hitrostjo. Native predvajanje starega posnetka ni uporabilo nove hitrosti. Izbira glasu/hitrosti je zdaj skupna, vodičev glas ostane ločen, shranjevanje ne zahteva ključa. Neshranjeni predogled uporablja izbrane parametre in nikoli starega posnetka. Nov govor ima točen ključ predpomnilnika; nepreverjeni original ostane jasno označeno nadomestilo. Staremu posnetku se uporabi relativni faktor s stalno višino, generiranemu/TTS pa faktor 1, ker hitrost že vsebuje. Digitalno ojačenje in radio se ne spreminjata.

Obnovitev po treh dejanskih zagonskih napakah uporablja minimalen native zaslon, izvoz omejene diagnostike, obstoječi zaščiteni OTA/katalog ter nadzorovan ponovni poskus. Ne obide PIN-a ali podpisa in ne briše podatkov. Ne more prestreči vseh napak Androida.

## Gradnja in programska preverjanja

- **VERIFIED**: [podpisana gradnja 48901150361](https://github.com/trsavecdusan-wq/rehab2/actions/runs/48901150361), [celotni emulator 48902377579](https://github.com/trsavecdusan-wq/rehab2/actions/runs/48902377579).
- Certifikat SHA-256: `b253edef6ab6de917e70961c65d4d8b3cbc4727cbab109c6e9319e521583c51b`. APK SHA-256: `fd236b727163c98b79fea3f696499c0fb3e5304f2c81dd34150d9c8d2058167f`.
- Celotni lokalni JVM, 52 testov lokalizacije, 26 medijskih JS testov, 11 strežniških jezikovnih testov ter 30 determinističnih kontrol faktorja hitrosti uspejo. Končna kompilacija uspe z `--no-problems-report`; predhodni poskus se je ustavil pri Gradlovem zapisovanju poročila zaradi TimeoutException.
- Emulator: ponovitev sesutja podpisane 938, nadgradnja z ohranitvijo sintetičnih kontaktov/UUID/dovoljenj, pet zagonov in ponovni zagon emulatorja, poškodovan JSON brez izgube originala, trije dejanski padci izoliranega procesa, prag obnovitve, napačen PIN, nadzorovana izolacija, zdrav zagon in nova različica.
- Dejanski dialog na emulatorju: PREKLIČI ne zapiše izbire, SHRANI deluje brez ključa, izbira ostane po ponovnem zagonu. Predogled brez storitve jasno pove razlog. Posnetka obnovitvenega zaslona in ponovno odprtega govornega dialoga sta vizualno pregledana.

## Fizična tablica

- **VERIFIED**: nadgradnja 944 → 948 z istim podpisom; vseh 1051 pregledanih zunanjih datotek ima enak SHA-256. To ni polna varnostna kopija zasebne baze.
- Obnovitveni zaslon je odprt po uporabnikovem vnosu obstoječega PIN-a. Preverjeni so čitljivost pri veliki pisavi, pomik do vseh gumbov, dejanski izvoz `rehab-startup-diagnostic.json` v Prenose ter izhod v nastavitve. Izvoz vsebuje samo omejeno tehnično stanje, ne imen, sporočil ali poverilnic. Prave aplikacije nismo namerno sesuvali, izolirali ali ponastavljali.
- 80 izoliranih kontrol produkcijskih nastavitev/koordinatorja/predpomnilnika ter preverjanje vztrajnosti po ponovnem zagonu uspejo. Kodirni vzorec ni dokaz kakovosti glasu.

### Poslušanje uporabnika

Predogled dejansko nameščenega APK in konfigurirane govorne storitve; vsi vzorci končajo predvajanje. Nobene nove izbire nismo shranili. Medijska glasnost je bila začasno 6/15 in po preizkusu povrnjena na prvotnih 0/15.

| Preizkus | Potrditev uporabnika |
| --- | --- |
| Isti SL stavek, coral in echo pri 0,75 | Različna glasova in čist govor. |
| Isti SL stavek, echo pri 0,75 / 1 / 1,25 | Tri jasno različne hitrosti in čist govor. |
| UK stavek, echo pri 1 | Jasno slišen in brez popačenja. Pravilnost izgovorjave ni ocenjena. |

### Meritve shranjenega govora

Kopija resničnega posnetka »Hvala« (1074 ms) v ločenem testnem UID, brez ključa; javna produkcijska pot `playOrSpeak`. Merimo od dogodka začetka do konca MediaPlayer, ne od dotika in ne akustike. Višina je 1. Izvirna datoteka ostane enaka po SHA-256.

| Faktor | Ponovitve v ms | Mediana | P95 (nearest rank) | n |
| --- | --- | --- | --- | --- |
| 0,75 | 1510, 1488, 1502 | 1502 | 1510 | 3 |
| 1 | 1182, 1176, 1180 | 1180 | 1182 | 3 |
| 1,25 | 959, 963, 967 | 963 | 967 | 3 |

Majhen vzorec potrjuje uporabo faktorja, ne celotne matrike zaznane kakovosti. Govorni posnetek in zasebni dokazi ostajajo v ignoriranem `build/`, ne v repozitoriju.

## Dodatna fizična kontrola prekinjanja govora

Izolirani test dejanskega `AacAudioPlayer` na SM-X306B / Android 16 z 948 je prestal deset ponovitev: zakasnela potrditev stare izbire ne začne govora; ponovljena potrditev predvaja samo enkrat; ustavitev sprosti MediaPlayer; zavrnitev omogoča naslednjo veljavno izbiro; sprememba govorne nastavitve razveljavi čakajoči odgovor. Kopija resničnega posnetka ostane nespremenjena. Pacientov profil se ne uporablja.

Čas od odpreme ukaza na glavno nit do vrnitve ustavljenega predvajalnika je 67, 72, 72, 81, 67, 74, 74, 75, 77 in 70 ms (n = 10, mediana 73 ms, P95 nearest-rank 81 ms). To ni čas od dotika ali akustični konec zvoka; test tudi ne potrjuje mikrofona WebRTC ali odsotnosti odmeva. Dokazilo: `build/incident-938-second-tablet/speech-948-race-summary.json`. Enak regresijski scenarij za CI uporablja sintetično tišino, nikoli pacientovega posnetka; nova CI izvedba še sledi.

## Spremljanje ADB (neprekinjeni tek)

Monitor vsakih 30 sekund bere samo ciljno drugo tablico in njen USB-vmesnik. Beleži čas, ADB/PnP, napajanje, budnost in ob spremembi omejene identifikatorje sistemskih dogodkov. Ne spreminja varnostnih nastavitev ali drugih naprav. Dvourni in 24-urni sklep nastaneta šele po dejanskem času; ob zaključku tega preverjanja še nista dosežena. Prejšnje kratke različice monitorja so imele težave zapisovanja datotek; to niso bili dokazi izgube ADB. Končna različica uporablja atomarne posnetke in ločeno zazna vrzeli spremljanja.

## Omejitve in nadaljevanje

### Dodatna fizična kontrola lokalnega Android TTS

Na SM-X306B / Android 16 s podpisano 948 je ločena instrumentacija izvedla dejanski javni `speakText` brez servisnega ključa in s sintetičnim stavkom. Vseh šest kombinacij SL/UK × 0,75/1/1,25 se konča brez napake. Diagnostika potrdi `android_tts`, izbrani jezik in kodirano hitrost; MediaPlayer ostane pri hitrosti 1 in višini 1 (brez dvojnega spreminjanja).

| Jezik | Nastavljena hitrost | Trajanje dogodkov predvajalnika (ms), n = 1 |
| --- | --- | --- |
| SL | 0,75 | 1913 |
| SL | 1 | 1607 |
| SL | 1,25 | 1311 |
| UK | 0,75 | 2094 |
| UK | 1 | 1759 |
| UK | 1,25 | 1452 |

To ni meritev akustike ali od dotika. Glasnost ni bila spremenjena in **poslušanje lokalnih glasov ni opravljeno**. Omrežje ni bilo izključeno: odsotnost dovoljenja INTERNET v testnem UID ne zagotavlja odsotnosti omrežja pri sistemskem pogonu. Dokazilo: ignorirani `build/incident-938-second-tablet/speech-948-local-tts-before.txt`. Izvirni pacientov profil in njegove nastavitve niso uporabljeni ali spremenjeni.

**NOT_TESTED**: celotna fizična matrika lokalnih SL/UK TTS pogonov, spremenjenega glasu brez interneta, vodiča/učenja/statusnih stavkov, radia med govorom, vseh kontaktnih prekinitev ter prevedenih in istojezičnih klicev s starejšim telefonom. Starejši telefonski APK še ne uporablja novega faktorja za neoznačene posnetke; nove generirane datoteke imajo hitrost že kodirano. Namestitev druge naprave ni izvedena.

Fizično nismo izvajali nove OTA namestitve iz obnovitvenega zaslona, ker javni OTA še vedno ponuja 938 in ne sme zamenjati novejšega popravka. Vnos PIN-a/izolacija/ponovna vzpostavitev sta avtomatsko preverjena na emulatorju s sintetičnimi podatki. Celotni F + G in odprti paket H ostajata ločena, nedokončana sklopa.
