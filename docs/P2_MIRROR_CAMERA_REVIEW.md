# P2 – ogledalo in kamera

13. 12. 2026. HIGH je uporabnik potrdil; odčitka zahtevnosti z orodjem ni.

## Ugotovitev in popravek

Prejšnji MirrorPanel je v TextureView ponovno uporabil kot senzorja in obrat sprednje kamere. Kamera že preda transformiran predogled. Na SM-X306B ima zadnja kamera kot 90°, sprednja 270°; dodatni obrat zato ni ustrezal pokončni tablici. To je konkretna napaka v transformaciji, ne sprememba podatkov ali fizične orientacije naprave.

Nova geometrija popravi razmerje slike in samo rotacijo zaslona, nato enakomerno poveča sliko do zapolnitve okna. Del robov se lahko obreže; obraz se ne raztegne. Izbira toka daje prednost ustreznemu razmerju stranic pred številom pik, največ 1920 × 1080. JPEG uporablja ločen obstoječi izračun orientacije in normalizacijo EXIF pri shranjevanju. Kratki SL/UK napisi NAZAJ, SLIKAJ in KAMERA imajo enake širine; dostopnost ohrani polne opise.

Podlaga: [Android Camera2 preview](https://developer.android.com/media/camera/camera2/camera-preview), [TextureView rotation codelab](https://developer.android.com/codelabs/android-camera2-preview), [AOSP CameraUtils – samodejno zrcaljenje sprednje kamere](https://android.googlesource.com/platform/frameworks/av/+/refs/heads/main/camera/CameraUtils.cpp).

## Preverjanje v teku

- VERIFIED: 1928 geometrijskih kontrol / 320 kombinacij velikosti, orientacije senzorja in zaslona; enakomerno merilo brez dodatnega obrata/zrcaljenja, brez praznih robov, omejena izbira toka.
- VERIFIED: 2003 obstoječih kontrol lastništva kamere in časovnikov ter 53 jezikovnih testov.
- IMPLEMENTED: izoliran preizkus dejanskih Android Matrix in PatientGallery v UID testnega pomočnika. Osem sintetičnih orientacij EXIF, koti slike, odstranitev metapodatkov, ohranjen izvirnik, zavrnitev poškodovane slike in zastarelega pacienta. Uspeh izvajanja še ni potrjen.
- IMPLEMENTED: emulatorjev preizkus podpisane nadgradnje in ogledala v SL/UK pri velikosti pisave 1,0 in 2,0; do izvedbe ni VERIFIED.
- VERIFIED na 978: preklop zadnja/sprednja, samo en aktivni odjemalec kamere in noben po zaprtju ogledala. To ni preverjanje novega APK.
- NOT_TESTED: podpisana 980 / 11168, fizična pravilnost novega živega predogleda in rezultat njegove fotografije. Osebnih fotografij še nismo ustvarjali ali spreminjali. Skoraj črn prejšnji predogled ni dokaz pravilne orientacije.

## Obseg

Spreminjajo se samo ogledalo, skupni kratki napisi in testi. Glavna mreža, osebne slike, govor, kontakti, klicna kamera, AI-kamera in lastništvo kamere niso namenoma spremenjeni. Neizvedeni regresijski preizkusi niso označeni kot uspešni. Kandidat je testni; skupni OTA, podpisovanje in rollback so nespremenjeni.
