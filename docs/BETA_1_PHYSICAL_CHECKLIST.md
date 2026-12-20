# BETA 1 · fizični sprejem

Za 1098 uporabi [postopek štirih naprav](BETA_1_HANDOFF_1098.md) in [88 zahtev](BETA_1_PHYSICAL_88.csv). Spodnji postopek je zgodovinska osnova za prve tri naprave. Xiaomi je ločen in vedno brez USB.

## Prvotni sprejem na treh napravah

Stanje je NEIZVEDENO. Ta seznam se uporabi v poznejši, ločeno odobreni fazi. Nobena točka ne dovoljuje namestitve, spremembe produkcije, javnega OTA, uporabe dejanskega profila ali klica tretji osebi. Dokaze o posamezni funkciji poveži z ID v registru in točnim commitom. Dokaz iz prejšnje različice ostane zgodovinski.

## Pred prvim posegom

- [ ] Potrjen varen računalnik, dovoljenje za fizični test, tri testne identitete in ločeno testno okolje. Zabeleži različico Androida, model, paket, izvorno različico in lokalno potrdi serijsko številko. V javno poročilo ne vnašaj identifikatorjev naprav.
- [ ] Za vsako napravo posebej preveri podpis in višjo sodo kodo kandidata iz določenega commita. Zagotovi ustrezno podpisano povrnitev izvorne različice. Lihi APK sme uporabiti le ločeno odobrena obnova.
- [ ] Zahtevaj veljavno skrbniško sejo. Ob manjkajočem dostopu, neznanih datotekah, izgubljenem ključu ali neuspelem preverjanju kopije zadrži samo to napravo. Brez novega sistemskega zaklepa, izvoza PIN-a ali obvoda.
- [ ] Preveri svežo šifrirano kopijo in pripravo obnove. Popiši drevo z vsemi povezavami, slike, glasove, jezike, kontakte, nastavitve, učne rezultate in statistiko. Preveri zunanji pomnilnik. Obnovi celoten sintetični profil na drugi testni napravi, primerjaj vsako datoteko in simuliraj prekinitev pred in po objavi ter pomanjkanje prostora. Ob katerikoli razliki ustavi nadgradnjo.
- [ ] Pred prvim prenosom primerjaj oba sveža popisa. Nobena tablica nima prednosti. Potrebna je potrjena skupna osnova. Vsaka sprememba po pregledu razveljavi zadevno odobritev.

## Vrstni red in dokaz

### Obvezno zaporedje za tri naprave

Uporabi [predlogo vhodov](BETA_1_PRIVATE_INPUTS_1094.json) in [prazni seznam 60 zahtev](BETA_1_PHYSICAL_60.csv). Delaj samo v zasebni kopiji. Obstoječi dokazi veljajo le za isto različico, enak obseg in enake pogoje. Za isti dokaz v več vrsticah uporabi sklic. Ne ponavljaj postopka samo zaradi nove vrstice.

1. **Popis vseh treh pred posegom.** Po varnostni odobritvi najprej celoten seznam ADB, nato posamezno SM-X306B, VOG-L29, SM-T575 z izrecnim naslovom naprave. Identiteta in aktivni profil, vloga, Android, namestitveni paketi, podpis, SHA-256, različici, RAM in prostor, zaščitena seja ter ločena povezava USB. Nobenega PIN-a v dokazila. Na SM-T575 je bil zadnjič dokumentiran začetni lastniški korak. Ujemanje stare kopije tega koraka ne nadomesti.
2. **Ločene kopije pred nadgradnjo.** V istem vrstnem redu za vsako upravičeno napravo pripravi svojo kopijo, ključ, dokaz branja in varno ločeno obnovo. Izvedi primerjavo pred in po obnovi. Prepovedani so poskusi odpovedi na izvirnikih. Ovirano napravo označi z razlogom. Pred katerokoli redno namestitvijo končaj pregled kopij vseh dostopnih naprav. Če se podatki vmes spremenijo, za prizadeto napravo obnovi dokaz.
3. **Namestitev po eni napravi.** Najprej SM-X306B. Po preverjenem zagonu, mreži, NE, govoru, zaščiti in primerjavi podatkov sledi VOG-L29, kjer posebej ohrani vlogo, stike in obstoječo povezavo. SM-T575 zadnja. Po vsaki preveri identiteto paketa, 11282, certifikat, primerjavo kopije ter stanje po ponovnem zagonu. Ob lokalni oviri nadaljuj le z neodvisno varno napravo. Ob skupni napaki podpisa, migracije ali izgube podatkov zadrži vse prizadete namestitve. Nikoli ne odstrani obstoječe aplikacije.
4. **Primerjava in uskladitev.** Pred prvim prenosom zajemi nova popisa obeh tablic. Primerjaj tudi s predhodnim stanjem vsake. Počakaj na uporabnikovo potrditev konkretnega skupnega kataloga. Če potrditve ali varnega vpisa ni, prenos ostane zadržan. Nadaljuj neodvisne preizkuse na ločenih sintetičnih profilih. Telefon dobi samo podatke svoje vloge.
5. **Meritve.** Ločeno za oba jezika in ustrezne naprave zabeleži ponovitve, mediano, P95, vršni pomnilnik in energijo glede na enako dolgo osnovno meritev. Za zvok meri slišni začetek. Za AI20 uporabi [merila modela](BETA_1_PREPARATION_1094.md). Brez meritev ni samodejnega vklopa višjih ravni.
6. **Pregled vseh 60 vrstic.** Po vrstnem redu CSV vpiši fizično preverjeno, neuspešno, blokirano ali nepreverjeno. Pri neuporabljivi vlogi zapiši razlog. Vključi dokaze korakov 1–5, skupne preizkuse obeh smeri in izpada ene naprave. Telefon kliče osebo. Uporabi le odobreni Wi-Fi in sintetične identitete. Mobilno omrežje brez nove odobritve ostane nepreverjeno. Simuliran ponor ne dokazuje dejanske dostave pošte. Ustavi testno zajemanje in vrni obe tablici na glavno mrežo.
7. **Končna odločitev.** Zadnja vrstica S0.8 preverja vseh 59 preostalih. Odprta merila, manjkajoč fizični dokaz ali manjkajoča potrditev uporabnika zadržijo sprejem. Zapis odločitve ne pomeni dovoljenja za produkcijo ali OTA.

