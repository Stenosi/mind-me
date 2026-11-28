# Animazioni delle guide How To: regole base

Decise il 2026-11-23 insieme all'utente partendo dal prototipo del menu rapido (`guide-animations/menu-rapido.html`, aprilo in un browser). Valgono per tutte le animazioni future.

## Principi
- **Fedeltà totale**: l'animazione deve sembrare una registrazione dello schermo dell'app vera, uno a uno. Si ricostruisce con i componenti reali (`CollectionTile`, `neoSurface`, colori e font del tema), mai con disegni inventati.
- **Meno testo**: l'animazione sostituisce le parole; restano al massimo poche righe.
- **Dati anonimi**: mai le collezioni o i link dell'utente. Nomi generici (Libri, Viaggi, Ricette, Sport, Film, Idee), colori diversi dai suoi, alcune tessere con NEW e altre senza. I nomi sono in `strings.xml` (en + it).
- **Niente barra di stato** (ora, wifi, batteria): solo l'interfaccia dell'app.
- Prima in bianco e nero per il dito, poi eventualmente a colori.

## Il dito
- Disegno vettoriale: dito bianco con contorno nero 2,5 e ombra morbida, larghezza 78, lunghezza 170, punta in alto; inclinato di 20 gradi in senso antiorario (il corpo del dito arriva dal basso a destra).
- Polpastrello molto arrotondato; **base con angoli leggermente arrotondati** (raggio 14, meno del polpastrello).
- Unghia: piccola forma chiara in punta. Nocca: **linea grigia (35% di nero) corta e leggermente curva, al centro del dito**, con spazio dai bordi (mai da lato a lato).
- Arriva da fuori schermo in basso a destra, si muove con curva dolce (0,8 s), si ferma sul punto di tocco.

## Il "hold" (tocco tenuto)
- Mentre il dito è premuto compare **un cerchio di contatto** di 52, bianco al 40% con bordo scuro al 55%, che appare con una piccola crescita (0,15 s).
- **Ordine dall'alto: dito, cerchio, pagina** (il cerchio sta SOTTO il dito, sopra la pagina).
- Durante la pressione il dito si rimpicciolisce al 93% e la sua ombra si accorcia.
- Rilascio: il dito si abbassa di 60, svanisce in 0,3 s e il cerchio sparisce.
- Pressione lunga = 260 ms come nell'app, poi il menu si apre.

## Il menu rapido (riferimento fedele a `RadialMenu.kt`)
- Sfondo oscurato al 62% (0,22 s). La tessera si solleva a 1,05 e ruota 2,5 gradi con rimbalzo.
- Bottoni da 56, raggio 112, passo 44 gradi, escono dal centro della tessera con rimbalzo, a scaglioni di 35 ms; sulla colonna sinistra si aprono a destra. Ordine: Pin, Modifica, Condividi, Elimina.
- Bottone sotto il dito: giallo, scala 1,25, e il nome in maiuscolo, bianco, 38, accanto. Al rilascio: scala 1,35, gli altri al 40%; poi tutto rientra nel centro a ritroso (30 ms tra uno e l'altro).
- Risultato mostrato: la collezione fissata sale in cima (animazione di riordino) e ha la puntina.

## La telecamera (zoom)
- Zoom 1,35 che parte alla pressione e **segue il dito** (con un piccolo ritardo) fino al rilascio, poi torna a 1 in 0,8 s. Non deve mai mostrare il vuoto fuori dalla schermata. Interruttore per spegnerlo nel prototipo.

## Loop
- Ciclo di circa 9 s: 5 s di azione, poi 4 s fermi sul risultato, dissolvenza e ricomincia.

## Nell'app
- Implementazione Compose in `ui/settings/GuideAnimations.kt` (`QuickMenuAnimation`): una sola linea temporale in loop, tutto calcolato dal tempo, misure uguali al prototipo.
- Si mostra in cima al foglio della guida, al posto del testo introduttivo.

## Proporzioni e inquadratura (valgono per tutte le guide)

- Ogni animazione ha le stesse proporzioni di "Menu rapido": 411 x 490, scalate sulla larghezza del foglio.
- La vista segue sempre il dito: ciò che si tocca, e ciò che cambia per quel tocco, deve restare inquadrato. Se la schermata è più alta, la camera si sposta anche quando non è zoomata.
