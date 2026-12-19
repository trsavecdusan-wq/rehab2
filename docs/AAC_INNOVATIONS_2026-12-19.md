# Razširitev NovaRehab po pregledu AAC · 19. 12. 2026

**Naročeno:** vključiti vse koristne, preverljive izboljšave pred redno uporabo tablic. Ne spreminjaj pomena vseh 55 obstoječih zahtev ali njihovih dokazov. Ta dokument je dopolnitev aktivnega razvojnega paketa BETA 1, ne nov vzporedni APK in ne dokaz že izvedene funkcije. Razvoj naj poteka v enem usklajenem procesu, brez novih izdaj na obroke. Pri integraciji primerjaj zadnji HEAD razvojne veje (ta se spreminja), ne vračaj starejših datotek.

## Prednostni vrstni red

### P0 – nevarnosti in zanesljivost (obstoječe zahteve)
- SYNC03/S0.2/S0.4: potrjeni katalog obeh tablic je edina skupna osnova. Popis s 332 različnimi slikovnimi povezavami, 202 govornima zapisoma in 50 napisi je razlog za pregled, ne za izbiro zmagovalne naprave. Ohrani obe različici, preveri drevo, hash, podvojitve in varnostni kopiji. Nič nepotrjenih prepisov, niti po ponovitvi ali izgubi povezave.
- AI01, AI10–13, S0.7: nič govornih ali drugih rezultatov AI po preklicu dovoljenja/seje, vključno s pozno dostavo; noben samodejen govor, izbira ali dejanje brez namenske potrditve pacienta. Osnovni AAC deluje ob izpadu interneta, storitve ali predvidevanja.
- AI04, AI08, AI15, AI16, SYNC05–06: pred dodajanjem preveri že narejeno lokalno razvrščanje (PersonalGuide.rankAnswers in AnswerMemory), zaščito samostojnih poskusov SPOMIN in sinhronizacijo potrjenih izbir. Ne podvajaj.

### AI18 · P1 · Dokaz izvora izbire in individualno učenje
- Audit vseh klicateljev za PersonalGuide.choice/answer/music/practice/video, ActivityGuide.daily/recommendations/levels ter podatkov iz iger, učenja, klica in predvajalnikov. Pri zajemu izrecno zabeleži način dejavnosti in izvor: pacientova namensko potrjena izbira, pomočnik, demonstracija, samodejno predvajanje, skupni dogodek brez osebne atribucije, neznano.
- Za preference uporabljaj le potrjene pacientove izbire. Dokončanje, predvajanje, čas, pogled, mimika, ponovitev in pomočnikovo dejanje niso dokaz želje. Kjer izvora ni mogoče preveriti, ostane neznan; ne domnevaj, da je vsaka tipka Lanina. Od uporabnika ne zahtevaj nepotrebnega potrjevanja vsakega dotika: ločeni načini pomočnika in pacienta, jasno vidno stanje in možnost popravka; skupna igra naj šteje le pripisljive pacienteve prispevke. Klinični/učni rezultati, izpostavljenost dejavnosti in preference naj bodo ločeni.
- Stara zgodovina brez dokazljivega izvora ne trenira preferenc. Ohraniti jo je treba za ločene dovoljene preglede. Posodobitev sheme verzionirano, preveri veljavno privolitev pri zapisu, pošiljanju in sprejemu. Lokalno brisanje/ponastavitev naučenega ne izbriše klinične statistike; prejeto staro stanje ga ne oživi.
- Sprejem: najmanj 100 demonstracij/predvajanj/pomočnikovih dejanj ne spremeni preference; ločeno 100 potrjenih izbir spremeni samo relevantni profil, ponovitve in preklic pa ne. Samostojni, skupni in vodeni trening imajo ločene rezultate. Brez ocene sposobnosti po hitrosti.

