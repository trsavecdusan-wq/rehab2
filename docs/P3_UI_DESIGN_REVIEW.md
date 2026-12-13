# P3 – skupni grafični sistem in premor pred govorom

Stanje: **COMPLETED – v spodaj dokumentiranem grafičnem obsegu**. Na drugi tablici SM-X306B je nameščena **1.2.1020 / 11208**. To poročilo ne pomeni objave v skupni OTA. F + G in P0–P14 ostajata delno izvedena. Trenutna matrika spodaj ima prednost pred zgodovinskimi odstavki.

## Trenutna sprejemna matrika, 13. 12. 2026

Vsi navedeni avtomatizirani grafični scenariji uporabljajo podpisani APK, SL/UK in povečave 1,0 / 1,3 / 1,45 / 2,0, razen izrecno omejenih dodatnih učnih različic. Vizualni pregled zajemov je posebej naveden; uspeh programa ni sam po sebi vizualna ali slušna potrditev.

| Dogovorjena skupina | Zaključeni dokazi in vizualni pregled | Meja trditve |
|---|---|---|
| DOM, podikone, spodnja navigacija, skupne tipke | 1018 UI `49162385184` SUCCESS; osebni napisi 1002 `49143562844`; mreže 3–6, SL/UK. Fizična 1020 TOALETA SL/UK pri 2,0: celoten trivrstiški naslov in cela dolga ukrajinska beseda. | Poljubno dolg uporabnikov napis ni univerzalno potrjen; potrjeni so dokumentirani vzorci in konkretne napake. |
| Radio in status | 990/992 pregledi celih imen in osebnih napisov; fizični SL/UK 1020 prikazuje celotna imena, datum in status. | Prehodni generični napis RADIO in nepojasnjeno odpiranje Glasbe ostajata ločena odprta diagnoza. |
| Nastavitve, premori in dolgi dialogi | 1018 skupni UI uspe; vsi trije premori 100 → 0 z restartom, stalni opisi, navpične akcije poročila pri 2,0. Fizični zaščiteni vstopi in diagnostika 994, opisani spodaj. | Izbranih vizualnih poti ne enačimo s funkcionalnim preizkusom vsake nastavitve. |
| Galerija, obnova, diagnostika klicev | 994 `49089862792` in `49090855478`, regresija 998 `49098019328`: SL/UK, kompaktna diagnostika, sorazmeren 600×400 vzorec. Vizualno pregledani UK/SL 2,0; fizični zaščiteni vhodi. | Izvirne pacientove fotografije niso spreminjane; celovita obnova pacientove baze ni del P3. |
| Igre in fotografske aktivnosti | 1002 `49142930659`/`49142934113`; popravek slik 1004 `49145729896`/`49145740941`. Vizualno pregledana UK pomoč sestavljanke in zaključek spomina pri 2,0. | Sintetični profil; ne ocena klinične uporabnosti vseh iger. |
| Učenje | 1002 `49142937572`/`49142940697`; šest dodatnih prikazov 1008 `49151166597` pri 2,0 SL/UK. Pregledani aktivnost, rezultat, dnevi in datum. | Učni jezik je ločen od jezika menijev. Napačno izrezan stari vir vode je vsebinski predmet P5, ne popravljena postavitev. |
| Risanje | 998 `49098016949`: izbira, prosto platno, premor/nadaljevanje/zaključek in neaktivne tipke. Vizualno UK platno/SL izbira pri 2,0. | Ne ponovitev vseh motivov ali fizična risalna seja pacientke. |
| Glasba | 1000 `49139070984`: skupni slog, dolg naslov, seznam, predvajalnik in izhod; vizualno UK 2,0. | Tiha testna datoteka ni ocena zvočne kakovosti. |
| Telefon in videoklic | Telefon 996 `49096592091`, dohodni/aktivni klic 1006 `49148730681`, tablica 1008 `49150604471`, portret 1010 `49153820674`. Vizualno UK 2,0: stalne akcije, sorazmerni video območji in portret. | Izolirani testi brez kamere/mikrofona/omrežja niso nov fizični videoklic. Telefon ni nadgrajen. |
| Terapevtski pregled in PDF | 1012 `49155895996` SUCCESS, SL/UK × štiri povečave. Vizualno UK 2,0: sorazmeren dokument, cele kontrole in stalen izhod. | Ni izvoz/pošiljanje ali ponovna vsebinska validacija vseh poročil. |

Ogledalo ostaja fizično sprejeto v P2; ni po nepotrebnem ponavljano. Trenutno ni nedostopne dogovorjene skupine zaslonov. Zaključni CI 1020 `49163335296` je SUCCESS. Končni native preizkus potrdi cele besede, skupno velikost, meje in ponovno vezavo pri vseh štirih povečavah; pregledan je tudi končni zajem DOM UK/2,0. Akustični, semantični in odprti navigacijski problemi niso s tem razglašeni za odpravljene.

## Končni popravek dolgih besed in fizična 1020

1018 doda skupno tretjo vrstico, kadar dejanski napisi pri običajnem spodnjem pragu ne sodijo v dve. 1020 popravi še spodnjo mejo: pred izbiro skupne velikosti izmeri najdaljšo celo besedo. Pri starem fiksnem pragu 6 sp je UK ПО-МАЛЕНЬКОМУ odlomil zadnjo črko. Isti novi regresijski test **na 1018 odpove in na 1020 uspe** v izoliranem testnem UID fizične SM-X306B. Pomen, shranjeno besedilo in govor niso skrajšani.

