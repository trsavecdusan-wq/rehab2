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

**VERIFIED lokalno in na emulatorju:** končna kompilacija, celotni JVM, 53 testov lokalizacije, pet testov popisa shramb ter preverjanje njegove osnove uspejo. [Podpisana gradnja 48926827961](https://github.com/trsavecdusan-wq/rehab2/actions/runs/48926827961) in [Androidova regresija 48926827707](https://github.com/trsavecdusan-wq/rehab2/actions/runs/48926827707) uspeta iz `a1c7a1e9`. Regresija uporablja dejanski podpisani APK, nadgradnjo iz 962 s sintetičnim profilom/kontaktom, obstoječi meni VIDEO, transport slik in novi `orientationStorageTest`. Dokazi so v `build/fg-review-964`.

APK 1.2.964 / 11152 ima SHA-256 `9d0224dd569d3785ad796f8e60f8b436d52aebd964000174441711b88c91da60` in isti certifikat `b253edef6ab6de917e70961c65d4d8b3cbc4727cbab109c6e9319e521583c51b`.

**VERIFIED fizično:** druga tablica SM-X306B je nadgrajena iz 962. Vseh 1051 pregledanih zunanjih datotek ima enak SHA-256; vseh 81 vozlišč mreže ohrani ID, napis, opis in položaj. Novi test iz nameščenega APK 964 uspe tudi na Androidu 16 (`build/fg-orientation-964/physical-964.txt`). To ni polna kopija zasebne baze. Izpad napajanja fizične tablice ni simuliran; nedokončan zapis je simuliran samo v ločeni testni shrambi. Skupni OTA ostaja 938; prvi tablici in telefonu nismo nameščali nove različice.
