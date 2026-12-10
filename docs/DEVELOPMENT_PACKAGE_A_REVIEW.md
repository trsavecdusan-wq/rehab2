# Paket A – tehnična predaja

Stanje: 2026-12-10. Razvojna veja `codex/development-package-a`, kandidat 1.2.874 / 11062. Končni rezultati gradnje in naprav so v [DEVELOPMENT_STATUS.md](../DEVELOPMENT_STATUS.md). To ni potrditev produkcijske pripravljenosti.

## AAC: dokazljive napake in popravki

V `MainActivity` je zaklep vhoda med govorom onemogočal naslednjo izbiro. Posamezni govori so uporabljali anonimne odložene zahteve, ki niso bile vezane na veljavnost zadnjega dotika. Dodatni komunikator je prav tako ohranjal odloženo posamezno izjavo. Te poti so odstranjene; povratni klic po koncu govora se na glavni niti izvede neposredno.

Dedupliciranje prevajanja je hranilo samo množico ključev. Ponovni dotik iste ikone je lahko ostal brez lastnega rezultata, ker je stari zahtevek pripadal prejšnjemu dotiku. `LatestSelectionRequests` ohrani eno omrežno delo in prenese namero na zadnji dotik; druga izbira, pacient ali jezik zavrne zastareli rezultat. Obstoječa generacija govornega predvajalnika še vedno preprečuje nadaljevanje starega predvajanja.

Pot `stopPlayback` brez obvestila o preklicu prej ni sporočila konca lokalnega zvoka klicnemu modulu. Ločen `onAudioStopped` obnovi klicni mikrofon tudi na tej poti. To odpravlja dokazljivo manjkajoč povratni klic; **ne dokazuje odprave odmeva**.

Politika radijskega stišanja ostaja obstoječa. Paket ne normalizira ponovno govornih datotek in ne briše predpomnilnika. Meritev 50/150 ms, dejansko prekrivanje zvoka in kakovost SL/UK zahtevajo fizično preverjanje.

## Profil, podatki in zasebnost

- Razširjen je obstoječi profil, ne nov vzporedni model. JSON zapis ohrani neznana polja in uporablja `AtomicFile`. Slovnični spol je ločen od sintetiziranega glasu; prizadeta stran od upravljalne in dominantne roke.
- Jeziki napisov, govora in učenja so ločeni. Nastavitev jezika učenja ne uvaja novega učnega modula. Kontrole se lahko ročno prestavijo v glavi; mreža se ne zrcali.
- `AacObservation` preverja UUID, nastavitev in revizijo tudi pred odloženim zapisom. `LiveTestSession` ne obide izklopa aktivnosti. `AacUsageStats` in `AacMemoryEngine` ob izklopu ne beležita novih izbir/prehodov.
- Obravnavane shrambe analitike, nastavitev spremljanja, govora in diagnostike so ločene za novega pacienta. Izvirni profil obdrži stare datoteke. Zamenjava profila ne briše izvirnikov.
- Tehnični zvočni dnevniki ne vsebujejo besedila izjav, ID-jev ikon ali poti. Diagnostika klicev ima shemo dovoljenih tehničnih polj; ne beleži SDP, naslovov kandidatov, poverilnic, imen ali prepisov. Tehnične napake ostajajo ločene od analitike uporabe.
- Osebni profil, kontrolne vsote datotek in rezultati fizičnih naprav so samo v prezrti lokalni mapi `build/`, ne na GitHubu.

## Pregled klicne poti

