# P5 – prejem URI Soča

## Novo prednostno navodilo 14. 12. 2026

Uporabnik kakovosti grafike 0.5 iz PDF ni sprejel za končno uporabo. `URI_SOCA_05` ostane samo referenca in rezervni vir. ChatGPT pripravi zbirki A (risbe) in B (fotorealistične), predvidoma 413 slik vsaka. Codex ne ustvarja ali obdeluje slik. [Skupna pravila grafičnih slogov in preostala integracija](P5_GRAPHIC_STYLES.md) določajo osebno prednost, izbiro za profil/kategorijo/ikono in podatkovni uvoz brez premikov ali spreminjanja govora. Stare pregledne ugotovitve spodaj so zgodovinski dokazi, ne dovoljenje za aktivacijo 0.5 ali novih slik. Čakanje na grafiko ne ustavi S0.

13. 12. 2026. **VERIFIED_LOCAL_STAGING / ALL_413_PAIRS_REVIEWED / NOT_ACTIVATED**. Uporabnikov vrstni red je P3 → P5 HIGH → P6 HIGH. Spodnji zgodovinski odstavki opisujejo postopno pripravo; trenutno stanje ima prednost.

## Trenutni pregled vseh 413 simbolov

Vizualno je primerjanih vseh **413 PNG-jev in 413 priloženih referenc pri izvirni ločljivosti** na 21 lokalnih preglednih listih. Izvirniki niso ponovno izrezani ali spremenjeni. Javno sledljivo poročilo [P5_SOCA_VISUAL_REVIEW.json](P5_SOCA_VISUAL_REVIEW.json) vsebuje samo ID-je, kontrolne vsote in opažanja; slike ostajajo lokalne. Napis SL/UK je pregledan ob motivu; to ni slušni sprejem govornih fraz ali končna odobritev ciljnega ID-ja.

- 207 vrstic čaka na natančno pomensko preslikavo. To niso avtomatično odobrene zamenjave.
- 206 vrstic ima dodatno slikovno oziroma kontekstno pripombo (22 iz začetnega pregleda in 184 iz nadaljnjega). Opažanja niso enakovredna: ohranjen rob reference ni isto kot odstranjena glava živali. Končno odločitev je treba zapisati za posamezni simbol.
- Pri številnih izrezih manjka zgornji del motiva, ki je na referenci viden: npr. UHO, ptica, orel, štorklja, pes in več sadežev. Takšne slike ne smejo nekritično nadomestiti celotnih uporabnih slik.
- Nekateri PNG-ji vsebujejo slovenske napise ali njihove ostanke. To ne postane ukrajinski simbol zgolj s prevodom aplikacijskega napisa. Ločeno so označene namerne blagovne znamke in embalaža.
- Pomensko ostanejo ločeni KRILO (oblačilo/del živali), RIBA/PIŠČANEC/PURAN (hrana/žival), SOLATA (jed/zelenjava), KOSTUM/OBLEKA ter KREMPELJ/NOHT. OHROVT ima še neskladje med narisanimi majhnimi glavicami in ukrajinskim napisom za savojsko zelje; brez tihe potrditve predloga.

Predpogoj navigacije je zdaj razrešen v dokumentiranem obsegu: [58 sistemskih pomenov je vidnih v fizičnih menijih](P1_UNRESTORED_LEGACY_ROUTES.md), 18 dodatnih povezav dejanskega profila je preverjenih skupaj s povrnitvijo. Sintetični regresijski test obeh načinov mreže uspe. To ni aktivacija Soče.

Preostane obstoječi omejeni uvozni adapter, pregled ciljnih pomenskih ID-jev in vsake slikovne pripombe, zaščita osebnih vezav, predogled sprememb, preverjena kopija ter skupni resolver za komunikator/učenje/igre/predloge. **Noben Sočin simbol še ni aktiviran na tablici.**

Pregled 87 vrstic z enakimi napisi potrdi tudi konkretne napačne kandidate, ki jih uvoz ne sme sprejeti: JEZIK (telesni organ) → `my_language` (jezik sporazumevanja); KOKOŠ/PIŠČANEC kot žival → `hungry_chicken` (hrana); RIBA kot hrana → `fish` (žival) in obratno; narisana roka s PRSTI → `leg_toes`. DOBRO/SLABO z motivom okušanja ne potrjujeta samodejno splošnega počutja; TOPLO v pripravi hrane ni samodejno `drink_warm`. To je nadaljnji razlog za pomenski pregled, ne za samodejno združevanje 413 vrstic po napisu.