Podpisana gradnja [49163335266](https://github.com/trsavecdusan-wq/rehab2/actions/runs/49163335266) SUCCESS, vir `ed071ba7`. Prvi podpisani poskus je odpovedal pri prenosu odvisnosti Maven HTTP 429; ponovljeno samo neuspešno opravilo uspe. SHA-256 APK `54aebee0b3075f22f6cc59dacf76b7a9e11b7b0a5879f64e3a9d1a51ac7f6254`, isti certifikat `b253edef6ab6de917e70961c65d4d8b3cbc4727cbab109c6e9319e521583c51b`.

Fizično 1018 → 1020: **1051/1051 zunanjih datotek bajtno enakih**, ista glavna mreža (ID, napis, opis, meje), pisava 2,0 in slovenščina obnovljena. Prva bralna primerjava je po pomoti zajela le mapo NovaRehab in izpustila osem starejših datotek v NovaRehab2; ponovitev nad celotno zunanjo mapo potrdi vseh 1051. To ni bila izguba podatkov. Celotna zasebna baza ni neodvisno primerjana.

Zajema TOALETA SL/UK 1020 sta vizualno pregledana: ni manjkajoče besede SESTRO, prelomljene zadnje črke ukrajinskega napisa ali prekrivanja besedila s sliko. Radio ostaja utišan po uporabnikovi zahtevi. Akustični začetek, naravnost in naglasi ostanejo **NOT_TESTED v tem sklopu** in predmet P6. Soča ni aktivirana; prva tablica, telefon in skupni OTA so nespremenjeni.

## Zgodovina izvedbe in podrobni dokazi

## Izvedba

`ui/RehabDesign.kt` združuje tipografijo, barve, presledke, tipke nastavitev, merjenje skupin napisov in dolgo diagnostično okno. Obstoječi `SettingsAppearance` je združljivostna fasada; moduli ne dobijo drugega prevajalskega ali podatkovnega mehanizma.

Glavna mreža in komunikator uporabljata skupno merjenje vidnih napisov. Velikost pisave je enaka znotraj skupine; meritev upošteva dejanske meje, povečavo pisave in cele besede. Slike ohranijo razmerje in imajo ločeno površino nad napisom. Položaji, vsebina drevesa in slike se s tem ne shranjujejo ali migrirajo. Merjenje glavne mreže se združi v eno čakajočo zahtevo, tudi ko prispe več slik zaporedoma.

Spodnja navigacija uporablja eno vrstico in skupno velikost napisov. Radio uporablja isti merilnik. Dolgo poročilo kataloga ima pomično besedilo in tri ločene navpične akcije z ohranjenimi identifikatorji. Nastavitve ostanejo prevedene prek obstoječega centralnega sistema.

## Dopolnitev: zakasnitev govora

Uporabnik je zahteval nastavljiv premor z začetno vrednostjo 0 ms. Obstoječi razdelek **Nastavitve → Govor** že ima nastavitve za glavne ikone, podikone in stalno zgornjo vrstico. Uporablja se isti razdelek in isti ključi nastavitev. Za nove/neshranjene izbire je zdaj privzeto 0 ms; shranjene osebne izbire ostanejo veljavne. V izbirniku glavnih ikon je vključena tudi stara vrednost 250 ms, da je shranjena izbira pravilno označena. Podikone pri vrednosti 0 ne kažejo več napačno izbrane možnosti 700 ms.

Pregled je pokazal, da je glavna mreža prej ignorirala parameter premora. Zato prejšnjih privzetih 250/700 ms ni mogoče navesti kot dokazan vzrok počasnega začetka govora na glavni mreži. Zdaj 0 neposredno odda zahtevo za govor; pozitiven premor uporablja preklicljivo zahtevo, vezano na zadnji dotik in istega pacienta. Nov dotik, odhod z zaslona ali zamenjava pacienta prepreči staro izgovorjavo.

**Ničelni nastavljeni premor ni ničelni čas do zvoka.** Iskanje oziroma priprava posnetka, predvajalnik, lokalni TTS in morebitno ustvarjanje novega govora imajo lasten čas. Cilj P6 P95 pod 300 ms za lokalni govor ostaja cilj, dokler ni ustrezno izmerjen.

## Dokazi

| Preverjanje | Stanje | Obseg |
| --- | --- | --- |
| Podpisana 984, Android 49076249661 | VERIFIED | Uspešna gradnja, obstoječi podpisni postopek |
| Emulator 49076249322, nadgradnja 980 → 984 | VERIFIED | Sintetični UUID, zasebna datoteka in kontakt ostanejo; VIDEO deluje |
| Dejanski razred 984 v izoliranem testnem UID | VERIFIED | SL/UK, povečave 1/1,3/1,45/2, enaka velikost, cele besede, meje, ponovna vezava; privzeta ničla in stare nastavitve |
| Vizualni pregled zajemov 984 | VERIFIED, omejeno | Glavna mreža SL 1,0 in UK 2,0; ni vidnega prekrivanja slik in napisov ali odrezanih napisov |
| Deterministični test dejanskih metod govora | VERIFIED | 13 zaporedij: takojšnja ničla, različni premori, nov dotik, preklic, pacient in uničen zaslon |
| Lokalna kompilacija centralizacije | VERIFIED | `:app:compileDebugKotlin`, uspešna v 2 min 39 s |
| Razširjeni emulator 986, 49078793397 | VERIFIED | Mreže 3–6, podikone, tri akcije poročila pri 2x, izbira 0/100 ms in ponovni zagon |
| Fizična namestitev 980 → 986, SM-X306B | VERIFIED | Isti certifikat; vseh 1051 dostopnih zunanjih datotek in 25 položajev DOM ohranjenih |
| Fizični UI 986 | VERIFIED, omejeno | SL/UK DOM in BOLI ME pri ohranjeni povečavi 2,0; slike ločene od napisov; dolga diagnostika vsebuje 24.760 znakov in vse tri vidne akcije |
| Premor na SM-X306B | VERIFIED | Glavne ikone 100 → 0 ms; podikone in stalna vrstica 0; vse tri izbire preverjene po ponovnem zagonu |
| Dejanski akustični čas in poslušanje | NOT_TESTED | Ni trditve, da je uporabnikovo čakanje že v celoti odpravljeno |

Prvi UI 49075205530 je odpovedal pri gradnji testnega pomočnika zaradi lambde in omejenega Android bootclasspatha. Zamenjava z `Runnable` je preverjena z uspešno poznejšo gradnjo in UI; prvega zagona ne štejemo za uspešen test aplikacije.

## Sprejem in omejitve

Fizična glavna mreža, podikone, nastavitve premora in dostopnost vseh treh akcij dolge diagnostike so pregledane na SM-X306B. Izveden je samo ZAPRI, ne spreminjanje/ponastavitev oznak testa. Razširjeni emulator 986 in pregled modulov 990 sta uspela v spodaj navedenem obsegu. Pred zaključkom P3 ostane celovit sprejem drugih zaslonov iz načrta. Sintetična preverjanja morajo ohraniti katalog, povezave, profil in vrstni red. Pri nadgradnji fizične naprave se ločeno primerjajo dostopne zunanje datoteke in vidna mreža; to ni celovita primerjava zasebne baze.

Poljubno dolg osebni napis pri skrajni gostoti mreže ni dokazano čitljiv zgolj zato, ker program uporablja merjenje. Minimalna velikost merilnika in gostote 3–6 zahtevajo pregled z dejanskimi napisi. Vseh zaslonov drugih modulov ta začetni vizualni preizkus ne pokriva. Preostale ugotovitve se ne označijo kot zaključene brez dokazov.

Zasebni zajemi in evidence naprav ostanejo v ignorirani mapi `build/`. Ključev, PIN-ov, pacientovih fotografij in zasebnega kataloga ni v tem poročilu ali razvojnih commitih.

## Fizična meritev govora 986

SM-X306B, isti lokalni HVALA, premor 0 ms, medijska glasnost 0: prvo predvajanje je zahtevalo 299 ms od zahteve do `MediaPlayer.start` in 608 ms do prve pozitivne pozicije. Naslednjih pet ponovitev: start 135/126/130/127/146 ms (mediana 130, P95 po najbližjem rangu 146); prva pozitivna pozicija 419/415/412/411/442 ms (mediana 415, P95 442). To so programski dogodki iste fraze, **ne čas od dotika do slišnega zvoka**, poslušanje ali 30 različnih vzorcev P6. Cilj pod 300 ms ni potrjen.

Prva tablica in telefon ostajata na 932; skupna OTA ostaja 938. Radio ostaja utišan po uporabnikovi zahtevi. Originalna povečava pisave 2,0 je ohranjena, prikaz vrnjen na slovenščino. Celovita zasebna baza ni bila izvožena ali primerjana.

## Naslednji dokazani izrez: radio

`RadioStationStore` je pred prikazom rezal vrstici na 12 znakov. Samodejni napis Radio Antena je zato izgubil konec imena že v podatkovni poti. Pripravljen popravek odstrani rezanje pri normalizaciji novih vnosov in za prikaz prepozna natančno staro izpeljavo iz še ohranjenega imena. Ostali osebni napisi ostanejo veljavni. Prikaz ne zapisuje datoteke in ne spreminja postaj/položajev/URL. Dvanajst testov dejanskega čistega razreda uspe za SL/UK, stare izpeljave in osebne napise. Sprememba je vključena v 988/990; fizično in v emulatorju so celi napisi preverjeni.

Razširjena UI zagona 49077243444 in 49078118477 nista uspela zaradi napak testnega postopka: manjkajoča neobvezna datoteka nastavitev ter napačna domneva, da nastavitev 3×3 spreminja zaščiteno glavno mrežo 25 ikon. Popravek uporablja obstoječi predogled klicne mreže za 3/4/6; osnovna mreža ostane 5×5. Zagon 49078793397 je uspel. Vizualno pregledana tudi UK mreža 6×6 pri 2,0 in vse tri akcije poročila; napisi so celi in ločeni od slik. Nobeden od neuspelih zagonov ni označen VERIFIED.

## Zaključeni izrez 988/990 in nadaljevanje 992

Podpisana 990 / 11178 iz `e6b2007cb29f63c63718bf5315c64cee84ce946d`: [gradnja 49082167139](https://github.com/trsavecdusan-wq/rehab2/actions/runs/49082167139), [UI 49082466522](https://github.com/trsavecdusan-wq/rehab2/actions/runs/49082466522), oba SUCCESS. APK SHA-256 `50f7e3ca1e562c5c13d83654bba0adb9b8320bcc27af94a7d5538fa114e05159`; certifikat SHA-256 `b253edef6ab6de917e70961c65d4d8b3cbc4727cbab109c6e9319e521583c51b`.

- Emulator: nadgradnja sintetičnega profila ohrani UUID, zasebno datoteko in kontakt; VIDEO izbirnik ostane dostopen. Radio vsebuje celo izpeljano ime in nespremenjen osebni napis. Učenje, igre, izbira spomina in prazna glasba imajo delujoč izhod v SL/UK pri povečavi 1,0/2,0. Datoteka radia je nespremenjena. Aktivnost igre ni bila začeta; to ni ponovitev celotnih funkcionalnih testov.
- Vizualno: pregledani UK učenje/radio/prazna glasba in SL izbira spomina pri 2,0. Tipke imajo vidne razmike, cele napise in dosegljiv izhod. Pri učnih odgovorih ostane velikost črk pomensko nespremenjena.
- Fizično SM-X306B: namestitev 988 → 990 z istim podpisom; 1051 zunanjih datotek pred/po ima enake vsebine, nobena ni dodana ali odstranjena. Glavna mreža ima iste ID-je, napise, opise in meje. Učenje 990 ima vidne razmike med tipkami. Vsi trije premori so po nadgradnji 0 ms. SL je obnovljen, font 2,0 ohranjen, radio/medijska glasnost ostajata 0. Zasebna baza ni celovito primerjana.
- Testni 988 UI 49081495811 je odpovedal, ker sintetični radio še ni imel mape za uvoz. Popravek ustvari mapo z lastništvom testne aplikacije; 990 UI uspe. 49081010461 je bil preklican pred testom, ker podpisana gradnja še ni bila končana. Nista uspešna testa aplikacije.

Pri fizičnem pregledu 990 je bilo ugotovljeno, da trije polni izbirniki pokažejo le vrednosti, ker njihov opis obstaja samo kot hint. **992 / 11180** ohrani obstoječe prevedene opise vidne skupaj z vrednostjo in odstrani dvovrstično omejitev, da pri veliki pisavi opis ni odrezan. Isti dialogi, ključi in vrednosti ostanejo. Podpisana gradnja [49083808258](https://github.com/trsavecdusan-wq/rehab2/actions/runs/49083808258) je uspela. Prvi poskus opravila build-debug je odpovedal pri prenosu knjižnic Maven (HTTP 429); ponovitev samo neuspešnega opravila je uspela. Podpisano opravilo je uspelo že prvič. [UI 49083825867](https://github.com/trsavecdusan-wq/rehab2/actions/runs/49083825867) je SUCCESS: nadgradnja sintetičnega profila, dejanski razred oblikovanja, SL/UK in povečave pisave, mreže 3–6, podikone, tri nastavitve premorov 0/100 ms ter ponovni zagon in dolgo poročilo. Preveri tudi stalno prisoten opis izbirnikov.

992 je nameščena samo na SM-X306B z istim certifikatom; vseh 1051 pregledanih zunanjih datotek in dejanska glavna mreža ostanejo enaki. Fizično so vsi trije opisi in vrednosti 0 ms vidni v SL in UK pri povečavi pisave 2,0. Po preverjanju je obnovljena slovenščina in odprta glavna mreža. APK SHA-256 `139b0b1ef5fe1288867346787dd75bf87ca3b240b42f5bb83d55649449148969`.

## Preostali sprejem P3

- Pregled preostalih zaslonov galerije, klicev in obnove ter primerjava pred/po v obeh jezikih. Dokazov P2 za ogledalo ne nadomeščamo z novimi nepotrebnimi ponovitvami.
- Skrajno dolgi osebni napisi, ozko diagnostično okno ter aktivna/neaktivna stanja vseh skupnih kontrol. Uspešen preizkus izbranih napisov ne zagotavlja čitljivosti poljubne vsebine.
- Opaženo večkratno pripenjanje poslušalca glavne mreže ob spremembi gostote ostaja predmet ločenega pregleda; ni dokazan vzrok uporabnikove zvočne zakasnitve.
- Dejanski čas od dotika do slišnega zvoka in slušni sprejem ostajata P6; vrednosti programske meritve zgoraj ne potrjujejo cilja P95 pod 300 ms.

Bralni ADB monitor v6 se nadaljuje. Ob 09:02 je imel približno 4,15 ure, 492 vzorcev, 474 uspešnih, 18 izgub in 18 obnovitev ter eno vrzel. To ni dokaz 24-urne neprekinjene stabilnosti.

## Nepričakovani prehod med fizičnim pregledom – odprta diagnoza

Med fizičnim preverjanjem se je nekajkrat zaprl izbirnik jezika; po enem odpiranju MainActivity je bila v ospredju MusicActivity. Uporabnik je izrecno potrdil, da se tablice ne dotika. Vzrok ni dokazan in navigacija ni bila naključno spremenjena.

Nadzorovano branje: 20 sekund `getevent` ni zaznalo vhodnih dogodkov; pet bralnih zajemov je ohranilo MainActivity. Pri dodatnem 30-sekundnem opazovanju je bil izbirnik jezika odprt v vseh šestih vzorcih, brez fizičnih vhodnih dogodkov. To ni dokaz odprave napake. Obnovljeni so slovenščina, glavni komunikator in prva stran shranjenih radijskih postaj. Postaje in glasnost niso spremenjene.

Lokalna primerjava pred/po je `build/p3-visual-review/primerjava.html`. Vsebuje zasebne zajeme tablice in ostaja izključena iz Gita.

## Dodatni pregled galerije, obnove in klicne diagnostike

Podpisana 992, [UI 49088260567](https://github.com/trsavecdusan-wq/rehab2/actions/runs/49088260567): SUCCESS. SL/UK × pisava 1,0/1,3/1,45/2,0; galerijski seznam in prikaz slike, šest dosegljivih obnovitvenih akcij ter štiri kontrole klicne diagnostike. Sintetična izvirna slika, UUID in kontrolni podatki nadgradnje so ohranjeni. Akcije obnove niso izvedene; neposredni zagoni aktivnosti v izoliranem emulatorju ne potrjujejo skrbniškega vstopa. Prvi zagon 49087755632 je odpovedal zaradi napačnega pričakovanja testa, da Android Nazaj zapre obnovo tudi v kiosku. Test je popravljen, kiosk ni spremenjen.

Vizualno pregledani zajemi 992: galerija UK 2,0, klicna diagnostika UK 2,0 in SL 1,0, obnova UK 2,0 in SL 1,0. Gumbi in naslovi pregledanih zaslonov niso odrezani, obnova omogoča pomik do zadnje akcije. Vendar obnova/diagnostika še uporabljata stare sistemske tipke in neenotno tipografijo, diagnostika se odpre ležeče. To ostaja konkretno delo P3, ne celovit zaključek. Testna galerijska slika je bila le 3×2 pike; Androidovo pomanjšanje ustvari skoraj enobarven prikaz. Ta zagon **ne potrjuje razmerja fotografije**. Za naslednji zagon je pripravljen sintetični vzorec 600×400; izvirniki pacientke se ne uporabljajo.

Fizična SM-X306B, 992, pisava 2,0: galerijski seznam SL/UK prikazuje celoten naslov, lokaliziran datum in NAZAJ. Obstoječa fotografija ni spreminjana ali ponovno posneta; po pregledu je obnovljena slovenščina. Prva tablica in telefon nista bila spremenjena. Prejšnji fizični rezultat fotografije P2 ostaja ločen dokaz.

**994 / 11182 – VERIFIED v navedenem obsegu:** oba zaslona uporabljata skupne tipke, barve, razmike in pisavo RehabDesign. Diagnostika ostaja pokončna, njen NAZAJ je zunaj drsnega poročila; ostale akcije se pomikajo skupaj z vsebino. Pri obnovi je tehnični izpis ločen z manjšo enoprostorsko pisavo. Varnostni vstopi, izolacija modulov, ponovni zagon, OTA in kiosk logika so nespremenjeni. Emulator dodatno preveri diagnostiko pri širini 360 dp in pisavi 2,0.

- [Android 49089808364](https://github.com/trsavecdusan-wq/rehab2/actions/runs/49089808364): SUCCESS, 177 strežniških in 53 centralnih jezikovnih testov. Prvo podpisano opravilo je odpovedalo pred kompilacijo zaradi nerazrešenih prenosov odvisnosti Maven; ponovitev samo neuspešnega opravila uspe. V tem zagonu ne trdimo dokazane HTTP 429 napake. Lokalna kompilacija Kotlin uspe; lokalni `testDebugUnitTest` vrne NO_SOURCE in ni dokaz izvedenega JVM nabora.
- [UI površin 49089862792](https://github.com/trsavecdusan-wq/rehab2/actions/runs/49089862792): SUCCESS, SL/UK pri 1,0/1,3/1,45/2,0, šest obnovitvenih akcij, štiri diagnostične kontrole, fiksni izhod na ozkem pokončnem zaslonu. Galerija uporablja nov sintetični vzorec 600×400; vizualni pregled SL 2,0 potrdi 3:2, šest kvadratnih polj in celotno sliko. Pregledani tudi obnova UK 2,0, kompaktna diagnostika SL/UK 2,0. Sintetična izvirna datoteka in UUID ostaneta.
- [UI modulov 49090855478](https://github.com/trsavecdusan-wq/rehab2/actions/runs/49090855478): SUCCESS, prej manjkajoči povečavi 1,3/1,45 v SL/UK za radio, učenje, izbiro igre in prazno glasbo. Vizualno pregledani UK učenje 1,45, SL izbira igre 1,3 ter UK prazna glasba 1,45; brez vidnih izrezov. To ni funkcionalni sprejem vseh iger.
- Vir APK `a6cf49ae988ffcc80f005023b061e2b5fadb7c9f`; SHA-256 `b45ca2bc2689e3f071caf772904f7db60c7798e5bf53e0aa1b875db7f65ceba1`; certifikat SHA-256 `b253edef6ab6de917e70961c65d4d8b3cbc4727cbab109c6e9319e521583c51b`. Podpis preverjen, isti application ID, brez debug zastavice.
- Fizična SM-X306B: namestitev 992 → 994, 1051 dostopnih zunanjih datotek bajtno enakih po SHA-256, glavna mreža enaka. Obstoječi zaščiteni poti do obnove in klicne diagnostike sta uspešno prehojeni; Obnova SL in diagnostika SL/UK pri 2,0 sta vizualno pregledani; NAZAJ diagnostike v obeh jezikih vrne klicne nastavitve. Prvi ukrajinski poskus orodja se ustavi na delno vidnem gumbu; po pravilnem pomiku uspe, brez spremembe prijave v APK. Na koncu je obnovljena slovenščina in odprta glavna mreža; pisava ostane 2,0, dejanska medijska glasnost prek AudioService je 0/15 (stari ključ settings volume_music ni zanesljiv prikaz aktivnega izhoda). Izvoz, kopiranje in obnovitvene spremembe niso izvedeni. To ni primerjava celotne zasebne baze. Prva tablica in telefon se ne nadgrajujeta, skupni OTA se ne spreminja.

Tehnični dnevnik druge tablice ob 09:59:23.866 (13. 12. 2026, pred namestitvijo 994) zabeleži START MusicActivity iz UID aplikacije. Dokaz ostane lokalno v `build/p3-994-physical/navigation-before-install.log`. To loči zagon od neposrednega ADB ukaza, ne potrdi pa izvora dotika, poslušalca ali življenjskega cikla; napaka ostaja nepojasnjena.

Med fizičnim pregledom se je znova zaprl izbirnik jezika; sveže preverjanje cilja je ustavilo dotik. Opaženi so tudi generični napisi RADIO, ki se po ponovnem zagonu vrnejo v shranjena imena. Vzrok teh pojavov ni ugotovljen in ni popravljen s to grafično spremembo.

Bralni monitor v6 ob 10:27: 5,56 ure, 661 vzorcev, 643 dosegljivih, 18 izgub in 18 obnovitev ter ena vrzel. Nadaljuje se; 24-urno spremljanje še ni zaključeno. Na drugi tablici diagnostika kaže, da dovoljenje za mikrofon ni dano; dovoljenja nismo spreminjali, fizičnega videoklica s to gradnjo nismo izvajali.

## Lokalno orodje za preverjanje vidnosti – 13. 12.

Med ukrajinskim fizičnim pregledom so bili opaženi skriti elementi z obrnjenimi mejami, npr. `[48,414][1152,-911]`. Lokalni `rehab_development_access.py` je prej bral le števke in izgubil negativni predznak; tak skriti cilj je zato lahko napačno prestal preverjanje vidnosti. Parser zdaj zahteva celotno obliko koordinat, ohrani predznak in zavrne obrnjene, prazne ali zunanje meje. Ista kontrola velja za polje prijave. Popravljena sta tudi zasebna fizična pomočnika, ki nista del APK.

Sedem regresijskih testov uspe, vključno z dokazom, da neveljaven svež cilj nikoli ne sproži vnosa. Fizični zaščiteni vstop v nastavitve na SM-X306B s popravljenim orodjem uspe, varnostne nastavitve niso spremenjene. To je dokazana napaka razvojnega orodja, **ne dokaz vzroka vseh nepričakovanih prehodov v Glasbo**. Brez korelacije konkretnega dogodka ne trdimo, da je uporabnikova napaka odpravljena.

## Preostale telefonske povečave in risanje

**FAILED_TEST 49093912024, podpisana 994:** pri 360 dp in pisavi 2,0 dolgo sintetično ime in obvestilo brez povezave potisneta primarno klicno akcijo iz vidnega območja. Zajem SL 2,0 potrdi težavo; UK 1,45 pokaže tudi tesen spodnji rob gumba. Šestbarvni vzorec se dejansko izriše z ohranjenim razmerjem. Prejšnji zagon 49093287227 je bil preklican zaradi napačnega testnega vzorca 600×400, ki presega namerno omejitev portreta 256 pik; popravljeni vzorec je 240×160. Produkcijska omejitev ni odstranjena.

Kandidat 996 / 11184 (`390c83b2`) prestavi klicno akcijo v stalno spodnje območje, vsebina identitete/statusa ostane pomična. Nastavitve, aktivni medijski zaslon in klicni protokol niso spremenjeni. Test dodatno zahteva enak položaj gumba pred/po pomiku statusa. Lokalni Kotlin uspe v 1 min 13 s; podpisani CI 49095121738 in telefonski test 49095213134 uspeta. Certifikat je isti kot pri 994, APK SHA-256 bf62c1a5379859f0ab0b238ec9a91a87251587c9fadcff49768e97cc6f43a875. Vizualno pregledana SL/UK pri 2,0: gumb je v celoti viden. Prvi test pomika je uporabljal samo prisotnost statusa v XML; zajem ni dokazoval dejanskega pomika. Zaostren test 49096592091 uspe: dejanski pomik pri vseh štirih povečavah v SL/UK. Vizualno pregledana UK po pomiku pri 2,0 (celotno obvestilo in klicna akcija) ter SL začetni zaslon pri 1,3. Telefona ne nadgrajujemo.

**VERIFIED, omejen obseg risanja:** [UI 49094679193](https://github.com/trsavecdusan-wq/rehab2/actions/runs/49094679193), podpisana 994, SL/UK × pisava 1,0/1,3/1,45/2,0. Zaščiten vklop, nespremenjena glavna mreža/UUID, izbira, prosto platno, premor, nadaljevanje in zaključek. Vsi preverjeni gumbi so znotraj vsebine, prazna undo/redo sta neaktivna, platno se ne sesede. Vizualno pregledana UK platno 2,0 in SL izbira 2,0: brez prekrivanja ali odrezanih napisov. To ni ponovitev funkcionalnega preizkusa črt, vseh motivov ali fizična uporaba risanja. Zaslon še uporablja stare sistemske tipke in tipografijo; uskladitev s centralnim RehabDesign ostaja nedokončana naloga P3.

## Preostanek do celovitega sprejema P3

Ta seznam preprečuje zamenjavo uspešne kompilacije ali posameznega testnega scenarija s celovitim vizualnim sprejemom. Zaključene kontrole se ne ponavljajo brez spremembe njihove kode ali nove napake.

| Skupina | Že dokazano | Preostalo |
|---|---|---|
| DOM, podikone | Skupni merilnik, mreže 3–6 v dokumentiranem obsegu; fizična DOM/BOLI ME SL/UK pri 2,0 | Dolgi osebni napisi v dejanski postavitvi; celotne podikone pri vmesnih povečavah |
| Navigacija, radio, vstopi modulov | SL/UK pri vseh štirih povečavah; shranjena imena nespremenjena | Nepojasnjeni prehodi v Glasbo in zapiranje izbirnika potrebujejo korelirano sled, ne grafičnega ugibanja |
| Nastavitve | Glavni vhodi, premori govora in številni zaščiteni prehodi | Pregled preostalih strani nastavitev po vsebinskih skupinah in dolgih osebnih vrednosti |
| Učenje in igre | Vhodi, izbira, izhod in prostovoljni začetek v dokumentiranih scenarijih | Vizualna matrika dejanskih aktivnosti, pomoči in rezultatov; vstopni meni ni celotna igra |
| Risanje | 998: skupni slog RehabDesign, SL/UK × 4 povečave: izbira/prosto platno/premor/zaključek, različna neaktivna stanja | Drugi motivi in stanja; fizični pregled |
| Glasba | Prazni in napolnjeni seznam SL/UK × 4 povečave; dolgi naslovi in dosegljive kontrole na 998 | Preostala uskladitev besedil/ozadja s centralnim slogom; nepovezana navigacijska napaka je še odprta |
| Galerija | Seznam/fotografija SL/UK × 4 povečave; razmerje slike pregledano; fizični seznam | Preostale osebne dolge vrednosti, če se pojavijo; ohraniti ločen dokaz fotografije P2 |
| Obnova, diagnostika klicev | Skupni slog, SL/UK × 4 povečave, fiksni izhod; fizični zaščiteni vstopi v navedenem obsegu | Ne trditi, da so bile na pacientovem profilu izvedene obnovitvene spremembe |
| Telefonski domači zaslon | 996 odpravi dokazano skrito klicno akcijo; vse štiri povečave uspejo | Zaostren test dejanskega pomika pri vseh štirih povečavah je preverjen; fizičnega telefona po zadnjem navodilu ne nadgrajevati |
| Aktivni videoklic | Predhodni funkcionalni dokazi ostanejo ločeni | Vizualna matrika aktivnega/prihodnega/končanega klica pri dogovorjenih povečavah; nov živi klic ni bil izveden |

P3 ostaja IN_PROGRESS. Zbirka Soča je lahko lokalno pripravljena in pregledovana, aktivacija P5 ter P6 pa sledita dogovorjenemu vrstnemu redu.


## 998 – skupni slog risanja in neaktivnih tipk

Podpisana gradnja [49097991646](https://github.com/trsavecdusan-wq/rehab2/actions/runs/49097991646) uspe, različica 1.2.998 / 11186, vir `1da00e5e`. Certifikat ostaja `b253edef6ab6de917e70961c65d4d8b3cbc4727cbab109c6e9319e521583c51b`; SHA-256 APK `f4f05e590b27b2a78317c623e24a315bc990efae5889828df74d0e5f669a6cdf`.

[UI risanja 49098016949](https://github.com/trsavecdusan-wq/rehab2/actions/runs/49098016949) uspe: dejanski nameščeni razredi centralnega sloga, obnovitev barve po vklopu tipke, SL/UK pri 1,0/1,3/1,45/2,0, zaščiten vklop v sintetičnem profilu, nespremenjena mreža/UUID, izbira/prosto platno/premor/nadaljevanje/zaključek. Vizualno pregledana UK platno in SL izbira pri 2,0: besede cele, tipke v dosegljivem območju, neaktivna Razveljavi/Ponovi vidno ločena. Risalni podatki in potek aktivnosti niso spreminjani. To ni test vseh motivov ali fizična potrditev risanja.

Regresija skupnih zaslonov 49098019328 je uspešna: galerija, obnova in diagnostika SL/UK pri vseh štirih povečavah ter kompaktna diagnostika 360 dp pri 2,0. Vizualno pregledana UK obnova pri 2,0. Dodatni test napolnjene glasbe 49099093883 je uspešen. Glasbeni test uporablja dolgo sintetično ime SL/UK ter tiho WAV-datoteko; ne meri kakovosti govora. 998 je fizično nameščena samo na SM-X306B. Dokazila so lokalno v `build/p3-drawing-998` in `build/p3-998-signed`; brez javne OTA objave.


Fizično na SM-X306B (Android 16): nadgradnja 994 → 998 z istim certifikatom uspe. Primerjava po zaključeni zajemni seji potrdi vseh 1051 zunanjih datotek z enakimi SHA-256 in enako glavno mrežo (ID/napis/opis/meje). Prvi lokalni primerjalni zagon je pomotoma stekel pred zaključkom zajema in je zavrnil nepopolnih 915 vrstic; po končanem zajemu je 1051/1051 enakih. To ni bila ugotovljena izguba datotek. Celotne zasebne baze ne označujemo kot primerjane.

Zaščiteni vstop prek obstoječih nastavitev v obnovitveni zaslon uspe; SL pri 2,0 je vizualno pregledana. Nobena obnovitvena akcija, izvoz ali sprememba nastavitev ni sprožena. Običajni NAZAJ vrne prek nastavitev na MainActivity. Zvočnik ostaja STREAM_MUSIC 0/15. Risalna aktivnost na pacientovem profilu ni ustvarjena; njeno risanje je preverjeno na sintetičnem emulatorju. Prva tablica in telefon nista nadgrajena, skupni OTA ni spremenjen.


[Glasba 49099093883](https://github.com/trsavecdusan-wq/rehab2/actions/runs/49099093883) uspe na istem podpisanem APK 998 brez produkcijskih sprememb. SL/UK pri 1,0/1,3/1,45/2,0, dolg sintetični naslov v obeh pisavah, nameren začetek/premor, dostopne kontrole in izhod, nespremenjeni UUID/izvirna testna datoteka. Vizualno pregledana SL knjižnica in UK predvajalnik pri 2,0: celoten naslov, brez odrezanih besed ali prekrivanja. V pregledanem 800 dp profilu so kontrole dosegljive brez pomika; pomočnik bi pomikal le, če bi bilo potrebno. Zato to ni dokaz izvedenega pomika ali majhnega zaslona. Tiha WAV-datoteka ni test zaznane zvočne kakovosti. Besedila/status/ozadje glasbe še niso vsa vezana na centralne barve, čeprav tipke so; P3 ostaja IN_PROGRESS.


## 1000 – dejanske aktivnosti in centralni slog

Podpisana 49139019046 (vir 75914369) in fizična nadgradnja SM-X306B uspeta. APK SHA-256 d38c9e9aa8c05b86d797a567a653ce2eb113d04fefe9d2b0a190639320e6c47d, certifikat isti; 1051 zunanjih datotek in DOM ohranjeni. Prvi zajem po namestitvi ni uspel, ponovitev instrumentacije uspe. Brez javnega OTA ali nadgradnje drugih naprav.

- Igre 49139064422 / 49139067699: spomin, kocke, mehurčki, metulj, razvrščanje, vrt in kava; nameren začetek, pomoč, premor/nadaljevanje/izhod; SL/UK × 1,0/1,3/1,45/2,0. Fotografska igra in končni rezultati niso pokriti.
- Glasba 49139070984: centralna besedila/ozadje, dolg naslov in kontrole pri vseh štirih povečavah SL/UK. Tiha WAV ne dokazuje kakovosti zvoka.
- Učenje 49139813082 / 49139816581: SL/UK × štiri povečave, predmeti/ista slika, tri namerne izbire, pomoč, premor/nadaljevanje in končni rezultat. Jezik navodil ostaja SL po ločeni nastavitvi učnega profila; to ni samodejen prevod navodil ob menjavi menija.
- Vizualno pregledani UK pri 2,0: dolg glasbeni naslov, aktivno učenje in rezultat ter pomoč razvrščanja; cele kontrole brez vidnega prekrivanja. Drugi načini učenja/rezultati terapevta ostajajo odprti.
- Nova ozka NAV sled: izbirnik odprt 18:35:41, preklican/zaprt 18:36:03 brez spremembe konfiguracije. Poznejše 90-sekundno opazovanje dotika/peresa brez dogodkov ne pojasni preklica. Vzrok ni potrjen; brez naključne spremembe navigacije.

P3 IN_PROGRESS; zadnji zapis dopolnjuje zgornjo zgodovinsko matriko, ne pomeni zaključka vseh zaslonov.


## 1002 – osebni napisi in zaključene aktivnosti

Podpisana 49142905193 uspe. Igre 49142930659/49142934113, učenje 49142937572/49142940697, osebni napisi 49143562844 in fotografije 49143747177/49143749934: SUCCESS. Vsi navedeni sklopi SL/UK pri štirih povečavah. Novi testi zaščitenih dolgih napisov preverijo dejansko DOM in BOLI ME ter bajtno ohranitev sintetičnega kataloga. Spomin dokonča oba para (2 poskusa, 0 različnih parov), sestavljanka oba dela, spomini dovolijo preskok in dosegljiv rezultat. Fotografija je sintetična in njena kontrolna vsota ostane enaka. Učni način ostaja predmeti/ista slika, ne vsi načini.

Vizualno pregledani 1002: DOM UK in BOLI ME SL pri 2,0, rezultat spomina UK pri 2,0 in pomoč fotografske sestavljanke UK pri 2,0. Napisi niso odrezani, kartice in kontrole niso prekrivne. V posnetku BOLI ME je začasno opozorilo o nedosegljivem govoru (izolirani emulator brez omrežja), zato ne trdimo slušne preveritve. Sistemska statusna vrstica pri 2,0 ostaja zunaj grafičnega obsega aplikacije.

Konkreten popravek za 1004: slike delov sestavljanke so bile omejene na 64 dp, prazna vrstica Button pa je pri veliki pisavi porabila dodaten prostor. RehabDesign.pictureAction veže sliko na izmerjeno širino kartice in 128 dp višine brez prazne besedilne vrstice. Ohrani dostopnost, zaščito dotikov in razmerje izvirne fotografije. Lokalna kompilacija uspe; instrumentacijski test preveri več širin in povečav, vizualni ponovitvi fotografskih aktivnosti še sledita. To ni sprememba poteka igre.


1004: podpisana 49145681250 in fotografska UI 49145729896/49145740941 uspejo. Pregledana UK pomoč sestavljanke pri 2,0 potrdi večje sorazmerne dele in cele kontrole. 1006: podpisana 49147171613 uspe, prvi klicni matriki 49147183877/49147189469 pa ne: pomožni uiautomator dump se konča s 137. To ni dokaz napake klicne povezave. Izolirani test zdaj bere izmerjene meje dejanskih Androidovih tipk in DOM ter zajame zaslon; ločeni VM za zajem drevesa ni potreben. Ponovitev je zahtevana.


## Klicni pregled 1006 in priprava 1008

Telefonski pregled 49148730681 uspe: dejanski native IncomingCallPanel in spletni klicni zaslon, SL/UK × 1/1,3/1,45/2, pri 360 dp. Pregledana zajema dohodnega in povezanega klica UK pri 2,0: sprejem/zavrnitev sta vidna, dolgi podatki sogovornika se pomikajo, glavno in malo video okno ohranita razmerje, KONČAJ KLIC je dosegljiv. Barvna slika je sintetična; test nima omrežja ali dovoljenj za kamero/mikrofon in ne potrjuje žive povezave ali zvoka.

Tablični 49148733540 ni uspel pri izhodu, ker je med prvim merjenjem (1920×1092) in naslednjim zajemom (1200×1812) nastala sprememba orientacije. Stara koordinata gumba ni več veljala. Pripomoček zdaj zahteva portrait, čaka na pokončne mere in po pomiku pred dotikom znova bere dejanske meje. Nova ponovitev teče skupaj s preizkusom obnovitve 58 poti v 1008.

Dodani so še preostali predstavitveni primeri učenja (črke/beseda–slika, barve/slika–beseda, zaporedje, dnevi, datum, ura) pri 2,0 SL/UK. Ti niso ponovitev že uspešne naloge predmeti/ista slika. Rezultati še sledijo.


1008: tablični klicni pregled 49150604471 in šest dodatnih oblik učenja 49151166597 uspe. Vizualno pregledana UK datum/pomoč in dnevi pri 2,0: cele kontrole in števila, brez vidnega odrezovanja. Učni jezik SL je ločen od UK menijev. Nadomestni portret je povečana majhna sistemska slika; 1010 jo zamenja s centralnim sorazmernim izrisom. Živa kamera/zvok s tem nista preverjena.


## 1010/1012 – končna grafika poročil

Klicni pregled 1010 49153820674 uspe, pregledan UK dohodni zaslon pri 2,0: vektorski nadomestni portret je sorazmeren in oster, stalni akciji sta celi. Izhodiščni terapevtski/PDF UI 49154408521 uspe. 1012 49154669349 je podpisano zgrajena; skupni slog terapije in razpored PDF akcij se ciljno preverjata v 49155284359. To ni test vsebine vseh poročil ali novega živega klica. Fizična ponovitev 1012 še ni opravljena.
