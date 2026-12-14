# BETA 1 – dejanska uporabnost, 14. 12. 2026

## SM-X306B: GLASBA in vhodni dogodki

Dejansko nameščeno: **1.2.1028 / 11216**, ne 1072. Prvi zajem pokaže
`MusicActivity`. Sistemski dnevnik zabeleži ponovljene vstope iz REHAB,
tehnični dnevnik pa `NAV music_radio`, torej vhod prek ploščice MP3.
Aktivnega instrumentacijskega testa ali računalniškega pošiljatelja dotikov
ob pregledu ni bilo. Preverjeni ADB-monitor pošilja samo bralne ukaze.

Desetsekundni bralni zajem `sec_touchscreen` vrne 9.596 dogodkov, med njimi
61 koncev sledilnih identifikatorjev in več sočasnih kontaktov. To so dogodki
vhodnega gonilnika, ne dokaz uporabnikovih dotikov. Uporabnik potrjuje, da
se tablice nihče ne dotika. Natančen električni/mehanski vzrok še NI dokazan.
Samodejnega odpiranja GLASBE ne razglasimo za odpravljeno.

Uporabnik po enominutnem odklopu USB potrdi normalno delovanje; ob ponovnem
priklopu se zaslon ni sam prižgal. Kasnejši dnevnik ob 15:06:32 znova pokaže
`NAV music_radio`. Brez usklajenega časa odklopa to ni dokaz dogodka med
odklopljenim kablom. ADB-zajem ostane lokalen, brez vsebin pogovorov.

Glavna mreža je prikazana in slikovno preverjena. Lokalni dokazi:
`build/priority-device-review/current.png`, `home-observed.png`,
`main-before-tap.png`, `navigation-before.txt`, `touchscreen-10s.txt`.
Osebnih fotografij in zajemov ne objavljamo v repozitoriju.

1074 doda fiksno tehnično diagnostiko izvora zadnjega vhoda (naprava,
vbrizgani dogodek, tipka ali brez), starosti dogodka in števila kontaktov
pri odprtju GLASBE. Ne zapisuje koordinat, imen ikon ali vsebine govora.
Zgolj fizični vir dogodka ne razlikuje uporabnika od napačnega zaznavanja
zaslona. Obstoječe poti v GLASBO in uporaben dotik ostanejo.

## Prebujanje

Obstoječi `PowerRecovery` preveri samo aplikacijsko uspavanje ali kiosk/home;
ne preveri vključene nastavitve `keep_screen_on_while_charging`. Zato običajen
sistemski izklop zaslona brez kioska ne zahteva prebujanja ob priklopu.
1074 upošteva tudi to obstoječo nastavitev, brez spremembe časa uspavanja,
PIN-a ali sistemske zaščite. Sogovornikov telefon je iz te nove poti izključen.
17 ciljnih preverjanj politike/varne diagnostike PASS; dejanski ponovni
priklop po namestitvi ostaja NOT_TESTED.

## Varnostna kopija

1072: podpisana gradnja 49302067009 in emulator 49302170637 SUCCESS;
SHA-256 `5f1f1a61f25b2e0318a1f98cde840638bfd89a20b95b8ceca14fee39eedec28f`.
Certifikat APK in začasnega bralnika je obstoječi. Ciljna kopija/obnova in
zaščita slik sta preverjeni v izoliranem UID na SM-X306B in VOG-L29.
Ne gre za pacientov vizualni sprejem.

**VOG-L29: VERIFIED šifrirana dejanska kopija** iz različice s kodo 11120:
1.020 datotek, 179.624.636 bajtov. Arhiv je neodvisno dešifriran, preverjen
po hashih in pripravljen za obnovo v zasebnem začasnem prostoru; nato je
prenesen na računalnik in njegov hash ponovno primerjan. Ključ je zaščiten
z DPAPI in zasebnim ACL. Pravi profil ni obnovljen ali nadgrajen.

SM-X306B: edini preostali zavrnjeni koren je `files/rList`, 149 bajtov,
oznaka Java serializacije. Izvor ni dokazan; podatka ne deserializiramo in
ne izključimo. 1074 ohrani točno ta omejen običajen zapis v šifriranem arhivu;
priprava obnove ga prenese v `NovaRehab2/recovery-retained`, izven aktivne
runtime poti. Ista politika ohrani opaženi `external-0/check852-ui.xml` na
prvi tablici. Druge nepoznane poti, imeniki namesto datotek, preveliki zapisi
in povezave ostanejo zavrnjeni. Celovit arhiv in izvirniki ostanejo ohranjeni.
Novi fizični preverjanji in kopiji obeh tablic še sledita.

## Sprejemni kriteriji odprtih težav

| Težava | Sprejemni kriterij | Trenutno |
|---|---|---|
| Neželen vstop v GLASBO | Mreža ostane brez dotikov v ospredju, primerjava USB/baterija in vhodov | PARTIAL |
| Prebujanje | Dejansko prižiganje ob priklopu; izklop po nastavljenem času po odklopu | NOT_TESTED po popravku |
| Kopije | Preverjen šifriran arhiv vsake naprave; ohranitev nepoznanih izvirnikov | Telefon VERIFIED, tablici PARTIAL |
| Glavna mreža | Fizični zajem, 25 nespremenjenih položajev, podikone, govor in vrnitev | Glavna mreža, BOLI ME/OKO/UHO in NE VERIFIED; kakovost govora NOT_TESTED |
| Nova zbirka v komunikatorju | Pregledane A/B slike v nadzorovanem profilu, osebne slike prednostno, povrnitev | NOT_TESTED; ločeni pregledovalnik ne zadostuje |
| Nadgradnja treh naprav | Kopija, podpis, ohranitev profila in fizični sprejem na drugi tablici pred ostalima | NOT_TESTED |

Javni OTA ostaja nespremenjen. Vsak avtomatiziran test se mora končati z
vrnitvijo na glavni zaslon in preverjanjem dejanske aktivnosti; sam ukaz
`am start` brez preverjanja ni dokaz končnega prikaza.
