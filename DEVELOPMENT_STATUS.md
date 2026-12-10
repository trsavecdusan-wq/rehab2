# Razvojno stanje REHAB

## Aktivni paket B – EXTRA HIGH

- **IN_PROGRESS**, veja `codex/development-package-b`, osnova `36dbd985ed87655d11f7ce1fae3e52a4eb89ea67` iz paketa A. Delovno drevo je bilo čisto; oddaljeni A je bil preverjen pred razvejitvijo.
- Kandidat **1.2.876 / 11064**; še ni objavljen ali nameščen. Napravi trenutno uporabljata preverjeno 874.
- P0: domače predvajanje zdaj čaka na potrditev utišanih zvočnih skladb iz WebView. Generacijska zapora zavrne stare/ponovljene potrditve; ločeni zapori domačega in prejetega govora preprečujeta napačno obnovitev mikrofona. Video se ne utiša. Časovna omejitev zapore prepreči predvajanje brez potrditve.
- Android: klicna seja upravlja komunikacijski način in zvočnik, ohrani zunanje slušalke ter obnovi prejšnjo pot. Glasnosti tokov in ročnega izklopa mikrofona ne spreminja. AAC med klicem ne zahteva dodatnega medijskega fokusa, ki bi lahko stišal WebRTC.
- **VERIFIED**: 3013 determinističnih preverjanj potrjevanja začetka govora in 124 testov strežnika/medijske politike; podedovani testi A uspešni. Lokalni `compileDebugKotlin` uspešen. To ni dokaz odprave slišnega odmeva.
- P0: prenos AAC uporablja zaporedno obdelavo datotek in takojšen preklic; stare slike/zvočne datoteke po novi izbiri ne smejo več začeti predvajanja. Lokalni predogled se pripravi že med čakanjem na sprejem. Stari ICE kandidati se preverjajo po generaciji in ufrag. Sprejem istega klica je idempotenten.
- TURN: javni rezervni strežnik je odstranjen iz nove strežniške kode. Privzeta politika `all` dopušča neposredno povezavo; zasebni TURN ostane na voljo, če je nastavljen. Izrecni `relay` ostane podprt in brez poverilnic vrne jasno napako. Produkcijska konfiguracija še ni spremenjena.
- **VERIFIED**: vseh 130 aktualnih testov strežnika, vključno z obnovitvijo poročila po ponovnem zagonu, opt-out, idempotenco in ločitvijo profilov. Dejanski zasebni Firestore uspešno preverjen s sintetičnim zapisom, brez dostopa do pacientovih zapisov.
- **VERIFIED**: dva lokalna brskalniška WebRTC preizkusa (obe smeri, prepis vključen/izključen), sintetični zvok/video, AAC in ICE restart. Ne pomenita potrditve fizičnega odmeva.
- Trajna poročila, zasebna vrsta na tablici in transportne slike so pripravljeni za končno gradnjo. [Sprotno poročilo B](docs/DEVELOPMENT_PACKAGE_B_REVIEW.md).
- **IN_PROGRESS**: končna podpisana gradnja, preverjanje zasebnega TURN, uvedba strežniške kode po preverjanju, merjenje in fizična matrika. Render je še na `41f603e`; zasebni evropski TURN je nastavljen.
- Napravi sta dosegljivi prek ADB; produkcijska konfiguracija in stabilna izdaja nista spremenjeni. Končnega fizičnega rezultata še ni.
- Posodobljeno 2026-12-10, Europe/Ljubljana.

## Arhiv – zaključek paketa A

- Paket: **A** – odzivnost, profil, zasebnost, diagnostika in lokalni testi.
- Status: **READY_FOR_NEXT_PACKAGE** – programski obseg paketa A zaključen; spodaj so posebej navedena praktična preverjanja in odprte napake.
- Veja: `codex/development-package-a`.
- Kandidat: **1.2.874 / 11062**, ni produkcijska izdaja.
- Osnova: `4204cd2` na `codex/call-media-fix-872`; lokalna koda je bila pred začetkom čista in usklajena z oddaljeno vejo.
- Kontrolna točka: `codex/checkpoint-package-a-20261210`.
- Zadnja posodobitev: 2026-12-10 ob 15:35, Europe/Ljubljana.
- Preverjena programska koda: `bc51aa25d7c05230b86b43b7c69620fd21f3ce38`.
- [Tehnična predaja in ugotovitve za paket B](docs/DEVELOPMENT_PACKAGE_A_REVIEW.md).

## Zaključeni programski sklopi

