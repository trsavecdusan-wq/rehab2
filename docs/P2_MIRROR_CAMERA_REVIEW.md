# P2 – ogledalo in kamera

13. 12. 2026. Različica **1.2.980 / 11168**, razvojna veja `codex/development-package-f-g`. HIGH je uporabnik potrdil; dejanska nastavitev z orodjem ni dostopna. P2 je pripravljen za naslednji paket v spodaj opisanem obsegu, ne predstavlja zaključka celotnega F + G ali potrditve vseh fizičnih klicnih poti.

## Ugotovitev in popravek

Prejšnji MirrorPanel je v TextureView ponovno uporabil kot senzorja in obrat sprednje kamere. Kamera že preda transformiran predogled. Na SM-X306B ima zadnja kamera kot 90°, sprednja 270°; dodatni obrat zato ni ustrezal pokončni tablici. To je konkretna napaka v transformaciji, ne sprememba podatkov ali fizične orientacije naprave.

Nova geometrija popravi razmerje slike in samo rotacijo zaslona, nato enakomerno poveča sliko do zapolnitve okna. Del robov se lahko obreže; obraz se ne raztegne. Izbira toka daje prednost ustreznemu razmerju stranic pred številom pik, največ 1920 × 1080. JPEG uporablja ločen obstoječi izračun orientacije in normalizacijo EXIF pri shranjevanju. Kratki SL/UK napisi NAZAJ, SLIKAJ in KAMERA imajo enake širine; dostopnost ohrani polne opise.

