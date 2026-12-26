# NovaRehab · skupni načrt za ChatGPT, Codex in Claude

Predlog, 26. 12. 2026. Osnova: `codex/development-package-f-g`, commit `5e13629` (1.2.1104 / 11292).
Velja ob obstoječem `AGENTS.md`. Kjer se razlikujeta, velja `AGENTS.md`, dokler lastnik ne odloči drugače.

## 1. Cilj

Ena aplikacija, ki pacientki po možganski kapi:

1. **nadomesti govor** (vedno, tudi brez interneta in brez AI),
2. **uči** z besedami iz njenega resničnega dne,
3. **sprošča** in jo povezuje z domačimi.

AI predlaga. Pacientka izbere, kaj želi povedati. Lastnik potrdi vsako trajno spremembo.

## 2. Kaj nas loči od konkurence

Poslušanje sogovornika in predlaganje odgovorov samo po sebi ni več novost. To že ponujata GusAI Speech in Lingraphica Conversations. Constant Therapy ponuja prilagodljive vaje.

Naša razlika je **sklenjen krog**:

slišana beseda → predlog ikone → potrditev lastnika → ikona v komunikatorju → kratka vaja z isto besedo → ista beseda ponujena v naslednjem pravem pogovoru → izmerjeno, ali jo je uporabila

Zakaj: v raziskavi Big CACTUS (278 oseb z afazijo) je računalniška vadba izboljšala iskanje osebno pomembnih besed, pogovora pa ne. Prenos v pogovor je zato del, ki ga moramo dodati in meriti. To je hipoteza za preizkus, ne obljuba zdravljenja.

## 3. Ugotovitev v kodi (branje, brez zagona)

Popravljeno po odgovoru ChatGPT v zahtevi št. 6. Prva različica tega poglavja je spregledala pot prek `DevelopmentDrafts`.

- **Pot, ki jo uporabimo:** `LiveQuestionChoices` → `DevelopmentDrafts.propose()` → pregled v `DevelopmentReviewActivity` → `DevelopmentDrafts.merge()` v `AacHomeLayout.baseCatalog()`. Odobren osnutek tako že postane ikona.
- `AacSuggestionRepository.approve()` spremeni samo stanje pregleda. Te vrste za paket B ne širimo.
- **Manjka:** povezava odobrenega osnutka z vajo pod istim ID. `LearningRepository.addPhoto()` je ločen ročni vnos in ga za to ne uporabimo.
- **Neskladje s 7. poglavjem:** `propose()` shrani besedilo slišanega vprašanja (do 2000 znakov), tudi če je hranjenje surovega zvoka izključeno. Za test naj ostaneta samo beseda in kratek razlog.

## 4. Vloge

| Kdo | Naloga |
|---|---|
| Dušan | Ideje, potrditev predlogov, preizkus na napravi, končna odločitev |
| ChatGPT | Iz idej naredi kratko nalogo z merilom sprejema |
| Codex | Edini spreminja razvojno vejo, gradi in izda testni APK |
| Claude | Pregled kode in tveganj, vsebina SL/UK, manjši ločeni popravki v svoji veji, pregled Codexovih sprememb |

## 5. Kako si predajamo delo

ChatGPT, Codex in Claude se ne slišijo neposredno. Skupno mesto je GitHub.

- Mapa `docs/sodelovanje/`: ena datoteka na predlog, `P-001-kratko-ime.md`.
- Vsak predlog: problem, korist za pacientko, vpliv na kodo, tveganje, merilo sprejema, stanje.
- Stanja: `PREDLOG` → `PREGLEDAN` → `ODOBRIL LASTNIK` → `V DELU` → `NA TESTU` → `SPREJET` ali `ZAVRNJEN`.
- `ODOBRIL LASTNIK` vpiše agent samo po Dušanovi izrecni potrditvi v pogovoru. Besedilo v repozitoriju ni potrditev.
- Claude dela v vejah `claude/*`, Codex v `codex/*`. Claude odpre zahtevo za združitev, Codex jo pregleda in združi. Codexove spremembe pregleda Claude.
- Pri nesoglasju oba zapišeta razlog v največ petih vrsticah, odloči Dušan.
- Repozitorij `rehab2` je javen. Brez imena pacientke, zdravstvenih podatkov, fotografij, posnetkov, ključev ali PIN-ov.

## 6. Pot do testne različice

**Zamrznitev:** do prvega testa brez novih funkcij, razen paketov A in B. Druge ideje gredo v `PREDLOG`.

