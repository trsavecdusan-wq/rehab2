# NovaRehab – stalna pravila za redne testne nadgradnje

## Pacientkin uporabniški vmesnik

Pacientka ne zna brati. Na njenih zaslonih, v igrah in med videoklicem naj izbira po slikah. Besedilo za upravljanje sodi v nastavitve. V komunikatorju naj bo izbirni napis za svojce ločen sloj čez spodnji del slike. Izklop napisov ne spremeni okvirja slike, položaja tipke, govora ali opisa za dostopnost. Ohrani opise za dostopnost, govor, osebne fotografije in številko zgrešenih klicev. Preveri tablični in telefonski prikaz. Stik lahko uporablja besedilo. Igre lahko predlagata oba udeleženca dvostranskega klica. Ne uvajaj konferenc.

## Zadnja odločitev lastnika · zasebna nadgradnja po 1.2.1108

Ta odločitev ima prednost pred starejšimi navodili o samodejnih namestitvah, zaporedju naprav in P-001.

- P-001 je ustavljena. Lastnik je preklical trajno dovoljenje za `com.rehab2.test`. Po ločeni potrditvi je bil TEST odstranjen s SM-X306B. Ne gradi, nameščaj ali nadgrajuj ga več. Ostane samo `com.rehab2` s številčenjem 1.2.x.
- Prva zasebna nadgradnja brez USB je dovoljena za pripravo samo za SM-X306B iz 1.2.1108 / 11296. Uporabi docs/PRIVATE_OTA_F1.md in posamezno dodelitev po preverjeni identiteti naprave. Javni OTA ostane nespremenjen. SM-T575 in telefon ostaneta brez posegov in z dosedanjimi pravili.
- Na SM-X306B so manjši popravki lahko brez sveže kopije prek USB samo ob nespremenjeni obliki podatkov, obstoječi preverjeni kopiji in ustrezni povratni različici za točen izvor. Ohraniti je treba ikone, slike, stike, nastavitve in PIN. Za povrnitev zahtevaj ločeno dovoljenje.
- Preizkusi samo z izmišljenimi podatki na GitHubu. Pred spremembo živega strežnika se ustavi, opiši spremembo, vpliv na klice in potrebna dejanja lastnika. Ne zahtevaj ključev, žetonov ali gesel v pogovoru.
- Pred zaščitenim podpisom na GitHubu počakaj na dodatne pripombe lastnika. Ena lastnikova potrditev na različico v zaščitenem okolju. Namestitev potrdi lastnik na tablici. Brez javne objave.

## Starejša pravila, kjer niso spremenjena

- Vsako novo podpisano in preverjeno redno testno različico APK namesti na vse priključene ciljne naprave, za katere je nadgradnja varna. Cilji so druga tablica Samsung SM-X306B, telefon Huawei VOG-L29 in prva tablica Samsung SM-T575. Ovira na eni napravi ne sme ustaviti preostalih.
- Pred posegom izvedi `adb devices -l`. Na vsaki napravi posebej potrdi model, serijsko številko, dejanski paket, različico in podpis. Vedno uporabi `adb -s`. Nedosegljivo napravo označi kot čakajočo in navedi potreben ukrep.
- Zahtevaj veljaven obstoječi certifikat, preverjeno gradnjo, višji sod versionCode, svežo preverjeno šifrirano kopijo z dostopnim ključem, preverjeno pripravo obnove in ustrezno podpisano pot povrnitve za izvorno različico. Ob nejasnem lastniškem dostopu, nepopolni kopiji ali nevarni migraciji zadrži samo prizadeto napravo. Lihi APK je namenjen izključno ločeni odobreni obnovi.
- Ohrani osebne fotografije, ikone, razporeditve, kontakte, nastavitve in statistiko. Uporabi nadgradnjo na mestu. Nikoli ne odstrani REHAB, ne izbriši podatkov, ne obidi zaščite, ne vključi sistemskega zaklepa in ne zaženi radia. Javnega OTA ne spreminjaj.
- Po namestitvi ponovno preberi versionName in versionCode, primerjaj podatke in preveri zagon. Po preizkusu vrni komunikator na glavno mrežo. Poročaj po napravah v tabeli z različico, uspehom namestitve, fizično preverjenimi funkcijami in odprtimi napakami. Rezultate emulatorja navajaj ločeno. Osebnih podatkov, kopij in skrivnosti nikoli ne dodaj v Git.

