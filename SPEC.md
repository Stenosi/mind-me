# Mind Me: specifica prodotto

App Android nativa (Kotlin + Jetpack Compose) per salvare "per dopo" link, immagini, video, documenti e testo
ricevuti dal menu Condividi di Android, organizzati in collezioni e tag. Tutto gratuito, nessun paywall, nessun limite artificiale.
Ispirata per funzionalità e stile a un'app esistente (riferimenti in ../tuckii-apk/ANALISI.md e screens/).
Codice, grafica, mascotte, testi e nome dell'app originale NON vanno riusati.

## Tipi di contenuto (campo `kind`)
| kind | Origine | Archiviazione | Anteprima |
|---|---|---|---|
| link | testo/URL condiviso | URL + metadati (titolo, descrizione, og:image, favicon, sito) | og:image, altrimenti lettera su colore |
| image | SEND image/* | copia in storage privato dell'app | immagine stessa |
| video | SEND video/* (migliora l'app originale che non lo accetta) | copia in storage privato | frame estratto (MediaMetadataRetriever) + icona Play |
| pdf | application/pdf | copia | prima pagina (PdfRenderer) |
| document | doc/xls/ppt/odf/txt/md/csv... | copia | icona per tipo + estensione |
| audio | audio/* | copia | icona + durata |
| text | testo semplice non URL | nel DB | primi caratteri |
| file | qualsiasi altro MIME | copia | icona generica + dimensione |
Condivisione multipla (SEND_MULTIPLE) supportata. Un link a reel/video (Instagram, YouTube, TikTok) resta `link` ma mostra Play sulla thumbnail.

## Schermate
1. Home: icone impostazioni / nuova collezione / ricerca, titolo personalizzabile (2 righe, max 24 car., vuoto = nascosto), campo "incolla link" + pulsante +, banner "N nuovi salvataggi da rivedere", griglia collezioni (card a cartella con linguetta colorata, icona, conteggio, badge NEW), ordinamento (Newest/Oldest/A-Z)
2. Nuova/modifica collezione (bottom sheet): nome max 40, 16 colori, 24 icone
3. Collezione: titolo + conteggi, griglia salvataggi (thumbnail, titolo, sito/favicon, badge NEW), pulsante Focus, menu (Aggiungi link, Seleziona, Crea sotto-collezione, Condividi collezione, Ordina), filtri per tipo e tag
4. Dettaglio: header con anteprima, pin, titolo modificabile, collezione + data, azione principale (Apri link / Apri file con app esterna), Condividi/Sposta/Aggiorna metadati/Elimina, descrizione, tag, note
5. Share sheet (Activity di ricezione leggera): anteprima, "Fissa", elenco collezioni (Unsorted preselezionata), Salva; schermata "Saved!" e chiusura che torna all'app d'origine
6. Focus: schede una alla volta, barra di avanzamento, precedente/successivo, apri
7. Ricerca: statistiche libreria, recenti, ricerca full-text su titolo/URL/descrizione/note/tag, filtri per tipo
8. Impostazioni: haptic, tema (sistema/chiaro/scuro), lingua, titolo home, promemoria, backup/ripristino, importa segnalibri (CSV/HTML/JSON), (opzionale) sync Drive, Elimina tutto, versione
9. Onboarding breve + guida "Come condividere"

## Funzioni (tutte gratuite)
Sotto-collezioni, tag riusabili con colore, pin, note, Focus, promemoria locali (WorkManager), condivisione di una collezione (export JSON/ZIP o testo),
backup/ripristino ZIP+JSON, import segnalibri, ricerca, Unsorted di sistema, ordinamento, selezione multipla (sposta/elimina/tag).
Sync Google Drive (appDataFolder) come fase finale opzionale; richiede progetto Google Cloud/OAuth dell'utente.

## Modello dati (Room), ispirato allo schema osservato
collections(id, name, color, icon, parent_id, is_pinned, is_system, sort_order, created_at, updated_at)
links→ items(id, kind, url, file_path, mime, size, title, description, thumbnail_url, thumbnail_local, favicon, site_name, notes,
  collection_id FK cascade, is_pinned, pinned_at, is_open, is_pending, created_at, updated_at)
tags(id, name unique, color), item_tags(item_id, tag_id)
Indici: collections(parent_id), items(collection_id), items(collection_id, created_at), items(collection_id, is_pinned)
Preferenze in DataStore. Nessun limite giornaliero/di quantità.

## Stack
Kotlin, Jetpack Compose + Material3 (componenti custom neobrutalisti), Navigation Compose, Room, DataStore, Hilt (o Koin), Coil (immagini/GIF/video frame),
Jsoup + OkHttp (metadati Open Graph, oEmbed opzionale), WorkManager, Kotlinx Serialization. minSdk 26, targetSdk 36. Font Sora (OFL) da Google Fonts.

## Design system
Tema chiaro (neobrutalista): sfondo #F9F9F9, bordi neri #111 3dp, ombra piena offset (4dp, 4dp) senza blur, angoli 14-16dp, sheet con angoli ~40dp,
giallo #FFD166, verde #06D6A0, rosa #FF5C8A, blu #4A90E2, viola #B07FFF, arancio #FF7A1A, lime #B5E04A.
Tema scuro (piatto): sfondo #121316, superfici #2D3037, bordi sottili grigi, niente ombre offset; Focus sempre scuro.
Palette collezioni (16): #F5C518 #FF5C8A #B07FFF #4A90E2 #00C9A7 #5DBA40 #B5E04A #FF7A1A #F2DEB0 #C9C9C9 #7A93B0 #D07BBF #B07D52 #1A1A1A #FF6B6B #6C63FF
Componenti da costruire: NeoCard, NeoButton (pressione = ombra che si riduce), NeoIconButton, NeoChip, NeoTextField, NeoSheet, NeoToggle, NeoProgressBar, NeoBadge.

## Fasi di sviluppo
0 Progetto Gradle + tema/design system + componenti Neo
1 Room + repository + collezione Unsorted + CRUD collezioni
2 Home + collezione + dettaglio (solo link manuale)
3 Receiver di condivisione + sheet di salvataggio + metadati
4 Immagini/video/PDF/documenti (copia file, anteprime)
5 Tag, note, pin, ricerca, Focus, promemoria
6 Impostazioni, tema, lingua, backup/ripristino, import segnalibri
7 Sotto-collezioni, selezione multipla, export collezione
8 (Opz.) Sync Drive, rifiniture, test, icona/nome definitivi
