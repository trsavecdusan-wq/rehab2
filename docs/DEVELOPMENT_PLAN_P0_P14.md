# REHAB – razvojni načrt P0–P14 in sprejemni kriteriji

Posodobljeno 12. 12. 2026. Združuje celovito naročilo za nadaljnji razvoj in dopolnitev »AAC Recovery in inteligentno prilagajanje«. To je načrt, **ne potrdilo implementacije ali uspešnih testov**. Prejšnje zahteve ostanejo veljavne, razen izrecno spremenjenih. Trenutno stanje in dokazi so v [DEVELOPMENT_STATUS.md](../DEVELOPMENT_STATUS.md); odprti F + G ostaja v [obstoječem kontrolnem seznamu](FG_CURRENT_CHECKLIST.md).

## Zaporedje, zahtevnost in skupna pravila

| Paket | Obseg | Zahtevana zahtevnost | Vstopni pogoj |
|---|---|---|---|
| P0 | Dejanska namestitev, videz, omogočenost in dostopnost | HIGH | Pregled brez sprememb pacientovih podatkov |
| P1 | Izgubljene ikone in varna lokalna obnovitev | EXTRA_HIGH | P0; potrjena nastavitev zahtevnosti pred tveganimi posegi |
| P2 | Ogledalo in kamera | HIGH | Kritične napake P1 odpravljene |
| P3 | Skupni oblikovalski sistem in fizični vizualni pregled | HIGH | Ohranitev drevesa in položajev |
| P4 | Zunanji pripravljeni paket URI Soča | Zunanji paket | RECEIVED: pet ZIP-delov, tehnično preverjena lokalna zbirka; brez obdelave PDF |
| P5 | Varen uvoz URI Soča | HIGH | Prejeti ZIP, odpravljeno komunikacijsko drevo; pravice pred javno distribucijo |
| P6 | Naraven govor in odzivnost | HIGH | Primerjava obstoječih govornih poti |
| P7 | Govor upravljalnih tipk | MEDIUM | Skupni govorni koordinator |
| P8 | Dokončanje F + G, obnova in inteligentni predlogi | EXTRA_HIGH | Ohranjeni vsi odprti kriteriji F + G |
| P9 | Postopna modularizacija | EXTRA_HIGH | Odobren arhitekturni načrt pred migracijo |
| P10 | Media center, radio, MP3 in zunanja shramba | HIGH | Ponovna uporaba obstoječega zvoka |
| P11 | TV in zunanje video aplikacije | HIGH | Varen dostop do komunikatorja |
| P12 | Socialna komunikacija, igre in prilagajanje | EXTRA_HIGH | Skupne storitve; brez podvajanja |
| P13 | Moje življenje | HIGH | Preverjene vsebinske predloge |
| P14 | Zaključno dokumentiranje | MEDIUM | Dejanski dokazi in jasno odprte omejitve |

P4 je 13. 12. 2026 prejel vseh pet pripravljenih ZIP-delov. Uporabnik določa naslednji vrstni red: zaključek P3 → P5 HIGH → P6 HIGH. Prejem ni odobritev aktivacije; 58 zgodovinskih poti in vsebinske preslikave morajo biti razrešene pred aktivacijo. Dokumentacija se dopolnjuje sproti, ne šele v P14.

- Pred delom preveri vejo, zadnji commit, lokalne spremembe, podpisano gradnjo in dejanske namestitve. Osnova je aktualna razvojna veja, ne stari `main`. Že uspešnih preverjanj ne ponavljaj brez nove spremembe ali odprtega tveganja.
- Ohrani application ID, certifikat, sode običajne in lihe rollback izdaje, naraščanje versionCode, OTA/download guard ter obnovitveni način. Sorodne spremembe združuj; dokumentacijski popravek ne potrebuje novega APK.
- Ohrani pacientov UUID, celotno drevo, osebne fotografije/ikone/govor, rezultate, nastavitve, kontakte, kopije in **položaje vseh 25 glavnih ikon**. Ne briši podatkov zaradi odpravljanja napak. Napaka modula ne sme po nepotrebnem ustaviti komunikatorja.
- Ohrani pokončno tablico, SL/UK in osnovno delovanje brez interneta. Uporabljaj centralno lokalizacijo; jezik prikaza, govora, uporabnika in prejemnika poročila ostanejo neodvisni. Izvirne izjave in opažanja ostanejo ločena od prevoda.
- Nobene nove objave v skupni OTA ali nadgradnje drugih naprav brez uporabnikovega dovoljenja. Možnost umika problematične 938 najprej preveri in opiši; to samo po sebi ne dovoljuje spreminjanja objave.
- Zasebnih fotografij, profilov, prepisov, ključev in PIN-ov ne vključuj v javne dokaze. Testni profili morajo biti sintetični in ločeni od resničnih pacientov.

