# Dokazi in pogoji za 28 dopolnitev

[Merila sprejema](EXTENSION_REGISTER.md) · [osnovnih 60 zahtev](FEATURE_REGISTER.md) · [vmesniki in odvisnosti](MODULAR_ARCHITECTURE.md)

Sledi stanje razvojne veje, ločeno od fizičnega sprejema in objave. Preizkusi uporabljajo sintetične podatke. Dokaz kode ali gradnje ne pomeni, da deluje tudi na napravi. Pregled Androida v preglednici opisuje izvor in avtomatske preizkuse brez naprave.

## Razvoj 1100

[Android na gostovanem izvajalniku](https://github.com/trsavecdusan-wq/rehab2/actions/runs/50612806600/job/156172752894) · preizkus izrisovanja in branja QR pri treh velikostih, preverjanje združenega manifesta, prenos med vlogami, izbira formata fotografije, 234 preverjanj ločitve in obnovitve profilov. Celotno izvajanje 01916675 je imelo napako v preverjanju rezervacije. [918f16d5](https://github.com/trsavecdusan-wq/rehab2/actions/runs/50613104076) · popravljena rezervacija, 88 meril, 15 preizkusov dokazil, zavrnitev zamenjave obnovitvenega para, osem preverjanj zasebnega gostovanja, 151 preverjanj predaje nastavitev, preklic pravic med delovanjem in po ponovnem zagonu. To ne potrjuje uporabniškega vmesnika na zaslonu.

[Preverjanje ec0c247e](https://github.com/trsavecdusan-wq/rehab2/actions/runs/50611877422) je uspelo na gostovanem izvajalniku. Naslednja preverjanja so del istega postopka CI za kandidatovo revizijo. Statusi ne veljajo kot potrdilo o namestitvi.

- ROLE01–03 in SET01–03. WorkspaceMenu preverja obseg in vlogo. WorkspaceSetup po skrbniškem vstopu uporabi enkratno predajo v pomnilniku in pred zapisom ponovno preveri pravico. Zaprtje procesa razveljavi dostop. InvitationRoundTrip preveri dejansko knjižnico ZXing in ločitev namenov. Primerjati je treba izris, dotik, bralnik kamere in prekinitev čarovnika na napravi.
- AAC02, SYNC03 in DEV05. WorkspaceContractTest uporablja Androidov CatalogTransport na JVM. Izdajatelj pred in po pripravi preveri razločene popise sha256sum s potjo NovaRehab/data/aac_items.json. Imena ne smejo biti dvoumna. Prenos ostane ločen od potrditve in uveljavitve slik. Pred pregledom so potrebne sveže kopije in potrjen skupni katalog.
- AI20. GuideSyncTest preveri neveljavno meritev, spremembo sistema, preklic in omejitev stroška. Za neobvezni model so potrebne neodvisne meritve za vsako napravo, jezik in kanal. Brez odobrenega izvajalca ostane lokalni vrstni red.
- MOD01–03. ANDROID_CORE.json pokriva čiste razrede in posebej nadzorovane odvisnosti prilagojevalnikov. Preverjalnik izpiše vpliv na teste. Pri razširitvi vmesnikov je treba posodobiti oba seznama. Preverjanje odvisnosti ne dokazuje obnašanja nameščenega paketa.
- LIC04 in DIST01–02. review_apk_payload.py iz preverjenega APK pripravi seznam za zasebni pregled z --private-output v novem zaščitenem imeniku. Polji modified in personal sta brez privzete odobritve. Zahtevana so dejanska dokazila za vsako vrstico, ločena podpisnika in potrditev konkretnega izvornega ter obnovitvenega APK. Zasebni gostitelj preverja dostop pri vsakem prenosu. Preizkus uporablja začasen TLS samo na povratnem naslovu.
- DEV04 in S0.8. [Rezervacija](BETA_1_RESERVATION_1100.json) velja za vejo. Pred podpisom je nujen pregled zasedenosti kod v vseh zasebnih kanalih. Obe orodji za preverjanje uporabljata --candidate 1100 --reviewed-source z neodvisno potrjenim celotnim SHA. Vrednost ni dovoljenje za podpis. Za vsak izvor je predvidena njegova povrnitev s kodo 11289. Primerjava zahteva isti nabor in stiskanje vnosov. Spremembe so dovoljene samo v manifestu in obstoječih datotekah DEX. Za 1100 mora neodvisni pregled potrditi razlog za vsako razliko. Odtis recoveryDifference se mora ujemati v pregledu, dokazilu obnove in podpisani ponudbi. Na oddaljenem telefonu brez USB je obvezna še potrditev prejemnika. [Vrstni red 88 preverjanj](BETA_1_PHYSICAL_88.csv) ostaja enak.

## Usklajevanje naprav in ločeno preizkusno okolje

[Oddaljeni preizkus cdd1a4c1](https://github.com/trsavecdusan-wq/rehab2/actions/runs/50608437933) pokriva dodatno članstvo iste naprave pri drugem pacientu, zamenjavo izbrane povezave po enkratnem povabilu, zavrnitev med klicem in preklic ene vloge. Preizkus oddelka uporablja kratkotrajni TLS na povratnem naslovu in ločeno šifrirano zbirko. Preveri ponovni zagon, nezdružljiv zapis ter obnovitev v drugo mapo. DEV02, SET04 in ORG03 imajo dokaz za strežniško pogodbo v CI. Android, dostava v ozadju in skrbniška uporaba na napravah še čakajo.

### SYNC03 in AAC02 v razvojnem izvoru po 1098

`ProfileGrantIssuer` in Android uporabljata ista merila `ReviewManifest` za 25 mest, povezave, dosegljivost, osebne fotografije, govor in glave datotek. Zasebni izdajatelj samo ob izrecnem `review.publisher` pripravi `catalog.nrc`. Potrebna sta ponoven pregled svežih popisov in uporabnikova odobritev. Brez njiju ne izdaj dovoljenj. Izdajatelj zahteva zasebno mapo na datotečnem sistemu s podporo trdim povezavam. Nedokončane mape brez končnega group.json ne uporabljaj.

Samo odobrena tablica v zaščitenih nastavitvah izbere **Pošlji pregledani katalog**. Uporabi potrjeni paket. Prenos ponovno preverja dovoljenja in po prekinitvi prepozna že prejete dele. Indeks odda zadnji. Prejemnik preveri ločeno kopijo. Samodejnega uveljavljanja v pacientovo mrežo ni. Za potrditev v resničnem okolju so potrebni preverjeni varnostni kopiji, neodvisna primerjava, preverba prikaza in preskus obeh smeri z odobrenimi vlogami.

## Zadnji skupni preizkus

[30f3c2e1 · GitHub Actions](https://github.com/trsavecdusan-wq/rehab2/actions/runs/50606764000) · 1.2.1098 / 11286 · [izvor in kontrolne vsote](BETA_1_PRIVATE_INPUTS_1098.json) · [predaja za štiri naprave](BETA_1_HANDOFF_1098.md). Uspešna razvojna gradnja DEBUG, 251 strežniških testov brez napak ali preskokov, 151 preverjanj potrditve profila, 14 pogodb Java, test sestavljenih razredov AAC02/SYNC03. Serije iz predhodnih zagonov niso prištete. Brez produkcijskih prijav, uporabe dejanskih podatkov ali fizičnega preizkusa.

- Ob prehodu v ozadje Android sprosti lokalne medije. Izrecen konec klica ostaja ločen od začasnega odhoda. Nadaljevanje zahteva preverjeno identiteto, veljavno rezervacijo in izbiro uporabnika. Za testni gostitelj v zasebni gradnji velja ločena omejitev izvora. Delovanje na pravih napravah ostaja odprto.
- Začasni nedostop do zunanjega pomnilnika zahteva nadaljevanje potrditve istega profila. Vzporedni posnetek je zadržan. Poskus obnovitve pacientovega profila na fizični napravi ostaja odprt.
- Skupna kontrola S0.8 obravnava vseh 88 zahtev. Delne izvedbe in preverjanje v CI ne pomenijo sprejema. Za dokončanje so potrebni pogoji iz vsake vrstice in ločena odločitev o uporabi.

## Prejšnji skupni preizkus 1096

[3ece97b9 · preverjanje na GitHubu](https://github.com/trsavecdusan-wq/rehab2/actions/runs/50586574464) · 1.2.1096 / 11284. 248 strežniških testov, 0 neuspešnih in 0 preskočenih. Pri zadnji gradnji so izvedena tudi preverjanja 60 + 28 vnosov, 12 pogodb Java, 53 testov lokalizacije, 234 preverjanj preklopa, slik in obnove, 51 preverjanj poti in 19 preverjanj oblik povabil. Ponovitve iz starejših gradenj niso prištete.

- [a0260797](https://github.com/trsavecdusan-wq/rehab2/actions/runs/50584915051) · šifrirana storitev, ponovni zagon in obvestila s simuliranim prevozom.
- [b3220446](https://github.com/trsavecdusan-wq/rehab2/actions/runs/50585361420) · povezava Androida, QR, odločanje pacienta in prva gradnja z novo oznako.
- [3ba6b54b](https://github.com/trsavecdusan-wq/rehab2/actions/runs/50586102179) · prejšnje oblike povabil, ločene poti AAC in razdelitev uporabniškega vmesnika.
- Zadnja sprememba pokriva tudi izgubljeno potrditev v čakalni vrsti, preprečevanje podvajanja, omejitev nadaljevanja na izvorno napravo in 19 vrst sintetičnih šifriranih zapisov. Preskus sloja prenosa ne potrjuje uporabe vseh vsebin na pravih napravah.

[Razvojni APK DEBUG](https://github.com/trsavecdusan-wq/rehab2/actions/runs/50586574464/artifacts/17349348788) · Izvor `3ece97b99d21b63a0b0337e81b57b983e4cac6e0`. Identiteta in podpis sta preverjena za to gradnjo. Ne uporabljaj je za nadgradnjo ali obnovo.

- SHA-256 APK `38390e01e4b519dd7b16a8cef13f4891b363b07f52d7c66a3c7cb3c78aef5e4a`
- SHA-256 razvojnega certifikata `86b51e6b14dcd786afc5606fe31a2b5f29b5e426db0812c074322e415671e5d4`
- Prvotni kandidat 1094 / 11282 je pripet na `ffa7a76f`. Postopek povrnitve ostane nespremenjen. Koda 11285 je rezervirana za ločeno izdelano obnovo po 11284. Ta obnovitveni paket še ni izdelan.

## Ločeni pogoji za nadaljevanje

- Odprta sta pregled prehajanja med profili pri resničnih opravilih v ozadju in neodvisna dostava vsebin v potrjeno namestitev. Vmesnik za oddelek je omejen na razvojno okolje. Produkcijska pot ni aktivirana.
- Zasebna infrastruktura zahteva preverjene identitete, ločeno namestitev HTTPS s trajno shrambo, varno upravljanje ključev, izdajatelja pravic ter ponudnika FCM in TURN. Za distribucijo sta potrebni še presoja pravic do virov in odobritev objave.
- Pred posegom na napravah so potrebni varna postaja, ločeni preverjeni kopiji tablic, kopiji telefonov ter preverjene ustrezne poti povrnitve. Za prvi skupni prenos je potrebna uporabnikova potrditev kataloga. Preizkusiti je treba fizično kamero QR, ponovni zagon, ozadje, zvok in medije, dostopnost, delovanje brez povezave ter nadgradnjo in povrnitev. Oddaljeni Xiaomi sledi svojemu protokolu.
- Od 60 osnovnih vrstic so za programski stolpec še vedno delni AAC02, SYNC03, AI20 in S0.8. Napredek pri dodatkih ne spremeni teh pogojev. Brez novih dokazov o fizičnem sprejemu.

## Predhodna razvojna gradnja z oznako 1094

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
| ROLE01 | WorkspaceActivity, WorkspacePanels, workspace-inbox.mjs, workspace-host.test.mjs | Kontakt pošlje prošnjo za povratni klic, terapevt z veljavno pravico povabilo k učenju. Pacient lahko oboje zavrne. Sprejem odpre obstoječi zaslon, brez samodejnega klica ali pripisa opravljenega učenja. | Preveriti prehod v pravo dejavnost in preklic med dejanjem v dejanskem Androidu. |
| ROLE02 | activity_main.xml, values/communicator.xml in values-w480dp/communicator.xml | Širine 320, 360 in 411 dp v izračunu ter nespremenjene vrednosti od 480 dp. | Preveriti pravi izris, dotik, različne velikosti pisave in samostojni zagon na ozkem telefonu. |
| ROLE03 | ProfileTransition, PatientProfileSwitcherTest, ProfilePathsTest | Pred preklopom sta potrebni lokalna potrditev skrbnika in sveža odobritev strežnika. Preklop izključi aktivni klic, ustavi spremljanje in zavrne zastarelo izbiro. Preverjeni obnova dnevnika in ločeni katalogi, fotografije ter govorne poti z enakimi imeni. | Preveriti celotno menjavo na nameščeni aplikaciji, tudi opravila v ozadju, predloge in predpomnilnik po smrti procesa. |
| DEV01 | patient-devices.test.mjs, profile-sync.test.mjs, workspace-host.test.mjs | Preizkus 20 članov, dodatne naprave z ločenimi identitetami in ločitev obsega telefonov. | Potrebna sta zasebni imenik odobrenih identitet in dejanski preizkus na napravah. |
| DEV02 | WorkspacePanels, workspace-link.mjs, workspace-host.test.mjs | Skrbnik upravlja svoje izdane povezave svojcev in terapevtov z ločenimi ID. Prikaže QR, preimenuje in prekliče posamezno napravo. Ista naprava lahko ponovi izgubljeni odgovor. Druga naprava ne more porabiti izkoriščene kode. | Preveriti skeniranje in neprekinjeno zamenjavo naprave na Androidu ter dostavo po preklicu. |
| DEV03 | workspace-host.test.mjs, calls.test.mjs, call-profiles.test.mjs | Dve ločeni poverilnici, isto razmerje in izključitev poznega sprejema. Preklic ene izdane povezave QR preživi ponovni zagon. Drugi telefon obdrži vlogo. | Preizkusiti obe dejanski napravi istega sogovornika, pridružitev in dostavo v ozadju. |
| DEV04 | [Preizkus iz 868](REMOTE_868.md) | Znan je zgodovinski izvor, ne dejanska namestitev. | Preverjanje štirih dokazil zahteva ločeno preverjanje arhiva, odtisa in obnovitve. HOLD do dokaza na napravi. Brez USB. |
| DEV05 | workspace-host.test.mjs, profile-sync.test.mjs | Dve sintetični tablici in dva telefona. En odgovor ob sočasni odločitvi, enako stanje po ponovnem zagonu, preklic ločenih naprav. Ločen preizkus podatkovne storitve za 19 vrst šifriranih zapisov, strani, ponovitev in konflikt. Telefon ne dobi zbirke. | Za prenos na naprave so nujni potrjen katalog, primerjava svežih šifriranih popisov in ločena odobritev SYNC. Fizična uskladitev je odprta. |
| SET01 | SetupCommitTest, SetupSession, setup-plan.test.mjs, PatientProfileSwitcherTest, ProfilePathsTest | 25 nevtralnih identifikatorjev. Nov profil ima ločeno mapo, stare poti ostanejo pri prvem lastniku. Preverjena obnova prekinjenega preklopa. | SetupCommit ima 151 sintetičnih preverjanj na osmih mejah pisanja. Potrebna je še prekinitev med pisanjem na pravi zunanji pomnilnik. |
| SET02 | InvitationReader, InvitationFormatTest, InvitationQr, workspace-link.mjs | Skener v ospredju, preverjanje izvora in ločeni nameni povabil. 19 preverjanj oblik povezav. Uporabnik potrdi povezavo. Strežniški test petih vlog preveri potek, zavrnitev napačnega profila in ponovitev istega prevzema. | Preveriti ostrenje, zavrnitev kamere, povratek po namestitvi in dejansko povezovanje z zasebnim imenikom. |
| SET03 | PatientSetupWizardActivity, PatientProfileSettings, ProfilePaths | Ločeni izbiri obeh jezikov, stran kontrol in odloženo pisanje fotografije ter ločena ključa mreže na profil. | Fizično preveriti zavrnitev, preklic in izpad med več zapisi. Preveriti predogled pretvorjene kopije na API 28+, na starejših ostane isti format. |
| SET04 | WorkspaceActivity, WorkspaceClient, ProfileTransition, PatientProfileSwitcher | Samo že obstoječi odobreni lokalni profil, brez izbire po imenu. Aktivno sejo omejujejo lokalni lastnik, izvor, pravice in revizija povezave. | Fizično preveriti menjavo pri dveh pacientih, ki imata isti kontakt, in zavrnitev poznega odgovora vmesnika. |
| DIST01 | [Predloga](distribution/preview.html) | Dostop predogleda in ločena zahteva za datoteko preverita veljavnost ter preklic. Predloga ostane zaprta. private-distribution.mjs izriše zasebni prenos v pomnilniku le po preverbi dveh podpisov in dokazil. | Potrebni so zasebni izvor HTTPS, identiteta gostitelja in odobrene pravice. |
| DIST02 | [Distribucija](DISTRIBUTION_AND_RIGHTS.md) | verifyInternalTransition primerja neodvisno podpisane preglede nameščenega in dostavljenega paketa. Loči nalagalni ključ od podpisnika aplikacije. | Potrditi pot ključa, izdajo in preizkus prehoda na trgovino. |
| LIC01 | feature-policy.mjs, profile-access.test.mjs | Štirje načrti in skupna podpisana pravica za več naprav. | Vključiti zasebnega izdajatelja in preveriti končne omejitve vseh funkcij. |
| LIC02 | profile-access.test.mjs | Povabljeni kontakt in trajna izjema na izmišljenem profilu. | Za dejansko trajno pravico je potrebna potrjena identiteta. Brez imen v kodi. |
| LIC03 | profile-access.test.mjs, WorkspaceClient | Iztek ohrani osnovne pravice. Oddelčni dodatek je ločen od osnovnega komunikatorja. | Izklop povezave in ponovni zagon preveriti na napravah. |
| LIC04 | [Inventar pravic](DISTRIBUTION_AND_RIGHTS.md) | Popis skupin in preverjevalnik dokazil za vsako vrstico neodvisnega popisa. rights_inventory iz podpisanega APK preveri popolnost pokritja. Dejanska presoja posameznih datotek še manjka. | Za vsak distribuirani vir zbrati dovoljenja pred objavo. |
| ORG01 | ward-desk.test.mjs, WorkspaceActivity | Dve postaji, ista oseba v dveh oddelkih, ločena obvestila in en sam uspešen prevzem. | Preveriti storitev z dejanskim imenikom in spremembo sobe. |
| ORG02 | workspace-host.mjs, workspace-identity.mjs, ward-routing.mjs | Izmena, odobritev konkretne naprave, nadomeščanje in preverjanje pred obvestilom. Preklic prepreči nadaljnje poizvedbe. | Zasebni imenik zaposlenih, izmen in dejanska dostava ob izteku pravice. |
| ORG03 | workspace.test.mjs, WardPictures, CallContactsActivity, WorkspaceActivity | VIDEO → Osebje oddelka, štirje simboli, prevzem in zaključek. Strežnik zavrne povezavo s kamero in mikrofonom za slikovne prošnje. | Preveriti dejanski prikaz na različnih napravah in sprejem pri zaposlenem. |
| DESK01 | workspace.test.mjs, tests/ward/rtc-probe.mjs | Štirje sočasni klici v gostovanem brskalniku z umetnimi viri, dve čakajoči zahtevi, obnova in spor ob prevzemu. Znova preverjeno na 30f3c2e1. | Fizični zvok, kamera, mobilno omrežje in TURN niso preverjeni. |
| DESK02 | WardWake, ward-notifications.mjs, workspace-host.test.mjs | Zagon časovnika nad shranjenimi oddelki, ponovna dostava in preklic. Dosegljivost po poteku običajnega utripa je omejena na veljavno naročnino, izmeno in identiteto. Potisni namig ne vsebuje imena. | Zasebni gostitelj in FCM, preveriti prebujanje zaprtega procesa, varčevanje energije ter zakasnitve. |
| DESK03 | ward-desk.test.mjs, WardAlert, WardWake | Ločeni dogodki oddaje, prejema, prevzema in zaključka. Delavec v Androidu pred obvestilom znova preveri pravice in čakalno vrsto. | Izmeriti dostavo v Androidu po izpadu in primerjati statistiko dejanskih prejemnikov. |
| DESK04 | workspace-host.test.mjs, ward-media.mjs, WorkspaceActivity | Trajno zaporedje dogodkov brez shranjenega SDP. Po ponovnem zagonu nova pogajanja. Izgubljena potrditev ohrani ID. Odprto zahtevo vidi le izvorna naprava istega profila. Sam ogled ne obnovi medijev. | Potrditi dejanski ponovni priklop po izgubi omrežja, zamenjavi procesa in prekinitvi Androida. |
| MOD01 | module-boundaries.test.mjs, ANDROID_CORE.json | Graf strežnika, 18 pogodb Java in šest vmesnikov Kotlin, vključno z odvisnostmi v istem paketu in seznamom prizadetih preizkusov. Ločeni prikaz dejanj, razčlenjevanje povabil, osebne poti, imenik, šifrirana shramba in dostava. | Meriti vpliv v dejanskem paketu in razširiti nadzor na še nepokrite robove ob njihovih spremembah. |
| MOD02 | WorkspaceOriginTest, profile-access.test.mjs, workspace.test.mjs | Vloge so ločene od pravic paketov. | WorkspaceContractTest preveri vidna dejanja vlog, workspace-host.test.mjs preklic učne dejavnosti ob ohranitvi klica. Preveriti izklop v vseh odvisnih vmesnikih in delovanje osnovnih funkcij. |
| MOD03 | InvitationFormatTest, workspace-host.test.mjs, MODULAR_ARCHITECTURE.md | Staro povabilo, prejšnja struktura shrambe, ponoven zagon in klic starega odjemalca. Izjema zahteva izrecno odobren enojni profil in ne sprejme tujega ID. | Preveriti nadgradnjo in povrnitev nameščene stare različice s kopijo ter neodvisno dostavo vsebin. |
