# URI Soča 0.6 – preverjen prevzem in začetni vizualni pregled

## Zadnji sprejem predogleda – 14. 12. 2026

SM-X306B: 122 izoliranih UI preverjanj PASS (17 strani v UK/B/temno in SL/A/svetlo, ohranitev stanja ob ponovni izdelavi aktivnosti, 18 dejansko razposlanih dotikov). Pregledani zajemi so lokalno v `build/soca06-review/ui-evidence/`. Testi z zastarelimi koordinatami/dostopnostnimi vozlišči niso bili uspešni in niso dokaz uporabniških dotikov; uporabnik potrjuje, da tablice ni uporabljal. Pacientove jezikovne nastavitve niso spremenjene.

Kandidat 1066: po 75 nativnih sintetičnih preverjanj na SM-X306B in VOG-L29 potrdi dejanski adapter slikovnih slogov, osebno prednost tudi pri manjkajoči datoteki, izključitev/povrnitev, CAS in ločitev pacientov. Aktiviranih dejanskih vezav je še vedno **0**. Skupni pregled ima **321 zadržanih posameznih slik**; spodnji manjši števci so zgodovina posameznih sklopov. Dejanski navigacijski katalog PDF/CSV in aktivacija pregledanih vezav ostajata odprta.

Prejeto 14. 12. 2026. Vsi izvirni ZIP in PNG ostanejo nespremenjeni. Paket je samo lokalno pripravljen v git-izključeni `ContentPacks/URI_SOCA_06`; ni v APK, javni izdaji ali na pacientovi napravi. Pravice javne distribucije niso potrjene.

## Dejansko preverjene količine

| Vsebina | Preverjeno |
| --- | ---: |
| ZIP deli + skupni predogled | 33 + 1 |
| Izvorni pomenski zapisi/reference | 413 |
| Različni slikovni pari | 378 |
| Novi PNG (A + B) | 756 |
| Zapisi, ki delijo par | 35 |
| PNG iz delov, primerjani s skupnim predogledom | 1134 |

Vseh 756 novih PNG ima dejansko prosojnost. Imena, SHA-256, izvorne reference, celovitost manifestov/CSV in oba jezikovna polja so preverjeni. Prisotnost SL/UK ni dokaz pravilnega prevoda. 20 sintetičnih testov uvoza uspe. Zapisovalnik objavi nov imenik atomarno; ponovitev sprejme samo identično vsebino, spremenjene obstoječe datoteke ohrani in zavrne zamenjavo.

## Neskladje pomenskih dvojnikov

36 zapisov ima oznako `duplicate_of`, čeprav le 35 deli par. `soca_r1_p06_r6_c1` (SMETANA / ВЕРШКИ) kaže na `soca_r1_p02_r5_c2`, hkrati pa ima svoj slikovni par. Oba zapisa sta ohranjena za pomenski pregled. Nobeno samodejno združevanje ni izvedeno.

## Vizualni pregled in zadržane slike

Hevristika alfa > 32 na zunanjem robu je označila 54 slik pri 31 simbolih. Priloženo število 55 uporablja nepojasnjeno merilo; števil ni mogoče enačiti. Pregledane so štiri kontaktne strani teh 31 simbolov z izvirno referenco in obema slogoma na beli podlagi. Napake niso samo beli robovi: več slik vsebuje dele sosednjih motivov (noge, rep, zelenjava), nekatere so odrezane. Nobena slika še ni potrjena za aktivacijo.

Zadržanih po tem pregledu: 48 slik. Ostale ostajajo REVIEW_REQUIRED; to ni potrditev zdravstvenih pomenov ali celotne zbirke. Veljaven obstoječi simbol ostane nadomestilo. PNG niso bili popravljani/izdelani. Lokalni strojno berljivi zapis `build/soca06-review/visual-review.json` vsako ugotovitev veže na SHA-256, zato se odločitev ne prenese tiho na pozneje zamenjano sliko.