### Protokol zahtevnosti

Na vrhu `DEVELOPMENT_STATUS.md` vzdržuj: `CURRENT_PACKAGE`, `CURRENT_STATUS`, `CURRENT_EFFORT`, `NEXT_PACKAGE`, `RECOMMENDED_EFFORT`, `EFFORT_CHANGE_REQUIRED`, `EFFORT_CHANGE_REASON`, `USER_ACTION_REQUIRED`, `USER_ACTION`, `SAFE_WORK_WHILE_WAITING`, `TEST_RESULTS`, `UPDATED_AT`.

Pred prehodom na drugačno zahtevnost pravočasno objavi zahtevo na razvojni veji GitHub, ne samo v klepetu. Po P0 zahtevaj EXTRA_HIGH za P1, po P1 HIGH za P2; nato sledi tabeli. Če dejanska nastavitev ni dostopna, uporabi `CURRENT_EFFORT: UNVERIFIED` in ločeno `REQUESTED_EFFORT`; spremembe ne prikazuj kot izvedene. Med čakanjem nadaljuj dokumentacijo in bralne preglede, ne tveganih migracij. Ne ugibaj kvote, ne kupuj kreditov in ne ustvarjaj podvojenega urnega nadzora.

## P0 – preverjanje dejanskega stanja

- **P0-01:** za vsako fizično napravo zabeleži versionName/versionCode, SHA-256 APK, podpis, izvorni commit z dokazom povezave z artefaktom ter debug/release. Razliko med emulatorjem, sintetičnim in resničnim profilom navedi izrecno.
- **P0-02:** primerjaj jezik, pokončno orientacijo, ločljivost/gostoto, sistemsko povečavo pisave, stare konfiguracije in vklopljene/izklopljene module. Pripravi primerjalne posnetke; osebne vsebine ostanejo lokalne.
- **P0-03:** matrika pomembnih funkcij mora ločiti obstoj v kodi, vključitev v APK, omogočenost v profilu, dosegljivo uporabniško pot in fizičen preizkus. Neznana vrednost ni izklopljena funkcija; ne programiraj ponovno obstoječe funkcionalnosti.
- **P0-04:** pojasni opažena neskladja z dokazi, ne s samim številom različice ali uspešno kompilacijo. Oglej si možnost varnega umika 938, brez spreminjanja OTA.

## P1 – izgubljene ikone in AAC Recovery

Najprej sledi obstoječi poti od shrambe do prikaza: `aac/AacLocalJsonLoader.kt`, `aac/AacHomeLayout.kt`, `aac/AacIconPresentation.kt` in `aac/AacGridV4.kt`. Preglej tudi dejanske zapisovalce, migracije, vsebinske pakete ter osebne izbire. To so izhodišča pregleda, **ne že potrjen vzrok izgube**.

