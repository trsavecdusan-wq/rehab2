# Razvojno stanje REHAB

- Paket: **A** – odzivnost, profil, zasebnost, diagnostika in lokalni testi.
- Status: **IN_PROGRESS**.
- Veja: `codex/development-package-a`.
- Kandidat: **1.2.874 / 11062**, ni produkcijska izdaja.
- Osnova: `4204cd2` na `codex/call-media-fix-872`; lokalna koda je bila pred začetkom čista in usklajena z oddaljeno vejo.
- Kontrolna točka: `codex/checkpoint-package-a-20261210`.
- Zadnja posodobitev: 2026-12-10, Europe/Ljubljana.

## Zaključeni programski sklopi

- AAC: izbire ne čakajo več na konec posameznega govora; odstranjena odložena vrsta posameznih ikon v dodatnem komunikatorju in anonimna zakasnjena predvajanja v glavnem. Obstoječa politika generacij zavrača stare TTS/oblačne rezultate.
- Ponovljena izbira iste ikone med prevajanjem prevzame tekoči rezultat; druga izbira, jezik ali pacient ga zavrne. Novi testi pokrivajo hitre izbire in zastarele odgovore.
- Povratni klic po koncu govora se na glavni niti izvede neposredno. Prekinitev obnovi tudi mikrofon klica, kadar je bil UI-povratni klic namenoma izpuščen.
- Glavni zaslon je pokončen; statusna vrstica se skrije tudi po vrnitvi/fokusu. Indikator spremljanja ima svoje mesto v postavitvi in omogoča takojšnjo ustavitev. Androidovi sistemski indikatorji zasebnosti ostanejo.
- Obstoječi profil ima dodatna polja za slovnični spol, prizadeto stran, upravljalno roko, ročni položaj statusnih kontrol in ločene jezike. Ni novega kataloga profilov in ni zrcaljenja mreže.
- Nastavitve aktivnosti in AI-opazovanja so vezane na UUID. Stara globalna izbira se prenese samo izvirnemu profilu. Tekoči dogodki se ob spremembi profila/nastavitve zavržejo.
- Govorni predpomnilnik novih pacientov je ločen; izvirni pacient obdrži svoje datoteke in delovanje brez interneta. Ključi generiranega govora že vključujejo besedilo, jezik, glas, hitrost in identiteto generiranja.
- Diagnostika govora ne shranjuje izgovorjenega besedila, ID-jev ikon ali poti. Novi prikaz diagnostike je vezan na profil; stare datoteke niso izbrisane in se ne prenesejo drugim pacientom.
- Klici: odprtje telefonske zgodovine označi prikazane neodgovorjene klice kot pregledane. Opomniki za vrnitev klica na tablici ostanejo do vrnitve klica ali polnoči.
- Dodani dogodki za prejem/prikaz/zavrnitev obvestil ter AAC-mikrofonsko zaporo in manjkajočo sliko.
- Lokalni Windows/PowerShell/ADB sistem: `tools/Test-RehabDevices.ps1`; testi brez plačljivih API: `tests/package-a/run.ps1`.

## Preverjanje

- **VERIFIED**: 2012 preverjanj politike zadnje izbire in redakcije diagnostike; 12 TTS; 31 SL/UK slovnice/glasov; 8 pravil zgrešenih klicev.
- **VERIFIED**: 103 preverjanja slik, varnostnih kopij, migracij in menjave profilov z obnovitvijo po prekinitvi.
- **VERIFIED**: 81 testov strežnika/klicev pred zadnjo dopolnitvijo; dodan test zapore mikrofona bo ponovno izveden.
- **FAILED_TEST**, odpravljeno: prvo prevajanje je odkrilo napačen `this` znotraj Android Switch; popravljeno na kontekst aktivnosti.
- Lokalna polna gradnja brez omrežja se je ustavila pri dveh manjkajočih obstoječih JAR-ih. Naslednja gradnja sme prenesti iste različice; odvisnosti niso spremenjene.
- ADB je med delom zaznal dve napravi z nameščeno 1.2.872 in dovoljenji za kamero/mikrofon. To je pregled obstoječe namestitve, ne preizkus 1.2.874.
- **WAITING_FOR_DEVICE**: odziv do 50/150 ms, dejanska SL/UK izgovorjava, nič prekrivanja zvoka, mreža na novem APK, posamezne nastavitve konkretnega pacienta in celotna matrika klicev niso potrjeni.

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