| Datoteka | Ugotovitev |
| --- | --- |
| `ILLUSTRATED/soca_r2_p02_r3_c1.png` | Dodatna črta oziroma odrezan fragment ob robu slike; potreben čist izrez. |
| `ILLUSTRATED/soca_r2_p02_r3_c4.png` | Dodatna črta oziroma odrezan fragment ob robu slike; potreben čist izrez. |
| `ILLUSTRATED/soca_r2_p04_r4_c2.png` | Spodnji del živali oziroma noge so odrezani ali brez varnega roba; zadržano za popravek/pregled. |
| `ILLUSTRATED/soca_r2_p04_r4_c3.png` | Spodnji del živali oziroma noge so odrezani ali brez varnega roba; zadržano za popravek/pregled. |
| `ILLUSTRATED/soca_r2_p04_r4_c4.png` | Spodnji del živali oziroma noge so odrezani ali brez varnega roba; zadržano za popravek/pregled. |
| `ILLUSTRATED/soca_r2_p04_r4_c5.png` | Spodnji del živali oziroma noge so odrezani ali brez varnega roba; zadržano za popravek/pregled. |
| `ILLUSTRATED/soca_r2_p04_r5_c1.png` | Na vrhu je viden del nog ali drugega sosednjega motiva. |
| `ILLUSTRATED/soca_r2_p04_r5_c2.png` | Na vrhu je viden del nog ali drugega sosednjega motiva. |
| `ILLUSTRATED/soca_r2_p04_r5_c3.png` | Na vrhu je viden del nog ali drugega sosednjega motiva. |
| `ILLUSTRATED/soca_r2_p04_r5_c4.png` | Na vrhu je viden del nog ali drugega sosednjega motiva. |
| `ILLUSTRATED/soca_r2_p04_r5_c5.png` | Na vrhu je viden ostanek sosednje slike. |
| `ILLUSTRATED/soca_r2_p04_r6_c1.png` | Na vrhu je viden ostanek sosednje slike. |
| `ILLUSTRATED/soca_r2_p04_r6_c2.png` | Na vrhu je viden ostanek sosednje slike. |
| `ILLUSTRATED/soca_r2_p04_r6_c3.png` | Na vrhu je viden ostanek sosednje slike. |
| `ILLUSTRATED/soca_r2_p04_r7_c2.png` | Pomemben del motiva sega do oziroma čez spodnji rob; potreben pregled celotnega izreza. |
| `ILLUSTRATED/soca_r2_p04_r7_c3.png` | Pomemben del motiva sega do oziroma čez spodnji rob; potreben pregled celotnega izreza. |
| `ILLUSTRATED/soca_r2_p04_r7_c4.png` | Pomemben del motiva sega do oziroma čez spodnji rob; potreben pregled celotnega izreza. |
| `ILLUSTRATED/soca_r2_p04_r7_c5.png` | Na vrhu je viden tuji črn fragment. |
| `ILLUSTRATED/soca_r2_p05_r1_c1.png` | Ostanek sosednje slike na vrhu oziroma stranskem robu; nekateri glavni motivi so tudi odrezani. |
| `ILLUSTRATED/soca_r2_p05_r1_c2.png` | Ostanek sosednje slike na vrhu oziroma stranskem robu; nekateri glavni motivi so tudi odrezani. |
| `ILLUSTRATED/soca_r2_p05_r1_c3.png` | Ostanek sosednje slike na vrhu oziroma stranskem robu; nekateri glavni motivi so tudi odrezani. |
| `ILLUSTRATED/soca_r2_p05_r1_c4.png` | Ostanek sosednje slike na vrhu oziroma stranskem robu; nekateri glavni motivi so tudi odrezani. |
| `ILLUSTRATED/soca_r2_p05_r1_c5.png` | Ostanek sosednje slike na vrhu oziroma stranskem robu; nekateri glavni motivi so tudi odrezani. |
| `ILLUSTRATED/soca_r2_p05_r2_c1.png` | Ostanek sosednje slike na vrhu oziroma stranskem robu; nekateri glavni motivi so tudi odrezani. |
| `ILLUSTRATED/soca_r2_p05_r2_c2.png` | Ostanek sosednje slike na vrhu oziroma stranskem robu; nekateri glavni motivi so tudi odrezani. |
| `REALISTIC/soca_r2_p02_r1_c5.png` | Ostanek sosednjega motiva pod glavno sliko. |
| `REALISTIC/soca_r2_p02_r3_c1.png` | Dodatna črta oziroma odrezan fragment ob robu slike; potreben čist izrez. |
| `REALISTIC/soca_r2_p02_r3_c4.png` | Dodatna črta oziroma odrezan fragment ob robu slike; potreben čist izrez. |
| `REALISTIC/soca_r2_p04_r4_c2.png` | Spodnji del živali oziroma noge so odrezani ali brez varnega roba; zadržano za popravek/pregled. |
| `REALISTIC/soca_r2_p04_r4_c3.png` | Spodnji del živali oziroma noge so odrezani ali brez varnega roba; zadržano za popravek/pregled. |
| `REALISTIC/soca_r2_p04_r4_c4.png` | Spodnji del živali oziroma noge so odrezani ali brez varnega roba; zadržano za popravek/pregled. |
| `REALISTIC/soca_r2_p04_r4_c5.png` | Spodnji del živali oziroma noge so odrezani ali brez varnega roba; zadržano za popravek/pregled. |
| `REALISTIC/soca_r2_p04_r5_c1.png` | Na vrhu je viden del nog ali drugega sosednjega motiva. |
| `REALISTIC/soca_r2_p04_r5_c2.png` | Na vrhu je viden del nog ali drugega sosednjega motiva. |
| `REALISTIC/soca_r2_p04_r5_c3.png` | Na vrhu je viden del nog ali drugega sosednjega motiva. |
| `REALISTIC/soca_r2_p04_r5_c4.png` | Na vrhu je viden del nog ali drugega sosednjega motiva. |
| `REALISTIC/soca_r2_p04_r7_c1.png` | Na vrhu oziroma ob strani je viden tuji fragment sosednje slike. |
| `REALISTIC/soca_r2_p04_r7_c2.png` | Na vrhu oziroma ob strani je viden tuji fragment sosednje slike. |
| `REALISTIC/soca_r2_p04_r7_c3.png` | Na vrhu oziroma ob strani je viden tuji fragment sosednje slike. |
| `REALISTIC/soca_r2_p04_r7_c4.png` | Na vrhu oziroma ob strani je viden tuji fragment sosednje slike. |
| `REALISTIC/soca_r2_p04_r7_c5.png` | Na vrhu oziroma ob strani je viden tuji fragment sosednje slike. |
| `REALISTIC/soca_r2_p05_r1_c1.png` | Ostanek sosednje slike na vrhu oziroma stranskem robu; nekateri glavni motivi so tudi odrezani. |
| `REALISTIC/soca_r2_p05_r1_c2.png` | Ostanek sosednje slike na vrhu oziroma stranskem robu; nekateri glavni motivi so tudi odrezani. |
| `REALISTIC/soca_r2_p05_r1_c3.png` | Ostanek sosednje slike na vrhu oziroma stranskem robu; nekateri glavni motivi so tudi odrezani. |
| `REALISTIC/soca_r2_p05_r1_c4.png` | Ostanek sosednje slike na vrhu oziroma stranskem robu; nekateri glavni motivi so tudi odrezani. |
| `REALISTIC/soca_r2_p05_r1_c5.png` | Ostanek sosednje slike na vrhu oziroma stranskem robu; nekateri glavni motivi so tudi odrezani. |
| `REALISTIC/soca_r2_p05_r2_c1.png` | Ostanek sosednje slike na vrhu oziroma stranskem robu; nekateri glavni motivi so tudi odrezani. |
| `REALISTIC/soca_r2_p05_r2_c2.png` | Ostanek sosednje slike na vrhu oziroma stranskem robu; nekateri glavni motivi so tudi odrezani. |