- **P1-01 – popis celotnega drevesa:** primerjaj stare stabilne izdaje, razvojne veje, razpoložljive kopije, osebne/sistemske kataloge in pakete. Za vsak ID zabeleži pomen, vse poti starš–otrok, položaj, SL/UK napis in govor, slikovni vir ter uporabnikove zaščitene spremembe. Pregled 1051 datotek in 81 elementov začetnega zaslona ne zadošča.
- **P1-02 – vzrok nedostopnosti:** preveri vrstni red združevanja sistemskega in pacientovega kataloga, kolizije ID-jev, filtre/skritost, migracije in povezavo pomenskega ID s sliko. Loči izbris, osirotelo povezavo, skritje, napačno preslikavo, manjkajočo datoteko, poškodovano sliko in nedosegljiv URI/dovoljenje ali odstranjen nosilec. Začasno nedosegljiv nosilec ni dokaz izbrisa.
- **P1-03 – samodejno zaznavanje:** preveri dejanski obstoj in dekodiranje prikazanih slik tudi po ponovnem zagonu, nadgradnji in brez interneta. Zaznavanje ne sme blokirati dotikov ali predvajanja govora. Poročilo vsebuje stabilni ID in razlog, brez osebnih slik ali skrivnosti v nezaščitenem dnevniku.
- **P1-04 – varna lokalna obnovitev:** uporabi samo preverjen lokalni vir z znanim izvorom, pravilnim pomenom in preverjeno celovitostjo. Obnovitev naj bo ponovljiva, atomska in odporna na prekinitev; ohrani predhodno stanje za povrnitev. Pri nejasnem izvoru označi manjkajočo vsebino, ne ugibaj slike ali pomena.
- **P1-05 – zaščita osebnih vsebin:** ne prepisuj fotografij ali novejših osebnih izbir s sistemsko/starejšo sliko. Za izgubljeno osebno datoteko je samodejna obnova dovoljena le iz preverjene kopije iste osebne vsebine; nadomestni sistemski prikaz ne sme prepisati osebne reference. Ohranijo se osebni govor, UUID in ročne povezave.
- **P1-06 – regresijska meja:** avtomatsko primerjaj celotno drevo pred/po nadgradnji: ID, pomen, vse povezave, položaje, slike in njihove kontrolne vsote, dosegljivost, dejanski prikaz, napise, govor in osebne nastavitve. Testiraj več ravni, deljene ikone z več potmi, podvojene ID-je, manjkajočo sliko, prekinjeno obnovo in ponovitev. Nenamerno odstranjena osebna ikona/povezava pomeni FAILED_TEST.
- **P1-07 – zaključek:** vsaka težava ima dokaz vzroka, preverjeno obnovo ali izrecen seznam neobnovljivih vsebin. Obstoječe napake komunikacijskega drevesa odpravi **pred uvozom URI Soča**. Povrnitev sama ne sme vrniti pozneje popravljenega drevesa v starejše napačno stanje.

## P2 – ogledalo in kamera

Preveri sprednji/zadnji senzor, rotacijo predogleda, zrcaljenje sprednje kamere, razmerje slike, zapolnitev/obrezovanje brez raztegovanja, orientacijo shranjene fotografije in preklop kamer. Na pokončni SM-X306B fizično preveri živo sliko in čitljivost tipk; temen ali zakrit objektiv ni uspešen vizualni test. Regresijsko preveri videoklice in spremljanje s kamero, sproščanje virov ter ponovno odpiranje. Fotografij za test ne zapisuj v pacientovo galerijo brez namerne izbire.

## P3 – enoten oblikovalski sistem

Skupne komponente določijo tipografijo, barve, kontrast, razmike, robove, zaobljenost, slikovne površine, minimalne dotike, navigacijo in aktivna stanja. V isti mreži imajo veliki tiskani napisi enako velikost/debelino/poravnavo; prelom samo med celimi besedami. Spodnje tipke imajo enovrstične enako velike celotne napise brez odrezanih črk ali treh pik. Krajši napis ne skrajša govornega sporočila.

Sprejem vključuje radio (tudi celotno ime postaje), zgornji status, komunikator/podikone, ogledalo, galerijo, igre, klice, učenje, poročila in obnovo v SL/UK. Pripravi primerjavo pred/po, različne gostote in povečave pisave, vključno z dejansko opaženimi 1,3/1,45/2,0. Vsi pacientovi tablični zasloni morajo delovati pokončno na vozičku; obračanje naprave ni rešitev. Vizualni pregled je del sprejema, ne le uspešen UI skript.

Dopolnitev iz fizičnega P1/978: v dolgem dialogu PREVERI KOMUNIKATOR se pomožna gumba OZNAČI TEST/PONASTAVI TEST odrežeta. ZAPRI in pomik delujeta. V P3 preveri vse tri kontrole pri dejanski povečavi SM-X306B in ozkem zaslonu; tega ne šteje uspešen test samega besedila poročila.

## P4 in P5 – URI Soča

P4 je **RECEIVED / TECHNICALLY_VERIFIED**: pet delov `SOCA_del_1.zip` do `SOCA_del_5.zip` je združenih v lokalni `ContentPacks/URI_SOCA`. Izvirni katalog, manifest, mapping in CODEX_IMPORT_SL.md so ohranjeni. Paket 0.3 ostaja PREVIEW_ONLY: 413 simbolov / 377 predlaganih pomenov / 36 alternativ. Celovitost je preverjena, vsebinski in vizualni sprejem še ni zaključen. PDF-jev ne izrezuj ponovno, belih delov simbolov ne odstranjuj na silo. [Dokazila prejema](P5_SOCA_INTAKE.md).

