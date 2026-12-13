# P1 – obnova 58 zgodovinskih poti in ohranitev osebnih podatkov


## Trenutni rezultat: fizična 1016, 13. 12. 2026

**VERIFIED, omejen obseg:** vseh 58 sistemskih napisov je vidnih v zajetih dejanskih menijih SM-X306B (Android 16). Evidenca po ID in meniju je v `P1_LEGACY_PHYSICAL_REVIEW.json`; zasebni XML/PNG ostanejo lokalno. Pregled obsega NEGA/OBLAČILO, ZDRAVJE/NUJNO, TEŽAVA/NE MOREM, VEČ/KAJ?/KJE?, RABIM, ŽELIM, POČUTJE/MRAZ-VROČE, TOALETA in dodatne korenske strani. Ne trdimo, da je bil vsak list izgovorjen ali da je uporabnik potrdil pomensko ustreznost vseh slik. Vidni napis ni meritev odzivnosti.

Dejanski profil potrebuje **18 dodatnih povezav**. Izolirani sintetični graf potrebuje 11; prvotni model 19 ni bil pravilen opis celotnega runtime kataloga. Nekatere poti že obstajajo v MainActivity in dodatnih straneh. `AacRuntimeCatalog` zdaj omogoča isti sestavljeni katalog mreži, predogledu obnove in bralnemu auditu. Izvirni katalog ni prepisan.

Preko zaščitenega urejevalnika je preverjeno **aktiviraj → ponovni zagon → povrni → ponovni zagon → ponovno aktiviraj**. Po povrnitvi v RABIM ni dodanih NEGA/ZDRAVJE/TEŽAVA/VEČ, pred ponovnim vklopom ni več gumba za povrnitev. Aplikacija pred vsako aktivacijo izdela in preveri zasebno kopijo. Po celotnem krogu ima vseh 1051 pregledanih zunanjih datotek enake SHA-256 kot pred nadgradnjo; nobena ni dodana ali odstranjena. Celovita zasebna baza ni bila izvožena ali neodvisno primerjana.

Izolirani Androidov regresijski test na fizični tablici potrdi vseh 58 poti pri **V4=false in V4=true**, dejanski Main fallback in audit, bajtno kopijo, ohranitev osebnega izvirnika, zavrnitev spremenjenega kataloga/pokvarjene kopije/spremenjenega načina mreže, izolacijo profilov in povrnitev. Prvi dodatni test mreže je imel neveljaven sintetični zapis brez `_version=1`; po popravku in preverjanju efektivnega načina oba testa uspeta. To ni bila napaka pacientove datoteke.

**VERIFIED, grafika 1020:** fizični pregled TOALETA pri povečavi 2,0 potrdi celoten POKLIČI MEDICINSKO SESTRO ter neprelomljeni ПО-МАЛЕНЬКОМУ. 1018 doda prostor tretji vrstici, 1020 pa izmeri tudi celo najdaljšo besedo pred določitvijo spodnje meje skupne velikosti pisave. Isti regresijski test na 1018 zazna napako, na 1020 uspe. Vseh 1051 zunanjih datotek in 25 položajev DOM ostane enakih po nadgradnji. Obnova ne spreminja govorjenih stavkov ali fotografij. Soča še ni aktivirana; prva tablica, telefon in OTA niso spremenjeni.

CI obeh načinov mreže `49162388131` je SUCCESS na natančnem podpisanem kandidatu 1018. Preveri 58 poti, kopijo, zavrnitev zastarele odobritve in povrnitev. Fizično so posamezni pomeni preverjeni z vidnostjo v menijih, ne z izgovorom vsakega lista.

Spodaj je ohranjena zgodovina ugotovitev; stare oznake »brez aktivacije« opisujejo takratno stanje.

Zgodovinsko izhodišče pred obnovitvijo (13. 12. 2026): **NOT_RESTORED / PRESERVED**. To ni seznam 58 izbrisanih slik. Vsi spodnji sistemski zapisi obstajajo v nespremenjenem shranjenem katalogu in razpoložljivi kopiji pred 938. Nobeden nima shranjenega korenskega položaja ali razmestitve na strani. Model združenega kataloga z znanimi bližnjicami ne najde vstopne poti do njih. Model ne vključuje vsake dinamične uporabniške veje in zato sam ne dokazuje nedostopnosti v UI.

Samodejno priklapljanje teh kategorij bi ugibalo namero uporabnika in spreminjalo dogovorjeno drevo. P1 jih ne briše in ne dodaja na osnovnih 25 mest. Za ponovno umestitev je potreben dokaz prejšnje veljavne poti ali izrecno določena umestitev. Uvoz URI Soča ne sme prikriti te odprte vsebinske odločitve.

