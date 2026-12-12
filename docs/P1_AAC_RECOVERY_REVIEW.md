# P1 – AAC Recovery

12. 12. 2026. **IN_PROGRESS**, EXTRA_HIGH potrjen z uporabnikovim sporočilom. Na SM-X306B je **1.2.974 / 11162**; dopolnitev **1.2.976 / 11164** je v preverjanju. To ni potrditev zaključka F + G ali P1.

## Aktualni dokazi 974 in dopolnitev 976

Najnovejši rezultat nadomesti prejšnje vmesne zapise spodaj. Podpisana gradnja 49030370263 in UI 49030370205 sta uspešni. Fizična namestitev 974 na SM-X306B uporablja isti certifikat. Slike OKO, UHO, VRAT in GRLO so vizualno različne in ustrezne. Uspešno so pregledane obe izbiri s tremi stranmi, šest straniščnih izbir, SESTRA, skupna MENJAVA prek POMOČ → PROSIM, ČAJ in večnivojski povratki na izvirnih 25 domačih mest. Izolirani test na isti napravi potrdi 490 dekodiranj in 684 zgodovinskih/spolnih preslikav ter varovala osebnih izvirnikov. Fizična ohranitev zunanjih datotek se preverja ločeno od zasebnega indeksa; ta testni UID ne bere pacientove zasebne shrambe.

Fizično odkrita vrzel: TREBUH in MALO BOLI uporabljata stare poti `system/pain_belly.png` oziroma `system/pain_mild.png` iz `AacContentBootstrap.PROFESSIONAL_SYSTEM_ICON_BY_STARTER_ID`, ne samo poti iz `AacStarterContentV1`. Kandidat 976 doda 49 takih poti v isti manifest (354 pomenov, 403 poti po pomenih). Izhaja iz istega pripetega vira 812. Enajst slik, ki se ne ujemajo s trenutnimi ali 812 bajti, je po SHA-256 enakih javnim sistemskim izvirnikom:

- 756 professional pack: `70e5a99022e7310951d11b5eb7593ef815a9c892`;
- 772 food pack: `baf78d84afc0a840d9d3f311079b90fe3780029e`.

Generator beleži izvorne commite in kontrolne vsote po poti. To je razširitev dokazov o dovoljenih virih, ne dovoljenje za nadomestitev poljubne slike z istim imenom. Osebni indeks in zaščitne oznake ostanejo pred obnovitvijo. Neznana datoteka se ohrani. Stari izvirniki in pacientov JSON se ne spreminjajo.

Kratki avtomatizirani dotiki so odpirali MP3. Uporabnik je potrdil zaslon uvoza MP3, ne pa še vzroka. Navigacijski preizkus 974 z zadržanim dotikom 120 ms uspe. Produktni dotik ni spremenjen in napaka ni razglašena za odpravljeno. Obstoječi PIN za dejanski pregled kataloga ostaja odprt; zaradi tega zasebnih slikovnih vezav še nismo v celoti pregledali. P1 je IN_PROGRESS, ne READY_FOR_NEXT_PACKAGE.

Spodnji zapisi predstavljajo zgodovino prejšnjih kandidatov; neprevzeti testi 966/968/970 niso bili fizične namestitve.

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
