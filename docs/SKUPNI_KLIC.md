# Skupni klic · tablica in dva stika

Stanje: pripravljeno v kodi, privzeto izklopljeno. Ni na živem strežniku in ni preizkušeno na napravah.

## Kako deluje

- Obstoječi klic v dvoje je nespremenjen. Tretji stik je drugi navaden klic tablice, vezan na prvega s poljem `join`.
- Telefona med seboj povežeta sliko in zvok neposredno (`mesh`). Tablica ne posreduje njunega pogovora.
- Največ trije udeleženci. Doda lahko samo tablica, ki vodi klic. Klicani lahko stik le predlaga, potrdi se na tablici s sliko, ✓ in ✕.
- Izbrana beseda in slika s tablice gresta obema. Pripravljeni sta v jeziku prvega stika, drugi sliši isti posnetek.
- Mikrofon in kamera se zajameta enkrat. Zapora mikrofona med govorom tablice velja za obe povezavi.
- Ob povabilu tretjega se prepis v obeh klicih ustavi in se do konca ne more vklopiti. Prej zbrane vrstice prepisa se zavržejo.
- Igre ostanejo med tablico in prvim stikom.
- Če odide drugi stik, se prvi klic nadaljuje. Če konča prvi stik ali tablica, se konča vse.
- Starejša različica telefona se lahko pridruži tablici, drugega stika pa ne vidi in ne sliši.

## Vklop

Skrbnik: Nastavitve → klici → SKUPNI KLIC. Vklop klicanemu pokaže imena dovoljenih stikov. Najprej mora biti nadgrajen strežnik.

## Preverjeno

- `backend/call-group.test.mjs`: pravice, vloge, odhod, potek, prepis, preklic stika in omejitev zahtev.
- `tests/video-calls/group-test.mjs`: trije brskalniki z izmišljenimi kamerami, šest smeri slike in zvoka, beseda obema, odhod in starejši telefon.
- `tests/video-calls/browser-test.mjs`: klic v dvoje z obeh strani, s prepisom in brez njega.

## Še odprto na napravah

Odmev z dvema zvočnikoma, obremenitev in segrevanje SM-T575, mobilno omrežje s TURN, vrtenje zaslona, prekinitev omrežja med tremi ter preglasitev vmesnika `NativeCall` v okvirju Android WebView. Če neposredna povezava med telefonoma dokončno odpove, se v istem skupnem klicu ne vzpostavi znova. Za ponovitev je treba drugi stik odstraniti in znova dodati.
