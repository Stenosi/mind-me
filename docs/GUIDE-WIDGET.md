# Guida How To "Cosa fanno i widget" (bozza)

Stato: **nell'app** (approvata il 2026-11-29; `ui/settings/GuideAnimationsWidgets.kt`). Prototipo animato: `guide-animations/widget.html` (aprilo in un browser; `?t=9.5` ferma un istante). Regole delle animazioni: `GUIDE-ANIMAZIONI.md`.

La guida per aggiungere i widget non si fa (deciso il 2026-11-29).

## Dove sta

How To, sezione "Trovare e muoversi".

## Testi

| Chiave | Italiano | English |
| --- | --- | --- |
| `widgets_guide_title` | Cosa fanno i widget | What each widget does |
| `widgets_guide_summary` | Salva, apri e riscopri dalla Home | Save, open and rediscover from the home screen |
| `widgets_guide_quick` | salva il link copiato in Da ordinare, o apre la ricerca. | saves the copied link to Unsorted, or opens search. |
| `widgets_guide_pinned` | le collezioni con la puntina. Per quelle private serve l'accesso. | your pinned collections. Private ones ask who you are. |
| `widgets_guide_review` | prima i salvataggi fissati, poi quelli mai aperti. | pinned saves first, then the ones never opened. |
| `widgets_guide_rediscover` | un vecchio salvataggio, diverso ogni giorno. | one old save, a different one every day. |
| `widgets_guide_hint_paste` | Salva il link che hai copiato | Saves the link you copied |
| `widgets_guide_hint_search` | La lente apre la ricerca | The magnifier opens search |
| `widgets_guide_hint_open` | Un tocco apre la collezione | One tap opens the collection |
| `widgets_guide_hint_private` | Le private chiedono l'accesso | Private ones ask who you are |
| `widgets_guide_hint_order` | Fissati, poi mai aperti | Pinned, then never opened |
| `widgets_guide_hint_leaves` | Aperto: esce dall'elenco | Opened: it leaves the list |
| `widgets_guide_hint_daily` | Un vecchio salvataggio al giorno | One old save a day |

Davanti a ogni riga l'app mette in grassetto il nome del widget. Sono blocchi numerati come nelle altre guide, ma si premono (effetto 3D): quello del widget in scena è giallo, e toccandone uno l'animazione salta lì.

## Storyboard (25 s, 411 x 490)

| Secondi | Widget | Cosa succede |
| --- | --- | --- |
| 0 – 7 | Salva al volo | **Incolla e salva** si abbassa e compare il messaggio; la lente apre la ricerca; **Indietro** |
| 7 – 14 | Collezioni fissate | si apre **Ricette**; poi **Idee**, privata, con la schermata che chiede l'accesso |
| 14 – 20 | Da rivedere | si apre un salvataggio nuovo; al ritorno **esce dall'elenco** |
| 20 – 25 | Riscopri | si apre il salvataggio del giorno |

## Provato sull'emulatore (0.7.0 + icone nuove, Android 16, launcher Pixel)

- I quattro widget aggiunti alla Home; misure del prototipo prese dalle schermate.
- Incolla e salva, lente, collezione normale, collezione privata con PIN, riga di Da rivedere, Riscopri: tutti aprono quello che la guida mostra.
- Un salvataggio aperto esce da Da rivedere; il link incollato vi compare.
- Con il blocco dell'app: Collezioni fissate, Da rivedere e Riscopri mostrano "Bloccato"; Salva al volo resta uguale.
- Da tenere presente: con tre o piu collezioni fissate, alla misura iniziale (una riga) la seconda riga si vede tagliata finche non si ingrandisce il widget.

## Nell'app

Provata su emulatore: tema chiaro in italiano e tema scuro in inglese, tocco sulle righe per saltare al widget, nessun errore dell'app. Da guardare su un telefono vero per la fluidita.
