# P1 – AAC Recovery

12. 12. 2026. **IN_PROGRESS**, EXTRA_HIGH potrjen z uporabnikovim sporočilom. Na SM-X306B je **1.2.972 / 11160**; dopolnitev **1.2.974 / 11162** je v preverjanju. To ni potrditev zaključka F + G ali P1.

## Fizični rezultat 972 in preostala vrzel

Podpisana 972 in končni UI 49028058568 uspeta. Nadgrajena je samo druga tablica. Na njej sta dejansko vidni pravilni različni sliki OKO/UHO in vse tri stranske izbire OKO. Izolirani Androidov preizkus razredov nameščenega APK uspe tudi fizično (490 dekodiranj, obnova manjkajoče sistemske kopije, zaščitne oznake, prednost osebne slike, nespremenjen izvirnik, diagnostika poškodovanega in izgubljenega osebnega vira). Testni UID nima dostopa do interneta ali pacientove zasebne shrambe.

VRAT/GRLO in nekatere stopnje bolečine še kažejo generično staro sliko. Za VRAT/GRLO je preverjeno, da nista ročno zaščitena; vzrok je izključitev spolnih različic iz prvih 258 preslikav. Obstoječi spolni izbirnik je sprejemal nove pregledane poti, ne pa generične poti iz starega kataloga. Dopolnitev 974 razširi isti manifest na 354 zapisov, preveri tudi kontrolne vsote obeh spolnih različic in ponovno uporabi obstoječi izbirnik. Ne spreminja shranjene poti, spola ali pacientovih datotek.

Preostale fizične poti še niso potrjene: test je najprej napačno predpostavil, da NE vedno vodi na DOM (dejansko se vrne eno raven), nato se je odprl MP3. Prehod izhaja iz radijske tipke; razlog napačnega zadetka avtomatiziranega dotika se še preverja. To ni dokaz napake same povezave OKO. Slušno preverjanje ni opravljeno, ker tablici ostajata utišani po zahtevi uporabnika.

## Kontrolna točka 972 in popravek modela