Nadgradi na mestu brez odstranitve ali brisanja. Po vsaki namestitvi ponovno preberi paket, podpis in različico, preveri hladen zagon, skrbniški dostop ter celoten prej zabeležen popis. Dokaz naj bo zasebni posnetek sintetične mreže in rezultat meritev brez osebnih podatkov. Ob napaki zavaruj obstoječe stanje in zabeleži ponovitev po popravku.

| Vrstni red in naprava | Prej in potem | Kopija in povrnitev | Namestitev | Funkcije in odprte napake |
|---|---|---|---|---|
| 1 · SM-X306B | neodčitano | nepreverjeno | čaka | brez novega dokaza |
| 2 · VOG-L29 | neodčitano | nepreverjeno | čaka | brez novega dokaza |
| 3 · SM-T575 | neodčitano | nepreverjeno | čaka | brez novega dokaza |

## Preizkusne poti

- [ ] Za vseh 60 vrstic uporabi še posamezno merilo v [razvojni matriki](../DEVELOPMENT_STATUS.md#beta55). Loči uspeh, napako, blokado in neizveden test. Pri napaki zapiši pričakovani in opaženi rezultat, popravek in ponovni test.
- [ ] AAC01–08 in S0.1–8. Zagon brez omrežja, 25 položajev, prvih pet stalnih, vse strani in globine, 58 poti, NE po eno raven. Preklop grafike samo v sintetičnem profilu. POMOČ in NUJNO brez dejanskega pošiljanja, govor in prekinitev, priklop napajanja, vrnitev na mrežo. Ne vklapljaj radia. Za odzivnost navedi število ponovitev, mediano in P95 dejansko slišnega začetka pri predpomnjenem govoru.
- [ ] SYNC01–06 in AI07–08. Potrjena pridružitev, zavrnjena napačna vloga, brez dostopa telefona do celotnega profila. Za vsako vrsto podatkov izvedi prvo → drugo in drugo → prvo, samodejno in ročno. Preveri obe spremembi brez povezave, ponovni zagon s čakalno vrsto, sočasni konflikt, izbris, ponovitev ter iztek in preklic med prenosom. Preizkusi novo tablico in zamenjavo profila. Primerjaj skupne izide, mejo ponastavitve ter neprenos lokalnih dovoljenj in poverilnic.
- [ ] CALL01–09. Samo odobren Wi-Fi. Telefon kliče sintetični profil, obe tablici zvonita. Sprejmi izmenično na vsaki in nato hkrati. Potrdi en medijski tok, eno poročilo ter konec zvonjenja na drugi. Vsaka tablica pokliče nazaj. Ponovi z eno nedosegljivo tablico, zavrnitvijo, prekinitvijo, menjavo povezljivosti, ozadjem in vrnitvijo iz TV. Mobilne podatke preveri ločeno po dovoljenju.
- [ ] Preizkusi celotno skupno igro DURAKA in učno dejavnost, izpad in vrnitev. V ločenih prostorih preveri en HVALA brez podvajanja, zaprtje slike, video in obnovo mikrofona tudi pri ročnem utišanju. Prepis izključen in vključen samo z ustreznim dovoljenjem.
- [ ] AI01–17. Na dveh umetnih profilih primerjaj učinek različnih izbir, priporočil in pomoči. Nič se ne izgovori brez izbire. Prekliči mikrofon in kamero tudi med obdelavo. Preveri statistiko brez mirovanja, stroškovne omejitve, dnevne predloge, pregled in izvoz ter zavrnitev. Zunanje generiranje samo po ločeni odobritvi na izmišljenem gradivu.
- [ ] MAIL01–04. V izoliranem testnem nabiralniku potrdi vsebino, čas, jezik in priloge za vsak termin. Ob ponovitvi po izpadu in pri dveh pošiljateljih pričakuj en prejem na naslov in termin. Preklic naslova mora ustaviti čakajočo dostavo.
- [ ] TV01–03. Preveri dovoljene vire, oba jezika, nedosegljiv vir in vrnitev po klicu. Brez nakupov in sprememb naročnin.
- [ ] Zaključi testne seje, preveri ustavitev zajema in vrni komunikator na glavno mrežo. Produkcijske pogoje in uporabnikov sprejem zapiši ločeno. S0.8 ostane odprt do izpolnitve pogojev.

## Dopolnitev iz PR 5

- [ ] AI01, AI12, S0.7. Z izmišljenim profilom in dovoljenim poskusnim gradivom ustavi zajem med oddajo kadra, prekliči dovoljenje, zamenjaj profil in ponovi v novi seji. V drugem profilu ne sme biti starega kadra, datoteke, prepisa ali predloga. Mimika nikoli ne sproži izbire ali govora.
- [ ] AI17, SYNC05. Po dveh dostavah enakega merjenega intervala mora ostati en čas. Enak ID z različnima časoma mora sprožiti pregled. Preveri oba vrstna reda dostave in ponoven zagon.
- [ ] AAC09. Preveri mreže s tesnimi razmiki in deljenimi motivi ter podobne izreze pri drugačni velikosti. Namig o podobnosti zahteva ročno presojo in nikoli ne izbere pomena. Pred potrditvijo preveri predogled in po prekinitvi primerjaj nespremenjeni katalog.
- [ ] CALL06 in SYNC04. Odpri starejši seznam med prihodom novega klica. Preveri, da ta ostane neprebran. Po preklicu povezave, izpadu in obnovi preveri ločitev vlog, profila in trajanje. Na drugi tablici ne sme nastati nova naloga za dostavo že obravnavanega poročila.
- [ ] AI16 in AI18. Na dveh straneh skupne vaje zabeleži poteze obeh udeležencev. Preveri pomoč, ponovni zagon, nadaljevanje stare partije in spremembo vloge. Le dejanski podatek o pacientovi igri v potrjeni vlogi sme spremeniti težavnost. Hitrost odziva je ne sme spremeniti.
- [ ] AI18 in CALL02. V okolici in med klicem izberi predlog. Ob preklicu izgovora, napaki, izteku ali menjavi profila preveri nič novih preferenc. Po uspešnem govoru pričakuj en dogodek samo ob namenskem dotiku v pacientovem načinu. Pozna ponovitev ne sme šteti dvakrat.

- [ ] AI18 in AI19. Predstavitve, pomočnik, samodejno predvajanje in skupna igra brez osebne atribucije ne utrjujejo izbir. Potrjeni osebni način jasno označi. Izvedi 100 potrjenih in 100 drugih dogodkov ter ločeno 100 SL in 100 UK preizkusov. Od začetka razvrščanja do vidne ponudbe izmeri P95 na vsaki tablici. Cilj je manj kot 500 ms. Razpoznavo meri posebej.
- [ ] AI20. Brez povezave preveri lokalno možnost. Prekliči med zahtevo, zamenjaj profil, ponovi po zagonu. Višji ravni ostajata izključeni do ločene odobritve in meritev virov.
- [ ] AAC09 in AAC10. Uporabi samo odobreno umetno gradivo. Izmeri 100 motivov, preveri izvirnike, korekcije, zavrnitev, prekinitve in razveljavitev. Preveri prostovoljno vadbo, preskok, premor in vrnitev. Preštej slikovne tarče in primerjaj statistiko SL ter UK.

### Dodatna merila po spremembi dovoljenj in uvoza

- [ ] AI02, S0.7 in CALL02. Uporabi dve izmišljeni identiteti in testni strežnik s podporo za `captureEpoch`. Med zagonom zvoka prekliči prepis pri sogovorniku. Ponovno dovoli prepis, nato vrni zakasnjeno staro vprašanje. Nobene stare kartice, govora ali osnutka. Klic ostane uporaben brez prepisa.
- [ ] MAIL01 in S0.7. Prekini omrežje med prevzemom in potrditvijo poročila. Prekliči pravico na drugi instanci. Po vrnitvi omrežja stare vsebine ni v testnem nabiralniku. Ob veljavnih pravicah in izklopu prepisa prejme testni nabiralnik en povzetek brez pogovora.
- [ ] AAC09. Preglej skupini 24 + 1 in ponovno odpri po prekinitvi. Uporabi enaka napisa na dveh različnih ID-jih, zavrni predlog in preveri obe govorni polji. V vsaki potrjeni skupini zabeleži število nespremenjenih, ročno popravljenih ter posebej zavrnjenih izrezov. Delež popravkov izračunaj le pri znanem številu potrjenih podob. Izvorna slika, mreža in stanje drugega profila ostanejo enaki.
- [ ] AI18 in AI19. Po uskladitvi istih dogodkov v različnem vrstnem redu primerjaj vrstni red predlogov med napravama v novi seji. Demonstracije ne smejo izriniti potrjenih izbir. Ponastavitev naj jih odstrani iz predvidevanja na obeh napravah in ohrani rezultate vaj.

### Dodatna preverjanja za učno sejo, osnutke in poročila

- [ ] AI05, AI06, S0.3. Uporabi dve sintetični identiteti, star preizkusni dnevnik in predloge v obeh jezikih. Primerjaj dostopno, skrito in manjkajočo ikono. Uredi, potrdi, zavrni in razveljavi. Prekini med potrditvijo serije, nato preveri ponovno odprtje in obnovo v drugo testno okolje. Noben nov predlog ne sme končati v stari datoteki ali vrsti za prenos.
- [ ] S0.7 in MAIL01. Prekini internet pred obdelavo poročila. Spremeni sintetično sliko, preklopi profil in preveri, da poročilo ne uporabi druge slike ali poti stare datoteke. Po ponovnem zagonu sme priti samo eno odobreno poročilo v preizkusni nabiralnik.
- [ ] AI18 in AAC10. Med pripravo naloge preklopi iz prikaza v pacienta ter nato obnovi isto vlogo. Preveri, da se prejšnji predlog ne vpiše v novo sejo. Ustavi ročno in vodeno vajo pri 2, 3 in 6 obstoječih izbirah. Po vrnitvi preveri cilj, vrstni red, največ tri možnosti, preskok brez napake in neodzivnost na pozen dotik prejšnje strani.
- [ ] AAC09. Poskusi križane vogale, perspektivo, dva sosednja predmeta, vrnitev na celoten list in vse štiri zasuke. Potrdi le kopijo za pregled. Dokler skupni katalog ni potrjen, se ne sme spremeniti nobena aktivna povezava.

## Dopolnitev po pregledu izvora in pravic

- [ ] AAC01, S0.1 in S0.4. Na vsaki tablici v obeh jezikih preveri POMOČ pri vidnem pasu in pri skritem pasu ob glasnosti, tudi med klicem. Preveri vseh šest sporočil, enkraten govor brez klica in vrnitev. Primerjaj 25 mest ter NE na vsaki globini. Pritisni, zamenjaj prikaz in šele nato spusti. Druga ikona se ne sme sprožiti.
- [ ] AI18 in AI19. Med prikazom osebnih predlogov ponastavi učenje na drugi sintetični napravi in uskladi. Starih predlogov ni mogoče potrditi. Preveri še izklop in ponovni vklop sledenja, glas med klicem in v prostoru. Preveri, da pri novi seji ostane osnovna mreža dosegljiva.
- [ ] AI16, CALL04 in CALL05. Pri celotni igri in vodeni vaji izmenjuj poteze obeh. Primerjaj osebne poskuse, pomoč in rezultat z dejanskimi potezami. Preveri odlog samo za danes, tudi okrog polnoči.
- [ ] CALL06 in SYNC04. Med branjem seznama zgrešenih klicev sprejmi nov zgrešeni klic. Potrditev starega seznama ga ne sme skriti. Preveri arhiv pred nadgradnjo ter šifriran izvoz in obnovo na ločenem profilu.

## Dopolnitev po 60faa22a

- [ ] CALL03 na vsaki napravi preveri en sam prikaz ob hkratnem odprtju aplikacije in dostavi obvestila, tudi po zavrnitvi ter ob takojšnjem novem klicu.
- [ ] CALL08–09 s sintetičnim stikom preizkusi vse štiri jezikovne pare, zasebni posnetek in izklop dovoljenja med pripravo izmišljene slike. Zvok preveri v dveh prostorih.
- [ ] AAC10 pri zaporedju preveri referenco in navodilo brez izgovorjave rešitve. Med nalaganjem in ob manjkajoči sliki morajo ostati na voljo preskok, premor in izhod.

## Dopolnitev po 535d8d1c

- [ ] AAC09 na izmišljenem učnem listu poskusi predlog brez tipkanja v SL in UK, zavrni napačno ujemanje in preveri ročni vnos ob odsotnosti napisa. Izmerjeno uspešnost na fotografijah beleži ločeno od umetnih izrezov na JVM.
- [ ] AAC10 in SYNC05 na dveh testnih profilih istega sintetičnega pacienta preveri iste naloge v istem jeziku, izpad in ponovitev dostave. Primerjaj predlog po treh rešenih vajah. Izključi samodejno prilagajanje, vrni predhodno stopnjo in preveri, da klinični rezultati ostanejo.
- [ ] AI18–19 preklopi vlogo pri odprtem seznamu glasbe, televizije in dnevnih predlogov. Preveri umik osebnih priporočil, navadne možnosti in dolgi pritisk. Pri dveh zaporednih vprašanjih preveri VEČ, drugi prst, spremembo jezika in vrnitev na glavno mrežo brez samodejnega govora.

## Dopolnitev za AI18, AI19, AI08 in SYNC06

- [ ] V dveh ločenih sintetičnih profilih pripravi po tri potrjene izbire. Med čakanjem na fotografijo spremeni vlogo. Na zaslonu iger se mora prilagojena stopnja umakniti. Ročni način ohrani nastavljene vrednosti.
- [ ] V zaščitenem pregledu zadnjih izbir prekliči dialog, ponovno odpri in izloči samo eno od treh izbir. Preveri običajni vrstni red predlogov, ohranitev poročila in nespremenjenost drugega profila. Ponovi z glasbo in videom. Vmes odpri klic med glasovnim predogledom učnega menija in preveri ustavitev zvoka.
- [ ] Na izoliranem strežniku preveri, da pri povezavi v2 izločitev ostane lokalna. Za ločeno preizkusno skupino s potrjenim testnim katalogom pripravi v3 po [postopku odobritve](PROFILE_ENROLLMENT.md). Izključi omrežje, izloči dogodek, ponovno zaženi napravo, poveži in primerjaj obe strani. Preizkusi obratni vrstni red, sočasna popravka, ponovno dostavo, preklic in vrnitev na glavno mrežo. Službeni telefon brez pravic tablice ne sme prejeti zgodovine.

- [ ] AI19. Za vsak jezik ločeno pripravi vsaj 100 vprašanj. V zaščitenem pregledu zabeleži število popolnih in manjkajočih prikazov, P50 in P95 do oddaje sličice, P95 s čakanjem in P95 od konca govora do besedila. Pri strojno pospešenem izrisu od Androida 10 meri povratni klic oddaje sličice. Ocene ob začetku izrisa beleži ločeno. Tudi oddaja sličice sama ne dokazuje vidnosti na zaslonu. Preveri še dejanski prikaz z zunanjim opazovanjem. Ne potrdi cilja pod 500 ms na podlagi izmišljenih časov ali nepopolnih meritev.
- [ ] AI16 in AI18. Po povabilu v skupno igro, še pred sprejemom, zamenjaj vlogo ali prekliči učenje v izolirani preizkusni seji. Preveri običajno začetno stopnjo. Med že začeto igro se plošča ne sme ponastaviti. Preveri samostojno igro in ločeno zgodovino obeh jezikov po ponovnem zagonu.
- [ ] AI18. Počakaj na iztek 30-minutne vloge tudi med spanjem. Preveri naslov programa učenja, iger, glasbe in skrbniškega menija. Zapozneli dogodek prejšnje vloge se po ponovni izbiri pacienta ne sme naučiti.
- [ ] AI19. Med videoklicem zadrži prst na odgovoru. Pred dvigom odpri drugo vprašanje z enako sliko. Ne sme biti izgovorjave ali zapisa izbire. Ponovi z drugim prstom, potegom čez rob ter preklicem prepisa. Na novi ponudbi preveri en sam pravilen odgovor ob namernem pritisku, dostop s pripomočkom za dostopnost, VEČ in zapiranje.
- [ ] SYNC03 in S0.4. V primerjavi dveh šifriranih sintetičnih kopij preveri spremembo iste datoteke brez spremembe njenega imena. Števci `declaredImageSame`, `declaredImageDifferent`, `resolvedOnOne` in `unresolvedOnBoth` zajemajo samo skupne ID-je in poti v zapisih. Enaka vsebina pri različnih ID-jih je razlog za pregled, nikoli za samodejno brisanje. `differingSlots` in `differingTopSlots` štejeta položaje na straneh iz podatkov. Ločeno preveri dejansko izrisane prve položaje, osebne fotografije, izbrani slog in nadomestne slike. Rezultat ne pomeni odobritve kataloga.

- [ ] AAC09. V ločenem profilu odpri predlog s slovenskim in ukrajinskim napisom ter govorom. Pred potrditvijo med kontroliranim preizkusom spremeni samo vezani podatek ali odstrani cilj. Shramba mora zavrniti zastarel predlog. Sprememba nepovezane ikone ne sme premakniti cilja. Preveri še razveljavitev ob nedostopnem prejšnjem izrezu.
- [ ] AI02, AI06, S0.7. Ločeno preveri ročno dodajanje v odprtem skrbniškem oknu, preklic zajema pred zapisom ter izklop in ponovni vklop prepisa med klicem. Prejšnje vsebine ne smejo v vrsto. Brez resničnega klica ali pošte pri preizkusu s sintetičnimi podatki.
- [ ] MAIL01–04. Na sintetičnem profilu preveri različne jezike dveh prejemnikov, umik enega naslova pred odpremo, zaustavitev postopka med zapisom priloge in potrdila, obnovitev iz šifrirane kopije in odstranjevanje poteklih vrstic. Ob poškodbi ene strani se ne sme znova poslati stare različice. Potrdi stanje po ponovnem zagonu, občutljivo vsebino pregleduj samo v odobrenem izoliranem okolju.

- [ ] AI05, AAC09. Na izmišljeni mreži preveri skupno podikono, poznejšo stran, ukaz NE in dinamični meni. Primerjaj prikazani napis z lokalnim skrbniškim predlogom. Preizkusi svetel predmet na prosojni podlagi, predlagani izrez ob robu in namerno okvarjeno prejšnjo serijo na kopiji. Nova potrditev ne sme prikriti napake ali spremeniti kataloga.
- [ ] AI18, SYNC06. Brez povezave izberi osebni odgovor, počakaj na pripravo vrste, nato popravi izvor ali ponastavi učenje in ponovno zaženi. Ob vrnitvi povezave preveri izločitev prejšnje izbire pred oddajo, nespremenjeno statistiko in dostavo drugih dogodkov. Na drugi napravi preveri popravek tudi po že prejeti prvotni izbiri.
- [ ] MAIL01–04. Na izolirani storitvi zamenjaj samo testno dovoljenje, ponovi po zamenjavi naprave. Stari zapis zahteva pregled, pravilna poznejša poročila se morajo samostojno nadaljevati.

- [ ] SYNC02, S0.7. V odobrenem izoliranem okolju preveri preklic na dveh strežniških procesih in zagon drugega s starejšo konfiguracijo. Zabeleži trajno mejo preklica in preizkus po nedosegljivosti shrambe. Brez potrjene meje ali ob starejšem procesu, ki je ne preverja, ne dovoli uporabe.
- [ ] MAIL02. Pri sintetičnih napravah spremeni prejemnike med dovoljenim zajemom in poročilom. Novo dodani naslov ne sme dobiti prejšnjih dogodkov. Preveri tudi staro skupino brez dokaza o prejemnikih in prekinitev pred novo skupino.
- [ ] AAC09. Pod vijolično označenim izrezom hitro preklopi med dvema pomenoma in prazno izbiro. Predogled in vsa štiri polja morajo ustrezati zadnjemu ID-ju. Pred potrditvijo serije zamenjaj samo bajte testne slike pod istim imenom, odstrani sliko ali dodaj prej manjkajočo. V vseh treh primerih se mora pregled ustaviti brez spremembe shrambe.
- [ ] AI02, AI04, AI19. V kontroliranem klicu umakni soglasje med nalaganjem slik, nato ga obnovi. Stara vrstica se ne sme prikazati ali sprožiti govora in ne sme vplivati na spomin. Ponovi preklic tik po izbiri. Za svežo sejo izmeri ločena vzorca SL in UK za videoklic od prejema besedila do oddaje prve popolne strani. Preveri še zavrnitev, menjavo strani in izpad slike. Loči nedokončane prikaze in ocene. Časa prepoznave govora iz tega vzorca ni mogoče sklepati.
- [ ] AAC09. Posnemi umetni list v zasebnem predogledu s potrjenima pravicama. Preveri zavrnitev dovoljenja, prepoved fotografiranja, preklic, preklop kamere, vrtenje in dohodni klic med zajemom. Noben izid uvoza ne sme dodati fotografije v galerijo ali poslati slike. V običajnem ogledalu posebej preveri predvideno shranjevanje. Na starejšem Androidu preveri ročni zasuk, odpiranje PDF in mejo slike 1536 pik.
- [ ] S0.2. V preskusnem profilu simuliraj prekinitev skupnega zapisa po prvi datoteki. Že odprti urejevalnik mora počakati na obnovitev para in zavrniti zastarel zapis. Ob poškodovanem dnevniku se ustavi brez ponastavitve vsebine.
- [ ] AI04. Ločeno preveri SL in UK vprašanja o toaleti, plenici brez določenega dejanja in izrecni menjavi. Pri nedoločeni prošnji ne ponudi menjave. Namerna izbira TOALETA mora izgovoriti pravi pomen tudi pri dveh različnih jezikih prikaza in govora.
- [ ] AI20. Brez dodatnih virov preveri hladen začetek, izenačene ocene in izpad povezave. Če je višja raven pozneje odobrena, najprej izmeri čas, porabo pomnilnika in baterije v izoliranem okolju. Uporabi samo preizkusne ponudnike. Ob preklicu, spremembi jezika, izteku ali izčrpanem proračunu se ne sme spremeniti lokalni vrstni red. V ponovljeni zahtevi ne sme biti ponovne rezervacije.
- [ ] AI06. Potrdi poskusni osnutek, zavrni drugega in dodaj tretjega. Obnovi prvo potrditev. Drugi mora ostati zavrnjen, tretji ohranjen. Po zamenjavi slike zapri izbirnik in znova preglej shranjeno sliko. Star obrazec, sprememba profila ali ponovni zagon med izbiro ne smejo potrditi nove slike.
- [ ] AI08 in SYNC06. V sintetični vrsti preveri UUID skladbe, neveljavno ime in presežno polje. Izolirana zapisa naj ostaneta lokalno kot konflikt, pravilni dogodek pa mora ostati dosegljiv drugi pooblaščeni napravi. Ne uporabi osebne glasbene zbirke.
- [ ] AAC09. Po dveh potrditvah primerjaj prikazana deleža nespremenjenih in popravljenih izrezov s pregledanimi predlogi. Upoštevaj samo trenutne različice z znanim stanjem. Razveljavi drugo potrditev in znova preveri deleža. Po izteku časa zadnje kamere mora biti zajem lista zaprt brez preklopa na obraz.
- [ ] AI19 in AAC09. Ob isti sintetični osebni sliki preveri odgovor okolice, videoklic in skrbniški predogled. Pri podvojenem ID ne sme biti ponujena nobena od spornih slik. V vseh treh pogledih preveri preostale enolične pomene, običajno mrežo in vrnitev z NE.
- [ ] AAC10, AI16, AI18. Na ločenem testnem profilu predvajaj slovensko in ukrajinsko učno navodilo. Simuliraj nedosegljiv glas brez omrežja. Ne sme ostati prejšnji jezik, samodejna slikovna pomoč po napaki naj ne šteje kot zahteva pacienta. Tri takšne naloge in tri v celoti preskočene naloge ne smejo povišati ali znižati težavnosti. Preveri še dejanske odgovore in enkratno poročanje na drugi preskusni napravi.
- [ ] SYNC05. Na sintetičnem profilu z različnima lokalnima revizijama privolitve preveri sprejem veljavnega intervala in zavrnitev neveljavne izvorne revizije. Pred sprejemom veljavne serije se kazalec prenosa ne sme premakniti.
- [ ] AI09. Na izmišljeni identiteti in dovoljeni izolirani preizkusni storitvi primerjaj prikazane fotografije z dejansko prejetimi bajti. Poskusi zamenjati samo eno od treh fotografij pred pošiljanjem. Preveri preklic ob odhodu v ozadje, menjavo profila, zavrnitev in ponovno izdelavo. Če je med pregledom nastala osebna vezava, je ne sme prepisati niti potrjena slika. Preveri še zavrnitev ob naknadni spremembi pregledane slike.
- [ ] AAC09. Po zaprtju in ponovnem odprtju pregleda primerjaj trenutno ikono in lokalni predlog, oba napisa in oba govora. Na izolirani sintetični kopiji posebej zamenjaj samo sliko, napis ali govor in preveri opozorilo ob vsaki razliki. Enako opozorilo velja za stare predloge brez podatka o izhodišču. Pregled in razveljavitev ne smeta spremeniti komunikatorja.
- [ ] AAC10. Pri nalogi »poslušaj in izberi« se dotakni kartice med pripravo in med govorom. Rezultat se pred koncem namiga ne sme spremeniti. Preveri še dejanski prihod slik po zvoku, počasno pripravo govora, pomoč s sliko, prekinitev s klicem, preskok in vrnitev. Stari namig ne sme odkleniti naslednje naloge. Pri nalogi z vidnim vzorcem govor ni pogoj.
- [ ] AI16 in AI18. Na testnem profilu preveri tri različne veljavne rezultate iste igre. Tri ponovitve enega zapisa, nasprotujoči si kopiji ali manjkajoč podatek o pomoči ne smejo povišati stopnje. Po ponovnem zagonu mora veljati enaka ločitev samostojnih in skupnih iger.

- [ ] AI19. V zaščitenih nastavitvah izvora izklopi prilagajanje odgovorov. Zapri in znova odpri aplikacijo. Preveri običajni vrstni red v obeh jezikih med klicem in ob poslušanju okolice. Dosedanje izbire se ohranijo, nove ne učijo modela. Po ponovnem vklopu preveri prejšnje preference in ločitev drugega profila.
- [ ] AAC10. Pri podedovani nastavitvi petih možnosti spremeni samo jezik vaje. Preveri ohranitev shranjene nastavitve in največ tri vidne možnosti. Izberi dve možnosti in preveri prikaz dveh po ponovnem odprtju.

- [ ] AI04 in AI19. Na sintetičnem profilu preizkusi pogovor v okolici in klic v obeh jezikih. »Želiš dvigniti roko?« ne ponudi izjave o bolečini. »Te boli levo oko?« in »Болить ліве око?« smeta ponuditi točno levo oko, kadar je na voljo. Izključi to ikono na ločenem testnem profilu in preveri, da je ne nadomestita oko brez navedbe strani ali desno oko. Brez dotika ne sme biti govora. Po vsakem primeru preveri običajno mrežo.

### SYNC02, SYNC06 in TV03 · ločeno dovoljenje za TV

- [ ] Samo na odobrenem testnem okolju z izmišljenima profiloma, dvema pregledanima popisoma ter skupnim potrjenim katalogom. Pri v2 in v3 preveri, da nov prenos zvezdic ni na voljo. Telefon brez pravic za profil ne sme dobiti teh podatkov.
- [ ] Za v4 na obeh tablicah izrecno označi prenos TV-oznak ob izvozu zahteve in uvozu odobritve. Preveri zavrnitev pri drugi napravi, starejšem dovoljenju, preklicu in ob izpuščenem soglasju. Uporabi samo novo odobreno generacijo z enako oznako profila.
- [ ] V obeh smereh označi in odstrani zvezdico za isti lokalno potrjeni vir. Preveri ponovitev po prekinitvi, ponovni zagon in nasprotujoča si urejanja. Preveri, da se odločitev razreši le z izrecno izbiro. Nepoznani vir se na drugi napravi ne sme dodati, predvajati ali odpreti. Prikaza priporočila in zvezdice ne enači.

- [ ] AI16 in AI18. Na ločenem testnem profilu uporabi umetno sliko v sestavljanki. Po štirih zaključenih vajah z večkratno pomočjo preveri ponujeno zahtevnost. Ponovi z drugo vsebino pod istim ID in z drugo fotografijo. Prejšnja pomoč ne sme več vplivati na ponudbo. Preveri še vlogo pomočnika, drugi jezik in prostovoljni dejavnosti kavarne ter spominov.
- [ ] SYNC06. Po dveh nasprotujočih si izbirah TV-zvezdice preveri število odprtih odločitev v zaščitenem pregledu sinhronizacije. Po izrecni razrešitvi in uskladitvi mora na obeh napravah izginiti samo to neskladje.

### SYNC02, SYNC06 · glasba in TV na ločenih sintetičnih profilih

- [ ] Preizkusi ločena dovoljenja za dejavnosti (v3), TV (v4), glasbo (v5) ter obe vrsti (v6). Preveri skrbniški izvoz in uvoz na obeh napravah, zavrnitev napačnega profila, nepodpisane spremembe odobritve in zavrnitev telefona. Uporabi samo preizkusnega izdajatelja in strežnik.
- [ ] Isti sintetični posnetek uvozi pod različnima imenoma. Drugemu posnetku enake dolžine daj enako ime. V podrobnostih prvega označi skupno priljubljeno skladbo. Na drugi tablici v pregledu skupnih priljubljenih preveri pravilno ujemanje in odstrani oznako. Stari lokalni oznaki, izvirniki in priporočila ostanejo nespremenjeni.
- [ ] Ponovi v obeh smereh brez omrežja s ponovnim zagonom, pri sočasnem urejanju, preklicu dovoljenja in po menjavi profila. Potrdi ločen prikaz sporov, zavrnitev datoteke nad 128 MiB ter odzivnost med branjem in med klicem. Brez avtomatske selitve starih oznak v nov obseg pravic.

### AAC09 · poravnava celotnega lista

- [ ] Uporabi dovoljen sintetični list s šestimi simboli, fotografiran pod kotom, in večstranski PDF brez osebnih podatkov. Pred prvim izrezom izberi poravnavo lista. Preveri zavrnitev nepopolnih in križanih vogalov. Označi štiri vogale v smeri urnega kazalca od levega zgornjega. Primerjaj prikaz s predlogo in vrni izvirnik.
- [ ] Preveri, da poravnani predlogi štejejo kot ročni popravki. Prekliči pred potrditvijo, nato potrdi ločeno preizkusno serijo, ponovno odpri in razveljavi. Primerjaj dejanski izris na Androidu in nedotaknjen katalog. Meritve geometrije iz CI ne preverijo upodabljanja kamere ali PDF.

### SYNC06, S0.3 · vrstni red po obnovi

- [ ] V izoliranem profilu brez omrežja zaporedoma dodaj in odstrani skupno oznako 15-krat. Zavaruj stanje po trideseti spremembi. Obnovi v odobrenem preizkusnem okolju z veljavnimi pravicami. Priključi omrežje in primerjaj vrstni red obeh strani, število sporočil, napredek prenosa in končno odstranitev oznake. Ponovi za ločena obsega in za obe vrsti skupaj.
- [ ] Med pošiljanjem zavrni prvi dogodek pri simuliranem prejemniku. Naslednji odvisni dogodek mora ostati shranjen kot spor. Preveri še neodvisne oznake in kasnejše rezultate vaj.

### AI04, AI19 · kratka vprašanja

- [ ] Z odobrenim umetnim profilom preizkusi »Kaj pa čaj?« in »А як щодо чаю?« v klicu in ob spremljanju okolice. Ponovi z dodatkom o limoni, manjkajočim pomenom in dvoumnim imenom. Brez namernega dotika se ne sme spremeniti statistika izbir ali sprožiti govor. Primerjaj prikazani jezik in ločeni jezik govora.

## Pregled stikov in čakalne vrste po obnovi

- [ ] CALL07, S0.7, SYNC04. V izoliranem okolju odpri isto osebo v dveh urejevalnikih. Spremeni naslov, dovoljenja ali aktivni profil. Starejše okno ne sme prepisati zapisa, prikazati povabila drugemu profilu ali začeti klica z novimi podatki. Preveri tudi dve sočasni izbiri KLIČI. Uporabi samo nadomestno storitev za dostavo.
- [ ] Med odprtim pregledom potrdi drugo izmišljeno napravo na testnem strežniku. Preklic iz zastarelega pregleda mora dobiti 409 in ne sme prekiniti nove povezave. Preveri še veljaven preklic po osvežitvi.
- [ ] SYNC06, S0.3. Brez omrežja zaporedoma dodaj in odstrani priljubljene vire, nato obnovi sintetično kopijo v drugačnem vrstnem redu vrstic. Preveri zaporedje po prijavi, ponovitvi in ponovnem zagonu. Odvisnik od spornega zapisa ne sme prehiteti predhodnika ali ustaviti drugih virov.

## Dopolnitev pregleda PR 5

- [ ] AAC09. Uporabi testni list s širokim robom, oznako zunaj okvirja ter večdelnimi simboli. Preveri izrez obeh delov in odsotnost sosednje slike. Izberi isti pomen z drugo velikostjo fotografije in nato obrnjen motiv. Namig o podobnosti ne sme zamenjati izbire ali shraniti slike.
- [ ] AI18 in AI16. Vsi neposredni klicatelji so popisani v tests/guide-sync/OriginEntryPoints.java. Na zaslonu najprej uporabi pomočnika, nato potrjeno pacientovo vlogo v novi seji. Primerjaj izid in premike obeh igralcev med igro s kartami in vodeno vajo. Zaključek brez osebnih poskusov ne sme spremeniti zahtevnosti. Ločeno preveri demonstracijo, samodejno glasbo, prostovoljno izbiro vira, odgovor na klic in dnevni predlog.

### SYNC04 in SYNC06 · samo odobren sintetični profil po potrditvi varnosti

- [ ] Z obeh naprav izvozi zahtevek z enakimi izrecnimi izbirami. Preveri zavrnitev zamenjanih datotek in ene dodatne izbire. Pri starem dovoljenju ne sme nastati prenos novih polj.
- [ ] Vnesi izmišljeni stik na A, na B preveri ime, jezik in izklop klicev. Spremeni jezik na B. Na A preveri vrnitev. Že povezanega stika ni dovoljeno prevezati.
- [ ] Na B spremeni število krogov, na A uro tedenskega poročila. Na drugi napravi preveri obe spremembi, lokalno privolitev in nespremenjene prejemnike. Ob odprtem urejevalniku sprejmi oddaljeno spremembo. Starega obrazca ni dovoljeno shraniti čez novo uro.
- [ ] Brez povezave izberi različni vrednosti na A in B, znova zaženi napravi in vzpostavi povezavo. V zaščitenem pregledu primerjaj obe vrednosti. Pred potrditvijo prekliči dostop in preveri zavrnitev. Z veljavnim dostopom preveri razrešitev in ponovitev brez podvojitve.
- [ ] Z izrecnim dovoljenjem ustvari izmišljen predlog v obeh jezikih. Na drugi strani preveri osnutek brez vsebine vprašanja in datotek. Preveri zavrnitev, lastno sliko, starejšo odobritev in nespremenjeno mrežo.

## Dopolnitev po preverjanju 57f1bb07

- [ ] Na sintetičnem profilu preveri prikaz obeh zapisov povezanega stika. Med pregledom spremeni eno lokalno pravico. Stara izbira se mora zavrniti. Po ponovnem pregledu primerjaj položaj, smer klicev in nespremenjeno povezavo.
- [ ] Preveri dva različna jezika za prikaz in govor, ločen jezik učenja ter odsotnost prenosa brez nove odobritve. Jezik sogovornika med klicem ne sme postati trajna nastavitev.
- [ ] Na simuliranem sprejemniku preveri, da brez dovoljenj za opazovanje, kamero, zunanjo storitev in posamezni vzorec ni prenosa. S sintetičnim motivom preveri tri lokalne sličice. Prekliči pred tretjo, nato ponovi s prehodom v ozadje in preklicem med odgovorom. Video in govor morata ostati neodvisna.
- [ ] Po skupni igri in učni nalogi preveri oznaki v dnevniku ter enkratno štetje. Ob prekinitvi mora biti prikazana tehnična oznaka. Po izključitvi statistike se dejavnost ne izpiše.
- [ ] Po izpadu ob več terminih preveri skupne podatke, lokalne prejemnike in po eno dostavo na termin ter prejemnika. Uporabi samo nadzorovan preskusni poštni predal.

## Jeziki, prilagoditve in prihod klica

- [ ] Dva testna profila imata istega prejemnika in različna jezika. Preveri ločeni sporočili. Prekliči prejem na eni napravi in spremeni jezik na drugi. Na prvi ne sme nastati novo dovoljenje ali dostava.
- [ ] Na napravi s staro samo lokalno izbiro jezika brez potrditve ne sme priti do prepisa ali prenosa izbire. Po izrecni izbiri v profilu preveri spor in ponovni zagon.
- [ ] V SL in UK ponudi dve pijači ter vprašaj za drugo možnost. Po 15 sekundah, zamenjavi jezika ali izklopu zajema se prejšnja ponudba ne uporablja.
- [ ] Preveri prihod klica med izbiro jezika, obvestilom o prepisu, ponudbo osebnega paketa in med predvajanjem. Ne potrdi pripadajoče ponudbe z dvigom klica.
- [ ] V dnevnem programu izbira TV odpre le meni, izbira pogovora le stike. Preveri, da ni samodejnega predvajanja ali klicanja in da se po menjavi profila nič ne odpre.

## Dopolnitev za merjenje, prehod med ključi in prepis

- [ ] Na izmišljenem profilu naj bo najprej vključena samo osnovna statistika. Brez dodatne privolitve se trajanje komunikacije ne meri. Po vključitvi preveri oznako, dotik, pomoč, prekinitev govora, mirovanje, telefonski klic in izklop. Primerjaj s časom na zunanji štoparici. V zapisih ne sme biti položajev, zvoka ali vsebine sporočil.
- [ ] Ustvari dve različni spremembi istega polja brez povezave. Preveri spor, obnovi dovoljenje za isti profil v naslednji generaciji ključa in preveri možnosti pred odločitvijo. Različica starega ključa se brez izbire ne objavi. Po preklicu obsega se stare možnosti ne ponudijo. Poskusi uporabiti zastarel pregled po novi spremembi.
- [ ] Na vsaki globini in strani podikon preveri NE, tudi takoj po začetku govora ter po menjavi števila stolpcev. Preveri en sam korak, natančno številko strani in vsa stalna mesta.
- [ ] Pri lastnem testnem besedilu preveri prikaz izvirnika in ločenega prevoda SL/UK, manjkajoč prevod, besedilo z zanikanjem in preklic pred prikazom. Pošlji le v ločen testni predal z dovoljenjem.
- [ ] Z umetnim ponudnikom preveri neodvisni omejitvi porabe, izčrpanje, menjavo meseca UTC in predvajanje iz predpomnilnika po izčrpanju.

## Dopolnitev za S0.2, SYNC04 in nadzor zajema

- [ ] V izolirani namestitvi z umetnim katalogom nad 512 KiB spremeni en napis. Preveri število pomenov, primerjaj osebne vezave iz testnega kompleta ter vseh 25 položajev pred zapisom in po ponovnem zagonu. Ob zastarelem urejevalniku mora sprememba spodleteti brez izgube novejše različice.
- [ ] Na izključno sintetični kopiji prekini prvi zagon oziroma uvoz arhiva med objavama datotek. Po zagonu primerjaj obe datoteki in vse povezave. Preveri zavrnitev neveljavne in ponovljene vsebine brez prepisa. Ne prekinjaj delujoče pacientove namestitve.
- [ ] Na obeh napravah nastavi različna para začetne in najvišje ravni brez povezave. Po povezavi mora biti viden spor dveh parov. Izberi enega in preveri obe napravi. Vmes prekliči dovoljenje za načrt in preveri, da po preklicu pregleda ni mogoče potrditi.
- [ ] Preveri ujemanje ene zgodovine istega klica pri različnih lokalnih ID. Na telefonu se ne prikažejo podatki drugega kontakta. Po preklicu povezave stari telefon ne sme prejeti poznejšega seznama.
- [ ] Med dovoljenim poskusom zajema v dveh oknih, med igro, učenjem, galerijo in ob zasuku zaslona mora biti vidna tipka za takojšnjo ustavitev. Ob izgubi fokusa preveri sprostitev kamere in mikrofona. Med prenosom dveh zahtev preveri preklic obeh in zavrnitev zapoznelega odgovora. Pri klicu preizkusi še ločeno potrditev kratkega vzorca, brez zagona dodatne kamere.

## Dodatne kontrole prenosa in priporočil

- [ ] AI01, AI10, S0.7 · vidno stikalo zaustavitve. Ob prekrivanju okna, menjavi dejavnosti ali preklicu med dvema prenosoma preveri ustavitev in zavrnitev poznih odgovorov.
- [ ] CALL06, MAIL01 · prikaži sintetično poročilo in odpri izvoz. Sprememba profila ali vloge oziroma ponovna izdelava dejavnosti mora prekiniti čakajoči izvoz. Ob nespremenjeni seji primerjaj dokument s prikazom. Preizkusi še preklic izbirnika.
- [ ] SYNC01, SYNC03 · po ponovnem zagonu s potrjeno sintetično povezavo in brez terminov pošte preveri prenos v obe smeri. Prekini prenos večjega kataloga, nadaljuj, zamenjaj testni del enake dolžine in potrdi zavrnitev. Brez aktivacije pravega kataloga.
- [ ] AI07, AI13, AI16 · ločeno izključi prilagoditev samostojnih iger, nato različico za skupni klic. Preveri ročno izbiro, nadaljevanje igre, ponovni zagon in dogodke ob spremembi vloge.

## SYNC03 in SYNC05 · ločena preizkusa pred sprejemom

- [ ] Za preizkus pripravi dva ločena potrjena sintetična popisa in preverljivi kopiji. Ob spremembi kateregakoli popisa ali odobrenega kataloga zadrži pošiljanje. Priprava indeksa ni odobritev za prenos.
- [ ] Uporabi različico pregleda 1 s 25 potrjenimi ID-ji, več ravnmi, skupnim otrokom, osebnim testnim motivom, obema jezikoma in zvočnima referencama. Preveri prekinitve med deli, nov proces, nedosegljivo stran, napačno vrsto in umik dostopa. Starejši paket je lahko preverjen le po bajtih. Grafična ustreznost, izgovorjava, dejanska aktivacija in povrnitev potrebujejo ločen dokaz.
- [ ] Privzeto zavrni prenos povrnjenih učnih ravni pri starem pooblastilu. Na ločenem profilu odobri prenos povrnitev in preveri obe smeri, ločitev jezikov, sočasna popravka in ponastavitev pred prihodom starega dogodka. Preveri ohranitev rezultatov vaj in lokalnega ročnega načina.
- [ ] AI09 · samo z umetnimi slikami in testnim ponudnikom preveri izrecno dovoljenje, prikaz vseh poslanih vzorcev, odpoved, ponovitev ene ikone, zamenjavo profila in vmesno osebno vezavo. Obstoječa fotografija mora ostati nedotaknjena. Brez osebnih slik ali uporabe prave storitve brez ločene odobritve.

## 1.2.1094 · ločena dovoljenja za preizkus

- [ ] Artefakt debug samo za preverjanje v gostovanem okolju. Na napravo sme šele ločeno odobrena redna gradnja z ustreznim podpisom in preverjeno povrnitvijo. Ne odstraniti obstoječe aplikacije.
- [ ] CALL09 · na strežniku za sintetični preizkus uporabiti skupno usmerjanje obeh odjemalcev. Na tablici v galeriji izbrati PREJMI SLIKO in odobren testni stik. Na telefonu z Androidom 7 ali novejšim izbrati POŠLJI SLIKO in lokalno umetno sliko. Predogled na obeh straneh, shranjevanje šele po potrditvi na tablici. Izvirnik v telefonu mora ostati enak. Preveriti svež zagon brez prikaza prejšnje izbire. Ponoviti z drugo tablico, preklicem dovoljenja, klicem med izbiro in potekom dveh minut. Brez klicnega dogodka ob prenosu. Drug uporabnik ali tablica ne sme videti slike. Padec strežnika zahteva novo potrditev prenosa.
- [ ] SYNC03 · napačna vrsta slike, govora ali prevoda ne sme dati zelenega stanja niti spremeniti prikaza. Ponoviti z veljavno kopijo. Ločeno preveriti dejansko branje, izgovorjavo, ustreznost in povrnitev po odobritvi kataloga.