- AAC: izbire ne čakajo več na konec posameznega govora; odstranjena odložena vrsta posameznih ikon v dodatnem komunikatorju in anonimna zakasnjena predvajanja v glavnem. Obstoječa politika generacij zavrača stare TTS/oblačne rezultate.
- Ponovljena izbira iste ikone med prevajanjem prevzame tekoči rezultat; druga izbira, jezik ali pacient ga zavrne. Novi testi pokrivajo hitre izbire in zastarele odgovore.
- Povratni klic po koncu govora se na glavni niti izvede neposredno. Prekinitev obnovi tudi mikrofon klica, kadar je bil UI-povratni klic namenoma izpuščen.
- Glavni zaslon je pokončen; statusna vrstica se skrije tudi po vrnitvi/fokusu. Indikator spremljanja ima svoje mesto v postavitvi in omogoča takojšnjo ustavitev. Androidovi sistemski indikatorji zasebnosti ostanejo.
- Obstoječi profil ima dodatna polja za slovnični spol, prizadeto stran, upravljalno roko, ročni položaj statusnih kontrol in ločene jezike. Ni novega kataloga profilov in ni zrcaljenja mreže.
- Nastavitve aktivnosti in AI-opazovanja so vezane na UUID. Stara globalna izbira se prenese samo izvirnemu profilu. Tekoči dogodki se ob spremembi profila/nastavitve zavržejo.
- Števci uporabe in spomin prehodov upoštevajo izklop spremljanja. Datoteke diagnostike klicev so ločene po pacientih.
- Govorni predpomnilnik novih pacientov je ločen; izvirni pacient obdrži svoje datoteke in delovanje brez interneta. Ključi generiranega govora že vključujejo besedilo, jezik, glas, hitrost in identiteto generiranja.
- Diagnostika govora ne shranjuje izgovorjenega besedila, ID-jev ikon ali poti. Novi prikaz diagnostike je vezan na profil; stare datoteke niso izbrisane in se ne prenesejo drugim pacientom.
- Klici: odprtje telefonske zgodovine označi prikazane neodgovorjene klice kot pregledane. Opomniki za vrnitev klica na tablici ostanejo do vrnitve klica ali polnoči.
- Dodani dogodki za prejem/prikaz/zavrnitev obvestil ter AAC-mikrofonsko zaporo in manjkajočo sliko.
- Lokalni Windows/PowerShell/ADB sistem: `tools/Test-RehabDevices.ps1`; testi brez plačljivih API: `tests/package-a/run.ps1`.

## Preverjanje

