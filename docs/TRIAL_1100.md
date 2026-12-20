# REHAB TEST 1100 · ločen preizkus na telefonu

Za prve dotike zadostujeta zaupanja vreden telefon in gostovani Android. Računalnika ne povezujte, ne omogočajte razhroščevanja, ne izvažajte podatkov ali ključev. Na telefonu obdržite REHAB 858.

| Lastnost | Preizkus | Redna nadgradnja |
| --- | --- | --- |
| Aplikacija | REHAB TEST 1100 · `org.novarehab.trial1100` | REHAB · `com.rehab2` |
| Vsebina | 1.2.1100-isolated / 11288 · dva nespremenjena krmilnika iz 1f3d84f7, ločen zaslon in izmišljeni primeri | 1.2.1100 / 11288 · celotna aplikacija |
| Podpis | Začasen, lasten tej gradnji. Brez DEBUG in rednega ključa. | Samo zgodovinski certifikat po ločeni ročni odobritvi |
| Podatki | V pomnilniku. Brez dovoljenj, omrežja, govora, kamere, mikrofona, uvoza ali klicev. | Šele po preverjeni popolni kopiji in obnovi |
| Namen | Izbira, stalna vrsta, podikone, vrnitev, SL/UK in neobvezna preverba izvora 858 | Fizični sprejem po [načrtu 858](REMOTE_858.md) |

## Zasebna predaja samo za preizkus

1. V zaupanja vredni seji na telefonu z istim računom ustvarite **Private** repozitorij `novarehab-trial` z README na veji main. Ne uporabite razcepa javnega projekta. Ni drugih bralcev, skrivnosti, kopij projekta ali pacientovih podatkov. Preverite razpoložljive vključene minute za zasebne Actions in izključeno plačljivo prekoračitev. Če ni razpoložljive kvote, ne zaganjajte.
2. V zasebni repozitorij dodajte samo [pripravljeno predlogo](distribution/trial.yml.example) kot `.github/workflows/trial.yml`. Če povezovalnik nima dostopa za pisanje postopkov, uporabite GitHubov urejevalnik datotek na telefonu. Ne dajajte novih pravic javnemu projektu. Izberite **Actions → REHAB TEST 1100 → Run workflow → main** enkrat. Ob neuspehu ustavite prenos. Ne odstranjujte preverjanja odtisa. Vsak nov zagon bi izdelal nov začasen podpis.
3. Po uspehu samo iz lastnega zasebnega zagona prenesite **Artifacts → REHAB-TEST-1100** v brskalniku na telefonu. Predloga preveri zasebnost ob začetku in pred predajo, omeji prenos na eno datoteko ter zahteva ujemanje vsebine s preizkušenim paketom brez datotek začasnega podpisa. Zasebni repozitorij mora ostati zaseben. Hramba do enega dne je namenjena samo tej sintetični vaji. To ni dostava rednega APK.
4. Odprite ZIP in izberite samo `REHAB-TEST-1100.apk`. Preverite izvor, ime in odtis APK iz povzetka zagona. Če Android ponuja posodobitev, zamenjavo ali odstranitev obstoječe aplikacije, **prekličite**. Ne izključite Play Protect. Odobrite le namestitev te ločene aplikacije iz izbranega vira, če mu zaupate. Morebitno začasno dovoljenje vira za nameščanje nato prekličite. Ob neskladju, opozorilu ali negotovosti se ustavite.
5. Preverite obe ločeni ikoni. V **REHAB TEST 1100** izberite PIJAČA → VODA → SL / UK → ХОЛОДНА. НІ mora vrniti izbiro vode, naslednji НІ pa 25 polj. Prva vrsta ostane. Vrnite SL, izberite PREVERI 858 in nato IZHOD. Rezultat ne pomeni odobritve nadgradnje. Znova odprite obstoječi REHAB in preverite običajen začetni zaslon. Ne delite slik, povezovalnih kod ali posnetkov z osebno vsebino.

