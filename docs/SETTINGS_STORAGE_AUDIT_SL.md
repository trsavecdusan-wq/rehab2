# Popis dostopov do nastavitev — F + G

Stanje 12. 12. 2026: **PARTIAL**, ne potrditev popolnosti kataloga. Delujoči centralni katalog vsebuje 46 polj. Učenje, evidenca uporabe, igre, risanje, ogledalo in spodnji moduli berejo svoje avtoritativne šifrirane zapise; stare preference ogledala in modulov se prenesejo enkrat, izvirniki ostanejo.

## Ponovljiva kontrola

`python tools/audit-settings-storage.py --check` pregleda samo izvorne datoteke Java/Kotlin. V začetnem popisu je 110 datotek, 135 odpiranj SharedPreferences, 214 tipiziranih zapisov, 78 datotečnih zapisov, 6 odpiranj šifrirane baze, 7 konstrukcij SettingsStore in 8 dostopov ProfileDocument. To so klicna mesta, **ne število nastavitev**. Zapisi vključujejo tudi predpomnilnik, medije, Bundle in izvoze; njihovega pomena ni varno sklepati samo iz imena metode.

Osnova `tests/package-fg/settings-storage-baseline.json` shrani izključno izvorne poti, vrste operacij in števila. Ne vsebuje argumentov, ključev, privzetih vrednosti, vsebine datotek ali podatkov naprave. Nova datoteka, odstranjen dostop ali spremenjeno število operacij zahteva pregled. Osnove se ne posodablja samodejno. CI izvaja tudi preizkuse prezrtja komentarjev, nizov, večvrstičnih zapisov in sprememb dostopa.

Pregledana sprememba kandidata 964: `StatusOrientationSettings` ima dva klica `AtomicFile` (branje in pisanje) namesto enega `writeText`; skupno število zaznanih datotečnih mest je zato 79. [Dokaz napake in popravek](ORIENTATION_STORAGE_SL.md) ohranita isto avtoritativno datoteko in odpravita prepis ob neuspešnem branju. Spremenjena je samo ta vrstica osnove; ostali dostopi so nespremenjeni.

To je varovalo proti neopaženemu širjenju starih shramb. Ne zazna vsakega novega ključa prek že obstoječega splošnega shranjevalnika, refleksije, interpoliranega niza ali drugega API. Enako število klicev ni dokaz enakega pomena. Pregled preslikav posameznih polj in dejanskih bralcev/piscev ostaja obvezen.

## Preostale skupine

| Skupina | Obstoječi vir | Naslednji pogoj za vključitev |
|---|---|---|
| Glavna mreža, predstavitev in podikone | AacProfile, AacHomeLayout, AacIconPresentation, AacPackSettingsActivity | Ohraniti obseg globalnih in pacientovih vrednosti, zaščitene osebne slike in vsak obstoječi zapisovalec; brez samodejne prerazporeditve |
| Govor, hitrost, glasnost in dušenje radia | AacPatientVoiceSettings, AacSpeechTimingSettings, AacSpeechLoudnessSettings, AudioDuckingSettings | Ohraniti pravkar preverjeno zvočno pot in predpomnilnik; katalog ne sme ustvariti drugega glasu ali hitrosti |
| Usmerjanje pogovora in orientacija | AacGuidedFollowUpSettings, StatusOrientationSettings | Razločiti nastavitve cele naprave od nastavitev pacienta; prenesti vse bralce in pisce skupaj |
| Klici, kontakti, jeziki in prejemniki | CallContactStore, CallIdentity, CallTranscription, AacEmailRecipients, L10n | Kontaktov in dovoljenj ne obravnavati kot navadne uvozne nastavitve; preverjeni prejemniki/vloge še niso zaključeni |
| Mikrofon, AI in poročanje | LiveCaptureSettings, AiObservationSettings, LiveReporting, EventClips | Ohraniti dovoljenja in zasebnost; API-podatki ne sodijo v izvoz, audit ali AI-kontekst |
| Kiosk, napajanje, obnova in OTA | KioskPolicy, PowerRecovery, StartupRecovery, CallUpdates | Sistemske števce, varnostna stanja in OTA podatke izločiti iz običajnega uvoza; pravila ostanejo nespremenjena |
| Radio, datoteke in vsebinski podatki | RadioPlayerController, RadioStationStore, LocalMusicStore, PatientGallery | Ločiti uporabniške nastavitve od vsebine, seznamov postaj, predpomnilnika in izvoznih datotek |

Pri nadaljnjem prenosu mora obstajati en avtoritativni vir. Vzporedni zapis v staro in novo shrambo ni dokaz atomske migracije. Pred fizično uporabo so potrebni preverjanje starih vrednosti, ponovnega odprtja, vseh zapisovalcev, različnih pacientov in povrnitve. Ta popis ničesar ne migrira in ne spreminja podatkov.


## Pregled 1008: odobritev zgodovinskih poti

`AacLegacyRouteRecovery.kt` dodaja en AtomicFile v obstoječi zasebni mapi aktivnega UUID: `legacy-routes-v1.json`. To je preverjena odobritev 19 dovoljenih povezav, ne nova splošna nastavitev ali kopija kataloga. Vsebuje shemo, UUID, kontrolne vsote, identifikator zasebne kopije, način mreže in pomenske pare. Ne vsebuje besedil pogovorov, gesel, ključev ali osebnih fotografij.

Pregledani poti pisanja sta aktivacija iz obstoječega zaščitenega urejevalnika in povrnitev, ki izbriše samo odobritev. Pred aktivacijo obstoječi PatientImageStore izdela zasebno kopijo in adapter primerja vse kopirane vire. Branje preverja isti profil, katalog, kopijo in dovoljene povezave; napaka ohrani prvotni prikaz. Izvirni katalog, fotografije, govor in splošne nastavitve niso prepisani. Kopija zajame vezane zasebne slike; to ni celovita varnostna kopija galerije/P8.

Posodobljen je samo vnos tega pregledanega razreda v konservativnem inventarju. Inventar še vedno ni dokaz popolnosti kataloga vseh nastavitev. Sintetični Androidov test aktivacije, zavrnitve spremenjenega vira/kopije, menjave profila in povrnitve je pripravljen; rezultat CI se beleži v DEVELOPMENT_STATUS.md.


1010: en obstoječi bralni dostop do oznake starega domačega razporeda je prestavljen iz MainActivity v AacRuntimeCatalog. Ista datoteka, ključi in privzete vrednosti; ni novih zapisov ali migracije nastavitev. Pregled in glavna mreža uporabljata isto sestavo kataloga.