## Nadaljevanje in meje

Potrebni so še celovit vizualni/pomenski/prevodni pregled, preslikava v dejanski katalog brez sprememb 25 položajev, preverjena kopija, razširitev obstoječega uvoznika in skupnega resolverja ter izolirani sprejem na SM-X306B. Predvidena privzeta risana zbirka velja šele ob nadzorovani aktivaciji pregledanih vezav; sam uvoz ne spremeni profila. Osebne fotografije imajo prednost. Izvoz PDF/CSV dejanskega komunikacijskega drevesa in namestitve še nista izvedena. S0 ostaja prednostni pogoj za delo na živih profilih.

## Nativni prenos – kandidat 1060

Obstoječi uvoznik je razširjen s shemo 2 (ne ločen sistem). Nespremenjene izvorne PNG / skupni pari se v ZIP vključijo samo enkrat; 1171 datotek, identiteta `921fe84711e5eb270e004324ef9b2ff0cc52c76211f0a37cccaf4918f982a90b`. Trajna lokacija je aplikacijski `NovaRehab/ContentPacks/URI_SOCA_06/<hash>/`; nova različica nikoli ne prepiše stare. Vsebina je zajeta z obstoječim celovitim inventarjem zunanjega pomnilnika. Uvoz ostaja PREVIEW_ONLY brez pomenske aktivacije, pacientovih sprememb ali zamenjave fotografij. 38 Python, 43 JVM zbirke in 17 splošnih vsebinskih preverjanj PASS; nativni testi obeh shem še čakajo kandidat.

