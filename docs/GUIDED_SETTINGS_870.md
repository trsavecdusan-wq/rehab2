# NovaRehab 1.2.870 / 11058 — vodene nastavitve

Nova pomoč je dosegljiva z gumbom **VODI ME** na vrhu nastavitev. **PREJŠNJI** in **NASLEDNJI** listata kratke razlage. **POKAŽI NASTAVITEV** zapre pomoč, pomakne zaslon do vidnega elementa in ga začasno označi. Uporabnik nato nastavitev uredi in shrani z njenimi običajnimi gumbi. Vodič ne izvaja klikov na nastavitvah, ne shranjuje vrednosti, ne pošilja povabil in ne obide PIN-a.

Glavne kartice vsebujejo simbol in opis. **STIKI IN KLICI** zdaj odpre dejanski zaslon stikov namesto starega obvestila o prihodnji funkciji; preverjanji naprednega in skrbniškega PIN-a ostaneta. Napajanje ima drsenje za manjše zaslone.

## Pokritost

19 tem: glavni pregled, pacient, komunikator, govor, orientacija, dodatne nastavitve, stiki, posodobitve, radio, napajanje, urejanje ikon, mreža/jeziki, kiosk, povezava, AI/prepis/e-pošta, osebne slike/glas, AI-predlogi, ciljni pregled govora in lokalna glasba. Navodila so v slovenščini. Posamezni urejevalni dialogi ohranijo obstoječe gumbe in postopke.

Povabila se še vedno pošiljajo prek nameščene sporočilne aplikacije. Vodič ne uvaja novega načina pošiljanja.

## Preverjanje

- Izvor APK: `48c640cd4bbd87b140109b798a7c521a37684afc`, ločena veja `codex/guided-settings-870`.
- GitHub Android build [47943327990](https://github.com/trsavecdusan-wq/rehab2/actions/runs/47943327990): uspešen debug in podpisani release; 54/54 strežniških testov uspešnih.
- Podpis SHA-256: `b253edef6ab6de917e70961c65d4d8b3cbc4727cbab109c6e9319e521583c51b`, enak obstoječemu; podpisni shemi v1 in v2 preverjeni.
- APK SHA-256: `2e8adf1b581e256512275ec170f338c437346d36f0c17876bd972ae54dd8682c`.
- Fizična Galaxy Tab Active3 SM-T575 / Android 13: uspešna nadgradnja 1.2.868 → 1.2.870. Preverjeni vodiči glavnega pregleda, stikov, dodatnih nastavitev in radia: naprej, nazaj, označitev nastavitve, zapiranje. Kartica stikov zahteva oba obstoječa PIN-a. Vrnitev na komunikator uspešna.
- Vseh 1.052 zunanjih datotek aplikacije ima enake SHA-256 pred in po nadgradnji. Napisi in položaji glavne mreže so enaki pred nadgradnjo, po namestitvi in po končanem preizkusu.
- Emulator Android 11 [47943328559](https://github.com/trsavecdusan-wq/rehab2/actions/runs/47943328559): uspešen. Podpisana nadgradnja iz 852 ohrani sintetični UUID, zasebno datoteko in kontakte. Preverjeni vodiči glavnega pregleda, petih razdelkov, ikon, posodobitev in stikov; navigacija in PIN, ohranitev izbire prepisa po ponovni namestitvi/zagonu, mreže 3 × 3 do 6 × 6, ločena gumba za klic/preklic in predaja povabila sveži namestitvi. Pregledani posnetki prikaza pomoči in kartic.
- Ni ponovljeno: fizični telefon sogovornika, dejanski klic prek mobilnih podatkov, poslušanje govora, dostava e-pošte in vizualni pregled prav vsake teme pomoči. Te funkcije pri tej spremembi niso bile spreminjane.

## Spremenjene datoteke

- `SettingsGuide.kt`, `SettingsGuideTopics.kt`, `settings_guide_ids.xml`: skupni vodič in besedila.
- `SettingsActivity.kt`: kartice, povezava stikov in izbira ustreznega vodiča.
- `AacEditorActivity.kt`, `AacPackSettingsActivity.kt`, `BackupSettingsActivity.kt`, `CallSettingsActivity.kt`, `DevelopmentReviewActivity.kt`, `KioskSettingsActivity.kt`, `LiveCaptureActivity.kt`, `LiveTestActivity.kt`, `LocalMusicActivity.kt`, `PatientPersonalizationActivity.kt`, `PowerSettingsActivity.kt`, `RadioSettingsActivity.kt`, `SpeechRepairActivity.kt`: vključitev pomoči.
- `activity_power_settings.xml`: drsenje.
- `app/build.gradle`: številka različice; podpisovanje nespremenjeno.
- `tests/video-calls/ui.py`: preizkusi vodičev, navigacije, ohranitve podatkov in PIN-a, omejeni na CI-emulator.

Pacientova mreža in vsebina, podpisovanje, pravila obnove, strežnik, `main` ter stabilni OTA niso spreminjani. Izdaja je namenjena testiranju.
