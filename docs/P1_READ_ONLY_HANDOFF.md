# P1 – varna priprava med čakanjem na EXTRA_HIGH

12. 12. 2026. **Bralni pregled, brez sprememb aplikacije ali pacientovih podatkov.** P0 je pojasnil razlike modulov in videza; to ne dokazuje vzroka manjkajočih osebnih ikon.

| Obstoječa pot | Opaženo v kodi | Kaj mora dokazati P1 |
|---|---|---|
| `AacLocalJsonLoader.loadItems` | Ob manjkajočem/neberljivem/praznem katalogu vrne sistemski nadomestni nabor. Pregledana metoda ne briše izvirnika. | Ali se je pri prizadetem profilu zgodil nadomestni prikaz; ali osebni izvirnik še obstaja in zakaj ni berljiv. |
| `AacHomeLayout.catalog` | Starter + stored, združevanje z `associateBy(id)`; kasnejši zapis istega ID prevlada. Nato dekoracija, GridV4 in osnutki. | Popis kolizij in izvora vsakega ID pred/po posameznem sloju; izgubljen zapis ločiti od zakritega. |
| `AacHomeLayout.homeItems` | Dodatni koreni zahtevajo korensko oznako, help ali placements; prvi nabor je posebej urejen. | Dosegljivost vseh ravni, tudi ne-korenskih vozlišč in deljenih otrok, ne samo 25 glavnih. |
| `AacGridV4.overlay` | V pomnilniku združi otroke, za NE/NE RAZUMEM namerno odstrani samo to pot. Spreminja tudi navigacijske/korenske lastnosti; izvornih slik v tej metodi ne prepisuje. | Ali namerno odstranjena pot pusti druge otroke brez dostopa; ohraniti dogovorjeno obnašanje NE/NE RAZUMEM in druge poti. |
| `AacIconPresentation` | Predstavitveni nastavitvi hidden/light sta vezani na UUID; to ni katalog vseh ikon. | Slediti njuni dejanski uporabi pri izrisu, ločiti skritje slike od izbrisa podatka. |

Naslednje varno dejanje je popis starih razpoložljivih kopij in orodij za bralni pregled drevesa, nato primerjava istega UUID med viri. Predpisani sprejem je v [P1 načrtu](DEVELOPMENT_PLAN_P0_P14.md). Vse zgornje točke so preverjena opažanja kode, **ne potrjen vzrok incidenta**. Obnovitev, migracije, prepisovanje katalogov ali uvoz Soča čakajo na zahtevano spremembo zahtevnosti in dokaze o izvoru.
