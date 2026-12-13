# SM-X306B — dvourni pregled po popravku Auto Blockerja

## Zaključeno 24-urno opazovanje — 13. 12. 2026

Spremljevalnik v5 je zaključil obdobje 12. 12. 01.36 → 13. 12. 01.36 CET. Vzorčenje na 30 sekund je teklo med razvojem: **2885 vzorcev, 2243 `device`, 642 `unavailable`, 35 izgub in 35 naslednjih obnovitev, 0 vrzeli vzorčenja**. Ob koncu je naprava spet dosegljiva.

Pri 604 nedosegljivih vzorcih pregled ni zaznal USB-vmesnika, pri 38 pa je bil prisoten. To obdobje vključuje fizične odklape in namestitve, zato ni mogoče vseh prekinitev pripisati enemu vzroku. Zgolj vrnitev ADB tudi ne dokazuje ponovne vključitve ali izključitve Auto Blockerja.

**VERIFIED:** 24-urno beleženje in navedeni rezultati. **NOT_VERIFIED:** 24 ur neprekinjene povezave. Lokalna dokazila: `build/adb-stability/watch-v5/final.json`, `review-24h.json` in izvirni vzorci. Spodnje dvourne meritve ostajajo veljavne za svoje krajše obdobje.

Novi bralni spremljevalnik v6 nadaljuje 13. 12. od 04.54 CET. Prvi zagon z Windows PowerShell je preprečila politika izvajanja; uspešen zagon uporablja že nameščeni PowerShell 7 z obstoječo politiko. Politike, USB-varnost, drugi priključeni napravi in skupni ADB-strežnik niso bili spreminjani. Razvoj zaradi opazovanja ne čaka.


## Dopolnilna meritev odziva — 04.17 CET

Po končanih lokalnih kompilacijah, ob tekočem spremljevalniku v5 in obeh priklopljenih napravah, je bilo na SM-X306B izvedenih deset `get-state` ter deset neposrednih `shell echo` odgovorov. Meritev zajema zagon lastnega odjemalca do njegovega izhoda, meja je šest sekund; skupnega ADB strežnika ne spreminja.

| Meritev | Uspeh | Mediana | P95 |
|---|---|---|---|
| Stanje ADB | 10/10 | 59,6 ms | 93,1 ms |
| Dejanski povratni odgovor tablice | 10/10 | 101,7 ms | 114,2 ms |

Izvirni časi so v `build/adb-stability/client-latency-20261212.json`. To je kratek preizkus pri navedeni obremenitvi, ne dokaz 24-urne stabilnosti ali razlaga prejšnjih časovnih iztekov. Po približno 2,69 ure je monitor zabeležil 323 vzorcev, 310 uspešnih, 13 iztekov v 12 zaporedjih in 12 naslednjih obnovitev; zadnje stanje je `device`. Dvourni rezultat spodaj ostaja nespremenjen.

## Dvourna kontrolna točka

**Obdobje:** 12. 12. 2026 od 01.36 do 03.36 CET (00.36–02.36 UTC). Spremljevalnik v5, interval 30 sekund, cilj 24 ur. Razvoj, kompilacije in fizični preizkusi so potekali sočasno.

| Meritev | Rezultat |
|---|---|
| Vzorci | 241 |
| Uspešni `adb get-state` | 232 |
| Časovni izteki šestsekundne odjemalčeve poizvedbe | 9, v 8 zaporedjih |
| Naslednja samodejna obnovitev | 8/8, brez ročnega odklopa ali zagona ADB strežnika |
| USB v Windows ob neuspešnih vzorcih | 9/9 prisoten, vsi spremljani vmesniki OK |
| Ustrezni zabeleženi sistemski dogodki ob teh iztekih | 0 v pregledanem obsegu dnevnika |
| Dodatni iztek poizvedbe napajanja ob uspešnem `get-state` | 1 |
| Vrzel vzorčenja nad dvakratnim intervalom | 0 |
| Stanje ob zaključku dveh ur | `device` |

To **ni popolnoma brezhiben rezultat ADB**. Zabeležen je iztek odjemalca, ne dokazan fizični odklop USB ali ponovni vklop Auto Blockerja. Windows je ohranil kompozitno napravo in ADB vmesnik; neposredni pregledi so ohranili transport 31. Po enem izteku je neposredni seznam ADB odgovoril v 105 ms. Ker nismo zajeli časa odgovora vsake notranje faze ADB, natančnega vzroka kratkih iztekov ne pripisujemo kablu, gonilniku ali obremenitvi brez dodatnega dokaza.

Noben iztek ni sprožil spremembe varnostnih nastavitev, ponovnega zagona skupnega strežnika ADB, brezžičnega ADB ali posega v druge naprave. Spremljevalnik po izteku ustavi samo svoj odjemalski proces in ob naslednjem intervalu ponovi branje. Pacientovi podatki se ne beležijo.

**Zgodovinsko stanje ob dvourni kontrolni točki: 24 ur IN_PROGRESS.** Končni rezultat je zgoraj. Postopek nadaljuje v ozadju; računalnik mora ostati vključen in uporabniška seja aktivna. Končno dokazilo nastane šele po dejanskem zaključku. Lokalna, ignorirana dokazila: `build/adb-stability/watch-v5/checkpoint-2h.json`, `sample-*.json`, `status.json`. Prvotni pomožni seštevek sistemskih dogodkov je štel tudi prazen rezultat kot en element; pregled posameznih devetih zapisov potrdi prazne sezname dogodkov. Izvirni vzorci niso bili spreminjani.
