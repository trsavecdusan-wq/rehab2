# Zasebna nadgradnja F1 · S0.6 in DIST01

Različici 868 in 1100 bereta samo javni seznam stabilnih izdaj. Zasebne izdaje nimajo tega naslova ali formata. Že podpisanega APK ni mogoče dopolniti na mestu. Za prvi prehod je potrebna ena potrjena namestitev iz zasebne povezave na vsaki napravi. Kjer je mogoče, preskoči 1100 in uporabi šele prvi podpisani par z odjemalcem. 1102 / 11290 in 11291 sta razvojni rezervaciji. Podpisni postopek za 1100 ni dovoljenje za drugo gradnjo. Ne zamenjaj datotek ali sprožaj javnega OTA.

## Pred prvo uporabo

1. Na strežnik s preverjeno konfiguracijo klicev uvedi spremembe iz backend šele po odobritvi. Postopek ne zahteva nove storitve. Za zasebno branje uporabi ločen omejen žeton samo za zasebni repozitorij izdaj s pravico Contents read in nujnimi metapodatki. Hrani ga samo v strežniški skrivnosti NR_OTA_READ. Brez dostopa za pisanje, brez podpisnih virov in brez beleženja glav, teles, povezav ali oznak naprav. Preklic ali potek ustavi dostavo.
2. V posodobljenem odjemalcu odpri NADGRADNJA → ZASEBNA NADGRADNJA. Pred dodelitvijo dostopa je prikazana oznaka naprave. Ni prijavna poverilnica. Uporabi jo samo v zasebnih nastavitvah. Ne združuj naprav s skupnim imenom ali profilom. Vsaka zahteva ima tudi lastno avtentikacijo. Če profil ni povezan, najprej preveri obstoječo povezavo. Ne ustvarjaj novega povabila za že povezano napravo.
3. V NR_OTA_GRANTS nastavi objekt JSON oblike `{"<oznaka naprave>":{"from":11290,"to":11292,"receipt":"<64 malih šestnajstiških znakov>"}}`. To je primer, ne dovoljenje. Uporabi dejanski izvor, cilj in SHA-256 preverjenega package.json iz zasebne izdaje beta-<to>-from-<from>. Dostop se odobri posebej za vsako napravo in par. Pri vsaki naslednji izdaji zamenjaj vnos samo po pregledu dokazil. Odstranitev vnosa in ponovni zagon strežnika preprečita nove prenose. Že prenesenih datotek ne izbrišeta.
4. Najprej preveri aktualni paket, kodo, podpis, vlogo, svežo celovito šifrirano kopijo in dokaz obnovljivosti ter obnovitveni APK za točno izvorno različico. Lokalna kopija APK ni kopija podatkov. Vrstni red je prvi telefon, druga tablica, drugi telefon, glavna tablica. Na vsaki posebej odobri prenos in potrdi sistemsko namestitev. Po zagonu preveri vlogo, stike, podatke in klice. Ne briši aplikacije. Ustavitev pri eni napravi ne spremeni drugih.

## Pogodba in preverjanje

POST privateUpdate in privateApk pod /v1/calls uporabljata obstoječo avtentikacijo ter svež pregled preklica. Preverjanje pare veže na SHA-256 izvornega APK, kodo, zasebno izdajo, točno dokazilo, indeks private-ota.json in oba odtisa. Strežnik posreduje samo redni APK. Prenos uporablja promet strežnika. Odjemalec izvede preverjanje paketa, certifikata, višje sode kode in odtisa ter ponovno preveri dovoljenje. Ob prekinitvi ponovi zasebno preverjanje. Ni preklopa na javni prenos. Povrnitev ostane ločen odobren postopek.

[Strežniški preizkus](https://github.com/trsavecdusan-wq/rehab2/actions/runs/50806759255) uporablja izmišljene podatke. Dostop na živem strežniku, prenos na napravah in obnova ostanejo ločena merila.