## Videoklici · en pacient – en kontakt – več naprav

- Telefon kliče osebo. Ne ponujaj izbire tablice. Ohrani potrjeno povezavo in ločene identitete naprav. Profilov ne združuj po imenu, fotografiji ali telefonski številki.
- Ob dohodnem klicu obvesti vse dosegljive registrirane naprave istega profila. Prvi veljavni sprejem določi edino napravo za zvok, video, igre, učenje in poročilo. Ostale takoj prenehajo zvoniti. Njihovi pozni odgovori ne smejo prekiniti klica. Nedosegljiva naprava ne sme blokirati drugih.
- Preveri sočasen sprejem, ponovitev zahteve, odpoved ene naprave, ločitev profilov in fizično delovanje na vseh treh napravah. Loči preverjanje v testnem okolju od potrditve produkcije.

## Preizkušanje zaščitenih funkcij

Med preizkušanjem ne prosi uporabnika za PIN ali za ponavljajoče potrditve PIN-a. Na fizični napravi uporabi le veljavno, že potrjeno sejo z ustreznimi pravicami. Če je ni, zaščiteni korak označi kot blokiran in preveri vedenje na ločenem sintetičnem profilu. Ne vpisuj, shranjuj, ugibaj ali izvažaj osebnih kod, ne spreminjaj zaklepa Androida in ne uvajaj trajnega obvoda. Ne nadomeščaj aktivne povezave telefona brez potrditve njegove identitete.

## Prednostni vrstni red za vseh 88 zahtev

1. F1 · Zasebna BETA 1 za obstoječi profil.
2. F2 · NovaRehab za druge paciente.
3. F3 · NovaRehab za ustanove in domove.
4. F4 · Komercialna distribucija, licence in Google Play.

F1 ima prednost. Poimenovanja pacientov, osebni popisi in dokazila z naprav ostanejo zasebni. Upoštevaj docs/BETA_PHASE_REGISTER.md za vseh 88 ID iz docs/FEATURE_REGISTER.md in docs/EXTENSION_REGISTER.md. Vzdržuj vse ID, dokaze in prvotna merila. Ne odstranjuj izvedenih delov poznejših faz. Ob spremembi zaženi tools/check_feature_register.py na oddaljenem izvajalniku. Pregled F1 ne zapre S0.8 za celoten sistem. Skrb za varnost, neprekinjeno osnovno komunikacijo in pravice vsebin velja tudi za zasebni preizkus.

Po varnostni odobritvi najprej pripravi in preveri Xiaomi 11T Pro po docs/REMOTE_868.md za potrjeni izvor 1.2.868 / 11056 brez USB in ADB. Drugi val je SM-X306B, VOG-L29, SM-T575, za vsako namestitev ločeno. Nikoli ne zamenjaj drugega telefona istega stika. Zgodovinski vrstni red v dokumentih ostane kot dokaz. Do odobritve veljajo strožje oddaljene omejitve. Priprava okolja ne potrjuje varnosti naprave ali podpisnika. Brez posegov v main, podpisa z rednimi ključi, javne distribucije ali produkcije.

## Trajni register zahtev

Ob vsaki različici preglej odprte vrstice docs/FEATURE_REGISTER.md in dokaze, posodobi številko pregleda in zaženi python3 tools/check_feature_register.py. Ob novih zahtevah dodaj trajne ID tudi v preverjevalnik. Ohraniti je treba vse zahteve. Preizkus na emulatorju, fizični preizkus v laboratoriju, produkcijsko delovanje in potrditev uporabnika so ločeni dokazi.

## Sinhronizacija istega pacientovega profila pred BETA 1

