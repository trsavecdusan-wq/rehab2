# F + G – razvojni pregled

Status: **IN_PROGRESS**, ne produkcijska predaja. Osnova E `4954ab9a56587abe8356eebd6fb412ae3a1953be`, veja `codex/development-package-f-g`, kontrolna veja `codex/checkpoint-package-e-20261211`.

## LANG-GLOBAL-001 in prvi navpični sklop nastavitev

Centralni slovar je v `app/src/main/assets/localization`: manifest podprtih jezikov in ključ/vrednost za vsak jezik. Androidov `L10n` in strežniški `localization.mjs` uporabljata isti katalog. `tools/sync-localization.py` izdela identično kopijo za obstoječi Dockerjev kontekst; CI zavrne razhajanje. Dodajanje jezikov v ta sistem ne zahteva novih vej poslovne logike. **Stari deli aplikacije še niso vsi migrirani.**

Naslednji sklop vsebuje 1387 ključev SL in UK. Iz istega vira so deterministično ustvarjeni Androidovi `strings` in fiksni spletni katalog klica. Migriranih je 437 napisov/namigov XML-postavitev, 19 kontekstnih vodičev, glavni kartični meni nastavitev in njegovi PIN-pozivi, klicni zasloni/nastavitve, obvestila in uporabniški del diagnostike. Tehnične kode dogodkov ostajajo stabilne. Jezik klicnega vmesnika je ločen od govornega jezika klica. Prevod povabila upošteva nastavljeni jezik prejemnika. Osebna imena, besedila ikon in shranjeni podatki niso prepisani.

- Jezik novega vmesnika, lokalnega strokovnega uporabnika, PDF-ja in vsakega prejemnika so ločeni. Lokalni jezikovni profili terapevtov/skrbnikov niso dokaz osebne identitete in ne dodeljujejo pravic.
- Katalog prvih 14 učnih nastavitev bere isti obstoječi zapis `learning_settings`. Spremembe, prejšnja vrednost in revizijska zgodovina so v isti šifrirani transakciji. Tudi stari učni urejevalnik uporablja to pot. Preostale stare nastavitve še niso vključene v centralni katalog.
- Zaščiten novi vstop: NASTAVITVE → NASTAVITVE, POMOČ IN POROČILA, obstoječi administratorski PIN. Terapevtski zaslon lahko odpre isti urejevalnik za izbranega pacienta, brez menjave pacientove mreže.
- Pregled pred potrditvijo, pomoč, iskanje, kategorije, priprava privzetih vrednosti, zgodovina in nova transakcija pri združljivi povrnitvi. Lokalni vodič uporablja katalog, ne oblačne AI presoje.
- CSV ima UTF-8 BOM, varno citiranje/formulsko zaščito, prevedene naslove in stabilne ID-je/vrednosti. Uvoz preveri izvorni jezik, tip, meje, revizijo, pacientov UUID, identiteto izvoza in podvojene vrstice. Jezik trenutnega vmesnika ne določa jezika uvoza. Nepersonalne predloge ne prenašajo UUID-ja ali osebnega glasu.
- Enoten izris A4 z Androidovim Unicode oblikovanjem besedila, predogledom, shranjevanjem in tiskanjem. Izbira jezika dokumenta in SL/UK dvojezični izpis. Izvirne opombe so ločene in niso strojno prepisane. Tudi prejšnji terapevtski PDF/CSV uporablja novi izvoz.
- Poročila klicev in zagona se sestavijo za jezik vsakega prejemnika. Izvirni prepisi, izbire ikon in AI-pojasnila ostanejo označeni izvirniki; obstoječi prevod prepisa v SL je ločen. Ne izmišljamo manjkajočih prevodov strokovnega besedila.
- Vsak prejemnik ima stabilen ID dostave in lastno potrdilo. Sprejetega sporočila ne ponovimo po obnovitvi procesa; negotov izid ne blokira drugih prejemnikov in ostane za ročni pregled. Stara čakajoča poročila ostanejo v prejšnjem formatu. Nova zahtevajo strežniško zmožnost `localizedMail=1`; na starem strežniku se ne pošljejo z napačno zadevo.

## Preverjanje