| Obstoječi sistemski ID | Znani starši v modelu |
|---|---|
| `call_doctor` | `emergency` |
| `call_nurse` | `emergency` |
| `cannot` | `problem` |
| `cannot_breathe` | `emergency` |
| `cannot_drink` | `cannot` |
| `cannot_eat` | `cannot` |
| `cannot_move` | `cannot` |
| `cannot_speak` | `cannot` |
| `cannot_stand` | `cannot` |
| `cannot_understand` | `cannot` |
| `care` | Ni vstopnega starša |
| `chest_pain` | `emergency` |
| `clothing` | `care`, `uncomfortable` |
| `cold_hot` | Ni vstopnega starša |
| `dont_want` | `problem`, `other` |
| `emergency` | `health` |
| `feel_bad` | `emergency` |
| `gloves` | `clothing` |
| `hat` | `clothing` |
| `health` | Ni vstopnega starša |
| `jacket` | `clothing` |
| `message` | Ni vstopnega starša |
| `more` | Ni vstopnega starša |
| `movement_pain` | `care` |
| `other` | Ni vstopnega starša |
| `pajamas` | `clothing` |
| `pants` | `clothing` |
| `problem` | Ni vstopnega starša |
| `scarf` | `clothing` |
| `shirt` | `clothing` |
| `shoes` | `clothing` |
| `socks` | `clothing` |
| `uncomfortable` | `problem`, `care` |
| `underwear` | `clothing` |
| `urgent_help` | `emergency` |
| `vest` | `clothing` |
| `wc_blood` | Ni vstopnega starša |
| `wc_burning` | Ni vstopnega starša |
| `wc_call_nurse` | Ni vstopnega starša |
| `wc_help` | Ni vstopnega starša |
| `wc_itching` | Ni vstopnega starša |
| `wc_now` | Ni vstopnega starša |
| `wc_pain` | Ni vstopnega starša |
| `wc_please` | Ni vstopnega starša |
| `wc_soon` | Ni vstopnega starša |
| `wc_very_urgent` | Ni vstopnega starša |
| `what_did_i_say` | `what_root` |
| `what_do` | `what_root` |
| `what_is_happening` | `what_root` |
| `what_is_this` | `what_root` |
| `what_next` | `what_root` |
| `what_root` | Ni vstopnega starša |
| `where_are_we` | `where_root` |
| `where_dusan` | `where_root` |
| `where_phone` | `where_root` |
| `where_root` | Ni vstopnega starša |
| `where_wheelchair` | `where_root` |
| `where_zana` | `where_root` |

## Razlikovanje od manjkajočih datotek

### Dodatni zgodovinski dokaz pred P5

Bralno pregledanih sedem kopij `aac_core_v2_home_repair` iz 11. 6. 2026, ki so že bile shranjene lokalno pred razvojem P1. Vse imajo 344 zapisov, 57 od današnjih 58 obravnavanih ID-jev; `vest` v tem starejšem naboru ni. V kopijah do 19:44 imajo `problem` (3), `what_root` (11), `where_root` (12), `other` (15), `care` (18), `health` (19), `cannot` (23), `cold_hot` (24) in `uncomfortable` (25) korensko zastavico ter položaj `page_1`. Poročilo 1.2.646 vsebuje predhodne kolizije položajev in drugačno ciljno glavno mrežo; poznejša kopija 21:31 ima položaje od obravnavanih ID-jev samo še za `care`, `health`, `dont_want`.

To je dokaz nekdanjih umestitev, ne dokaz, da je vsaka pot takrat pravilno delovala v UI, in ne dovoljenje za povrnitev starih 25 mest. Ne pripisujemo vseh poznejših sprememb enemu popravilu: natančen prehod do današnjih praznih korenskih polj še ni dokazan. Stare kopije niso bile obnovljene; sedanji osebni podatki so nespremenjeni. Pred aktivacijo Soče je potrebna preverjena umestitev med podikone oziroma razrešitev konflikta, ne vrnitev cele stare datoteke. Lokalni dokaz: `build/p5-soca/legacy-backup-root-evidence.json`.

Bralni pregled vira dodatno identificira `repairDefaultPageV3Placements`: za nezaščitene zapise iz `legacyNonRootIds` nastavi `isRootItem=false` in odstrani postavitev obravnavane strani. `git blame` pripiše razširitev seznama z `what_root`, `where_root`, `problem`, `cold_hot` commitu `33f2ef0f6`, razširitev z `uncomfortable`, `care`, `health` pa `87ab8f1e1` (25. 6. 2026). Funkcija se danes preskoči ob oznaki popravila Core V2 oziroma prepoznanem razporedu Core V2. Prisotnost kode ni dokaz, da se je izvedla na tem pacientovem profilu; manjka zgodovinski dokaz pogojev in konkretnega zapisa pred/po. Zato je to kandidat za vzrok, ne potrjena atribucija vseh 58 poti.

