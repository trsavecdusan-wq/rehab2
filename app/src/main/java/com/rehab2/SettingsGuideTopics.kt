package com.rehab2

import com.rehab2.SettingsGuide.Step
import com.rehab2.SettingsGuide.Topic

/** Instructions describe existing controls; an unvisited step is never marked completed. */
object SettingsGuideTopics {
    val hub = Topic("Kaj želite nastaviti?", listOf(
        Step("Izberite področje", "Kartice imajo sliko, naslov in kratek opis. Dotaknite se področja, ki ga želite urediti. V vsakem razdelku vas gumb VODI ME vodi naprej.", "btnSettingsHubPatient"),
        Step("Podatki in komunikator", "PACIENT vsebuje osebne podatke. KOMUNIKATOR ureja mrežo in prikaz DA/NE. IKONE IN SLIKE odpre urejanje posameznih ikon.", "btnSettingsHubCommunicator"),
        Step("Govor in orientacija", "GOVOR vsebuje glas, hitrost in preizkus. DATUM IN ORIENTACIJA določa, kaj pove pritisk na datum.", "btnSettingsHubSpeech"),
        Step("Stiki in povabila", "Odprite STIKI IN KLICI. Tam določite dovoljene sogovornike in pošljete osebno povabilo. Zaščita s PIN-om ostane vključena.", "btnSettingsHubVideoMessages"),
        Step("Posodobitve in dodatna orodja", "KOPIJE IN POSODOBITVE pokaže različico aplikacije in obnovo APK-ja. Radio, AI in napajanje najdete v DODATNE NASTAVITVE.", "btnSettingsHubBackup"),
        Step("Vrnitev k pacientu", "NAZAJ NA GLAVNI ZASLON zapre nastavitve in prikaže komunikator. Vodič sam ničesar ne shrani ali spremeni.", "btnExitSettingsToMain")
    ))
    val patient = Topic("Pacient", listOf(
        Step("Preverite osebo", "Najprej preverite ime in priimek aktivnega pacienta. Urejate podatke tega profila.", "editPatientFirstName"),
        Step("Jezik in osnovni podatki", "Vnesite le znane podatke. Preverite glavni jezik, starost in datum rojstva. Neznanih podatkov ni treba ugibati.", "editPatientMainLanguage"),
        Step("Kontakt skrbnika", "Vpišite kontakt skrbnika oziroma terapevta. To polje ni seznam prejemnikov e-poštnih poročil.", "editPatientCaregiverContact"),
        Step("Shranite", "Pritisnite SHRANI pri podatkih pacienta in preverite prikazano potrditev. Nato se vrnite na nastavitve.", "btnSavePatientProfile")
    ))
    val communicator = Topic("Komunikator", listOf(
        Step("Preverite obstoječe ikone", "Pregled pokaže stanje ikon. Za ogled vam ni treba pritisniti gumbov za popravilo ali dodajanje ikon.", "txtAacPatientAuditStatus"),
        Step("DA in NE", "Za vsak odgovor posebej izberite simbol, napis ali oboje. Odprite ustrezni gumb in potrdite želeno možnost.", "btnAacYesDisplay"),
        Step("Velikost mreže", "Mreže 3 × 3, 4 × 4, 5 × 5 in 6 × 6 določajo število mest. Pred spremembo razporeda shranite varnostno kopijo.", "subgroupCommunicatorGridSize"),
        Step("Stalna vrstica", "Preverite, kateri odgovori naj ostanejo dosegljivi na vrhu. Spreminjajte le, če želite drugačen prikaz.", "subgroupCommunicatorTopRow"),
        Step("Podikone in vprašanja", "Tukaj so možnosti za bolečino in vodena nadaljnja vprašanja. Po spremembi preverite eno celotno pot na komunikatorju.", "subgroupCommunicatorGuided"),
        Step("Profil in pomoč v okolju", "Preverite aktivni profil ter dodatne možnosti za številke in kode. Upoštevajte gumbe za shranjevanje posameznega obrazca; premikanje po vodiču ni shranjevanje.", "subgroupCommunicatorProfile")
    ))
    val speech = Topic("Govor", listOf(
        Step("Glas in hitrost", "Preverite izbrani glas in hitrost. Delujočih strežniških naslovov ali ključev ni treba spreminjati zaradi glasnosti.", "editSpeechApiVoice"),
        Step("Govor ob dotiku", "Nastavite govor posamezne ikone in premore. Po spremembi preizkusite kratko in dolgo izjavo.", "subgroupSpeechIconTiming"),
        Step("Sestavljen stavek", "Preverite, kdaj se stavek izgovori ter ali se po koncu vrne na glavno mrežo.", "subgroupSpeechAutoSentence"),
        Step("Radio med govorom", "Začasno stišanje radia je ločeno od kakovosti govornega posnetka. Primerjajte radio pred govorom, med njim in po njem.", "subgroupSpeechVolume"),
        Step("Shranite in poslušajte", "Uporabite gumb za shranjevanje govornih nastavitev, nato preizkus govora. Potrdite s poslušanjem, ne samo z nastavljeno številko.", "btnSaveSpeechApiSettings")
    ))
    val orientation = Topic("Datum in orientacija", listOf(
        Step("Izberite informacije", "S stikali določite, ali pritisk na datum izgovori pozdrav, datum, uro in vreme.", "switchStatusOrientationEnabled"),
        Step("Vreme", "Preverite vir vremena. Naslov spreminjajte le, če imate pravi nadomestni vir.", "subgroupOrientationWeather"),
        Step("Preizkus na glavni mreži", "Vrnite se na glavni zaslon in pritisnite datum. Poslušajte, ali pove izbrane informacije.", "btnExitSettingsToMain")
    ))
    val advanced = Topic("Napredne nastavitve", listOf(
        Step("Izberite opravilo", "Ta del vsebuje dodatna orodja. Uporabite le področje, ki ga želite spremeniti; ni treba izpolniti vsega.", "subgroupAdvancedTools"),
        Step("Radio in glasba", "Odprite RADIO za postaje in lokalne MP3-datoteke. V njem je svoj vodič.", "btnRadioSettings"),
        Step("AI in e-pošta", "Preverite prejemnike poročil in možnosti AI. Ključi in zasebni podatki niso del navodil za sogovornika.", "subgroupAdvancedAi"),
        Step("Preizkus delovanja", "PREIZKUS, NOVA MREŽA IN GOVOR odpre povezavo s strežnikom, spremljanje, poročila in osnutke. Vsak obrazec ima svoj vodič.", "btnLiveTestSettings"),
        Step("Napajanje in zaslon", "Preverite budnost na polnilcu in čas brez napajanja. Te nastavitve ne pomenijo obhoda sistemskega PIN-a.", "btnKeepScreenOnWhileCharging"),
        Step("PIN in diagnostika", "PIN spreminjajte samo namensko. Ponastavitev statistike ni potrebna za pregled delovanja. Končajte z vrnitvijo na glavni zaslon.", "btnChangeAdminPin")
    ))
    val calls = Topic("Stiki in klici", listOf(
        Step("Dodajte osebo", "Izberite DODAJ KONTAKT IZ OBSTOJEČIH IKON in njeno ikono. Če je še ni, jo najprej ustvarite v IKONE IN SLIKE. Obstoječ stik uredite s pritiskom na njegovo ime.", "DODAJ KONTAKT IZ OBSTOJEČIH IKON"),
        Step("Podatki in dovoljenja", "V obrazec vpišite ime, telefon s predpono (npr. +386), e-pošto in jezik (sl za slovenščino). Določite, kdo sme klicati koga, ter pritisnite SHRANI.", "DODAJ KONTAKT IZ OBSTOJEČIH IKON"),
        Step("Pošljite povabilo", "Ob shranjenem stiku pritisnite POVABI. Izberite SMS, E-POŠTA ali VIBER. V odprti sporočilni aplikaciji še pritisnite Pošlji. Ta možnost potrebuje ustrezno aplikacijo na tablici.", "POVABI:"),
        Step("Kaj naredi prejemnik", "Osebna povezava velja 24 ur. Na svojem telefonu prenese APK, ga namesti ter izbere ODPRI in POVEŽI. Če povabilo ni prikazano, na isti spletni strani izbere POVEŽI TELEFON. Dostop ste odobrili že s povabilom."),
        Step("Preverite povezavo", "POVEZANI TELEFONI pokaže povezane naprave. Povezan telefon ni nujno trenutno dosegljiv. Če povabilo poteče, pošljite novo.", "POVEZANI TELEFONI"),
        Step("Zvonjenje in prepis", "Na telefonu vključite zvonjenje v ozadju in dovolite obvestila. Prepis je privzeto vključen; izklop na katerikoli napravi ustavi prepis za oba. Skrbnik pregleda predloge ikon.", "SAMODEJNI PREPIS KLICA"),
        Step("Prvi klic", "V predogledu izbire kontakta izberite osebo, nato POKLIČI. PREKLIČI se vrne na seznam. Prvi klic preizkusite skupaj s sogovornikom.", "PREDOGLED IZBIRE KONTAKTA")
    ))
    val backup = Topic("Kopije in posodobitve", listOf(
        Step("Preverite različico", "Tukaj so podatki o nameščeni aplikaciji in njeni nadgradnji. Kopija APK-ja ni varnostna kopija pacientovih fotografij in nastavitev.", "txtCurrentVersion"),
        Step("Preverite posodobitev", "Gumb PREVERI POSODOBITEV preveri obstoječi kanal nadgradenj. Testna izdaja ni nujno običajna OTA-posodobitev.", "btnCheckUpdate"),
        Step("Namestitev", "Ko preverjanje najde nadgradnjo, isti glavni gumb omogoči prenos. Preberite njegovo trenutno oznako. Android zahteva potrditev namestitve. Aplikacije pred nadgradnjo ne odstranjujte.", "btnCheckUpdate"),
        Step("Obnova", "Obnovo prejšnje različice uporabite samo namensko. Najprej preberite prikazano pojasnilo. Obstoječa pravila dovoljenih različic ostanejo vključena.", "btnRestorePreviousVersion")
    ))
    val radio = Topic("Radio in glasba", listOf(
        Step("Izberite stran", "S PREJŠNJA in NASLEDNJA poiščite stran radijskih postaj. Pregled strani ne spreminja postaj.", "btnNextPage"),
        Step("Vidnost in urejanje", "VIDNO določa prikaz postaje, UREDI spremeni njene podatke. Pazite na številko mesta, ki ga urejate.", "btnEditStation1"),
        Step("Nova postaja", "DODAJ POSTAJO odpre obrazec. Vnesite ime in naslov zvočnega toka ter shranite.", "btnAddStation"),
        Step("Lokalna glasba", "Odprite nastavitve MP3 za uvoz ali izbiro mape. Lokalna glasba po uvozu ne potrebuje internetnega radia.", "btnOpenLocalMusicSettings")
    ))
    val power = Topic("Napajanje", listOf(
        Step("Način delovanja", "Izberite način delovanja zaslona. Nato določite čase brez polnilca.", "spinnerPowerMode"),
        Step("Čakanje brez napajanja", "Nastavite čas brez polnilca in dodaten čas po opozorilu. Vrednosti so v minutah.", "spinnerAllowedUnplug"),
        Step("Baterija in shranjevanje", "Preverite prag kritične baterije, nato pritisnite SHRANI. Preizkusite odklop in ponovni priklop napajanja.", "btnSavePowerSettings")
    ))
    val icons = Topic("Ikone in slike", listOf(
        Step("Poiščite pravo stran", "Najprej izberite stran oziroma podmeni, ki ga želite urediti. Pred spremembo preverite naslov strani.", "aacEditorPageButtons"),
        Step("Izberite ikono", "Dotaknite se ikone, ki jo želite urediti. Preverite napis, izgovor in sliko; napis in govor nista nujno enaka.", "recyclerAacEditorTiles"),
        Step("Preverite rezultat", "Vrnite se na komunikator in preizkusite spremenjeno ikono. Sam ogled tega vodiča ne doda ikon in ne premika razporeda.", "btnAacEditorBack")
    ))
    val pack = Topic("Mreža in jeziki", listOf(
        Step("Velikost mreže", "Izberite število vrstic in stolpcev glede na pacientove potrebe. Spremembo preverite na glavni mreži.", "txtAacGridSizeStatus"),
        Step("Ikone in podmeniji", "Uporabite ustrezno orodje za strani, podikone in napise. Orodij POPRAVI ali ZAKLENI DOMOV ne potrebujete za običajen ogled."),
        Step("Jeziki", "Izberite jezike, ki jih pacient uporablja. Preverite napise in govorne posnetke; sam vnos jezika še ne pomeni, da so vsi prevodi pripravljeni."),
        Step("Preizkus", "Vrnite se na glavni zaslon in preverite eno kratko in eno večstopenjsko izbiro.", "btnBackAacPackSettings")
    ))
    val kiosk = Topic("Aplikacije in zaslon", listOf(
        Step("Dovoljene aplikacije", "Označite aplikacije, ki jih pacient lahko izbira, in shranite seznam. Sam seznam še ne vključi sistemske omejitve.", "SHRANI DOVOLJENE APLIKACIJE"),
        Step("Domači zaslon", "Če želite, da NovaRehab deluje kot domača aplikacija, odprite ustrezno izbiro Androida.", "IZBERI NOVAREHAB KOT DOMAČO APLIKACIJO"),
        Step("Spanje in kiosk", "Pravica zaklepanja in upravljani kiosk sta ločeni možnosti. Preberite pojasnilo pred vklopom. Sistemski PIN ostane veljaven.", "OMOGOČI PRAVICO ZA SPANJE"),
        Step("Vrnitev", "NAZAJ zapre ta zaslon. Skrbniški izhod iz kioska uporabljajte samo, ko želite izključiti sistemsko omejitev.", "NAZAJ")
    ))
    val live = Topic("Preizkus in povezava", listOf(
        Step("Povezava s strežnikom", "Preverite HTTPS-naslov in stanje povezave. Ključ naprave je zaseben; ne pošiljajte ga sogovornikom."),
        Step("Spremljanje in poročila", "Odprite MIKROFON, KAMERA IN INDIVIDUALNI PROFIL. Tam so ločene nastavitve zajema, e-pošte in osnutkov.", "MIKROFON, KAMERA IN INDIVIDUALNI PROFIL"),
        Step("Osebne slike", "Fotografije in glasove urejajte v osebnem profilu. Pred uporabo nove slike preverite predogled.", "OSEBNE SLIKE IN FOTOGRAFIJE"),
        Step("Končajte preizkus", "Pred vrnitvijo preverite, ali naj spremljanje ostane vključeno. Vodič ga ne vključi in ga ne ustavi.", "NAZAJ")
    ))
    val capture = Topic("AI, prepis in e-pošta", listOf(
        Step("Kaj je vključeno", "Preverite stikala za mikrofon, kamero in obdelavo AI. Vsako ima svoj namen; samo odpiranje navodil ne daje novih dovoljenj."),
        Step("Preverite e-pošto", "POŠLJI TESTNO E-POŠTO pošlje tehnično poročilo že nastavljenim prejemnikom. Po potrditvi preverite njihove nabiralnike.", "POŠLJI TESTNO E-POŠTO"),
        Step("Predlogi ikon", "TRAJNI OSNUTKI odpre pregled predlogov, slik in njihovega pomena. Predloge pregleda skrbnik; niso potrjene pacientove želje.", "TRAJNI OSNUTKI"),
        Step("Hramba in izseki", "Surovi posnetki in deljenje izsekov so ločeni od običajnih besedilnih poročil. Pred vklopom preberite posamezno pojasnilo."),
        Step("Ustavitev", "USTAVI SPREMLJANJE ustavi tekoče spremljanje. Brisanje seje je drugo, ločeno dejanje.", "btnLiveTestStop")
    ))
    val personal = Topic("Osebne slike in glas", listOf(
        Step("Preverite profil", "Najprej preverite, katerega pacienta urejate. Menjava profila ni potrebna za zamenjavo ene slike.", "IZBERI ALI DODAJ PACIENTA"),
        Step("Izberite fotografijo", "Uporabite fotografijo za pravi profil in izberite, katere ikone želite pripraviti. Pred potrditvijo preverite predogled."),
        Step("Poslušajte glas", "Pacientov glas in glas vprašanj sta ločeni vlogi. Izbiro preverite s poslušanjem, preden naročite nove posnetke."),
        Step("Potrdite posamezno spremembo", "Novo sliko uporabite šele po pregledu. Če ni ustrezna, jo zavrnite ali ponovite. Obstoječi razpored se z ogledom vodiča ne spremeni.", "NAZAJ")
    ))
    val drafts = Topic("Pregled predlogov ikon", listOf(
        Step("Izberite predlog", "Odprite obstoječi predlog na seznamu. NOV ROČNI PREDLOG uporabite samo za dodajanje novega. Predlog AI še ni potrjena pacientova želja.", "NOV ROČNI PREDLOG"),
        Step("Preverite pomen in sliko", "V obrazcu preverite, kaj bi ikona izražala, kam bi sodila, napise, govor in sliko. Popravite neustrezen predlog, preden ga potrdite."),
        Step("Osnutek ali potrditev", "SHRANI OSNUTEK ohrani predlog za nadaljnji pregled. POTRDI DODATEK spremeni dodatke tega profila. Potrdite šele po pregledu in nato preverite ikono v komunikatorju."),
        Step("Preizkus poročila", "PREIZKUS AI-OSNUTKA IN E-POŠTE ustvari testno sliko prek storitve in pripravi poročilo prejemnikom. To je dejanski preizkus, ne samo ogled navodil.", "PREIZKUS AI-OSNUTKA IN E-POŠTE")
    ))
    val repair = Topic("Pregled govornega posnetka", listOf(
        Step("Izberite izjavo", "Izberite jezik, vlogo glasu in točno besedilo. Besedilo lahko izberete tudi iz kataloga.", "IZBERI BESEDILO IZ KATALOGA"),
        Step("Poslušajte trenutno različico", "Najprej poslušajte trenutni govor in ugotovite, kaj želite izboljšati.", "POSLUŠAJ IZBRANO BESEDILO"),
        Step("Pripravite predogled", "Nov posnetek naročite samo za izbrano izjavo. Izdelava uporablja nastavljeno storitev; trenutni posnetek še ostane aktiven.", "PRIPRAVI NOV POSNETEK ZA PREDOGLED"),
        Step("Poslušajte in potrdite", "Poslušajte pripravljeni predogled. Šele nato posebej potrdite zamenjavo. Tehnično preverjanje samo ne potrjuje naglasa ali zaznane glasnosti.", "POSLUŠAJ PRIPRAVLJENI PREDOGLED")
    ))
    val music = Topic("Lokalna glasba", listOf(
        Step("Izberite datoteke", "Uporabite uvoz glasbe ali izberite mapo, do katere ima aplikacija dostop.", "btnImportLocalMusic"),
        Step("Mapa", "Pri izbiri mape potrdite dostop v Androidovem izbirniku. Izberite le mapo z želeno glasbo.", "btnPickLocalMusicFolder"),
        Step("Poslušajte", "Preizkusite predvajanje, nato se vrnite. Uvoz glasbe ne spreminja govora komunikatorja.", "btnBackLocalMusic")
    ))
}
