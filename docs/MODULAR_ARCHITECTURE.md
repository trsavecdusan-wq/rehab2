# NovaRehab · meje modulov

Za obstoječi enotni Android modul in strežnik Node. [Register pogodb](MODULES.json) je strojno berljiv zemljevid strežnika. [Dodatki](EXTENSION_REGISTER.md) se presojajo ločeno od [osnovnih 60 zahtev](FEATURE_REGISTER.md). Spremembe na razvojni veji ne spreminjajo pripetega vira kandidata [1094](BETA_1_PRIVATE_INPUTS_1094.json).

## Branje zemljevida

Odvisnost teče od uporabnika do ponudnika. `uses` našteje neposredne statične uvoze ESM. `api` našteje izvožena imena. `version` je generacija notranje pogodbe, ne številka APK ali novega javnega protokola. `target=isolated` izključuje modul iz produkcijskega vsebnika. `test` je najmanjša odgovorna zbirka testov. Preizkusi na meji dveh modulov so lahko skupni. `maxLines` je prag za pregled rasti, ne merilo kakovosti.

| Področje | Lastnik in vhod | Izhod, napaka in vpliv |
|---|---|---|
| HTTP in javne strani | server sestavi odvisnosti, public-pages in call-page sprejmeta pot in jezik | HTTP odgovori. Ohraniti obstoječe statuse, oblike napak in stare povezave. Preveri http-contract in container. |
| Klici | calls uporablja call-profiles, call-store, call-ice, call-push, call-transcript in localization | Za isti odnos je dovoljen en sprejem. Napaka prenosa ne podeli pravic. Razširitev peerDevices zahteva izrecno politiko na strežniku. Stari claim in izvorni kontakt ostaneta združljiva. |
| Profil in sinhronizacija | patient-devices preverja identiteto, vloge in obliko dogodka. profile-sync prejme šifrirane zapise in pričakovano revizijo. | Potrdilo revizije, ponovitev ali konflikt. Ne logiraj vsebine. Vpliva na shrambo, poročila in Android ProfileExchange. |
| Pravice v izolaciji | ProfileAccess prejme preverjenega akterja, profil in podpisano upravičenje. feature-policy izračuna zmožnosti iz vloge, časa in funkcij. | menu je napotek prikazu. authorize je preverjanje posamezne zmožnosti. Nepotrjen podpis, napačna generacija ali ponovitev so zavrnjeni. Vmesnik za dejanje mora avtorizacijo še vezati v svojo transakcijo. |
| Namestitev v izolaciji | setup-plan sprejme jezikovni par, mrežo, slog in pomoč ter nevtralne ID iz AacHomeLayout | Osnutek brez zasebnih datotek. Ob potrditvi preveri aktualni katalog. Zaupanja vreden lokalni adapter commitNew mora ob vpisu potrditi skrbniško sejo in zavrniti obstoječi profil. QR in povezava predajata isto povabilo obstoječemu claim. |
| Ustanove v izolaciji | WardDesk uporablja preverjene identitete in serializirano transakcijo za ustanovo in oddelek. ward-routing računa članstvo, vrstni red in zasedenost na delovni kopiji. | dashboard, respond, session in stats ločijo prejem od prevzema. Zastarela generacija se zavrne. Preračun čakalne vrste se izvede ob dogodku. Pred vklopom sta potrebna periodični pogon in vezava na obvestila ter medije. Ne služi kot varnostni sestrski klic. |
| AI in pošta | ai-usage šteje porabo. delivery uskladi mail-ledger, gmail, mail-attachments in localization. cleanup obravnava hrambo. | Enkratna dostava s sledljivim stanjem. Izpad storitve ne sme blokirati komunikatorja. Za CI uporabi izmišljene podatke in nadomestne transporte. |

Na gostovanem Node 24 preveri `node --test backend/module-boundaries.test.mjs`. Za vpliv npr. `node --experimental-vm-modules tools/module-graph.mjs feature-policy` vrne spremenjeni modul, neposredne in posredne uporabnike ter teste. Dodaj teste pogodb za posredne povezave prek podatkov in dogodkov, saj statični graf teh povezav ne vidi. CI strežniški sklop izvaja tudi preizkus negativnih primerov. Preverjanje imen ni dokaz združljivosti vsebine sporočil.

## Android in podatki

