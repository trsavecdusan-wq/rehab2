# P-005 · predaja 26. 12. 2026

Delovna veja `codex/p005-communicator` iz `bf066174`. Odpri [nalogo](https://github.com/trsavecdusan-wq/rehab2/pull/6#issuecomment-8099324138) in [popravek POMOČ](https://github.com/trsavecdusan-wq/rehab2/pull/6#issuecomment-8099424235). Pred delom preberi AGENTS.md in SKUPNI_NACRT.md. Gradnje in testi samo na GitHubu. Ne podpisuj, ne objavljaj in ne nameščaj brez izrecne odobritve.

## Trenutno stanje · zasebna nadgradnja po P-005

- P-001 je ustavljena. Lastnik je preklical trajno dovoljenje za `com.rehab2.test`. Po ločeni potrditvi je bil TEST odstranjen s SM-X306B. Ne gradi, nameščaj ali nadgrajuj ga več. Ostane samo `com.rehab2` s številčenjem 1.2.x.
- Prva zasebna nadgradnja brez USB je dovoljena za pripravo samo za SM-X306B iz 1.2.1108 / 11296. Uporabi docs/PRIVATE_OTA_F1.md in posamezno dodelitev po preverjeni identiteti naprave. Javni OTA ostane nespremenjen. SM-T575 in telefon ostaneta brez posegov in z dosedanjimi pravili.
- Na SM-X306B so manjši popravki lahko brez sveže kopije prek USB samo ob nespremenjeni obliki podatkov, obstoječi preverjeni kopiji in ustrezni povratni različici za točen izvor. Ohraniti je treba ikone, slike, stike, nastavitve in PIN. Za povrnitev zahtevaj ločeno dovoljenje.
- Preizkusi samo z izmišljenimi podatki na GitHubu. Pred spremembo živega strežnika se ustavi, opiši spremembo, vpliv na klice in potrebna dejanja lastnika. Ne zahtevaj ključev, žetonov ali gesel v pogovoru.
- Pred zaščitenim podpisom na GitHubu počakaj na dodatne pripombe lastnika. Ena lastnikova potrditev na različico v zaščitenem okolju. Namestitev potrdi lastnik na tablici. Brez javne objave.

SM-X306B ima potrjen izvor 11296 in preverjeno šifrirano kopijo po nadgradnji. Dosedanja povratna 11297 je za drug prehod. Pripravljamo 11298 in 11299 iz 9e407100. Zadnji uspešni fizični preizkus je zagon 11296, 25 slik in primerjava nastavitev ter stikov. Odtis REHAB-a je tudi po odstranitvi TEST-a ostal enak. Razvojna veja je `codex/private-ota-1110`. Naslednji korak je pregled sintetičnih preizkusov, nato počakaj na pripombe. Spodnji zapisi P-001 in starejši USB postopki so zgodovina, brez dovoljenja za izvedbo.

## Izvedeno in odprto

- A · 1534a04e. Izbira spletnega ali lokalnega glasu, vzorec in hitrost, ura SL/UK, dnevnik v ozadju in postavitev na sličico. Zadnja zapisa iz kopij sta iz 11280, na SM-X306B coral, na SM-T575 marin, oba iz predpomnilnika pri 0,88. ART na X306B speed-profile, na T575 verify. Manjkajo zvočna meritev, p95 in svež zapis govora 11294.
- B · 437899db. Stalna geometrija in radio, POMOČ nad hitrostjo, številka na KLICI. Obe tablici 1200 × 1920 pri 320 dpi. Preveri še ožji telefon in povečano pisavo.
- C · aa05170c. Enotna vrnitev, TV, galerija, stiki in dovoljene aplikacije. Premor tujega predvajalnika je zahteva brez zagotovila. Preveri prijavo in prekrivanje na fizični napravi šele po odobritvi.
- D · cb28db8c. Učenje po dotiku, dve izbiri, rešitev brez kazni, privzeto pet minut. Obstoječe trajanje ostane. Preveri časovno omejitev, klic in izhod.
- Zadnji uspešni korak je prevajanje Android A in B (51985924839 in 51986102276). Prvi skupni pregled 51986620629 je odkril izgubljen dostop do oddelka. Vrnjen je kot kontakt, besedila so v obeh jezikovnih paketih. Zapis dostopov do nastavitev vključuje dve branji in dva zapisa izbire glasu.
- Naslednji korak je kontrola najnovejšega Android Build and Release, potem zasebna sintetična gradnja in emulator iz istega commita. Prvi poskus 51986711741 je iz cb28db8c in ni kandidat za podpis po spremembah. Preveri obe poti na sintetičnem profilu, izvor → 11296 → ustrezni 11297. Loči datoteki po izvoru, saj imata enako kodo. V matriki je 21297 samo oznaka opravila za povrnitev na 1106.

**Nadaljevanje po fdf61fb9.** Prevajanje vseh štirih delov je uspelo v opravilu 160736204798. Zasebna gradnja povratne vsebine 1092 je uspela v 160735330609. Skupni pregled po popravku oddelka teče v 51987572984. V nastavitvah je zdaj prikazan izbran glas naprave. Naslednji korak je gradnja tega popravka in ločena preizkusa povrnitve.

**Stanje po 4f0356df.** Obe povratni gradnji sta uspeli v zasebnem opravilu 51986711741. Datoteki za 11297 se razlikujeta po vsebini. V repozitoriju novarehab-trial veja codex/p005-build-2 gradi 11296 in kontrolni izvor 11280 v opravilu 51987832398. Prejšnji javni pregled je zahteval uskladitev kopij SL/UK za strežnik. V tem koraku sta kopiji usklajeni in Androidovi viri nespremenjeni. Naslednje preverjanje zajema zaščiteni emulator, povrnitvi in posnetke.

**Pregled po 34e64318.** V zasebnem opravilu 160739817903 je uspelo 2.880 primerov ure in 30 preverjanj izračuna hitrosti. Prvi zajem ni prevedel orodja Screens.java. Popravek razredne poti je v codex/p005-screen-2 (51988341701). To so vmesni posnetki. Nova tipka KLICI nadomešča besedilo VIDEO za stike, stari mesti help in pomoc se skrijeta samo med prikazom, brez preureditve kataloga. Naslednji korak je končna ponovitev gradnje in emulatorja iz novega izvora.

**Po 60d59c40.** GitHub 51987918198 je uspešno zaključil vse preglede in prevajanje. Po pregledu drugega govornega izbirnika sta še v osebnih nastavitvah ločena lokalni in spletni glas ter takojšnji vzorec. Ogledalo se odpira čez celotno vsebino. Osveži končno gradnjo in vse posnetke, saj se je Androidova koda spremenila.

**Vmesna preizkusa 51988341701 sta uspela.** Na začasnih podpisih sta preverjeni obe poti od izvora skozi 11296 do 11297, vključno s sintetično sliko, identiteto, postavitvijo in povezavo. 34 posnetkov je pokazalo odrezano uro na ozkem zaslonu, podvojen prikaz pri nedostopnem govoru ter glavo in nogo v ogledalu. Popravki so v tej reviziji. Za končno oceno ponovi preizkusa z zadnjim APK-jem. Starejših preizkusnih datotek ne podpisuj.

**PR #7 je združen v 7f3131fb.** Pregledan je bil e009a391. Obe prejšnji napaki sta bili kopiji prevodov, prevajanje je uspelo. Popravki pregleda 8099880777 vključujejo nadomestni glas istega jezika in shranjen zvok, nepremično tipko 84 dp s 16 sp, največ dve vrstici podlage, polnoč ter začetek odštevanja šele po omogočenih slikah. Zadnji uspešni preizkus pred združitvijo je 51988341701. Izveden je tools/sync-localization.py. Na GitHubu preveri skladnost, obe poti in posnetke iz združene kode. Opravilo 51989246069 je pred združitvijo, ne podpisuj njegovih datotek. Premor tujega predvajalnika ne potrjuje sprostitve pomnilnika.

**Po združitvi · veljavno za kodo 9e407100.** [Preverjanje in prevajanje](https://github.com/trsavecdusan-wq/rehab2/actions/runs/51989681001) sta uspela. Zasebna gradnja [51989754755](https://github.com/trsavecdusan-wq/novarehab-trial/actions/runs/51989754755) uporablja potek 6a3deb64 na codex/p005-build-5. Dodatni preizkus 51991122589 uporablja isti vhod. Rezultati so spodaj.

| Vhod za pregled | SHA-256 pred zaščitenim podpisom |
| --- | --- |
| 1.2.1108 / 11296 | `5e19d4a670ed3006a507398516951864eaeeff561b5e3e31a57f16803671d0dc` |
| 11280 → povrnitev 1.2.1092 / 11297 | `afa67c6f31e32f972abe08c224bfac198f04a3d5f25f53ee0f78ead85d4e8cb8` |
| 11294 → povrnitev 1.2.1106 / 11297 | `c1b4813325b8bdf356944add1040249571e2f3dd7ccad7545b166d50cd4d45a9` |

Začasni preizkusni podpisi niso primerni za naprave. V obeh arhivih `P005-STAGE-FROM-<izvor>` primerjaj odtisa datotek reviewed.apk in reviewed-recovery.apk z vrsticama za ustrezen izvor. Ob izteku hrambe ali razliki ponovi gradnjo, preizkuse in odobritev za nove odtise.

## Zadnje preverjanje in naslednji korak

Za Androidovo kodo 9e407100 sta uspeli obe poti 11280 → 11296 → 11297 (1092) in 11294 → 11296 → 11297 (1106). [GitHub 51989754755](https://github.com/trsavecdusan-wq/novarehab-trial/actions/runs/51989754755) je preveril zagon, identiteto namestitve, kontrolne podatke, sliko, postavitev, povezavo, sintetično šifrirano kopijo in nespremenjeno vsebino ob začasnem testnem podpisu. Uspelo je 2.880 primerov ure in 30 izračunov hitrosti. [GitHub 51991122589](https://github.com/trsavecdusan-wq/novarehab-trial/actions/runs/51991122589) je na obeh poteh potrdil nadaljevanje po enem preskoku brez napake, 28 px na treh straneh radia ter vrnitev po dotiku 1.300 ms s premikom 55 dp. Iz zaslonskih arhivov prvega postopka vzemi vseh 36 slik in iz drugega po šest dodatnih za vsak jezik (radio, gallery, external). Hramba slik je 10 dni, parov APK 14 dni.

| Emulator Android 14 | dotik mediana / p95 v ms | stran mediana / p95 v ms |
| --- | --- | --- |
| 11280 | 288 / 674 | 424 / 464 |
| 11296 po 11280 | 203 / 270 | 502 / 557 |
| 11294 | 220 / 585 | 397 / 416 |
| 11296 po 11294 | 171 / 297 | 432 / 454 |

Meritev do naslednjega onPreDraw po programskem dogodku, 20 vzorcev na polje razen 18 pri starih dotikih. Cilja 100 in 200 ms sta presežena. Naslednji razvojni korak je profiliranje menjave strani, predvsem vezave slik in merjenja napisov. Ob popravku ponovi oba preizkusa in zamenjaj odtise. Brez nove odobritve ni zaščitenega podpisa ali namestitve.

Odprto ostaja poslušanje glasov, hitrost in zakasnitev govora na napravah. Emulator brez govornega vira je pokazal opozorilo POMOČ. Sintetični profil nima stikov, aplikacij, glasbe ali prave kamere, igre in risanje so izključeni, učne besede ostajajo slovenske tudi ob ukrajinskem vmesniku. Prekrivanje je preverjeno nad testno dejavnostjo, ne v prijavljenem YouTubu ali Netflixu. Premor in sprostitev pomnilnika nista potrjena. Dejanski PIN in osebni podatki niso bili predmet poskusov.

## Zadnje stanje pred namestitvijo 1108

[Zaščiteni podpis](https://github.com/trsavecdusan-wq/rehab2/actions/runs/51994124298) je uspel samo za 11296, 11297 z vsebino 1106 za izvor 11294 ter bralnik. Zasebni osnutek v novarehab-trial je `private-11296-11297-reader-from-11294`. Preverjeni so vsebina, zgodovinski certifikat in vezava bralnika na podpisani APK. Končni SHA-256 za datoteke v build/p005-signed94 prvotnega delovnega prostora so spodaj.

- backup-reader.apk · `e182c33d904d9546067d75a54f430c0bc512e931e4200cbecd4f1072724580ce`
- recovery-only.apk · `6d4386749a02c6eebae6c1e87b9f08b74ef20675bd63c117c7ebf8ea9c69aa3c`
- rehab-release.apk · `b68879e2cc626cb3839cd951f6b5a636d636005f71f2ccf73f74dde5c8a610bb`

SM-X306B je ostal na 1.2.1106 / 11294 z enakim odtisom. Sveža šifrirana kopija v build/p005/build/private-backups prvotnega delovnega prostora ima 2.902 datoteki in je prestala preverjanje celotnega toka. Začasni bralnik je odstranjen. Druge naprave so nespremenjene. Pred nadgradnjo počakaj na ločeno odobritev za SM-X306B in preveri svežino kopije. [Pripombe za naslednjo različico](https://github.com/trsavecdusan-wq/rehab2/pull/6#issuecomment-8100636379) ne spreminjajo podpisane gradnje.

**P-005 · končana nadgradnja SM-X306B.** Po lastnikovi potrditvi je 1.2.1108 / 11296 nameščena na mestu. Enak prvotni čas namestitve in preverjen SHA-256. Dva uspešna zagona. Glavna mreža prikazuje 25 slik in 25 napisov. Tik pred nadgradnjo in po njej sta preverjeni šifrirani kopiji s po 2.902 datotekama. Ujemajo se vse datoteke ikon (1.010), slike (1.085), govor, katalog, stiki in stanje klicev. Spremenjeni so manifest kopije in štirje sprotni vnosi razdalje in GPS. Bralnik je odstranjen. SM-T575 in telefon sta nespremenjena. Prejšnje odobritve ni mogoče uporabiti za naslednjo nadgradnjo pravega REHAB-a.

**P-001 · začetek ločene aplikacije.** Lastnik je trajno dovolil namestitve in nadgradnje izključno paketa `com.rehab2.test` na SM-X306B. Za druge naprave in `com.rehab2` ni spremembe. Zasebni [izvor TEST](https://github.com/trsavecdusan-wq/novarehab-trial/tree/codex/rehab-test) uporablja osnovo 9e407100. Spremembe v offline/variant.py in .github/workflows/rehab-test.yml samodejno gradijo in podpišejo samo TEST. Prvi postopek je bil preklican zaradi nalaganja prevodov iz napačnega paketa. Popravek uporablja lasten kontekst. GitHub loči gradnjo brez poverilnic in podpis s stalnim testnim certifikatom. Nikoli ne zamenjaj testnega ključa, ne uporabljaj produkcijskega. Za ponovitev sprejemnega preizkusa v .github/workflows/test-offline.yml posodobi identifikator postopka in SHA izvorne veje. Pred namestitvijo preveri paket, odtis, certifikat in rezultat emulatorja.

## USB po ločeni odobritvi

SM-X306B ima 1.2.1106 / 11294. SM-T575 in VOG-L29 imata 1.2.1092 / 11280. Trenutno ni odobritve za nobeno namestitev. Skrbniški PIN ostane nespremenjen. Izvorne kopije so lokalno v ignorirani mapi build/p004-r2/build/private-backups prvotnega delovnega prostora. Ne prenašaj jih, ne izpisuj njihove vsebine in ne dodajaj v Git.

V PowerShell 7.4+ iz korena veje. Pred uporabo pripravi preverjene podpisane datoteke in neodvisno potrjene SHA-256 v spremenljivkah spodaj. Bralnik mora vsebovati natančno podpisani ciljni APK. Bralnik 1106 ni bralnik 1108. Preveri različico, prosti prostor, certifikate, ustrezno povratno pot ter dovoljenje za začasno namestitev in odstranitev samo bralnika. Prekini ob kakršnemkoli odstopanju.

```powershell
$ErrorActionPreference='Stop'
$adb="$env:LOCALAPPDATA/Android/Sdk/platform-tools/adb.exe"
$model='SM-X306B'
$usbModel=$model.Replace('-','_')
$rows=@(& $adb devices -l | Where-Object {$_ -match "^\S+\s+device\s+.*model:$usbModel\s"})
if($rows.Count -ne 1){throw 'USB'}
$device=($rows[0] -split '\s+')[0]
if((& $adb -s $device shell getprop ro.product.model).Trim() -cne $model){throw 'Model'}
& $adb -s $device shell dumpsys package com.rehab2 | Select-String 'versionName=|versionCode=|firstInstallTime='
& $adb -s $device shell df -k /data
if((Get-FileHash $apk).Hash -ne $approvedHash -or (Get-FileHash $reader).Hash -ne $readerHash){throw 'SHA-256'}
& ./tools/Invoke-RehabColdBackup.ps1 -Serial $device -Adb $adb -ReaderApk $reader -ReaderHash $readerHash -CandidateHash $approvedHash
# $backupId je GUID mape pravkar izdelane kopije. Preveri v istem računu Windows.
& ./tools/Test-P005Escrow.ps1 -BackupId $backupId
```

Potrdi rezultat VERIFIED, izvor, svežino, odstranitev bralnika in nespremenjene podatke. Ob spremembah ponovi kopijo. Test-P005Escrow uporablja obstoječ preverjen predpomnilnik brez lokalnega prevajanja. Če ga ni, ustavi postopek.

Šele po izrecni potrditvi lastnika za ta model, natančno različico 11296 in odtis. Nikoli ne uporabi te poti za povrnitev.

```powershell
if($approvedModel -cne $model -or $approvedCode -ne 11296 -or (Get-FileHash $apk).Hash -ne $approvedHash){throw 'Approval'}
if((& $adb -s $device shell getprop ro.product.model).Trim() -cne $model){throw 'Model'}
& $adb -s $device install -r $apk
if($LASTEXITCODE){throw 'Namestitev'}
& $adb -s $device shell dumpsys package com.rehab2 | Select-String 'versionName=|versionCode=|firstInstallTime='
& $adb -s $device shell am start -W -n com.rehab2/.MainActivity
```

Preveri nameščeni SHA-256, podpis, zagon, mrežo, slike, nastavitve in povezave. Ob izgubi ali neuspelem zagonu ustavi in obvesti lastnika. Ne odstrani REHAB-a, ne briši podatkov, ne zakleni zaslona in ne spreminjaj povezav. Za povrnitev je potrebna ločena odobritev.