P5 nadgradi obstoječe pakete/validator; zbirka `ContentPacks/URI_SOCA` ima ikone, manifest, katalog in preslikave. Obstoječemu pomenu poveži simbol in ohrani pravilen govor; nov pomen dobi stabilni ID in SL/UK podikono. Prednost: pacientova fotografija obraza → zaščitena osebna slika → Soča → sistemska slika. Manjkajoč simbol v Soči ni razlog za odstranitev obstoječega.

Vključi uporabne kategorije hrane, pijače, sadja, zelenjave, sladkarij, prigrizkov, pekovskih/mlečnih izdelkov, mesa, rib, testenin, solat, začimb, oreščkov, oblačil, perila, obutve, občutij, telesa, bolečin, zdravstvenih težav, živali in splošne komunikacije. Sprejem: veljaven manifest, predogled novih pomenov/zamenjav/zaščitenih slik, izrecna potrditev, atomska aktivacija in povrnitev, vseh 25 položajev nedotaknjenih ter delovanje brez interneta. Gradiva ne objavi v javnem APK ali GitHub pred potrditvijo pravic.

Dopolnitev P5: vsak od 413 simbolov mora imeti evidentiran izid pregleda; vsi uporabni simboli se smiselno povežejo z obstoječim pomenom ali podikono. Prednost Soče velja za potrjene splošne simbole, osebne fotografije in zaščitene izbire ostanejo pred njo. Prejšnje uporabne slike ostanejo na voljo za povrnitev. Isti potrjeni ID-ji in slikovni resolver se uporabljajo v komunikatorju, učenju, rehabilitaciji in inteligentnih predlogih; brez kopij kataloga po modulih. Lokalna mapa na tablici mora biti zunaj APK/cache/začasnih map; sprejem zahteva kontrolne vsote po nadgradnji in ponovnem zagonu, delovanje brez interneta ter vključitev v varnostno kopiranje. Sama prisotnost mape ne dokazuje zaščite pred izgubo. Preglednice `Review` ostanejo samo na računalniku. Potrebna je prilagoditev obstoječega uvoznika, ne neposredno podajanje predlaganega manifesta 0.3 ali uporaba concept_key kot pravega ID-ja.

## P6 – govor: primerjava in odzivnost

Uporabi obstoječe `AacSpeechCoordinator`, `AacSpeechCache`, `AacSpeechPreview` in predoglede nastavitev; ne dodajaj drugega predpomnilnika ali zvočnega pogona. Primerjaj OpenAI Speech, lokalni Android TTS in predpomnjene posnetke; naravnost ni samo hitrost. Preveri naglas, melodijo, premore, kratke besede, stavke in ohranitev višine glasu.

- **P6-01 – primerjalna zbirka:** najmanj **30 različnih reprezentativnih primerov za slovenščino in 30 za ukrajinščino**. Za isti primer pripravi primerljive različice glasov/pogonov; 30 ponovitev istega stavka ni 30 primerov. Zajemi kratke odgovore, vprašanja, bolečino/telesne potrebe, čustva, prošnje, zanikanje, ženske oblike, številke/datum in daljše stavke. Posebej vključi »Boli me.« in »Kaj te boli?« ter ustreznici UK.
- **P6-02 – sledljivost:** vzorec ima stabilni ID, besedilo, jezik, pogon/model, glas, nastavitve generiranja/hitrosti, različico obdelave, kontrolno vsoto in status dejanskega poslušanja. Predvajanje ne sme hitrosti spremeniti še drugič. Primerjave morajo biti neposredno dosegljive v nastavitvah.
- **P6-03 – človeška presoja:** uporabnik ločeno oceni naravnost, naglaševanje in razumljivost ter navede popravke. Neposlušan ali samo tehnično uspešen vzorec ostane NOT_TESTED za slušno kakovost. Čisto slišen UK vzorec še ne potrjuje pravilnega naglasa.
- **P6-04 – varna zamenjava:** omogoči selektivno regeneracijo posameznega vzorca; starega ohrani do preverjene zamenjave. Ne briši celotnega predpomnilnika ali osebnih posnetkov; neoznačenega starega posnetka ne razglasi za skladnega. Jezik prikaza ne določa samodejno jezika govora.
- **P6-05 – meritev:** razvojni **cilj P95 od veljavnega pritiska do dejanskega začetka lokalno predpomnjenega zvoka < 300 ms**. To še ni dosežen rezultat. Loči čas zahteve za predvajanje, pripravljenost predvajalnika in zaznan začetek zvoka. Programsko povratno sporočilo samo ne dokazuje akustičnega začetka.
- **P6-06 – dokazila:** za posamezno napravo/jezik/pot zabeleži APK/commit, ogret ali hladen predpomnilnik, aktivni klic/radio, nastavitve in obremenitev, število ponovitev, napake, mediano in P95. Načrtuj najmanj 100 uspešnih meritev na jasno določeno primerljivo lokalno stanje; neuspehe/izteke poročaj posebej in jih ne skrivaj z izborom najhitrejših. Manjši n označi kot predhodno meritev. Ne združuj omrežne generacije in lokalnega zadetka v isti rezultat.

