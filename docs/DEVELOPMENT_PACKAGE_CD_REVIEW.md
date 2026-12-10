# Paket C + D – razvojna evidenca

## Izhodišče in omejitve

- 2026-12-10: veja `codex/development-package-c-d`, osnova `bb77c2c6`, kontrolna veja `codex/checkpoint-package-b-20261210`.
- Paket B je razvojno predan z odprtimi fizičnimi preverjanji. Zvok ostaja za H. Faktor 0,7 ni vgrajen. Produkcijska izdaja je blokirana.
- Napravi SM-T575 / Android 13 in VOG-L29 / Android 10 sta dosegljivi prek ADB; za ta paket še ni fizičnih rezultatov.
- Nameščena različica je 1.2.876 / 11064. Kandidat za naslednji zaključeni testni APK je 1.2.878 / 11066; pred izdajo ponovno preveriti zasedenost.

## Pregled obstoječe kode

- OGLEDALO in GALERIJA na glavni mreži sta bila le napisa brez obdelovalca dotika. Nastavitve ogledala so odpirale obvestilo o prihodnjem modulu.
- Kamero odpirajo Camera2 (`LiveCapture`, `EventVideo`), WebRTC v `CallMediaView` in zunanja aplikacija prek urejevalnika ikon. Ogledalo še ni obstajalo.
- UUID in osebne slike že upravljata `PatientImageStore` in `PatientProfileSwitcher`; menjavanje profilov ima obnovitveni dnevnik. Novega kataloga pacientov ne uvajamo.
- `PatientProfileStore` in `PatientProfileSettings` pišeta isto profilno datoteko z različnima postopkoma. Potrebna je skupna atomska posodobitev, ki ohrani neznana polja.
- Obstoječa varnostna kopija APK ni varnostna kopija terapevtskih podatkov. Obstoječe vsebinske pakete preverja `AacContentPackValidator`.

## C – v delu

- Ogledalo v območju mreže, brez premikanja ikon ali kontrol radia. Sprednja zrcaljena / zadnja nezrcaljena slika z ohranjenim razmerjem.
- Veliki gumbi NAZAJ, FOTOGRAFIJA, KAMERA z upoštevanjem upravljalne roke oziroma ročne nastavitve položaja.
- Ločena časovnika zadnja → sprednja (privzeto 30 s) in nedejavnost (privzeto izključena), zaščitene nastavitve fotografiranja/zvoka.
- Fotografije v zasebni mapi UUID, omejen dekoder, normalizacija EXIF, brez metapodatkov lokacije in brez samodejnega pošiljanja.
- Koordinator z generacijami in potrditvijo sprostitve: klic > ogledalo > dovoljeno spremljanje. Fotografiranje uporablja isto sejo ogledala.
- Testi politike niso dokaz pravilne slike kamere na fizični napravi.

## D – še odprto

- Skupno atomsko zapisovanje profila; zasebna transakcijska šifrirana evidenca terapevtskih obdobij, obiskov in meritev.
- Zaščiten strokovni pogled, arhiv/ponovna aktivacija, zaporedna neponovljiva evidenčna številka.
- Šifriran prenosni izvoz/uvoz prek SAF z integriteto in preverjanjem sheme.
- Več naprav, strežniške vloge, atomski prvi sprejem, konfliktna sinhronizacija, različice vsebine ter vmesniki E/F.
- Dokler nove strežniške poti niso integrirane in preverjene, niso omogočene v produkciji. Lokalni temelji niso dokaz delovanja sinhronizacije.

## Preverjanje

- **IN_PROGRESS**: prevajanje Android in deterministični testi C.
- **WAITING_FOR_DEVICE** označuje še neizveden fizični primer, ne nujno odsotnosti priklopljene naprave.
- Neizvedeni: fizičnih 100 odprtij / preklopov, foto/orientacija, klic med ogledalom, dovoljenja, polna shramba, obnovitev, celotna matrika D.

## D – izvedena lokalna podlaga (še v preverjanju)

