# P5 – prejem URI Soča

13. 12. 2026. **VERIFIED_LOCAL_STAGING / NOT_ACTIVATED**. P3 ostaja IN_PROGRESS; uporabnikov vrstni red je P3 → P5 HIGH → P6 HIGH.

Vseh pet delov `SOCA_del_1.zip` do `SOCA_del_5.zip` je združenih v `ContentPacks/URI_SOCA` v lokalnem checkoutu. Mapa je izključena iz Gita in ni Androidov asset. ZIP-i in vsebina so ohranjeni bajtno; ni novega izrezovanja, spremembe ozadij, prevajanja ali regeneriranja ikon.

| Preverjanje | Rezultat |
|---|---|
| Število datotek | 838 / 28.254.593 bajtov |
| Simboli in SHA-256 manifesta | 413 / vsi se ujemajo |
| Izvorne reference | 413 / vse se dekodirajo |
| Pregledne slike | 7 / ostanejo samo na računalniku |
| Spremljevalni dokumenti | 5 / nespremenjeni |
| Predlagani pomeni / alternativne slike | 377 / 36; niso še potrjene združitve |
| Katalog, manifest, preslikave | enakih 413 enoličnih izvornih ID-jev |
| Ponovna sestava | ALREADY_IDENTICAL; nič prepisanega |
| Varnostni testi lokalne priprave | 12 / uspešni |
| Vizualni pregled vseh posameznih simbolov | NOT_COMPLETED |
| Preverjanje SL/UK prevodov, govornih fraz in pravih ciljnih ID-jev | NOT_COMPLETED |
| Namestitev/aktivacija na tablici | NOT_PERFORMED |

Dokazila s SHA-256 vseh delov in vseh izhodnih datotek: lokalno `build/p5-soca/intake.json` in `intake-repeat.json`. Zbirka sama ne vsebuje dodanih tehničnih datotek.

## Ponovljiva priprava

`tools/stage_soca.py --parts <pet ZIP-poti> --destination ContentPacks/URI_SOCA --receipt build/p5-soca/intake.json`

Orodje najprej preveri vsebino, nato ustvari novo mapo z atomskim preimenovanjem. Obstoječo identično mapo ohrani; drugačno zavrne brez prepisovanja. Zavrne nevarne poti, povezave, podvojene/case-insensitive poti, neskladne metapodatke, napačne kontrolne vsote ter prekoračitve velikosti. Testi `tests/content/test_stage_soca.py` uporabljajo samo sintetične slike. To je lokalno orodje za pripravo, ne nov Androidov uvoznik ali aktivacijski mehanizem.

## Ugotovljena nezdružljivost neposrednega uvoza

Obstoječi `ContentPackageStage.java` sprejme največ 256 zapisov in zemljevid relativna pot → SHA-256; ne sprejme spremljevalnih CSV/Markdown dokumentov. `AacContentPackValidator` preverja obstoječe shrambe AAC, ne semantične aktivacije manifesta 0.3. Zato uspešna lokalna sestava **ni** uspešen native import. P5 mora prilagoditi obstoječi postopek z omejenim adapterjem, preslikavami in predogledom; mej ne smemo samo odstraniti.

## Obvezno pred aktivacijo

- Razrešitev vseh [58 zgodovinskih poti](P1_UNRESTORED_LEGACY_ROUTES.md), brez dodajanja na osnovnih 25 mest ali ugibanja nekdanjih osebnih povezav.
- Primerjava vsakega simbola z njegovo referenco in pregled vseh prevodov/govornih fraz. Predlogi ciljnih poti niso dejanski ID-ji. Posebej razločiti homonime in alternativne slike.
- Predogled vseh obstoječih ID-jev, novih pomenov, predlaganih zamenjav, zaščitenih osebnih slik in konfliktov. Pacientova fotografija/zaščitena izbira ima prednost; Soča nato pred sistemsko sliko. Ohraniti prejšnje uporabne slike.
- Enoten resolver za komunikator, učenje, rehabilitacijo in slikovne predloge. Govor samo ob namerni izbiri. Brez premika 25 osnovnih ikon.
- Lokalna trajna zbirka na tablici izven APK-ja in cache, s kontrolnimi vsotami, atomsko aktivacijo/povrnitvijo in vključitvijo v kopije. Preveriti nadgradnjo ter zagon brez interneta; ne trditi, da je shranjevanje že fizično preizkušeno.
- Namestitev samo na dogovorjeni drugi SM-X306B, brez sprememb prve tablice/telefona ali skupnega OTA. Javna distribucija slike/paketa ni potrjena.

Priloženi CODEX_IMPORT_SL.md je tehnični vir za pregled; oznake PREVIEW_ONLY se niso spremenile v potrjene odločitve. Uporabnikova najnovejša dopolnitev določa vključitev uporabnih simbolov in vrstni red razvoja, vsi prejšnji sprejemni kriteriji pa ostajajo.
