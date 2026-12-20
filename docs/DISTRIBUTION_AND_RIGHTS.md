# Distribucija in pravice vsebin

[Neaktivna predloga SL/UK](distribution/preview.html) je ločena od strežnika, javnih strani in OTA. Nima odjemalske kode, povezave do APK-ja ali samodejnega odpiranja. Začetno stanje je zaprt prenos. Nobene izdaje, spremembe vidnosti ali pogodbe o plačevanju ni.

## Dostava

- Loči pravice do zasebnega razvoja, odobritve in podpisa od pravice objave v ločenem skladišču artefaktov. Trenutna vidnost repozitorija ostane enaka. Spletna stran in aplikacija nikoli ne dobita dostopa do podpisnih ključev, kode, kopij, osebnih slik ali poverilnic.
- Stalni naslov naj prikazuje zadnjo izrecno odobreno redno izdajo iz podpisanega kazala za izbrani kanal. Vsaka datoteka ima nespremenljiv naslov in velikost. Kazalo v1 poveže paket, ime, sodo kodo, najmanjši Android, izvorni commit, SHA-256 APK in odtis dovoljenega podpisnika. Pred objavo preveri dejanski podpis in vse naštete lastnosti. Ob napaki ohrani prejšnjo preverjeno objavo. Razvojni, debug, obnovitveni in neodobreni APK ne smejo postati ponudba.
- Ohraniti obstoječi kanal za stare odjemalce. Pred morebitno selitvijo preizkusiti obstoječi GitHubUpdateClient in ApkTrust, zavrnitev starejše, poškodovane in napačno podpisane datoteke ter nadaljevanje po prekinitvi. Uporabnik potrdi sistemsko namestitev. Priprava za oddaljeno napravo iz [868](REMOTE_868.md) je ločen postopek.
- Za Google Play ohrani isto identiteto paketa in predhodno potrdi kontinuiteto certifikata po [Androidovih navodilih o podpisovanju](https://developer.android.com/studio/publish/app-signing). Loči nalagalni ključ od podpisnika distribucije. Predvidi [Android App Bundle](https://developer.android.com/guide/app-bundle) iste aplikacije in interni preizkus prehoda z zasebno nameščene kopije. Trenutni targetSdk 34 za novo objavo zahteva ločeno preverjanje in prilagoditev [zahtevam Google Play](https://developer.android.com/google/play/requirements/target-sdk). Ne spreminjaj pripetega vira kandidata.

## Popis za licenčni pregled

Pregled imen in skupin v razvojnem drevesu, brez odpiranja osebnih datotek. Število ali prisotnost v izvoru ne potrjuje pravice uporabe in ne določa končne vsebine APK. Nobena skupina s pomanjkljivimi dokazili ni odobrena za komercialno objavo.

| Skupina | Evidenca | Manjkajoče dokazilo ali omejitev |
|---|---|---|
| Sistemske ilustracije in zastavi | 1.009 sistemskih PNG in 2 rastrski zastavi v res | Za vsako datoteko povezati izvor, avtorja, spremembe, razmnoževanje, distribucijo, atribucijo in komercialno dovoljenje. Pregledati tudi vektorske vire v res. |
| Jezik, napisi, katalogi, učne naloge | 16 JSON v assets skupaj z manifesti, središčni ključi in vključene zbirke v kodi | Ločiti izvirna besedila, tuje prevode in zasebne izbire. Preveriti licence prevodov, učnih vsebin in splošni začetni profil pred izvozom. |
| Zvok in govor | 1 WAV v assets, dodatne zvočne datoteke in generirani glasovi zunaj splošnega paketa | Za vsak vir preveriti pravico shranjevanja, reprodukcije in nadaljnje distribucije. Osebnih posnetkov ne vključuj. |
| Spletni klic in igre | 4 JS, 2 HTML in CSS v assets | Pregledati avtorstvo kode, izvor pravil, grafike in vključena dela. Teh datotek ne pošiljaj kot zamenljive učne pakete. |
| Zunanje zbirke, risane in realistične različice | Ločene od aplikacije | Dokazila za izvirne in predelane simbole, tudi pri ponovnem risanju. Ločen zapis za dovoljenje uporabe pri učenju in za komercialno distribucijo. |
| Osebne in generirane slike | Samo v odobrenem profilu | Osebne fotografije, izpeljane slike in identitete izključi iz javne izdaje. Dovoljenje za obdelavo je ločeno od pravice objave. |
| Radio, televizija, aplikacije in oddaljene storitve | Povezave oziroma integracije | Preglej ponudnika, območje, pogoje prikaza in uporabe imena. Ne vključi posnetkov ali poverilnic. Predmet pregleda so tudi [pogoji Firebase](https://firebase.google.com/terms). |
| Koda in knjižnice | 7 neposrednih Android odvisnosti, strežniška odjemalca AWS SDK in osnovna slika Node | AndroidX Work, Core, AppCompat, RecyclerView, Media3, Firebase Messaging in OkHttp. Pred objavo izdelati popis razrešenih različic vključno s tranzitivnimi paketi, licencami, spremembami in [obvestili o odprtokodnih komponentah](https://developers.google.com/android/guides/opensource). |

Za vsak objavljiv element hrani ID in hash, različico, lastnika, vir, dokazilo z datumom, dovoljene oblike uporabe, spremembe, distribucijo, trženje, območja, rok, pripis in podpis presoje. Nejasno dokazilo zadrži samo prizadeto vsebino. Zasebna dokazila in povezave do oseb hraniti izven javnega Git.