Preverjanje 858 je lokalno in samo na zahtevo. Androidu zastavi vprašanje le za paket `com.rehab2`. Primerja številko, trenutno podpisno potrdilo in SHA-256 nameščenega enotnega APK iz arhiva. Ne bere podatkovnega imenika, ne zaganja aplikacije in ne piše poročil. Ob neujemajoči izdaji, omejeni vidnosti, drugi uporabniški seji ali nedostopnosti ni podlage za poseg. Tudi tri kljukice ne potrdijo obnovljivosti ali celovitosti uporabniških podatkov.

## Dokazi in meje

- [Sestavljena 858 in prvi preizkus](https://github.com/trsavecdusan-wq/rehab2/actions/runs/50678661717) sta bila nameščena v izoliranem emulatorju Android 14. Zagnan je bil preizkus. Po uporabi so se ujemali UID, pot, SHA-256 APK in kontrolna datoteka starega paketa. Stara aplikacija se ni uporabljala za presojo dejanskih podatkov.
- [Preizkus lokalne primerjave](https://github.com/trsavecdusan-wq/rehab2/actions/runs/50679189862) je uporabil kontrolni paket brez kode, z enako številko in drugim podpisom. Pričakovano je potrdil le različico in zavrnil certifikat ter vsebino. Ponovno je preveril SL/UK in dve ravni. Pozitivna primerjava na fizičnem Xiaomi ostaja odprta. Predloga veže vhodno kodo na c5fd9cfa in odtis vsebine iz tega zagona. Izvorna koda celotne izdaje ostaja na 1f3d84f7.
- [Kontrola povrnitve](../tools/recovery_858_review.py) zahteva točen arhiv in njegovo zgodovinsko potrdilo, preverjen odtis pripravljene povrnitve, pregled spremenjenih vnosov in enake izbire v preslikavah ART. Ustvari samo podatke za pregled. [Preizkus zavrnitev](https://github.com/trsavecdusan-wq/rehab2/actions/runs/50679189837) ohranja strogo omejitev rednega podpisovanja. [Vaja prenosa povezave](https://github.com/trsavecdusan-wq/rehab2/actions/runs/50672378075) s sintetičnimi podatki ne nadomešča pregleda dejanskega para.

## Odločitev o redni izdaji

1. Obstoječi telefon in gostovani izvajalnik zadoščata za ločen preizkus. Delovna postaja ostane zunaj poti. Ne zaganjajte dodatnih protivirusnih pregledov brez nove zaznave. Za zasebno delo na tej postaji je potrebna ločena utemeljena potrditev integritete. Izvedljiva možnost je ista strojna oprema z zaupanja vrednim čistim sistemom po preverjeni ločeni kopiji. Pred tem ne odstranjujte sistema ali podatkov.
2. [Prehod obstoječega ključa](F1_OWNER_RELEASE.md) ostaja pogojen z dokazljivo obnovljivim izvirnikom, istim javnim certifikatom, izolacijo vseh porabnikov ter ročnim dovoljenjem za en nespremenljiv par. Brez izvirnika in brez dovoljenja za varno hrambo iz obstoječega vira kopije ključa trenutno ni mogoče dokazati. Sam obstoj skrivnosti na ravni repozitorija ni zagotovilo. Brez prenosa, brisanja ali zamenjave ključev v tem postopku.
3. Po preverbi izvorne namestitve potrebujemo ločeno šifrirano kopijo in uspešno obnovo na izoliranem cilju. Stikalo Android Backup tega ne dokazuje. Če ni preverjenega izvoza pri 858, [obstoječi bralnik](../tests/beta-s0/backup-reader/README.md) zahteva isti redni podpis in posebej odobreno varno razvojno povezavo. Ločeni preizkus je ne uporablja in je ne more nadomestiti.
4. Izdelajte izključno zasebni par 11288 in 11289. Preglejte razlike manifestov, DEX in obeh profilov ART ob dejanskem arhivu. Do razrešitve neusklajenih profilov in potrjene obnove ostane izdaja zaprta. Ne spreminjajte praga preverjanja. Po potrditvi ločeno preverite podpis obeh izhodov, zasebno dostavo po pravilih za redno izdajo in izrecno dovoljenje lastnika. Xiaomi je prvi, SM-X306B drugi, VOG-L29 tretji, SM-T575 zadnji. Nobene neposredne povrnitve s starim APK ali samodejne nadgradnje.
