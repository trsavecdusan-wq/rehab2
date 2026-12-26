# P-004 · Prvi dostop prek USB

V DELU. Razvojni predlog za pregled. Brez odobritve namestitve ali spremembe obstoječih PIN-ov.

## Meje

Prva nastavitev na Androidu 8+ samo ob obstoječi upravičenosti po AdminPinStore.firstArchive. Obstoječi PIN, preostanek zapisa ali vzdevek v Keystore prepreči vstop v ta postopek. Velja samo za prvo nastavitev. Preklic, izguba ospredja, nedosegljiv USB in napaka preverjanja ne podelijo pravic. Stari ročni vnos ostane mogoč.

FirstOwnerTransfer v1 ustvari začasni par ključev v procesu in javno zahtevo RHO1 z imenom in SHA-256 najstarejšega notranjega arhiva ter izzivom RHB1. Ločen Windows odjemalec preveri serijsko številko, model, predhodno potrjeni SHA-256 podpisanega APK, ospredje in točno eno kopijo s potrdilom. Lastnik mora primerjati vseh 16 šestnajstiških znakov z zaslonom zaupanja vredne aplikacije. Če sta oznaki različni ali je okno nepričakovano, mora zavrniti. Brez primerjave javni ključ ni overjen. Samo na odobreni postaji po neodvisni potrditvi podpisnika in celotne kopije.

Odjemalec ponovno preveri zahtevo in uporabi New-RehabSealedPacket iz RehabRecoveryHandoff.ps1. Prek USB potuje samo šifriran odgovor. Po enem dokončanem odgovoru ali izteku se prejemnik zapre. Prejem ključa sam ne podeli seje. AdminPinStore.firstOwnerResult znova preveri identiteto in celoten zasebni arhiv. Šele nato sledi ločena odločitev o nastavitvi PIN-a. Vrednosti in imena vlog ostanejo v domeni AdminPinStore.

## Odprto pred uporabo

- Pregled drugega razvijalca, vključno s primerjavo zaslonov, zamenjavo izziva, preklicem in vedenjem zunanje mape Android.
- Uskladitev ločenih starih vlog pred kakršno koli nastavitvijo. Ne uporabiti za tiho združevanje vlog. Preklic obdrži stanje.
- Preizkus celotne poti Windows in Android na sintetičnem profilu, vključno z odklopom, napačno kopijo, zavrnitvijo soglasja, ponovnim odprtjem in preverjanjem komunikatorja.
- Posamična varnostna odobritev, preverjen podpis, povrnitev in izrecna odobritev namestitve ostajajo ločeni pogoji.
