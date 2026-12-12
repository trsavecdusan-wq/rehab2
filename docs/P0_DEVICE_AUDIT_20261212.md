# P0 – dejanske namestitve in dostopnost, 12. 12. 2026

**COMPLETED – pregled P0, 20.37 CET.** Preverjeni so izvor APK, zasloni, sistemska pisava/gostota, dostopne poti in dejanske vrednosti osrednjih modulov na SM-X306B. To ni funkcionalna potrditev vseh modulov ali pregled celotnega komunikacijskega drevesa; zasebne vrednosti prve tablice niso prebrane. V tem koraku ni novega APK, namestitve ali spremembe pacientovih nastavitev. Spodnja vmesna stanja PARTIAL in čakanje na PIN nadomesti zaključek na koncu dokumenta.

## Namestitve – VERIFIED

| Naprava | Android | Različica / koda | SHA-256 APK | Izvor |
|---|---|---|---|---|
| Samsung SM-T575 | 13 | 1.2.932 / 11120 | `4d70af231a4e803df81adefa150d21e8593c183734b410f00219b0fd27518d75` | `67806a7fa9500ee99ae91822a1b85ba0eb8d133c` |
| Huawei VOG-L29 | 10 | 1.2.932 / 11120 | `4d70af231a4e803df81adefa150d21e8593c183734b410f00219b0fd27518d75` | isti artefakt 932 |
| Samsung SM-X306B | 16 | 1.2.964 / 11152 | `9d0224dd569d3785ad796f8e60f8b436d52aebd964000174441711b88c91da60` | `a1c7a1e92e0df1a6cd37e34f8bf57a31645a4868` |

APK so prebrani iz dejanskih namestitev in po celotni kontrolni vsoti enaki predhodno pridobljenim podpisanim artefaktom. Certifikat vseh je `b253edef6ab6de917e70961c65d4d8b3cbc4727cbab109c6e9319e521583c51b`. `aapt dump badging` za vse tri potrdi `com.rehab2` in odsotnost `application-debuggable`; neposredna ponovitev `apksigner verify` za SM-X306B uspe. Ne gre za debug APK namesto release.