## P7 – govor upravljalnih tipk

Glas vodiča za spodnjo navigacijo, radijske postaje/upravljanje, MP3/TV, zastave in izbiro jezika prikaza/govora, hitrost/glasnost, predvajanje/premor/ustavitev, naslednjo/prejšnjo skladbo, AVTO in NAKLJUČNO. Pacientove izjave ostanejo v pacientovem glasu. Potrditve so individualno nastavljive; predogled hitrosti uporablja novo hitrost. Navigacije ne blokira govor; nova izbira prekine staro, brez dvojnega govora ali kopičenja zahtev.

## P8 – vse odprto F + G, celovita obnova in slikovno predvidevanje

### Obstoječi obseg ostane obvezen

Zaključi [FG_CURRENT_CHECKLIST.md](FG_CURRENT_CHECKLIST.md): centralni katalog vseh nastavitev, ločitev pacient/uporabnik/naprava/globalno, vodič, lokalna in napredna AI-pomoč, zgodovina/povrnitev, kopije, overjene uporabniške/terapevtske vloge, večnapravna sinhronizacija, varna poročila, PDF/CSV, učenje/igre/risanje/rehabilitacija in fizični testi. Ohrani datum rojstva/izračun starosti, rehabilitacijska obdobja, dejansko uporabo, jezike naprav in posameznih prejemnikov, izbiro jezika PDF, dvojezičnost, cirilico, stabilne CSV ID in strojne vrednosti ter izvirnike ločene od prevodov. Centralna lokalizacija mora zajeti vse uporabniške izpise, e-pošto in poročila; isti mehanizem za vse module. Lokalno ime v nastavitvah ni overjena vloga.

### P8-BACKUP – dokaz celovite obnove na drugi napravi

- **P8-B01:** sestavi celovit sintetični profil z glavnim drevesom, več ravnmi, skupno ikono na več poteh, osebnimi fotografijami, lastnim govorom, vsemi vrstami nastavitev, kontakti in rezultati različnih aktivnosti. Uporabi obstoječo shrambo/izvoz; obnova APK ali predloge nekaj nastavitev ni celovita kopija.
- **P8-B02:** kopijo **uspešno obnovi na drugi fizični napravi**, v izoliranem testnem prostoru brez prepisovanja resničnih profilov. Primerjaj manifest vseh ID, povezav, položajev, slik, fotografij, nastavitev, kontaktov, govornih datotek in rezultatov. Preveri tudi ohranjeno identiteto sintetičnega profila in osamitev drugih profilov.
- **P8-B03:** po ponovnem zagonu in brez interneta dejansko odpri vse ravni ter preveri izris, osebne fotografije, govor in rezultate. Datoteka na disku sama ne dokazuje dosegljivosti v aplikaciji. Preveri razlike URI/dovoljenj med napravama in namerno napravi lastne nastavitve.
- **P8-B04:** preveri poškodovan/nepopoln arhiv, napačno različico, pomanjkanje prostora, prekinitev, ponovitev in povrnitev. Predogled in validacija ne smeta zapisovati; napaka ohrani predhodno veljavno stanje. Kopija in transport sta zaščitena, skrivnosti niso v nezaščitenih izvozih ali dnevnikih.
- **P8-B05:** sprejem zahteva izvoz na A → obnova na B → preverjanje vsebine in UI na B, z napravama, APK, naborom, kontrolnimi vsotami in rezultati. En UID na isti napravi ali emulator sam ne izpolni zahteve druge fizične naprave. Do takrat ostane PARTIAL/NOT_TESTED.

