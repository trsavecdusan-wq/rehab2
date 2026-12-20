# BETA 1 · štiri naprave · postopek predaje 1098

**HOLD za vse naprave.** To je postopek preverjanja. Nihče še ni potrdil rednega podpisa, namestitve ali obnove na napravi. Javni OTA in produkcija ostaneta nespremenjena.

[Preverjeni izvor in omejitve](BETA_1_PRIVATE_INPUTS_1098.json) · [88 meril za štiri naprave](BETA_1_PHYSICAL_88.csv) · [60 osnovnih](FEATURE_REGISTER.md) · [28 dodatnih](EXTENSION_REGISTER.md) · [dokazi](WORKSPACE_EVIDENCE.md)

## Ločitev izdaj

| Vir | Redna koda | Koda rezervirana za povrnitev | Obseg |
|---|---:|---:|---|
| [1094](BETA_1_PRIVATE_INPUTS_1094.json) · ffa7a76f | 11282 | 11283 | Ohraniti stare dokumente, orodja in preverjen izvor. |
| [1096](https://github.com/trsavecdusan-wq/rehab2/actions/runs/50586574464) · 3ece97b9 | 11284 | 11285 | Ohraniti vse obstoječe rezervacije in prvotni artefakt. |
| 1098 · samo izvor iz pripetega popisa | 11286 | 11287 | Predlog do neodvisne potrditve rezervacij. Vmesna sestava 8cabc2d2 z isto številko je izključena. |

Nobena nova koda ni dovoljenje za podpis. Pred podpisom preveri tudi nejavne gradnje, interne in testne kanale ter register rezervacij. Ob trku izberi nov prost sod in naslednji lih par ter znova preveri točno novo sestavo. Lihi APK je dovoljen samo za posebej odobreno povrnitev, izključen iz redne ponudbe.

## Vrstni red in neodvisni pogoji

1. Neodvisni skrbnik naj potrdi varnost postaje po zaznavah, dokončanje čakajoče posodobitve in presojo dostopov. Do takrat brez ADB, naprav, podpisnih ključev, zasebnih kopij ali lokalne gradnje. Tudi zaključen pregled sam ne odpre dostopa.
2. Po odobritvi pripravi ločeno evidenco vseh štirih namestitev. Preveri dejansko napravo, model, uporabnika Android, paket, ime in kodo, celovitost APK, podpis, razpoložljiv prostor, dosegljivo skrbniško sejo in lastništvo. Zgodovinski zapis ne dokazuje trenutne različice. V javni register ne piši imen, serijskih številk, slik, kod ali poročil z naprav.
3. Na nadzorovanem gostovanem izvajalniku brez produkcijskih skrivnosti iz preverjenega izvora najprej izdelaj nedebug različico za pregled s posebej dovoljenim začasnim certifikatom. Potrebna je dovoljena odjemalska konfiguracija Firebase za ločeno okolje. Za preverjanje vlog je treba že pri gradnji pripeti posebej dovoljeno zasebno izhodišče HTTPS z lastnostjo Gradle `rehabPrivateWorkspaceOrigin`. Prazna vrednost zapre ta vstop. Ne spreminjaj povezanega strežnika dejanskega profila. Preverjanje čarovnika, več vlog in centrale naj najprej poteka na sintetičnem profilu. Preglej vsebino paketa, dovoljenja in licence.
4. Redni podpis zahteva ločeno dovoljenje in potrjeno varno okolje. Preveri enake vsebinske datoteke pred in po podpisu, poravnavo, podpis, zgodovinski certifikat ter neodvisno pridobljen odtis na vsaki napravi. DEBUG ne pride v poštev. Eno redno datoteko poveži z ločeno obnovitveno potjo vsake namestitve.
5. Za vsak dejanski izvor zgradi in preveri obnovitveni paket iz takratne preverjene kode z izvirnim imenom različice in kodo 11287. Preveri izvorno kodo, pregled omejenih sprememb, podpis ter podatkovno združljivost. Potrdilo o ujemanju metapodatkov ne dokazuje obnovljivosti. Najprej vaja nadgradnje in povrnitve s sintetičnimi podatki v izolaciji, nato odobrena vaja obnove točne zasebne kopije na ločenem cilju. Zahtevaj preizkus izpada med obnovo, pomanjkanja prostora in dejanskega zunanjega pomnilnika.
6. Pred posegom na vsaki napravi zahtevaj svežo ločeno šifrirano kopijo zunaj naprave, preverjen ključ in primerjavo po obnovi. Primerjaj dokumente AAC, 25 mest, podikone, slike, govor SL/UK, stike, zgodovino, nastavitve, igre, učne rezultate in osebni spomin. Dostopi in ključi naprave zahtevajo svojo potrjeno pot in se ne klonirajo. Neznane vsebine, odprt čarovnik, neujemanje ali nepodprt stari izvoz zadržijo prizadeto napravo.
7. Ponovno preveri dejanski izvor, kopijo in sejo neposredno pred posegom. Na vsaki napravi je dovoljena samo odobrena nadgradnja na mestu z višjo sodo kodo. Ne odstrani aplikacije ali podatkov. Po zagonu ponovno preveri paket, podpis, različico, ohranjene podatke, govor, tipko NE, vedno vidne položaje, POMOČ in NUJNO, brez sprožanja pravih klicev. Ob napaki ustavi posege v prizadeti profil in zavaruj stanje. Povrnitev potrebuje posebno odločitev.
8. Pred prvim prenosom primerjaj sveža popisa obeh tablic, evidentiraj obe strani spora in počakaj na potrjeni skupni katalog. Preveri odtisa še tik pred uskladitvijo. Ne izberi glavne tablice samodejno. Preizkusi obe smeri, sočasnost, izpad omrežja, ponovni zagon in preklic. Isti kontakt naj prejme samo podatke svoje vloge. Preizkusi več naprav, brez podvojenih dogodkov, statistike ali pošte.

| Vrstni red | Naprava | Namen | Poseben pogoj | Stanje |
|---:|---|---|---|---|
| 1 | SM-X306B | Pacientova testna tablica | Najprej preizkusi ločen profil in vrnitev na mrežo. | HOLD |
| 2 | VOG-L29 | Prvi telefon kontakta | Ohrani obstoječo povezavo in preveri sprejem iz ozadja. | HOLD |
| 3 | SM-T575 | Druga naprava istega pacienta | Ohrani lastno identiteto in preveri lastniški dostop ter obe smeri klicev. | HOLD |
| 4 | Xiaomi 11T Pro | Drugi telefon istega kontakta | [Oddaljeni postopek 868](REMOTE_868.md). Brez USB ali ADB. Če ni preverjenega izvoza in povrnitve, ostane HOLD. | HOLD |

## Zasebno preverjanje dokazil

Uporabljaj neodvisno potrjene odtise in orodja. Naslednje ukaze sme izvesti le pooblaščeni pregledovalec v varnem okolju. Vhodi so poti ali javni odtisi. Noben ukaz ne podpisuje, odklepa ali namešča.

```sh
python3 tools/verify_private_candidate.py --candidate 1098 \
  --tools "$ANDROID_BUILD_TOOLS" --commit "$REVIEWED_SOURCE" \
  --staged "$STAGED" --staged-sha256 "$INSPECTED_HASH" --staging-cert "$ISOLATED_CERT" \
  --signed "$REGULAR" --expected-cert "$CONFIRMED_CERT" \
  --installed "$ORIGINAL" --recovery "$RECOVERY" --recovery-sha256 "$RECOVERY_HASH"
python3 tools/check_beta_evidence.py --candidate 1098 devices "$INDEPENDENT_APPROVAL" "$PRIVATE_ROOT"
python3 tools/check_beta_evidence.py matrix "$MEASUREMENT_RULES" "$MEASUREMENTS"
```

Pod mapo vsake naprave hraniti `package.json` iz prvega ukaza, preverjeno poročilo o kopiji `result.json`, arhiv in neodvisni zapis vaje `rehearsal.json`. [Oblika vhodov s sintetičnimi podatki](../tests/beta-s0/test_beta_evidence.py) ni dovoljenje za uporabo. Odtise dokazil naj potrdi druga pooblaščena oseba zunaj iste mape. Zgoščene vrednosti in logične trditve same ne dokazujejo dejanskega preizkusa. Vhodov ali potrdil ne dodaj v Git.

Za AI20 zagotovi 16 ločenih nizov za štiri naprave, dva jezika in dva vira z vnaprej potrjenimi omejitvami in najmanj 20 meritvami na niz. Izmeri mediano, P95, vrh pomnilnika in porabo energije pri primerljivem bremenu. Manjkajočih nizov ne dopolnjuj s povprečjem drugih naprav. Dovoljenja za mikrofon, kamero in neobvezne ponudnike ostanejo neodvisna.

[Podrobni scenariji prvotnih 60](BETA_1_PHYSICAL_CHECKLIST.md) ostanejo veljavni. V zasebni kopiji preglednice 88 vrstic beleži natančno napravo in artefakt, odobreno vlogo, izid, dokaz, razlog neuporabe, odpravo in ponovni preizkus. Vse štiri naprave naj imajo ločen rezultat za vsak ustrezni scenarij. Označitev neustrezne vloge zahteva obrazložitev in preverjeno zavrnitev dostopa. S0.8 obravnavaj zadnji, po preostalih 87 zahtevah in ločeni potrditvi uporabnika.