- Skupna atomska sprememba profilnega JSON pod isto zaporo kot menjava UUID; neznana polja se ohranijo. Dodan materni jezik in prvotna dominantna roka v obstoječe nastavitve.
- `RehabDatabase`: zasebna SQLite v `noBackupFilesDir`; občutljiva vsebina AES-256-GCM, ključ Android Keystore, AAD veže UUID/vrsto/ID/revizijo. Nova tabela ne zamenja starega profila in ne seli izvirnih slik. Stara izdaja novo bazo prezre; nobene destruktivne migracije.
- Evidenčna številka je stabilna in neponovljiva **v tej lokalni evidenci**. Globalno dodeljevanje med ustanovami/napravami še ni integrirano.
- Zaščiten strokovni pogled: obstoječi pacienti, iskanje, dodajanje in urejanje imen/datuma; obdobje z načrtovanim trajanjem, obisk, dejanski monotoni čas, opombe, zaključek, arhiv in ponovna aktivacija. Po ponovnem zagonu naprave ne izmišljamo časa aktivnega obiska: zahteva pregled.
- PDF/CSV po lokalnem pregledu vsebujeta evidenčno številko in čase, brez imen, fotografij in prostih opomb. Gre za zasebna poročila, ne anonimne podatke. Samodejna dostava/overjanje prejemnika nista omogočena.
- Šifriran SAF izvoz/uvoz terapevtskih zapisov: AES-GCM, PBKDF2-SHA256, naključna sol/IV, 16 MiB omejitev, shema 1, preverjen UUID, konflikt zavrne celoten uvoz. To **ni popolna prenosna kopija pacienta**: slike, govor in mreža še niso vključeni. Geslo ostane samo v pomnilniku. Funkcija zahteva Android 8+.
- `patient-devices.mjs`: neobjavljena strežniška osnova za vloge, enkratna povabila 24 h, preklic naprave, atomski prvi sprejem, idempotentne dogodke in konflikte revizij. V produkcijski usmerjevalnik ni vključena. Trajni transakcijski adapter, prijava skrbnikov in Androidov odjemalec še manjkajo.
- Vsebinski paketi: strogo omejeno podatkovno razpakiranje v novo pripravljalno mapo s SHA-256. Aktivacije/prenosa ni; sedanje vsebine ostanejo nedotaknjene. Izvor, licence, pregled manifesta in celotno vračanje različic še potrebujejo integracijo.
- OBF/OBZ sta smiselna za izmenjavo komunikacijskih tabel, ne za prenos celotne klinične evidence. [Open Board Format](https://www.openboardformat.org/) opisuje prenos tabel in navedbo licenc; [opis OBF/OBZ](https://www.publicaac.org/help/import-export/obf-and-obz/) razlikuje JSON posamezne table od ZIP zbirke z manifestom. Uvoz teh formatov še ni omogočen; potrebni so pregled preslikave ID-jev, poti, licenc in pacientova potrditev razporeda.
- E/F: podatkovni model rezultatov in življenjski cikel predlog → izrecni sprejem → aktivno/premor/konec. Zavrnitev je ločen izid, klic prekine dejavnost, star rezultat ali drug pacient se zavrne. Nobena nova terapija ali igra še ni izpostavljena pacientu.

## Dosedanji rezultati

- **VERIFIED**: [podpisana CI gradnja c4610b3](https://github.com/trsavecdusan-wq/rehab2/actions/runs/48650072223) in [emulator nadgradnje iz 876](https://github.com/trsavecdusan-wq/rehab2/actions/runs/48650176496). Emulator je preveril pravi Android Keystore/SQLite v ločenem testnem UID, obe kameri, zasebno fotografijo, ohranitev mreže in preklic dovoljenja. To še ni fizični preizkus.
- Dopolnitve po prvem emulatorju: transakcijska celota sprememb obdobja/arhiva, zaporedne številke brez preskakovanja ob branju, časovna omejitev zajema in zavračanje zapoznelih fotografskih dogodkov, dodatni ukrajinski napisi ter ločena testna aplikacija za 100 fizičnih ponovitev. Preverjanje teh dopolnitev še teče.

- **VERIFIED**: lokalni `compileDebugKotlin` za ogledalo in terapevtsko osnovo; po zadnjih dopolnitvah sledi končna CI gradnja.
- **VERIFIED**: 2003 preverjanja kamere/časovnikov, 14 šifriranja, 16 vsebine/življenjskega cikla.
- **VERIFIED**: 306 preverjanj slik, migracij in profilov, vključno s 100 menjavami tja/nazaj ter zavrnitvijo starega lastnika in neuspelim atomskim zapisom.
- **VERIFIED**: tri nove strežniške simulacije (tri naprave, preklic/vloge/povabila, konfliktni ponovljeni dogodki). To niso fizični klici ali dokaz trajne strežniške hrambe tega novega modula.
- **IN_PROGRESS**: dejanski Android Keystore/SQLite v ločenem sintetičnem testnem peskovniku in emulator nadgradnje iz 876.
- **BLOCKED**: produkcijska objava, popolna šifrirana migracija starih podatkov, celovita sinhronizacija naprav in preostala fizična preverjanja B/H. C + D še ni READY_FOR_NEXT_PACKAGE.