| Sklop | Ugotovitev iz kode | Preverjanje / omejitev |
| --- | --- | --- |
| Signalizacija | Strežnik preveri par, kontakt, smer in ID klica; dovoljuje `offer`, `answer`, `ice`, `restart`. Odjemalec preverja ID seje in zaporedje dogodkov. | Pogodbene teste izvajamo s simuliranimi ponudniki; niso omrežni test dveh telefonov. |
| SDP / ICE | Ponudbo ustvarja klicatelj. Kandidati čakajo na oddaljeni opis; generacije zavržejo stare kandidate. Ponovna ponudba ima zaščito pred sočasnim pogajanjem. | Še izmeriti menjavo Wi-Fi/mobilni in dolge prekinitve. |
| TURN | Obstoječi backend vrne `iceTransportPolicy: relay`; tudi klic na istem Wi-Fi zato zahteva delujoč TURN. Nastavitve ostajajo na strežniku. | Enak neuspeh na vseh omrežjih sam po sebi ne dokazuje napačnega SDP. Prejšnji javni rezervni TURN-test je potekel. Potrebna dejanska alokacija in prenos z nastavitvami nameščene storitve. |
| Mediji | En `mediaPromise` preprečuje dvojno inicializacijo. Lokalni tok se dodeli predogledu in PeerConnection; oddaljeni `ontrack` gradi tok brez podvajanja skladb. | Uporabnik je pri predhodnem fizičnem preizkusu 872 potrdil sliko/zvok v obe smeri. To ni test novega kandidata. |
| Dovoljenja | Preverjata se Androidovi dovoljenji kamere/mikrofona in izvor WebView; diagnostika kaže tudi `MODIFY_AUDIO_SETTINGS`. | Trenutno dovoljenje ne dokazuje dostopa kamere v ozadju ali pravilnega zvočnega usmerjanja na vseh telefonih. |
| Prepis | Priključi se obstoječemu mikrofonu WebRTC. Njegove zahteve imajo ločena izvajalnika; SDP/ICE ne čakata na AI. | Prepis izključen mora ostati del fizične matrike. Napaka transkripcije ne sme zapreti medijske povezave. |
| Ponovne povezave | Obstoječa omejitev je 3 poskuse in časovni nadzor 60 s; ob neuspehu začetne priprave sprosti tok in PeerConnection. | Preveriti brez podvojenih kamer, mikrofonov in starih odgovorov ob več zaporednih izpadih. |
| Obvestila | Dodana tehnična sled prejetega, že prikazanega, onemogočenega in neuspešno prikazanega obvestila. | FCM sprejem ni dokaz, da je uporabnik slišal zvonjenje; obvezni Doze/ozadje/zaklep/OEM testi. |
| Zgrešeni klici | Telefonska zgodovina označi prikazane zapise kot pregledane; identifikatorji so vezani na profil. | Tablični opomnik za vrnitev klica namenoma sledi drugemu pravilu: vrnitev klica ali konec dneva. |

## Odprte napake za B – EXTRA HIGH

1. **FAILED_TEST: dvojni govor/odmev.** Uporabnik ga je slišal pri fizičnem preizkusu 872. `evaluateJavascript(localSpeech(true))` se izvede asinhrono, domači predvajalnik pa lahko začne prej. Manjka potrjena zapora mikrofona pred začetkom. Ta dirka je dokazljiva iz kode; brez meritev ni dokaz, da je edini vzrok slišanega odmeva. Preizkusiti oba zvočnika, oddaljeni prejem, zakasnitev, prekinitev in napako. Živi govor pacienta naj ostane na voljo zunaj izgovarjanja ikone.
2. **Slike AAC:** datoteka nad 2 MiB se ne prenese. Dodana je sled `AAC_IMAGE_UNAVAILABLE`. Potrebna omejena predogledna slika, brez spremembe osebnega izvirnika.
3. **Končno poročilo:** del končnega prepisa je v pomnilniku strežnika. Potrebna trajna vrsta, idempotenca, obnovitev po ponovnem zagonu in jasna napaka ob nedostavljenem poročilu.
4. **Prenos aplikacije:** pred objavo preveriti javno namestitveno stran in HTTP dostopnost dejanskega APK. Zaznana povezava do še neobjavljene 872 ne sme postati razlog za objavo nestabilne produkcijske izdaje.
5. **Omrežna matrika:** obe smeri, vse štiri Wi-Fi/mobilne kombinacije, zavrnitev, konec, ponovni klic, izpad/povratek, ozadje, prepis vklop/izklop. Izvedba mora hraniti razločene rezultate po napravah in omrežjih.

## Datoteke in ponovitev testov

- AAC: `MainActivity.kt`, `AacCommunicatorActivity.kt`, `aac/AacAudioPlayer.kt`, `aac/LatestSelectionRequests.java`.
- Profil/jeziki: `patient/PatientProfile.kt`, `patient/PatientProfileStore.kt`, `patient/PatientAccessSettings.kt`, `PatientPersonalizationActivity.kt`, `aac/AacPatientVoiceSettings.kt`, `patient/PatientSpeechGrammar.java`, `aac/AacLanguageResolver.kt`, `aac/QuestionChoicePanel.kt`, `aac/AacSpeechCache.kt`.
- Zasebnost/UI: `aac/ai/AacObservation.kt`, `aac/AiObservationSettings.kt`, `aac/LiveTestSession.kt`, `aac/AacUsageStats.kt`, `aac/AacMemoryEngine.kt`, `aac/TechnicalAudioEvent.java`, `aac/TechnicalAudioPreferences.kt`, pripadajoče nastavitvene aktivnosti in manifest.
- Klici: `calls/CallDiagnostics.kt`, `calls/CallMissed.kt`, `calls/CallPush.kt`, `assets/calls/call.js`, `calls/CallMediaView.kt`.
- Preizkusi: [navodila za paket A](../tests/package-a/README.md), `tests/package-a/run.ps1`, `tools/Test-RehabDevices.ps1`, `backend/call-media.test.mjs`, `.github/workflows/android.yml`.

Celoten primerljiv seznam je v razliki med `4204cd2` in razvojno vejo. Nobene spremembe podpisovanja, OTA/rollback pravil, odvisnosti, osebnih slik ali datotek razporeda mreže ni v paketu A.