### AI19 · P1 · Lokalno predvidevanje komunikacije
- Obstoječe razvrščanje dovoljenih pomenov na osnovi zadnjih 24 potrjenih izbir je izhodišče, ne nov vzporedni modul. Nadgradi ga z omejenim, razložljivim lokalnim modelom: pogostnost, svežina, potrjen prejšnji pomen iste seje, zaporedja in po potrebi prostovoljno omogočen časovni kontekst. Uporabi samo AI18 potrjene dogodke. Brez surovih prepisov, lokacije ali občutljivih podatkov; kontekst ne sme sam določiti namere. Hladen zagon oziroma malo podatkov ohrani varni privzeti vrstni red.
- Stabilni semantični ID-ji, brez premikanja glavne mreže, podikon ali stalnih DA/NE. Največ tri dodatne slikovne možnosti; vedno MORE/VEČ, zavrnitev in običajna navigacija. Predlog ne sme omejiti dostopa do sicer dosegljivih pomenov ali samodejno povzročiti govora. Ohrani že potrjeni slovenski govorni jezik, ločen ukrajinski prikaz in učni govor. Slovnica SL/UK ob sestavljanju je predlog besedila, nikoli sprememba pomena.
- Ponastavitev, izklop, pregled vzroka predloga za skrbnika; ne učiti iz neuspešnih, dvoumnih ali zavrnjenih predlogov kot pozitivnih signalov. Ločeni profili; brez spremembe osebnih slik.
- Sprejem: najmanj 100 SL in 100 UK sintetičnih vprašanj/izbir brez povezave, P95 lokalnega razvrščanja in prikaza predlogov pod 500 ms na ciljni napravi (ločeno poročaj prepoznavo govora, če je lokalna in na voljo). 0 nepotrjenih izgovorjav; 0 sprememb položajev osebnih ikon; ponovljiva razvrstitev, enak profil po uskladitvi in nespremenjen ob izklopu.

### AI20 · P2 · Tristopenjska AI arhitektura
- 1: hiter lokalni algoritem AI19, vedno dostopen. 2: opcijski lokalni jezikovni model samo po meritvah odzivnosti/pomnilnika/baterije na napravi ali odobrenem lokalnem mini PC. 3: zunanji model le ob izrecno dovoljenem obsegu, preklicu, stroškovni meji in če lokalna možnost ne zadošča. Nedostopnost višje ravni ne blokira prve.
- Jezikovna in varnostna pravila, omejitev treh možnosti, filtriranje dovoljenega kataloga, zamenjava profila, iztek seje in preklic enotni za vse tri ravni. Zunanji model ne določa odgovora ali namere; glede na privolitev naj se podatki minimizirajo. Brez namestitve novih modelov ali zunanje obdelave samo zato, ker obstaja možnost.
- Sprejem: test izpada vsake ravni, napačnega predloga, zamenjave profila, preklica med zahtevo, prevelike porabe in ponovnega zagona; osnovni AAC še vedno uporaben.

### AAC09 · P2 · Inteligentni uvoz slikovnih katalogov
- Skrbniški način: zajem fotografije, lokalne slike ali dovoljenega PDF učnega lista/komunikacijske table (npr. URI Soča). Popravek perspektive, zaznava okvirjev in motivov, predlagani izrezi, ročni zasuk, izrez in zavrnitev. Fotografije predmetov podpri brez zahteve po mrežnih črtah; zanesljiv ročni način tudi brez interneta.
- Preveri odrezane motive, sosednje slike, robove, orientacijo, prosojnost, čitljivost in velikost; predlagaj zaznane dvojnike po stabilnem pomenu in sliki. Nepopoln izrez označi za pregled, ne potrdi avtomatsko. OCR/nalepke so predlog; izvirnik in kandidat ohrani ločeno.
- Skrbniški predogled pomena, obstoječih ikon ter ločenih napisov in govora SL/UK; možnost ročnega popravka in povezave. Dovoljenje za uporabo gradiva in osebnih slik je ločeno; privzeto lokalno, zunanje pošiljanje samo po dovoljenju. Omejitve velikosti/številčnosti in varno dekodiranje, brez neomejenih arhivov. Potrditev serije/transakcijski uvoz, obnovitev po prekinitvi, razveljavitev, ohranitev osebnih fotografij in obstoječih položajev; vključitev v potrjeni katalog in sync šele po odobritvi.
- Sprejem: vsaj 100 sintetičnih različnih motivov (mreže, poševne fotografije, nepravilni razmiki, podvojitve, delni motivi), zabeleži delež pravilnih predlogov in ročnih popravkov. 0 samodejnih zamenjav osebnih slik/napisov; 0 sprememb pred potrditvijo; preveri izpad, razveljavitev, jezik in uvoz brez povezave.

