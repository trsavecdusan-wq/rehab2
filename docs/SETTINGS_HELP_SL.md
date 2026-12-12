# Lokalna pomoč pri nastavitvah — 1.2.962 / 11150

**IMPLEMENTED / PARTIAL AI-HELP-001.** V zaščitenem zaslonu NASTAVITVE, POMOČ IN POROČILA je nova možnost »Pomoč in vprašanja«. Pokaže dejansko različico aplikacije, sprejme do 500 znakov vprašanja ter ponudi ustrezna lokalna navodila. Deluje brez omrežja in uporablja isti centralni SL/UK katalog kot vmesnik in poročila.

## Obseg

Dvanajst tem vodi do jezikov učenja, učenja, iger, risanja, ogledala, spodnjih modulov, PDF, predlog CSV, zgodovine, jezikov prejemnikov, vodenega pregleda in obnove. Ime ali tehnični ID nastavitve odpre obstoječi urejevalnik s trenutno in privzeto vrednostjo. Ostajata osnutek in izrecna skupna potrditev sprememb.

Neznano vprašanje dobi jasen odgovor, da lokalna pomoč nima preverjenih navodil. Vprašanje se ne izvede kot ukaz. Pomoč ne obljublja še neizvedene samodejne dostave PDF, polne kopije pacienta ali overjene prijave terapevta. Vprašanja se ne shranjujejo, ne vpisujejo v dnevnike in jih REHAB ne pošilja na strežnik. Iskanje uporablja metapodatke dovoljenega kataloga, brez pacientovih vrednosti, datotek ali skrivnosti.

Narekovanje zahteva izrecen pritisk in potrditev obvestila o zunanji sistemski storitvi Android. Storitev lahko uporablja internet; pisna pomoč je ne potrebuje. Manjkajoča ali zavrnjena storitev vrne uporabnika k pisnemu vnosu. Aplikacija zaradi tega ne pridobi novega dovoljenja za mikrofon. Med aktivnim klicem je odpiranje narekovanja zavrnjeno tako pred obvestilom kot tik pred zagonom. Zapozneli rezultat med klicem ne odpre pomoči. Klicna zvočna pot se ne spreminja.

## Preverjanje in meje

To je deterministična pomoč z lokalnimi navodili, ne napredna oblačna pogovorna AI. Ne razlaga še vseh starejših nastavitev in ne diagnosticira zdravstvenega stanja. Obstoječi vodič po katalogu, napredek, audit in PDF ostajajo isti.

Lokalna kompilacija (1 min 51 s, zadnja zaščita 1 min 31 s) in celotni JVM uspeta, vključno s 167 kontrolami novih tem, resničnih ciljev, SL/UK, nedovoljenih vprašanj in omejitve dolžine. Prvi test je odkril manjkajoč ukrajinski izraz za vodiča; dopolnjen slovar in ponovitev uspeta. [Androidov UI 48923039227](https://github.com/trsavecdusan-wq/rehab2/actions/runs/48923039227) uspe: pisni vnos, urejevalnik, neznano vprašanje, preklic obvestila o narekovanju in prehod do jezikovnih nastavitev v obeh jezikih. Pregledani so tudi zaslonski posnetki teh poti in kompaktna navigacija; dokazi so v `build/fg-review-962`.

Dejansko prepoznavanje govora pri ponudniku, prekinitev zunanjega narekovanja ob novem dohodnem klicu in praktična uporabniška ocena pomoči so **NOT_TESTED**. Emulator ne bo predstavljen kot dokaz teh zmožnosti. Podpisana 962 je nameščena samo na SM-X306B; 1051 zunanjih datotek in 81 elementov mreže je ohranjenih. V OTA ni objavljena.
