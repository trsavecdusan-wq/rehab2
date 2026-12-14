# BETA 1 – prednostni varnostni sklop S0

Novo naročilo 13. 12. 2026 spremeni vrstni red, ne izbriše P0–P14. Uporabnik potrjuje EXTRA HIGH za S0; nastavitev modela ni neposredno preverljiva. Veja ostaja `codex/development-package-f-g`. Cilj je stabilen pacientov komunikator; novih velikih modulov ne začenjamo.

## Trenutni dokazi

### 1076 – izbirni rezervni pas, fizični sprejem prikaza

Podpisani CI 49319376517 SUCCESS; 1076 / 11264 je nameščena na SM-X306B.
Zgornji POMOČ / NUJNO je po uporabnikovem navodilu privzeto skrit, s trajno
možnostjo ponovnega vklopa po pacientovem profilu. Dejanski zajemi potrdijo
glavno mrežo, vseh 25 nespremenjenih mest, BOLI ME/OKO/UHO, NE in ponovni
zagon. Po 15 ciljnih regresij uspe na SM-X306B in VOG-L29 v izolirani hrambi.
Stikalo v zaščitenem zaslonu še zahteva fizičen sprejem po skrbniški
inicializaciji. Živa obnova, aktivacija Soče in ostali odprti sprejemi niso
razglašeni za zaključene. Podrobnosti so v fizičnem poročilu; javni OTA je enak.

### Fizična prioriteta 14. 12. – 1074 / priprava 1076

Aktualni sprejem je opisan v [fizičnem poročilu](BETA1_PHYSICAL_PRIORITY_REVIEW.md).
Podpisani 1074 in ciljni emulator 49313474160 sta uspešna. Celovite šifrirane
kopije vseh treh dejanskih naprav so preverjene. Na SM-X306B je 1074 nameščena;
pred/po primerjava overjenih arhivov ohrani vse pacientove datoteke in govorne
nastavitve. Uporabnik potrdi samodejno prebujanje v komunikator ob priklopu USB.
Android na tej tablici poroča `secure=false`; skrbniška inicializacija S0 zato
zahteva uporabnikov enkratni sistemski zaklep in potrditev lastništva. To je
dejanska ovira za spreminjanje zaščitenih nastavitev, ne za uporabo komunikatorja.
Pripravljeni 1076 vsebuje izbirnik pregledanih slik in uporabnikovo zahtevano
možnost skrivanja zgornjega pasu POMOČ / NUJNO. Rezervni pas je po izrecnem
zadnjem navodilu privzeto skrit; shranjena izbira velja po pacientovem UUID.
Poškodovana nastavitev vrne viden pas, obnovitveni dostop ostane. Brez javne OTA objave.

### 1066 – nadaljevanje po preverjenem 1064

Podpisani 1064 (CI 49282345284) in emulator 49282338884 uspeta. Obe fizični napravi SM-X306B/Android 16 in VOG-L29/Android 10 opravita 438 + 27 + 30 + 570 + 110 izoliranih preverjanj; pacientov profil ni testna tarča. Dejanska bralna kopija SM-X306B nato FAILED_TEST `PREFERENCES_UNREVIEWED`. Ne trdimo, da je popolna kopija te naprave že zagotovljena. Bralnik je odstranjen, originalni REHAB ponovno odprt.

1066 pripravi podpisno zaščiten bralni inventar samo imen nastavitev ter centralen atomski slikovni overlay. Oba sta pred sprejemom. Novi grafični dokument leži znotraj že vključene pacientove zasebne mape, paketi v trajni zunanji zbirki; brez aktivacije. Nadaljnji živi postopki kopiranja/obnove in končni fizični sprejem ostajajo PARTIAL/NOT_TESTED po spodnji matriki. To ni dovoljenje za nadgradnjo brez preverjene kopije.

### Kandidat 1064 / 11252 – ohranitev starih ločil strani (IN_PROGRESS)

1062: podpisani CI 49279565060 SUCCESS; SHA-256 `70790a5f6ff7d9d2995304ef2c74f17b1f50d92e622f18c6398738eb89a84e9f`, isti certifikat tudi za začasni bralnik. Emulator 49279958054 FAILED_TEST med pripravo obnovljenih nastavitev. Izolirana regresija na SM-X306B ponovi `Illegal character (U+1f)` s sintetičnim zapisom, ki uporablja ista U+001E/U+001F kot AacContentBootstrap/MainActivity. To ni težava pacientovega profila, ampak razlika med zapisovalnikom SharedPreferences in javnim XML serializerjem.

1064 ohrani ti dve pregledani ločili z numeričnima referencama, ostale znake še vedno preveri Androidov serializer. Pripravljeni XML se ponovno prebere in primerja z izvirnimi tipiziranimi vrednostmi. Regresija vključuje dve strani, cirilico, šumnike in emoji ter ponovno branje XML prek Androida po sintetični objavi. Nativni in emulatorski sprejem popravka še sledi; dejanske kopije/nadgradnje ostajajo zadržane do uspešnega preverjanja.

URI Soča: pregledane vse 32 kontaktne strani / 378 različnih parov na svetli in temni podlagi. Zadržanih 321 posameznih slik zaradi fragmentov, odrezanih motivov, poškodovane beline ali ostankov šahovničastega ozadja. To je pregled predogledov, ne potrditev vseh 756 slik pri polni ločljivosti. Nobena pomenska vezava še ni aktivirana. Vse izvirne datoteke ostanejo nespremenjene in lokalne.

S0 NI zaključen. Živa obnova, uporabniški in samodejni postopki kopiranja ter končni fizični sprejem so odprti. REHAB na vseh treh napravah in javni OTA ostajata nespremenjena.

### Kandidat 1062 / 11250 – točen inventar namestitvenih datotek (IN_PROGRESS)

VERIFIED 1060: podpisani CI 49275995601 SUCCESS; SHA-256 `f27fec4b43044878f60a9be8e403af2b80414afd987e6a296f0511cc238076a2`, isti certifikat. SM-X306B/Android 16 in VOG-L29/Android 10: vsaka 438 S0 + 27 slike + 30 poverilnice + 522 kopija/obnova + 110 prekinjena objava PASS v ločenem UID. Obe opravita tudi 52 preverjanj uvoznika Soče. Dejanski pacientovi profili niso uporabljeni.