- Podpisana 968 ([gradnja](https://github.com/trsavecdusan-wq/rehab2/actions/runs/49023985269)) in [V4 regresija](https://github.com/trsavecdusan-wq/rehab2/actions/runs/49024573795) uspeta: 495 sintetičnih zapisov, vsa polja/povezave/datoteke, UUID/kontakti in DOM ostanejo. Android dejansko dekodira 490 začetnih slik; preveri osebno prioriteto, neberljiv vir, manjkajoč osebni izvirnik in obnovo sistemske kopije v istem procesu. OKO/UHO in vse izbire strani ter dodatni osebni otrok ČAJ so dostopni. 966 in 968 nista bili nameščeni na fizično tablico.
- **Fizični dokaz na 964 popravi začetno hipotezo:** čeprav shranjeni starš TOALETA vsebuje le štiri stare povezave, dejanski zaslon že pokaže vseh šest potrjenih izbir. Model je izpustil dopolnitev `visibleUnderIds` pri otroku v `AacCatalogMerge`. Dodatek `missingApprovedLinks/recoverLegacyLinks` iz poskusne 970 je odstranjen pred namestitvijo. Ni dokazane izgube TOALETA ikon in ne uvajamo drugega mehanizma za isto povezavo. Dodana regresija preveri, da obstoječa skupna povezava deluje za TOALETA in PROSIM brez spreminjanja starševega seznama.
- Razširjeni UI ohrani staro obliko podatkov in preverja šest izbir v TOALETI ter pot POMOČ → PROSIM. Test osebne slike dodatno pripravi pravo zasebno vezavo in preveri izvirnik ter celotni indeks pred/po nadgradnji; sam zunanji PNG ni dokaz zasebne vezave.
- Prvi strukturni model ni zajel celotnega združevanja in programskih bližnjic POMOČ. Njegovih števil nedosegljivosti ne uporabljamo kot dokaz izgube. Surova kopija ima 492 enoličnih ID-jev in nobene povezave na neobstoječ ID. Stare kategorije brez vstopne povezave niso samovoljno dodane na DOM; dejanski prikaz ostaja ločen sprejemni kriterij.

## Nadaljnji pregled drevesa in diagnostike

- V pijačah je seznam privzetih otrok prekril vse shranjene dodatne otroke. Skupni `AacCatalogGraph.storedChildren/withStoredRoutes` ohrani dodatne eksplicitne in deljene povezave; vrstni red privzetih izbir ostane. Za ročno zaščitenega starša se uporabijo njegove shranjene izbire. To je regresija s sintetično osebno ikono, ne trditev, da je bil tak otrok najden pri pacientu.
- `AacGridV4` je ročnemu zapisu ohranil napise, toda prepisal navigacijski tip, stran in prazne povezave. Zaščiten zapis zdaj ostane cel; izrecno dogovorjeni izjemi NE/NE RAZUMEM ostaneta.
- Obstoječi `AacEditorAudit` preverja vse shranjene strani, globoke in deljene povezave. Jasno označi, da gre za strukturni pregled, ne za dokaz vsake uporabniške poti. `AacImageAudit` dejansko dekodira omejen predogled in loči `PERSONAL_SOURCE_UNAVAILABLE`, `SOURCE_UNAVAILABLE`, `IMAGE_UNREADABLE`. Osebna referenca se ne spremeni, tudi če resolver začasno pokaže sistemsko sliko. Pregled poteka izven glavne niti; SL/UK sporočila uporabljajo isti centralni slovar.
- Bralni pregled zunanje kopije: vse slikovne datoteke uspejo pri preverjanju formata v Pillow. 216 zapisov ustreza znanemu staremu sistemskemu viru pred dodatnimi zaščitnimi pogoji, tri lokalne zamenjave (`food_lunch`, `food_dinner`, `hungry_snack`) imajo neznane bajte in ostanejo nedotaknjene. To ni dokaz poškodbe ali dovoljenje za prepis.
- **VERIFIED 966:** podpisana gradnja [49022460769](https://github.com/trsavecdusan-wq/rehab2/actions/runs/49022460769). **FAILED_TEST UI 49022502282:** test je napačno zahteval besedo OKO pri vseh treh izbirah strani. Zajemi pokažejo LEVO/DESNO/OBE; pričakovanje je popravljeno. Pred tem so uspeli celotna primerjava nadgradnje in izolirani Androidov resolver (osebna prioriteta, obnova in dekodiranje). Vizualno preverjena prava slika očesa in drugačna slika ušesa. 966 ni bila nameščena na fizično tablico.

## Dokaz vzroka

Na SM-X306B z 964 sta v dejanskem meniju BOLI ME vidna OKO in UHO, vendar oba z isto generično strelo. Surovi katalog vsebuje obe vozlišči, vse tri izbire strani pri obeh in povezavi iz BOLI ME. Vseh 492 zapisov je brez podvojenih ID-jev in bajtno enakih kopiji te iste naprave pred 938. Vse normalizirane slikovne reference tega kataloga imajo datoteko. To dokazuje napačno preslikavo prikaza, ne izbrisa teh dveh ikon.

Stari `imagePath=system/pain.png` je obstoječa datoteka, zato ga je resolver vrnil pred pregledano sliko posameznega pomena. Za negenderirane ikone ni bilo primerljive nadomestne preslikave kot za spolne različice. V ločeni poti `MainActivity.mergeMainAacFallbackItem` je `fallback.copy(...)` izpustil shranjene zaščitne oznake, `audioSl` in semantične podatke. Regresijski test zdaj preverja, da jih združevanje ne izgubi.

Zasebni zajemi in celovita kopija zunanjih datotek ostajajo v ignoriranem `build/p1-recovery-private/` in `build/p0-current-20261212/`. Na GitHub se ne pošiljajo fotografije, osebna besedila, kontakti ali UUID.

## Popravek

- `AacCatalogMerge.kt` začne s shranjenim zapisom; ohrani njegove metapodatke in pri ročno zaščitenem zapisu tudi namerno prazne povezave.
- `AacPatientImages.kt` ohrani osebno vezavo na prvem mestu ter dopolni obstoječi resolver, ne uvaja drugega kataloga ali migracije pacientove datoteke.
- `AacSystemImageRecovery.kt` in `VerifiedSystemIconRecovery.java` preverita izvor, pot, velikost in SHA-256. Manjkajoča pregledana datoteka se doda z obstoječim atomskim zapisovalcem. Stari izvirnik ostane; neznana obstoječa datoteka se ne prepiše. Zaščitene osebne izbire se ne nadomestijo.
- `aac_verified_recovery.json` vsebuje 258 negenderiranih preslikav. Vir je stari sistemski katalog v1.2.812 (`72ade87ebab8214ed4ba0d4f9b792744a1e4d56d`), cilji pa že pregledani manifest in slike v APK. Generator preveri vseh 479 sistemskih ID-jev. To ni trditev, da je bilo na pacientovi napravi obnovljenih 258 ikon. Fiksne domače slike še naprej uporablja obstoječa predstavitev.
- `tools/audit_aac_snapshot.py` primerja vse zapise in shranjena polja, povezave, strani ter vse datoteke celotne zunanje kopije. Izrecno označi, da zasebne vezave in dejanski prikaz niso zbrani s tem orodjem. Ne predstavlja se kot celovita pacientova varnostna kopija P8.

Ni sprememb podpisovanja, OTA, rollbacka, glavnih 25 položajev, govornih datotek ali pacientovega JSON. Prenos zbirke URI Soča se še ne izvaja.

## Preverjanje

| Preverjanje | Stanje |
|---|---|
| Dejanski napačni sliki OKO/UHO na SM-X306B / 964 | VERIFIED, zaslon in surove povezave |
| Kompilacija končnega lokalnega kandidata | VERIFIED, Kotlin/Java, 2 min 8 s |
| Celotni obstoječi JVM nabor F + G | VERIFIED |
| Ohranjanje kataloga z dejanskim parserjem in združevanjem | VERIFIED, 30 novih kontrol |
| Preverjena obnova, neznane datoteke, prekinjen zapis, ponovitev | VERIFIED, 31 novih kontrol; obstoječi slikovni testi tudi uspejo |
| 500 sintetičnih vozlišč, globoke/deljene povezave, celovitost kopije in različni profili | VERIFIED, 5 testov |
| Manifest in različni ciljni sliki OKO/UHO | VERIFIED, 258 preverjenih preslikav |
| Podpisana nadgradnja 964 → 966 z vsemi zapisi in osebnim testnim vozliščem | NOT_TESTED, pripravljen CI `aac_recovery` |
| Dejanski Androidov resolver, dekodiranje, osebna prioriteta in obnova po izbrisu testne kopije | NOT_TESTED, izolirani preizkus je zgrajen; ne posega v pacientov UID |
| Celotno dejansko komunikacijsko drevo, ne samo DOM | IN_PROGRESS |
| Fizična namestitev in vizualni pregled 966 | NOT_TESTED |

## Preostali kriteriji

Dokončati Androidovo regresijo in fizični prikaz; preveriti dostopnost celotnega drevesa ter vse predstavitvene filtre. Neznanih lokalnih slik ne označiti samodejno kot sistemske. Preveriti sporočanje neobnovljivih virov in obnovo brez interneta. Ohranitev surove datoteke sama ne dokazuje vseh poti ali zasebnih vezav. P6 zvočni vzorci/meritve in P8 obnova celotnega sintetičnega profila na drugi napravi ostajajo ločene nezaključene zahteve.
