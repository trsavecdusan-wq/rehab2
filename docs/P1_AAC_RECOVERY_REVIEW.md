# P1 – AAC Recovery

12. 12. 2026. **WAITING_FOR_USER_ACTION**, EXTRA_HIGH potrjen z uporabnikovim sporočilom. P1 ni zaključen in F + G ni razglašen za dokončan. Na drugi tablici SM-X306B je **1.2.976 / 11164**.

## Ugotovljeni vzroki

1. Na SM-X306B / 964 sta OKO in UHO obstajala v katalogu in imela povezavi iz BOLI ME ter tri izbire strani. Oba sta kazala isto staro `system/pain.png`, zato je obstoječa datoteka prekrila pregledano sliko posameznega pomena. Vseh 492 zapisov je bajtno enakih kopiji te tablice pred 938. Ta primer je napačna preslikava prikaza, ne izbris ikon.
2. Združevanje z `fallback.copy(...)` je izgubljalo shranjene zaščitne oznake, `audioSl` in semantične podatke. Zaščiten zapis je bil v V4 lahko delno prepisan. Privzeti otroci pijač so lahko prekrili dodatnega shranjenega otroka. To sta kodi/regresijsko potrjeni vrzeli; ni dokaza, da je bil konkreten pacientov osebni otrok izbrisan.
3. Stari spolni in bootstrap slikovni viri niso bili vsi prepoznani. 974 je obnovila VRAT/GRLO; fizični pregled je pokazal še `belly → system/pain_belly.png` in `pain_light → system/pain_mild.png`. 976 vključuje te dodatne poti.
4. Enajst slik, ki se ne ujemajo s trenutnimi ali 812 bajti, je po SHA-256 enakih javnim sistemskim izvirnikom 756/772. Niso bile samovoljno označene kot zamenljive na podlagi imena datoteke.

Popravljena začetna hipoteza: TOALETA je na 964 že prikazovala vseh šest potrjenih izbir. Prvi statični model je izpustil dopolnjeni otrokov `visibleUnderIds`. Poskusno dodajanje starševih povezav iz 970 je odstranjeno pred fizično namestitvijo. Ne uvajamo drugega mehanizma za isto povezavo.

## Izvedeni popravki

- `AacCatalogMerge.kt` začne s shranjenim zapisom. Ohrani osebni govor, pomen in zaščitne oznake; namerno prazne povezave zaščitenega zapisa ostanejo prazne.
- `AacCatalogGraph.kt` ohranja eksplicitne in deljene povezave, globoke poti ter dodatne otroke. `MainActivity.kt` ga uporablja pri združevanju in izboru otrok pijač. `AacGridV4.kt` ohrani zaščitene zapise, ob obstoječih namernih izjemah NE/NE RAZUMEM. Položaji glavnih 25 ikon se ne spreminjajo.
- `AacPatientImages.kt`, `AacSystemImageRecovery.kt` in `VerifiedSystemIconRecovery.java` dopolnjujejo obstoječi resolver. Osebna vezava je prva. Nato se preverijo izvor, dovoljena pot, velikost in SHA-256. Manjkajoča pregledana sistemska kopija se doda z obstoječim atomskim zapisovalcem. Stari izvirnik, neznana datoteka, osebni indeks in pacientov JSON ostanejo nedotaknjeni. Spol izbere obstoječi `AacAuditedIcons.variant`, ne nov vzporedni mehanizem.
- `AacImageAudit.kt`, `AacEditorAudit.kt` in `AacEditorActivity.kt` razširijo obstoječi pregled na vse shranjene strani ter dekodiranje omejenega predogleda. Ločijo `PERSONAL_SOURCE_UNAVAILABLE`, `SOURCE_UNAVAILABLE`, `IMAGE_UNREADABLE`. Pregled teče v ozadju. SL/UK besedila uporabljajo centralno lokalizacijo. Pregled strukturne dosegljivosti ni samodejno dokaz pacientove dejanske uporabniške poti.
- `tools/audit_aac_snapshot.py` primerja celotne zapise/polja/povezave/strani/datoteke in zavrne primerjavo različnih pacientov. Ni nadomestilo celovite zasebne kopije P8.

## Preverjeni viri slik

`tools/build_aac_recovery_manifest.py` preveri vseh 479 sistemskih ID-jev. `app/src/main/assets/NovaRehab/data/aac_verified_recovery.json` vsebuje 354 pomenov in 403 starih poti po pomenih, z izvorom in kontrolnimi vsotami. To niso številke dejansko obnovljenih pacientovih ikon.

- Katalog in bootstrap 812: `72ade87ebab8214ed4ba0d4f9b792744a1e4d56d`.
- Profesionalni sistemski paket 756: `70e5a99022e7310951d11b5eb7593ef815a9c892`.
- Sistemski paket hrane 772: `baf78d84afc0a840d9d3f311079b90fe3780029e`.
- Cilji: obstoječi pregledani `aac_full_icon_review_manifest.json` in slike v podpisanem APK.

Neznanih lokalnih zamenjav ne prepišemo. Fiksne domače slike in osebne vezave ostanejo pod obstoječimi pravili. Zbirka URI Soča se še ne uvaža.

## Preverjanje 976

Izvor APK: `9a11f1234dd96fa45487a06f9d71c01df0acd607`.

