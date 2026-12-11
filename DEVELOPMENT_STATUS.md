# Razvojno stanje REHAB

## Aktivni paket F + G – EXTRA HIGH

- **IN_PROGRESS**: veja `codex/development-package-f-g`, osnova E `4954ab9a56587abe8356eebd6fb412ae3a1953be`, kontrolna veja `codex/checkpoint-package-e-20261211`. Lokalno drevo je bilo pred začetkom čisto. Produkcijska izdaja ni dovoljena.
- **IN_PROGRESS – LANG-GLOBAL-001**: skupni podatkovni slovar SL/UK za vmesnik, pomoč, dokumente in e-pošto; ločen jezik strokovnega uporabnika, dokumenta in prejemnika. Izvirne izjave in opombe ostajajo izvirniki. Migracija starih zaslonov in izpisov še poteka; celotne lokalizacije še ne označujemo kot preverjene.
- **IN_PROGRESS – urejevalnik ikon**: 2791 ključev SL/UK. Meni, poročilo pregleda in viri slik so lokalizirani; jezik besedil ikone je izbran posebej od jezika menija. Urejanje posodobi samo izbrani jezik, kopija nove izjave ne prevzame napačnih starih prevodov/posnetka izvirne ikone. Statusi pregleda imajo stabilne kode in berejo stare oznake. 18 testov slovarja, Kotlin kompilacija in prevod instrumentacijskega testa uspejo; dejanski novi test shranjevanja še ni izveden.
- **VERIFIED – `fddb51e0`**: podpisana gradnja `48705425766` uspe; emulator `48705763250` še teče. Fizični napravi ostajata na 882.
- **IN_PROGRESS – spremljanje in poročila**: 2619 ključev SL/UK. Lokalizirani zasloni živega preizkusa/spremljanja, stanja zajema/pošte/priprave govora, pregled izsekov in oznake poročila seje. Asinhrona stanja hranijo ključ in vrednosti do izrisa; napaka ni več prepoznana po slovenski besedi. Viri opažanj in povezave potrditev imajo stabilne kode/časovne reference; stari zapisi ostanejo nedotaknjeni. 17 testov slovarja, 154 backend testov in lokalna Kotlin kompilacija uspejo; novi instrumentacijski testi so prevedeni, izvedba še sledi.
- **VERIFIED / PARTIAL – `ffd2ca16`**: podpisana gradnja `48702496248` uspe. Emulator `48702548895` preveri razširjeni učni katalog, ločene jezike, izvoz in dejansko UK shranjevanje hitrosti 0,75. Nato po ponovnem zagonu ni nastala datoteka testne dostopnostne hierarhije. Celotni test je neuspešen; orodje zdaj shrani dejanski rezultat instrumentacije in največ trikrat ponovi samo branje. Vzrok manjkajočega zajema še ni potrjen; ni trditve o uspešni celotni UI poti.
- **VERIFIED – prvi sklop F/G**: podpisana gradnja `48687931656`, popravljeni testni podatki `0d0a6c47`, emulator `48691518764` (16 sklopov). Preverjeni nadgradnja sintetičnega profila, šifrirane transakcije, zgodovina/povrnitev, ločitev pacientov, CSV med jeziki ter SL/UK/dvojezični PDF. Vseh sedem strani nastavitev vizualno pregledanih; vdelane pisave, cirilica in izvirne opombe preverjene tudi programsko.
- **IN_PROGRESS – širitev lokalizacije**: 2312 skupnih ključev na jezik, iz njih ustvarjeni Androidovi viri, spletni klicni katalog in strežniški slovar. Dodatno migrirani uvoz/pregled osebnih ikon, priprava primerjave govora, razvojni predlogi, ogledalo/galerija/moduli ter učni pojmi, navodila, razlage predlogov in izpisi rezultatov. Spol, stanje radia, vrste AI-predlogov in ID-ji vaj ostajajo stabilne strojne vrednosti; lokalizirani decimalni vnos, enote in datumi. 16 lokalizacijskih testov in lokalna kompilacija uspejo; zadnja backend matrika 154 testov. Stari nepokriti zasloni ostajajo odprti.
- **VERIFIED / PARTIAL – emulator 48700191929**: kandidat `1f73d44b`, podpisana gradnja `48699762609`. Nadgradnja, klinični/učni sklop, ločeni jeziki strokovnih uporabnikov/prejemnikov, CSV in 2+2+3 strani PDF uspejo; UK shranjevanje spola uspe. Nato test ni pomaknil zaslona do kartice govora. XML potrjuje, da je kartica pod vidnim delom, zato je dodano pomikanje. Celotni test ni uspešen; ponovitev in nove kontrole razširljivega učnega kataloga sledijo.
- **FAILED_TEST → popravljeno, ponovitev čaka**: emulator `48697733298` se je ustavil pri iskanju starega dvojezičnega napisa »NAZAJ / НАЗАД«. Zajeti XML potrjuje pravilen slovenski »NAZAJ«; test je posodobljen. Ta zagon še ni dosegel novih preverjanj nastavitev. Podpisana gradnja `48697696516` za `f05e29f0` je uspešna.
- **VERIFIED**: podpisana/debug gradnja `48695469535` in štirje sintetični klici `48695468964` za `2ef752e5`, obe smeri × prepis vključen/izključen. Dodatna migracija glavnih nastavitev lokalno kompilirana; njen novi emulator vključuje dejansko shranjevanje UK vrednosti in branje v SL, rezultat še čaka.
- **PARTIAL**: katalog trenutno pokriva 14 učnih nastavitev, ne vseh starih nastavitev. F/G in LANG-GLOBAL-001 še nista zaključena.
- Nameščena različica ostaja **1.2.882 / 11070**. Ni sprememb ojačenja, radia, podpisovanja, OTA ali rollbacka. Odprta preverjanja D/H iz E ostajajo odprta.

