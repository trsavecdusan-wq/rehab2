# Fizična preverjanja F + G — Android 16

## Zaščita nastavitev in nadgradnja 964

SM-X306B je nadgrajena 962 → **1.2.964 / 11152** z istim certifikatom. SHA-256 APK: `9d0224dd569d3785ad796f8e60f8b436d52aebd964000174441711b88c91da60`. Vseh 1051 zunanjih datotek ostane enakih, 81 vozlišč glavne mreže ohrani ID, napise, opise in položaje; MainActivity je v ospredju. Nobena druga naprava ni nadgrajena. Dokazi: `build/device-tests/20261212-045635` in `build/incident-938-second-tablet/*964*`. To ni polna kopija zasebne baze.

Ločeni `orientationStorageTest` iz dejanskega APK prestane poškodovan/manjkajoč/star/prevelik/neveljavno kodiran vir, izrecen zapis, Unicode in neznane razširitve, simuliran nedokončan atomski zapis ter nedosegljivo shrambo. Isti osnovni test je na 962 dokazano odpovedal zaradi prepisa izvirnika. Uporablja samo testni UID; fizičnega izpada napajanja in poškodovanja pacientove datoteke ne izvaja. [Podrobnosti](ORIENTATION_STORAGE_SL.md).

Pred nadgradnjo je bila na 962 dodatno preverjena dejanska lokalna sinteza SL/UK pri treh hitrostih brez aktivnega omrežja. Prvotni Wi-Fi in mobilni podatki so obnovljeni. To so dogodki predvajalnika, ne poslušanje ali meritev kakovosti glasu; [ločeno dokazilo](INCIDENT_948_VERIFICATION_SL.md).

## Izbrane predloge na nameščeni 960

Na SM-X306B / Android 16 je podpisana 1.2.960 / 11148 iz `caeea981`, APK SHA-256 `90c5239c67bced1974e8f3084874368199c9f51b44cf807056efebfe983b0717`. Preverba nadgradnje ohrani isti certifikat, 1051 enakih zunanjih datotek in 81 enakih vozlišč mreže (ID, napis, opis, položaj). Samsungov sistemski poziv za posodobitev je zakrival aplikacijo; REHAB je bil vrnjen v ospredje brez potrditve sistemske posodobitve. Telefon in prva tablica sta nespremenjena.

**VERIFIED selectedTemplateTest** naloži razrede dejansko nameščenega APK v testni UID brez internetnega dovoljenja. Ustvari samo sintetične profile in izvozi `learning.level` ter `games.memoryPairs` v SL in UK. CSV se res zapiše in ponovno prebere. Predogled ne piše; brez izrecnega načina predloge je prenos na drug profil zavrnjen. Po izrecnem uvozu ostane neizbrano število ponovitev nespremenjeno. Isti ID ponovitve ne podvoji audita; po zaprtju in ponovnem odprtju šifrirane baze sta vrednosti in revizija ohranjeni. Izvirni CSV ostane enak. Poskus izvoza osebnega glasu, dovoljenja za fotografije/evidenco uporabe in nastavitev ogledala/modulov je zavrnjen.

Razširjena ponovitev preveri vsa neizbrana polja in obliko celotnega posnetka, ne le števila ponovitev; vrednosti in revizija izvornega sintetičnega pacienta ostanejo enake. Tudi ta preizkus na nameščeni 960 uspe.

Dokazila: `build/fg-physical-960/selectedTemplateTest.txt`, `selectedTemplateTest-all-fields.txt` in dva sintetična CSV. To ni prenos resničnega pacienta ali ročno shranjevanje prek zunanjega ponudnika dokumentov; slednji dialog je posebej preizkušen in preklican na emulatorju. Native regresija je dodana prihodnjim scenarijem `settings_review`.

Spodaj so prejšnje kontrolne točke in njihovi ločeni dokazi.

12. 12. 2026. SM-X306B, nameščena podpisana testna 1.2.952 / 11140. Produkcijska OTA ni spremenjena. Testna instrumentacija `com.novarehab.ui850` ima lastno shrambo in podpis ter nima internetnega dovoljenja. Naloži razrede nameščenega APK in jih preveri s sintetičnimi profili; pravih pacientov ne spreminja.

| Preverjanje | Rezultat | Obseg |
|---|---|---|
| Šifrirana baza | VERIFIED | Android Keystore, AES-GCM, ponovni zagon, izolacija lastnikov, atomska in idempotentna obnova |
| Nastavitve in vodič | VERIFIED | Skupna transakcija vrednosti/audita/napredka, preklic, konflikt revizij, preskok, nadaljevanje in delna zgodovinska obnova |
| Ogledalo | VERIFIED | Enkratna migracija starih vrednosti, izolacija in povrnitev; to ni nov test kamere |
| Igre | VERIFIED | Skupna šifrirana shramba, nadaljevanje, izolacija, idempotentnost, evidenca uporabe in poročila |
| Risanje | VERIFIED | Šifrirano nadaljevanje/razveljavitev, izolacija, audit, metrike in izvozi |
| Klicni renderer govora | VERIFIED tehnično | SL/SL, SL/UK, UK/SL, UK/UK; pravi izbor lokalne sintetične datoteke, faktor hitrosti izvirnika/rezervnega izvirnika, prevedena pripravljena datoteka pri 1, en callback, preklic in zaščita profila |
| Dejanska izgovorjava/odmev klica | NOT_TESTED v tem sklopu | Sintetični renderer ne vključuje mikrofona, omrežja ali akustične ocene |

