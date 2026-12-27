# AI pripravi, skrbnik potrdi

Stanje: pripravljeno v kodi. Ni na živem strežniku in ni preizkušeno na napravah.

- **Aplikacija se uči od pacientke.** Če se po vprašanju vidno premakne in nato sama izbere DA, NE ali NE RAZUMEM, se zapiše par gib–izbor. Šele po najmanj petih takih izborih, od katerih se ujemajo vsaj štirje od petih, skrbnik dobi predlog njenega pravila.
- Potrjeno pravilo ob istem gibu samo označi sličico. Nikoli ne govori, ne izbere in ne odpre ničesar. Če se njeni poznejši izbori ne ujemajo več, pravilo samo preneha.
- AI opisuje samo viden gib. O čustvih, bolečini ali želji ne sklepa. Razumevanje ni potrjeno.
- **Nove ikone.** Iz pogovora v okolici AI pripravi sliko, napisa, izgovor, pomen in mesto (`/v1/drafts`). Skrbnik ima POTRDI, PRIPOMBA in NE. Po pripombi AI osnutek popravi; slika se zamenja samo, če je to potrebno.
- **Kamera.** V okolici pogleda, ko nekdo govori, ob prepoznanem vprašanju pa takoj. V videoklicu pogleda približno vsakih 12 sekund in ob prepoznanem vprašanju. Potrebna je nova izrecna privolitev; prejšnja je veljala samo za posamezne vzorce. Znak 👁 ● je ves čas viden, dotik opazovanje za ta klic ustavi.
- Stari strežnik poti `/v1/drafts` nima. Osnutki takrat čakajo nespremenjeni.
- Pravila so v šifrirani bazi profila, brez besed, slik in posnetkov. Izbris učenja jih izprazni.
- **Preverjanje DA in NE.** Po izboru DA ali NE pri hrani, pijači ali kraju lahko aplikacija pokaže še dve sličici in »nič od tega«. Mesto sličic se menja. Če se izbora ne ujemata, se gib tega odgovora ne upošteva. Največ enkrat na 10 minut in osemkrat na dan. Bolečina, pomoč in stranišče se nikoli ne preverjajo.
- **E-pošta.** Predlogi, ki čakajo na pregled, gredo sproti nastavljenim prejemnikom, največ trije v enem sporočilu in največ vsakih 10 minut. Večerno poročilo dobi števila preverjenih odgovorov in opaženih gibov. Sporočilo ničesar ne potrdi. Oboje je privzeto izklopljeno. Dokler strežnik nima svoje vrste sporočila, je v zadevi »poročilo klica«.
- **Samo dodajanje.** AI obstoječih ikon ne spreminja, ne zamenja, ne premakne in ne briše. Nova podikona pride na konec obstoječega menija, nova glavna ikona za vse druge. Ikona, ki zdaj govori, ne more postati meni.
- **Brez slišanega stavka.** Sprotni mail vsebuje samo sliko, napis, izgovor in mesto ter opažene gibe. Slišani stavek je viden samo na tablici. Odločitev lastnika 27. 12. 2026.
