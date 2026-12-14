# P5 / BETA-01 – zamenljiva grafika A in B

**Posodobitev 14. 12. 2026:** [preverjen prevzem 0.6](URI_SOCA_06_INTAKE.md): 413 zapisov, 378 parov (756 novih PNG), 35 deljenih parov in eno neskladje duplicate_of. Zbirka je prejeta lokalno, še ni aktivirana. Spodnja napoved 826 slik je zgodovinska. Pri nadzorovani aktivaciji je po novem naročilu privzeta risana zbirka; prejem/uvoz ohrani obstoječi profil. Napačne izreze je treba zadržati, osebne fotografije ostanejo prednostne.

Uporabnikovo dopolnilo z dne 14. 12. 2026 ima prednost pred aktivacijo stare grafike. URI_SOCA_05 ostane nespremenjena lokalna referenca in rezervni vir. Uporabnik kakovosti slik iz PDF ni sprejel za končno grafiko. ChatGPT pripravi A (profesionalne risbe, podobne znanim simbolom) in B (fotorealistične slike), predvidoma 413 PNG s prosojnostjo na zbirko. Codex ne ustvarja ali obdeluje slik. Potrjeni prvi vzorec A ni samodejna odobritev preostalih 412 slik.

## Enotna izbira in nespremenljiva vsebina

`GraphicStylePolicy` je skupno, preizkušljivo pravilo za komunikator, učenje, igre in slikovne predloge. Prioriteta je:

1. Osebna fotografija (tudi ob izbranem A/B).
2. Zaščitena obstoječa osebna izbira slike.
3. Izrecen slog posamezne ikone.
4. Izrecen slog najbližje kategorije na dejanski odprti poti, nato njenih prednikov.
5. Slog pacientovega profila.

Manjkajoča nastavitev pomeni dedovanje. Izrecna vrednost `EXISTING` pomeni ohranitev sedanje slike, ne dedovanja. Privzeti profil je `EXISTING`; prejem ali uvoz zbirke ne spremeni prikaza. Izbrana kategorija uporablja svoj slog tudi za lastno tipko. Ista ikona v različnih kategorijah lahko deduje različen slog; izrecna izbira za njeno stabilno ID preglasi obe poti. Ne ugibamo kategorije iz napisa ali celotnega grafa.

Če izbrana preverjena slika A/B manjka, je dovoljen pomensko pregledan rezervni simbol iz URI_SOCA_05; sicer ostane trenutna slika. Manjkajoči B se ne zamenja tiho z A. Poškodovana, nepreverjena ali napačno preslikana slika šteje kot nedosegljiva. Osebna fotografija ne sme postati sistemska slika zaradi menjave sloga.

Slike so samo predstavitveni sloj. Oba sloga uporabljata isti indeks 413 izvornih ID-jev (vključuje 36 alternativ, ne 413 novih konceptov) in eno skupno pregledano preslikavo v obstoječe pomene. Napisi, govor SL/UK, povezave, vidnost in položaji ostanejo v obstoječem katalogu. Noben grafični paket jih ne sme prepisati. Podnapis izriše aplikacija, ne slika. Menjava sloga ne sproži govora.

## Vključitev brez izdaje APK za vsako zbirko

Nadgraditi obstoječi omejeni uvoznik `AacSocaCollection` / `SocaCollectionStore` in centralni `AacPatientImages`, ne ustvariti ločenega mehanizma za vsak modul ali slog. Paketi se shranjujejo v trajno aplikacijsko mapo ContentPacks po kontrolni vsoti; niso v predpomnilniku ali zapečeni v APK. A in B sta ločeni nespremenljivi različici z istim seznamom ID-jev ter preverjenimi hashi. Ne dodajati samodejnega spletnega prenosa ali aktivacije.

Izbire profila/kategorij/ikon morajo biti zasebno vezane na UUID pacienta, zapisane s skupnim obnovljivim zapisovalnikom in vključene v celovito šifrirano kopijo skupaj s paketi in preslikavami. Menjava profila ne sme prenesti izbir prejšnjega pacienta. Odstranitev nastavitve obnovi dedovanje; razveljavitev aktivacije obnovi prejšnje izbire brez brisanja izvirnikov.

Skrbniški zaslon uporablja centralne SL/UK prevode in predogled sprememb s številom ohranjenih osebnih fotografij. A/B se ponudita za uporabo šele po uvozu, preverjanju pomenskih preslikav ter varnostni kopiji. Zaslon pokaže dejanski nadomestni vir, če izbrana slika manjka. Poznejše slike naj se vključijo kot podatki v podprtem formatu, brez APK samo zaradi novih PNG. **Današnja nameščena 1028 še nima izbirnika A/B; najprej je treba v BETA 1 dokončati podporo in jo preveriti.**

## Sprejem in trenutno stanje

1066: dodana `GraphicStyleStore` in `AacGraphicStyles`. Skupni zasebni dokument vsebuje samo slog, preslikave in pregledane hashe; prvotni katalog ostane nedotaknjen. Pisanje zahteva nespremenjeno generacijo in trenutno identiteto pacienta, preveri cel paket ter dekodira izbrano PNG. Manjkajoč/neustrezen A/B ohrani prejšnjo veljavno sliko; anatomske kontekstne ikone niso samodejno nadomeščene z generičnim delom telesa. Glavni prikaz posreduje dejansko pot kategorij. Druge poti trenutno uporabljajo profil/izrecno ikono; uskladitev kategorij in nastavitveni zaslon sta še odprta. Ni samodejne aktivacije ali pacientovih vezav. Nova nativna regresija uporablja izključno sintetični profil in slike v izolirani aplikaciji.

IMPLEMENTED / JVM VERIFIED: centralno pravilo dedovanja, osebna prednost, zaščita ročne izbire, rezervni vir, izrecen izklop sloga, nespremenljiv posnetek nastavitev in nespremenjen vrstni red vhodnih ID-jev. Gre za pravilo, še ne integracijo uporabniškega zaslona.

PENDING: zasebno shranjevanje izbir, skrbniški izbirnik, priklop v vse prikaze in posodobitev slikovnega predpomnilnika, razširitev obstoječega uvoznika, prejem/ocena 826 slik, prevodi nastavitev, pregled pomenskih preslikav, kopija/obnova ter fizični sprejem. Pred sprejemom preveriti posebej osebne fotografije v novih in podedovanih vezavah, več poti do istega pomena, menjavo profila, ponovni zagon, nedosegljiv paket, povrnitev, brezinternetno delovanje in vseh 25 položajev. Novi slogi se ne aktivirajo samo na podlagi uspešnega dekodiranja ali alfa-kanala.

S0 ostaja prednostni sklop; čakanje na grafiko ni razvojna blokada. Prejšnje pomenske in prevodne pripombe ostanejo veljavne. URI_SOCA_05 ni izbrisana, prepisana, javno objavljena ali aktivirana.