## Fizični izolirani sprejem 1060 in nadaljnji pregled

SM-X306B: dejanski paket (413 pomenov/378 A/378 B/413 referenc) je lokalno hash preverjen, dekodiran in uvožen v lastni UID pregledovalnika. Ni aktiviran v REHAB. Ločeni pregledovalnik nima INTERNET dovoljenja ali govora; slike so prikazane z diska. Po posodobitvi testnega pregledovalnika ostanejo na mestu. Obe fizični napravi SM-X306B in VOG-L29 opravita 52 sintetičnih nativnih preverjanj uvoznika; na telefon dejanska zbirka še ni prenesena.

Delni slikovni pregled 01–12 zajema 144 različnih parov ter predhodno pregledane robne vzorce. Lokalna evidenca `build/soca06-review/visual-review.json` ima 149 zadržanih slik s SHA in razlogom; zgornji seznam 48 je samo prvi sklop. Potrjenih za aktivacijo je 0. Pregled preostalih slik in polne ločljivosti še sledi.

`build/soca06-review/mapping-candidates-smx1028.json`: vseh 413 pomenov obravnavanih, 87 s kandidati obstoječih ID-jev, 17 med njimi večpomenskih, 326 brez kandidata, 0 potrjenih/aktiviranih. Podlaga je shranjeni katalog s 492 zapisi; ni enaka dejanskemu prikazanemu drevesu V4. PDF/CSV dejanske navigacije ostajata odprta.

## Celoten pregled kontaktnih strani – 14. 12. 2026

Pregled vseh 32 strani / 378 različnih parov na svetli in temni podlagi je končan. Skupaj 321 posameznih A/B datotek je zadržanih; podrobnosti in SHA-256 so lokalno v `build/soca06-review/visual-review.json`. Poleg odrezanih motivov in tujih fragmentov so vidni ostanki šahovničastega ozadja, pri realistični MELONI potrjeni tudi pri polni ločljivosti. Nobene izvirne slike nismo spreminjali. Ostale slike še potrebujejo pregled pri polni ločljivosti, potrjeno pomensko vezavo in prevod; niso samodejno odobrene.

Izolirani pregledovalnik SM-X306B fizično preklaplja A/B/reference, svetlo/temno in SL/UK. Nima dovoljenja INTERNET ali sprožanja govora. To še ni praktični sprejem v komunikatorju ali dovoljenje za aktivacijo na pacientovem profilu.