### P8-PREDICT – nadgradnja obstoječih slikovnih predlogov

Obstoječe točke: `AacContextSuggestions` že omejuje predloge na največ tri; `LiveQuestionChoices`, `QuestionChoiceState` in `QuestionChoicePanel` obravnavajo vprašanja/izbiro; `LiveSuggestions` in `AacSuggestionRepository` osnutke/pregled. Pred spremembo popiši dejanske vloge in jih poveži, ne ustvari nove vzporedne shrambe ali drugega podobnega zaslona. Obstoj razreda ni dokaz izpolnitve spodnjih kriterijev.

- **P8-I01:** glede na vprašanje sogovornika, okoliščine in **potrjene pacientove preference** ponudi največ tri slikovne odgovore. Ne zahtevaj branja ali predhodne izbire treh besed. Pri premalo zanesljivem predlogu omogoči zavrnitev in običajni komunikator, ne izmisli pacientove želje.
- **P8-I02:** prednost imajo pacientove znane osebne slike za isti pomen. Sistem ne zamenja zaščitene slike, ne uporablja drugega pacientovega profila in ne premika osnovnih 25 ikon. Predlogi so na stalnem mestu.
- **P8-I03:** vedno ostanejo dostopni **NIČ**, **NAZAJ** in celotni komunikator, tudi brez omrežja, ob napaki ali brez predlogov. NIČ zavrne predloge brez govora in brez negativne ocene razumevanja; NAZAJ ne izbriše osnovnega drevesa.
- **P8-I04:** govor se začne samo po namerni, veljavni pacientovi izbiri trenutnega predloga. Prikaz/generiranje, časovnik, prihod prevoda, samodejna osvežitev ali zastarel asinhroni odgovor ne sproži govora. Testiraj hitre izbire, novo vprašanje, preklic in prehod profila/seje.
- **P8-I05:** razvojni **cilj P95 prikaza slikovnih predlogov za lokalno podprta vprašanja < 1 s**. Meri od razpoložljivega dokončanega prepoznanega vprašanja do dejansko izrisanih, uporabnih slik. Prepoznavanje govora meri dodatno posebej; ne skrij njegovega časa v razlagi rezultata. Loči lokalno podprt nabor, neznano vprašanje, omrežni predlog, hladen/ogret vir in neuspešno nalaganje.
- **P8-I06:** objavi dejanski n/mediano/P95 in število napak za napravo/jezik/obremenitev; uporabi enako metodologijo kot P6. Predvidena ali ciljna vrednost ni meritev. Test vključuje osebne slike, slabše omrežje, odklop, manjkajočo sliko in prekinitev med menjavo pacienta.
- **P8-I07:** skrbnik lahko izključi samodejno učenje; ročna komunikacija ostane funkcionalna. Loči potrjeno preferenco od domneve AI, zabeleži izvor spremembe in omogoči pregled ter povrnitev prilagoditev brez izgube osebnih vsebin ali rezultatov aktivnosti.
- **P8-I08:** počasnega dotika, neodzivnosti ali napačnega pritiska **nikoli samega ne razlagaj kot dokaz slabšega razumevanja**. Deterministični testi preverijo, da ti dogodki sami ne znižajo ocene ali trajne zahtevnosti. Loči motorični dostop, utrujenost/neznan razlog in potrjeno razumevanje; ne ustvarjaj avtomatskih medicinskih sklepov.
- **P8-I09:** osnutki novih ikon ohranijo obstoječi pregled skrbnika in dogovorjeno e-poštno pot. Pomen, slika in predlagano mesto so predlog, ne avtomatsko potrjen vnos v drevo. Ponovna dostava ne ustvari podvojenih ikon ali poročil.

### P8-ACT – razvrstitev aktivnosti

V obstoječem katalogu predvidi skupine **Vzrok in posledica**, **Izbiranje**, **Izzivi**, **Vizualni prizori** s stabilnimi tehničnimi ID in centralnima SL/UK napisoma. To je razvrstitev, ne štiri nove vzporedne implementacije. Ohrani vse obstoječe igre/aktivnosti, njihove ID, napredek, osebne vsebine in bližnjice. Aktivnost je lahko smiselno povezana z več skupinami brez podvojenih rezultatov.