## Dovoljeni ciljni popravki izrezov

Uporabnik je izrecno dovolil programske popravke napačnih izrezov iz obstoječih referenc ob ohranitvi vseh izvirnikov. Orodje `tools/prepare_soca_corrections.py` zahteva pregledan pravokotnik in obe izvorni kontrolni vsoti; ne uporablja samodejnega odrezovanja motivov. Ločena mapa ne sme prepisati izvirne zbirke. Poškodovan vhod, spremenjen vir, nevarna pot, podvojeni ID ali drugačen obstoječi rezultat se zavrnejo.

Prvih pet kopij (UHO, PTICA, OREL, ŠTORKLJA, PES) je pripravljenih v lokalni `URI_SOCA_CORRECTED_03`. Vizualni pregled potrdi povrnitev delov zgornjega obrisa, ki so vidni v referencah, sorazmeren prikaz in belo podlago. Delov, ki manjkajo tudi v referenci, ne izmišljamo. Ločljivost je omejena z referenco. [Evidenca petih popravkov](P5_SOCA_CROP_DECISIONS.json) ohrani pravokotnike in kontrolne vsote; pomenska preslikava in aktivacija še čakata. Prva razvojna kopija s premajhnim motivom in druga z drobcem spodnjega roba ptice nista sprejeti; ostajata ločena lokalna dokazila.

Osem sintetičnih testov priprave uspe, vključno z nespremenjenostjo izvirnikov, ponovljivostjo, zavrnitvijo prepisovanja, mejami izreza in odstranitvijo metapodatkov. To ni test Androidove aktivacije. Nobena kopija še ni zamenjala pacientove slike.

## Omejeni uvoznik – kandidat 1022 / 11210

Ločeni popravki so razširjeni na 18 slik: prvih pet in 13 sadnih motivov (jabolko, hruška, jagoda, breskev, grozdje, pomaranča, češnja, melona, limona, kivi, avokado, maline, robide). Pregledano je povrnjeno vidno obrisno gradivo brez ostankov naslovov; morebitni že odrezani robovi priložene reference ostanejo izrecna omejitev. Trenutna lokalna zbirka je `URI_SOCA_CORRECTED_04`; prvih pet popravkov je nespremenjenih.

`build_soca_collection.py` uporablja obstoječi vhodni validator in ustvari en ZIP za Android: 413 nespremenjenih izvirnikov, 18 pregledanih ločenih kopij, katalog SL/UK in manifest kontrolnih vsot. Reference, preglednice in tehnična navodila ostanejo na računalniku. Novi uvoznik ponovno uporabi `ContentPackageStage` z izrecnim omejenim profilom (največ 413 izvirnikov + 413 popravkov + dva indeksa); splošna meja 256, 16 MiB/datoteko in 128 MiB skupaj ostane.

`SocaCollectionStore` shrani nespremenljivo različico zbirke pod vsebinsko kontrolno vsoto. Obstoječa identična zbirka se ponovno preveri, poškodovana se zavrne brez prepisa. Nedokončana kopija se ne objavi. Androidov adapter dodatno preveri dekodiranje vsake PNG, meje slike, oba jezika, vse ID-je in izrecno neaktivni status. Novi gumb je znotraj obstoječega zaščitenega urejevalnika; uporablja centralni grafični sistem in prevode. **Uvoz ne pomeni aktivacije ali spremembe pacientovega kataloga.**

VERIFIED_LOCAL: 27 Python testov (12 vhod, 8 popravki, 7 prenosni adapter), 32 preverjanj shrambe ter 17 regresijskih preverjanj starega uvoza/aktivnosti. Novo Androidovo instrumentacijo sestavlja 413 sintetičnih slik; dejansko izvajanje še čaka podpisani kandidat. Zbirka še ni uvožena v pacientovo aplikacijo. Podpisana gradnja, fizični uvoz, ponovni zagon/nadgradnja, pomenske preslikave in aktivacija ostajajo IN_PROGRESS oziroma NOT_TESTED.

Natančnejša razlaga pregleda: 339 od 413 vrstic ima vsaj eno opažanje, med njimi tudi namenoma prikazan del telesa, prepoznaven že odrezan rob izvorne reference ali blagovna znamka. 206 vrstic je razvrščenih kot dodatni slikovni/kontekstni pregled; 207 kot pregledane z nedokončano preslikavo (133 od teh ima opisno opažanje). Nobena od teh skupin ni samodejno odobrena za aktivacijo.

