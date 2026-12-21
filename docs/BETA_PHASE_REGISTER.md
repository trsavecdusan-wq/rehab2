# Razvojne faze · 88 obstoječih zahtev

[Osnovni register](FEATURE_REGISTER.md) · [Register razširitev](EXTENSION_REGISTER.md) · [Prvotna merila za vse naprave](BETA_1_PHYSICAL_88.csv) · [Prejšnje kontrolne točke](../DEVELOPMENT_STATUS.md)

## F1 · ločeno preverjanje brez USB

[Preizkus 1100 ob 858](TRIAL_1100.md) vsebuje dokaze za obstoječa merila upravljanja in distribucije. Dva izolirana preizkusa Android 14 sta uspešna. Zasebni prenos, fizično preverjanje izvora, podpis rednega para, povrnitev in sprejem ostajajo odprti. Število zahtev in merila vseh štirih faz ostajajo enaka.

## Prednost po fazah

Vseh 60 osnovnih zahtev je v F1. Dodatnih 28 ID je razporejenih spodaj. Dokazila, podrobna merila in zgodovinski rezultati ostajajo v obeh izvirnih registrih.

- F1 · Zasebna BETA 1 za obstoječi profil · ROLE01 ROLE03 DEV01 DEV02 DEV03 DEV04 DEV05 SET02 SET03 DIST01 LIC03 MOD01 MOD02 MOD03
- F2 · NovaRehab za druge paciente · ROLE02 SET01 SET04
- F3 · NovaRehab za ustanove in domove · ORG01 ORG02 ORG03 DESK01 DESK02 DESK03 DESK04
- F4 · Komercialna distribucija, licence in Google Play · DIST02 LIC01 LIC02 LIC04

F1 vključuje še [vseh 60 osnovnih zahtev](FEATURE_REGISTER.md). Za štiri obstoječe naprave preveri vloge, zasebno dostavo, vezavo obeh telefonov na isti stik, odobritev obeh tablic, varstvo podatkov in neprekinjeno komunikacijo. ROLE02 v F2 zadeva samostojno pacientovo uporabo telefona. Sprejem kontaktnih telefonov ostane v F1. Pravno in tehnično preverjanje izvora za zasebno rabo je obvezno že pri DIST01. F4 obravnava dodatne pravice za trženje. Poznejše faze ne zadržijo zasebnega preizkusa, razen če neposredno vplivajo na njegovo varnost.

## Trenutna kontrolna točka

[Predlog za enega lastnika](F1_OWNER_RELEASE.md) povezuje DEV04, DIST01, MOD03 in S0.8. [Preverjanje odobritve](../tests/beta-s0/OwnerReviewTest.py) je samo simulacija. [Preverjanje dokazil](../tests/beta-s0/test_beta_evidence.py) za 1100 zahteva točen vir, štiri različne namestitve in ločeno potrjeni vlogi za oba para. Zasebni podpis in dostava ostajata zadržana.

Razdelitev 74 + 3 + 7 + 4 je potrjena. Prednost ima F1. Ločeni pregled S0.8 v predlogi F1 obsega drugih 73 zahtev, skupni pregled še vedno vseh 87. [Priprava zaščite vej in ločitve odobritve](PROTECTED_SIGNING_1100.md) ostaja brez dejanskega podpisa. DEV04 in DIST01 povezuje [preizkus zasebne dostave](../tests/beta-s0/private-distribution.test.mjs) s sintetično obnovitveno evidenco. [AI20](../tests/beta-s0/test_beta_evidence.py) preveri veljavnost mej tudi pred prvo meritvijo v vsakem od 16 sklopov. Ti preizkusi ne veljajo za fizični sprejem.

Kandidat 1.2.1100 / 11288 ostaja vezan na vir 1f3d84f7. Povrnitev 11289 se preveri za vsak dejanski izvor posebej. Najprej sledi [oddaljeni telefon brez kabla](REMOTE_858.md). V drugem valu se ločeno preverijo druga tablica, drugi telefon istega stika in prva tablica. Potrjenih povezav ne zamenjaj.

- F1 zajema 74 vrstic. Odprti deli AAC02 in SYNC03 zahtevajo potrjeni skupni katalog, primerjavo popisov in preizkus na ločenih kopijah. Pred potrditvijo ni prvega prenosa.
- AI20 zahteva meritve po napravah in jezikih. Opcijska zunanja obdelava je zadržana do ustreznega dovoljenja.
- DEV04 in MOD03 zahtevata pregled dejanske namestitve, preverjeno obnovo šifrirane kopije in ustrezno podpisan povratni par. Sprememba vsebin ne sme zamenjati podatkov profila.
- DIST01 zahteva preverjene pravice za vključena sredstva, zasebni kanal, preverbo prejemnika in preklic. [Postopek podpisovanja](PROTECTED_SIGNING_1100.md) in [laboratorijski dokaz](https://github.com/trsavecdusan-wq/rehab2/actions/runs/50664602879) nista dovoljenje za podpis. Lastnik poroča o ustvarjenem okolju. [Bralni pregled nastavitev](../tools/signing_policy_report.py) ne potrjuje varnosti računalnika ali dostopa do ključa.
- S0.8 v F1 zahteva ločeno presojo varnosti zasebnega obsega in dejanski preizkus na štirih napravah. Splošni S0.8 ostane odprt do presoje vseh 88 vrstic. [Enak razpored na dveh velikostih zaslona](https://github.com/trsavecdusan-wq/rehab2/actions/runs/50622793061) je dokaz iz emulatorja.
- F2 ima 3 vrstice. Pri ROLE02 ostane preverjanje pacientove vloge na telefonu. F3 ima 7 vrstic. F4 ima 4 vrstice, vključno z DIST02 in komercialnim delom LIC04. Dokazi CI se ohranijo, fizični in produkcijski sprejem sta ločena.

Na gostovanem izvajalniku `python3 tools/private_phase.py F1` izpiše prazno predlogo z izvirnimi zaporednimi številkami in merili. Uporabite F2, F3 ali F4 za preostale sklope. Ne shranjujte izpolnjenih obrazcev v javni repozitorij.

### F1 · DEV04, DIST01, MOD03 in S0.8

[Celotna gradnja 1100 / 11288 in obnovitve 868 / 11289](https://github.com/trsavecdusan-wq/rehab2/actions/runs/50751177623) s projekcijo Androidovih virov Firebase in začasnim certifikatom. Potrjeni so popis 1.574 vnosov kandidata z vsemi 1.035 sredstvi vira ter 1.556 vnosov obnovitve s primerjavo tabele virov in pregledano spremembo manifesta, DEX in ART. Pred predajo iz zaščitene gradnje primerjaj oba popisa s pripetima vrednostma. [Zasebna distribucija](https://github.com/trsavecdusan-wq/novarehab-trial/actions/runs/50753009709) ponovno preveri oba popisa pred objavo. [Preizkus zasebnega indeksa](https://github.com/trsavecdusan-wq/rehab2/actions/runs/50752866996) je bil izoliran. Preverjena sta pregled in zavrnitev prenosa brez dovoljenja. Oba postopka ostajata brez rednega podpisa, zasebne izdaje in fizičnega sprejema. Potrebni so še preverjeno obnovljiv in zaščiten podpisni vir, živa odobritev, pravice za dejansko vsebino ter dokazila za vsako namestitev in obnovitev. Javni OTA ostaja ločen.
