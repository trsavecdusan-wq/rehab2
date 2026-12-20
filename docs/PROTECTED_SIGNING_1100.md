# Podpisovanje za zasebni preizkus 858 → 1100

**ZADRŽANO.** Redni podpis, izdaja in namestitev so ločene odločitve. Ta veja ne odpira dostopa do rednega ključa. Obstoječi [OTA](RELEASE_SIGNING.md) ostaja nedotaknjen.

## F1 · predlog za edinega lastnika

Za zasebni F1 ima prednost [enotni postopek za en račun](F1_OWNER_RELEASE.md). Zaenkrat je pripravljen le preizkus odobritve, brez sprememb veljavnih nastavitev. Spodnji postopek za dve osebi ostaja dokumentiran kot prvotna zaščita in velja do odobrene uvedbe spremembe. Obstoječega okolja ne ustvarjajte znova.

## Prvotna nastavitev za dve osebi

1. V [Settings → Environments](https://github.com/trsavecdusan-wq/rehab2/settings/environments) izberite **New environment**. Ime je `novarehab-private-signing`. Kliknite **Configure environment**.
2. V **Deployment branches and tags** izberite **Selected branches and tags** in **Add deployment branch or tag rule**. Izberite **Branch**. Dovolite samo `codex/private-signing`, brez zvezdic in oznak. S tem dodate pravilo. Veje ne ustvarjajte.
3. Pod **Required reviewers** izberite enega zaupanja vrednega uporabnika za pregled. Vključite **Prevent self-review**, odkljukajte **Allow administrators to bypass configured protection rules** in shranite zaščito. Odobritev opravi druga oseba od sprožilca. Če manjka druga identiteta, zadržite podpis. Ne dodeljujte dostopa neznanim osebam.
4. **Environment secrets pustite prazne.** Ne brišite, prestavljajte, razkrivajte ali kopirajte obstoječih skrivnosti. Ne spreminjajte nastavitev za main, oznake izdaj, vidnost projekta ali pravice OTA. Če manjka nastavitev, ne odpirajte dostopa.

## F1 · sprožilec in odobritev

Pri obeh zagonih pregledanega commita 02614709 ([pregled pravil](https://github.com/trsavecdusan-wq/rehab2/actions/runs/50666246640) in [razvojni preizkus](https://github.com/trsavecdusan-wq/rehab2/actions/runs/50666246567)) sta bila začetni in dejanski sprožilec isti uporabniški račun kot lastnik. V pregledanem vzorcu 20 zadnjih ročnih zagonov je bil sprožilec prav tako lastnik. Trenutni povezovalnik nima ukaza za ločeni workflow_dispatch kot namestitev aplikacije. Podpis je zadržan. Ne dodajajte novega računa in ne izključujte preprečevanja samopotrditve.

[GitHub omogoča](https://docs.github.com/en/rest/actions/workflows#create-a-workflow-dispatch-event) sprožitev prek obstoječe namestitve GitHub App z dovoljenjem Actions write. Za takšno možnost bi moral upravljavec integracije zagotavljati dejanski [klic pod identiteto aplikacije](https://docs.github.com/en/apps/creating-github-apps/authenticating-with-a-github-app/authenticating-as-a-github-app-installation). Predlog velja samo ob neodvisni odobritvi varnostne politike za avtomatiziranega sprožilca. Brez novih pravic ali poverilnic v tej fazi.

Pri morebitni prihodnji podpori najprej preverite ločen preizkus brez skrivnosti na nenevarni definiciji. Ne uporabite obstoječega Android workflow_dispatch na main. Zahtevajte potrjeno namestitev in identiteto aplikacije, ujemanje dovoljenega vira in izvedenega commita, prvi poskus, enak [actor in triggering_actor](https://docs.github.com/en/actions/reference/workflows-and-actions/contexts) ter človeškega potrjevalca z drugim ID. Preverite tudi zgodovino odobritve za ta zagon in okolje. Akter ne sme potrditi svojega postopka ali obvladovati odobritve. Ponovitev opravila, osebni žeton, sprememba avtorja commita ali posredni sprožilec niso dokaz ločitve. Če politika zahteva dve osebi, aplikacija druge osebe ne nadomesti.

### Začasna zaščita pred uvedbo

Po neodvisnem preverjanju računa odprite [Settings → Rules → Rulesets](https://github.com/trsavecdusan-wq/rehab2/settings/rules). V meniju **New ruleset** uporabite **Import a ruleset** za vsako pregledano datoteko posebej ali vnesite ista pravila ročno. Pred shranitvijo preverite natančna imena vej, Active in prazen seznam izjem. [Navodila GitHub](https://docs.github.com/en/repositories/configuring-branches-and-merges-in-your-repository/managing-rulesets/creating-rulesets-for-a-repository).

- [branch-history.json](distribution/branch-history.json) za main in codex/development-package-f-g blokira izbris in prisilni prepis. Navadni razvojni zapisi ostanejo mogoči.
- [reserve-signing.json](distribution/reserve-signing.json) za codex/private-signing začasno prepove ustvarjanje, spremembe, izbris in prisilni prepis. Vklopite samo, če veja še ne obstaja. Za prihodnjo uvedbo je potreben ločeno odobren prehod na pravilo obveznega pregleda in zaščitene spremembe. Ne odpirajte začasnega okna brez zaščite.

Predlogi ne posegajo v oznake izdaj, definicije OTA ali ključe. Prisotnost pravil preveri bralno opravilo s pregledom veljavnih pravil za vsako ime veje. Ne potrdi odsotnosti izjem, celovitosti delovne postaje ali pravice do uporabe ključev. Iz zgodovinske zaščite vej ne sklepajte o osamitvi skrivnosti. Do neodvisnega pregleda vseh poti pisanja in varnega prehoda podpis ostane zaprt.

## Omejitev sedanjih postopkov

Pregledana [glavna veja](https://github.com/trsavecdusan-wq/rehab2/blob/56ffd1c40e3f2a73c9198fe732bb319a9c304bd7/.github/workflows/android.yml) ima za podpisni artefakt pogoj za vse veje zunaj pull requestov. To velja za zagone z navedeno definicijo. [Razvojna definicija](https://github.com/trsavecdusan-wq/rehab2/blob/9b572b5696f067c8fcd92ec36e7b11ebdc3bbd90/.github/workflows/android.yml) ima strožji pogoj za main. Obe imata ločeno objavo z oznako v*. Obstoječe podpisno opravilo izroči podatke za podpis tudi okolju gradnje. Nobene od teh poti ne uporabljajte za zasebni preizkus.

[Pravila GitHub](https://docs.github.com/en/actions/how-tos/deploy/configure-and-manage-deployments/manage-environments) omejijo samo opravila, ki se sklicujejo na okolje. [Repository secrets](https://docs.github.com/en/actions/reference/security/secrets) niso omejene na to okolje. Dodajanje enakih imen v okolje ne ukine starega dostopa. GitHub prek [API za skrivnosti](https://docs.github.com/en/rest/actions/secrets) posreduje le metapodatke. Starost vnosov ne dokazuje veljavnosti ali varnosti zasebnega ključa. Predhodni uspeh je potrjen za [arhivski 858](https://github.com/trsavecdusan-wq/rehab2/actions/runs/50670234444).

## Meja izvedbe

- Pred prvim zagonom je potreben ločen pregled lastništva, dostopov za pisanje, aktivnih sej, integracij, pravil vej in oznak, zgodovine sprememb postopkov in stanja ključev po incidentu. Lastnik mora potrditi načrt zaščite drugih dostopov in ohranitve OTA. Dokler je isti ključ dosegljiv nepregledanim postopkom, pogoj `exclusiveKeyAccess` ni izpolnjen. Brez odstranitve ali zamenjave ključev v tem koraku.
- Priporočena naslednja pot je ločena nadzorovana podpisna storitev z varno hranjeno kopijo istega ključa in enkratno odobritvijo. Alternativa je posebej odobren in pregledan prehod vseh obstoječih podpisnih poti na zaščitena okolja z ohranitvijo certifikata, preizkusom OTA in možnostjo povrnitve. Nobena pot ne predvideva pridobivanja vrednosti iz GitHubovih skrivnosti. Brez preverjenega vira ali odobrenega prehoda ostane HOLD.
- Predlagano vejo rezervirajte šele po ločeni odobritvi pravil, ki zahtevajo neodvisen pregled sprememb, blokirajo prisilno pisanje in izbris. Ne razvejajte starega postopka z main. Za ročni zagon GitHub zahteva definicijo workflow_dispatch na privzeti veji. V tem koraku je ne dodajamo. Ob poznejši uvedbi dopustite le pregledan nespremenljiv commit, gostovan izvajalnik, brez objav, deljenega predpomnilnika ali gradnje s ključi. Vsa dejanja pripnite na celotne odtise. Za zasebno dostavo ne uporabljajte artefaktov javnega repozitorija.
- [Preverjanje para](../tools/protected_signing.py) je modul za ločenega zaupanja vrednega gostitelja. Ne dobi gesel ali zasebnega ključa. Gostitelj iz neodvisnega vira pridobi odtis odobritve in posreduje `authority.current()` z živimi metapodatki okolja, pravili, veljavnostjo pregleda, akterjema ter potrjenim commitom in številko zagona. Manjkajoči podatki se obravnavajo kot ovira. Če REST ne vrne podatka o prepovedi obvoda, ga mora neodvisno potrditi pooblaščen pregledovalec. Brez ugibanja privzetih vrednosti. Nobenega polja ne črpajte iz paketa, podatkov sprožilca ali nepodpisanih trditev izvajalca gradnje.
- Gostitelj mora uveljaviti trajno atomsko enkratno porabo `authority.consume(run, pin)`, zadržanje po preklicu in ločitev pregledovalca od izvajalca. `signer.public_certificate_der()` posreduje javni certifikat. `signer.sign(src, dst, sha256, cert)` mora sam preveriti odtis, avtorizacijo in identiteto ključa, podpisati samo pregledane bajte ter ohraniti zasebni ključ v svoji zaščiteni meji. V repozitoriju je priključen samo sintetični testni dvojnik. Simuliranih vhodov nikoli ne uporabite za pravo odobritev.
- Za [vhodne datoteke in dokazila](REMOTE_858.md) velja izvor 1f3d84f7 in ločena obnovitvena pot 8c8e3fe0. Preglejte pravice vsebin, dejanski podpis in preverjeni kopiji, rezervacijo 11288/11289 ter razliko pri obnovitvi. Dovoljenje velja največ eno uro. Na zasebnem začasnem nosilcu pripravite izključno prazno mapo za en par, pravice 0700. Obe datoteki se predata šele po skupni preverbi. Ob prekinitvi zavrzite izolirani nosilec. Pravilni podpis ne dovoli prenosa ali namestitve. Pri distribuciji znova preverite ločeno dovoljenje prejemnika in točno napravo.

## Merila

Preizkus uporablja začasne certifikate in sintetični APK. Zahteva zavrnitev napačne veje, oznake, ponovljenega zagona, samopotrditve, širšega pravila, preklica, napačnega certifikata in delnega podpisa. Odobritev pravega okolja, lastništvo rednega ključa, neodvisna zasebna storitev in preizkus obnovitve na dejanskih podatkih ostajajo samostojni pogoji.
