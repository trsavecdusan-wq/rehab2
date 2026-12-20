# Dokazi in pogoji za 28 dopolnitev

[Merila sprejema](EXTENSION_REGISTER.md) · [osnovnih 60 zahtev](FEATURE_REGISTER.md) · [vmesniki in odvisnosti](MODULAR_ARCHITECTURE.md)

Sledi stanje razvojne veje, ločeno od fizičnega sprejema in objave. Preizkusi uporabljajo sintetične podatke. Dokaz kode ali gradnje ne pomeni, da deluje tudi na napravi. Pregled Androida v preglednici opisuje izvor in avtomatske preizkuse brez naprave.

## Zadnji skupni preizkus

[GitHub Actions za 9ae7c0c9](https://github.com/trsavecdusan-wq/rehab2/actions/runs/50582803672) · Oba postopka sta uspela. Strežnik je opravil 241 testov brez napak ali preskočenih primerov. Znova so uspeli štirje sočasni klici z obnovo ICE, dve čakajoči zahtevi, tekmovanje za prevzem, ločitev slikovnih prošenj od medijev in ponavljanje obvestil. Uspeli so tudi pregled 60 osnovnih in 28 dodatnih zahtev, 53 testov lokalizacije, preverjanja shrambe, obnovitve, govora in pravil OTA. Število strežniških testov že vsebuje predhodno preizkušene primere.

[Razvojni artefakt](https://github.com/trsavecdusan-wq/rehab2/actions/runs/50582803672/artifacts/17348667694) ima oznako 1.2.1094 / 11282 in izključno podpis DEBUG. Ni namenjen nadgradnji naprav ali obnovi. Izvor zasebnega kandidata ostane `ffa7a76f`. Ločena navodila za zasebno gradnjo in obnovo v [popisu 1094](BETA_1_PRIVATE_INPUTS_1094.json) ostajajo nespremenjena.

- SHA-256 datoteke APK v artefaktu je `268425de9cf2ab7c410b796106a1225531adff262a594df64e3672fbe0e3f07f`.
- SHA-256 razvojnega certifikata je `4b8f2b38bf4bfbe13b3e84e828f0b6ee1e72a796af114ee76b079c090122c190`.

Oddelčni vmesnik je namenjen ločenemu razvojnemu strežniku HTTPS. Za dejansko povezavo so potrebni odobren imenik, skupna trajna shramba, dostava obvestil s časovnikom in preverjena pot za medije. Izklopljena je uporaba produkcijskega okolja za ta preizkus. Fizični sprejem ostaja odprt.

## Predhodne meritve in odpravljene napake

[Izoliran preizkus štirih klicev](https://github.com/trsavecdusan-wq/rehab2/actions/runs/50580828466) je uporabljal osem sočasnih strani iz Androidovih sredstev v gostovanem Chromu. Na vseh osmih sprejemnikih so naraščali števci zvočnih paketov in dekodiranih sličic. Dodatni dve zahtevi sta čakali. Uporabljeni so bili umetni medijski viri in lokalna povezava med preizkusnimi procesi. S tem niso izmerjeni kakovost govora, odmev ali povezljivost po javnem internetu.

[Pregled 2c58f32f](https://github.com/trsavecdusan-wq/rehab2/actions/runs/50581661451) je razširil preverjanje preklica, izpada in odziva odjemalca. Strežniški sklop je opravil 239 testov. Predhodni poskus je zaznal spremembo dveh dostopov do shrambe. Popis je usklajen s pregledanim atomskim pisanjem in preverjanjem profila. Nadzor ostane vključen.

[Obnova povezave d4a2c091](https://github.com/trsavecdusan-wq/rehab2/actions/runs/50582037913) · 240 uspešnih strežniških testov. Na eni strani smo prekinili poizvedbo za signalizacijo in sprožili novo pogajanje ICE. Po obnovi smo ponovno preverili rast števcev zvoka in slike na vseh osmih koncih. To ne simulira popolnega izpada interneta.

[Preizkus oddelčnih prošenj 9def20ff](https://github.com/trsavecdusan-wq/rehab2/actions/runs/50582562348) · 241 uspešnih strežniških testov. Nadaljnji pregled prevodov je imeni datotek klica obravnaval kot ključa za prevod. Popravek uporablja polne poti v paketu in preveri obstoj vseh šestih virov. Pravila preverjanja prevodov ostanejo enaka.

## Dokazi po zahtevah

| ID | Izvedba ali dokaz | Preverjeni obseg oziroma priprava | Še odprto |
|---|---|---|---|
| ROLE01 | workspace.test.mjs, profile-access.test.mjs, WorkspaceActivity | Seznam, ponudba funkcij in zavrnitev nedovoljene vloge. | Preveriti vse operacije končnega uporabnika za vsako vlogo, predvsem prehod kontakta in terapevta iz izbire v dejanje. |
| ROLE02 | activity_main.xml, values/communicator.xml in values-w480dp/communicator.xml | Širine 320, 360 in 411 dp v izračunu ter nespremenjene vrednosti od 480 dp. | Preveriti pravi izris, dotik, različne velikosti pisave in samostojni zagon na ozkem telefonu. |
| ROLE03 | workspace-identity.mjs, workspace.test.mjs | Imenik, zavrnjen tuj obseg, preklic in vezava lokalnega profila. | Primerjati zasebne vsebine ob prehodu v drugo lokalno sejo, tudi po smrti procesa. |
| DEV01 | patient-devices.test.mjs, profile-sync.test.mjs | Ločene identitete in večje članstvo. | Povezati z odobrenimi identitetami in preveriti dejansko pridružitev naprav. |
| DEV02 | workspace.test.mjs, WorkspaceActivity | Popis brez žetonov, preimenovanje, preklic in zavrnitev drugega profila. | Dokončati pot menjave naprave in obnovo povezave brez izgube pravic druge naprave. |
| DEV03 | calls.test.mjs, call-profiles.test.mjs | Dodatna poverilnica, potrjeno razmerje in izključitev poznega sprejema. | Preizkusiti obe dejanski napravi istega sogovornika, pridružitev in dostavo v ozadju. |
| DEV04 | [Preizkus iz 868](REMOTE_868.md) | Znan je zgodovinski izvor, ne dejanska namestitev. | Ostaja HOLD do dokazov za ločen podpis, kopijo in obnovo. Brez USB. |
| DEV05 | SYNC01–06 v [izvirnem registru](FEATURE_REGISTER.md) | Sintetična preverjanja sinhronizacije ne pokrijejo vseh štirih fizičnih naprav. | Pred prenosom sta obvezna potrjen katalog in primerjava svežih šifriranih popisov. |
| SET01 | setup-plan.test.mjs | 25 nevtralnih identifikatorjev in zavrnitev starega načrta ter podvojene potrditve. | Preveriti izdelavo novega profila z vsemi vsebinami v Androidu in prekinitev pred potrditvijo. |
| SET02 | setup-plan.test.mjs, CallInvitationLink | Enoten razčlenjevalnik QR in povezave. | Preveriti skener, prevzem po namestitvi in neprizadetost že potrjenih povezav. |
| SET03 | PatientSetupWizardActivity, PatientProfileSettings | Ločeni izbiri obeh jezikov, stran kontrol in odloženo pisanje fotografije. | Fizično preveriti zavrnitev, preklic in izpad med več zapisi. Pri zamenjavi slike je trenutno potreben isti format. |
| SET04 | WorkspaceClient, WorkspaceActivity, workspace.test.mjs | Isti skrbnik ima ločene izbire več odobrenih profilov. | Drug lokalni profil zahteva svojo potrjeno vezavo. Ne preklapljaj lokalnih podatkov le po imenu. |
| DIST01 | [Predloga](distribution/preview.html) | Onemogočen prenos v predlogi. | Javna objava ni odobrena. |
| DIST02 | [Distribucija](DISTRIBUTION_AND_RIGHTS.md) | Načrt neodvisne dostave in podpisa. | Potrditi pot ključa, izdajo in preizkus prehoda na trgovino. |
| LIC01 | feature-policy.mjs, profile-access.test.mjs | Štirje načrti in skupna podpisana pravica za več naprav. | Vključiti zasebnega izdajatelja in preveriti končne omejitve vseh funkcij. |
| LIC02 | profile-access.test.mjs | Povabljeni kontakt in trajna izjema na izmišljenem profilu. | Za dejansko trajno pravico je potrebna potrjena identiteta. Brez imen v kodi. |
| LIC03 | profile-access.test.mjs, WorkspaceClient | Iztek ohrani osnovne pravice. Oddelčni dodatek je ločen od osnovnega komunikatorja. | Izklop povezave in ponovni zagon preveriti na napravah. |
| LIC04 | [Inventar pravic](DISTRIBUTION_AND_RIGHTS.md) | Pripravljen popis skupin, brez presoje posameznih datotek. | Za vsak distribuirani vir zbrati dovoljenja pred objavo. |
| ORG01 | ward-desk.test.mjs, WorkspaceActivity | Izolacija oddelkov in istovetnost dveh seznamov. | Preveriti storitev z dejanskim imenikom in spremembo sobe. |
| ORG02 | workspace-identity.mjs, ward-desk.test.mjs | Ločena identiteta in naprava, časovno omejena pravica, preklic in nadomeščanje. | Povezati z zasebnim virom identitet in izmen. |
| ORG03 | workspace.test.mjs, WardPictures, CallContactsActivity, WorkspaceActivity | VIDEO → Osebje oddelka, štirje simboli, prevzem in zaključek. Strežnik zavrne povezavo s kamero in mikrofonom za slikovne prošnje. | Preveriti dejanski prikaz na različnih napravah in sprejem pri zaposlenem. |
| DESK01 | workspace.test.mjs, tests/ward/rtc-probe.mjs | Štirje sočasni klici, osem sprejemnih strani, spor ob prevzemu. | Fizični zvok, kamera, mobilno omrežje in TURN niso preverjeni. |
| DESK02 | ward-desk.test.mjs, workspace.test.mjs | Dva čakajoča, prednost, preusmerjanje, zasedenost in ponovitev obvestila ter preklica. | Preverjanje ponovitev časovnika je sintetično. Za uporabo sta potrebna gostitelj časovnika in preverjeno prebujanje zaprte aplikacije. |
| DESK03 | ward-desk.test.mjs, WardAlert, ward-notifications.mjs | Ločena oddaja, prejem, prevzem in časi odzivanja. | S sintetičnimi podatki še preveriti obvestila Androida ob izgubi omrežja. |
| DESK04 | workspace.test.mjs, ward-desk.test.mjs | Prekinjena poizvedba HTTP, nova generacija ICE in rast števcev RTP, pretečena rezervacija, preklic, pozni zaključek in zapuščena seja. | Preizkusiti ponovno vzpostavitev medijskega toka po prehodu med internetnimi povezavami in zamenjavi strežniškega procesa. |
| MOD01 | module-boundaries.test.mjs, [pogodbe](ANDROID_CORE.json) | Preverjen graf strežnika, uvozi in devet jeder Java. | Pokrivati dodatne dele ob naslednjih stvarnih spremembah, brez množičnega prepisa. |
| MOD02 | profile-access.test.mjs, workspace.test.mjs | Vloge so ločene od pravic paketov. | Preveriti izklop v vseh odvisnih vmesnikih in delovanje osnovnih funkcij. |
| MOD03 | [Arhitektura](MODULAR_ARCHITECTURE.md) | Razvojna storitev je privzeto odklopljena, pogodbe in izvor za obnovitev so ločeni. | Preveriti dejansko ločeno dostavo in povrnitev vseh vrst vsebin. |