## Predaja paketa E – EXTRA HIGH

- **IMPLEMENTED / PARTIAL – testna predaja**: veja `codex/development-package-e`, osnova `6fec8f43`, kontrolna veja `codex/checkpoint-package-cd-20261210`; začetno delovno drevo čisto in oddaljena osnova enaka. Odprte omejitve spodaj niso označene kot dokončane.
- **IMPLEMENTED**: dejanski lokalni modul UČENJE, skupni ActivitySession/ExerciseResult, razložljivi predlogi 2–6 možnosti, ločeni jeziki, osebne fotografije, lokalni posnetki, zaščitene nastavitve/dnevni program in rezultati v isti šifrirani terapevtski bazi. Predlog ne začne govora ali aktivnosti sam.
- **VERIFIED**: 1827 determinističnih kontrol učne politike, 149 strežniških testov; [končna podpisana/debug gradnja](https://github.com/trsavecdusan-wq/rehab2/actions/runs/48675873805), [14 sklopov emulatorja](https://github.com/trsavecdusan-wq/rehab2/actions/runs/48676097534) in [štirje sintetični WebRTC klici](https://github.com/trsavecdusan-wq/rehab2/actions/runs/48673739452). Emulator preveri nadgradnjo 880, ohranitev sintetičnega UUID/datoteke/kontakta, C/D, dejanske učne odgovore, premor po ponovnem zagonu, rezultate, program, SL/UK in povabilo nove namestitve. Prejšnja napaka testnega odpiranja dveh učnih zaslonov je odpravljena; prvi neuspeh ni štet kot uspešen test.
- **VERIFIED na napravah**: testna **1.2.882 / 11070**, koda APK `295a38cbc210c83fa6b94780698d695232c23a7b`, nameščena na SM-T575/Android 13 in VOG-L29/Android 10 z istim podpisom. Vseh 1052 + 1013 dostopnih zunanjih datotek je nespremenjenih; 25 glavnih ikon na istih položajih. UČENJE se odpre in vrne na mrežo. Šifrirani učni repozitorij iz nameščenega APK je na obeh napravah prestal test dveh sintetičnih pacientov v ločenem testnem UID; Lanina statistika ni uporabljena za testne odgovore. Zasebnega UUID dejanskega profila s tem nismo neposredno pregledali.
- **IMPLEMENTED / VERIFIED z omejitvami**: fotografija do prve videosličice in zastava SL/UK; Render uveden na `553158de` (samo nujna razširitev `calls.mjs`, brez spremembe skrivnosti ali poti D). Fizični klic telefon → tablica se poveže, ročna sprememba na telefonu doseže tablično UK mrežo, konec vrne tablico v SL in sprosti obe kameri. Telefonski USB je prekinil vmesno diagnostiko, zato ohranitve iste fizične kamerne seje skozi spremembo jezika ne razglašamo za potrjeno; to je preverjeno v Chromiumu. Prvotno vključen prepis telefona je po testu obnovljen. Brez novega poslušanja zvoka ali potrditve ostre oddaljene slike.
- **PARTIAL / NOT_IMPLEMENTED**: pobuda je samo ob odprtju učenja; kamera ne ocenjuje prisotnosti za učne predloge. Strokovni pregled začetnih vsebin, SL/UK izgovorjave, fizična uporabnost z eno roko ter širša praktična matrika ostajajo odprti.
- **D odprto**: popolna kopija/migracija, več naprav, produkcijska avtentikacija/vloge, aktivacija vsebine in OBF/OBZ. **H odprto**: fizična kakovost zvoka, glasnost in neizvedena mobilna matrika. Ojačenja, radio, podpis, OTA in rollback niso spremenjeni. Produkcijski APK ni objavljen.
- Naslednji razvoj: **F – EXTRA HIGH**, na tej testni osnovi in z ohranjenimi odprtimi nalogami. [Poročilo E](docs/DEVELOPMENT_PACKAGE_E_REVIEW.md), [kratka navodila](docs/PACKAGE_E_QUICK_START_SL.md).

## Predaja C + D – zgodovinsko stanje različice 880

- **IN_PROGRESS**: zaključena je preverljiva lokalna osnova C/D, celotna večnapravna arhitektura še ni dokončana. Veja `codex/development-package-c-d`, osnova `bb77c2c6`; kontrolna veja `codex/checkpoint-package-b-20261210`.
- **VERIFIED**: testna **1.2.880 / 11068**, koda APK `87ec5fe25b912998aabdaf76638d61559a4e3063`, nameščena na SM-T575 (Android 13) in VOG-L29 (Android 10), isti podpis. 1052 + 1013 dostopnih zunanjih datotek po nadgradnjah 876 → 878 → 880 nespremenjenih; 25 glavnih ikon na istih položajih. Tablica je na mreži, telefon na zaslonu sogovornika, aktivnih kamer ni.
- **VERIFIED**: 880 osveži napise spodnjih modulov takoj po izbiri zastave; preklop SL/UK in ukrajinske kontrole ogledala preverjeni na emulatorju. Glede na 878 je to edina sprememba kode aplikacije; nova številka loči različni vsebini APK.
- **VERIFIED na 878**: fizičnih 100 odprtij/zapiranj ogledala + 100 menjav kamere, 30-sekundni samodejni povratek, zasebna fotografija, dohodni klic med ogledalom, povezanost obeh naprav, ena kamera na napravo, povratek v ogledalo in izhod. Koda kamere v 880 je enaka. To ni novo poslušanje zvoka.
- **VERIFIED**: Android Keystore/SQLite na obeh fizičnih napravah v ločenem testnem UID; 146 strežniških testov, 309 preverjanj profilov/slik/migracij, 2003 kontrol kamere/časovnikov, 14 šifriranja, 16 vsebine/aktivnosti.
- **VERIFIED**: [podpisana/debug gradnja 880](https://github.com/trsavecdusan-wq/rehab2/actions/runs/48661879743) in [10 sklopov UI/emulatorja](https://github.com/trsavecdusan-wq/rehab2/actions/runs/48663678325). Dejansko izvoženi PDF/CSV/šifrirana kopija, napačno geslo zavrnjeno, pravilna obnova uspešna, zgodovina po arhivu/ponovni aktivaciji ohranjena. Testna koda `381b4664`; prejšnji neuspehi izbirnika dokumentirani in odpravljeni v orodju z dogodkom dotika prsta.
- **WAITING_FOR_USER_ACTION**: vizualna potrditev ostrine, orientacije in zrcaljenja v osvetljenem prostoru. Uporabnik potrjuje, da je tablica trenutno v temi oziroma je kamera zakrita. Tehnično odpiranje kamere ni potrditev kakovosti slike.
- Lokalno: ogledalo, moduli, zasebna galerija, zaščitena terapevtska evidenca, pregled PDF/CSV in šifrirana kopija terapevtskih zapisov. Nedokončane igre/učenje ostajajo skriti.
- Odprto: popolna šifrirana migracija starih podatkov in prenosna kopija celotnega pacienta; trajni adapter in integracija več naprav/vlog/sinhronizacije; aktivacija/vračanje vsebinskih paketov; fizična SD/izpad/obnovitev. Ti temelji niso omogočeni na produkcijskem strežniku.
- Paket B je **razvojno predan z odprtimi preverjanji**. Zvok in preostala fizična matrika ostaneta za H. Faktor 0,7 / −3 dB ni vgrajen; govor, radio, skupni drsnik, podpis, OTA in rollback niso spremenjeni. Produkcijska objava ostaja **BLOCKED**.
- Naslednji razvojni paket: **E – EXTRA HIGH**, na potrjenih lokalnih vmesnikih; odprta integracija D ostaja obvezna in ne dobi oznake READY_FOR_NEXT_PACKAGE zgolj zaradi napredovanja.
- [Podrobno poročilo in omejitve C + D](docs/DEVELOPMENT_PACKAGE_CD_REVIEW.md), [kratka navodila](docs/PACKAGE_CD_QUICK_START_SL.md). Posodobljeno 2026-12-10 ob 23:46 (UTC+01:00).

## Predaja paketa B – odprta preverjanja za H

- **IN_PROGRESS**, veja `codex/development-package-b`, osnova `36dbd985ed87655d11f7ce1fae3e52a4eb89ea67` iz paketa A. Delovno drevo je bilo čisto; oddaljeni A je bil preverjen pred razvejitvijo.
- Kandidat **1.2.876 / 11064**, koda `ef88b7a6`, je ponovno nameščen na SM-T575 in VOG-L29 z istim certifikatom. Produkcijski APK ni objavljen. Uporabnik je potrdil zapiranje zaključene ikone in en čist telefonski govor pri izoliranem poslušanju; celotna fizična matrika ostaja odprta.
- P0: domače predvajanje zdaj čaka na potrditev utišanih zvočnih skladb iz WebView. Generacijska zapora zavrne stare/ponovljene potrditve; ločeni zapori domačega in prejetega govora preprečujeta napačno obnovitev mikrofona. Video se ne utiša. Časovna omejitev zapore prepreči predvajanje brez potrditve.
- Android: klicna seja upravlja komunikacijski način in zvočnik, ohrani zunanje slušalke ter obnovi prejšnjo pot. Glasnosti tokov in ročnega izklopa mikrofona ne spreminja. AAC med klicem ne zahteva dodatnega medijskega fokusa, ki bi lahko stišal WebRTC.
- **VERIFIED**: 3013 determinističnih preverjanj potrjevanja začetka govora; podedovani testi A uspešni. Lokalni `compileDebugKotlin` uspešen. To ni dokaz odprave slišnega odmeva.
- P0: prenos AAC uporablja zaporedno obdelavo datotek in takojšen preklic; stare slike/zvočne datoteke po novi izbiri ne smejo več začeti predvajanja. Lokalni predogled se pripravi že med čakanjem na sprejem. Stari ICE kandidati se preverjajo po generaciji in ufrag. Sprejem istega klica je idempotenten.
- TURN: javni rezervni strežnik je odstranjen. Privzeti `all` dopušča neposredno povezavo, zasebni TURN ostaja nastavljen. **VERIFIED**: overjena dodelitev zasebnega TURN ter sintetični dvosmerni video/zvok z obveznim `relay`, prenosom AAC, izgubljenim signalom ob obnovitvi in sprostitvijo medijev. Fizična mobilna matrika ostaja nepreverjena.
- **VERIFIED**: 136 testov strežnika po dodatnem zvočnem popravku, vključno z obnovitvijo poročila po ponovnem zagonu, opt-out, idempotenco, ločitvijo profilov, zagonom vsebine produkcijskega vsebnika, izključevanjem dveh izhodnih zvočnih poti, skrivanjem zaključene ikone in dejansko HTTP omejitvijo prepisa. Zasebni Firestore preverjen samo s sintetičnim zapisom.
- **VERIFIED**: CI matrika štirih sintetičnih WebRTC klicev (obe smeri × prepis vključen/izključen). Ne pomeni potrditve fizičnega odmeva.
- **VERIFIED**: Androidovi kodeki v nameščenem podpisanem APK na emulatorju: vseh 8 orientacij EXIF, vir nad 2 MiB ostane nespremenjen, omejitev transportne slike, razmerje, odstranjeni metapodatki in zavrnitev neveljavne datoteke. Končni osredotočeni emulator `48620585347` je uspešen: nadgradnja 874, VIDEO, kodeki in obe regresiji povabila. Prejšnjih 12 uspešnih UI kontrolnih točk je ločeno navedenih v poročilu.
- **VERIFIED**: fizični klic telefon → tablica na istem Wi-Fi, sprejem, stanje povezan, dekodirani video in prejeti zvok v tehničnih podatkih telefona, en dogodek prejete AAC izgovorjave, prekinitev, sprostitev obeh kamer in obnova `MODE_NORMAL`. Prepis je bil za ta klic izključen; nato je njegova prvotna nastavitev na telefonu obnovljena.
- **VERIFIED**: nadgradnja iz 874 z istim certifikatom; vseh 1052 oziroma 1013 dostopnih zunanjih datotek je ostalo nespremenjenih. Fizičnega zasebnega UUID s tem nismo neposredno pregledali.
- **FAILED_TEST → popravljeno**: vsebnik ni vseboval novega `call-ice.mjs`; dodana datoteka in regresijski test pakiranja. Render je uspešno uveden na `619ea9cf`. Poverilnice, plačljivi paket in samodejna namestitev niso spremenjeni.
- **FAILED_TEST → VERIFIED**: emulator je odkril poznejšo preusmeritev obstoječega profila zaradi povabila v odložišču in dvojno inicializacijo svežega zagona. Oba popravka sta preverjena. Testni emulator ima blokiran dostop aplikacije do interneta, zato ne prevzema sintetičnih povabil na živem strežniku.
- **VERIFIED**: fizični klic tudi iz tablice prek obstoječega VIDEO v telefon v ozadju; viden sprejem, POVEZANO in obe kameri. Obvestilo pri obeh ozadnih vlogah je potrjeno. Zaklenjen zaslon ni preizkušen.
- **FAILED_TEST**: uporabnik je pri poslušanju `c5fd8e05` potrdil rahel odmev/podvajanje, hreščanje in nezapiranje HVALA. Dodatni popravek izključuje sočasni mikrofonski zvok med prejeto izgovorjavo, ohrani video in ročno utišanje, odloži obnovo za 250 ms ter skrije ikono. Lokalni Chromium preverja dejansko sintetično predvajanje in obnovo; potrebno je novo fizično poslušanje.
- **FAILED_TEST → popravljeno, fizična ponovitev potrebna**: telefonski prepis je vračal HTTP 413. Test je reproduciral razširitev veljavnega sedemsekundnega WAV zaradi Androidovega JSON zapisovanja poševnic. `650eea89` poveča samo surovo HTTP ovojnico na 700500 bajtov; omejitve dekodiranega zvoka, trajanja in drugih poti ostanejo. Render je ob 20.29.38 uspešno uvedel ta popravek. Gradnja in transportna matrika na tem commitu sta uspešni.
- **VERIFIED**: uporabnik je odprl zaščitene nastavitve; tablična diagnostika je potrdila predajo poročila zadnjega klica v e-poštno vrsto. ACK pred domačim govorom je trajal 16 oziroma 21 ms. To ni potrditev dejanske dostave pošte ali odprave odmeva.
- **FAILED_TEST**: uporabnik je pri ponovitvi `cdd47c82` okoli 20.40 potrdil rahlo hreščanje. Sam je končal klic; to ni samodejna odpoved povezave. Izginotje ikone in odsotnost odmeva nista posebej potrjena. Telefonski izvoz potrjuje eno predvajanje 20.40.44,234–20.40.45,505, pri začetku utišan oddaljeni zvok in aktivno zaporo mikrofona; video je napredoval. Predvajanje se je končalo pred ročno prekinitvijo.
- **VERIFIED**: številčne meritve preverjenega prejetega PCM po koncu predvajanja, brez vsebine ali zvoka mikrofona. Napaka dekoderja se loči od uspešnega konca; zabeleži se obnova poti. Backend 142/142, matrika klicev in podpisana gradnja uspešni. Debug je najprej ustavil Maven HTTP 429; ponovitev istega commita je uspela. Fizični HVALA: 24 kHz mono, 1176 ms, vzorčni vrh približno −3 dBFS, nič vzorcev na polni skali, hitrost 1×. Mikrofon in zvok klica obnovljena 253 ms po zaključku.
- **VERIFIED, omejena primerjava**: uporabnik je pri sočasno slišnih napravah poročal o odmevu, nato potrdil, da sta bili v istem prostoru. Pri začasno utišanem tabličnem izhodu je isti telefonski posnetek zvenel enkrat in čisto. Glasnost tablice obnovljena z 0 na prvotnih 15/15. To podpira razlago sočasno slišanih lokalnega in zamaknjenega oddaljenega predvajanja; ne potrjuje celotne matrike odmeva na različnih omrežjih.
- **FAILED_TEST / IN_PROGRESS**: tablični HVALA pri 15/15 uporabnik sliši hreščeče tudi zunaj klica; pri začasnih 12/15 ga je ocenil kot čistega. Prvotnih 15/15 je obnovljenih. Digitalni izhod ima vrh −2,15 dBFS, nič polnoskalnih vzorcev in zanemarljiv odmik; fizična kakovost izhoda ostaja ločena od teh meritev. Pripravljen začasni preizkus istega posnetka z internim faktorjem 0,7; še ni vgrajen v REHAB in ocena čaka. Radio in skupni drsnik ostajata nespremenjena.
- **WAITING_FOR_USER_ACTION**: fizična primerjava hreščanja na telefonu in tablici še ni opravljena. Obe napravi sta ponovno dosegljivi prek ADB. Mobilni scenariji so odloženi po uporabnikovem navodilu »Za zdaj preveri samo Wi-Fi«. Zaklep, fizični izpad omrežja, radio in celotne meritve še niso potrjeni. Paket je po novem navodilu razvojno predan v C + D; odprti testi se nadaljujejo v H in produkcijska objava ni odobrena.
- [Podrobni rezultati, matrika in omejitve](docs/DEVELOPMENT_PACKAGE_B_REVIEW.md).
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