- **VERIFIED**: 2012 preverjanj politike zadnje izbire in redakcije diagnostike; 12 TTS; 33 SL/UK slovnice/glasov; 8 pravil zgrešenih klicev. Gre za programska preverjanja, ne poslušanje.
- **VERIFIED**: 103 preverjanja slik, varnostnih kopij, migracij in menjave profilov z obnovitvijo po prekinitvi.
- **VERIFIED**: 82 testov strežnika/klicev, vključno z zaporo in obnovitvijo mikrofona ter ohranitvijo izklopljenega mikrofona. Ponudniki so simulirani; brez plačljivih AI klicev.
- **FAILED_TEST**, odpravljeno: napačen `this` znotraj Android Switch ter nedostopen razredni logger iz vgnezdenega adapterja. Vmesni CI gradnji `48561703753` in `48562408490` nista uspeli; ne štejeta kot uspešna testa.
- **VERIFIED**: lokalni `assembleDebug` je po odpravi napak uspel. Predhodni poskus brez omrežja ni imel dveh že obstoječih JAR-ov; različice odvisnosti niso bile spremenjene.
- **VERIFIED**: [končna podpisana in debug gradnja ter CI testi](https://github.com/trsavecdusan-wq/rehab2/actions/runs/48567033322) za `bc51aa2`. Produkcijska objava se ni izvedla.
- **VERIFIED**: [emulator / podpisana nadgradnja](https://github.com/trsavecdusan-wq/rehab2/actions/runs/48564283345) za `5dbccda`: 12 sklopov preverjanja, sintetični UUID/datoteka/kontakt ohranjeni po nadgradnji iz 852, zaščitena navigacija in diagnostika, vodiči, shranjevanje izbire prepisovanja, mreže 3/4/5/6 in povabilo nove namestitve. Zadnja dopolnitev po tem testu ločuje pot datoteke diagnostike, brez spremembe UI.
- **VERIFIED**: vizualni pregled slike emulatorja – pokončna glavna mreža, trak glasnosti na vrhu, prikaz baterije/omrežja in brez zgornje sistemske vrstice. To je sintetični profil.
- **VERIFIED**: lokalna skripta je samodejno razlikovala obe fizični napravi in pregledala obstoječo 872 z dovoljenji kamere/mikrofona. Pred nadgradnjo zajetih 1052 oziroma 1013 kontrolnih vsot zunanjih datotek.
- **VERIFIED**: fizični SM-T575 (Android 13) in VOG-L29 (Android 10) sta nadgrajena iz 872 na **1.2.874 / 11062** z `install -r` in istim podpisom. Vseh 1052 oziroma 1013 dostopnih zunanjih datotek je po nadgradnji nespremenjenih; manjkajočih datotek ni. Zasebnega UUID na fizičnih napravah s tem nismo neposredno prebrali; ohranitev UUID je preverjena v sintetičnem emulatorju.
- **VERIFIED**: na fizični tablici je vidna pokončna osebna mreža, glasnost na vrhu in notranji prikaz baterije/omrežja; zgornja Androidova vrstica ni vidna. Telefon je odprl povezani zaslon sogovornika v pokončni orientaciji. Zagon in izgled nista test medijskega klica.
- **FAILED_TEST**, odpravljeno v testnem orodju: prvi pregled ospredja ni prepoznal Androidovega `topResumedActivity`, čeprav je bila tablična mreža vidna. Skripta zdaj upošteva zapisa Android 10/13, počaka na zagon, jasno navede različico po nadgradnji in ob neuspehu vrne neuspešno izhodno stanje. Ponovni pregled obeh naprav je **VERIFIED**.
- Naročene tri nastavitve konkretnega profila so po uporabnikovi potrditvi istovetnosti zapisane; druga JSON polja so ohranjena in izvirnik zasebno varnostno kopiran. To ni potrditev dejanske izgovorjave.
- **WAITING_FOR_DEVICE**: odziv do 50/150 ms, dejanska SL/UK izgovorjava, nič prekrivanja zvoka in celotna matrika klicev niso potrjeni.

## Testni APK

- Izvor: `bc51aa25d7c05230b86b43b7c69620fd21f3ce38`, artefakt `rehab2-main-release-apk` zgoraj navedene gradnje.
- APK SHA-256: `398c8b7635ec1eac26836d397294defc7c10d35059ab46f8dc63c28116e45b07`, 186143213 bajtov.
- Podpisni certifikat SHA-256: `b253edef6ab6de917e70961c65d4d8b3cbc4727cbab109c6e9319e521583c51b`, enak obema nameščenima 872.
- APK je namenjen testiranju. Nova produkcijska izdaja/tag, sprememba `main` ali namestitev strežniške kode se v paketu A ni izvedla. Kasnejši dokumentacijski/testni commit ne spreminja kode APK.

## Znane omejitve / naslednji paket

- **FAILED_TEST**: uporabnik je pri zadnjem fizičnem preizkusu 1.2.872 potrdil podvojen govor/odmev. Popravek poti prekinitve ni dokaz odprave akustičnega odmeva.
- AAC-prenos lahko izpusti slike nad 2 MiB; nova diagnostika to pokaže. Potrebna je omejena transportna predogledna slika, brez spremembe izvirnika.
- `localSpeech(true)` se v WebView izvede asinhrono, domači predvajalnik pa lahko začne prej. Paket B mora uvesti potrjeno zaporo pred predvajanjem ter izmeriti časovne poteke in odmev.
- Zvonjenje v ozadju je odvisno tudi od sistemskih dovoljenj, kanala, FCM, varčevanja z baterijo in življenjske dobe strežnika. Potrebni testi z zaprtim/uspavanim telefonom.
- Prejšnji javni rezervni TURN-test je potekel. Uspešna gradnja ni potrditev TURN-a ali mobilne matrike.
- Končni prepisi klicev trenutno niso v trajni strežniški shrambi; ob ponovnem zagonu ali daljšem izpadu lahko končno poročilo manjka. Potrebna trajna vrsta z idempotenco.
- Jezik učenja je shranjen in dostopen ločeno. Nov učni/terapevtski modul ni predmet paketa A. Prevodi novih jezikov se ne ustvarjajo samodejno.
- Slikovni predlogi: dekodiranje že teče zunaj glavne niti, omejeno na 512 px z 12 MiB predpomnilnikom; generiranje osnutkov ostaja ločena omrežna operacija za skrbnika. Latenca storitve ni izmerjena.
- Naslednji paket: **B – EXTRA HIGH**, stabilizacija klicev, asinhrone zapore govora, zanesljiva dostava poročil, testi z dvema napravama in merjenje odzivnosti.
- Produkcijska izdaja ostaja blokirana do praktičnega preverjanja. Podpis, OTA, rollback, osebne slike in razpored niso prepisani.