- [Podpisana gradnja 49033491481](https://github.com/trsavecdusan-wq/rehab2/actions/runs/49033491481): **VERIFIED**.
- [Emulatorjeva nadgradnja 49033513302](https://github.com/trsavecdusan-wq/rehab2/actions/runs/49033513302): **VERIFIED**.
- APK SHA-256: `07c2e6efbddd0d64b1889a85a29076dcceb95b37c2328e7f37c80a50d61e4333`.
- Isti podpisni certifikat: `b253edef6ab6de917e70961c65d4d8b3cbc4727cbab109c6e9319e521583c51b`.
- Manifest v APK je bajtno enak Gitovemu blobu. Windows delovna kopija se razlikuje samo po koncih vrstic.

| Preizkus | Rezultat in meja |
|---|---|
| Lokalna kompilacija Kotlin/Java in celotni JVM | VERIFIED; med drugim 42 kontrol ohranitve AAC kataloga |
| Varna obnova in atomski zapis | VERIFIED; 31 kontrol, neznani/zaščiteni viri, prekinitev in ponovitev |
| Celovit popis, globoke/deljene povezave, različni profili | VERIFIED; pet testov |
| Manifest | VERIFIED; 354 preslikav, dodatne bootstrap poti, dokazani zgodovinski bajti, spolni različici |
| Nadgradnja sintetičnega profila 964 → 976 v emulatorju | VERIFIED; 495 zapisov, vsa polja/povezave, vse stare zunanje datoteke, osebni slikovni indeks in izvirnik, UUID/kontakti ter DOM |
| Dejanski resolver in dekodiranje v emulatorju in na SM-X306B / Android 16 | VERIFIED; 490 začetnih slik in 778 zgodovinskih/spolnih pregledov; testni UID brez INTERNET in brez pacientove zasebne shrambe |
| Fizična namestitev 974 → 976 | VERIFIED; isti podpis, samo druga tablica |
| Ohranitev zunanjih datotek na drugi tablici | VERIFIED; 1051 pred/po, nič spremenjeno/odstranjeno/dodano |
| Ohranitev DOM | VERIFIED; vseh 25 položajev, vsi ID-ji in napisi ostanejo. Velikosti osmih samodejno prilagojenih besedilnih polj se razlikujejo; tipografija ostaja P3 |
| Vizualni prikaz 976 | VERIFIED; OKO/UHO/VRAT/GRLO/TREBUH/MALO BOLI imajo ustrezne različne pregledane slike. Emulator ohrani namensko osebno testno sliko |
| Dejanske poti | VERIFIED na 974: OKO/UHO z LEVO/DESNO/OBE, šest izbir TOALETA, SESTRA, MENJAVA prek POMOČ → PROSIM, ČAJ, večnivojski povratek. 976 emulator ponovi prizadete poti; fizično 976 preverjeni kratek BOLI ME, nove slike in NE |
| Govor | NOT_TESTED slušno v P1; po zahtevi uporabnika ostaja glasnost obeh tablic 0 |
| Celotni dejanski katalog in zasebne vezave | WAITING_FOR_USER_ACTION; obstoječi PIN je odprt |

## Odprte omejitve

- Surova kopija vsebuje 492 enoličnih ID-jev in nobene povezave na neobstoječ ID. Model združenega kataloga z V4 ne izgubi nobene prej strukturno dosegljive poti. Model še ne dokazuje celotnega UI: zasebna izbira strani, razširjena bolečina in programske veje potrebujejo pregled. Njegovih 58 nerešenih starih ID-jev ne označujemo kot 58 izbrisanih ikon. Starih kategorij brez vstopne povezave ne dodajamo samovoljno na DOM.
- Kratki avtomatizirani dotiki in poznejši zajem so v nekaterih poskusih odprli MP3. Uporabnik je potrdil zaslon uvoza MP3. Po zamenjavi testnega pomočnika so na isti 974 uspeli trije kratki dotiki BOLI ME in trije povratki NE; na 976 je kratek dotik tudi uspel. Prvotni vzrok ni dokazan. Stari pomočnik in primerjava navodil sta shranjena lokalno; njegova dodatna izbirna testna gesta sama še ni dokaz vzroka. Produktna koda dotika ni spremenjena. Ob ponovitvi potrebujemo čas in neposredni zajem.
- Obstoječi skrbniški PIN je potreben za končni pregled kataloga/osebnih vezav. Zaščita se ne obide. Brez tega P1 ni READY_FOR_NEXT_PACKAGE in še ne zahtevamo HIGH za P2.
- P6 30 + 30 govornih vzorcev/meritev in P8 celovita obnova na drugi fizični napravi ostajajo ločene nezaključene zahteve.
- Prva tablica, Huawei, main, prejšnje izdaje in skupni OTA niso spremenjeni. 976 je razvojni artefakt in fizični test; ni nova objava v skupnem OTA. ADB nadzor teče v ozadju; dosedanje obdobje vključuje prekinitve in še ne potrjuje neprekinjenih 24 ur.

## Lokalni dokazi

Zasebni zajemi, popisi in primerjave ostanejo v ignoriranem `build/p1-recovery-private/` in `build/p0-current-20261212/`. Namestitev: `build/device-tests/20261212-233428/POROCILO.md`; CI: `build/p1-ci-976/`; preverjeni APK: `build/p1-976-signed/verification.json`. Podvojeni razvojni APK-ji so odstranjeni samo po dokazani enaki kontrolni vsoti, z ohranjeno enako kopijo. Pacientove kopije niso odstranjene.
