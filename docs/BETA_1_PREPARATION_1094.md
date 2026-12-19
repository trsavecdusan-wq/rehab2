# BETA 1 · priprava 1.2.1094 pred prvim priklopom

**ZADRŽANO.** Ta postopek ne zaganja podpisovanja, ADB, sinhronizacije ali namestitve. Pri vseh 60 zahtevah veljajo [register](FEATURE_REGISTER.md), [stalna pravila](../AGENTS.md) in [fizični sprejem](BETA_1_PHYSICAL_CHECKLIST.md). Vse izpolnjene popise, arhive in dokaze o dostopu hrani zasebno, zunaj GitHub in CI.

## Kandidat in podpis

- Izvor aplikacije je izključno `ffa7a76f752192109b2231477fc17c8c41e083b8`. Paket `com.rehab2`, različica `1.2.1094`, redna soda koda `11282`. [Regresija](https://github.com/trsavecdusan-wq/rehab2/actions/runs/50546735508) in [gradnja debug](https://github.com/trsavecdusan-wq/rehab2/actions/runs/50547250902) sta zgodovinska dokaza za izvorno kodo. Razvojni APK ima `approvedForInstall=false`. Ne prepisuj mu podpisa.
- Pred posegom razreši varnost računalnika in računov. Z neodvisnega zaupanja vrednega sistema preveri izvor, pooblastila, uporabljene odvisnosti, zgoščene vrednosti dejanj in zgodovino dostopov do podpisovanja. Ob dvomu o ključu zadrži postopek. Ne ustvarjaj nadomestnega ključa za že nameščeno aplikacijo.
- Trenutni `android.yml` na razvojni veji ne podpisuje rednih APK. Ne sproži oznake v*, izdaje ali združitve v main. Ne širi dostopa razvojnih vej do skrivnosti. Pred podpisom je potreben ločeno pregledan zasebni postopek v GitHub Actions na gostovanem izvajalniku, z ročno odobritvijo zaščitenega okolja, nespremenljivim vhodnim SHA in brez pravic za objavljanje. Ob neustreznih pravicah ali odsotnosti zaščite se postopek konča.
- Za zasebno gradnjo uporabi čist prevzem natančnega SHA brez shranjenih poverilnic. Pred vsakim dostopom do podpisnih sredstev preveri HEAD in zahtevano različico. Preveri tudi, da odobrena konfiguracija odjemalca Firebase ustreza paketu. Brez strežniških poverilnic in produkcijskih podatkov. Izvor zahteva podpis pri nalogi `app:assembleRelease`. Prednost ima ločitev gradnje od dejanskega podpisovanja, pri kateri se na izoliranem izvajalniku za gradnjo uporabi samo začasni testni ključ. V ločenem zaščitenem opravilu po pregledu izvora in artefakta uporabi preverjeno orodje apksigner in izvirni podpisni ključ. Tam ne izvajaj kode repozitorija. Ključa, gesel in obnovitvenih podatkov nikoli ne podajaj kot ukazne argumente ali v artefakte in dnevnike.
- Pred zasebno predajo na končni datoteki preveri `apksigner verify --verbose --print-certs`, `aapt dump badging` in SHA-256 APK. Zahtevaj enega veljavnega podpisnika, pravilen paket, različico in kodo, brez debuggable ali testOnly. Ne zamenjaj SHA-256 APK, arhiva ZIP in certifikata. Zgodovinski SHA-256 certifikata iz razvojnega poročila za 1044 je `b253edef6ab6de917e70961c65d4d8b3cbc4727cbab109c6e9319e521583c51b`. Neodvisno ga potrdi z znanim zaupanja vrednim podpisom in vsako živo namestitvijo. Neujemanje ustavi poseg. Shrani zasebno potrdilo s SHA izvora, številko zagona, rezultati, podpisom in hashom APK. Ne nalagaj podpisanega kandidata v javne artefakte.

## Zasebni zapis za vsako napravo posebej

Za SM-X306B, VOG-L29 in SM-T575 pripravi vsakokrat nov zapis. Začetno stanje vseh polj je NEPREVERJENO. Zastareli podatki in prejšnji sprejem ne zadoščajo.

1. Šele po varnostni odobritvi in preverjanju virov sledi AGENTS.md. Zabeleži čas, stanje ADB, model, zasebno potrjeno serijsko številko, Android in SDK. Uporabi samo izbrano napravo. Ob offline ali unauthorized zadrži njene korake.
2. Preveri dejanski paket, name, code, vse dele namestitve in podpis. Zahtevaj kodo pod 11282, potrjen izvor in znano pot migracije. Zabeleži prosti RAM, prosti prostor v podatkovni shrambi in na vsakem uporabljenem zunanjem nosilcu. Za oceno prostora upoštevaj začasni APK, razširjeno aplikacijo, podatkovno kopijo, delovno kopijo, varno obnovitev ter ohranitev izvirnika. Ob neznani potrebi ali premalo prostora ne nadaljuj.
3. Potrdi veljavno skrbniško sejo skozi aplikacijo in pravice za profil. Brez zapisovanja PIN-a, novega zaklepa, spreminjanja zaščite ali ponovne vezave telefona. V tem koraku ne nameščaj niti pomožnega bralnika.
4. S0.3 ostaja zadržan za pomožni postopek kopiranja. Pred uporabo preveri varen prenos ključa brez vidnosti v seznamu procesov, zgodovini, izpisih ali dnevnikih. Na sintetični kopiji preveri uspeh, izpad USB, napačni ključ in odstranitev začasnih virov. Preveri izvirni podpis bralnika, njegove pogoje in veljavno odobritev za uporabo. Šele nato pripravi in preveri svežo šifrirano kopijo celotnega profila, vključno z zunanjimi nosilci in dostopom do ključa. Neznana vsebina zadrži nadgradnjo.
5. Za vsako različno izvorno različico posebej identificiraj preverjen izvor, ki zna prebrati obnovljeno shemo. Pripravi zasebni obnovitveni APK z enakim paketom in certifikatom. Potrebuje višjo prosto liho kodo od 11282 in od dejanske namestitve. 11283 je le možen kandidat po preveritvi zasedenosti. Poveži ga z izvorno različico, hashom in dokazom združljivosti kopije. Ne zanašaj se na starejši APK z nižjo kodo. Pred posegom dokaži obnovo na ločenih sintetičnih profilih, tudi ob prekinitvi in polnem pomnilniku. Primerjaj vsebino, glasove, povezave in statistiko po ponovnem zagonu. Obnovitveni APK se ne namešča kot redna nadgradnja.

## Predlog uskladitve brez zapisovanja

Primerjaj dva sveža, ločeno identificirana popisa in dokazano članstvo v istem profilu. Zabeleži čas, revizijo in prstni odtis vsakega popisa samo zasebno. Orodje `compare_profile_inventory.py` poda števila po skupinah datotek. Ne potrdi aktivnih povezav, zasebnih nastavitev ali statistike. `Compare-RehabArchives.ps1` zahteva lokalni prevajalnik in ni dovoljen na omejeni postaji. Osebnih arhivov ne prenašaj v GitHub Actions.

| Področje | Primerjaj | Predlog ob razliki |
|---|---|---|
| Mreža in podikone | Vseh 25 mest, prvih pet stalnih, pomenske ID, starše, povezave, vrstni red otrok, strani in NE | Zadrži obe obliki do potrjenega kataloga. |
| Slike | Osebne in sistemske vire, izbrani slog in dejansko uporabljeno sliko | Ohrani izvirnike. Osebna slika ima prednost. Prazna povezava ne pomeni izbrisa. |
| Govor in besedila | SL in UK, napis, govorno besedilo, izbrani glas, hitrost in datoteke | Loči potrjeno osebno izbiro od obnovljivega predpomnilnika. |
| Nastavitve, stiki in spomin | Dovoljena polja, revizije, potrjene izbire in izbrise | Lokalni PIN, dovoljenja, ključi in strojna oprema ostanejo lokalni. |
| Statistika, klici, učenje, poročila | Izvor dogodka, stabilni ID in vsebino | Enak dogodek šteje enkrat. Različni vsebini istega ID sta konflikt. Seštevkov brez dogodkov ne seštevaj. |

Za vsako vrstico loči enako, samo na prvi, samo na drugi, spremenjeno, nerešeno in nepreverjeno. Ne sklepaj o novejšem zapisu samo iz ure ali odsotnosti datoteke. Nobena naprava nima prednosti. Ob spremembi popisa razveljavi predlog. Uporabi le uporabnikov potrjeni katalog po razrešitvi vseh sporov in dokazani povrnitvi. Telefon dobi samo polja svoje vloge. Ta faza se konča brez zapisa na naprave.