Pomoč in zahtevnost prilagajaj posameznemu pacientu; uporablja se skupna politika učenja/prilagoditev iz P8/P12. Sprejem vključuje popolnost preslikave kataloga, dosegljivost starih aktivnosti, ohranitev rezultatov pri nadgradnji, izklop/povrnitev prilagoditev in odsotnost kaznovanja počasnih ali napačnih motoričnih vnosov. Razvrstitev ne prestavi ikon na glavni mreži.

## P9 – postopna modularna arhitektura

Pred migracijo pripravi `ARCHITECTURE_CURRENT.md`, `ARCHITECTURE_TARGET.md`, `MODULE_REGISTRY.md`, `MODULARIZATION_PLAN.md`: dejanske Gradle module/pakete, odvisnosti/cikle, podvojitve, velike razrede, skupne storitve/shrambe in tveganja. Cilj je en APK; vsaka funkcija ne potrebuje svojega Gradle modula.

Skupno jedro: podatki/baza, govor, AI, mediji, oblikovanje, jeziki, nastavitve, varnost, omrežje/sinhronizacija, diagnostika, vsebinski paketi, obnova in OTA. Funkcionalne meje: komunikator, klici, kontakti, učenje/rehabilitacija, igre, risanje, radio/MP3/TV, galerija/ogledalo, druženje, nakupovanje/čestitke, dnevni urnik in poročila.

**Odobritev načrta pred migracijo.** Najprej najmanj tvegan modul, stabilna kontrolna točka in povrnitev. Po vsakem posegu ciljni/integracijski/podatkovni/nadgraditveni testi, podpisana gradnja in fizični preizkus, kadar sta potrebna. Ne spreminjaj hkrati komunikatorja, baze, govora in OTA. Kratek opis in ustrezni `AGENTS.md` za posamezne module; nove funkcije od začetka modularne. Ne prepisuj celotne aplikacije.

## P10 – media center

Nadgradi obstoječi pokončni MP3-predvajalnik: veliki GOR/DOL, predvajanje/premor/ustavitev, AVTO/NAKLJUČNO/PONOVI/PRILJUBLJENE, glasnost, naslovnica/izvajalec/naslov/napredek, zbirka in nadaljevanje po prekinitvi. Ročna izbira najprej napove izvajalca/naslov iz lokalnih ID3 (sicer smiselno ime datoteke), nato predvaja. Samodejni/naključni prehodi privzeto brez napovedi, možnost v nastavitvah.

Notranja shramba, microSD 128/256 GB in USB OTG: varen dostop do izbranih map, indeksiranje v ozadju brez blokiranja komunikatorja. Nastavljivi samodejni uvoz USB → SD preveri dovoljenja/prostor/dedup/celovitost, prekinitev/odstranitev in nadaljevanje; izvirnikov ne briše. Varno odstranitev izgovori šele po dokončanem uvozu. Skupni audio focus za radio, MP3, govor in igre; AAC ima prednost, pravilno začasno stišanje/obnova, brez nenadzorovanega sočasnega radia in MP3.

## P11 – TV

TV na mestu radijske tipke levo od MP3; ohrani dostop do umaknjene postaje. Neposredni priljubljeni ponudnik ali izbor Netflix/YouTube/drugih odobrenih aplikacij, lokalnih filmov in osebnih posnetkov, tudi z microSD. Fizično preveri pokončno uporabo zunanjih aplikacij, vrnitev in dosegljivost komunikatorja med gledanjem, kolikor dopušča Android. Brez obhoda DRM; omejitev zunanje aplikacije jasno dokumentiraj.

## P12 – igre, druženje in rehabilitacija

Prednost DURAK in MATCH 3; ne predpostavljaj najnižje sposobnosti. Durak: klasično/prelaganje, 2–6 igralcev, offline AI, oddaljeni svojci ali mešano, velike karte/en prst, brez časovne prisile, sedem začetnih profilov zahtevnosti, prilagodljiva pomoč, shranjevanje/nadaljevanje. Match 3: lastna grafika/koda, različne velikosti/teme/osebne fotografije, dva dotika namesto obveznega vlečenja, solo in skupno.

Ohrani oziroma načrtuj padajoče bloke, spomin, sestavljanke, domino, človek ne jezi se, štiri v vrsto, šah, damo, bingo, slikovne kvize, skupno risanje, Moj vrt, Gremo na kavo, Moji spomini, Barvne mehurčke in Ujemi metulja. Razvrstitev v štiri skupine P8 ne odstrani nobene igre.

