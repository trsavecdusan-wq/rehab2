# #12 · AAC02 · razvojni predogled

Izhodišče je 42ce39a2. Pripeti 11300 ostane nespremenjen. Fizični sprejem F1 je ločen. Za pregled uporabimo izključno sintetične primere.

## Predogled različice vsebine 10

To je predlagana razširitev obstoječega reviewVersion 1 za preizkus pogodbe. Izvirni zasebni V10 in dokazila o pravicah niso del repozitorija. Pred povezavo z uporabniškim vmesnikom je treba preveriti ujemanje polj z dejanskim manifestom.

- Pooblaščeni klicatelj mora pred branjem in prikazom preveriti skrbniško sejo, profil in revizijo. Posreduje že preverjeni ReviewedCatalog, celoten posnetek aktivnih elementov, ID osebnih preglasitev in ločena seznama odobrenih odtisov za pravice ter kakovost. Izjave samega paketa ne pomenijo odobritve.
- AacV10Preview.read uporabi stage(0) brez prenosov. Ob nepopolnem predpomnilniku vrne null. Ob napačni vsebini, preklicu dostopa ali konfliktu zavrne celoten pregled. ReviewedCatalog.LayoutCheck.verified posreduje preverjene SHA-256 po imenih virov. Obstoječi odjemalci še vedno kličejo verify.
- V ovojnici je contentVersion 10. Vsaka vrstica s preview=true vsebuje id, meaningId, eno skupino v visibleUnderIds, eno mesto v placements, media.image kot ID, media.personal=false, imageSha256, labelSl, labelUk, speakTextSl in speakTextUk. Primer je v tests/package-fg/AacV10PreviewTest.java. Nobena pot iz predloga se ne odpre.
- Vrnjeni predlog vsebuje izvorni in ciljni ID. Isti pomen lahko ponudi samo zamenjavo slike na starem ID. Osebne spremembe se zadržijo. Manjkajoče pravice ali kakovost zadržijo sliko. Zaznava glave datoteke še ne pomeni uspešnega dekodiranja.
- Predogled nima pisalnega vmesnika. Umik razvojne spremembe ne zahteva pretvorbe podatkov. Pred aktivacijo ostajajo odprti zasebni skrbniški prikaz, pregled pravic in dekodiranja, zanesljiva vezava na aktualno revizijo, izrecna izbira, atomarna potrditev in razveljavitev skupaj s slikami. Prvi uvoz AacHomeImport ne sme prepisati obstoječega profila.

## Preverjanje prikaza

AacCaptionTest preveri pogodbo XML, 25 različnih ID, načine napisov in nadomestne simbole. Na emulatorju je treba še primerjati dejanske meje vseh 25 slik v SL in UK, z napisi ter brez, pokončno, ležeče in na ozkem zaslonu. Preveriti je treba osebne slike, dolg napis, manjkajočo sliko, opis dostopnosti in ločeno izgovorjavo. Meritev odziva na napravi to ne nadomešča.