Stari `AacGuidedPromptEngine` še navaja `wc_now`, `wc_soon`, `wc_help`, vendar dejanski `MainActivity.mainAacRawChildrenFor` pri V4 in pri TOALETI vrne shranjene povezave pred uporabo starega vodenega drevesa. Prisotnost ID-ja v stari tabeli vprašanj torej ni dokaz dosegljivosti v trenutnem načinu. `AacHomeLayout` dodatne korenske zapise sicer dopušča na naslednjih straneh, vendar iz ne-korenskega odklopljenega zapisa sam ne naredi nove korenske kategorije. Ni novih povezav ali migracije.

Fizični lokalni pregled 978 na SM-X306B: 492 shranjenih zapisov, 537 predstavitvenih zapisov in 68 zasebnih slikovnih vezav. Ni zaznal `SOURCE_UNAVAILABLE`, `PERSONAL_SOURCE_UNAVAILABLE`, `PERSONAL_INDEX_UNAVAILABLE` ali `IMAGE_UNREADABLE`. To potrjuje obstoj in dekodiranje pregledanih slik, ne vseh uporabniških poti ali pravilnosti govora.

117 opozoril v starem strukturnem pregledu pomeni 104 opozorila o surovih poteh in 13 shranjenih praznih slikovnih polj. Med njimi so zapisi s privzetim oziroma besedilnim prikazom. To ni 117 izgubljenih ikon. Celotno lokalno poročilo ima 24.760 znakov; osebna vsebina se ne objavlja.


## Priprava obnove po 1000 – brez aktivacije

Uporabnik je 13. 12. potrdil EXTRA HIGH. `LegacyRoutePlan` predlaga 19 dodatnih povezav do 19 odklopljenih poddreves in 39 obstoječih potomcev. Predlog ne ustvarja novih ikon in ne premika DOM. KAJ je predlagan pod VEČ, ker bi neposredni POGOVOR → KAJ ustvaril krog prek obstoječega KAJ → DEJAVNOSTI → POGOVOR. To ostaja predogled do preveritve v dejanskem predstavitvenem sloju.

`LegacyRoutePatch` pripravi spremenjeni JSON v pomnilniku. Ohrani neznana polja, obliko ovojnice, osebne slike, govor in vse druge zapise. Le pregledanim staršem pripne povezave in omogoči odpiranje podikon. Zahteva enak pregledani SHA-256 kataloga, identiteto profila in prstni odtis celotnega posnetka; vrnitev podatkov za zapis zahteva tudi enako prebrano varnostno kopijo. Pogojna povrnitev vrne izvirne bajte, vendar zavrne poznejše spremembe in drug profil. Razred sam ne piše datotek in ni povezan z zagonom ali aktivacijo na tablici.

**VERIFIED lokalno:** 16 kontrol načrtovalnika in 31 kontrol priprave/povrnitve. Vključen je CI. Pregled izvirnega lokalnega kataloga 994 potrdi vseh 58 zapisov, brez izrecno skritih/neaktivnih ali ročno zaščitenih članov te skupine. Drugih 12 osebno urejenih zapisov se ne spreminja. To ne nadomesti novega celovitega posnetka pred aktivacijo.

**Še zahtevano:** preverjen diskovni zapis kopije, ponovno branje pred aktivacijo, dejanska stranitev in dostopnost 58 poti, pregled slik ter starih ukrajinskih samodejnih prevodov, nato fizični preizkus/povrnitev. Ne gre za uspešno končano migracijo. Skupni OTA in drugi napravi ostajajo nespremenjeni.


**Dodatni preverjeni rezultat na lokalni kopiji:** izvirna 994 je pripravljena prek dejanskega `LegacyRoutePatch`, nato ponovno prebrana skozi `AacCatalogMerge`, `AacHomeLayout.decorate`, `AacGridV4` in `AacCatalogGraph`. Po 19 novih povezavah na šestih starših je vseh 58 zapisov dosegljivih v modelu, ki vključuje tri obstoječe bližnjice POMOČ. 492 shranjenih / 537 efektivnih zapisov, 0 izgubljenih poti; vsi drugi atributi vsakega zapisa in ovojnice ostanejo enaki. Povrnitev vrne izvirne bajte. Gre za lokalno zasebno kopijo s sintetično identiteto pregleda; rezultat ni dovolil pisanja na tablico. UI, osebne preference strani, prevodi/slike in diskovna aktivacija ostajajo ločene kontrole.