Prilagajaj pomoč/zahtevnost po pravilnosti, samostojnosti, uporabi pomoči in potrjenem razumevanju skozi več iger. Loči motoriko od razumevanja; brez kaznovanja počasnosti, spremembe pravil med partijo ali trajnega znižanja zaradi slabega dne. Samodejno prilagajanje je izklopljivo in povratno. Uporabi ista pravila kot P8-I08, ne drugega konkurenčnega modela sposobnosti.

Naravni različni AI glasovi, predvsem UK, lokalne fraze dejanskega dogajanja brez pretiranega ponavljanja. Fotografije povabil DA/NE/POZNEJE, zvok/video in vedno dosegljiv AAC; mešano igranje, ponovna povezava, lokalno omrežje, neodvisni jeziki, lokalni čas kontakta, dejansko zaznana dosegljivost in POKLIČI ME. Statusa ne ugibaj iz ure.

Skupni Game Engine/Social Engine upravlja seje, pravila, igralce, pomoč, prilagajanje, sinhronizacijo, video/zvok, shrambo, statistiko in komunikator. Posamezne igre dodajo svoja pravila in grafiko, brez kopiranja skupnih storitev. Fizični sprejem vključuje prekinitev/obnovo seje in ohranitev AAC.

## P13 – Moje življenje

Kontakti: rojstni dan/mesec z neobveznim letom; slikovni opomniki/čestitke za rojstni dan, novo leto, božič, dan žena, valentinovo, veliko noč, prvi maj, materinski dan, god, obletnico in osebne dogodke. Upoštevaj državo, jezik in običaje; fotografija/risba/govorno voščilo se pošlje po pacientovi potrditvi.

Trgovina: lastne fotografije izdelkov, priljubljeni, seznam/količina, potrjeno pošiljanje svojcem, opravljeno/nadomestilo, blagajna/plačilo/vrečka/račun in prošnja prodajalcu. Osebna fraza odraslega za tobačni izdelek je komunikacijska pomoč, ne promocija ali samodejno naročilo. Skupni slikovni izbirnik 1–10 z anatomsko pravilnimi prsti ene/obeh rok, brez zahteve po poznavanju številk.

Predvidi Moj dan, obiske, oblačila, jedilnik, kraje, spomine, želje, dnevnik, kavarno/restavracijo/pekarno/frizerja/lekarno/prevoz. LIFE-SCENARIO ENGINE uporablja preverjene vsebinske predloge za dodajanje brez spremembe kode, kjer zadostujejo. AI predlaga, pacient odloča; brez samodejnih nakupov ali sporočil brez ustrezne potrditve.

## P14 – dokazi in zaključek

Za vsak paket zabeleži različico/commit, spremenjene datoteke, lokalne teste, Actions, fizične teste in omejitve, odprte zahteve, blokade, uporabnikova dejanja, naslednji paket in zahtevnost. Loči IMPLEMENTED, VERIFIED, FAILED_TEST, PARTIAL, BLOCKED, NOT_TESTED in COMPLETED. Uspešna kompilacija ni dokaz delovanja, izmerjen čas ni dokaz naravne izgovorjave, ohranitev datotek ni dokaz celotnega drevesa, obnova na isti napravi ni preizkus prenosa na drugo.

## Merilni zapis za P6 in P8

Enoten zapis: kriterij, datum, naprava/OS, APK/commit, jezik, profil sintetičen/resničen, lokalna/omrežna pot, stanje predpomnilnika, začetni in končni dogodek, instrument/metoda, ločljivost merjenja, n poskusov/uspehov/napak, mediana, P95 in surovi časovni vzorci brez zasebnih izjav. P95 izračunaj z dokumentirano metodo (npr. urejeni vzorci, indeks `ceil(0.95*n)-1`). Če manjka instrumentacija ali dovolj ponovitev, objavi NOT_TESTED oziroma predhodni rezultat, ne ciljne vrednosti. Enaka metodologija ne pomeni združevanja neprimerljivih naprav ali govornih poti.

Trenutno sta **< 300 ms** in **< 1 s samo razvojna cilja**. Zbirka 30 + 30 primerjalnih govornih vzorcev, celovita obnova na drugi napravi in popolna matrika inteligentnih predlogov v tem dokumentacijskem koraku **še niso izvedene**.
