# BETA 1 · priprava 1.2.1094 pred prvim priklopom

**ZADRŽANO.** Ta postopek ne zaganja podpisovanja, ADB, sinhronizacije ali namestitve. Pri vseh 60 zahtevah veljajo [register](FEATURE_REGISTER.md), [stalna pravila](../AGENTS.md) in [fizični sprejem](BETA_1_PHYSICAL_CHECKLIST.md). Vse izpolnjene popise, arhive in dokaze o dostopu hrani zasebno, zunaj GitHub in CI.

## Vhodi za zasebno gradnjo in vrnitev na 1092

[Strojno berljiva predloga](BETA_1_PRIVATE_INPUTS_1094.json) pripne tri različne izvore. [Vrstni red na napravah](BETA_1_PHYSICAL_CHECKLIST.md#vrstni-red-in-dokaz) in [prazni delovni list za 60 zahtev](BETA_1_PHYSICAL_60.csv) sta namenjena poznejši fizični fazi. Predloga ni dovoljenje za podpis. Izpolnjene kopije naj ostanejo v zasebni evidenci. Vrednosti Git blob označujejo izvorne datoteke. Za dejanske APK se ločeno zahteva SHA-256.

| Namen | Pregledani izvor | Paket in pogoj |
|---|---|---|
| Redna izdaja | [ffa7a76f](https://github.com/trsavecdusan-wq/rehab2/commit/ffa7a76f752192109b2231477fc17c8c41e083b8) | com.rehab2 1.2.1094 / 11282, release |
| Vrnitev na izvor 1092 | [Podpisana gradnja 50401793222](https://github.com/trsavecdusan-wq/rehab2/actions/runs/50401793222) pri 8c5cf879 | com.rehab2 1.2.1092 / predlog 11283. Velja samo ob ujemanju namestitve in dokazu združljivosti. |
| Začasni bralnik S0.3 in preverjevalniki | [b1f6d24c](https://github.com/trsavecdusan-wq/rehab2/commit/b1f6d24cb445ac6fa8c7e91cc5acc1e785f5968a) | com.novarehab.s0backup, API 26 ali več. Vključuje že podpisano redno izdajo. |

[Dokumentirani odtis 1092](BETA_1_1092.md) je skupna zgodovinska referenca. Ne dokazuje, da je na posamezni napravi še enaka namestitev. Če se razlikuje paket, podpis, celoten odtis ali izvorna različica, se ta načrt za zadevno napravo ustavi. Za drugačno izvorno različico potrebuješ posebej preverjen obnovitveni par. Predhodni obnovitveni paket 11281 je pod 11282 in ni veljavna povrnitev po tej nadgradnji. [Android preverja naraščanje kode različice](https://developer.android.com/studio/publish/versioning).

### Zasebna predaja brez objave

1. Repozitorij rehab2 je javen. V njem ne zaganjaj podpisovanja z resničnim ključem, tudi če je ime opravila zasebno. Uporabi vnaprej odobreno zasebno okolje GitHub Actions na gostovanih izvajalnikih. Ne dodajaj ključev v izvorno vejo. Odgovorna oseba v Settings → Environments preveri omejitev na točno zaščiteni vir, neodvisnega pregledovalca, prepoved samopotrditve in obhoda ter dostop do podpisnega sredstva samo po odobritvi. [GitHub opisuje omejitve posameznih paketov](https://docs.github.com/en/actions/reference/workflows-and-actions/deployments-and-environments). Če take zaščite ni mogoče zagotoviti, se postopek ustavi brez spreminjanja naročnine.
2. V vsakem novem čistem opravilu preveri polni SHA iz predloge, Git blob ustrezne datoteke in uporabljene odvisnosti. Pripni pregledane različice dejanj na polne SHA, prepovej vnos kode iz zahtev za združitev, samodejno objavo, javne artefakte in pravice pisanja v repozitorij. Loči izvajalnika za Gradle od podpisnika. Slednji ne sme izvajati skript iz paketa ali prevzeti nepreverjene izvorne kode.
3. Na izvajalniku brez zasebnega podpisnega ključa pripravi ločeni gradnji release. Uporabi JDK 17, Gradle 8.7, Android SDK 34 in odobreno odjemalsko konfiguracijo Firebase za com.rehab2. Gradle zahteva podpis in konfiguracijo, zato za vmesni podpis uporabi izključno začasni certifikat. Oba izhoda ostaneta ločena. Ne pošiljaj obnovitvenega APK v redni kanal.
4. Redni izvor ostane nespremenjen. Pri obnovitvi najprej neodvisno preveri, da je 11283 prosta v celotni zasebni evidenci gradenj in dovoljena za to operacijo. V ločeni začasni kopiji natančnega izvora 1092 sme biti v `app/build.gradle` spremenjena le vrstica 40 iz `versionCode 11280` v `versionCode 11283`. Pred Gradlom preveri, da je natanko ena zamenjava in se celotna druga vsebina ujema z izvorom. Ne spremeni versionName. Če je številka zasedena, ga ne podpiši. Shrani odtis razlike in obeh rezultatov v zasebno evidenco. Nobena liha koda ni privzeta namestitev.
5. Ločeni podpisnik po neodvisni potrditvi izvora in odtisov prejme samo pregledani poravnani APK. Za vsak izhod uporabi drugo datoteko. Podpisni ključ je originalni, brez izpisa gesel ali hranjenja v artefaktu. Zabeleži odtis APK, odtis podpisnika, izvor, način gradnje in identifikator odobritve. [Po podpisu datoteke ne spreminjaj](https://developer.android.com/tools/apksigner). Zunaj podpisnika preveri vsako podpisano datoteko z ustreznim predhodnikom. Pri vrnitvi preveri tudi vsebino glede na vmesno obnovitveno gradnjo, nato ujemanje s trenutno namestitvijo po postopku spodaj.
6. Šele nato v drugem izoliranem opravilu brez ključev pripravi `tests/beta-s0/backup-reader/build.sh` s podpisanim rednim APK kot vhodom. Pred odobritvijo bralnika in po podpisu preveri SHA-256 vgrajenega `assets/candidate.apk` proti odobrenemu rednemu APK, lasten odtis paketa, certifikat, cilj instrumentacije com.rehab2 in ustrezen SDK. Tudi bralnik ostane zaseben. Obstoječega pomožnega paketa ne odstranjuj in ne uporabi možnosti ResumeReader brez neodvisnega dokaza o izvoru in ločene odobritve. Za novo začasno namestitev je predvidena odstranitev samo bralnika, ustvarjenega za isti postopek.
7. Pred posegom na dejanskih napravah dokaži pot 1092 → 1094 → obnovitvena 1092 na ločeni sintetični kopiji. Preveri popolnost RHB1, zunanjo shrambo, dostop do ključa, prekinitev in poln pomnilnik. Ista različica SQLite v obeh izvorih še ne potrjuje berljivosti spremenjenih datotek, stikov, zaščitenih nastavitev in podatkov po vrnitvi. Ob neznani vsebini ali `SNAPSHOT_UNREVIEWED_STORAGE` ustavi poseg. Ne izključuj datotek. Vrnitev kode in vrnitev podatkov sta ločena postopka. Ohrani tudi spremembe po nadgradnji. Ne izvajaj samodejne povrnitve.

## Kandidat in podpis

- Izvor aplikacije je izključno `ffa7a76f752192109b2231477fc17c8c41e083b8`. Paket `com.rehab2`, različica `1.2.1094`, redna soda koda `11282`. [Regresija](https://github.com/trsavecdusan-wq/rehab2/actions/runs/50546735508) in [gradnja debug](https://github.com/trsavecdusan-wq/rehab2/actions/runs/50547250902) sta zgodovinska dokaza za izvorno kodo. Razvojni APK ima `approvedForInstall=false`. Ne prepisuj mu podpisa.
- Pred posegom razreši varnost računalnika in računov. Z neodvisnega zaupanja vrednega sistema preveri izvor, pooblastila, uporabljene odvisnosti, zgoščene vrednosti dejanj in zgodovino dostopov do podpisovanja. Ob dvomu o ključu zadrži postopek. Ne ustvarjaj nadomestnega ključa za že nameščeno aplikacijo.
- Trenutni `android.yml` na razvojni veji ne podpisuje rednih APK. Ne sproži oznake v*, izdaje ali združitve v main. Ne širi dostopa razvojnih vej do skrivnosti. Pred podpisom je potreben ločeno pregledan zasebni postopek v GitHub Actions na gostovanem izvajalniku, z ročno odobritvijo zaščitenega okolja, nespremenljivim vhodnim SHA in brez pravic za objavljanje. Ob neustreznih pravicah ali odsotnosti zaščite se postopek konča.
- Za zasebno gradnjo uporabi čist prevzem natančnega SHA brez shranjenih poverilnic. Pred vsakim dostopom do podpisnih sredstev preveri HEAD in zahtevano različico. Preveri tudi, da odobrena konfiguracija odjemalca Firebase ustreza paketu. Brez strežniških poverilnic in produkcijskih podatkov. Izvor zahteva podpis pri nalogi `app:assembleRelease`. Prednost ima ločitev gradnje od dejanskega podpisovanja, pri kateri se na izoliranem izvajalniku za gradnjo uporabi samo začasni testni ključ. V ločenem zaščitenem opravilu po pregledu izvora in artefakta uporabi preverjeno orodje apksigner in izvirni podpisni ključ. Tam ne izvajaj kode repozitorija. Ključa, gesel in obnovitvenih podatkov nikoli ne podajaj kot ukazne argumente ali v artefakte in dnevnike.
- Pred zasebno predajo na končni datoteki preveri `apksigner verify --verbose --print-certs`, `aapt dump badging` in SHA-256 APK. Zahtevaj enega veljavnega podpisnika, pravilen paket, različico in kodo, brez debuggable ali testOnly. Ne zamenjaj SHA-256 APK, arhiva ZIP in certifikata. Zgodovinski SHA-256 certifikata iz razvojnega poročila za 1044 je `b253edef6ab6de917e70961c65d4d8b3cbc4727cbab109c6e9319e521583c51b`. Neodvisno ga potrdi z znanim zaupanja vrednim podpisom in vsako živo namestitvijo. Neujemanje ustavi poseg. Shrani zasebno potrdilo s SHA izvora, številko zagona, rezultati, podpisom in hashom APK. Ne nalagaj podpisanega kandidata v javne artefakte.

### Ločeno preverjanje kandidata in povrnitve

[Preverjevalnik](../tools/verify_private_candidate.py) je bralen. [Vaja](https://github.com/trsavecdusan-wq/rehab2/actions/runs/50551632791) je uporabila minimalen paket s sintetično vsebino ter dva začasna certifikata brez objave. Pravi paket še čaka na podpis.

1. V zasebnem okolju pripni pregledano kopijo preverjevalnika in Android Build Tools 34.0.0. Uporabi Python 3.11 ali novejši. Na preverjenem gostovanem izvajalniku brez pravih podpisnih ključev preveri HEAD s polnim SHA aplikacije. Povezavo med izvorom in artefaktom dokaži z neodvisnim preverjanjem potrdila o gradnji in natančnega SHA-256 paketa. Argument `--commit` sam ne dokazuje izvora.
2. V naslednjem primeru so vrednosti parametrov javni identifikatorji in poti v zasebnem okolju. Pridobi jih ločeno iz potrjenega zapisnika, brez samodejnega zaupanja vhodni datoteki.

```bash
set -euo pipefail
verify=(python3 -I /trusted/verify_private_candidate.py
  --tools "$ANDROID_HOME/build-tools/34.0.0"
  --commit ffa7a76f752192109b2231477fc17c8c41e083b8
  --staged "$STAGED_APK" --staged-sha256 "$REVIEWED_SHA256"
  --staging-cert "$REVIEWED_STAGING_CERT")
"${verify[@]}"
```

3. Po uspehu naj odgovorna oseba preveri odtis, izvor ter vsebino. Šele nato odobri zasebno opravilo podpisovanja. Podpisnik mora znova preveriti potrjeni SHA-256 in uporabiti ločeno izhodno datoteko. Na tem izvajalniku ne prevzemaj kode razvojne veje, ne izvajaj Gradla, ne uporabljaj javnih artefaktov. Ključ ostane v odobrenem podpisnem okolju. Poravnavo preveri pred podpisom. Po podpisu vsebine ne spreminjaj.
4. Izven opravila s ključem znova preveri kandidat in primerjaj podpis, vrednosti iz manifesta ter vse nespremenjene sestavine arhiva razen podpisnih vnosov. Potrdi pričakovani certifikat iz neodvisnega zaupanja vrednega vira.

```bash
"${verify[@]}" --signed "$SIGNED_APK" --expected-cert "$TRUSTED_CERT"
```

5. Šele na odobreni ločeni postaji pri vsaki napravi posebej uporabi zasebno prebrane pakete. Ne prenašaj nameščenega APK ali popisov v GitHub Actions. Preverjevalnik predvideva samostojni APK. Pri deljenih paketih ali nepričakovanih različicah ustavi postopek do pregleda celote.

```bash
"${verify[@]}" --signed "$SIGNED_APK" --expected-cert "$TRUSTED_CERT" \
  --installed "$INSTALLED_APK" --recovery "$RECOVERY_APK" \
  --recovery-sha256 "$REVIEWED_RECOVERY_SHA256"
```

6. Pri različni izvorni različici uporabi njej pripadajočo obnovitveno gradnjo. Ujemanje imena izvorne različice in višja liha koda sta nujna za ta postopek. Preveri še dejanski izvor obnovitvene kode, združljivost podatkov in obnovo iz kopije. Preverjevalnik nikoli ne odobri namestitve. Ob napaki ni nadaljevanja ali samodejne menjave ključa.

## Zasebni zapis za vsako napravo posebej

Za SM-X306B, VOG-L29 in SM-T575 pripravi vsakokrat nov zapis. Začetno stanje vseh polj je NEPREVERJENO. Zastareli podatki in prejšnji sprejem ne zadoščajo.

1. Šele po varnostni odobritvi in preverjanju virov sledi AGENTS.md. Zabeleži čas, stanje ADB, model, zasebno potrjeno serijsko številko, Android in SDK. Uporabi samo izbrano napravo. Ob offline ali unauthorized zadrži njene korake.
2. Preveri dejanski paket, name, code, vse dele namestitve in podpis. Zahtevaj kodo pod 11282, potrjen izvor in znano pot migracije. Zabeleži prosti RAM, prosti prostor v podatkovni shrambi in na vsakem uporabljenem zunanjem nosilcu. Za oceno prostora upoštevaj začasni APK, razširjeno aplikacijo, podatkovno kopijo, delovno kopijo, varno obnovitev ter ohranitev izvirnika. Ob neznani potrebi ali premalo prostora ne nadaljuj.
3. Potrdi veljavno skrbniško sejo skozi aplikacijo in pravice za profil. Brez zapisovanja PIN-a, novega zaklepa, spreminjanja zaščite ali ponovne vezave telefona. V tem koraku ne nameščaj niti pomožnega bralnika.
4. S0.3 · Uporabi samo [novi bralnik RHB1](../tests/beta-s0/backup-reader/README.md) z [ustreznim postopkom Windows](../tools/Invoke-RehabColdBackup.ps1). Zahtevaj posebej odobrena ReaderHash in CandidateHash podpisanega vgrajenega APK. Odtisov ne pridobivaj iz nepreverjenega vhoda. Vsak poskus potrebuje nov ključ in novo mapo. Najprej preveri Androidovo dostopnost imenika na zunanjem pomnilniku, prekinitev prave povezave v izolirani vaji in odstranitev začasnega bralnika. Preveri tudi dostopnost ključa v odobrenem okolju za obnovo. DPAPI je vezan na lokalni uporabniški račun. Sama kopija datoteke DPAPI na drug računalnik ne zadošča. Preveri izvirni podpis bralnika, njegove pogoje in veljavno odobritev za uporabo. Šele nato pripravi in preveri svežo šifrirano kopijo celotnega profila, vključno z zunanjimi nosilci in dostopom do ključa. Neznana vsebina zadrži nadgradnjo.
5. Za vsako različno izvorno različico posebej identificiraj preverjen izvor, ki zna prebrati obnovljeno shemo. Pripravi zasebni obnovitveni APK z enakim paketom in certifikatom. Potrebuje višjo prosto liho kodo od 11282 in od dejanske namestitve. 11283 je le možen kandidat po preveritvi zasedenosti. Poveži ga z izvorno različico, hashom in dokazom združljivosti kopije. Ne zanašaj se na starejši APK z nižjo kodo. Pred posegom dokaži obnovo na ločenih sintetičnih profilih, tudi ob prekinitvi in polnem pomnilniku. Primerjaj vsebino, glasove, povezave in statistiko po ponovnem zagonu. Obnovitveni APK se ne namešča kot redna nadgradnja.

## Predlog uskladitve brez zapisovanja

Primerjaj dva sveža, ločeno identificirana popisa in dokazano članstvo v istem profilu. Zabeleži čas, revizijo in prstni odtis vsakega popisa samo zasebno. Orodje `compare_profile_inventory.py` poda števila po skupinah datotek. Ne potrdi aktivnih povezav, zasebnih nastavitev ali statistike. `Compare-RehabArchives.ps1` zahteva lokalni prevajalnik in ni dovoljen na omejeni postaji. Osebnih arhivov ne prenašaj v GitHub Actions. Od 8a693638 primerjava šifriranih kopij ločeno šteje različne dokumente nastavitev uporabe, klicev, govora, prikaza, ostale nastavitve ter slikovne, zvočne in druge datoteke. Razlika celotne baze ne pomeni razlike določenega dogodka. Vsebinski pregled statistike zahteva pregled stabilnih identitet dogodkov v odobreni seji. Manjkajoči popis ostane nepreverjen.

| Področje | Primerjaj | Predlog ob razliki |
|---|---|---|
| Mreža in podikone | Vseh 25 mest, prvih pet stalnih, pomenske ID, starše, povezave, vrstni red otrok, strani in NE | Zadrži obe obliki do potrjenega kataloga. |
| Slike | Osebne in sistemske vire, izbrani slog in dejansko uporabljeno sliko | Ohrani izvirnike. Osebna slika ima prednost. Prazna povezava ne pomeni izbrisa. |
| Govor in besedila | SL in UK, napis, govorno besedilo, izbrani glas, hitrost in datoteke | Loči potrjeno osebno izbiro od obnovljivega predpomnilnika. |
| Nastavitve, stiki in spomin | Dovoljena polja, revizije, potrjene izbire in izbrise | Lokalni PIN, dovoljenja, ključi in strojna oprema ostanejo lokalni. |
| Statistika, klici, učenje, poročila | Izvor dogodka, stabilni ID in vsebino | Enak dogodek šteje enkrat. Različni vsebini istega ID sta konflikt. Seštevkov brez dogodkov ne seštevaj. |

Za vsako vrstico loči enako, samo na prvi, samo na drugi, spremenjeno, nerešeno in nepreverjeno. Ne sklepaj o novejšem zapisu samo iz ure ali odsotnosti datoteke. Nobena naprava nima prednosti. Ob spremembi popisa razveljavi predlog. Uporabi le uporabnikov potrjeni katalog po razrešitvi vseh sporov in dokazani povrnitvi. Telefon dobi samo polja svoje vloge. Ta faza se konča brez zapisa na naprave.

## Kontrolni postopek za obe tablici in telefon

Orodja spodaj so namenjena preverjeni zasebni postaji po varnostni odobritvi. V CI sodijo samo sintetični primeri. Orodja ne upravljajo naprav. Ne zaganjaj jih nad osebnimi podatki na računalniku z odprtim varnostnim incidentom. Priprava ne vključuje prenosa na strežnik.

### Pred prvo povezavo USB

1. Zaupanja vredna postaja ima dokazljivo podprt sistem in aktualne varnostne popravke. Primerjaj `winver` in zadnjo uspešno varnostno posodobitev z [Microsoftovim seznamom izdaj](https://learn.microsoft.com/en-us/windows/release-health/release-information). Pri Windows 10 Pro 22H2 dokumentiraj veljavnost ESU in dejansko nameščene popravke. Druga možnost je neodvisna, preverjena in posodobljena postaja.
2. Na prizadeti postaji zahtevaj zaključen pregled incidenta. Iz obstoječih dogodkov Windows Defender → Operational poveži začetek 1000 in konec 1001 po identifikatorju pregleda ter preveri vrsto pregleda. [Dogodek 1002](https://learn.microsoft.com/en-us/defender-endpoint/troubleshoot-microsoft-defender-antivirus) pomeni prekinitev. Če dokaz že obstaja, pregleda ne ponavljaj. Preglej le spremembe od zadnjega veljavnega izvida, odprta opozorila, izvor zagona, neuspešne ukrepe in nove izjeme. Čist izvid sam ne dokaže celovitosti sistema. Če zaupanja ni mogoče obnoviti, uporabi drugo varno postajo. Pred morebitno obnovo sistema najprej neodvisno preveri dostop do šifriranih kopij in ključev DPAPI.
3. Na neodvisni postaji preveri dejavnost računov, nedavne seje, spremembe pooblastil in dnevnik dostopov do podpisovanja. Ne zaupaj podpisnemu ključu samo zaradi pravilnega javnega odtisa. Ob sumu izpostavitve zadrži podpis do preiskave. Ne menjaj ključa samodejno.
4. Po odobritvi fizične faze sledi [pravilom postaje](WORKSTATION_SAFETY.md). Pred delom uporabi samo svež `tools/Invoke-RehabLightCheck.ps1 -Task Status` in upoštevaj vse pragove. Ohrani `.novarehab-remote-only`. Nizka obremenitev ne dokazuje varnosti.

### Zasebna primerjava in odločitve o slikah

- Za vsako tablico zajemi ločeno kopijo in svež popis. Po uspešnem preverjanju arhivov uporabi `CompareProfileArchives` in `compare_profile_inventory.py`. Oba popisa morata biti zajeta neodvisno in vezana na ustrezno napravo. Preveri izvoz dejanskega profila in ločene osebne vezave. Samo primerjanje datotek ne pokaže vseh trenutno prikazanih slik.
- Zasebni delovni imenik mora biti zunaj repozitorija, zaščiten in brez samodejnega nalaganja. Ukaze izvajaj na zaupanja vredni kopiji orodij s Python 3.11 ali novejšim. Poti so primeri. `--manifest` je manifest preverjene zbirke 0.6, ob katerem ostaneta mapi `REALISTIC` in `ILLUSTRATED`.

```bash
python3 tools/plan_soca06_mapping.py --manifest "$PACK/manifest.json" \
  --catalogue "$FIRST" --second-catalogue "$SECOND" --output "$PRIVATE/differences.json"
```

- Preglej položaje, stike, pomene, prehode, napise, govor, sliko in oznake osebnih vezav. `home_equal=null` pomeni, da primerjava izvornih mest ni mogoča. `catalogue_order_equal` primerja le vrstni red zapisov. Ob neujemanjih ohrani obe obliki. Ne izbiraj glavne tablice. Sporni cilji, neznani viri in osebne slike se ne prevežejo.
- Šele po pregledu pripravi zasebni JSON z odtisi `source_manifest_sha256`, `stored_catalogue_sha256`, `second_catalogue_sha256` iz poročila, `confirmed=true` in objektom `decisions`. Za vsak ID zbirke vpiši `"KEEP"` za ohranitev ali objekt s polji `concept` (ciljni ID), `image` (shared_image_id), `styles` (samo pregledani ključi realistic oziroma illustrated z odtisi SHA-256), `meaningReviewed=true` in `personalChecked=true`. Pred tem mora pregled zajeti obe dejanski osebni vezavi, pomen v kontekstu, govor in tekst v SL in UK ter zadržane grafične izreze. Izpuščeni slog ohrani obstoječi vir.
- Ponovi isti ukaz z dodatkom `--review "$PRIVATE/decisions.json"` in novim imenom izhoda. Nastane izključen predlog za `GraphicStyleStore.Binding`. Aktivacija ni dovoljena. Preverjanje odtisa še ne potrjuje pravilnega pomena ali dekodiranja PNG.
- Ločeno pripravi končni potrjeni skupni katalog in sveži popis vsake naprave po [postopku dodelitve](PROFILE_ENROLLMENT.md). Izvoz slikovnih odločitev ni indeks `ReviewedCatalog`. Sprememba katerega koli vira zahteva nov pregled. Na poskusnem profilu preveri začasno shrambo, obe smeri, izpad in ponovitev, sočasna urejanja ter ohranitev izvirnikov. Ob konfliktu ali preklicu zadrži aktivacijo.

### AI20 · ocena meritev brez vklopa modela

`python3 tools/check_beta_evidence.py model politika.json meritev.json` preveri samo lokalne meritve. Politiko izberi neodvisno pred meritvijo. Oba dokumenta vsebujeta enake vrednosti `device` (model naprave), `artifact`, `model`, `system` (SHA-256 aplikacije, modela in identitete sistemske gradnje brez osebnih podatkov), `language` (sl ali uk), `channel` (call ali ambient). Ne vključuj osebnih izjav.

- Politika vsebuje `start`, `end` (sekunde UTC), `runs` (vsaj 20 meritev za P95), `maxP95ms`, `maxMiB`, `minSeconds`, `maxExtraMWhPerHour`. Zgornja meja P95 je čas čakanja obstoječe poti 80 ms. To ni izmerjen rezultat.
- Meritev vsebuje `measuredAt`, `latencyMs` (seznam), `peakMiB`, `seconds`, `baselineMWh`, `assistedMWh`. Uporabi dve enako dolgi ponovitvi enake naloge z enakimi pogoji napajanja in enako svetlostjo zaslona. Zabeleži porabljeno energijo vsake, ne stanja baterije v odstotkih.
- Koda izhoda 0 potrjuje le skladnost meritev, 1 preseženo mejo, 2 neustrezne podatke. Nobena ne omogoči modela, ne dovoli zunanjega prenosa in ne nadomesti ločene privolitve ali proračuna.

### S0.8 · preverjanje verige dokazil

Za vsako napravo posebej uporabi zasebno mapo z imenom modela pod isto korensko mapo. Tja sodijo le naslednji dokumenti in šifrirani arhiv. Ne premikaj izvirnikov, ključev ali delovnega imenika DPAPI.

1. `package.json` je točen standardni izhod zadnjega popolnega preverjanja z `--installed` in `--recovery`. Vključuje odtisa obeh APK, njun paket, različici in kodi.
2. `result.json` in arhiv z izvirnim imenom `.rhb` sta iz istega uspešnega postopka ColdBackup. Odtis kandidata v bralniku mora ustrezati redno podpisanemu APK. Ista kopija ne sme predstavljati dveh naprav.
3. `rehearsal.json` evidentira ločeno dejansko preverjanje obnovitve. Vsebuje `device`, `verifiedAt`, `expiresAt` (sekunde UTC) ter odtise SHA-256 `backup`, `candidate`, `original`, `recovery`, `packageReceipt`, `backupReceipt` za arhiv, tri APK in obe predhodni datoteki JSON v tem vrstnem redu. Odgovorna oseba potrdi vsak izid posebej z logično vrednostjo v `keyAvailable`, `restoredSeparately`, `externalVerified`, `interruptionSafe`, `outOfSpaceSafe`, `contentCompared`, `identityChecked`. Ne prepisuj privzetih vrednosti. Hrani dejanske dokaze ločeno. Orodje samo ne izvaja obnove.
4. V neodvisno pregledanem zasebnem dokumentu pripravi po en ključ SM-X306B, VOG-L29 in SM-T575. Vsaka vrednost je objekt z odtisi `candidate` (isti redni podpisani APK), `reader` (odobreni pomožni APK) in `review` (preverjeni rehearsal.json). Odtise izrazi s 64 malimi šestnajstiškimi znaki.
5. `python3 tools/check_beta_evidence.py devices odobritve.json "$PRIVATE"` preveri ujemanje in ponovno izračuna odtise kopij. Izpis je omejen na modele in stanja. `CONSISTENT` pomeni notranjo skladnost podatkov. Ne zagotavlja resničnosti zapisov, izvora ključev ali varnosti računalnika. Napake obravnavaj za vsako napravo posebej. Za končni sprejem so dodatno obvezna dokazila vseh ostalih 59 vrstic registra, dejanske funkcije na napravah in potrditev uporabnika.