## Evidenca priprave in zgodovinski pregledi

Vseh pet delov `SOCA_del_1.zip` do `SOCA_del_5.zip` je združenih v `ContentPacks/URI_SOCA` v lokalnem checkoutu. Mapa je izključena iz Gita in ni Androidov asset. ZIP-i in vsebina so ohranjeni bajtno; ni novega izrezovanja, spremembe ozadij, prevajanja ali regeneriranja ikon.

| Preverjanje | Rezultat |
|---|---|
| Število datotek | 838 / 28.254.593 bajtov |
| Simboli in SHA-256 manifesta | 413 / vsi se ujemajo |
| Istovetne slikovne datoteke / dekodirane slikovne pike | 0 skupin podvojitev; to ni potrditev pomena |
| Izvorne reference | 413 / vse se dekodirajo |
| Pregledne slike | 7 / ostanejo samo na računalniku |
| Spremljevalni dokumenti | 5 / nespremenjeni |
| Predlagani pomeni / alternativne slike | 377 / 36; niso še potrjene združitve |
| Katalog, manifest, preslikave | enakih 413 enoličnih izvornih ID-jev |
| Ponovna sestava | ALREADY_IDENTICAL; nič prepisanega |
| Varnostni testi lokalne priprave | 12 / uspešni |
| Vizualni pregled vseh posameznih simbolov | VERIFIED: 413 parov, pripombe zgoraj; ni končna odobritev |
| Preverjanje SL/UK prevodov, govornih fraz in pravih ciljnih ID-jev | NOT_COMPLETED |
| Namestitev/aktivacija na tablici | NOT_PERFORMED |

Dokazila s SHA-256 vseh delov in vseh izhodnih datotek: lokalno `build/p5-soca/intake.json` in `intake-repeat.json`. Zbirka sama ne vsebuje dodanih tehničnih datotek.

Dodatni bralni pregled `build/p5-soca/image-identity-check.json` primerja SHA-256 datotek in dekodirane RGBA pike skupaj z dimenzijami. Nobeni dve od 413 slik nista povsem isti. To ne nadomešča pregleda ustreznosti posameznega motiva ali razrešitve 36 predlaganih alternativ.

Lokalni primerjalni pregled `build/p5-soca/pregled.html` vsebuje vseh 413 vrstic: referenca, predlagani simbol, napis/govor SL in UK ter predlagana pomenska pot. To je pregledovalnik dokazil, ne potrjen katalog. Začetno je pregledana preglednica `Review/01.jpg` in posamezna PNG-ja `soca_r1_p01_r1_c1` ter `soca_r1_p01_r4_c1` (slednji tudi z referenco). Pri prvem ostanejo delci starega napisa in robovi; pri drugem je v PNG še slovenska beseda »SOK«. To bi ostalo vidno tudi v ukrajinskem prikazu. Primeri so zabeleženi v lokalnem `review-notes.json`; izvirniki niso popravljani ali ponovno izrezovani. Celoten pregled vseh 413 parov še ni izveden.

Dodatni pregled: vizualno pregledanih vseh sedem pripravljenih preglednic (413 sličic). To ni pregled vseh 413 izvirnih parov pri polni ločljivosti. Pri več sličicah ostanejo deli naslovov (npr. JAJCE, KROMPIR, JUHA); označeni so za posamezni pregled. Ločeno sta pregledana izvirna para KOSTUM (`soca_r1_p03_r4_c1`: napis KOSTUM, priloženi govor OBLEKA) in OHROVT (`soca_r2_p05_r6_c2`: več majhnih glavic, ukrajinski prevod savojskega zelja). Pri slednjem je predlog razlikovanja brstičnega ohrovta zabeležen kot predlog, ne potrjena zamenjava. `build/p5-soca/review-decisions.json` ima za vseh 413 simbolov izrecno stanje PENDING_INDIVIDUAL_ACCEPTANCE in PREVIEW_ONLY, brez potrjenih ciljnih ID-jev. Niti katalog niti slike se ne spreminjajo.