### AAC10 · P2 · Preglednejše učne zbirke
- Iz izboljšav Grid vzemi le idejo funkcionalne organizacije, ne njihovega gradiva ali zaslona. Združi obstoječe vaje v smiselne sklope, npr. predmeti/razumevanje, vsakodnevne situacije, simboli/črke/številke, govor/pisanje; začasne skupine naj skrbnik nastavlja brez premika komunikacijskih ikon. Večje slikovne tarče in največ tri izbire, možnost preskoka, premora, konca in vrnitve. Pri pacientu, ki ne bere zanesljivo, ne predpostavljaj bralnega razumevanja; ohrani ukrajinski učni govor in ločeno slovensko komunikacijo.
- Ne podvajaj obstoječih učnih kategorij ali iger. Daljše vaje naj bodo prostovoljne in prilagojene potrjenim rezultatom, ne samodejno vsiljene. Sprejem: pacientov in skrbnikov pogled, ohranjene poti in napredek, nobene izgube osebnih podatkov, ločena SL/UK statistika, vse vaje še dosegljive.

## Integracija in dokazovanje
1. Najnovejši HEAD aktivne veje, pregled registra in uporabljaj samo aktualne datirane dokaze. Ohraniti vseh 55 zahtev in dodati AAC09–10 ter AI18–20. Posodobi preverjevalnik, status, kontrolni seznam in reference ob končani integraciji.
2. V enem usklajenem procesu najprej dokončaj varnost/P0, nato P1, nato P2. Vse oddaljivo zaključuj brez čakanja na naprave, a ne razglašaj fizične potrditve. Nove zmožnosti naj bodo izključljive in odobrene pred učenjem ali tvorjenjem kataloga. Če P2 ni izvedljiv/varen, zapiši natančen blocker in trajno ohrani zahtevo.
3. Gostovani CI s sintetičnimi podatki in brez podpisovanja; preveri register, ciljne teste in regresije za vse obstoječe funkcije. Končni APK šele po varnem in uspešnem preizkusu. Ne delaj lokalnih gradenj, ne uporabljaj ADB, pacientovih podatkov, produkcijskih ključev ali javnega OTA, ne nameščaj na fizične naprave brez ustreznih pogojev.
4. Izmerjene rezultate zapisuj po ID-jih: program, storitev, emulator, fizični dokaz, uporabniški sprejem. Za vsak primer navedi test, commit, CI, izmerjen rezultat in preostalo tveganje. Pred fizičnim sprejemom ohrani obstoječo varno verzijo in kopijo; ne spreminjaj kataloga, dokler ni potrjen.

## Viri za ideje
- Dnevni pregled NovaRehab – konkurenca AAC, 19. 12. 2026: inteligentni izrez, lokalno predvidevanje, izvor dejanj, Grid in merljivi testi.
- AAC Speech & Communication: https://play.google.com/store/apps/details?id=com.cm.aac
- ComunicaTEA: https://www.comunicatea.com/en/
- Trenutni register in DEVELOPMENT_STATUS.md: že delujoča/načrtovana funkcionalnost NovaRehab, ne slepo preslikavanje konkurence.