Dokaz izvora: [podpisana 932](https://github.com/trsavecdusan-wq/rehab2/actions/runs/48853174396) in [podpisana 964](https://github.com/trsavecdusan-wq/rehab2/actions/runs/48926827961). Razvojna veja `codex/development-package-f-g` je pred tem dokumentacijskim korakom na `ba75b34f`; preverjeni oddaljeni HEAD je isti. Nameščeni produktni commit 964 ni zadnji dokumentacijski commit.

## Razlike videza – VERIFIED opažanja, omejena razlaga

| Okolje | Zaslon / gostota | Sistemska pisava | Uporabniški prikaz |
|---|---|---|---|
| SM-T575 | 1200 × 1920 / 320 dpi | 1,3 | SL, pokončni komunikator |
| SM-X306B | 1200 × 1920 / 320 dpi | 2,0 | SL, pokončni komunikator |
| VOG-L29 | 1080 × 2340 / 480 dpi | 1,45 | SL, začetni zaslon sogovornika |
| Kompaktni CI scenarij nastavitev | 720 × 1280 / 320 dpi | 1,3 | Sintetični profil SL/UK |

Na SM-X306B so v glavni mreži vidni odrezani spodnji napisi GALERIJA/OGLEDALO in neprimeren prelom APLIKACIJE, neenake velikosti napisov ikon ter utesnjen zgornji del. Ime Radio Antena je odrezano tudi na prvi tablici. Na telefonu povečava prispeva k prekrivanju slike in naslova ter omeji vidno vsebino. Te napake so veljavna fizična opažanja, ne uspešen vizualni test.

`camera/PatientModules.kt` ima za spodnje tipke določeno pisavo 14 sp, omejeno višino ter največ šest mest glede na širino. To pojasnjuje tveganje izreza pri večji sistemski pisavi; popravek mora preveriti dejanske kombinacije, ne samo zmanjšati pacientovo pisavo. Preverjeni CI scenarij pri 1,3 **ne pokriva** povečave 2,0. Pisav ali gostote naprav nismo spreminjali.

Glavni meni nastavitev 964 je na SM-X306B dosegljiv po uporabnikovi potrditvi obstoječega PIN-a. Barvne kategorije in stalni GLAVNI ZASLON so vidni tudi pri 2,0. Ta prenova je nastala po 932 (952–958); zato je na prvi tablici in telefonu ni mogoče pričakovati samo zato, ker obstaja v razvojni veji. Dodatna lokalna pomoč je bila dopolnjena v 962. Zajem zaščitenega kataloga v tem pregledu še ni dokončan; ob zadnjem branju je uporabnikova naprava na urejevalniku ikone in ta zaslon je ostal nedotaknjen.

Fotografije in posamezni prikazi se med resničnima profiloma razlikujejo. To **ni dokaz**, da je nadgradnja zamenjala ali izbrisala slike. Tak sklep zahteva primerjavo istega profila in celotnega drevesa v P1. Sintetični CI profili namenoma vključijo dodatne module in vsebujejo drugačne slike.

Zasebna primerjava šestih izvirnih zajemov je v `build/p0-current-20261212/comparison.html`. Vsebuje obe mreži, telefon, CI mrežo ter fizične/CI nastavitve. Slike niso predelane. Zaradi osebnih fotografij HTML in zajemi niso vključeni v Git.

## Matrika funkcij – meja tega pregleda

»Pot vidna« pomeni, da je uporabniški gumb dosegljiv, ne da je celotna funkcija preizkušena. »Neznano« ni enako »izklopljeno«.

| Funkcija | Obstaja v kodi / APK | Omogočenost profila | Dosegljivost | Fizični dokaz in odprto |
|---|---|---|---|---|
| Osnovni AAC | Da, 932 in 964 | Glavna mreža deluje | Vidna na obeh tablicah | Zajeta glavna mreža; vse podikone in slike še niso pregledane |
| Video, galerija, ogledalo, aplikacije, učenje | Da, 932 in 964 | Spodnje tipke so prikazane | Pot vidna na obeh tablicah | Zajem poti, ne nova funkcionalna regresija vseh modulov |
| Glasba, igre, risanje | Da, v kodi iste spodnje navigacije | Na zajetih glavnih mrežah niso prikazani; natančne shranjene vrednosti še niso preverjene | Ni neposredne tipke v zajetih mrežah | `ModuleConfiguration` združuje nastavitve; privzeto glasba/igre/risanje niso vključene. Iz privzete vrednosti ne sklepamo o dejanskem profilu |
| Novejše igre | F + G jih vsebuje, med 932 in 964 so dopolnitve | Za resnični profil neznano | Odvisno od modula in njegovih nastavitev | CI uporablja sintetični, izrecno omogočeni profil; fizična uporabnikova ponudba še ni potrjena |
| Prenovljen glavni meni nastavitev | Da v 964; spremembe po 932 | Obstoječa zaščita PIN | SM-X306B odprt | Dejanski zajem pri pisavi 2,0 |
| Centralni katalog, pomoč, predloge in poročila | Implementirani, v 964 dopolnjeni | Zaščiten dostop; vse vloge in polja še niso pregledani | V 964 je vidna vstopna pot | Predhodni sintetični UI/fizični testi obstajajo; trenutni popis resničnih nastavitev še ni zaključen |
| Obnovitveni zaslon | Popravljen v novejših 94x/964 | Odvisen od zagonskega stanja oziroma zaščitenega vstopa | Predhodno fizično preverjen | [Prejšnji dokazi](INCIDENT_948_VERIFICATION_SL.md); danes ga nismo sprožili in nismo namerno povzročali padcev |
| Slikovni predlogi in učenje | Obstajajo `AacContextSuggestions`, `LiveQuestionChoices` in shrambe | Trenutna nastavitev neznana | Odvisno od omogočene poti | Omejitev na tri je razvidna iz kode; celotni novi kriteriji P8 še niso dokazani |
| Celovita prenosna kopija profila | Obstajajo delne poti, npr. posnetek/obnova baze in APK | Ni enako celoviti kopiji | Ni potrjene celovite uporabniške poti | Obnova celovitega sintetičnega profila na drugi napravi ostaja NOT_TESTED |

Natančni statusi ostalih F + G funkcij ostanejo v [kontrolnem seznamu](FG_CURRENT_CHECKLIST.md); ta tabela ne nadomešča njihovega sprejema. Preostanek P0 je bralni pregled dejanskih dovoljenih nastavitev in uporabniških poti brez shranjevanja. P1 se ne začne s predpostavko, da odsotnost tipke pomeni izgubo vsebine.

## Ločeno preverjanje OTA 938

**VERIFIED, lokalna simulacija brez spremembe GitHuba.** Preneseni popis vsebuje 468 izdaj, vključno z osnutki/predizdajami. Obstoječi `GitHubUpdateClient.findLatestStableRelease` na tem popisu izbere `v1.2.938`. Če samo v pomnilniški kopiji spremenimo 938 v `prerelease`, isti izbirnik izbere **v1.2.852 / 11040**. To ni dovoljenje ali priporočilo za namestitev 852.

Izbirnik preskoči osnutke/predizdaje, zahteva veljaven VERSION_CODE v opisu, sprejme sode običajne izdaje in izbira najvišjo. Samo odstranitev oznake »Latest« ne odstrani 938 iz te poti. Brisanje APK povzroči napako manjkajočega artefakta, ne varnega povratka na drugo izdajo. Filter predizdaj obstaja tudi v pregledu kode 932.

Možen ukrep je po uporabnikovi odobritvi ohraniti izdajo/datoteke in označiti 938 kot predizdajo. To bi izključilo ponudbo 938 v pregledani OTA poti, vendar **ne popravi že nameščene 938**, ne zagotovi nove varne nadgradnje in lahko starejšim namestitvam ponudi 852. Zato pred izvedbo preveri še primernost ponudbe za starejše naprave oziroma pripravi preverjeno naslednjo običajno izdajo. Produkcijski metapodatki, APK, oznake in rollback so ostali nespremenjeni.

Obstoječi `UpdateDiagnosticsTest` uspe: **32 kontrol** izbora, lokalizirane diagnostike in varovanja zasebnih napak. Dodatni lokalni `OtaWithdrawalProbe` uporablja dejanski prevedeni izbirnik in samo kopijo podatkov; uspe. To ni fizičen test prenosa ali namestitve. Dokazi in pomožna koda ostanejo v `build/p0-current-20261212/`.

## Ločeno spremljanje ADB

Ob zadnjem pregledu so vse tri naprave v stanju `device`. Monitor v5 se nadaljuje na 30 sekund, brez spreminjanja varnostnih ali energetskih nastavitev. Ob **17:26 UTC**: 16,833 ure, 2029 vzorcev, 1405 dosegljivih, 19 prehodov v nedosegljivost in 19 obnovitev, brez vrzeli vzorčenja; 24 ur še ni zaključenih.

V tem obdobju je bila SM-X306B dalj časa fizično odsotna pri menjavi priklopljenih tablic. Skupni delež zato ni meritev neprekinjene stabilnosti kabla ali dokaz ponovitve Auto Blockerja. Kratki odjemalčevi izteki so ločeno opisani v [dvournem poročilu](ADB_SM_X306B_2H_SL.md). Priklop ne ustavlja razvojnega dela.

## Naslednji korak

Zaključiti popis resničnih modulov in dostopnosti v P0; nato objaviti zahtevo za **EXTRA_HIGH pred P1**, kot zahteva protokol v [razvojnem načrtu](DEVELOPMENT_PLAN_P0_P14.md). Tveganih migracij, obnove osebnih datotek, uvoza Soča ali preurejanja mreže v tem pregledu nismo izvedli.

## Nadaljevanje fizičnega pregleda – 12. 12., okoli 20.10 CET

- Iz dejansko odprtega urejevalnika: ZAPRI (negativni gumb brez zapisovalnega callbacka) → NAZAJ → glavni meni → NASTAVITVE, POMOČ IN POROČILA. Zajemi `p0-editor-list`, `p0-back-settings`, `p0-hub-stable`, `p0-catalog-stable` ostanejo zasebno v isti mapi dokazov. Noben gumb za spreminjanje slike ali shranjevanje ni uporabljen.
- Napredni glavni meni sedaj dejansko kaže PREIZKUS, NOVA MREŽA IN GOVOR. V kodi je ta gumb v `hubIds` samo ob ADVANCED; to je potrjena razlika dostopnosti med načinoma. Ogledalo in spodnji moduli imajo obstoječo pot prek KOMUNIKATOR; glavni `MirrorPanel` je vdelan v MainActivity, zato odsotnost razreda `MirrorActivity` v manifestu ni manjkajoča funkcija.
- Primerjava izvorov obeh točno nameščenih artefaktov potrdi identična `PatientModules.kt` in `ModuleConfiguration.kt`, spremenjene `SettingsCenterActivity.kt`, `SettingsActivity.kt` in `GamesActivity.kt`. Oba manifesta vsebujeta igre, risanje, učenje, glasbo in centralne nastavitve; RecoveryActivity je dodana pozneje. Dokaz: `feature-source-comparison.json`. Testov podpisovanja ali že uspešnih regresij nismo ponovno izvajali.
- **WAITING_FOR_USER_ACTION:** katalog še vedno zahteva obstoječi administratorski PIN. Glavni meni ali razdelek PACIENT ne zadostujeta za pregled centralnih vrednosti. Pravilni poziv je odprt, uporabnik je obveščen in se ne obhaja. Še manjka bralno potrditi dejanske vrednosti modulov, njihovo dosegljivost in končno matriko. To je konkretna preostala meja P0, ne razlog za ponovno programiranje modulov.
- Med čakanjem je pripravljena sled za P1: `AacHomeLayout.catalog` združi starter/stored po ID, nato uporabi GridV4 in osnutke; GridV4 ima lasten overlay in vrstni red; `AacIconPresentation` vodi pacientove možnosti prikaza. Te točke so kandidati pregleda, **ne dokazan vzrok izgube**; nobena migracija ali obnova ni izvedena.
- Monitor ADB v5 ob 19:08 UTC beleži 18,539 ure, 2233 vzorcev, 1607 dosegljivih, 21 prehodov v nedosegljivost in 21 obnovitev, brez vrzeli vzorčenja. Zaradi fizične odsotnosti naprave v delu obdobja to ni dokaz 24-urne neprekinjene stabilnosti.

## Zaključek P0 – fizično prebran katalog SM-X306B

Po potrjenem PIN-u so dosegljivi centralni katalog, kategorije, jeziki uporabnikov/prejemnikov, pomoč, obnova, PDF/CSV, zgodovina in vodič. V tem koraku smo odprli kategorije **Spodnji meni**, **Igre** in **Risanje**, prebrali dejanske trenutne vrednosti in se vrnili na komunikator. Prejšnjih uspešnih testov pomoči, izvoza, obnove ali podpisovanja nismo ponovno izvajali.

| Funkcija | V nameščenem APK | Dejanska vrednost SM-X306B | Dostopnost | Fizični obseg |
|---|---|---|---|---|
| VIDEO / GALERIJA / OGLEDALO / APLIKACIJE / UČENJE | Da | Vključeno | Glavna spodnja vrstica | Prikaz in nastavitve; brez novega celotnega funkcionalnega testa |
| GLASBA | Da | Izključeno | Katalog → Spodnji meni | Prebrana vrednost; predvajalnik ni zagnan |
| IGRE | Da | Izključeno | Katalog → Igre | Dosegljiva kategorija, vrednost in začetne stopnje; brez spreminjanja ali igranja |
| RISANJE | Da | Izključeno | Katalog → Risanje | Dosegljiva kategorija, vrednost in motivi; brez nove risbe |
| Spodnji meni | Da | 58 dp; VIDEO, GALERIJA, OGLEDALO, APLIKACIJE, GLASBA, UČENJE, IGRE, RISANJE | Katalog → Spodnji meni | Prebran vrstni red in višina; nespremenjena |

Dokazi: `p0-catalog-unlocked`, `p0-modules-values`, `p0-modules-lower`, `p0-games-values`, `p0-drawing-values`, `p0-exit-catalog` v zasebni mapi `build/p0-current-20261212`. Zajemi modulov, iger in risanja so tudi vizualno pregledani. NAZAJ je vrnil na glavno mrežo; nadaljnji načrtovani dotik za izhod iz nastavitev je varovalo ustavilo, ker tega gumba na glavni mreži ni. Neveljaven dotik se ni izvedel.

Razlogi za manj funkcij/različen videz so za opaženo primerjavo dokazani: različni izdaji 932/964, sintetični CI profil z vključenimi dodatnimi moduli proti izključenim modulom resničnega profila, terapevtski/napredni način ter različna pisava/gostota. Odrezani napisi ostanejo napaka za P3; odsotne oziroma nedostopne osebne ikone ostanejo P1. Ne trdimo, da vse razlike osebnih slik izvirajo iz nastavitev modulov.

**Predaja:** P0 pregled zaključen, HIGH → EXTRA_HIGH pred tveganimi posegi P1. Prva tablica in telefon sta samo primerjalni osnovi in nista nadgrajena. F + G ostaja PARTIAL; njegova funkcionalna preverjanja in preostali kriteriji so ohranjeni. Noben izključen modul ni bil samodejno vključen.
