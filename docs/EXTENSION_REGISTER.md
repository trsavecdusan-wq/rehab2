# Razširitev NovaRehab po kandidatu 1094

Povezani del [trajnega registra](FEATURE_REGISTER.md). Osnovnih 60 zahtev in njihov sprejem ostaneta ločena od spodnjih nalog. Oznaka DELNO vključuje programski del v izolaciji. Dokaz storitve, fizično preverjanje in potrditev uporabnika se vodijo ločeno. Nobena razširitev še ni sprejeta za uporabo.

[Štiri faze in vrstni red zasebnega sprejema](BETA_PHASE_REGISTER.md) veljajo za oba registra. Preverjanje vseh 88 ID in njihovih prvotnih meril ostane obvezno.

Razvoj 1100 · [preverjanje na gostovanem JVM in Androidova gradnja](https://github.com/trsavecdusan-wq/rehab2/actions/runs/50612806600/job/156172752894) in [popravljena kontrola obnovitve](https://github.com/trsavecdusan-wq/rehab2/actions/runs/50613104076). Celotni prvi postopek je ustavila napaka v preverjalniku različice. PREVERJENO V CI pomeni preverjanje navedenega obsega s sintetičnimi podatki in ne zapira fizičnega sprejema. [Preverjanja in zadržani koraki](WORKSPACE_EVIDENCE.md#razvoj-1100). [Prvi preizkus povezav](https://github.com/trsavecdusan-wq/rehab2/actions/runs/50611877422) je preveril prevajanje Androida, dejanja za posamezne vloge, prenos šifriranih delov kataloga in omejitev povabil. Nadaljnja dokazila so vezana na točni commit gradnje.

[Izoliran preizkus več profilov, zamenjave naprave in oddelka](https://github.com/trsavecdusan-wq/rehab2/actions/runs/50608437933) · DEV02, SET04 in ORG03 so prešli v preverjanje CI. Dokazi in fizične omejitve so v [pregledu](WORKSPACE_EVIDENCE.md). Starejši seštevki spodaj veljajo za navedene pretekle gradnje.

| ID | Zahteva | Stanje | Merilo sprejema |
|---|---|---|---|
| ROLE01 | Vloge v enem APK | PREVERJENO V CI | Odobrena vloga in izbrani profil omejita dejanja na strežniku in prikaz. Menjava naprave ne poveča pravic. |
| ROLE02 | Pacient na telefonu ali tablici | DELNO | Isti profil v ozkem in širokem prikazu. Brez premika mest ali prekrivanja tipk. |
| ROLE03 | Ločeni profili | PREVERJENO V CI | Ob menjavi profila ni ostankov predlogov, pomnilnika AI, medijev ali dovoljenj drugega pacienta. |
| DEV01 | Več odobrenih naprav | PREVERJENO V CI | Več kot 12 članov. Lastni identifikatorji, brez skupnega ključa naprave ali omejitve po številu. |
| DEV02 | Življenjski cikel naprave | PREVERJENO V CI | Poimenuj, dodaj, zamenjaj in prekliči posamezno napravo. Ostale obdržijo stanje in pravice. |
| DEV03 | Več telefonov istega kontakta | PREVERJENO V CI | Ločeni poverilnici, isto razmerje, prvi sprejem zmaga v obe smeri. Pozni odgovori ne prekinejo zveze. |
| DEV04 | Četrta naprava in obnova | DELNO | Remote Xiaomi 11T Pro od 858, preveri Android. Brez USB, potrjena kopija, obnovitev, podpis, podatki in povrnitev. |
| DEV05 | Uskladitev odobrenih naprav | PREVERJENO V CI | Šifriranje, izpad, sočasnost in obnovitev po SYNC01–06 na štirih napravah. Telefon ne dobi celotnega profila. |
| SET01 | Nov profil brez osebnih podatkov | PREVERJENO V CI | Čist splošni katalog, brez zasebnih podatkov. Prekinitev čarovnika ne prepiše starih profilov. |
| SET02 | Čarovnik za priključitev | PREVERJENO V CI | Povezava in QR uporabita isto enkratno pot s preverjanjem izvora, poteka, dodatne naprave in vloge. |
| SET03 | Individualna nastavitev | PREVERJENO V CI | Potrjen ločen jezik prikaza in govora, mreža, slike, sposobnosti in veljaven skrbniški dostop. |
| SET04 | Več profilov na napravi | PREVERJENO V CI | Uporabnik varno menja le svoje paciente. En kontakt lahko sodeluje z več pacienti. |
| DIST01 | Stalna spletna stran | DELNO | Samo odobren podpisan redni APK, preverjen odtis in datoteka. Brez samodejne namestitve ali objave. |
| DIST02 | Zasebna koda in Google Play | DELNO | Ločene pravice za kodo in izid, kontinuiteta podpisa in preizkus prehoda iz zasebne namestitve. |
| LIC01 | Pravice na profil | PREVERJENO V CI | DEMO, BASIC, PRO in PROFESSIONAL. Ena pravica za odobrene naprave pacienta. Vloge so ločene od paketa. |
| LIC02 | Brezplačna in trajna pravica | PREVERJENO V CI | Povabljeni kontakt ima osnovni dostop brez plačila. Individualna trajna izjema samo za preverjeni ID in brez osebnega imena v kodi. |
| LIC03 | Nedotakljiva osnova | PREVERJENO V CI | Tudi ob izteku ali izpadu ostanejo komunikacija, nujne funkcije in lastni podatki. Odjemalec si ne more sam podeliti pravic. |
| LIC04 | Izvor in licenčni pregled | DELNO | Za vsak vir evidenca dovoljenj za delo, prilagajanje, redistribucijo, atribucijo in trženje. Nejasno ostane zadržano. |
| ORG01 | Ustanove in oddelki | PREVERJENO V CI | Ločene ustanove, oddelki, sobe, naprave in pacienti. Dve pooblaščeni tablici vidita isti seznam brez vnaprejšnje omejitve števila pacientov. |
| ORG02 | Osebje in dostop | PREVERJENO V CI | Identiteta zaposlenega je ločena od naprave. Izmena, omejeno nadomeščanje in takojšen preklic na vseh odjemalcih. |
| ORG03 | Skupni kontakt osebja | PREVERJENO V CI | Pacient pošlje slikovno zahtevo ali kliče svoj oddelek. Prepoved medoddelčnega razkritja. |
| DESK01 | Prevzem in vzporednost | PREVERJENO V CI | Vse proste dosegljive naprave zazvonijo. En prevzem, sočasni ločeni pogovori, brez prekinitve zasedenih. |
| DESK02 | Čakanje in preusmerjanje | PREVERJENO V CI | Vrstni red, prednost, dovoljeni nadomestni prejemniki in enkratno opozorilo o odsotnem odzivu. |
| DESK03 | Prejem in statistika | PREVERJENO V CI | Loči oddajo, potrditev prejema, osebni prevzem in konec. Statistika po dogodkih brez dvojnikov. |
| DESK04 | Obnova povezave | PREVERJENO V CI | Izpad, ponovna prijava, sočasni prevzem, ponovljen dogodek in ponovni zagon brez dodatnega prevzema. Ni nadomestilo za sestrski klic. |
| MOD01 | Meje modulov | PREVERJENO V CI | Vsak modul ima določeno odgovornost, različico pogodbe, odvisnosti, teste in dokaz o vplivu. Brez novih ciklov ali nedokumentirane širitve velikih razredov. |
| MOD02 | Neodvisno vključevanje | PREVERJENO V CI | Modul je dostopen samo v odobrenem obsegu vloge in licence. Odvzem ene funkcije ne vpliva na osnovno komunikacijo in druge module. |
| MOD03 | Neodvisne nadgradnje | DELNO | Prejšnji odjemalec ostane združljiv. Paket vsebine je ločen od kode. Preizkušeni so zavrnitev nezdružljive različice, zamenjava in povrnitev. Enoten APK za spremembo Android kode. |

### Dokazi

[Preverjanje 30f3c2e1](https://github.com/trsavecdusan-wq/rehab2/actions/runs/50606764000) · 251 uspešnih strežniških testov. Od 28 dodatkov ima 11 oznako PREVERJENO V CI za programsko vedenje v izolaciji, 17 je DELNO. Brez fizičnega sprejema ali uporabniške potrditve. Pri DEV03 sta nadzorovana povezava in sprejem preverjena v ločenih preizkusih. Pri LIC01–03 je izdajatelj sintetičen, pri DESK01–04 so mediji in ponudnik obvestil simulirani. [Podrobnosti](WORKSPACE_EVIDENCE.md) · [Skupna preglednica](BETA_1_PHYSICAL_88.csv) · [Pogoji predaje](BETA_1_HANDOFF_1098.md)

[Preverjanje 3ece97b9](https://github.com/trsavecdusan-wq/rehab2/actions/runs/50586574464) · razvojna 1.2.1096 / 11284. Za DEV05 je prvič povezan sintetični preizkus dveh tablic, dveh telefonov, enotne odločitve in ločenega šifriranega prenosa. Odprtih ostaja vseh 28 razširitev do izpolnitve posameznih meril. [Trenutni dokazi](WORKSPACE_EVIDENCE.md) imajo prednost pred zgodovinskimi navedbami spodaj.

### Prejšnji preseki

[9ae7c0c9 · skupno preverjanje Androida in strežnika](https://github.com/trsavecdusan-wq/rehab2/actions/runs/50582803672) je uspelo. Za 28 razširitev so zabeleženi izvedba, obseg preizkusa in odprta merila. Nobena razširitev še nima potrditve za uporabo na fizični napravi.

[Trenutni dokazi in odprti pogoji za vseh 28 razširitev](WORKSPACE_EVIDENCE.md) dopolnjujejo starejše spodnje kontrolne točke. Vezava oddelčnih sej se preverja v izolaciji. Produkcijski vklop ostaja zadržan.

[7566dc15 · klici](https://github.com/trsavecdusan-wq/rehab2/actions/runs/50578313473) · 120 preverjanj s sintetičnimi podatki. Ločeno odobreno povabilo dodatne naprave obdrži povezavo. Preverjeni sta obe možnosti prvega sprejema, zavrnitev poznih dejanj in preklic ene naprave. Aktivnega skrbniškega vmesnika ni. Strežniška odobritev za dodatne naprave je privzeto zavrnjena. Brez spremembe produkcijske konfiguracije ali povezav.

[8b6cb1ef · strežnik in meje modulov](https://github.com/trsavecdusan-wq/rehab2/actions/runs/50579400287) · 233 uspešnih strežniških testov. Prvi preizkus licence je uporabil napačno ločilo v podpisanem testnem sporočilu. Popravljena je testna priprava, preverjanje podpisa ostaja strogo.

- MOD01–03 · [meje modulov in vpliv sprememb](MODULAR_ARCHITECTURE.md). V CI preverjeni graf 23 modulov, izvozi, izolacija od vsebnika in zavrnitev cikla. Ločena dobava vsake vrste vsebine in preskus prejšnjega odjemalca ob nadgradnji še nista potrjena.
- ROLE01/03, DEV01/02, SET04, LIC01–03 · testi profile-access, patient-devices in profile-sync. Preverjeni različni vlogi, preklic, več profilov, 4 načrti, iztek in trajna pravica na sintetičnem profilu. Brez aktivnih licenc. Menjava vloge v Androidu, lokalni spomin AI in preverjanje brez omrežja so odprti.
- SET01–03 · setup-plan.test preveri 25 izvornih ID, zavrnitev prepisovanja, različna jezika in isti vhod za QR in povezavo. Manjkajo dejanski zasloni, lokalna atomska potrditev v seji in povezava s skenerjem.
- ORG01–03 in DESK01–04 · ward-desk.test preveri oddelke in izmene, ponovitev, rezervno osebje, dva odjemalca SQLite, prekinitev in dve aktivni zahtevi. Brez produkcijskega obveščanja, meritev obremenitve, dejanskih video tokov ali nujne uporabe.
- DEV04 in ROLE02 · [laboratorijski prehod 11056 → 11288 → 11289](https://github.com/trsavecdusan-wq/rehab2/actions/runs/50620703466) z začasnim podpisom na Androidu 14 je ohranil UID in čas namestitve. Pri 720 × 1600 je bilo vidnih 25 mest. Celoten tek je padel pri velikem prikazu. [Ločeno preverjanje](https://github.com/trsavecdusan-wq/rehab2/actions/runs/50621895734) je pri 1600 × 2400 pokazalo 25 mest, ob prvem zagonu pa ni izmerilo mreže. Potrebna sta ponovni preizkus in fizični sprejem. Noben od teh dokazov ne potrjuje obnove uporabniških podatkov.
- DIST01, DIST02 · [Zaščiteno podpisovanje 1100](PROTECTED_SIGNING_1100.md) in [preizkus ločene odobritve](../tests/beta-s0/ProtectedPairTest.py). Prava avtorizacija, podpisna storitev in prehod v trgovino niso vključeni. Arhivski dokaz ostaja ločen od trenutnega stanja.
- DIST01, LIC04 · [zasebna dostava, preklic in dokazila](https://github.com/trsavecdusan-wq/rehab2/actions/runs/50619000268) na sintetičnih podatkih. Gostitelj in avtorizacija v živo še nista potrjena. [Deklaracije knjižnic](https://github.com/trsavecdusan-wq/rehab2/actions/runs/50617409170) ne potrjujejo pravic do ilustracij. V izolirani gradnji se 1.035 sredstev ujema z virom in dva profila z izhodom gradnje.
- DEV04 · [zadržan preizkus 858](REMOTE_858.md). Starejši dokaz 868 velja samo za prvotno laboratorijsko predpostavko. Za DEV05 sta poleg četrte naprave potrebna potrjena uskladitev kataloga ter primerjava zasebnih kopij.
- MOD01 · [2075f3bd · devet jeder Androida](https://github.com/trsavecdusan-wq/rehab2/actions/runs/50579694398). Uspelo preverjanje devetih pogodb iz izvorne kode in 24 testov sinhronizacije. Brez prevajanja APK in brez trditve o fizičnem delovanju.
- DIST01/02 in LIC04 · [predloga in popis za presojo](DISTRIBUTION_AND_RIGHTS.md). Brez javnega naslova za prenos, objave, preverjanja pravic za posamezne datoteke ali prijave v trgovino.

### Zgodovinsko stanje pred povezovanjem Androida in strežnika

**PARTIAL.** [Stalna pravila](../AGENTS.md) in [arhitektura](MODULAR_ARCHITECTURE.md) veljajo za vseh 60 osnovnih zahtev in 28 dodatkov. Preverjeni izvor kandidata 1094 ostaja nespremenjen. Razvojni HEAD ni njegova zamenjava. Brez novega APK, namestitve, spremembe produkcije ali OTA.

Odprto ostaja povezovanje odobrenih sej s storitvami, uporabniški vmesnik, sprožanje obvestil in prenos medijev. Sprememba ProfileExchange.kt še nima dokaza gradnje Android. Posodabljanje vseh podatkovnih paketov, neodvisna namestitev strežniških delov in fizični sprejem še niso potrjeni. Številk ponovljenih testov ne seštevaj.

- DIST01, DEV04 · [zasebni prenos para](https://github.com/trsavecdusan-wq/novarehab-trial/commit/8ee184c6ec3d931424498da51459accf96495fb1) in [ciljni pregled](https://github.com/trsavecdusan-wq/novarehab-trial/actions/runs/50752075146). Preverjeno s sintetičnimi podatki. Prava izdaja je bila preskočena. [Izbirni zasebni indeks](../tools/private-xiaomi.mjs) uporablja odobreno namestitev in neodvisno dovoljenje za prenos. Sprejem ostaja odprt do zaščitenega podpisa, potrditve pravic, preverjenega izvornega para, obnovitve podatkov in fizične nadgradnje. Vgrajeni javni odjemalec ne dostopa do zasebnega indeksa.