Emulator 49277904812 FAILED_TEST: po odstranitvi namernega neznanega sintetičnega imenika se kopija še ustavi pri datotekah `androidx.work.workdb-shm/-wal`, `generatefid.lock` in `profileinstaller_profileWrittenFor_lastUpdateTime.dat`. To potrdi samo inventar sintetičnega emulatorja. [WorkManager](https://android.googlesource.com/platform/frameworks/support/+/615884e3af29db7176f2ef4fb29896738b20846e/work/work-runtime/src/main/java/androidx/work/impl/WorkDatabasePathHelper.java), [Firebase](https://raw.githubusercontent.com/firebase/firebase-android-sdk/master/firebase-installations/src/main/java/com/google/firebase/installations/FirebaseInstallations.java) in [ProfileInstaller](https://android.googlesource.com/platform/frameworks/support/+/a98093d7c731d6d3481309742355934f25f28e10/profileinstaller/profileinstaller/src/main/java/androidx/profileinstaller/ProfileInstaller.java) opredeljujejo te namestitvene datoteke. 1062 izloči samo točna imena/pravilne domene in preveri, da gre za datoteke. Podobna imena, neznani imeniki in poskus skrivanja podatkov pod takim imenom ostanejo zavrnjeni. Viri ostanejo na mestu. Lokalni Kotlin/Java prevod in gradnja izoliranega preizkuševalnika uspeta; novi nativni/emulatorski sprejem še sledi.

URI Soča: dejanski lokalni paket se na SM-X306B uspešno uvozi v ločeno testno aplikacijo: 413 pomenov, 378 A, 378 B, 413 referenc, vse PNG dekodirane in hash preverjen. Nima pacientovih vezav ali aktivacije. Predogled se fizično odpre in ohrani zbirko po nadgradnji lastnega testnega APK; prilagojen je povečani pisavi. Vizualni pregled je delni (144 različnih parov in prej pregledani robni vzorci); 149 posameznih slik je zadržanih, nobena še potrjena za aktivacijo. Pomenski inventar obravnava vseh 413 zapisov: 87 ima predloge obstoječih ID-jev, od tega 17 večpomenskih; 326 potrebuje nadaljnjo umestitev. To ni potrjena preslikava ali dejanski navigacijski katalog.

S0 NI zaključen. Pred dejanskimi kopijami mora uspeti podpisani bralnik. Uporabniški/dnevni postopki in aktivacija žive obnove ostajajo odprti. REHAB na vseh treh napravah in javni OTA ostajata nespremenjena.

### Kandidat 1060 / 11248 – bralna kopija in Soča 0.6 (IN_PROGRESS)

1058: podpisani CI 49272609497 SUCCESS, SHA-256 `a8bd67720d23918ab640179f22b1061dea4a7fce3f3cf580405019a6b664f7e0`, isti certifikat. SM-X306B: 438 S0 + 27 slike + 30 poverilnice + 510 kopija/obnova + 110 prekinjena objava PASS v ločeni testni aplikaciji. VOG-L29: FAILED_TEST pri strogo bralnem izvozu SQLite. Ohranitev poškodovanega vira je zdaj preverjena; nadaljnji izvoz na Androidu 10 zavrne transakcijo IMMEDIATE. `beginTransactionNonExclusive` zahteva zapisovalno transakcijo ([Android API](https://developer.android.com/reference/android/database/sqlite/SQLiteDatabase#beginTransactionNonExclusive())). 1060 ohrani OPEN_READONLY in namesto tega preveri data_version ter prstne odtise baze/WAL/dnevnika pred in po izvozu; sočasna sprememba zavrne celoten stage. Nova nativna regresija med izvozom izvede dejanski commit iz drugega ročaja.

Emulator 1058 / 49272660586 FAILED_TEST na imenu Firebaseove pomožne nastavitvene datoteke. Pregledan je samo inventar sintetičnega emulatorja: FirebaseHeartBeat uporablja dva base64url dela, ločena z znakom plus. Ozko prepoznani napravi lasten zapis se ne prenaša; neznane datoteke, nepravilna imena in pacientovi podatki ostanejo strogo preverjeni. Novi testi preverijo tudi neveljavne sorodne zapise in ohranitev vira.

URI Soča 0.6: obstoječi nespremenljivi uvoznik podpira različico sheme 2, deljene pare A/B, ločene reference, omejitev 256 MiB in preverbo vseh PNG. Stara shema ohrani 128 MiB mejo. Lokalno pripravljen paket ima 1171 datotek / identiteto `921fe84711e5eb270e004324ef9b2ff0cc52c76211f0a37cccaf4918f982a90b`; nobenih pacientovih vezav ali aktivacije. 38 Python + 43 JVM preverjanj zbirke + 17 preverjanj splošnega vsebinskega paketa uspe. Nativni sprejem nove sheme še NOT_TESTED. Javna objava slik ni dovoljena/preverjena; slike ostajajo izključno lokalne.

S0 NI zaključen. Pred dejanskimi kopijami in nadgradnjo ostajata uspeh prednadgradnega bralnika in nativni sprejem na obeh napravah. Vse tri naprave so povezane; REHAB še ni nadgrajen. Javni OTA ostaja nespremenjen.

### Kandidat 1058 / 11246 – ohranitev poškodovane baze (IN_PROGRESS)

1056: podpisana gradnja 49269282418 uspe, SHA-256 `a2b9df57110966bfea7569ffd853f7807ee3924a961928bcfd78b72bc9760a98`, certifikat nespremenjen. Izolirana fizična testa na SM-X306B in VOG-L29 oba FAILED_TEST: Androidov privzeti DatabaseErrorHandler odstrani namerno poškodovano sintetično bazo tudi ob OPEN_READONLY. Pacientova baza ni bila uporabljena. Novi eksplicitni obravnavalnik ohrani datoteko in zavrne odpiranje; velja za bralnik in običajni SQLiteOpenHelper. Regresija preveri nespremenjene bajte v obeh poteh. Sprejem 1058 še sledi.

Emulator 49269292903 FAILED_TEST v prednadgradnem bralniku z IllegalArgumentException. Bralnik zdaj vrne samo fiksno fazo in mesta v kodi, brez vsebine nastavitev, poti ali skrivnosti; vzrok še ni potrjen. Do uspešne preverbe ni kopiranja živih podatkov ali nadgradnje REHAB. To ni zaključen S0.

URI Soča 0.6: vseh 33 delov in skupni predogled so lokalno preverjeni/združeni, 413 zapisov, 378 parov / 756 novih PNG, 35 deljenih slikovnih zapisov. Ena dodatna oznaka duplicate_of je v neskladju z lastnim parom SMETANA in ostaja za pomenski pregled. Nobena slika ni aktivirana ali objavljena. Vizualni pregled je odkril odrezane motive in ostanke sosednjih slik; pred aktivacijo je obvezna karantena napačnih slik. S0 ostaja prednosten.

### Kandidat 1056 / 11244 – strogo bralna baza in izvor seje (IN_PROGRESS)

VERIFIED 1054: podpisani CI 49266826675 SUCCESS; SHA-256 `57d602f65999c56ee7c82fb47247448b503c539dc54b00d0a0fdb675273c4dec`, certifikat nespremenjen. SM-X306B in VOG-L29: vsaka 438 S0 + 27 slike + 23 poverilnice + 482 celovita kopija/obnova + 110 objava po prekinitvi PASS. Celovit sintetični arhiv je ponovno overjeno razširjen, preverjena je rekonstrukcija nastavitev/baze ter ohranitev izvornih govornih nastavitev. Dejanski pacientovi profili niso uporabljeni. Emulator 49266826897 FAILED_TEST pred bralnikom: test je kopiral sintetično govorno konfiguracijo v neobstoječ imenik. Test ustvari in pravilno označi samo svoje emulatorjeve mape.

1056: izvoz baze za varnostno kopijo odpre obstoječi SQLite izrecno OPEN_READONLY, preveri različico, celovitost in celotni seznam tabel. Ne kliče ustvarjanja/migracije SQLiteOpenHelper. Prazna, poškodovana, prihodnja ali razširjena neobravnavana baza se zavrne; pripravljeni nativni testi primerjajo izvirne bajte. Nastavitveni API veže sejni žeton zajema na izvorni HTTPS naslov; menjava strežnika ne sme preusmeriti starega žetona ali vsebine. Celotna identiteta seje je en nespremenljiv objekt. Novi testi zavrnitve ne izvedejo omrežne zahteve. Lokalni Kotlin/Java prevod uspe; nativni sprejem 1056 še sledi.

S0 ostaja IN_PROGRESS. Pred dejanskim kopiranjem in namestitvijo ostajata obvezna preverjen bralnik in zadnji nativni sprejem. Uporabnik je dovolil nadgradnjo vseh treh naprav; vrstni red ostaja druga tablica, nato telefon in prva tablica, z ohranjenimi podatki. Javnega OTA ne spreminjamo.

### Kandidat 1054 / 11242 – preverjena kopija pred nadgradnjo (IN_PROGRESS)

VERIFIED 1052: podpisani CI [49263791594](https://github.com/trsavecdusan-wq/rehab2/actions/runs/49263791594) SUCCESS; APK SHA-256 `b092401f099e7d2f41969af245c8d76a2e5c9fde7ed01cab8394878be112a977`, isti certifikat. SM-X306B in VOG-L29: vsaka 431 S0 + 27 slike + 23 poverilnice + 353 kopija/obnova + 110 objava po prekinitvi PASS. Celoten sintetični profil je objavljen v nove aktivne testne mape, nato so ponovno prebrani identiteta, fotografija, Androidove nastavitve in vseh devet vrst zapisov. Osem nativnih napak pred/po premiku preživi nadaljevanje; originali ostanejo ohranjeni. To ni zamenjava dejanskega profila. Vse izvirne pacientove aplikacije ostajajo nespremenjene.

1054 odpravlja opaženo stransko spremembo pri kopiranju: branje govorne konfiguracije za kopijo je prej sprožilo migracijo/brisanje stare datoteke. Nova strogo bralna pot je namenjena tudi kopiji pred nadgradnjo starega APK; ne ustvarja ključa in ne spreminja vira. Enoten vrstni red zaklepanja prepreči inverzijo centralnega datotečnega zaklepa in shrambe poverilnic. `PatientBackups` pripravi celovito kopijo, overjeno obnovi arhiv v novo zasebno mapo, primerja celotno drevo in preveri rekonstrukcijo tipiziranih nastavitev/baze. Izvirni in bralni versionCode sta ločena. Lokalni Kotlin/Java prevod uspe; nativna preverjanja 1054 še sledijo.

Za stari APK brez celovitega izvoza je pripravljen začasen razvojni bralnik varnostne kopije. Android zahteva isti podpis kot cilj; nima izvoženega komponentnega vstopa, PIN-obvoda, obnove ali omrežnih zahtev. Ne zažene starih pacientovih modulov. Uporablja samo podpisano vgrajeno bralno kodo; na računalnik prenese samo šifrirani arhiv. Obstoječe podpisovanje APK ostane; bralnik je ločen kratkotrajen CI artefakt, nikoli OTA/release. Pred uporabo na dejanskih podatkih sta obvezna nativni sintetični sprejem na obeh napravah in emulatorjev preizkus bralnika. Razvojni ukaz hrani ključ kot DPAPI zaščiteno datoteko z omejenim Windows ACL, ne v repozitoriju ali izpisu. Naprav še ne nadgrajujemo.

S0 ostaja IN_PROGRESS: uporabniški/dnevni/predspremembni postopki kopiranja, varovana aktivacija žive obnove, celovit pregled drugih zapisovalnikov in končni fizični sprejem niso zaključeni. Grafiki A/B in manjkajoči zunanji reviziji niso blokada; javni OTA ostane nespremenjen.

### Kandidat 1052 / 11240 – obnovitev po prekinitvi (IN_PROGRESS)

VERIFIED 1050: celotni CI [49202108805](https://github.com/trsavecdusan-wq/rehab2/actions/runs/49202108805) SUCCESS. APK SHA-256 `51b2ef6b3cd096fc9070df350ffffa5b2679b5574c4205fe0ef7fc8da25115b3`, isti podpisni certifikat. SM-X306B in VOG-L29 uspešno izvedeta vsaka 431 S0 + 27 slikovnih + 23 poverilniških + 247 obnovitvenih preverjanj. Tokrat sta tako komunikacijsko drevo kot sintetični arhiv preverjena na dejanskem aplikacijskem zunanjem pomnilniku. Android sam ponovno prebere pripravljeni XML z vsemi tipi nastavitev. Preverjeni so šifrirana migracija endpointa/žetona, prejšnja generacija in zavrnitev poškodovanega zapisa; omrežne zahteve niso izvedene. Dejanski pacientovi profili/aplikacije niso nadgrajeni.

1052 pripravi dnevnik objave obnovljenih map in datotek: omejeni prstni odtisi, celotna priprava pred premiki, ponovna preverba ciljev proti predogledu, ohranjene prejšnje mape, nadaljevanje po prekinitvi in zavrnitev konfliktov brez prepisovanja. Dnevnik vsebuje samo logične ključe; poti določa koda klicatelja. 269 JVM preverjanj uspe, vključno z 12 napakami pred/po premiku in štirimi prisilno končanimi podprocesi. Dodan je nativni preizkus osmih prekinitev med zasebnim/zunanjim pomnilnikom, še NOT_TESTED. Knjižnica še nima klicatelja za živi profil; takšno aktiviranje zahteva ustavitev vseh zapisovalnikov in obnovitev pred odpiranjem shramb. To NI končan uporabniški postopek obnove ali uspeh S0.

Pregledani inventarni odklon: en pretočni zapis kopije v novo začasno mapo; ne spreminja starega vira. Zadnje uporabniško navodilo potrjuje namestitev na vse tri naprave po izpolnitvi varnostnih pogojev. Pred namestitvijo ostajata obvezna preverjena celovita kopija in sprejem druge tablice; javni OTA ostane nespremenjen.

### Kandidat 1050 / 11238 – varovano branje ZIP in povezava poverilnic (IN_PROGRESS)

VERIFIED 1048: CI 49200480866 SUCCESS; APK SHA-256 `e7c27c4021b738c0b04b8145efd95b0ca742b44f71f26f4606ad25cbb77a9aaa`, isti certifikat. Podpisana koda v izoliranem UID uspe na SM-X306B (431 S0 + 27 slike + 240 arhiv/obnova) in VOG-L29 (431 + 27 + 238; brez dveh korakov izvoza). Obe napravi uspešno izvedeta 22 OTA preverjanj; brez zagona namestitvenega programa, HTTP je simuliran. Prenesen je isti šifrirani sintetični arhiv Samsung → Huawei (SHA-256 `57f7956f6bf87cadf80d25afccd247331437174b22c4e0fa55ca264f60355713`), kjer uspe 95 preverjanj pripravljene obnove, identitete, PNG, nastavitev in devetih vrst zapisov. To NI zamenjava živega profila ali dokaz slišnega govora. Bralni pregled slikovnih poti obeh tablic: 492 oziroma 500 kataloških zapisov; vse neprazne poti so relativne, zunanjih absolutnih poti v teh katalogih ni. Osebnih podatkov nismo prepisali.

1050 zapira dokazano obvozno pot omejitve ZIP: preskočene, že obstoječe in nepodprte datoteke ter imeniki so zdaj vključeni v omejitve. Veljajo meje stisnjenih/razširjenih bajtov, števila, poti in podvojenih imen; napaka ostane trajna tudi, če jo predogled ujame. 26 namiznih regresijskih preizkusov uspe. To še NI celovit transakcijski uvoz paketa; starejša objava več datotek ostaja predmet S0.7.

LiveBackend premakne celotno konfiguracijo (naslov in že šifriran žeton) v skupno overjeno šifrirano shrambo s prejšnjo generacijo. Obstoječi notranji ključ ostane. Posamezna zahteva uporabi naslov in žeton iz istega prebranega zapisa, zato sočasna sprememba nastavitev ne more zamenjati samo naslova. Pripravljeni so izolirani nativni testi migracije/poškodbe, brez HTTP ali branja dejanskih ključev. Iz inventarja je odstranjen samo pregledani stari neposredni AtomicFile zapis. Mapa files/backups je po pregledu BackupSettingsActivity izločena kot namenski predpomnilnik namestitvenih APK. Pacientove varnostne kopije so v ločeni private/backup-v1.

Prevod in 53 lokalizacijskih preverjanj uspejo; novi nativni testi še čakajo podpisani kandidat. Javni OTA in nameščene aplikacije REHAB ostajajo nespremenjeni. S0 ni zaključen in A/B nista blokada.

### Kandidat 1048 / 11236 – priprava obnove in meje slik (IN_PROGRESS)

VERIFIED 1046: podpisana CI 49197699767, APK SHA-256 `de4ea0010a572bf70569106d1624157612aa4d199d921073b6caee90962a9b0d`; certifikat nespremenjen. Na SM-X306B/Android 16 in VOG-L29/Android 10 uspe 431 izoliranih S0 ter 140 preverjanj inventarja/arhiva/nastavitev/baze. Preizkusi uporabljajo podpisano kodo v lastnem UID in sintetične podatke, brez nadgradnje REHAB ali dostopa do živega profila. Emulator 49199092793 potrdi lastniško potrditev Androida, vzpostavitev PIN-a, preklic in ponovni dostop admin/advanced po zagonu; nato test obnovitvene pomoči napačno obravnava manjkajočo privzeto jezikovno datoteko kot napako ukaza. Celoten UI zato FAILED_TEST, lastniški koraki imajo ločene dokaze. Test obstoja datoteke je popravljen.

1048 pripravi obnovljene domene v NOVO zasebno mapo: tipizirane nastavitve ponovno prebere in primerja, klinično bazo ponovno šifrira s ciljnim ključem; zavrne tuje poverilnice in nevarne nastavitve govorne storitve. Staging ne zamenja živega profila. Izolirani preizkus pripravi pravi PNG, identiteto, povezave, kontakte, nastavitve in vse vrste zapisov, z možnostjo prenosa istega šifriranega sintetičnega arhiva na drugo napravo. Glasovne datoteke v tej kopiji so sintetični bajti; to NI dokaz predvajanja.

Slikovni resolver omeji stare absolutne poti na aplikacijsko mapo ikon in ohrani varne relativne oblike; osebna shramba ostane ločena. Validator ne preskoči slik SYSTEM in zavrne manjkajočo, pokvarjeno ali preveliko sliko. Dve diagnostični vrstici govora ne zapisujeta več besedila ali slikovnih poti. Popravek preverjanja podpisov obravnava dokazano prazni SigningInfo na Huawei Android 10 z obstoječim podpisnim podatkom; prazni/napačni podpisi ostanejo zavrnjeni. Namenjena nativna preverjanja še sledijo.

Ročno pregledan inventar: en nov zapis typed XML izključno v nov stage in ena uporaba šifrirane baze v stage. Nobene samodejne potrditve drugih inventarnih odklonov. S0 še NI zaključen: živa aktivacija obnove, preslikava starih absolutnih poti, samodejne kopije in zaključni fizični sprejem so odprti. Javni OTA in nameščene pacientove aplikacije ostajajo nespremenjeni.

### 1046: nativni test je odkril in omejil regresijo zapisovalnika

1044 ima uspešen celotni podpisani CI 49195506017, vendar emulator 49195522973 zavrne prvi zapis. Ista koda je preverjena na SM-X306B v izoliranem testnem UID brez nadgradnje REHAB: vzrok je `NoSuchFieldException: O_DIRECTORY`. Namizni adapter je uporabljal neobstoječ javni API in zato ni zaznal regresije. 1046 odstrani ta člen; imenik odpre prek javnega O_RDONLY, preveri fstat/S_ISDIR in izvede fsync. To je popravek dejansko opažene napake, ne trditev o uspešnem fizičnem sprejemu. Nativna ponovitev je obvezna.

Štirje dodatni mali dokumenti uporabljajo centralni preverjeni zapis, obdržijo neznana polja in prejšnjo različico. 40 JVM preizkusov adapterja uspe; sprememba inventarja je omejena na pregledane štiri odstranjene neposredne zapisovalnike. 53 lokalizacijskih preverjanj uspe. Celovita kopija/obnova, fizični PIN in zaključni S0 ostajajo odprti; grafiki A/B nista blokada.

### Kandidat 1042 / 11230 – obnovitvena pomoč in poverilnice (IN_PROGRESS)

1040: podpisano opravilo je uspelo; celotni CI 49190934419 je FAILED_TEST zaradi starega besedilnega pričakovanja `atomic.finishWrite(out)` v lokalizacijskem testu prevodov, ki zdaj uporabljajo skupni `document.commit`. Test je usklajen s pregledanim centralnim zapisovalnikom; 53 lokalizacijskih preverjanj lokalno uspe. Izolirani nativni sprejem 1040 zaradi zahteve po uspešnem celotnem CI ni izveden.

1042 doda stalno POMOČ na obnovitvenem zaslonu in v izbiri klicnih kontaktov. Obnovitvena pot uporablja isto šestmestno površino/vgrajene simbole in centralne SL/UK napise, ne odpira pacientove identitete ali kataloga. Izrecna izbira sproži samo lokalni TTS; če glasu ni, to jasno pokaže. To še ni akustična potrditev offline SL/UK. Dodan je emulatorjev test poškodovane sintetične identitete brez prepisovanja izvirnika.

Lastniška ponastavitev PIN-a zdaj lahko ohrani in zamenja tudi prazen/manjkajoč poškodovan zapis po uspešni Androidovi potrditvi lastnika. Ni univerzalnega obvoda. Prejšnje šifrirane datoteke ostanejo ločeno ohranjene, nova je preverjena pred objavo. Preverjanje normalnega PIN-a takšnih poškodb še vedno ne sprejme. Dodani so izolirani Androidovi preizkusi.

Govorna in slikovna storitev uporabljata isti šifrirani nastavitveni zapisovalnik. Govorni format/alias sta ohranjena; stara slikovna konfiguracija se odstrani šele po overjeni migraciji. Klicni predhodni zahtevek migrira v overjeno ovojnico z vezanim identifikatorjem povabila; ponovljena zahteva ohrani isto skrivnost, izgubljen ključ ali poškodba ne ustvarita druge. Zaključek je trajni šifrirani zapis, ne brisanje. Mrežna pot, dejanski ključi in strežniška konfiguracija niso spremenjeni. Končni Androidov sprejem teh sprememb še sledi.

ADB bralno: vse tri naprave dosegljive; 21,39 h monitorja, 2560 vzorcev, 34 izgub/34 obnovitev in ena vrzel. To ni 24 ur neprekinjene stabilnosti. Naprave/javni OTA ostajajo nespremenjeni. S0 še NI zaključen; celovita kopija in fizični sprejem ostajata prednostna.

### Kandidat 1040 / 11228 – skupni zapis in prenos baze (IN_PROGRESS)

1038: podpisani APK je zgrajen (opravilo build-main-release-artifact v 49188897745), celoten CI pa je FAILED_TEST zaradi nepopolnega namiznega nadomestka android.system.OsConstants v testu AI-predlogov. Dodan je testni adapter imenikov; dejanski Androidov fsync ni nadomeščen v APK. Ciljnih 21 regresijskih preverjanj AI-predlogov po popravku uspe. Emulator 1038 ni sprejemno potrdil kandidata, ker čaka uspešen celotni CI.

1040 uvaja trajni dnevnik za skupni zapis starega kataloga in DOM. Pred zapisom preveri obe izvorni generaciji, po prekinitvi dokonča samo pričakovane spremembe; konflikt/poškodba ne prepišeta osebnih podatkov. Bralni vhodi opravijo obnovitev pred uporabo. 29 JVM preverjanj vključuje prisilno končanje lastnega podprocesa po prvem dokumentu, napake objave/dnevnika, zastarele urejevalce in konflikt. To ni fizičen izklop napajanja. Dodan je test dejanskega Androidovega adapterja; še ni izveden.

RehabDatabase izvozi vse tri tabele in vseh devet vrst zapisov v omejen prenosljiv tok. Ciljna prazna začasna baza ohrani UUID, številke pacientov, revizije, migracije in izvirno besedilo ter podatke ponovno šifrira s ciljnim ključem. Uvoz v neprazno bazo je zavrnjen; ne zamenja živega profila. Izvoz bralno ne ustvarja novega ključa ob izgubi starega. Androidovi negativni testi in preizkus drugega ključa so pripravljeni, ne še opravljeni. To še NI celovita varnostna kopija vseh pacientovih datotek in nastavitev.

Pregledani inventarni odkloni: tri stare neposredne zapisovalnike nadomesti centralni zapis; novi večdatotečni dnevnik zapisuje prek istega preverjenega zapisovalnika. Podpis/OTA ostaneta, javna izdaja in naprave niso spremenjene. S0 ostaja PARTIAL, S0.8 NOT_TESTED. Naslednji koraki ostajajo celovit inventar/obnova, dostop POMOČ ob poškodovanem profilu in preverjena lastniška obnovitev dostopa.

### Kandidat 1036 / 11224 – centralni dostop in pretočno šifriranje (IN_PROGRESS)

1034: podpisana CI 49184175829 uspe. Emulator 49184176768 potrdi vseh šest nujnih izbir SL pri 1,0 in po eno tehnično zahtevo, nato obstane pred ogledalom na Androidovem vprašanju za kamero. To ni dokazana napaka ogledala; test sedaj izrecno potrdi dovoljenje samo v začasnem emulatorju. Celotna matrika SL/UK in 2,0 še čaka ponovitev.

1036 nadomesti štiri neodvisne preverbe PIN-a in odstrani tovarniške/programerske obvode. Centralni PIN je soljen PBKDF2-verifikator, dodatno šifriran z Android Keystore v zasebni mapi brez sistemske kopije. Poskus se trajno rezervira pred preverjanjem; časovna omejitev preživi nov objekt/proces. Vzpostavitev ali ponastavitev zahteva Androidovo potrditev lastnika in dvakratni vnos novega PIN-a. Stare besedilne vrednosti se odstranijo šele po preverjenem zapisu novega. Pacientov komunikator ostane dostopen ob preklicu. Pred fizično nadgradnjo je treba preveriti izvedljivost lastniškega postopka; brez varnega Androidovega zaklepa zaščitene nastavitve niso na voljo. Ni več univerzalnega PIN-a. 23 JVM preverjanj in lokalni prevod uspeta; dejanski Androidov postopek in fizična migracija še nista potrjena.

`ProtectedEnvelope` ohrani stari format v1 in doda v2 za pretočne arhive: omejeni posamično overjeni bloki, vezani na glavo in zaporedje, ter obvezen zaključek z dolžino in SHA-256. Napačno geslo, okrnitev, preurejanje, izpustitev, podvojitev, presaditev bloka in dodani podatki so zavrnjeni. Obnova piše le v novo zasebno začasno datoteko; ob napaki jo odstrani, obstoječega cilja ne prepiše. 91 JVM preverjanj uspe, tudi 40 MiB pod omejitvijo 64 MiB pomnilnika. To je šifrirni temelj, **ne celovit pacientov inventar ali končan postopek obnove**. Androidovi testi so dodani, še ne izvedeni.

Pregledani odkloni inventarja: odstranjene stare nastavitvene PIN-preverbe/zapisi, ena nova zasebna centralna shramba ter sinhroniziran tok nove obnovitvene začasne datoteke. Ostali vnosi inventarja niso avtomatsko potrjeni. 53 testov lokalizacije uspe. Naprave in javni OTA niso spremenjeni. S0 ostaja PARTIAL, S0.8 NOT_TESTED; A/B nista blokada.

Posodobitev 14. 12. 2026: uporabnik grafiko URI_SOCA_05 ohranja kot referenco/rezervni vir; ChatGPT pripravlja A in B po 413 slik. [Pravila slogov](P5_GRAPHIC_STYLES.md) so del BETA-01, ne razlog za čakanje S0. Codex ne ustvarja slik; prejem/uvoz ni aktivacija.

### Kandidat 1030 / 11218 – nadaljevanje S0.2

`AiJsonStore` je prej ob najdenem `.bak` brisal trenutno datoteko brez preverbe obeh generacij ter po uspešnem zapisu odstranjeval prejšnjo. Sedaj uporablja `RecoverableFileStore` za bounded read, preverjen JSON/UTF-8, sinhroniziran atomski zapis, prejšnjo generacijo in primerjavo prebranega stanja. Urejanje brez branja in zastarelo urejanje se zavrneta. Manjkajoča datoteka z novo obnovitveno kopijo ne postane prazen katalog. Neveljavni stari `.bak` in dve različni veljavni stari generaciji ostanejo nedotaknjeni in zahtevajo obnovitveni pregled; avtomatika ne ugiba, kaj zavreči. Če je stara `.bak` edina veljavna generacija, se preverjeno prenese in ostane v `.legacy-preserved`; test potrdi nadaljevanje po prekinitvi med prenosom in ohranitvijo kopije.

VERIFIED: 38 JVM preverjanj dejanskega prevedenega Kotlin razreda, 21 obstoječih večjezičnih AI-predlogov (vključno z izolacijo drugega pacienta in ohranitvijo izvirnikov), 53 lokalizacijskih testov ter 38 preverjanj skupne politike grafičnih slogov. Desktop testi uporabijo atomsko zamenjavo Java NIO namesto Androidovega `Os.rename`; to ni fizičen Androidov dokaz. Spremenjeni zapisovalnik nima novih tokov zunaj centralnega zapisovalnika; obstoječi inventar uspe brez spremembe osnovnice.

VERIFIED emulator: [49178767216](https://github.com/trsavecdusan-wq/rehab2/actions/runs/49178767216), 248 nativnih S0 preverjanj z dejanskim `Os.rename` in Androidovim JSON parserjem ter 20 OTA preverjanj. Nadgradnja 1028 → 1030 ohrani sintetični UUID, zasebno datoteko in izbiro kontaktov. Podpisana gradnja [49178663741](https://github.com/trsavecdusan-wq/rehab2/actions/runs/49178663741), izvor `7bec2641`, isti certifikat `b253edef6ab6de917e70961c65d4d8b3cbc4727cbab109c6e9319e521583c51b`. SHA-256 APK `de2271a3a9d76cbd6d8d4cc222cecb8c4087aeebcd2364b5220b5ec59b4cbbb0`. To ni fizičen preizkus 1030; naprave niso nadgrajene. Lokalna ponovitev po Gradlovi časovni omejitvi poročila uspe. Javne izdaje ni.

Preostale obveznosti S0 ostajajo: stalna POMOČ, celovita šifrirana kopija/obnova na dveh napravah, centralni PIN in drugi kritični zapisovalniki, fizičen rollback z novejšimi podatki. Ta korak ne spreminja pacientovih naprav, slik ali javnega OTA.

| Sklop | Stanje | Preverjeno in preostali pogoj |
|---|---|---|
| S0.1 POMOČ / NUJNO | PARTIAL | Kandidat 1032 dodaja ločeno slikovno tipko na DOM, šest fiksnih izbir takoj po dotiku, lokalno govorno pot brez omrežnega čakanja in skupni dostop v pacientovih modulih/galeriji. Gradnja kode uspe. Emulator 1036 potrdi SL/UK pri 1,0/2,0, šest izbir in dostop ob ogledalu. Akustični offline in fizični sprejem še nista potrjena. Govor ne pomeni poslanega obvestila. |
| S0.2 atomsko komunikacijsko drevo | PARTIAL | Centralni validirani zapis s fsync, atomsko zamenjavo, prejšnjo generacijo in CAS: urejevalnik, bootstrap, AI, osebne vezave, prevodi. Dodana skupna transakcija katalog/DOM z 29 JVM preverjanji, tudi prekinitev podprocesa in nadaljevanje. Androidov fsync in večdatotečni sprejem sta preverjena na obeh napravah v izoliranem UID; preostali zapisovalniki še niso vsi pregledani. |
| S0.3 celovita šifrirana kopija/obnova | PARTIAL | Preverjene dejanske šifrirane kopije SM-X306B, SM-T575 in VOG-L29, s pripravo obnove in ponovnim preverjanjem prenosa. Primerjava kopij SM-X306B pred/po nadgradnji ohrani vse pacientove datoteke. Sintetična mednapravna priprava in prekinitve objave so preverjene. Aktivacija žive obnove ter uporabniški/dnevni postopki ostajajo nedokončani; uspeh kopije ni uspeh celotne obnove. |
| S0.4 stalni položaji vseh ravni | PARTIAL | Odstranjeno razvrščanje po uporabi; 100 ponovitev z menjavo statistike v dejanskem razredu APK uspe na SM-X306B in emulatorju. Glavnih 25 mest ohranjenih. Celoten pregled vseh drugih razvrščevalnikov/globljih ravni in 100 fizičnih izbir še ni zaključen. |
| S0.5 PIN-i in poverilnice | PARTIAL | Keystore, izključene sistemske kopije, centralni soljeni PIN brez univerzalnega obvoda, trajno omejevanje poskusov in Androidova lastniška pot. Enoten šifriran zapis govornih/slikovnih poverilnic ter varen pending zahtevek seznanjanja; prejšnje generacije ostanejo. Emulator 1042 doseže lastniški obrazec, končni sprejem ustavi test koordinat po tipkovnici. Emulator 1046 potrdi lastniško vzpostavitev in ponovni dostop; fizična migracija in zagotovilo dostopa lastnika še nista potrjena. |
| S0.6 varen OTA / rollback | PARTIAL | Odobren umik 938 izveden; 20 dejanskih Androidovih preverjanj podpisa/hash/metapodatkov/paritete/HTTPS/pokvarjenega prenosa uspe. Negativni prenosi ohranijo prejšnji APK. HTTP transport je simuliran. Fizičen rollback z novejšimi podatki in pokritost vseh vstopov v installer še NOT_TESTED. Javni OTA ostaja nespremenjen. |
| S0.7 preostala kritična tveganja | PARTIAL | Uvoz Soče ima meje, hash, validacijo slik, staging in zaščito poti. Potrebni še pregled vseh drugih ZIP, slikovnih, klicnih/poverilniških in DB migracijskih poti ter potrditev seznanjanja in HTTPS. Ni blokade zaradi grafik A/B ali zunanjih revizij. |
| S0.8 zaključni varnostni sprejem | PARTIAL | Kopije vseh treh naprav so preverjene; ohranjeni rList in XML nista izpuščena. SM-X306B je nadgrajena na 1076; sprejem 1074 ohrani podatke in potrdi prebujanje, 1076 potrdi izbirni pas, glavno mrežo in telesne podikone. Živa obnova, celoten sprejem in skrbniška inicializacija brez stare tovarniške kode še niso zaključeni. Telefon in prva tablica še nista nadgrajena. Prehoda na HIGH ne zahtevamo. |

**58 zgodovinskih poti: COMPLETED v dokumentiranem obsegu** – 58 pomenov dosegljivih, dejanski profil potrebuje 18 obnovljenih povezav, sintetični 11; preverjeni zaščita osebnih sprememb, kopija, povrnitev in ponovni zagon. Dokazi v [P1_UNRESTORED_LEGACY_ROUTES.md](P1_UNRESTORED_LEGACY_ROUTES.md). To ni trditev o potrjenih vseh Sočinih preslikavah ali celoviti kopiji.

Pri prvem pregledu je bil `origin/trial-content:aac/ai/AiJsonStore.kt` enak tedanji različici (pred popravkom 1030). Njegov omejeni zapis z začasno kopijo je uporaben precedens, vendar po uspehu odstrani prejšnjo generacijo in nima primerjave zastarelega branja. Zato ga ni mogoče razglasiti za že dokončan skupni zapisovalnik vseh pacientovih dokumentov. Vej ne združujemo na slepo.

## Testi kandidata 1026 / 11214

- VERIFIED: 30 JVM preverjanj `RecoverableFileStoreTest`: začetni zapis, prejšnja generacija, neveljavna vsebina, konflikt osmih sočasnih urednikov, simulirani ENOSPC in kratek zapis, napaka promocije, dejansko prisilno končanje lastnega podprocesa JVM med zapisom, nespremenjeni poškodovani podatki in zavrnitev tovarniške inicializacije ob manjkajoči datoteki s kopijo.
- To ni fizičen izklop napajanja ali dejansko polnjenje pacientove naprave. Sinhronizacija imenika in popolna transakcija več dokumentov še nista potrjeni.
- VERIFIED: lokalni debug Kotlin/Java prevod iste kode. Lokalni release korak je ustavilo pomanjkanje podpisnih okolijskih nastavitev; podpisovanje ni spremenjeno in ostane naloga CI.
- IN_PROGRESS: izolirani Androidov test pravih razredov APK za zapis, zaščito fotografskih poti/položajev/jezikov, poškodovane dokumente in 100 ponovitev nespremenjenega reda. Pripomoček uporablja lastni UID in sintetične mape, ne dejanskega profila.
- Še ni podpisana BETA 1 in S0 ni zaključen.

CI 49173816692 je zaznal spremembo inventarja zapisovalnikov. Ročno pregledani odkloni: štirje neposredni zapisi urejevalnika so nadomeščeni z varovanim zapisom; bootstrap nadomesti zapisa kataloga in DOM; novi `RecoverableFileStore` vsebuje en sam sinhroniziran tok v začasno datoteko. Posodobljen je le inventar teh treh datotek, ne trditev o popolnosti zaščite. 177 strežniških, 53 lokalizacijskih in pet testov inventarja je v tem CI uspelo. Nativni negativni kontrolni test na 1024 odkrije manjkajočo prejšnjo generacijo; pacientovih podatkov ne uporablja.

Nadaljnji bralni pregled OTA je potrdil še odprte vrzeli: prenosnik ne zavrača izrecno HTTP preusmeritev, arhivski pregled uporablja zastavice 0 brez primerjave certifikata, vstop v namestitev preveri le obstoj/velikost, kopiranje starega APK pred preimenovanjem izbriše ciljno datoteko. To so naloge S0.6, ne dokaz varnosti že nameščenih izdaj. Javna 852 ima objavljen SHA-256 asset digest, zato je mogoče preverjanje vezati na obstoječe metapodatke brez menjave podpisovanja ali verzijske sheme.

## Nadaljnji kandidat 1028 / 11216 – preverjanje APK

1026 ima uspešno podpisano CI 49174204619. 1028 dodatno pripravi preverjanje paketa, trenutnega podpisnika, metapodatkov VERSION_NAME/VERSION_CODE, paritete in GitHubovega SHA-256 digest pred promocijo prenosa. Vsak skok prenosa zahteva HTTPS; prijavni podatki v URL so zavrnjeni, podpisanih URL ne beleži. Prejšnji preneseni APK ostane do preverjene atomske zamenjave. Kopija za povrnitev uporablja sinhroniziran tok in preverjeno zamenjavo brez predhodnega brisanja starega cilja. Namestitveni vhod preverjanje ponovi izven glavne niti, tudi po dovoljenju Androida za namestitev.

Manjkajoči digest ali metapodatki pomenijo zavrnjen prenos, ne tihega preskoka preverjanja. Javni OTA ni dodatno spreminjan. Podpisni ključ, pravilo sodih rednih/lihih obnovitvenih izdaj in prepoved namestitve nižjega versionCode ostanejo. To še ni fizičen rollback z novejšimi pacientovimi podatki.

Lokalni Kotlin/Java prevod in 53 lokalizacijskih testov uspejo. Novi izolirani Androidov preverjevalnik je pripravljen za pozitivni podpis/hash, napačne metapodatke/pariteto/paket, umaknjeno predizdajo, HTTP preusmeritev in ohranitev starega prenosa ob pokvarjenem APK. Izvajanje na podpisanem kandidatu še čaka. Inventar dodatnega `FileOutputStream` je pregledan: gre za sinhronizirano začasno kopijo starega APK; ne nove pacientove podatke.

## Predhodni kandidat 1024 in odložena Soča

Podpisana 1024 / 11212, CI [49170050269](https://github.com/trsavecdusan-wq/rehab2/actions/runs/49170050269), je nameščena samo na SM-X306B. APK SHA-256 `17f17e41cff69cef2fa5208232d6c09ee422a640af6ddcec3d4bd21eafb0805c`; certifikat `b253edef6ab6de917e70961c65d4d8b3cbc4727cbab109c6e9319e521583c51b`. Prvi poskus je ustavil Maven HTTP 429; ponovljeno neuspešno opravilo uspe.

36 izoliranih Androidovih preverjanj uvoznika uspe na SM-X306B; emulator [49171428407](https://github.com/trsavecdusan-wq/rehab2/actions/runs/49171428407) je SUCCESS. 1051 zunanjih datotek je enakih in DOM ima iste ID-je, napise ter meje. Zasebna baza ni v celoti neodvisno primerjana.

Uporabnik je nato zahteval **čakanje na URI_SOCA 0.4 TRANSPARENT**. Sedanjih 413 slik se ne uvaža ali aktivira; ozadij ne odstranjujemo. 47 prej pripravljenih pregledanih ciljnih kopij in izvirniki ostanejo ločeno ohranjeni. Stare kontrolne vsote ne pomenijo sprejema nove grafike. Ob prihodu 0.4 preveriti istovetnost ID-jev/imen/reference, nove kontrolne vsote, dejansko alfa-prosojnost in ustreznost motiva. Pomenski ter besedilni pregled se nadaljuje neodvisno.

## Naslednji vrstni red in sprejem

1. S0 zaključiti pri EXTRA HIGH; podpisana soda testna različica najprej na drugi tablici. Nato zahtevati HIGH.
2. BETA-01: 58 poti je že razrešenih v dokumentiranem obsegu; ne ponavljati. Dokončati vse uporabne Sočine pomene in preverjeno aktivacijo po celoviti kopiji.
3. BETA-02: nadgraditi obstoječi urejevalnik; celotne poti, stabilni ID-ji, slike, SL/UK napis/govor, zaščita; PDF/CSV in pregled sprememb, posamezna/skupinska razveljavitev, vsebinski popravki brez APK.
4. BETA-03: uporabni obseg že pregledane P3 ohraniti; P6 30 SL + 30 UK vzorcev, dejanska akustična meritev in P95 cilj pod 300 ms, lokalni govor pri Wi-Fi brez interneta, preklic starih zahtev. Cilj ni dosežen rezultat.
5. BETA-04: po varnostnih pogojih združljiv telefon z ohranjeno vlogo/seznanitvijo; preveriti klice in jezike. Prva tablica šele po celoviti preverjeni kopiji, načrtu povrnitve in dodatni uporabnikovi potrditvi namestitve. Trenutno prvi tablici in telefonu APK nista spremenjena.
6. BETA-05: vseh 12 uporabnikovih sprejemnih pogojev (zagon, pomoč, kopija/obnova, zapis, položaji, fotografije, Soča, lokalni govor, klici, UI, urejanje, nadgradnja/povrnitev) mora imeti dokaz ali izrecno preostalo omejitev. BETA 1 ni produkcijska izdaja.
7. BETA-06: združiti uporabnikov pregled, BETA 2, nato preostanek P0–P14. Javnega OTA ne spreminjati brez novega dovoljenja.

## Fizični rezultat 1026

Samo SM-X306B je nadgrajena na 1026 / 11214 iz podpisane gradnje 49174204619. Certifikat je isti; SHA-256 APK `f2c83a72d93ef9468532da415898486c05c978d6eee7293ae4769ebedbc42515`. Izolirani test dejanskih razredov APK uspe z 229 preverjanji, vključno s 100 spremembami statistike uporabe in nespremenjenim vrstnim redom. To niso fizični pacientovi dotiki. Prvi test se je ustavil pri napačnem sintetičnem ID-ju `milk`; z dejanskim `milk_drinks` uspe. Noben pacientov ID ni spremenjen. 1051 zunanjih datotek pred/po nadgradnji ostane enakih; nič izginulih, spremenjenih ali novih. Zasebna baza ni s tem dokazana kot celovito kopirana.

## Fizični rezultat 1028 in prejeti paket Soča 0.5

1028 / 11216 ima uspešno podpisano CI [49175283717](https://github.com/trsavecdusan-wq/rehab2/actions/runs/49175283717), isti certifikat ter SHA-256 `8d888c4ef3d43fdaefe62cc0bbed2d840d52c9fb92263c291b7eb558d443a099`. Nameščena je samo na SM-X306B. 229 izoliranih preverjanj varnega zapisovanja in 20 OTA preverjanj uspe; dodatni test uporabi APK z istim paketom `com.rehab2`, brez kode in z drugim testnim podpisom, ki je zavrnjen kot APK_CERTIFICATE. Testni APK se nikoli ne namesti. Prenosna HTTP plast je simulirana; dejanski Androidov parser/podpis in kontrolna vsota so uporabljeni. Noben namestitveni dialog ni odprt v negativnih testih.

Emulator [49176033196](https://github.com/trsavecdusan-wq/rehab2/actions/runs/49176033196) uspe z 229 + 19 preverjanji pred dodatnim primerom napačnega certifikata. Po fizični nadgradnji je vseh 1051 zunanjih datotek nespremenjenih. Prva tablica in telefon nista nadgrajena. Fizičen rollback z novejšimi podatki, polna kopija/obnova, stalna POMOČ, centralni PIN in drugi zapisovalniki ostajajo odprti; S0 ni zaključen.

Prejet je `SOCA_05_TRANSPARENT.zip`, dejanski manifest `0.5-transparent`. [Tehnični prevzem](P5_SOCA_TRANSPARENT_INTAKE.json) potrdi vseh 413 kontrolnih vsot in prosojnost vseh 413 PNG, noben povsem prazen ali povsem neprosojen simbol. 413 ID-jev, polja razen slikovnih SHA in reference so enaki 0.3. Izvirnik ZIP in stare zbirke ostanejo nespremenjeni; nova zbirka je samo v lokalni ignorirani mapi `ContentPacks/URI_SOCA_05`, ne v APK/GitHubu/tablici. Grafika ni dodatno obdelana. Vizualni pregled nove maske in aktivacija še nista potrjena. Dosedanje pomenske in prevodne pripombe ostanejo relevantne.

Uporabnik je pojasnil, da sta zunanji reviziji ChatGPT in Claude za 1.2.1002 ter da ju bo posredoval pozneje. Nista razvojna blokada. Ob prejemu primerjati vsako ugotovitev z aktualno kodo in združiti brez podvajanja, ne prevzemati rešitev stare revizije samodejno.

## Nadaljevanje 1038

### Kandidat 1038 / 11226 – osebne vezave in govorne poverilnice (IN_PROGRESS)

1036: podpisana gradnja [49186421514](https://github.com/trsavecdusan-wq/rehab2/actions/runs/49186421514) uspe. Emulator [49186421014](https://github.com/trsavecdusan-wq/rehab2/actions/runs/49186421014) potrdi POMOČ: šest izbir v SL/UK pri pisavi 1,0/2,0, po eno lokalno govorno zahtevo, isti DOM po izhodu in dostop ob odprtem ogledalu. Vizualni pregled ukrajinskega zaslona pri 2,0 ne pokaže odrezanih nujnih izbir. Akustični rezultat ni izmerjen. Nadaljevanje PIN-testa je padlo na napačnem pričakovanju besede »success« v odzivu Androidovega `locksettings set-pin`; zdaj test preveri testno poverilnico z `verify`. Lastniški postopek še NI potrjen.

1038 prenese osebne slikovne indekse in menjavo profilov na skupni `RecoverableFileStore`. Dvoumna stara `.bak` ne prepiše sedanje datoteke; obe ostaneta. Zaključek večdatotečne transakcije uporablja potrditveni zapis, da izbris dnevnika ni zamenjan z izgubo dokumenta. Manjkajoča identiteta ob obstoječih UUID-mapah in manjkajoč profil izbrane osebe ne ustvarita tovarniške zamenjave. Skupni Androidov adapter po atomskem preimenovanju sinhronizira tudi nadrejeni imenik. 418 lokalnih JVM preverjanj osebnih slik/profilov/ZIP/obnove in 38 preverjanj AI-zapisovalnika uspe; lokalni Kotlin/Java prevod in prevod nativnega testa uspeta; Androidovo fsync in lastniške poti preverja naslednji izolirani sprejem.

Govorna konfiguracija se prenese v AES-GCM/Keystore brez spremembe jezika, glasu, hitrosti ali identitete predpomnilnika. Stare besedilne datoteke se odstranijo šele po overjenem zapisu in ponovnem branju; prekinjena čistitev se nadaljuje samo za datoteke z enako kontrolno vsoto. Ob konfliktu ali izgubi ključa ni tihe ponastavitve oziroma novega ključa pri branju. Lokalni posnetki ostanejo neodvisni od ponudnika. Govor/prevajanje zavrneta ne-HTTPS osnovo in preusmerjanje. Na API 21/22 zaščiten spletni ponudnik ni omogočen; dejanske ciljne naprave so Android 10/13/16. Namestitev/migracija na njih še NI izvedena.

Pregledani inventarni odkloni: odstranjeni neposredni zapisi treh starih zapisovalnikov, nadomeščeni s skupnim varovanim zapisom; šifrirna migracija ne ustvarja besedilne kopije. Popolnost vseh zapisovalnikov s tem še ni dokazana. Celovita šifrirana kopija/obnova ostaja odprta, prav tako fizični zaključni sprejem. Naprave in javni OTA ostanejo nespremenjeni.
