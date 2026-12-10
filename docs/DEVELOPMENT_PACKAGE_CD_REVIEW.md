# Paket C + D – razvojna predaja

## Stanje in različica

**IN_PROGRESS – preverjena lokalna osnova, ne dokončana celotna arhitektura D.** Produkcijska izdaja ostaja blokirana. Paket B je razvojno predan z odprtimi fizičnimi preverjanji; kakovost zvoka je prestavljena v H.

- Veja: `codex/development-package-c-d`, osnova `bb77c2c6`; kontrolna veja `codex/checkpoint-package-b-20261210`.
- Končni testni APK: **1.2.880 / 11068**, izvor `87ec5fe25b912998aabdaf76638d61559a4e3063`.
- Nameščen na obeh fizičnih napravah; končni zagon in ohranitev podatkov preverjena. Testna koda `381b4664`; poznejše spremembe so dokumentacijske.
- APK SHA-256: `bd750a40b2d618788bd049322e3ccd98d5d76674a4d7ace1be4c52515607684c`, 186211539 bajtov.
- Certifikat SHA-256: `b253edef6ab6de917e70961c65d4d8b3cbc4727cbab109c6e9319e521583c51b`, enak obema nameščenima 876.
- [Uspešna podpisana/debug gradnja in programski testi 880](https://github.com/trsavecdusan-wq/rehab2/actions/runs/48661879743), [uspešnih 10 sklopov UI/nadgradnje/obnove v emulatorju](https://github.com/trsavecdusan-wq/rehab2/actions/runs/48663678325).
- Fizični stres kamere in predaja kamere klicu sta bila izvedena na 878 (`2451b1d9`). Edina sprememba kode aplikacije v 880 je takojšnja osvežitev napisov spodnjih modulov po izbiri zastave; kamera, baza in zvok so nespremenjeni.
- Poznejši commiti spreminjajo teste/dokumentacijo, ne kode APK. Ponovna uporaba artefakta v UI CI preveri enakost virov aplikacije in konfiguracije gradnje.
- `main`, obstoječe izdaje, produkcijski backend, podpisovanje, OTA in rollback niso spremenjeni. Nov tag/produkcijska izdaja ni ustvarjena.
- Ni spremembe predvajalnikov, radia, hitrosti ali skupnega drsnika. Nepotrjeni faktor 0,7 / −3 dB ni vgrajen.
- [Kratka navodila za preizkus ogledala, modulov in terapevtske evidence](PACKAGE_CD_QUICK_START_SL.md).

## Ugotovitve pregleda

OGLEDALO in GALERIJA sta bila prazna gumba. Camera2 spremljanje, dogodkovni video in WebRTC niso uporabljali skupnega lastništva. Profil sta dve poti zapisovali različno; nova skupna atomska sprememba uporablja isto zaporo kot obstoječa menjava UUID. Obstoječa registra slik in pacientov ostajata; ni drugega registra pacientov.

## C – izvedeno

- Ogledalo zamenja samo območje mreže. Ohranja glavo/radio, glasnost, spodnje funkcije in pokončno orientacijo. Sprednja kamera ima zrcaljen predogled, zadnja nezrcaljen; transformacija ohrani razmerje slike.
- NAZAJ je največji gumb na strani upravljalne roke oziroma ročne izbire; sledita fotografija in menjava kamere. Izhod takoj vrne ohranjene poglede mreže; sprostitev strojne kamere se dokonča asinhrono.
- Zadnja → sprednja: 10/15/30/60/120/300 s ali izključeno, privzeto 30 s. Ločen izhod ob neaktivnosti je privzeto izključen. Generacije zavračajo stare časovnike.
- Fotografija uporablja obstoječo sejo ogledala; kratka potrditev, izbirni zvok, zaščiten izklop. Omejeni dekoder, normalizacija EXIF, odstranjeni metapodatki, preverjanje prostora, atomski zapis v zasebno mapo UUID. Brez javnega MediaStore in samodejnega pošiljanja.
- Skupni koordinator: klic > ogledalo/fotografija > dovoljeno spremljanje. Camera2 preda kamero šele po `onClosed`; stari oziroma preklicani zahtevki ne dobijo novega dostopa. Klic zapre WebView ob koncu. Nadaljnje dolgotrajno testiranje WebRTC sproščanja na drugih napravah ostaja potrebno.
- Per-pacientni spodnji moduli: vklop, vrstni red, višina, dodatni meni ob pomanjkanju prostora. VIDEO ostane spodaj. Privzeti delujoči moduli so VIDEO, GALERIJA, OGLEDALO in APLIKACIJE; GLASBA odpre obstoječi lokalni modul. Nedokončane igre, risanje, učenje, vaje in stari prazni gumbi so skriti.
- V 880 je odpravljen zapozneli prevod spodnjih gumbov: ob izbiri SL/UK se napisi osvežijo takoj. Emulator preveri preklop v UK, ukrajinske kontrole ogledala in vrnitev v SL.
- Obstoječi popravki zgornje sistemske vrstice in notranjega statusa iz A niso ponovno implementirani.

## D – izvedena lokalna podlaga

- Enotno atomsko posodabljanje profilnega JSON ohrani neznana polja, uporablja obstoječi UUID in obnovi tudi staro prekinjeno transakcijo `.bak`. Dodana sta materni jezik in prvotna dominantna roka; trenutna upravljalna roka in prizadeta stran ostajata ločeni.
- `RehabDatabase`: transakcijska SQLite v `noBackupFilesDir`; občutljiva vsebina AES-256-GCM, ključ Android Keystore, AAD veže UUID/vrsto/ID/revizijo. Konflikt revizije se zavrne. Zaporedna evidenčna številka se ne porabi ponovno in ostane stabilna **v lokalni bazi**.
- Zaščiten strokovni pogled uporablja obstoječi administratorski PIN. Izbira pacienta v evidenci ne preklopi komunikatorja. Iskanje, dodajanje/urejanje imena in rojstnega datuma, obdobje z načrtovanim trajanjem, obisk, monotoni dejanski čas, opombe, zaključek, arhiv in ponovna aktivacija. Aktivnega obdobja/obiska ni mogoče arhivirati; operacije so transakcijske. Po ponovnem zagonu naprave ne izmišljamo časa aktivnega obiska.
- Pregled PDF/CSV vsebuje evidenčno številko in čase, brez imena, rojstnega datuma, fotografij ali prostih opomb. Gre za varovane osebne podatke, ne anonimizacijo. Izvoz je ročen prek SAF; samodejna e-poštna dostava ni vključena.
- Šifriran SAF izvoz/uvoz **terapevtskih zapisov**: AES-GCM, PBKDF2-SHA256, naključna sol/IV, omejitev 16 MiB, shema/UUID in transakcijska zavrnitev konfliktnega uvoza. Geslo ostane v pomnilniku. Zahtevan Android 8+. Obnova trenutno zahteva isti že obstoječi UUID.
- `patient-devices.mjs` je **neobjavljena, neintegrirana osnova**: vloge, enkratno 24-urno povabilo, preklic naprave, atomski prvi sprejem klica, oznaka sprejema drugje, idempotentni dogodki in revizijski konflikti. Kontakt ne pridobi terapevtskih pravic. Napravnih nastavitev glasnosti/zaslona/kamere ne sinhronizira.
- Varna pripravljalna mapa vsebinskega paketa: omejene poti/vrste/velikost/število datotek, SHA-256, zavrnitev podvojenih/manjkajočih vnosov in odstranjevanje samo neuspele pripravljalne mape. Aktivne vsebine se ne zamenjajo.
- E/F: rezultat z ločenimi izidi zavrnitve/prekinitve, poskusi in pomočjo; življenjski cikel predlog → izrecni sprejem → aktivno/premor/konec, premor ob klicu in zavrnitev starega rezultata/drugega pacienta. Nobene samodejne AI-izjave, diagnoze ali prisilne aktivnosti.
- [Open Board Format](https://www.openboardformat.org/) in [OBF/OBZ](https://www.publicaac.org/help/import-export/obf-and-obz/) sta primerna za izmenjavo tabel, ne celotne terapevtske evidence. Uvoz ni omogočen; preslikava ID-jev, pravice do slik, manifest in odobritev razporeda ostajajo za integracijo.

## Avtomatska preverjanja

| Preverjanje | Rezultat | Obseg dokaza |
|---|---|---|
| Prevajanje aplikacije in podpisana CI gradnja | VERIFIED | Lokalna gradnja 878; končni debug/podpisani APK 880 iz CI, 87ec5fe2; ista konfiguracija podpisa |
| Strežniška zbirka | VERIFIED, 146/146 | Simulirani ponudniki; vključeni štirje novi testi D |
| Profili/slike/migracije | VERIFIED, 309 preverjanj | 100 menjav tja/nazaj, ločitev slik, obnova dnevnika in `.bak`, zavrnitev starega lastnika/neuspelega zapisa |
| Politika kamere in časovniki | VERIFIED, 2003 preverjanja | Prednost, čakanje na ACK, preklic, stare/dvojne potrditve, 100 ciklov, izključeni AI ostane izključen |
| Šifriranje/kopije | VERIFIED, 14 preverjanj | Napačno geslo, okrnitev/sprememba glave/šifrata, AAD, omejitev velikosti, naključni IV |
| Vsebina/aktivnosti | VERIFIED, 16 preverjanj | Nedovoljene poti, vrste, hash in razširjanje; izrecni sprejem, premor, stari rezultati |
| Tri simulirane naprave | VERIFIED | En zmagovalec sprejema, druge handledElsewhere; idempotenca, preklic, potek povabila, izolacija pacientov, brez lokalnih nastavitev in nevarnih identifikatorjev |
| Android Keystore/SQLite | VERIFIED | Emulator Android 11 ter fizična Android 10 in 13; koda nameščenega APK v ločenem testnem UID, sintetični podatki |
| Nadgradnja/UI emulatorja | VERIFIED, 10 sklopov | 878 → 880, UUID, zasebni marker in kontakt, VIDEO, kodeki, ogledalo, fotografija, vrnitev na isto mrežo, SL/UK, zavrnitev dovoljenja, povabilo nove namestitve |
| Zaščiten terapevtski UI/SAF | VERIFIED | Obdobje, merjeni obisk, zasebna opomba, zaključek, dejanski PDF/CSV/šifrirani SAF izvoz, zavrnitev napačnega gesla, uspešna obnova, arhiv/ponovna aktivacija in ohranjena zgodovina/UUID |
| PDF prikaz | VERIFIED | Dejansko izvoženi enostranski sintetični PDF iz emulatorja izrisan s Poppler in vizualno pregledan; čitljiv, brez zasebne opombe |

Prvi emulator [48650176496](https://github.com/trsavecdusan-wq/rehab2/actions/runs/48650176496) je uspešen za prejšnji c461. APK 878 je iste osnovne korake ponovno prestal v [48653407500](https://github.com/trsavecdusan-wq/rehab2/actions/runs/48653407500); razširjena skripta se je ustavila na napačni primerjavi velikosti črk. Naslednji [48655965265](https://github.com/trsavecdusan-wq/rehab2/actions/runs/48655965265) je dosegel PDF-izbirnik in se ustavil, ker je predpostavil paket `com.android.documentsui`, dejanski pa je `com.google.android.documentsui`. To sta napaki testne skripte, ne dokazana neuspeha zapisa obdobja ali zagona SAF. Oba neuspeha ostajata zabeležena.

[48657772108](https://github.com/trsavecdusan-wq/rehab2/actions/runs/48657772108) je preveril dejanski PDF, CSV in šifrirano datoteko ter arhiv/ponovno aktivacijo. Ustavil se je pri izbiri datoteke za obnovo: po dotiku napisa je ostal odprt Androidov izbirnik. Test zdaj uporablja vidni seznamski pogled, celotno vrstico datoteke in omejeno čakanje na dejanski rezultat obnove.

Tudi [48660186138](https://github.com/trsavecdusan-wq/rehab2/actions/runs/48660186138) in [48661706081](https://github.com/trsavecdusan-wq/rehab2/actions/runs/48661706081) sta ostala `FAILED_TEST`: prvi zaradi drugačne hierarhije seznamske vrstice, drugi zaradi nepravilnega tipa vbrizganega dotika. Sistemskega izbirnika nismo obšli. Testno orodje zdaj pošlje `TOOL_TYPE_FINGER`, enako kot [Androidov DirectoryListBot.openDocument](https://android.googlesource.com/platform/packages/apps/DocumentsUI/+/23c4bc7db2e4efe65fbee9112faa0ecf5a3d5d5c/tests/common/com/android/documentsui/bots/DirectoryListBot.java). **Ponovitev 48663678325 uspe tudi pri dejanski obnovi**. Za ta popravek testiranja ni bila spremenjena aplikacijska obnova ali preverjanje gesla. Lokalno prevajanje testnega orodja je zahtevalo dostop do SDK zunaj omejenega okolja; ponovitev z dostopom in CI prevajanje sta uspeli.

## Fizična tablica in telefon

| Preizkus | Rezultat |
|---|---|
| Nadgradnji 876 → 878 → 880, SM-T575/Android 13 in VOG-L29/Android 10 | VERIFIED, `install -r`, isti certifikat; brez brisanja/ponastavitve |
| Ohranjene zunanje datoteke | VERIFIED pri obeh nadgradnjah: tablica 1052/1052, telefon 1013/1013; 0 manjkajočih, 0 spremenjenih |
| 25 glavnih ikon | VERIFIED: isti napisi in meje položajev pred nadgradnjo, po ogledalu/klicu ter po končni namestitvi 880 |
| 100 odpiranj/zapiranj + 100 menjav kamere | VERIFIED na SM-T575 / 878, seja pripravljena v vsakem ciklu; kamera v 880 nespremenjena |
| Samodejna zadnja → sprednja, privzeto 30 s | VERIFIED s stanjem strojne kamere |
| Fotografija in galerija | VERIFIED: ena testna fotografija v zasebni galeriji, izhod in sprostitev kamere |
| Telefon → tablica med ogledalom, isti Wi-Fi | VERIFIED: sprejem, obe stanji POVEZANO, po ena kamera, konec in samodejna obnova ogledala |
| Obnova prepisovanja | VERIFIED: za tehnični klic začasno izključena telefonska izbira, nato obnovljena na prvotno vključeno |
| Vizualna kakovost/orientacija/zrcaljenje v prostoru | WAITING_FOR_USER_ACTION: kamera je v temi oziroma zakrita po uporabnikovi potrditvi; črna slika ni potrditev teh meril |
| Dejanska kakovost zvoka, mobilna matrika, celotni testi B | Neizvedeno v C/D; prestavljeno v H |
| Fizična SD-kartica, polna shramba, odstranitev med zapisovanjem | Neizvedeno; ne šteje kot uspešno |
| Končno stanje 880 | VERIFIED: tablica `MainActivity`, telefon `CallPhoneActivity`, oba brez aktivnega odjemalca kamere |

Testno orodje s prenizkim ciljnim SDK je Android Play Protect zavrnil. Orodje je popravljeno na SDK 34 in normalna namestitev je uspela; sistemske zaščite niso izključene. Prvi fizični test je prehitro preverjal asinhrono zapiranje kamere oziroma stanje druge strani klica; ponovitev s čakanjem na obe stanji je uspela. To ni bilo popravljanje glasnosti.

Zasebna dokazila so pod prezrtima mapama `build/package-cd-device-integrity` in `build/package-cd-880-device-integrity`; poročilo namestitve je `build/device-tests/20261210-234211/POROCILO.md`. Niso na GitHubu. Fizični zasebni UUID ni neposredno prebran; njegovo ohranitev dokazuje sintetični emulator, fizični pregled pa ohranjene datoteke in osebno mrežo. Številk uspešnosti ne posplošujemo na neizvedene scenarije.

## Odprte omejitve in nadaljevanje

1. **D / IN_PROGRESS:** popolna migracija starih profilov, slik in govora v šifrirano shrambo ni izvedena. Stari podatki ostanejo na izvirnih mestih. Nova terapevtska baza ne pomeni, da je že šifriran celotni profil.
2. **D / IN_PROGRESS:** polna prenosna kopija pacienta (fotografije, govor, mreža, nastavitve in uvoz UUID na novo napravo) manjka. Sedanja kopija je omejena na terapevtske zapise obstoječega UUID.
3. **D / IN_PROGRESS:** večnapravni modul potrebuje trajni transakcijski adapter, prijavo/preverjanje identitete, produkcijske poti, Androidov odjemalec in varen prenos slik/govora. Vloge so preverjene v temeljni knjižnici; UI PIN ni nadomestilo za oddaljeno avtentikacijo. Globalno usklajene evidenčne številke še niso integrirane.
4. **C / odprto:** fizična kakovost fotografije pri osvetlitvi, daljši stres in polna shramba; dovoljen AI/ogledalo/klic na vseh napravah. Povezava zasebne fotografije neposredno v urejevalnik ikon/učno vsebino in združitev s fotografijami klicnega modula še nista izvedeni.
5. **CONTENT / IN_PROGRESS:** različice manifesta, zaupanja vreden izvor, aktivacija in vračanje paketa ter dejanski uvoz OBF/OBZ še niso omogočeni.
6. **G:** celovita terapevtska poročila/meritve, preverjeni prejemniki in zaščitena dostava ostajajo za dokončanje. Ne pošiljamo samodejnih terapevtskih podatkov.
7. **E/F:** trenutno samo lokalni modeli in življenjski cikel; učni pogon/igre niso izpostavljeni pacientu. Sledi **E – EXTRA HIGH** na teh vmesnikih, z ohranjanjem odprtih nalog D; nato F/G. **H – EXTRA HIGH** ostane za zvok, celotno matriko klicev in končne sprejemne teste.

Celotnega C+D ne označujemo `READY_FOR_NEXT_PACKAGE`. Samostojne preverjene funkcije so dostopne v testnem APK, nedokončane omrežne in rehabilitacijske funkcije ostajajo izključene.

## Spremenjene datoteke

- Kamera/moduli: `camera/CameraArbiter.java`, `CameraOwnership.kt`, `MirrorPolicy.java`, `MirrorPanel.kt`, `MirrorSettings.kt`, `PatientGallery.kt`, `PatientModules.kt`; povezave v `MainActivity.kt`, `SettingsActivity.kt`, `LiveCapture.kt`, `EventVideo.kt`, `CallMediaView.kt` in obeh postavitvah.
- Profil/podatki: `PatientProfileSwitcher.java`, `ProfileDocument.kt`, `PatientProfileStore.kt`, `PatientProfileSettings.kt`, `PatientAccessSettings.kt`, `data/ProtectedEnvelope.java`, `RehabDatabase.kt`, `TherapyActivity.kt`.
- Temelji D/E/F: `backend/patient-devices.mjs`, `content/ContentPackageStage.java`, `rehabilitation/ActivitySession.java`, `ExerciseResult.kt`.
- Manifest/različica; regresije pod `tests/package-cd`, `tests/patient-images`, `tests/video-calls`, `tests/release-850`; CI in ta razvojna dokumentacija. Obstoječe podpisne/OTA konfiguracije niso spremenjene.

Posodobljeno 2026-12-10 ob 23:46 (UTC+01:00).