Podlaga: [Android Camera2 preview](https://developer.android.com/media/camera/camera2/camera-preview), [TextureView rotation codelab](https://developer.android.com/codelabs/android-camera2-preview), [AOSP CameraUtils – samodejno zrcaljenje sprednje kamere](https://android.googlesource.com/platform/frameworks/av/+/refs/heads/main/camera/CameraUtils.cpp).

## Artefakt in namestitev

| Podatek | Preverjeni rezultat |
|---|---|
| Izvor aplikacije | `a7123e92dcea469b703360e0b4b2190ebc0e9fb6` |
| Končni testni popravki | `3ea54b80f517e2d692b27a7aa72d2545d7af9f75`; po gradnji ni dodatnih sprememb aplikacije |
| Podpisana gradnja | [49069977019 – SUCCESS](https://github.com/trsavecdusan-wq/rehab2/actions/runs/49069977019) |
| APK SHA-256 | `fa1ea2bfe02cae0186c3848aba3ebb6946e4544d83dbb4840152772027b49077` |
| Certifikat SHA-256 | `b253edef6ab6de917e70961c65d4d8b3cbc4727cbab109c6e9319e521583c51b` – obstoječi podpis |
| Fizična namestitev | Samo SM-X306B, Android 16, nadgradnja 978 → 980 z ohranitvijo podatkov |
| Druge naprave/OTA | SM-T575 in VOG-L29 ostajata na 932. Skupni OTA ostaja 938. Brez nove javne izdaje ali spremembe `main`. |

## Fizična preverjanja na SM-X306B

- **VERIFIED:** sprednji senzor 1 in zadnji senzor 0 se odpreta; šest zaporednih menjav potrdi pričakovani ID in en aktivni odjemalec kamere. Kasnejši zadnji predogled pokaže dejanski motiv, nato se samodejno vrne na sprednji senzor. Ne trdimo dodatne uporabnikove ocene orientacije zadnjega motiva.
- **VERIFIED:** pet celotnih avtomatiziranih zaporedij zapri/odpri potrdi nič aktivnih kamer po izhodu in sprednjo kamero po ponovnem odprtju. Pri šestem je sočasni zajem zaslona prekinil testni pomočnik; šesti izhod/ponovni vstop je bil dokončan in preverjen ločeno. To ni šest neprekinjenih uspešnih zank. Zaključni izhod ponovno sprosti kamero in vrne glavno mrežo.
- **VERIFIED ločeno, uporabnikova ocena:** obraz je pokončen, brez raztegnitve in pravilno zrcaljen; uporabnik je potrdil vse tri lastnosti. Temni starejši posnetki niso uporabljeni kot dokaz orientacije. Primerjava s sistemsko Samsung kamero je prav tako pokazala temen sprednji motiv; ob vrnitvi REHAB znova pridobi kamero brez podvojenega odjemalca.
- **VERIFIED dejanska fotografija:** uporabnik namerno pritisne SLIKAJ. Fotografija z lokalnim časom 06:32 je najdena in odprta v lokalni galeriji; vizualni pregled potrdi pokončen motiv, pravilno razmerje in jasno sliko. Zasebni zajemi ostajajo izključno v ignorirani lokalni mapi `build/` in na tablici. Fotografija ni izbrisana.
- **VERIFIED ohranitev:** 1051 zunanjih datotek ima enako SHA-256 pred/po nadgradnji, nič dodanega, odstranjenega ali spremenjenega. Glavna mreža ohrani vse ID-je, napise, opise in meje, vključno s 25 položaji. Primerjava je bila zaključena pred uporabnikovo novo zasebno fotografijo. To ni celovita primerjava pacientove zasebne baze.
- **VERIFIED čitljivost:** novi trije kontrolni gumbi so v fizičnem pokončnem prikazu v celoti vidni. Obstoječi izrezi spodnjih modulov, radijskih imen in statusa ostanejo naloga P3.
- **Ohranjeno:** medijska glasnost 0/15 po uporabnikovi zahtevi. Dovoljenje mikrofona ni dodano. Drugih naprav nismo nadgrajevali.

Zasebna dokazila: `build/p2-980-private/`, `build/p0-current-20261212/p2-*`, `build/device-tests/20261213-061722/`. V javni repozitorij niso vključena.

## Avtomatizirana preverjanja

| Raven | Rezultat in meja |
|---|---|
| Lokalna gradnja/JVM | VERIFIED: Kotlin/Java kompilacija in celotni obstoječi JVM nabor uspeta. |
| Čista geometrija | VERIFIED: 1928 kontrol / 320 kombinacij velikosti, senzorja in zaslona; enakomerno merilo brez dodatnega obrata/zrcaljenja, omejena izbira toka. |
| Lastništvo in časovniki | VERIFIED: 2003 kontrol, 100 modelnih ciklov prednosti spremljanje → ogledalo → klic ter 100 ciklov senzorja/časovnikov. Zastarele potrditve, preklic in onemogočeno spremljanje se pravilno obravnavajo. To ni 100 fizičnih ciklov kamere. |
| Centralna lokalizacija | VERIFIED: 53 testov; iste nove tipke v centralnih SL/UK katalogih aplikacije in strežnika. |
| Dejanski Android 16 | VERIFIED: testni UID naloži razrede nameščenega APK; 48 kombinacij Android Matrix in osem shranjenih JPEG orientacij EXIF. Preveri barvne kote, dimenzije, odstranitev metapodatkov, nespremenjen izvirnik, poškodovan vhod, atomsko čiščenje in zavrnitev starega profila. Sintetične slike ne vstopijo v pacientovo galerijo. |
| Podpisana nadgradnja/UI | [49071136197 – SUCCESS](https://github.com/trsavecdusan-wq/rehab2/actions/runs/49071136197): ponovno uporabljen isti podpisani APK po preverbi enakosti aplikacijskih virov; nadgradnja 978 → 980, SL/UK pri pisavi 1,0 in 2,0, 16 menjav senzorja, spoštovano izključeno fotografiranje, povratek in enaki UUID/kontakti/mreža. Posnetki tipk so vizualno pregledani. Emulatorjev umetni motiv ni dokaz fizične orientacije. |
| Klicni transport | [49070620800 – SUCCESS](https://github.com/trsavecdusan-wq/rehab2/actions/runs/49070620800): štiri kombinacije klicatelja in prepisa; dvosmerni sintetični zvok/video, AAC v eno smer, ponovni ICE, sprostitev medijev in štiri jezikovne kombinacije. Neposredna lokalna povezava, ne fizični klic ali preizkus TURN/mobilnih omrežij. |

### Neuspešni in popravljeni testni koraki

- UI 49070000197, prvi poskus: ADB emulatorja se zapre pri pripravi pred namestitvijo. To ni uspešen test aplikacije.
- Isti tek, drugi poskus: test je po odstranitvi EXIF napačno zahteval oznako orientacije 1. Android pri JPEG brez EXIF vrne tudi 0. Preverjanje normaliziranih pik ostane strogo; dovoljena sta 0/1, transformacije 2–8 so zavrnjene.
- Izolirani fizični test je razkril napačno pripravo drugega profila: naključni neobstoječi UUID ni veljaven prehod. Popravek ustvari sintetični profil in ga nato izbere. Vmesni UI 49071031421 je bil preklican; končni 49071136197 uspe.
- Zanka fizičnih zajemov je bila pri šestem ciklu prekinjena zaradi sočasnega testnega instrumentiranja, kot opisano zgoraj. Ne prikrivamo je kot neprekinjen uspeh.

## Spremenjene datoteke

- `app/src/main/java/com/rehab2/camera/MirrorGeometry.java`: skupni izračun predogleda in izbire velikosti toka.
- `app/src/main/java/com/rehab2/camera/MirrorPanel.kt`: uporaba geometrije, preverjene dimenzije površine in kratke čitljive tipke; JPEG rotacija je ločena.
- `app/src/main/assets/localization/sl.json`, `uk.json` ter `backend/localization/sl.json`, `uk.json`: centralni prevodi tipk.
- `app/build.gradle`: testna 980 / 11168.
- `tests/package-cd/MirrorGeometryTest.java`, `mirror_geometry_ui.py`, `tests/release-850/DumpInstrumentation.java`, `tests/video-calls/ui.py`: geometrija, kodeki in UI/nadgraditvena regresija.
- `.github/workflows/android.yml`, `video-call-ui.yml`: vključitev teh testov.
- `DEVELOPMENT_STATUS.md` in to poročilo: izidi, dokazi in omejitve.

## Preostale omejitve in naslednji paket

**NOT_TESTED na 980:** dejanski dohodni klic med ogledalom, prehod fizičnega klica nazaj v ogledalo, prava seja spremljanja s kamero/AI ter sočasna fizična integracija vseh treh porabnikov. Njihova prednost in preklic sta preverjena modelno; klicni transport ločeno avtomatizirano. Ne trdimo, da je bil izveden nov pogovor med fizičnima napravama. Mobilna omrežja, slušna kakovost, celovita zasebna obnova in drugi odprti kriteriji prejšnjih paketov ostajajo odprti.

Med preverjanjem smo enkrat namesto pričakovanega ogledala našli zaslon Glasba in se prek njegovega gumba KOMUNIKATOR vrnili v ogledalo. Vzrok tega prehoda ni dokazan; ne označujemo ga za popravljeno napako P1 ali za reproducirano napako nove geometrije.

**P2 READY_FOR_NEXT_PACKAGE:** fizično preverjena nova geometrija in fotografija ter zgornje avtomatske regresije. Naslednji je **P3 pri HIGH**, brez spremembe drevesa ali položajev ikon. Vključi celotne enovrstične spodnje napise, izreze radia/statusa ter vse kontrole dolgega diagnostičnega dialoga. F + G in P0–P14 kot celota nista zaključena. Podpisovanje, OTA in rollback so ohranjeni.
