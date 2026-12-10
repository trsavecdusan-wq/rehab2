# REHAB 1.2.880 – kratka navodila za preizkus

To je razvojna različica. Nastavitve obstoječega komunikatorja in položaji glavnih ikon ostanejo ohranjeni. Kakovost zvoka in končne teste klicev obravnavamo v paketu H.

## Ogledalo in fotografija

1. Na spodnjem traku glavne mreže izberite **OGLEDALO**. Če je v dodatnem meniju, najprej izberite **VEČ …**.
2. Prikaže se predogled sprednje kamere. Za prvi vidni preizkus odkrijte kamero in prižgite luč.
3. **↻ KAMERA** menja sprednjo in zadnjo kamero. Zadnja se privzeto po 30 sekundah vrne na sprednjo.
4. **● FOTOGRAFIJA** shrani fotografijo v zasebno galerijo tega pacienta. Samodejnega pošiljanja ni.
5. **◀ NAZAJ** vrne glavno mrežo. Izhod omogoča tudi Androidov gumb nazaj.
6. Fotografijo si ogledate s spodnjim gumbom **GALERIJA**.

Ta novi pogled trenutno prikazuje fotografije, posnete v ogledalu. Povezava z urejevalnikom osebnih ikon in združitev s fotografijami klicnega modula še sledita.

Ob klicu ima kamera klica prednost. Po zaključenem klicu se predhodno odprto ogledalo obnovi. Pri preizkusu preverite tudi, ali sta pokončna slika in zrcaljenje sprednje kamere pravilna.

## Skrbnikove nastavitve ogledala in spodnjih gumbov

1. Z dolgim pritiskom na prikaz hitrosti odprite nastavitve in potrdite obstoječi skrbniški PIN.
2. Odprite **KOMUNIKATOR → OGLEDALO** in potrdite zaščiteni dostop.
3. Izberite **OGLEDALO** za dovoljenje fotografiranja, zvok zaklopa in časovnike. Samodejni izhod iz ogledala je privzeto izključen.
4. Izberite **SPODNJI GUMBI** za vklop modulov, njihov vrstni red in višino. Puščica ↑ premakne modul višje v seznamu.
5. Izberite **SHRANI** in se vrnite na mrežo. Nastavitev velja za izbranega pacienta; ne razporeja glavnih komunikacijskih ikon.

Nedokončani učni moduli in igre v pacientovem meniju niso vključeni.

## Terapevtska evidenca

1. V zaščitenih nastavitvah odprite **PACIENT → TERAPEVTSKA EVIDENCA** in potrdite skrbniški PIN.
2. Izberite oziroma poiščite pacienta. Ta izbira sama ne preklopi pacientovega komunikatorja.
3. **ZAČNI TERAPEVTSKO OBDOBJE** ustvari obdobje z načrtovanim številom dni.
4. V obdobju izberite **ZAČNI OBISK**, ob zaključku pa **KONČAJ OBISK**. Dodate lahko zasebno opombo. Aplikacija meri dejansko trajanje obiska.
5. Po koncu obdobja izberite **ZAKLJUČI OBDOBJE**. Zgodovina ostane dostopna.
6. **PREGLED IN IZVOZ POROČILA** najprej pokaže vsebino. Šele nato izberete PDF ali CSV in mesto shranjevanja v Androidovem izbirniku.

Poročilo vsebuje evidenčno številko in čase, ne imena, rojstnega datuma, fotografij ali prostih opomb. Še vedno gre za zasebne podatke. Samodejno pošiljanje terapevtskih poročil ni vključeno.

Pacienta lahko arhivirate, ko nima odprtega obdobja ali obiska. **PONOVNO AKTIVIRAJ PACIENTA** ohrani zgodovino. Evidenčna številka je v tej različici lokalna za napravo.

## Šifrirana kopija terapevtskih zapisov

**To še ni kopija celotnega pacienta.** Ne vsebuje osebnih fotografij, govornih datotek, mreže ali vseh nastavitev. Ne nadomešča obstoječega varnostnega kopiranja teh podatkov.

1. Izberite **ŠIFRIRANA KOPIJA TERAPEVTSKIH ZAPISOV**.
2. Določite geslo z najmanj 12 znaki. Aplikacija gesla ne shrani; hranite ga zasebno.
3. V Androidovem izbirniku izberite mesto in shranite datoteko `REHAB-terapija.rhb`.
4. Za obnovo izberite istega že obstoječega pacienta in **OBNOVI TERAPEVTSKE ZAPISE TEGA PACIENTA**. Vnesite geslo ter izberite datoteko.

Napačno geslo, neustrezen pacient ali nasprotujoči si obstoječi zapisi preprečijo obnovo. Izvirni zapisi ostanejo. Uvoz celotnega pacienta na novo napravo še ni omogočen.

## Kaj ostaja za naslednje sklope

- Pri osvetljeni tablici: vizualna potrditev ostrine, orientacije in zrcaljenja.
- Popolna prenosna kopija in šifrirana migracija starih pacientovih podatkov.
- Dejanska sinhronizacija več naprav, oddaljene vloge in varna aktivacija vsebinskih paketov.
- Učni pogon E, igre F, celovita poročila G; končna kakovost zvoka in klicev H.

Podrobni rezultati in neizvedeni testi so v [poročilu C + D](DEVELOPMENT_PACKAGE_CD_REVIEW.md).
