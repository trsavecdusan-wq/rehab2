# Varno delo na računalniku z 8 GiB RAM-a

## Pregled 19. decembra 2026

Windows je ob zagonu zabeležil Kernel-Power 41 (BugcheckCode 0) in EventLog 6008. Pregled izbranih dogodkov System v osmih urah ni pokazal dogodka 2004 o izčrpanem pomnilniku ali sočasnega opozorila o disku. To ne izključi težav s pomnilnikom, diskom ali napajanjem. Časovnih oznak dogodka 6008 in zagona ni mogoče zanesljivo uskladiti. Iz njiju ne določaj točnega trenutka zamrznitve.

Emulator rehab_tablet je imel 4096 MiB in štiri navidezna jedra. Njegov dnevnik potrjuje zagon pred prekinitvijo. Dnevnik gradnje se je končal tik pred zagonom emulatorja. O sočasnem prevajanju ob sami zamrznitvi ni dokaza. Za preostala procesa Gradle in Kotlin po ponovnem zagonu je veljalo po 4096 MiB največjega kupa. To je možna zgornja meja pomnilnika JVM. Windows je imel na voljo 8150 MiB fizičnega pomnilnika in 4096 MiB ostranjevalne datoteke. Nastavitev sistema nismo spreminjali.

| Čas po krajevni uri Windows | Razpoložljivi RAM | CPE | Dejavnost C | Prosti prostor C |
|---|---:|---:|---:|---:|
| 02.28 | 873 MiB | 24 % | 1 % | 31,94 GiB |
| Vmesna meritev | 588 MiB | 100 % | 13 % | brez meritve |
| 02.33 po ustavitvi nedejavnega Gradla | 1636 MiB | 35 % | 4 % | 31,93 GiB |
| 02.35 | 1429 MiB | 2 % | 2 % | 31,89 GiB |

Meritve so vzorci po ponovnem zagonu. Uporabnikova opažanja ob zamrznitvi so 99 % RAM-a ter 100 % CPE in diska. Po ponovnem zagonu je imel cmd.exe PID 2812 približno 2382 MiB zasebnega pomnilnika. Ta meritev ni enaka količini zasedenega fizičnega RAM-a. Proces je nastal po ponovnem zagonu, njegovega namena ni bilo mogoče potrditi. Chrome je v drugem vzorcu porabljal približno 3,3 jedra. Nobenega od teh procesov nismo zaprli.

## Stanje virov

Začetni commit f879eba0. Poleg 15 spremenjenih datotek so bile 3 nove. Vseh 18 je bilo kopiranih izven repozitorija, skupaj 2.442.147 bajtov. Pregled je potrdil vseh 18 SHA-256, UTF-8, veljavnost spremenjenih JSON, dostopnost objektov HEAD in drevesa, odsotnost nerešenih združitev in zaklepa indeksa. Gre za pregled virov. Zdravja celotnega diska, vseh objektov Git ali zasebnih pacientovih kopij ta pregled ne potrjuje.

## Omejitve in nadaljevanje

1. Lokalna datoteka `.novarehab-remote-only` je namenoma izključena iz Gita. Oba zaganjalnika Gradle preverita njen obstoj pred Javo. Neposredni odjemalec Gradle se ustavi v settings.gradle, ko je JVM lahko že zagnana. Tudi skripta za zasebni APK preveri stikalo. Ročnega zagona poljubnega zunanjega programa v Windows ta zaščita ne preprečuje.
2. Za druge delovne kopije so rezervne omejitve en delavec, brez vzporedne gradnje in trajnega demona, največ 1536 MiB kupa Gradle, dve jedri, Kotlin v istem procesu. Te omejitve ne obsegajo vsega pomnilnika procesa in ne dovoljujejo lokalne gradnje na tej postaji.
3. `tools/Invoke-RehabLightCheck.ps1 -Task Status` samo meri. Git, Devices in Register si delijo eno ključavnico v seji Windows. Orodje zadrži opravilo pri manj kot 1536 MiB razpoložljivega RAM-a, 85 % ali več potrjenega navideznega pomnilnika, CPE od 80 %, dejavnosti C od 85 %, manj kot 15 GiB prostora ali aktivni Javi oziroma emulatorju. Pragovi so preventivna odločitev za ta projekt. Vzorec se preveri ob začetku. Namestitve in gradnje niso del orodja.
4. Najprej preglej okno cmd.exe v Upravitelju opravil. Zapri ga le, če poznaš opravilo in si ga varno zaključil. Sprosti nepotrebne zavihke. Meritev ponovi pred lokalnim pregledom. Ne spreminjaj nastavitev navideznega pomnilnika brez ločene odločitve.
5. Uporabi GitHub Actions na razvojni veji. Delovni tok Android Build and Release naj se izvede ob naslednjem dogovorjenem razvojnem potisku brez oznake za javno izdajo. Na gostujočem izvajalcu uporabi največ dva delavca na ukaz Gradle in največ 4096 MiB kupa. Preveri izvorni commit, rezultate, podpis in zgoščeno vrednost artefakta. Za fizične preizkuse veljajo vsa varovala AGENTS.md. Ob nedosegljivem CI ne preklopi na lokalno gradnjo.
6. V tej diagnostiki niso bile sprožene gradnje, emulatorji, objave ali namestitve. Prihodnja gradnja na GitHubu bo prvi izvedbeni preizkus spremenjenih nastavitev. Prejšnji poskus zagona sintetične aplikacije na emulatorju je bil neuspešen. Funkcije SYNC03 in prvega dostopa niso fizično potrjene.

