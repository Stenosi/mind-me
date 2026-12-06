# Guida How To "Modelli 3D"

Stato: **nell'app** (`ui/settings/GuideAnimations3d.kt`, `Models3dAnimation`), pubblicata con la 0.9.1. Regole delle animazioni: `GUIDE-ANIMAZIONI.md`. Animazione da aprire in un browser: `guide-animations/modelli-3d.html` (`?t=9.5` ferma un istante). Come la guida dei widget: tre blocchi numerati che si premono (quello in scena è giallo, un tocco salta a quella parte).

## Dove sta

How To, sezione "Trovare e muoversi", dopo "Cosa fanno i widget".

## Testi

| Chiave | Italiano | English |
| --- | --- | --- |
| `models_guide_title` | Modelli 3D | 3D models |
| `models_guide_summary` | Ruota un modello e scegli l’anteprima | Turn a model and choose its preview |
| `models_guide_open_name` / `models_guide_open` | Aprilo: tocca l’immagine. Un dito lo ruota, due dita lo ingrandiscono e lo spostano. Va con GLB, GLTF, STL, OBJ, FBX e BBMODEL. | Open it: tap the picture. One finger turns it, two fingers bring it closer and move it. Works with GLB, GLTF, STL, OBJ, FBX and BBMODEL. |
| `models_guide_turn_name` / `models_guide_turn` | Raddrizzalo: il tasto di rotazione lo gira di 90° se è stato salvato storto. | Straighten it: the turn button spins it by 90° if it was saved lying down. |
| `models_guide_preview_name` / `models_guide_preview` | Scegli l’anteprima: «Usa come anteprima» salva ciò che sta tra le due righe, e il modello riparte da quella vista. | "Use as preview" keeps what is between the two lines, and the model will start from that view. |

Si usano anche `model_turn`, `model_use_preview` e `model_preview_saved` (i testi dei tasti veri).

## Storyboard (17 s, 411 x 490)

| Secondi | Blocco | Cosa succede |
| --- | --- | --- |
| 0 – 7 | Aprilo | la pagina del salvataggio con l'anteprima (il modello sdraiato); tocco sul tasto ingrandisci; il dito trascina verso destra e il modello ruota nello stesso verso; due cerchi di contatto ingrandiscono |
| 7 – 9,45 | Raddrizzalo | tocco sul tasto di rotazione: il modello si alza |
| 9,45 – 17 | Scegli l'anteprima | tocco su «Usa come anteprima» (il tasto diventa «Anteprima salvata»); chiusura; l'anteprima nella pagina cambia |

Il modello è un pupazzo di blocchi disegnato con una piccola proiezione 3D (nessuna immagine). Misure e icone sono quelle dell'app (`NeoComponents.kt`, `ItemScreen.kt`, `ModelViewer.kt`; le icone sono i tracciati di Material Icons). Il visore è alto quanto uno schermo vero (862 senza barra di stato), più della cornice: la vista si sposta in verticale per seguire il dito.

## Provato

Emulatore (Android 16, tema chiaro, inglese): il ciclo intero e il salto dai blocchi. Non ancora guardata: tema scuro, italiano, un telefono vero.
