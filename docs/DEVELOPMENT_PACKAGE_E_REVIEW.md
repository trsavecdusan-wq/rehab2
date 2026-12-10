# Paket E – razvojno poročilo

Stanje: **IN_PROGRESS**. Osnova `6fec8f43`, veja `codex/development-package-e`, kandidat 1.2.882 / 11070. Produkcijske izdaje ni. Prejšnje neizvedene naloge D in H ostajajo odprte.

## Izvedena koda, praktično preverjanje še poteka

- Skupni ActivitySession ima predlagano/čaka/sprejeto/aktivno/premor/zaključeno/odklonjeno/prekinjeno, UUID in generacije. Klic/odhod iz učenja prekine govor ter ustavi aktivnost; nadaljevanje je izrecno.
- UČENJE: odraslim namenjeni predmeti, črke, številke, barve, oblike, dnevi, datum, ura in začetni pojmi zaporedja. Načini beseda–slika, slušna izbira, slika–beseda, dve enaki sliki in predmet–osebna fotografija. To so naloge prepoznavanja, ne dokaz prepisovanja ali samostojnega tvorjenja.
- SL/UK učna beseda/rezultati in navodila so ločeni od komunikacijskega govora. Pripravljeni sintetizirani posnetki se samo berejo; lokalni Androidovi glasovi se shranjujejo ločeno; izrecno uvožen osebni posnetek nikoli ne gre v oblak. Razpoložljivost offline SL/UK glasu je odvisna od naprave; manjkajoč glas pokaže obvestilo, ne navideznega uspeha.
- Predlog zahtevnosti temelji na treh zaključenih nalogah iste vrste, jezika in stopnje; pomoč/ponovitve preprečijo zvišanje. Skrbnik lahko določi stopnjo, zgornjo mejo in povrne prejšnjo. Zavrnitev in prekinitev nista napačen odgovor.
- Obstoječa RehabDatabase hrani šifrirane rezultate, nastavitve, program in opažanja. Nova vzporedna baza ni ustvarjena. Galerija uporablja delovno kopijo pravilnega UUID; izvirnik ostane.
- Zaščiten strokovni pogled omogoča potrditev/urejanje dnevnega programa, jezike, izvoz obstoječe terapevtske baze, rezultate in opažanja. Obsežna poročila ostajajo G.
- CALL/LANG: lokalna fotografija in nevtralni nadomestni prikaz, preklop šele po prvi videosličici; zastava v ločeni glavi, možnost levega položaja, klicna sprememba jezika ne spreminja kontakta ali kamere. Za uskladitev obeh naprav in predpomnjenje fotografije je potrebna preverjena strežniška razširitev.

## Trenutni rezultati

- VERIFIED: 1817 kontrol učne politike; 3 novi strežniški/JS testi. Podrobni emulator in končna gradnja še sledita.
- NOT_IMPLEMENTED: zaznavanje prisotnosti za proaktivne učne predloge. Modul E kamere ne odpira in ne dodaja snemanja ali oblačnega opazovanja. Obstoječe dovoljenje spremljanja in prednost klica/ogledala sta ohranjena.
- PARTIAL: začetni nabor pojmov in primerov; napredni učni programi, strokovna vsebinska validacija vseh nalog ter polna statistična poročila še niso zaključeni.
- NOT_IMPLEMENTED: polna prenosna kopija fotografij/govora/učenja; obstoječa terapevtska kopija zajame zapise, ne medijskih datotek. Oddaljena sinhronizacija D ostaja izključena.

## Varovane meje

Glavne ikone se ne premikajo, podpis/OTA/rollback ostanejo; ni sprememb ojačenja ali radijskega drsnika. Testni pacienti in lokalna dokazila se ne objavijo kot podatki pravega pacienta. Uspešna gradnja ni potrditev fizične izgovorjave.

Posodobljeno 2026-12-11, UTC+01:00.
