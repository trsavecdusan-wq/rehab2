# Odobritev naprav za skupni profil

Ta postopek je namenjen pooblaščenemu skrbniku v zaupanja vrednem okolju. Za razvoj uporabljamo samo izmišljene profile. Vpis v klicno skupino ne daje pravice do podatkov profila. Telefon ne dobi ključa tablic.

## Pred prvo povezavo ali menjavo generacije

1. Preveri identiteto obeh naprav v zaščiteni seji, sveži šifrirani kopiji in poskus obnove. Od obeh zahtevaš svež popis. Primerjaj povezave, slike, napise in govor. Obe različici ostaneta ločeni do uporabnikove odobritve skupnega kataloga. Če se popis spremeni, začni pregled znova.
2. V zaščitenih nastavitvah klicev izvozi javno zahtevo vsake tablice. Primerjaj oznako naprave, lokalni profil, veljavno privolitev in kontrolno vsoto nespremenjene datoteke po neodvisni poti. Prek klepeta in Gita se ne pošilja niti teh datotek niti lokalnih kopij.
3. Pooblaščena oseba pripravi en pregledan manifest. Polja `id`, `epoch`, `members`, `retiredThrough` in `review` so določena v [izdajatelju](../tools/ProfileGrantIssuer.java). Za prvo generacijo je dovoljena samo vrednost 1. Ob menjavi uporabi naslednjo generacijo in trajno evidentiraj predhodno v `retiredThrough`. Uporabi potrjeni katalog, enolične člane z vlogo `tablet` in po en odobren popis ter časovno omejeno dovoljenje za vsakega člana. Časi so v milisekundah UTC, konec je izključen. [Sintetični primer](../tests/beta-s0/ProfileGrantIssuerTest.java) kaže pričakovano strukturo.
4. Izolirano orodje sprejme datoteko manifesta, mapo javnih zahtev in novo zasebno izhodno mapo. Ime vhodne datoteke sestavljata preverjeni odtis naprave in `.json`. V podmapi `reviewed` morajo biti tudi nespremenjeni bajti potrjenega indeksa `ReviewedCatalog.prepare` v `catalog.json` in za vsako napravo posebej sveža datoteka `<odtis naprave>.inventory` z izvirnim popisom SHA-256. Polji `review.catalog` in `review.inventories` sta SHA-256 teh datotek. Izvor, vsebino, svežino in pripadnost preveri neodvisno pred izdajo. Izdajatelj dvakrat preveri ujemanje bajtov in zavrne manjkajoč, prazen, povezan ali spremenjen vhod. Ob menjavi popisa ne prepisuj odtisov brez ponovnega pregleda. Vsi vhodi ostanejo na zasebnem preverjenem računalniku. Rezultat je po ena zapečatena datoteka na napravo in `group.json` za upravljavca. Iste generacije ne izdajaj večkrat. Ob nepopolnem izhodu ne aktiviraj nobenega dela. Primerjaj vse odtise z izhodnim manifestom. Izdajatelj sam ne vzdržuje registra že izdanih generacij.
5. Le odobreni skrbnik storitve lahko po varnostni kopiji konfiguracije posebej uveljavi preverjeni opis skupine. Obstoječih drugih skupin ne zamenjaj. Tablica preveri svoj paket proti vezavi strežnika, preden sprejme ključ v Android Keystore. Po neuspehu ostane lokalni komunikator dostopen. Uvoz ne spreminja dovoljenj mikrofona, kamere, klicev in nastavitev drugih naprav.

## Preklic

Najprej trajno zadrži staro generacijo za vse člane. Preveri zavrnitev novih zahtev, čakajoče dostave in poskus po ponovnem zagonu. Ob poznejši obnovi konfiguracije nikoli ne povrni dostopa že preklicani generaciji. Izloči preklicano napravo, preveri preostale člane in odobri nov ključ v novi generaciji. Če ostane samo ena tablica, skupni prenos ostane ustavljen. Že izročenih kopij ni mogoče odpoklicati s strežnika. Po menjavi ključa ni samodejnega uvoza starih osnutkov ali starih šifriranih sprememb.

## Obseg dokazov

Gostovani testi preverjajo popolnost odobritev, izolacijo prejemnikov, potek dovoljenja in zavrnitev po ponovnem zagonu s shranjenim pragom. Dokaz za obe fizični shrambi ključev, trajno posodobitev upravljavske konfiguracije, pregled dejanskega kataloga ter obnovitev v novi generaciji ostaja odprt. Noben korak tega dokumenta ni dovoljenje za poseg v produkcijo.

## Izločitev napačno pripisane izbire

V zaščitenih nastavitvah učenja izberi **Kdo izbira? → Preglej zadnjih 24 izbir**. Primerjaj čas in pomen. Pri glasbi in videu sta navedena vrsta in čas. Če dogodka ne prepoznaš zanesljivo, ga pusti. Z ukazom **Izloči iz učenja** ustaviš uporabo te izbire za predloge. Potrditev je za posamezen dogodek dokončna. Ne spremeni klinične zgodovine, ni pozitivni primer za drug profil in ne izbriše medijskih datotek.

Za skupni prenos popravkov mora upravljavec po ponovnem pregledu in s svežimi zahtevami vseh tablic odobriti `review.exchangeVersion = 3`. Vsaka zahteva mora podpirati `maxExchange = 3`. Pri obstoječi skupini je obvezna naslednja generacija z novimi odobritvami in preklicem stare generacije. Ne popravljaj aktivnega manifesta na mestu. Odobritev za različico 2 ne dovoljuje skupnega prenosa izločitev. V starejši skupini popravek učinkuje samo lokalno. Nikoli ne domnevaj, da je bil že prejeti podatek izbrisan na drugi napravi.

Različica 3 loči tok dogodkov od prejšnjega. V zaščitenem zapisu `progress` prenese le oznaki dogodka in cilja ter njuna časa. Dvojnik ne ustvari nove preference. Izločitev se upošteva tudi, kadar izbira prispe šele pozneje. Neznanih prehodov do trenutka popravka ne upoštevamo pri točkovanju. Po 1.024 aktivnih izločitvah iste privolitve se nadaljnji popravki ustavijo brez samodejnega brisanja. To mejo mora obravnavati skrbnik. Za novo generacijo je še vedno treba ločeno preveriti stare čakajoče spremembe na vsaki napravi, ključe in začetno stanje. Produkcijska odobritev ni bila izvedena.
