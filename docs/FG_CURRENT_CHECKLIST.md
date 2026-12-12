# F + G — trenutni pregled brez zgodovinskih kandidatov

12. 12. 2026. **Celoten paket: PARTIAL.** Ta pregled ne nadomešča dokazil ali potrjuje pripravljenosti za pacienta. Trenutna fizična namestitev in morebitni poznejši rezultati so na vrhu [DEVELOPMENT_STATUS.md](../DEVELOPMENT_STATUS.md).

## Zadnja preverjena osnova

- Razvojna veja `codex/development-package-f-g`, brez posega v `main`.
- SM-X306B: podpisana testna **1.2.962 / 11150**. Vseh 1051 pregledanih zunanjih datotek in 81 elementov mreže je ohranjenih. To ni polna kopija zasebne baze.
- Podpisana gradnja [48923039296](https://github.com/trsavecdusan-wq/rehab2/actions/runs/48923039296) in [UI 48923039227](https://github.com/trsavecdusan-wq/rehab2/actions/runs/48923039227) uspeta; novi zasloni pomoči in kompaktna navigacija so vizualno pregledani. Isti certifikat; SHA-256 APK `352b06dc155ed78d9d151b68d72a5934e3487b93858d08404790dd42034155e7`.
- Skupni OTA ostaja 938; telefon in prva tablica nista nadgrajena. Za novo javno objavo ni bilo novega dovoljenja.

## Dokazila in odprte meje

| Sklop | Dejansko preverjeno | Kaj ostaja odprto |
|---|---|---|
| Sesutje 938 in obnova | Ugotovljena zagonska pot CallPushWork ob neberljivi/odsotni konfiguraciji; popravljena nadgradnja, izolirani padci in obnovitveni prag/PIN. Fizično pregledan obnovitveni zaslon, varen izvoz in izhod brez ponastavitve. | Celovita prenosna kopija vseh pacientovih podatkov ni isto kot obnovitveni zaslon in še ni zaključena. |
| Govor | Skupna izbira in predpomnilnik, enkratna hitrost, stare datoteke ohranjene. Uporabnik potrdi različna SL glasova, tri hitrosti in čist UK vzorec. Nativne dirke in tehnična pot lokalnega TTS so preverjene. | Pravilnost UK naglasa ni bila potrjena. To ni nov dokaz akustične kakovosti videoklica. |
| ADB | Dvourni nadzor, samodejna obnovitev kratkih iztekov, ohranjen USB; dodatnih 20 odzivnih meritev. | 24 ur še teče. Natančen vzrok kratkih odjemalčevih iztekov ni dokazan. |
| Centralni katalog | 46 polj za učenje, uporabo, igre, risanje, ogledalo in spodnje module; skupna transakcija, zgodovina in varna povrnitev. Popis dostopov v 110 izvornih datotekah ima CI varovalo. | Preostale stare nastavitve še niso vse vključene. Popis dostopov ni seznam vseh nastavitev. |
| Nastavitve in navodila | Kategorije, iskanje, ohranjen izraz, stalna navigacija, SL/UK in ozki zaslon s povečano pisavo. 958/960 UI in vizualni pregled uspešna. | Prenova vseh starejših zaslonov in celoten katalog ostajata odprta. |
| Jeziki | Enoten SL/UK slovar, izbira jezika dokumenta, ločeni jeziki uporabnika/prejemnika, stabilni CSV ID-ji, izvirniki ločeno od prevoda. 53 kontrol slovarjev in 11 ciljnih strežniških testov uspe. | Nova lokalizacija strežniške kode ni samodejno dokaz uvedbe na produkcijski strežnik. Praktični pregled vseh besedil in vseh govorcev ni opravljen. |
| Datumi in poročila | Koledarski robovi, časovni pasovi, obdobja, izvirniki ter A4/Unicode/SL/UK/dvojezični PDF so preverjeni programsko in na Androidu 16; pregled vseh 38 in nato 55 fizično izdelanih strani. | To so sintetični profili, ne potrditev zdravstvene vsebine resničnega pacienta. |
| CSV in predloge | 139 kontrol; dodatno fizičen SL/UK izvoz izbranih polj, zapis/branje, izrecen uvoz v nasprotni jezik, brez sprememb pred potrditvijo, idempotentnost in šifrirano ponovno odprtje. | Obseg je centralni katalog, ne celotna naprava ali prenos pacientove identitete in medijev. |
| Vodeni pregled | Nadaljevanje, preskok, zastarela revizija, skupni zapis napredka/vrednosti/audita, delni povzetek in PDF. | Pregled vseh starejših nastavitev ni zaključen; lokalno ime uporabnika ni overjena prijava. |
| Pomoč z vprašanji | 962: 12 lokalnih tem, resnični cilji, 167 programskih kontrol ter uspešen SL/UK UI in vizualni pregled. Vnos se ne shrani ali pošlje, neznano vprašanje ni izmišljeno odgovorjeno. | Pravo narekovanje, prihod klica med zunanjim narekovanjem in napredna pogovorna AI še niso preverjeni oziroma zaključeni. |
| Igre, risanje in glasba | Delujoči moduli na skupni shrambi; deterministične in Androidove regresije, izrecna dovoljenja za fotografije, izvoz in izolacija profilov. | Praktična pacientova uporaba, terapevtska presoja in vsa preostala zahtevana obogatitev niso zaključene. Rezultat igre ni medicinska ocena. |
| Videoklicni jezik in zvok | Štiri SL/UK kombinacije izrisa in govorne izbire, faktor hitrosti, preklic in zaščita pred starim profilom so tehnično preverjeni. | Nova celotna fizična matrika klicev in mobilnih omrežij ni izvedena. Trenutno dovoljenje uporabnika je testiranje Wi-Fi. |
| Profesionalne vloge, več naprav in samodejna poročila nastavitev | Lokalna jezikovna izbira, eksplicitni ročni PDF izvoz/deljenje ter izolirani podatkovni preizkusi. | Overjena identiteta/vloge, popolna večnapravna sinhronizacija in varna samodejna PDF dostava še niso zaključene. Obstoječa klicna pošta je ločen mehanizem. |

## Naslednje preverjanje

Nadgradnja 962 je preverjena. Nadaljujemo pregled preostalih nastavitev prek njihovih obstoječih avtoritativnih shramb, brez vzporednih zapisov ali nenamerne prerazporeditve mreže. Odkrita pot pri branju neveljavne datoteke `StatusOrientationSettings` prepiše izvirnik s privzetimi vrednostmi; naslednji regresijski sklop mora najprej dokazati napako na sintetičnih podatkih in zaščititi izvirnik. Overjene vloge in varna dostava poročil zahtevajo zaključeno avtentikacijsko zasnovo, ne samo vnos imena ali e-poštnega naslova. Preostali D/H ostajajo odprti; gradiva URI Soča ne označujemo kot uvoženega.

Dokazi: [Android 16](FG_ANDROID16_VERIFICATION_SL.md), [govor in obnova](INCIDENT_948_VERIFICATION_SL.md), [ADB](ADB_SM_X306B_2H_SL.md), [popis nastavitev](SETTINGS_STORAGE_AUDIT_SL.md), [pomoč](SETTINGS_HELP_SL.md). Dolgi [razvojni pregled](DEVELOPMENT_PACKAGE_FG_REVIEW.md) ostaja zgodovina; poznejši preverjeni rezultat nadomesti prejšnje čakanje.