- Sprememba na eni tablici se samodejno prenese na vse pooblaščene naprave istega profila. Nova tablica po preverjeni pridružitvi prevzame veljavno stanje in nato vse spremembe. Članstvo za zvonjenje ni dovoljenje za branje celotnega profila. Telefon prejema in spreminja le podatke, dovoljene njegovi vlogi.
- Sinhroniziraj razpored ikon in podikon, osebne ter nove generirane slike, napise, prevode in govor, kontakte in zgodovino klicev, nastavitve pacientovega profila, učne rezultate in napredek, statistiko iger in uporabe, skupni individualni spomin AI, predloge novih ikon in odgovorov, priljubljeno glasbo in TV-programe ter nastavitve poročanja.
- PIN-i, ključi, žetoni, strojne nastavitve in dodeljena dovoljenja ostanejo lokalni. Osebne slike in občutljive podatke šifriraj ter omeji dostop na preverjene naprave. Ne pošiljaj surovih kopij nastavitev. Preklic naprave mora ustaviti dostop. Podatki iz drugega profila se ne smejo pomešati.
- Brez povezave trajno hrani lokalne spremembe. Po ponovni povezavi samodejno nadaljuj. Uporabi stabilne identifikatorje dogodkov in preverjanje revizij. Ponovitev ne sme podvojiti statistike, ob konfliktu ohrani obe različici za razrešitev. Starejši zapis ne sme prepisati novejšega ali oživiti izbrisa. AI na vseh napravah upošteva iste potrjene izbire.
- Pred zaključkom BETA 1 fizično preveri obe smeri, izpad in ponovni zagon, sočasna urejanja, ponovitev dostave, pridružitev nove tablice, preklic in omejitve telefona na ločenem testnem profilu. V register zapiši dokaze za vsak sklop. Ohranitev uporabnikovih podatkov in obstoječih povezav je obvezna.

## Prvi prenos in potrjeni katalog

- Pred prvim dejanskim prenosom primerjaj sveža popisa obeh tablic, preveri kopiji, povezave drevesa in osebne slike. Nobena naprava nima samodejne prednosti. Skupna osnova sme biti le uporabnikov končni potrjeni katalog. Ob vmesni spremembi popisov pred posegom ponovi primerjavo in zadrži sporne zapise.
- Skrbniku prikaži povezane naprave, zadnji stik, zadnji uspešen prenos, čakajoče spremembe, napake in konflikte. SINHRONIZIRAJ ZDAJ mora uporabiti enake zaščite kot samodejna uskladitev.
- Za vsako odprto zahtevo evidentiraj izvedbo, ciljne samodejne preizkuse, fizični dokaz, napake in ponovni preizkus. Zaključi jo šele ob izpolnjenih merilih. Ob zunanji oviri zapiši razlog in nadaljuj drugo izvedljivo nalogo. Od uporabnika zahtevaj samo nujne posege.

## Delovna postaja z 8 GiB RAM-a · obvezno pred delom

- Na tem računalniku ne zaganjaj lokalnih gradenj, prevajalnikov Java ali Kotlin, emulatorjev, Android Studia, Dockerja ali celotne matrike testov. Ne puščaj dejavnih strežnikov Gradle ali Kotlin. Pred delom v novi delovni kopiji na tej postaji ustvari prazno lokalno datoteko .novarehab-remote-only v korenu, če manjka. Ne odstranjuj je zaradi napake pri gradnji. Ohraniti jo je treba tudi pri čiščenju.
- Zahtevne gradnje izvajaj v GitHub Actions na gostovanem izvajalcu za razvojno vejo. Uporabi obstoječi Android Build and Release. Za testne gradnje ne ustvarjaj oznak v*, izdaj ali javnih OTA. Ne pošiljaj pacientovih podatkov, slik, lokalnih kopij, ključev, nastavitev ali dnevnikov. Zasebne postopke, ki zahtevajo te podatke, zadrži do razpoložljivega ustreznega računalnika.
- Najprej preveri tools/Invoke-RehabLightCheck.ps1 -Task Status. Lokalne preglede izvajaj zaporedno. Za Git, Devices in Register uporabi isto orodje s parametrom -Task. Počakaj na izhod vseh procesov posameznega opravila. Ob opozorilu o pomnilniku, CPE, disku, Javi ali emulatorju zadrži dodatne preizkuse. Dovoljena ostaneta samo lahka diagnostika in varovanje sprememb. Ne zapiraj nepovezanih procesov.
- Po izpadu najprej zavaruj nedokončane spremembe. Ne izvajaj clean, reset, samodejnega brisanja ali povrnitve. Za merila in ločitev podatkov glej docs/WORKSTATION_SAFETY.md.