| Modul | Vmesnik in meja | Pri spremembi preveri |
|---|---|---|
| patient, security | PatientProfileStore in PatientProfileSwitcher, skrbniška seja in lokalna pooblastila | Prehod med profiloma, preklic in ostanke v predpomnilnikih. |
| aac, content | AacHomeLayout, AacCatalogGraph, ContentPackageStage, GraphicStylePolicy in SocaCollectionStore | Stalni ID in položaji, osebna slika, odpoved pred aktivacijo, prejšnja različica. |
| settings, rehabilitation | L10n, LearningCatalog in oznake pomenov | Jezik prikaza in govora, manjkajoč prevod, nespremenjeni ID učnih rezultatov. |
| calls, camera, radio, music, video | CallInvitationLink in obstoječi vmesniki dejavnosti | Dovoljenja, vračanje, sprostitev medijev in en sprejem. |
| data, recovery, update | ReviewedCatalog, ProfileExchange, verzioniran posnetek in preverjen izvor APK | Izpad, obnovitev, stari odjemalec, podpis in ločena pot povrnitve. |

[Devet samostojnih jeder Java](ANDROID_CORE.json) ima pogodbo z imenom vmesnika, potjo do obstoječega testa, dovoljenimi uvozi in mejo velikosti. Pregled registra v CI kliče `tools/check_android_contracts.py`. Preverja izrecne uvoze, spremembe vmesniške oznake, prisotnost testa, omejitve velikosti in cikle med temi jedri. To je pregled virov. Sam ne prevede ali izvede njihovih funkcionalnih testov. Ne pokriva celotne Kotlin kode, skritih odvisnosti, vseh podpisov metod ali vseh posrednih povezav v istem paketu.

Za spremembe zunaj teh jeder uporabi še obstoječe preizkuse v tests. Prvi kandidati glede na vpliv so release-824/HomeLayoutTest.kt za položaje, video-calls/CallFoundationTest.java za klice, package-cd/CameraPolicyTest.java za kamero, package-fg/MusicTest.java za glasbo, package-fg/radio_labels.py za radio, package-fg/RehabilitationDatesTest.java za datume vaj, package-fg/SettingsCsvLanguageTest.java za izvoze in package-fg/UpdateDiagnosticsTest.java za nadgradnje. Izvedba z napravo ostane zadržana. Nove meje evidentiraj ob spremembi prizadetega paketa.

To so odgovornosti paketov v obstoječem APK. Meje Androida še niso prisilno ločene z Gradle. Ob posegu v veliko dejavnost izloči odločitev v majhen preizkusljiv modul. Uporabniški vmesnik kliče pogodbo. Dostop do datotek, ure, omrežja in strežnika se posreduje prek adapterjev. Nobena vrsta naprave ne določa vloge. Vloga zaposlenega je vezana na dejansko dodelitev oddelku in izmeno. Licenca sama ne daje dostopa do pacientov.

## Združljive spremembe in povrnitev

1. Vsebina naj bo samo podatkovna. Uporabi obstoječe pakete, centralne jezikovne ključe in trajne pomenske ID. Manifest mora navajati vrsto, različico vsebine, shemo, združljive bralnike, velikosti, kontrolne vsote in izvor pravic. Pred aktivacijo preveri pristnost iz zaupanja vrednega vira, meje velikosti, poti in povezave. Zavrni izvedljivo kodo. Preverjena začasna različica se preklopi atomsko, zadnja ustrezna ostane za vrnitev. Ta cilj še ni potrjen za vse vrste vsebin.
2. Strežnik najprej razširi z združljivim bralnikom. Ne spremeni pomena starega polja. Dodaj neobvezna polja, pri prelomni spremembi obdrži stari adapter do preizkusa obeh smeri. Preveri prejšnji odjemalec, nov odjemalec, izpad in vrnitev starega strežnika. Preklop naj bo privzeto izključen. Sedanja produkcijska enota je en vsebnik. Ločeni servisi niso nameščeni.
3. Koda Android zahteva nov podpisani APK s preverjeno potjo obnove. Vsebinska posodobitev samo za podprt bralnik ne zahteva novega APK. Nobena sprememba ne sme zahtevati prepisa slik, izbrisa profila, premika položajev ali predhodnega plačila za uporabo osnovne komunikacije.

## Razvojni vmesnik oddelka