Bralna razvrstitev že shranjenega pregleda 972 za vseh 58 odprtih sistemskih ID-jev: 19 nima vstopnega starša, 39 je pod nedosegljivimi predniki; nobeden v tej kopiji nima potrjene alternativne povezave z istim `meaningId`. To ni svež pregled dosegljivosti v fizični 992 in ne razreši poti. Enaki napisi niso dokaz enakega pomena: npr. VEČ v kontekstu pijače ni splošna kategorija VEČ. Ni dokaza namernega izbrisa teh zapisov. Lokalne podrobnosti so v `build/p5-soca/legacy-route-review.json`; nič ni prevezano.

Nov zgodovinski dokaz je v sedmih lokalnih kopijah iz 11. 6. 2026: 57 od 58 ID-jev je že prisotnih, `vest` v najstarejši kopiji ni. Devet kategorij ima v prvih kopijah korensko zastavico in položaj na `page_1`; poznejše poročilo popravila domače mreže dokumentira odstranitev/preureditev starih položajev. To potrjuje staro strukturo, ne dovoljuje povrnitve stare glavne mreže ali ugibanja novih poti. Podrobnosti: [zgodovinske poti](P1_UNRESTORED_LEGACY_ROUTES.md), lokalna evidenca `build/p5-soca/legacy-backup-root-evidence.json`. Vseh 58 poti ostaja NOT_RESTORED do preverjene umestitve.

## Ponovljiva priprava

Bralni predogled ujemajočih napisov (`build/p5-soca/label-candidate-preview.json`) uporablja lokalno kopijo pred 966 in samo sistemske ID-je, potrjene v `AacStarterContentV1`. Od 413 vrstic ima 87 vsaj en enak napis SL ali UK, pri 16 je kandidatov več. Vse vrstice ostanejo PREVIEW_ONLY, ciljni ID je prazen. To ni pomenska preslikava, svež fizični katalog ali dokaz, da preostalih 326 pomenov še ni; drugačen napis lahko označuje isti pomen. Poljubni osebni zapisi niso predlagani za zamenjavo. Izvorna kopija je sledljiva s SHA-256, nič ni zapisano nazaj v katalog.

13. 12. ob 11:17 je s SM-X306B bralno pridobljen tudi dejanski katalog nameščene 994. Obstoječi analizator z aktualnimi sestavljenimi razredi izračuna 492 shranjenih / 537 predstavitvenih zapisov, 470 strukturno dosegljivih oziroma 479 ob znanih bližnjicah POMOČ. Nerazrešen je isti nabor 58 shranjenih ID-jev: nič novih izgub in nič potrjenih novih poti. To še ni fizičen prehod skozi vsako pot; zasebni izbor strani in dinamične veje ostanejo omejitev modela. Zasebna dokazila: `current-994-structural-audit.json`, `current-994-summary.json`; katalog ima SHA-256 `b28540eafd500fd15fcaca1a2a8aec42e4e0e7f1a80805ed28af8ccc82223bc1`. Ponovitev predogleda napisov na svežem katalogu (`label-candidate-preview-994.json`) prav tako vrne 87 kandidatov / 16 dvoumnih vrstic. Na tablico ni nič zapisano.

Pregled predlaganih skupin (`build/p5-soca/concept-group-review.json`): 377 ključev, od tega šest skupin z več slikami (skupaj 36 dodatnih slik). Znotraj teh šestih se napisi, govor SL/UK in predlagana pot ujemajo, vendar to še ni vizualna/pomenska odobritev. Pet napisov nastopa v različnih poteh: KRILO (oblačilo/del živali), PIŠČANEC, PURAN, RIBA (hrana/žival) in SOLATA (jed/zelenjava). Njihovih pomenov ne združujemo po enakem napisu; predlagani ključi ostajajo ločeni. Izvirni paket je nespremenjen.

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


### Konkretna skupna slikovna napaka, pregled 1002

V učenju pri UK/2,0 je kozarec vode odrezan pri dnu. Neposredni vizualni pregled `app/src/main/assets/NovaRehab/icons/system/drink_water.png` potrdi isti rez že v izvirnem viru (tudi ostanek črte zgoraj levo). `LearningActivity.image` uporablja FIT_CENTER; to ni dokaz napačnega obrezovanja postavitve. `LearningCatalog.objects` še neposredno izbira ta stari sistemski vir. P5 mora za potrjeni pomen water uporabljati isto pregledano sliko kot komunikator, s prednostjo osebne fotografije, nato Soče, nato preverjenega sistemskega vira. Izvirnika v P3 ne spreminjamo. To je odprta vsebinska napaka in ne uspešno potrjena slika.
