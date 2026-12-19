# Register zahtev BETA 1

Pregled različice 1.2.1092 · na vseh treh napravah · 19. 12. 2026

Dokazi so kumulativni. Podrobni rezultati in omejitve so v [poročilu 1092](BETA_1_1092.md), [poročilu 1090](BETA_1_1090.md), [poročilu 1088](BETA_1_1088.md) in [zgodovini razvoja](../DEVELOPMENT_STATUS.md). Znak — pomeni, da za navedeno stopnjo ni potrditve. DELNO upošteva tudi omejitev na testno okolje. DA pri fizičnem preizkusu velja samo za navedeno dejanje. Splošna odobritev za uporabo zahteva ločeno potrditev.

| ID | Zahteva | NAROČENO | PROGRAMSKO IZVEDENO | STORITEV KONFIGURIRANA | TESTIRANO NA EMULATORJU | FIZIČNO PREVERJENO | POTRJENO ZA UPORABO | Dokaz ali naslednji pogoj |
|---|---|---|---|---|---|---|---|---|
| AAC01 | Mreža in NE | DA | DELNO | — | — | DELNO | — | Na obeh 1092 preizkušen vrh, prvih pet in HRANA. Primerjaj še globlje ravni. |
| AAC02 | URI Soča in osebne slike | DA | DELNO | — | — | — | — | Preveri fizični izvoz ter preklop slogov za vsak obseg brez premikov. |
| AAC03 | Obnovitev 58 poti | DA | DELNO | — | — | — | — | Po migraciji primerjaj vsako zgodovinsko pot tudi na kopiji profila. |
| AAC04 | Zakasnitev, SL in UK govor | DA | DELNO | — | — | DELNO | — | Uporabnik preveril hitrosti in glasove v prejšnjih različicah. P95 in naravnost na 1088 ostajata odprta. |
| AAC05 | Lokalizacija in izvozi | DA | DELNO | — | — | — | — | Preveriti vsak zaslon, PDF, CSV in dvojezične izpise. |
| AAC06 | Dostopen voden skrbniški pregled | DA | DELNO | — | — | — | — | Dopolniti pomoč in poenotiti vidnost nastavitev. |
| AAC07 | Ogledalo in fotoaparat | DA | DA | — | — | DA | — | P2 uporabnik potrdil orientacijo in posnetek. Ponoviti ob spremembi kamere. |
| AAC08 | Vklop na napajanje, radio in MP3 | DA | DELNO | — | — | DELNO | — | Na drugi tablici potrjen priklop. Ohrani samostojen izklop radia. |
| AI01 | Vidno dovoljeno poslušanje in ustavitev | DA | DELNO | — | — | — | — | CI 50484426246 je preveril preklic in iztek na strežniku. Fizično preveri vidnost in zaustavitev v ozadju. |
| AI02 | Prepis videoklica in jezik | DA | DELNO | — | — | — | — | CI 50484426246 je preveril preklic pri obračunu prepisa. Primerjaj SL in UK ter lokalne prevode brez zamenjave izvirnika. |
| AI03 | Slikovni odgovori okolice do tri, dodatni odgovori | DA | DA | — | — | — | — | 1090 lokalni preizkus na umetnem prepisu. Preizkusi dejanski vklop in govor po izbiri. |
| AI04 | Naravni stavki in kontekst klica | DA | DELNO | — | — | — | — | Preizkusi več vprašanj v pogovoru in ločen govorni jezik. |
| AI05 | Manjkajoči pomeni in težko dosegljive ikone | DA | DELNO | — | — | — | — | Loči obstoječi ID od manjkajočega in preveri podvojitve ter prevode. |
| AI06 | Pregled, urejanje, zavrnitev in izvoz predlogov | DA | DELNO | — | — | — | — | Preveri izvoz v SL in UK ter ohranitev zavrnitve. |
| AI07 | Ločen spomin in povrnitev prilagoditev | DA | DELNO | — | — | — | — | Preizkusi dva profila, izbris samo naučenega in preklic dovoljenja. |
| AI08 | Varna uskladitev potrjenih izbir med tablicama | DA | DELNO | — | — | — | — | Potrjene izbire in čas ponastavitve se usklajujejo prek ProfileExchange. Preveri še dejansko pridružitev in preklic na napravah. |
| AI09 | Osebne realistične ikone | DA | DELNO | — | — | — | — | 16 lokalnih preverjanj ločene storitve, vključno z odstranitvijo ICC in EXIF. Brez zunanjega pošiljanja do posebnega dovoljenja. |
| AI10 | Kamera v komunikatorju, igrah in učenju | DA | DELNO | — | — | — | — | 1090 dodatni izbirni obseg. CI 50484426246 je preveril prekinitev obdelave kamere ter pozni odgovor. Fizično preveri vidnost in ustavitev. |
| AI11 | Kamera v klicu in galeriji | DA | DELNO | — | — | — | — | 1092 dodan ločen izbirni obseg v galeriji, brez mikrofona in pošiljanja prikazane fotografije. Preizkus na napravi in analiza v klicu še odprta. |
| AI12 | Vidni odziv kot nepotrjen namig | DA | DELNO | — | — | — | — | Preveri zanesljivost pred uporabo za prilagajanje. Nikoli ne izbira sam. |
| AI13 | Nadzorna plošča AI | DA | DELNO | — | — | — | — | Dopolni neodvisna stikala za ostale dejavnosti in prepis. |
| AI14 | Stroški AI | DA | DELNO | — | — | — | — | Pri klicu preklic pred obdelavo prepreči rezervacijo. Preveri omejitve, ponovitve, predpomnilnik in primerjavo z dejansko porabo. |
| AI15 | Interesi in dnevni program | DA | DELNO | — | — | — | — | Preveri dejansko izbiro fotografij, kart, glasbe, zavrnitev in kasnejšo ponudbo. |
| AI16 | Težavnost in nasprotnik | DA | DELNO | — | — | — | — | Po 1092 je pri spominu ločen prispevek partnerja. Preveri v naslednji gradnji in pri ostalih igrah. Hitrost dotika ne ocenjuje razumevanja. |
| AI17 | Aktivni čas in statistika | DA | DELNO | — | — | — | — | Dopolni zajem podmenijev, pomoči, govora, izbire in zavrnitev brez štetja mirovanja. |
| CALL01 | En profil, več naprav in en sprejem | DA | DELNO | DELNO | — | DELNO | — | Na Renderju 8c5cf879, brez aktivne skupine. Na 1090 potrjena ponudba in zavrnitev na prvi tablici. Na 1092 dodan in po nadgradnji potrjen stik na drugi tablici. Manjka preverjena identiteta. 11 lokalnih testov vključuje tri klice z različnimi oznakami stikov. CI 50483996377 je preveril neuspel zapis sprejema, izgubljen odgovor, napako zapisa poročila in prekinitev po sprejemu. |
| CALL02 | Wi-Fi, mobilno omrežje in TURN | DA | DELNO | — | — | DELNO | — | Wi-Fi v LAB. Mobilni test odložen na željo uporabnika. Preveri TURN na pravi povezavi. |
| CALL03 | Sprejem iz ozadja, drugih aplikacij in vrnitev | DA | DELNO | — | — | DELNO | — | Na 1090 mediji v LAB po sprejemu iz Netflixa uspešni. Opozorilo LabActivity ovira vidnost. Potrebna dejanska FCM in vrnitev. |
| CALL04 | Skupni DURAK | DA | DA | — | — | DA | — | Dve dokončani partiji v LAB 1090. Preveri tudi produkcijo. |
| CALL05 | Skupno učenje | DA | DA | — | — | DA | — | Dve dokončani dejavnosti 6/6 v LAB 1090. Preveri tudi produkcijo. |
| CALL06 | Dnevnik klicev in dogodkov | DA | DELNO | — | — | — | — | 1092 prikazuje čas pogovora, lokalno ali drugo tablico in prekinitev. CI 50483996377 je preveril čas sprejema in preprečitev lažnega zgrešenega klica. Odprti dnevnik dejavnosti, napak in fizična potrditev. |
| CALL07 | Povabilo, obvestila in posodobitve telefona | DA | DELNO | — | — | DELNO | — | Preveri ponovno povezavo in zamujene klice brez zamenjave stika. |
| CALL08 | Govor ikon in odmev | DA | DELNO | — | — | DELNO | — | Potrditi poslušanje v ločenih prostorih in nadaljevanje mikrofona. |
| CALL09 | Prenos fotografij in ikon | DA | DELNO | — | — | — | — | Preveri izvor, dovoljenja, zasebnost in galerijo brez prepisovanja. |
| MAIL01 | Poročilo po klicu in zgrešeni klici | DA | DELNO | — | — | DELNO | — | 1092 sekundarna tablica preskoči obvestilo o zgrešenem klicu, kadar je pošiljatelj osnovna tablica. CI 50484571938 je na simuliranem ponudniku preveril ponovitev po izgubi odgovora ponudnika ali strežnika. Potrditi prejem v dejanskem nabiralniku. |
| MAIL02 | Vmesno poročilo | DA | DELNO | — | — | — | — | Dodano preverjanje v ozadju za vključene termine. Preveri dejansko izvedbo, več terminov in prejem. |
| MAIL03 | Večerni povzetek | DA | DELNO | — | — | — | — | Dodano preverjanje v ozadju. Potrditi prejem v jeziku posameznega naslova in prilogo. |
| MAIL04 | Tedenski povzetek | DA | DELNO | — | — | — | — | Dodano preverjanje v ozadju. Preveriti izpad, ponovni zagon in enkratno dostavo. |
| TV01 | Netflix na obeh tablicah | DA | DA | — | — | DA | — | Odprtje in vrnitev preizkušena. Uporabnikova prijava in predvajanje še čakajo. |
| TV02 | YouTube in programi SL ter UK | DA | DELNO | — | — | DELNO | — | Na 1092 SM-X306B stran Перший brez lažnega opozorila in vrnitev. Na 1090 SM-T575 TV SLO 1 ni prikazala vsebine. Predvajanje še ni potrjeno. |
| TV03 | Urejanje virov in priporočila | DA | DELNO | — | — | — | — | Preizkusi na ločenih profilih. Izbira vira ni trajanje gledanja. |
| SYNC01 | Samodejna sinhronizacija in nova tablica | DA | DELNO | — | DELNO | — | — | Skrbniški pregled v SL in UK, zadnji stik, zadnji uspeh, lokalna vrsta, konflikti in ročna uskladitev prek iste poti. Razvojni strežnik preveri obe odobritvi. Manjkata varna izdaja podatkovnih dovoljenj in fizični preizkus. |
| SYNC02 | Šifriranje, pravice in preklic | DA | DELNO | — | DELNO | — | — | Ločena odobritev profila in preverjanje naprave ter generacije ključa v razvoju. Čakajoče spremembe so vezane na napravo, revizijo dovoljenja in odobreni popis. CI 50483763621 je preveril 16 primerov, tudi zadržanje starih osnutkov brez te vezave. V razvoju je izrecna odobritev za vsako tablico s časovno omejitvijo in preklicem generacije. Odprti so vnos ključa v Keystore, trajno upravljanje dovoljenj ter omejeni dostop telefona. Na emulatorju sintetični ključ Keystore in ločitev zapisa po profilu. |
| SYNC03 | Mreža, podikone, slike in govor | DA | DELNO | — | — | — | — | Razlike obeh primerjanih kopij ostajajo lokalne. V CI b8e113c1 je uspelo preverjanje 22 šifriranih delov, izpada, izgubljenega predpomnilnika in novega procesa. Manjkajo sveža popisa, potrjen skupni katalog, varna aktivacija in fizični preizkus obeh smeri. |
| SYNC04 | Stiki, klici, profil in poročanje | DA | DELNO | — | — | — | — | Skupna oznaka za prejemnika in termin oziroma klic. Simuliran poskus dostave iz dveh naprav. CI 50483265280 je potrdil zavrnitev sedmih neveljavnih vrst oznak skupinskega klica ter enako oznako obeh naprav za veljaven klic. Preizkus HTTP 50484571938 vključuje ponovni zagon in drugega prejemnika. Odprti nastavitve poročanja, stiki, zgodovina in prejem v nabiralniku. |
| SYNC05 | Učenje, napredek in statistika | DA | DELNO | — | DELNO | — | — | Dogodki imajo stalne oznake, prekrivajoči intervali se združujejo. Dodani povzetki zaključenih dejavnosti po odobritvi. Odprti starejši zapisi in skupno poročilo na napravah. Na emulatorju 2 s + 2 s s prekrivanjem 1 s = 3 s. |
| SYNC06 | Skupni spomin AI in priljubljeno | DA | DELNO | — | DELNO | — | — | Dodana izmenjava dovoljenih dogodkov PersonalGuide. Odprti skupni predlogi, preference, ponastavitev na obeh napravah in fizični preizkus. Ponovitev izbire in konflikt istega ID na emulatorju. |
| S0.1 | POMOČ in NUJNO | DA | DELNO | — | DA | — | — | 1092 na emulatorju po vklopu v zaščitenih nastavitvah, SL in UK, obe velikosti pisave. Fizična slišnost odprta. |
| S0.2 | Atomsko drevo | DA | DELNO | — | DELNO | — | — | 1092 preverjene zavrnitve poškodovanih vnosov in prejšnje veljavne vsebine. Odprti drugi zapisovalniki in prekinitve. |
| S0.3 | Šifrirana kopija in obnova | DA | DELNO | — | DELNO | DELNO | — | 1092 emulator je opravil 110 preizkusov objave z 8 napakami preimenovanja in ohranitvijo izvirnikov. Fizična prekinitev procesa še odprta. |
| S0.4 | Stalni položaji | DA | DELNO | — | DELNO | DELNO | — | Dokazati vse globine in osebne fotografije. |
| S0.5 | PIN in poverilnice | DA | DELNO | — | DELNO | DELNO | — | Na 1092 preverjena poziva in stara kopija 932. CI b8e113c1 je preveril vnos po skupinah, prikaz, napačen ključ in zavrnitev poškodovanega arhiva. Prvi dostop na SM-T575 in zaščitena seja na drugi tablici ostajata odprta. |
| S0.6 | Podpis, OTA in povrnitev | DA | DELNO | — | DELNO | DELNO | — | 1092 emulator je prestal 22 preverjanj pravil OTA brez zagona namestitvenega programa. Fizična povrnitev še odprta. |
| S0.7 | Preklic in zaščita prenosov | DA | DELNO | — | — | — | — | CI 50484426246 je potrdil nadzor izteka, preklica in zamenjave seje med obdelavo. Preveri še dejansko ustavitev prenosa na obeh tablicah. |
| S0.8 | Končni sprejem | DA | DELNO | — | — | DELNO | — | Pred BETA 1 obvezno fizično preveriti SYNC01–SYNC06 na obeh tablicah in telefonu. Odprti pogoji v poročilu 1092. |