## Nadaljnje preverjanje po izpadu

Po zagonu Windows ob 01.55 se je ob 02.10 pojavil proces ukazne lupine brez argumentov. Njegov nadrejeni proces se je že končal. Zapis o ustvaritvi procesa manjka. Ob 02.40 je imel 2381,8 MiB zasebnega dodeljenega pomnilnika, 1,7 MiB celotnega delovnega nabora in 1,1 MiB zasebnega delovnega nabora. V ločenem petsekundnem vzorcu je porabil 35,3 % celotnega procesorja. Ni potrjeno, da pripada razvoju. Njegov čas zagona izključuje ta primerek kot neposreden vzrok prejšnje zamrznitve. Pri naslednjem pregledu ni bilo preostalih procesov Gradle, Kotlin ali emulatorja.

Ob 02.46 je lokalno varovalo pri 1476 MiB in 92 % CPE ustavilo opravilo pred izvajanjem. Ob 02.54 je bilo razpoložljivih 1415 MiB, CPE 92 %, dejavnost diska 0 % in prostega prostora 31,87 GiB. Lokalno testiranje in podpisovanje ostaneta zadržani do razjasnitve nenavadne dejavnosti in ustrezne meritve. Podrobnosti pregleda naprave ostanejo lokalne.

Pregled `-Task Limits` preverja pragove, zavrnitev manjkajočih meritev, zasedeni zaklep ter zavrnitev zagona obeh vstopnih točk Windows. Konfiguracijo Gradla in skript za POSIX preveri statično. `-Task OwnerView` preverja prikaz izključno s sintetičnimi podatki. Zaklep velja za opravila tega orodja v isti seji Windows. Ne preprečuje zagona vse programske opreme zunaj projekta.

[Oddaljeni preizkus na Windows](https://github.com/trsavecdusan-wq/rehab2/actions/runs/50434476343/job/155615639080) je uspel. Oznaka `[verify only]` v sporočilu razvojnega commita izključi podpisovanje na veji. Preverjanje šifriranega kataloga in prvega dostopa poteka ločeno od pridobivanja Androidovih odvisnosti. Ob napaki oddaljenega izvajalca ostane lokalna gradnja prepovedana.

## Možno čiščenje po ločeni odobritvi

Pred odstranitvijo preveri, da nobena gradnja, preizkus ali lokalno razvojno okolje ne uporablja datotek. Ponovno preveri dejanske poti. Mape so v tej delovni kopiji brez sledene vsebine in ob pregledu niso vsebovale zaznanih podpisnih datotek, paketov ali arhivov. Nekateri lokalni preizkusi uporabljajo vmesne datoteke, zato bi po čiščenju potrebovali ponovno pridobitev rezultatov iz CI.

| Relativna pot | Izmerjena velikost | Vsebina |
|---|---:|---|
| `app/build/intermediates` | 415,71 MiB | Vmesni rezultati Android |
| `app/build/tmp` | 10,98 MiB | Začasni rezultati prevajanja |
| `app/build/kotlin` | 17,82 MiB | Predpomnilnik Kotlin |
| `app/build/generated` | < 0,01 MiB | Generirani viri |
| `.gradle/8.13/executionHistory` | 10,42 MiB | Lokalna zgodovina opravil |
| `build/reviewed-catalog-tests` in `build/owner-validation` | 0,05 MiB | Prevedeni sintetični preizkusi |

Skupaj približno 455 MiB. Nič ni bilo odstranjeno. Ne briši celih map build ali app/build, zasebnih varnostnih kopij, katalogov, fotografij, nastavitev, podpisnih datotek, preverjenih APK-jev, obnovitvenih paketov ali zgodovine Git. Dnevnike ohrani kot dokaz.
