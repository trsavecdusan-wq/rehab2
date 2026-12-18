# NovaRehab – stalna pravila za redne testne nadgradnje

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

## Trajni register zahtev

Ob vsaki različici preglej odprte vrstice docs/FEATURE_REGISTER.md in dokaze, posodobi številko pregleda in zaženi python3 tools/check_feature_register.py. Ob novih zahtevah dodaj trajne ID tudi v preverjevalnik. Ohraniti je treba vse zahteve. Preizkus na emulatorju, fizični preizkus v laboratoriju, produkcijsko delovanje in potrditev uporabnika so ločeni dokazi.
