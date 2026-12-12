# Varno branje in zapis nastavitev orientacijskega govora

## Dokazana napaka na 962

12. 12. 2026, SM-X306B / Android 16, dejanski podpisani APK 1.2.962. Ločeni testni APK brez internetnega dovoljenja naloži razrede REHAB in poda svoj `ContextWrapper`, katerega zunanja mapa je izključno pod lastnim testnim UID. Nobena datoteka pacienta se ne bere ali spreminja.

`orientationStorageTest` zapiše namerno nedokončan sintetični JSON. Že klic `StatusOrientationSettings.load()` spremeni njegove izvirne bajte in test odpove z `Reading corrupt orientation settings overwrote original bytes`. Dokaz je `build/fg-orientation-964/baseline-962.txt`. Vzrok je veja `catch`, ki je med branjem klicala `save(defaults)`. Tudi normalizacija veljavne stare datoteke in manjkajoč vir sta prej povzročila zapis.

To je ločena dokazana napaka hrambe, ne ponovna razlaga sesutja 938 ali akustičnih težav videoklica.

## Kandidat 964 / 11152

- Branje vrne združljiv normaliziran pogled v pomnilniku, ne zapisuje privzetih vrednosti v manjkajoč, poškodovan ali star vir.
- Branje je omejeno na 64 KiB in zahteva veljaven UTF-8. Neveljavni izvirnik ostane nedotaknjen.
- Izrecno shranjevanje uporabi Androidov `AtomicFile`; zadnji dokončani zapis preživi nedokončan novi zapis. Branje in pisanje sta v istem procesu sinhronizirana.
- Pri veljavnem starem dokumentu se ohranijo tudi neznana razširitvena polja. Lastna imena virov in cirilica ostanejo izvirniki.
- Izrecno shranjevanje čez neberljiv ali prevelik obstoječi vir vrne neuspeh in ga ne nadomesti. Obstoječi zaslon prikaže svoj lokalizirani neuspeh shranjevanja. To ni avtomatsko popravilo poškodovane datoteke.
- Obstoječi JSON, pot, javni metodi in privzete vrednosti ostanejo združljivi. To ni selitev v novo shrambo ali zaključek vključevanja tega sklopa v centralni katalog.

## Preverjanje

Nova izolirana regresija preveri poškodovan, manjkajoč, star, prevelik in nepravilno kodiran vir; izrecno shranjevanje, ohranitev neznanega polja in Unicode; nedokončano pisanje; zavrnitev prepisovanja neveljavnega vira ter nedosegljivo shrambo. Scenarij `settings_storage` uporablja dejanski podpisani APK na zavrgljivem emulatorju po varni nadgradnji sintetičnega profila. Noben test ne briše podatkov prave aplikacije.

**IN_PROGRESS:** nova kompilacija, podpisana gradnja, test popravka na Androidu in fizično preverjanje še potekajo. Do pozitivnega rezultata je na drugi tablici preverjena 962. Izpad napajanja fizične tablice ni simuliran; nedokončan zapis je simuliran samo v ločeni testni shrambi. Skupni OTA ostaja 938.
