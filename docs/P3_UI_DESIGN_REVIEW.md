# P3 – skupni grafični sistem in premor pred govorom

Stanje: **IN_PROGRESS**. Osnova je fizično preverjena 1.2.980 / 11168; razvojni kandidat je 1.2.986 / 11174. To poročilo ne pomeni objave v skupni OTA. F + G in P0–P14 ostajata delno izvedena.

## Izvedba

`ui/RehabDesign.kt` združuje tipografijo, barve, presledke, tipke nastavitev, merjenje skupin napisov in dolgo diagnostično okno. Obstoječi `SettingsAppearance` je združljivostna fasada; moduli ne dobijo drugega prevajalskega ali podatkovnega mehanizma.

Glavna mreža in komunikator uporabljata skupno merjenje vidnih napisov. Velikost pisave je enaka znotraj skupine; meritev upošteva dejanske meje, povečavo pisave in cele besede. Slike ohranijo razmerje in imajo ločeno površino nad napisom. Položaji, vsebina drevesa in slike se s tem ne shranjujejo ali migrirajo. Merjenje glavne mreže se združi v eno čakajočo zahtevo, tudi ko prispe več slik zaporedoma.

Spodnja navigacija uporablja eno vrstico in skupno velikost napisov. Radio uporablja isti merilnik. Dolgo poročilo kataloga ima pomično besedilo in tri ločene navpične akcije z ohranjenimi identifikatorji. Nastavitve ostanejo prevedene prek obstoječega centralnega sistema.

## Dopolnitev: zakasnitev govora

Uporabnik je zahteval nastavljiv premor z začetno vrednostjo 0 ms. Obstoječi razdelek **Nastavitve → Govor** že ima nastavitve za glavne ikone, podikone in stalno zgornjo vrstico. Uporablja se isti razdelek in isti ključi nastavitev. Za nove/neshranjene izbire je zdaj privzeto 0 ms; shranjene osebne izbire ostanejo veljavne. V izbirniku glavnih ikon je vključena tudi stara vrednost 250 ms, da je shranjena izbira pravilno označena. Podikone pri vrednosti 0 ne kažejo več napačno izbrane možnosti 700 ms.

Pregled je pokazal, da je glavna mreža prej ignorirala parameter premora. Zato prejšnjih privzetih 250/700 ms ni mogoče navesti kot dokazan vzrok počasnega začetka govora na glavni mreži. Zdaj 0 neposredno odda zahtevo za govor; pozitiven premor uporablja preklicljivo zahtevo, vezano na zadnji dotik in istega pacienta. Nov dotik, odhod z zaslona ali zamenjava pacienta prepreči staro izgovorjavo.

**Ničelni nastavljeni premor ni ničelni čas do zvoka.** Iskanje oziroma priprava posnetka, predvajalnik, lokalni TTS in morebitno ustvarjanje novega govora imajo lasten čas. Cilj P6 P95 pod 300 ms za lokalni govor ostaja cilj, dokler ni ustrezno izmerjen.

## Dokazi

| Preverjanje | Stanje | Obseg |
| --- | --- | --- |
| Podpisana 984, Android 49076249661 | VERIFIED | Uspešna gradnja, obstoječi podpisni postopek |
| Emulator 49076249322, nadgradnja 980 → 984 | VERIFIED | Sintetični UUID, zasebna datoteka in kontakt ostanejo; VIDEO deluje |
| Dejanski razred 984 v izoliranem testnem UID | VERIFIED | SL/UK, povečave 1/1,3/1,45/2, enaka velikost, cele besede, meje, ponovna vezava; privzeta ničla in stare nastavitve |
| Vizualni pregled zajemov 984 | VERIFIED, omejeno | Glavna mreža SL 1,0 in UK 2,0; ni vidnega prekrivanja slik in napisov ali odrezanih napisov |
| Deterministični test dejanskih metod govora | VERIFIED | 13 zaporedij: takojšnja ničla, različni premori, nov dotik, preklic, pacient in uničen zaslon |
| Lokalna kompilacija centralizacije | VERIFIED | `:app:compileDebugKotlin`, uspešna v 2 min 39 s |
| Razširjeni emulator 986 | PENDING | Mreže 3–6, podikone, tri akcije poročila pri 2x, izbira 0/100 ms in ponovni zagon |
| Fizična namestitev in vizualni pregled P3 | NOT_TESTED | Naprave do tega zapisa še niso nadgrajene na P3 |
| Dejanski akustični čas in poslušanje | NOT_TESTED | Ni trditve, da je uporabnikovo čakanje že v celoti odpravljeno |

Prvi UI 49075205530 je odpovedal pri gradnji testnega pomočnika zaradi lambde in omejenega Android bootclasspatha. Zamenjava z `Runnable` je preverjena z uspešno poznejšo gradnjo in UI; prvega zagona ne štejemo za uspešen test aplikacije.

## Sprejem in omejitve

Pred zaključkom P3 morajo biti pregledani fizična glavna mreža, podikone, nastavitve premora in vse akcije dolge diagnostike. Sintetična preverjanja morajo ohraniti katalog, povezave, profil in vrstni red. Pri nadgradnji fizične naprave se ločeno primerjajo dostopne zunanje datoteke in vidna mreža; to ni celovita primerjava zasebne baze.

Poljubno dolg osebni napis pri skrajni gostoti mreže ni dokazano čitljiv zgolj zato, ker program uporablja merjenje. Minimalna velikost merilnika in gostote 3–6 zahtevajo pregled z dejanskimi napisi. Vseh zaslonov drugih modulov ta začetni vizualni preizkus ne pokriva. Preostale ugotovitve se ne označijo kot zaključene brez dokazov.

Zasebni zajemi in evidence naprav ostanejo v ignorirani mapi `build/`. Ključev, PIN-ov, pacientovih fotografij in zasebnega kataloga ni v tem poročilu ali razvojnih commitih.
