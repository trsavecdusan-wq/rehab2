# Četrta naprava · oddaljeni preizkus iz 868

**HOLD.** Xiaomi 11T Pro, Android 14. Navedena namestitev še ni bila odčitana. Samo oddaljeni postopek z uporabnikom, brez USB ali ADB. Ni del [zasebnega nabora za 1092](BETA_1_PRIVATE_INPUTS_1094.json). Datotek, podpisov ali dovoljenj iz tistega nabora ne prevzemi samodejno.

**Dokaz izvora.** [Gradle af1d3e0e](https://github.com/trsavecdusan-wq/rehab2/blob/af1d3e0ea2adb0bc47d74050d11b323f40121283/app/build.gradle) določa com.rehab2, 1.2.868 in 11056. [Gradnja 47912368965](https://github.com/trsavecdusan-wq/rehab2/actions/runs/47912368965) je uspela. To ni dokaz izvora nameščenega APK. [BackupSettingsActivity](https://github.com/trsavecdusan-wq/rehab2/blob/af1d3e0ea2adb0bc47d74050d11b323f40121283/app/src/main/java/com/rehab2/BackupSettingsActivity.kt) vrti kopije APK. Iz tega ni mogoče potrditi šifriranega izvoza uporabniških podatkov ali povrnitve poverilnic.

## Zaporedje po varnostni odobritvi

1. Iz nastavitev Androida in aplikacije potrdi model, Android, ime in kodo različice. V zaupanja vrednem zasebnem okolju preveri paket in podpis nameščenega vira ter primerjaj z odobrenim podpisnikom. Če dokaz ni mogoč, zadrži. Ne zahtevaj ključev, PIN-ov ali podatkov v klepetu.
2. V izoliranem okolju na sintetičnem profilu 868 preveri nadgradnjo na natančno odobreni sod APK in ločeno povrnitev. Potrebna je nova zasebna obnovitvena gradnja iz potrjenega vira 868 z istim certifikatom in višjo prosto liho kodo od cilja. Rezervirane povrnitve iz 1092 ne uporabi. Dokaži branje starih podatkov, vrnitev po izpadu in obnovo po spremembah sheme. Preveri tudi naslednjo redno nadgradnjo nad liho kodo.
3. Na oddaljeni napravi zahtevaj preverljiv celovit šifriran izvoz z ločeno hranjenim ključem in uspešno zasebno poskusno obnovo s primerjavo manifestov. Preveri obnovljivost povezav po običajnem postopku brez kopiranja identitet. Če 868 tega ne zagotovi, ostane zadržana. Ne nameščaj vmesne različice samo za pridobitev kopije. Ne odstrani aplikacije.
4. Šele po odobritvi in preverjenem paru namestitvene in obnovitvene datoteke pripravi časovno omejen zasebni prenos. Uporabnik potrdi sistemsko nadgradnjo na mestu. Ob prekinitvi prenosa zavrzi nepopolni prenos, ohrani delujoči APK. Brez javnega OTA.
5. Preveri novo različico, podpis, zagon brez povezave, jezik, kontakte, zgodovino, dovoljenja in primerjavo podatkov. Ob napaki ustavi spremembe. Obnovitev zahteva ločeno dovoljenje in zasebni preverjeni par.
6. Dodaj kot dodatno napravo obstoječega kontakta šele ob podpori odjemalca in strežnika. Navadno novo povabilo ne sme nadomestiti povezave Huawei. Preveri sprejem na obeh telefonih izmenično, pozni odgovor, nedosegljiv telefon, skupno zvonjenje obeh tablic in samostojni preklic. Vse fizične meritve ostajajo odprte.