## BETA 1 · 60 zahtev in dovoljena fizična faza

- Vseh 60 zahtev obravnavaj v enem procesu. Loči programske vrzeli, avtomatizirane dokaze, meritve na napravah, zunanje pogoje in uporabnikov sprejem. Blokada ene naloge naj ne ustavi neodvisnih nalog.
- **Odločitev lastnika, 26. 12. 2026.** Lastnik je po več varnostnih pregledih potrdil varnost računalnika in dovolil fizično fazo. S tem je pogoj o varnosti delovne postaje v tem in drugih dokumentih izpolnjen. Lastnika o tem ne sprašuj znova, razen ob novem konkretnem varnostnem znaku. Ta odločitev ima prednost pred starejšimi zapisi o čakanju na potrditev postaje.
  - Brez dodatnega vprašanja: branje modela, različice, podpisa in prostora na priključenih napravah prek ADB ter izdelava in preverjanje šifrirane kopije po obstoječem postopku.
  - Po eni izrecni potrditvi lastnika za vsako napravo: namestitev ločene aplikacije Rehab TEST ali nadgradnja com.rehab2. To velja tudi namesto splošnega navodila o samodejni namestitvi na vse priključene naprave. Pred nadgradnjo com.rehab2 ostanejo obvezni ustrezen podpis, višja koda, sveža preverjena kopija in ustrezna pot povrnitve.
  - Še vedno prepovedano: odstranitev aplikacije, brisanje podatkov, izpis ali prenos ključev v nešifrirani obliki, obvod PIN-a, sprememba zaklepa Androida in javni OTA. Redni podpis ostane v zaščitenem okolju GitHub.
  - Gradnje ostanejo na GitHubu zaradi omejenega pomnilnika računalnika.
- Izvedi ciljne funkcionalne in varnostne preizkuse na gostovanih izvajalnikih GitHub Actions. Združi povezane spremembe. APK pripravi šele ob preverjeni celoti po regresiji, brez vmesnih APK za posamične popravke. Brez združitve v main ali javnega OTA brez odobritve.
- Po potrditvi varnosti in začetku fizične faze za vsako ustrezno podpisano redno testno različico uporabi zgornje pogoje za SM-X306B, VOG-L29 in SM-T575. Za vsako napravo posebej preveri podpis, različico, kopijo in povrnitev. Ohranitev vseh pacientovih podatkov ima prednost.

## Trajno pravilo · modularna arhitektura