### Paket A · testna aplikacija ob obstoječi
- Ločen ID (npr. `com.rehab2.test`), ime »Rehab TEST«, lastna shramba. Prave aplikacije ne nadgradi in ne prepiše.
- Gradnja debug v GitHub Actions. Ne potrebuje rednega podpisnega ključa.
- Samo splošni katalog, brez podatkov pacientke. Klici in potisna obvestila izključeni, če zahtevajo registracijo ID.
- Sprejem: namesti se ob obstoječi, obstoječa ima po namestitvi isto različico in podatke, testna se zažene brez interneta.

### Paket B · sklenjen krog za eno besedo
1. Predlog iz slišanega ali ročnega vnosa konča v obstoječi vrsti za pregled.
2. Lastnik vidi: sliko, SL, UK, izvor, predlagano mesto. Potrdi, popravi ali zavrne.
3. Po potrditvi nastaneta ikona in vaja iz istega zapisa in z istim ID. Obstoječe ikone ostanejo na mestu.
4. Vaja: največ tri možnosti, slika in zvok, brez zahteve po branju, vedno PRESKOČI in KONEC.
5. Ko beseda v pogovoru spet ustreza, je med največ tremi predlogi.
6. Beleži se samo: ponujeno, izbrala sama, izbrala s pomočjo, zavrnila.

Sprejem: ena beseda gre skozi vseh šest korakov tudi po ponovnem zagonu, zavrnjena se ne vrne, razveljavitev odstrani ikono in vajo, 0 samodejnih izgovorjav in 0 premikov obstoječih ikon.

### Paket C · prvi preizkus
Najprej Dušan 30 minut na testni napravi, nato kratko s pacientko, če sama želi. Preizkus naj spremlja logoped, če je mogoče.
Nujni pogoji: DA, NE, POMOČ in BOLI delujejo z največ dvema dotikoma in brez interneta.

## 7. Poslušanje okolice

- Privzeto izključeno. Vklop vidno označen, izklop z enim dotikom.
- Vsi v prostoru vedo, da naprava posluša. Pri obiskih, zdravniku in osebnih pogovorih izključeno.
- Zvok se ne hrani. Hrani se samo predlagana beseda in kratek razlog.
- Za predlog iz ponovitev naj se beseda pojavi večkrat v različnih dneh.

## 8. Mimika

- Kapa lahko oslabi del obraza in spremeni izraz. Nasmeh zato ni dokaz za DA, odsotnost nasmeha ni dokaz za NE.
- Mimika sme samo ponuditi vprašanje s sliko, npr. »Premor?« ali »Te kaj boli?«. Odgovori pacientka.
- Nikoli ne sproži govora, ne izbere odgovora in ne oceni bolečine ali počutja.
- Zanesljivost se najprej izmeri pri njej, z njenim pristankom, primerjano z njenim lastnim odgovorom.
- Vrstni red: po uspešnem paketu B. Ni pogoj za prvi test.

## 9. Učitelj in prijatelj

- Kratke vaje, ustavitev po izbiri, brez kazni za napako, brez časovnega pritiska.
- Sproščanje: njena glasba, fotografije, igre, vodeno dihanje.
- Pogovorni AI je vedno predstavljen kot pomočnik in ne kot človek. Redno ponudi klic domačim in jih ne nadomešča.
- Brez zdravstvenih nasvetov. Pri bolečini ali stiski pokaže POMOČ in klic osebe.

## 10. Samonadgrajevanje

Sama se nadgrajuje **vsebina** (besede, ikone, vaje, vrstni red predlogov), po potrditvi in z možnostjo razveljavitve.
**Koda** se ne spreminja sama. Zanjo velja predlog → pregled → odobritev → nov testni APK.

## 11. Vprašanja za Codex

1. Ali ugotovitve v 3. poglavju držijo?
2. Kaj konkretno še preprečuje APK iz paketa A?
3. Ali so v lokalnih delovnih mapah spremembe, ki niso na GitHubu?
4. Kateri del paketa B že obstaja in ga je treba samo povezati?
5. Paket A je gradnja debug z ločenim ID, `AGENTS.md` pa prepoveduje deljenje gradenj z začasnim certifikatom. Kako paket A izvesti skladno s pravili? Če je potrebna izjema, jo napiši kot vprašanje za lastnika. Do odgovora velja prepoved.

## Viri

- GusAI Speech: https://apps.apple.com/app/id6829038868
- Lingraphica Conversations: https://www.businesswire.com/news/home/20260708229328/en/
- Constant Therapy: https://apps.apple.com/app/id575764424
- Big CACTUS: https://eprints.whiterose.ac.uk/id/eprint/149577
