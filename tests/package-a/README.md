# Lokalni preizkus paketa A

Programski testi ne kličejo plačljivih AI-storitev. Potrebna sta JDK 17 in Node; podate lahko poti obstoječih namestitev:

```powershell
./tests/package-a/run.ps1 -JavaHome 'C:\pot\do\jdk-17' -Node 'C:\pot\do\node.exe'
./tests/patient-images/run.ps1
```

Pregled USB naprav brez sprememb:

```powershell
./tools/Test-RehabDevices.ps1
```

Če Android ne sporoči enolične vloge naprav, uporabite njuna identifikatorja iz `adb devices -l`. Skripta nikoli samodejno ne izbere prve naprave za namestitev.

```powershell
./tools/Test-RehabDevices.ps1 -TabletSerial 'SERIAL_TABLICE' -PhoneSerial 'SERIAL_TELEFONA' -Launch
./tools/Test-RehabDevices.ps1 -TabletSerial 'SERIAL_TABLICE' -PhoneSerial 'SERIAL_TELEFONA' -Apk 'C:\pot\rehab-release.apk' -Launch
```

Namestitev zahteva ujemanje paketa in podpisnega certifikata z nameščeno aplikacijo. Uporablja samo `install -r`; brez odstranitve aplikacije, brisanja podatkov ali dovoljenja za nižji versionCode. Skripta preveri izhodne kode. Ne uporabljajte debug APK za nadgradnjo podpisane namestitve.

Za kratke zaporedne dotike glavne mreže: `-OfflineRapidTaps`. Ta način zavrne izvajanje, če je aktivno omrežje ali pričakovana mreža ni vidna. Izključitev omrežja je ročna; skripta sistemskih nastavitev ne spreminja. Ne potrdi zaznane glasnosti, pravilne izgovorjave ali milisekundnih ciljev zgolj na podlagi uspešnega ADB ukaza.

Rezultati so v zasebni, prezrti mapi `build/device-tests/<čas>/POROCILO.md`. Vsebujejo identifikatorje naprav in se ne objavijo na GitHub. Izvoz **DIAGNOSTIKA KLICEV → IZVOZI DIAGNOSTIKO** z obeh naprav shranite sem. Neomejen logcat, pacientove slike, profili in prepisi ne sodijo v javno poročilo.

Za praktični preizkus 1.2.874 ostaja obvezno:

- SL/UK in različni viri govora: hitre izbire, nova izbira med govorom, počasni/pozni odgovori, brez starega nadaljevanja; radio pred/med/po prekinitvi in napaki.
- Meritev dotika/prikaza lokalnih podikon (50/150 ms), pripravljenosti po koncu (50 ms), brez umetne pavze in izgubljenih izbir.
- Oba profila: izklop spremljanja, preklop med tekočo asinhrono operacijo, vrnitev; brez novih analitičnih zapisov in brez tujega predpomnilnika.
- Pokončna mreža, vrnitev iz nastavitev/klica, aktivni indikator brez prekrivanja; položaji ikon in osebne slike pred/po nadgradnji.
- Vse kombinacije Wi-Fi/mobilni, obe smeri, zavrnitev, konec, ponovni klic, izpad omrežja, telefon v ozadju, prepis vklop/izklop, ikona+govor brez odmeva.

Za paket B uporabite že obstoječa `tests/video-calls/` in poteka `video-call-test.yml` ter `video-call-ui.yml`. Emulator ne dokazuje akustičnega odmeva, mobilnega prenosa ali zanesljivega zvonjenja na različnih proizvajalcih.