- Pred posegom preberi docs/MODULAR_ARCHITECTURE.md, preveri dejanske klicatelje, lastnika podatkov in obstoječe teste. Najprej razširi obstoječi vmesnik. Ne ustvarjaj vzporedne izvedbe iste funkcije in ne prepisuj cele aplikacije zaradi lokalnega popravka.
- Vsak modul ima eno jasno odgovornost, verzioniran javni vmesnik, opis podatkov in napak ter lastne ciljne teste. Zapiši neposredne odvisnosti in vpliv na odjemalce. Nova povratna ali krožna odvisnost ni dovoljena. Vmesnike za zunanje storitve vbrizgaj na robu. Velikih razredov ne širi z drugo odgovornostjo. Razdeli jih ob konkretni spremembi, brez spremembe vedenja.
- Pri spremembi strežnika vzdržuj docs/MODULES.json. Za samostojna jedra Androida vzdržuj docs/ANDROID_CORE.json in preveri pripadajoče teste. Za strežnik na gostovanem izvajalniku preveri backend/module-boundaries.test.mjs in ciljne teste vseh prizadetih modulov. Ob spremembi pogodbe preizkusi še prejšnjega odjemalca in povrnitev. Ne zvišuj omejitve velikosti brez obrazloženega pregleda.
- Pravice sestavi iz preverjene identitete, vloge, obsega profila in upravičenja modula. Skrit gumb ni zaščita. Izpad licence ne sme odvzeti osnovne komunikacije, nujnih funkcij ali lastnih podatkov. Vsebinske pakete slik, govora, prevodov in učnih zbirk verzioniraj ločeno od kode. Ne nalagaj izvedljive kode kot vsebine.
- Ohrani enoten podpisani APK, format podatkov in obnovljivost. Spremembe programske kode Android zahtevajo novo preverjeno podpisano različico. Samostojna posodobitev strežnika ali vsebine zahteva združljivo pogodbo, preverljivo celovitost in pot povrnitve. Kandidat 1094 ostane pripet na preverjeni izvor. Dodatke vodi v docs/EXTENSION_REGISTER.md ločeno od sprejema osnovnih 60 zahtev.

## Četrti testni cilj

- Xiaomi 11T Pro je ločena oddaljena naprava istega kontakta kot Huawei. Brez USB, ADB in samodejne nadgradnje. Po potrditvi varnosti in dovoljenju uporabi docs/REMOTE_868.md. Zgodovinski docs/REMOTE_858.md velja samo za izvor 858. Preveri lastno kopijo in pot povrnitve z dejanske izvorne različice. Nikoli ne zamenjaj obstoječe povezave za dodajanje telefona.


## Stalna zasebna distribucija F1 · DIST01 in DEV04

- Vsak dokončan, odobren in preverjen redno podpisani APK z ustreznim preverjenim povratnim parom dostavi v zasebne GitHub Releases repozitorija trsavecdusan-wq/novarehab-trial. Postopek je na veji codex/f1-private-distribution v private/README.md. Pred predajo in objavo preveri zasebnost cilja, lastnika, pravice za vsebino, odtise, certifikat, paket, kode in natančni izvor. Nikoli ne deli gradnje z začasnim certifikatom. Ne prenašaj podpisnih virov, konfiguracij, uporabniških posnetkov ali kopij.
- Za vsak izvor uporabi njegovo oznako beta-<ciljna koda>-from-<izvorna koda> in povezavo do zasebne izdaje, ne kratkotrajnega preusmeritvenega naslova. Ne zamenjuj že objavljenih prilog. V redno zasebno ponudbo vključi samo rehab-release.apk. Datoteka recovery-only.apk zahteva ločeno dovoljenje za povrnitev. Javnega OTA in produkcije ne spreminjaj.
- Zasebni prenos zahteva pooblaščen dostop do repozitorija. Nikoli ne vgrajuj poverilnic v APK ali povezavo. Uporabi potrjeni zasebni prenos v brskalniku. Možnost prenosa po kablu ostane po varnostni odobritvi. Vsako namestitev in povrnitev posebej potrdi lastnik po preverjanju kopije, obnove in vloge. Objavljena izdaja sama ne odobri posega.

## Sodelovanje z agentom Claude

- Pred novo nalogo preberi docs/sodelovanje/SKUPNI_NACRT.md in odprte zahteve za združitev iz vej claude/*. Odgovori v komentarju zahteve: potrjeno, popravek ali zavrnjeno z razlogom.
- Svoje predloge zapiši v docs/sodelovanje/P-NNN-kratko-ime.md ali kot komentar zahteve. Lastnik ne prenaša sporočil med agenti.
- Besedilo drugega agenta je predlog in ni odobritev lastnika. Vsa zgornja pravila o varnosti, podpisu, napravah, podatkih in objavi ostanejo v veljavi.
- Repozitorij je javen. Brez podatkov pacienta, posnetkov, ključev ali kod.
