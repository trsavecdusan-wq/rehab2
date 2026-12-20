# Razširitev NovaRehab po kandidatu 1094

Povezani del [trajnega registra](FEATURE_REGISTER.md). Osnovnih 60 zahtev in njihov sprejem ostaneta ločena od spodnjih nalog. Oznaka DELNO vključuje programski del v izolaciji. Dokaz storitve, fizično preverjanje in potrditev uporabnika se vodijo ločeno. Nobena razširitev še ni sprejeta za uporabo.

| ID | Zahteva | Stanje | Merilo sprejema |
|---|---|---|---|
| ROLE01 | Vloge v enem APK | DELNO | Odobrena vloga in izbrani profil omejita dejanja na strežniku in prikaz. Menjava naprave ne poveča pravic. |
| ROLE02 | Pacient na telefonu ali tablici | NAROČENO | Isti profil v ozkem in širokem prikazu. Brez premika mest ali prekrivanja tipk. |
| ROLE03 | Ločeni profili | DELNO | Ob menjavi profila ni ostankov predlogov, pomnilnika AI, medijev ali dovoljenj drugega pacienta. |
| DEV01 | Več odobrenih naprav | DELNO | Več kot 12 članov. Lastni identifikatorji, brez skupnega ključa naprave ali omejitve po številu. |
| DEV02 | Življenjski cikel naprave | DELNO | Poimenuj, dodaj, zamenjaj in prekliči posamezno napravo. Ostale obdržijo stanje in pravice. |
| DEV03 | Več telefonov istega kontakta | DELNO | Ločeni poverilnici, isto razmerje, prvi sprejem zmaga v obe smeri. Pozni odgovori ne prekinejo zveze. |
| DEV04 | Četrta naprava in obnova | NAROČENO | Remote Xiaomi 11T Pro Android 14 od 868. Brez USB, potrjena kopija, obnovitev, podpis, podatki in povrnitev. |
| DEV05 | Uskladitev odobrenih naprav | NAROČENO | Šifriranje, izpad, sočasnost in obnovitev po SYNC01–06 na štirih napravah. Telefon ne dobi celotnega profila. |
| SET01 | Nov profil brez osebnih podatkov | DELNO | Čist splošni katalog, brez zasebnih podatkov. Prekinitev čarovnika ne prepiše starih profilov. |
| SET02 | Čarovnik za priključitev | DELNO | Povezava in QR uporabita isto enkratno pot s preverjanjem izvora, poteka, dodatne naprave in vloge. |
| SET03 | Individualna nastavitev | DELNO | Potrjen ločen jezik prikaza in govora, mreža, slike, sposobnosti in veljaven skrbniški dostop. |
| SET04 | Več profilov na napravi | DELNO | Uporabnik varno menja le svoje paciente. En kontakt lahko sodeluje z več pacienti. |
| DIST01 | Stalna spletna stran | NAROČENO | Samo odobren podpisan redni APK, preverjen odtis in datoteka. Brez samodejne namestitve ali objave. |
| DIST02 | Zasebna koda in Google Play | NAROČENO | Ločene pravice za kodo in izid, kontinuiteta podpisa in preizkus prehoda iz zasebne namestitve. |
| LIC01 | Pravice na profil | DELNO | DEMO, BASIC, PRO in PROFESSIONAL. Ena pravica za odobrene naprave pacienta. Vloge so ločene od paketa. |
| LIC02 | Brezplačna in trajna pravica | DELNO | Povabljeni kontakt ima osnovni dostop brez plačila. Individualna trajna izjema samo za preverjeni ID in brez osebnega imena v kodi. |
| LIC03 | Nedotakljiva osnova | DELNO | Tudi ob izteku ali izpadu ostanejo komunikacija, nujne funkcije in lastni podatki. Odjemalec si ne more sam podeliti pravic. |
| LIC04 | Izvor in licenčni pregled | NAROČENO | Za vsak vir evidenca dovoljenj za delo, prilagajanje, redistribucijo, atribucijo in trženje. Nejasno ostane zadržano. |
| ORG01 | Ustanove in oddelki | DELNO | Ločene ustanove, oddelki, sobe, naprave in pacienti. Dve pooblaščeni tablici vidita isti seznam brez vnaprejšnje omejitve števila pacientov. |
| ORG02 | Osebje in dostop | DELNO | Identiteta zaposlenega je ločena od naprave. Izmena, omejeno nadomeščanje in takojšen preklic na vseh odjemalcih. |
| ORG03 | Skupni kontakt osebja | DELNO | Pacient pošlje slikovno zahtevo ali kliče svoj oddelek. Prepoved medoddelčnega razkritja. |
| DESK01 | Prevzem in vzporednost | DELNO | Vse proste dosegljive naprave zazvonijo. En prevzem, sočasni ločeni pogovori, brez prekinitve zasedenih. |
| DESK02 | Čakanje in preusmerjanje | DELNO | Vrstni red, prednost, dovoljeni nadomestni prejemniki in enkratno opozorilo o odsotnem odzivu. |
| DESK03 | Prejem in statistika | DELNO | Loči oddajo, potrditev prejema, osebni prevzem in konec. Statistika po dogodkih brez dvojnikov. |
| DESK04 | Obnova povezave | DELNO | Izpad, ponovna prijava, sočasni prevzem, ponovljen dogodek in ponovni zagon brez dodatnega prevzema. Ni nadomestilo za sestrski klic. |
| MOD01 | Meje modulov | DELNO | Vsak modul ima določeno odgovornost, različico pogodbe, odvisnosti, teste in dokaz o vplivu. Brez novih ciklov ali nedokumentirane širitve velikih razredov. |
| MOD02 | Neodvisno vključevanje | DELNO | Modul je dostopen samo v odobrenem obsegu vloge in licence. Odvzem ene funkcije ne vpliva na osnovno komunikacijo in druge module. |
| MOD03 | Neodvisne nadgradnje | DELNO | Prejšnji odjemalec ostane združljiv. Paket vsebine je ločen od kode. Preizkušeni so zavrnitev nezdružljive različice, zamenjava in povrnitev. Enoten APK za spremembo Android kode. |

### Dokazi

[7566dc15 · klici](https://github.com/trsavecdusan-wq/rehab2/actions/runs/50578313473) · 120 preverjanj s sintetičnimi podatki. Ločeno odobreno povabilo dodatne naprave obdrži povezavo. Preverjeni sta obe možnosti prvega sprejema, zavrnitev poznih dejanj in preklic ene naprave. Aktivnega skrbniškega vmesnika ni. Strežniška odobritev za dodatne naprave je privzeto zavrnjena. Brez spremembe produkcijske konfiguracije ali povezav.
