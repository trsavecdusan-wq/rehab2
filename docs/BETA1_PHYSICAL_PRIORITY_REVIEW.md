# BETA 1 – dejanska uporabnost, 14. 12. 2026

## Aktualno: 1076 in izbirni rezervni pas

SM-X306B je nadgrajena na **1.2.1076 / 11264**, iz preverjene 1074, z istim
certifikatom in brez brisanja podatkov. CI 49319376517 SUCCESS, izvor
`fa2a2394027e39c1a78e9397b5350799afff70b3`; SHA-256 APK
`438099fcf4bacfd81a9194dd2049aba5b143e67336f568dbbb1bb7bcd3e9096a`.

Na uporabnikovo izrecno zahtevo je zgornji rdeči POMOČ / NUJNO izbiren,
privzeto skrit. Nastavitev je po pacientovem UUID, ne zamenjava prve vrste ikon.
V zaščitenem prikazu osebnih slik je stikalo »PRIKAŽI ZGORNJI PAS POMOČ / NUJNO«.
Poškodovana nastavitev vrne viden pas. Preostali dostopi do pomoči so nespremenjeni.

VERIFIED na fizični SM-X306B: glavna mreža brez pasu, primerjava vseh 25
napisov in vrstnega reda pred/po, osebne fotografije v zajemu, BOLI ME odpre
telesne podikone z OKO/UHO, NE vrne DOM, ponovni zagon procesa ohrani skriti
pas in vseh 25 položajev. Prvi zajem med zagonom še ni imel dostopnega drevesa
pogledov; preverjanje je ponovljeno po prikazu mreže. Lokalni dokazi
`1076-home.png`, `1076-pain.png`, `1076-return.xml`, `1076-restart.png` in XML
so v `build/priority-device-review/`, brez javne objave osebnih slik.

Po 15 ciljnih regresij PASS na SM-X306B in VOG-L29, točno podpisani razredi
kandidata v izoliranem testnem UID. Obravnavajo predlog slik ter privzeti prikaz,
vklop/izklop, ločenost profilov, zavrnitev napačnega profila in poškodovano
nastavitev. Fizična uporaba stikala še NOT_TESTED: skrbniška inicializacija
zahteva uporabnikovo Androidovo potrditev lastništva, zaščita ni obita.

Govorna pot BOLI ME zabeleži `playerStartMs=1200` in napredovanje posnetka
(`firstPositionMs=1468`, položaj 188 ms). To je ena tehnična meritev med UI
preizkusom, ne akustična meritev ali P95. Kakovost govora ostaja NOT_TESTED.
Po testiranju je glavna mreža odprta. Soča v pravem komunikatorju še ni
aktivirana; telefon/prva tablica in javni OTA niso nadgrajeni.

Spodaj ostaja zgodovina diagnoze in preverjenih kopij.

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

### Dopolnitev 1074, 14. december

Podpisani Android CI 49307813405 SUCCESS po ponovitvi samo debug opravila,
ki ni moglo prenesti Maven odvisnosti. APK 1.2.1074 / 11262 ima SHA-256
`09b3ec6759c80847eed721a72bcd2fad9b6b2122160c09440ce98d6d5f82b21e`;
APK in bralnik imata obstoječi certifikat. SM-X306B in VOG-L29 uspešno
izvedeta vsaka 636 ciljnih preverjanj kopije/priprave obnove in 62 ločenih
preverjanj učnih statistik (sočasni vpisi, poškodba, menjava pacienta).

Emulator 49307950139: dejanski bralnik vrne VERIFIED_ENCRYPTED_BACKUP,
neodvisni hash in ohranitev sintetične identitete/kontakta/datoteke/govornih
poverilnic uspejo; nadgradnja doseže glavno mrežo. Celotni tek je FAILED_TEST:
zaključni izolirani test ne more brati dodatne kopije APK na zunanjem pomnilniku
(`CANDIDATE_PATH`, SELinux `getattr` denied). Testni popravek uporabi dejansko
nameščeni APK z istim obveznim SHA-256 in certifikatom; ne znižuje dovoljenj.
Podpisanega izdelka zaradi tega ne gradimo ponovno.

**SM-X306B: VERIFIED dejanska šifrirana kopija** iz kode 11216, 2.060 datotek,
628.497.619 bajtov. Overjeno razširjanje, primerjava celotnega drevesa in priprava
obnove uspejo; preneseni arhiv se ujema po hashu. Ključ ostaja DPAPI-zaščiten
v zasebni lokalni mapi. Izvirni profil ni obnovljen.

**SM-T575: VERIFIED dejanska šifrirana kopija** iz kode 11120, 2.281 datotek,
539.379.885 bajtov. Isti bralni postopek preveri arhiv in pripravo obnove;
prenesenih 539.770.636 bajtov se ujema po hashu. Ključ je zaščiten z DPAPI.
S tem so preverjene kopije vseh treh naprav. To ni potrditev žive obnove
na napravi ali dokončanja vseh meril S0.

Po priklopu je bila GLASBA ponovno opažena. Dejanski pritisk KOMUNIKATOR jo
vrne na glavno mrežo (`main-rechecked-2.png`); sam `am start` v prejšnjem
poskusu ni zadoščal. Tega ne označujemo kot odpravljeno napako vhodnih dogodkov.

| Težava | Sprejemni kriterij | Trenutno |
|---|---|---|
| Neželen vstop v GLASBO | Mreža ostane brez dotikov v ospredju, primerjava USB/baterija in vhodov | PARTIAL |
| Prebujanje | Dejansko prižiganje ob priklopu; izklop po nastavljenem času po odklopu | USB prebujanje VERIFIED na 1074, potrdil uporabnik; čas ugašanja še NOT_TESTED |
| Kopije | Preverjen šifriran arhiv vsake naprave; ohranitev nepoznanih izvirnikov | Vse tri naprave VERIFIED; živa obnova še NOT_TESTED |
| Glavna mreža | Fizični zajem, 25 nespremenjenih položajev, podikone, govor in vrnitev | Glavna mreža, BOLI ME/OKO/UHO in NE VERIFIED; kakovost govora NOT_TESTED |
| Nova zbirka v komunikatorju | Pregledane A/B slike v nadzorovanem profilu, osebne slike prednostno, povrnitev | NOT_TESTED; ločeni pregledovalnik ne zadostuje |
| Nadgradnja treh naprav | Kopija, podpis, ohranitev profila in fizični sprejem na drugi tablici pred ostalima | SM-X306B 1074 VERIFIED; drugi dve še nista nadgrajeni |

Po nadgradnji SM-X306B je ponovljena overjena šifrirana kopija. Lokalna bralna
primerjava preveri AES-GCM zapise, končni prstni odtis in hash vsake datoteke;
dešifrirane pacientove datoteke niso zapisane na računalnik. Oba arhiva vsebujeta
2.135 vnosov, brez novih/manjkajočih. Vsi izvorni pacientovi in govorni podatki
so bajtno enaki. Razlikujeta se `snapshot.json` (različica) in `preferences.json`:
spremenjenih šest vrednosti zvočne diagnostike in trenutnega GPS, brez drugih
sprememb nastavitev. Ciljni emulator 49313474160 je SUCCESS.

Javni OTA ostaja nespremenjen. Vsak avtomatiziran test se mora končati z
vrnitvijo na glavni zaslon in preverjanjem dejanske aktivnosti; sam ukaz
`am start` brez preverjanja ni dokaz končnega prikaza.