- **VERIFIED**: 12 testov paritete ključev, dinamičnih ID-jev, Unicode, argumentov, XML-virov, spletnih napisov in prevedenih CSV-naslovov. Dodatna preverjanja treh dejanskih PDF-jev: A4, jezik dokumenta neodvisen od UI, odsotnost tujih naslovov, nedotaknjen izvirnik in vdelane pisave.
- **VERIFIED**: 2037 Java kontrol CSV: Unicode, meje, napačno citiranje, NUL, formule, 2000 determinističnih naključnih povratnih pretvorb.
- **VERIFIED**: 154 lokalnih strežniških testov; ponudniki so simulirani. Med njimi 14 preverjanj Gmaila/lokalizacije, različne zadeve, nedotaknjen izvirnik, ponovitev po restartu, zavrnjen neznani jezik in sprememba jezika pri istem ID-ju; dva dodatna testa ločitve UI/govora klica in zavrnitve nepopolnih prevodov.
- **VERIFIED**: lokalna kompilacija in `assembleDebug` vmesnega sklopa pred zadnjimi dopolnitvami jezikovnih profilov/dostave. Končna ponovitev še sledi.
- **FAILED_TEST → popravljeno**: prvi Kotlin build je zavrnil neustrezen generični zemljevid v `JSONObject`; eksplicitno sestavljanje odpravlja težavo. Prvi polni backend test je zahteval dopolnitev opisa zmožnosti in vključitev slovarjev v simulirano pakiranje Dockerja; ponovitev 152/152 uspešna.
- **VERIFIED**: [podpisana gradnja prvega sklopa](https://github.com/trsavecdusan-wq/rehab2/actions/runs/48687931656), [16 sklopov emulatorja](https://github.com/trsavecdusan-wq/rehab2/actions/runs/48691518764) z APK `1cf44412` in testnimi popravki `0d0a6c47`. Nameščeni Android repozitorij v ločenem UID: dve sintetični identiteti, atomske nastavitve, revizije, povrnitev, različni jeziki CSV, ločena dostava, dejanski PDF v SL/UK/dvojezično. Test ne uporablja pacientovih zasebnih zapisov.
- **VERIFIED – vizualno**: 2 strani SL, 2 strani UK, 3 strani dvojezičnega PDF nastavitev in stran terapevtskega PDF. Čitljiva cirilica in šumniki, brez izginulih črk ali odrezanega besedila. Izvirne testne opombe so ločene. Vsi dokumenti so sintetični.
- **FAILED_TEST → VERIFIED**: prvi emulator je obstal pri učnem testu z neregistriranim naključnim UUID. Test zdaj ustvari dejanski sintetični profil v lastnem UID; preverjanje neznanega pacienta v aplikaciji ni oslabljeno. Podpisano gradnjo je prvič ustavil Maven HTTP 429; ponovitev istega commita je uspela.
- **WAITING_FOR_TEST**: podpisana/UI/transport ponovitev razširjene lokalizacije, varna nadgradnja in praktični SL/UK preizkus na fizičnih napravah. Za ta sklop še nista nadgrajena; nameščena ostaja 882.
- **VERIFIED**: podpisana gradnja razširjene lokalizacije `e6efd7ed`, run `48694256966`. Nadaljnji prikazni prevodi seznanjanja, napajanja in posodobitev lokalno kompilirani; odločitve o različicah/podpisu/rollbacku niso spremenjene.
- **FAILED_TEST → lokalno VERIFIED**: transport `48694257051` je po vzpostavitvi dvosmernega medija zaznal poškodovano cirilico. Testni HTTP strežnik ni navajal UTF-8; dodana sta charset odgovora in HTML meta. Androidova obstoječa WebResourceResponse je že imela UTF-8. Lokalna ponovitev pacient → sogovornik brez prepisa uspe: ločena UI-jezika, ista kamera/PeerConnection med menjavo govora, AAC v eno smer, izključitev mikrofona/oddaljenega zvoka med AAC, ponovna povezava, sprostitev medijev. Polna matrika v CI še sledi; to ni fizično poslušanje.

## Odprti obseg

LANG-GLOBAL-001 še ni dokončan: ostajajo stari dinamični meniji/izpisi, nekatera sistemska in AI-sporočila ter obstoječe spletne strani. XML-postavitve so prevedene, vendar to ne pomeni, da so prevedena tudi vsa besedila, ki jih pozneje ustvari programska koda. Centralni sistem ne pomeni samodejne potrditve prevodov celotnega izdelka. Nemščina še ni podprta; ni tihega označevanja slovenskega dokumenta kot nemškega. Aktivni že odprti stari zaslon se po spremembi jezika osveži ob ponovnem odprtju; zaščitenih zaslonov ne zaženemo mimo PIN-a.

F/G prav tako še ni končan: širitev kataloga na vse stare nastavitve, zaščitena dostava PDF-prilog nastavitev, neodvisni jeziki poslušanja na obeh napravah, novo telefonsko domače okno, igre/risanje/glasba, skupna klinična statistika vseh modulov in neodvisne naloge D. Odprti zvočni testi H niso potrjeni s kompilacijo.

Testni kandidat: **1.2.884 / 11072**, oznaka je bila 11. 12. 2026 prosta. Produkcijske izdaje, produkcijskega strežnika, podpisovanja, OTA in rollback pravil ta sklop še ne spreminja. Osebne slike in razpored mreže niso spreminjani. Dejansko dostavo nove jezikovne pošte bo treba preveriti po preverjeni uvedbi strežniške kode.