- `createBackend({workspace})` sprejme opcijsko funkcijo za POST /v1/workspace/{dejanje}. Privzeto ni vključena. Pri sestavi z `createWorkspace` posreduj preverjen imenik readApproved, storitvi ProfileAccess in WardDesk z isto serijsko transakcijo, preverjeno konfiguracijo ICE in dostavo splošnih obvestil. Vsak klic preveri identiteto. Vsebina zahteve ni dokaz vloge.
- workspace-identity sprejme odtis poverilnice in uporablja svežo odobritev strežnika, veljavnost ter preklic. Vloga skrbnika zahteva dodatno časovno omejeno pooblastilo. Imenik se polni samo iz zaupane prijave. Testni nadomestek authenticate je namenjen izoliranim preizkusom.
- profiles vrne le izbire vloge z oznako in neprosojnim obsegom. menu vrne odobrene zmožnosti in ujemanje lokalnega profila. devices, rename, revoke in invite zahtevajo pravico upravljanja naprav. Oznaka licence je ločena od pravic. Izbris ali kopiranje aktivnih identitet ni del protokola.
- request, dashboard in respond ločijo potrditev prejema, prevzem in zaključek. status vrne stanje in generacijo. ward-media preveri udeleženca pri vsakem poll, ice, signal in end. Ponovni prevzem zamenja generacijo. SDP in ICE ostaneta v pomnilniku posameznega procesa z omejitvami in čiščenjem ob prometu. Več izvajalnikov zahteva skupno prehodno shrambo ali usmerjanje iste seje v isti proces. Odjemalec mora ob prekinitvi osvežiti članstvo. Zasebni prepis je na tej poti izključen.
- `WorkspaceOrigin` zahteva ločen HTTPS naslov, v zasebni gradnji brez DEBUG pa še točno ujemanje z ob gradnji določenim `rehabPrivateWorkspaceOrigin`. Privzeto je vrednost prazna in vstop v redni izdaji zaprt. Produkcijski gostitelj klicev je izključen. WorkspaceClient veže zahteve na isti profil in izvor. WorkspaceActivity prikaže odobrene vloge in sezname. WardAlert ne vsebuje imen. WardVideo ponovno uporablja call.html, call.js in zvočno sejo. Dostop do kamere in mikrofona zahteva dejanje in dovoljenja. Ob odhodu se pogled zapre. Produkcijski prenos obvestil v ozadju je ločena odprta povezava.
- Pregled shranjevanja zajema obstoječi profilni dokument z izrecnim lastnikom pri nastavitvi jezikov in strani kontrol ter AtomicFile namesto neposrednega pisanja fotografije. Predogled je omejen na 8 MiB v pomnilniku. Pomnilniški osnutek se ob zaprtju zavrže. To ni skupna transakcija fotografije, profila in mreže.

### Dostava oddelčnih obvestil

`ward-notifications.mjs` ureja pošiljanje po oddelku, tudi ob sočasnih dogodkih. Odjemalec ponovno preveri pravice na dashboard. `watch(org, ward, alarm)` vrne funkcijo za izklop in zažene periodični pregled samo ob izrecnem klicu gostitelja. En nadzorni proces na oddelek. Transport notify omeji s časovno omejitvijo in uporabi preverjene cilje. Ne pošiljaj imen, zasebnih identifikatorjev pacientov ali podob. Neuspešen poziv ali preklic se ponovi ob naslednjem pregledu. Po ponovnem zagonu je možno novo obvestilo za odprto zahtevo, ki jo mora odjemalec ponovno preveriti. To ni zagotovilo dostave ob zaprti aplikaciji.

### Slikovna prošnja oddelku

V razvojnem okolju VIDEO → Osebje oddelka zahteva eno potrjeno pacientovo vlogo z ujemajočim se lokalnim profilom. WardPictures ponuja štiri lokalizirane simbole. Po omrežju gre oznaka water, food, toilet ali bed. Poljubno besedilo in fotografije niso dovoljena vsebina tega polja. Na oddelku se prošnja prikaže v odobrenem seznamu. Osebje lahko potrdi prejem, prevzame in zaključi prošnjo. Pacient lahko prekliče čakanje. Za slikovno prošnjo strežnik zavrne dostop do medijske seje tudi po prevzemu. Za video je potrebna ločena izbira. Pri manjkajoči potrditvi vrste prošnje odjemalec ne odpre kamere. Preverjanje fizičnega prikaza simbolov in dovoljenj ostaja odprto.

## Pogodbe po 1094 · razvojna 1.2.1096

### Osebna shramba in preklop