Dokazila ostajajo lokalno v ignorirani mapi `build/fg-physical-952`: posamezni `*Test.txt`, popravljeni `callSpeechTest-fixed.txt`, PDF/CSV in rendrirane strani. Stari `callSpeechTest.txt` ohrani prvotno napako `NoSuchMethodException`, ker je test uporabljal podpis rendererja pred spremembo hitrosti. Produkcijska metoda ni bila zaradi tega spreminjana.

## Dokumenti

Pregledanih je vseh **38 strani**: vodič 6, zgodovina 4, obdobni povzetki 4, igre 16, risanje 4 in sintetični prelom 4. SL, UK in dvojezični izpisi so berljivi, posebni znaki in cirilica prisotni, vsebina se ne odreže; naslov testne skupine ostane s prvo skupino. Izvirni testni zapis je vključen samo v izrecno izbranem izvirnem izvozu.

Android 16 v teh dokumentih uporablja pisave Type3 s programi znakov. Prvotni test, ki je poznal samo FontDescriptor/FontFile, je zato napačno zavrnil dokument. Skupni pregled `pdf_fonts.py` zdaj za vsako pisavo zahteva vse vdelane programe oziroma pri Type3 neprazne CharProcs, ToUnicode in razrešena imena kodiranja. Ne zadošča ena pravilna pisava v dokumentu. Sedem enotnih testov vključuje manjkajoč program, znak, Unicode, napačno kodiranje in neveljavnega potomca.

Preverjanja besedila, jezika, CSV in vseh pisav uspejo na fizičnih datotekah. Isti strožji pregled uspe tudi na starejših datotekah emulatorja API 30. Vizualni pregled ostaja ločen dokaz in ga preverjanje virov pisave ne nadomešča.

## Obnovitveni regresijski test

[48913393134](https://github.com/trsavecdusan-wq/rehab2/actions/runs/48913393134) uspe na emulatorju API 30 s podpisanim APK 952: nadgradnja iz javne 938, ponovni zagoni, izolirani padci, obnovitveni prag, napačen PIN, nadzorovana izolacija, ohranitev identitete/kontaktov in govorne nastavitve. Nativni govorni test izmeri ustavitev 79 ms v eni ponovitvi in prestane zakasnele/stare/podvojene/zavrnjene potrditve, ustavitev ter spremembo nastavitev.

Predhodna neuspešna priprava vzorca v tuji shrambi je odpravljena z ustvarjanjem sintetične tišine v lastnem UID. To ni dokaz zaznane glasnosti, pravilne izgovorjave ali delovanja WebRTC mikrofona. Fizično preverjanje obnovitvenega zaslona in poslušanja govora sta opisana ločeno v `INCIDENT_948_VERIFICATION_SL.md`; pravemu pacientu sesutij ali ponastavitve nismo sprožali.

## Dopolnitev na 954 — učenje in celotni večjezični izvozi

Na isti SM-X306B, s podpisanim APK 1.2.954 / 11142, sta v ločenem testnem UID uspela `learningTest` in `localizationTest`. Učenje preveri dva sintetična profila SL/UK, ločene nastavitve in napredek, premor, nadaljevanje po ponovnem odprtju, idempotenten zaključek, zavrnitev starega lastnika ter nespremenjen izvirnik ob delovni kopiji fotografije. Testna instrumentacija nima internetnega dovoljenja; to ni pacientov praktični preizkus učenja.

Lokalizacijski test preveri dejansko šifrirano shrambo, atomsko zavrnitev neveljavne skupine nastavitev, ponovitev in povrnitev ter uvoz ukrajinskega CSV neodvisno od jezika vmesnika. Izvirne izjave ostanejo ločene in nespremenjene. Preverjeni so tudi lokalni koledarski izračuni in prehodi poletnega časa.

Pregledanih je vseh **55 dodatnih strani v 27 PDF-jih**: nastavitve 23, pacient s starostjo/brez 4, dogodki 4, rehabilitacija 4, terapija 5, združeni pregled 5, uporaba 6 in prelom 4. SL/UK/dvojezične različice so čitljive, brez odrezanih vrstic ali manjkajočih ciriličnih znakov. Izvirne testne opombe ostanejo izvirniki. `pdf_language.py` zdaj uporabi skupno preverjanje vseh pisav za vsak izvoženi PDF, ne samo poročil nastavitev; testi vseh teh datotek uspejo.

Dokazila: `build/fg-physical-954/learningTest.txt`, `localizationTest.txt`, `documents-check.txt`, izvozi ter `overview-01.png` do `overview-14.png`. Prva lupinska kontrola je napačno obravnavala večvrstični izhod uspešnega učnega testa kot neuspeh; preverjen je celotni izhod in test ni bil po nepotrebnem ponovljen. Pravi profil, njegove fotografije, govor in prejemniki niso bili spreminjani; elektronska pošta ni bila poslana.

## Omejitve

Celotni katalog vseh starejših nastavitev, preverjene profesionalne vloge, večnapravna sinhronizacija, varna samodejna pošta nastavitev ter preostale zahteve F + G niso s tem zaključene. Fizični test ni test s pacientom. Telefona in prve tablice ta sklop ni spreminjal.