`ProfileTransition` preveri prejšnjo identiteto, ustavi spremljanje in zavrne menjavo med klicem. `WorkspaceActivity` zahteva lokalni skrbniški dostop in svežo strežniško odobritev za izbrani profil. `PatientProfileSwitcher.selectIfCurrent` prevzame samo obstoječi profil in vodi dnevnik preklopa. `ProfilePaths` ohrani stare poti prvotnemu lastniku. Drugi lastniki dobijo ločene poti po UUID za lastne podatke, govor in slike. Sistemska sredstva si delijo. Aktivni dokument ostane pod nadzorom dnevnika. Tudi vmesnik za osebno prilagoditev mora upoštevati meje preklopa.

`PatientProfileSwitcherTest` in `ProfilePathsTest` preverjata prekinitev, staro izbiro, isto ime datoteke in ločitev poti. `PatientSnapshot.included` zajema koren `NovaRehab` in `PatientRestoreStage` uporablja isti prenos domen. To je bralni pregled izvorne kode. Pred nadgradnjo preveri tudi vključitev vseh osebnih map v šifrirani popis, obnovitev na ločenem profilu in primerjavo po povrnitvi. Ob manjkajočih mapah poseg zadrži. `SetupCommit` shrani zasebno namero pod zaklepom profila in po prekinitvi nadaljuje samo za pričakovanega lastnika ter preverjene revizije. `SetupSession` povezuje sliko, dokument, nastavitve mreže in spol govora. Ob drugačni reviziji se ustavi. Dokler je namera odprta, `PatientSnapshot` ne sme izdati kopije. To je obnovljiva potrditev v aplikaciji, brez garancije za zunanji proces, ki neposredno bere datoteke.

### Vloge in povezovanje

`WorkspaceClient` veže poziv na izvor, revizijo in trenutni lokalni profil. `WorkspacePanels` uporablja vrata `Port` za prikaz in dejanja, medtem ko `WorkspaceActivity` upravlja veljavnost zaslona in zahtev. `workspace-identity` znova preverja obseg in vlogo. `workspace-inbox` sprejme kratkotrajno povabilo k učenju ali prošnjo za povratni klic in eno pacientovo odločitev. Zavrnitev ne spremeni učne ocene. Sprejem ne kliče brez izbire.

`InvitationReader` ob dovoljenju prebere QR v ospredju. `InvitationFormat` loči povabilo kontakta od povezave dodatne naprave na točno določenem gostitelju. `workspace-link` omeji enkratno kodo na 24 ur in neodvisno odobreno namestitev s ciljnim profilom. Po izgubi potrditve je ponovitev dovoljena le istemu prevzemniku. Povezovanje ne razširi dostopa do vsebine SYNC. `legacySingle` je izključno strežniška izjema za prej odobrenega odjemalca z enim obsegom, ki pri zahtevi ne pošlje lokalnega ID. Napačen poslan ID je vedno zavrnjen.

### Oddelek in ponovni zagon

`openWorkspaceHost` je zasebna sestava za eno gostiteljsko instanco. Zahteva ločen naključni 32-bajtni ključ zunaj baze in kopije, javni ključ izdajatelja, zasebno pot SQLite, uro ter prilagodilnike za ICE, potisna obvestila in opozorila. Samo zaupanja vreden gostitelj lahko uporabi `approve` in `revoke`. Ni javnega vmesnika za dodeljevanje identitete. Poveži `request` samo z ločeno overjeno razvojno storitvijo HTTPS. Po pripravi oddelkov pokliči `start()` in ga ponovi ob dodajanju oddelka. Ob ustavitvi prekini nove zahteve, počakaj na tekoče operacije in pokliči `close()`.

`workspace-db` v eni transakciji zapiše šifrirano stanje AES-GCM v1 do 32 MiB. Ne podpira gruče in ni datotečna shramba za celotne kataloge. `ward-media` ohrani zaporedno številko, brez trajnih opisov sej ali posnetkov. `ward-notifications` ponavlja neuspele dostave. `WardWake` po generičnem namigu preveri trenutni obseg in vrsto. Že odprto prošnjo lahko vidi samo izvorna pacientova naprava. Vpogled ne podaljša njene veljavnosti. Pacient se odloči za nadaljevanje videoklica ali konec. Po izgubljeni potrditvi se uporabi isti ID.

Merila za spremembe so v `workspace-host.test.mjs`, `workspace.test.mjs` in pogodbah v [MODULES.json](MODULES.json). Vklop v produkciji, izdaja ključev, podpis, dejanska obvestila in preizkus na napravah so ločeni koraki.
