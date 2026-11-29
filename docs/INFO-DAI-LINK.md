# Quali informazioni in più si possono avere dai link

Prova fatta il 2026-11-29 chiedendo poche pagine pubbliche con l'identità dell'app (nessun travestimento, nessun accesso, un solo tentativo a pagina). I siti cambiano: prima di scrivere il codice di un sito, riprovare.

## Cosa si ottiene

| Sito | Da dove | Informazioni in più | Affidabilità |
| --- | --- | --- | --- |
| YouTube | pagina del video: `<meta itemprop="duration">`, `datePublished`, `userInteractionCount` (l'oEmbed già usato non le ha) | durata (`PT10M35S`), data di pubblicazione, visualizzazioni, mi piace | buona; serve una seconda richiesta, pagina di circa 700 kB |
| Vimeo | oEmbed già usato | **durata** (secondi), data di caricamento, descrizione | ottima, **nessuna richiesta in più** |
| TikTok | dati nella pagina già scaricata | **durata**, data, mi piace, commenti, condivisioni, visualizzazioni, nome del brano | buona, **nessuna richiesta in più** |
| Spotify | meta `music:*` della pagina | durata, album, artista, data di uscita | buona |
| SoundCloud | oEmbed | titolo, autore, copertina, descrizione (niente durata) | buona |
| Wikipedia e siti con dati `ld+json` | pagina | data di pubblicazione e di modifica, a volte autore | varia da sito a sito |
| Pagine di sezione di giornali (BBC, The Verge) | pagina | nulla di utile sulla pagina di sezione; i singoli articoli non sono stati provati | da riprovare |
| Instagram, Reddit | pagina | nulla senza accesso | non fattibile senza accesso, e non lo aggiriamo |

## Cosa conviene

1. **Durata dei video e dei brani** (Vimeo e TikTok gratis, Spotify e YouTube con poco): è il dato più utile, si mostra sulla scheda accanto al pulsante Play ("10:35") e aiuta a scegliere cosa guardare.
2. **Data di pubblicazione**: utile nella pagina del salvataggio, accanto all'autore.
3. **Visualizzazioni e mi piace**: invecchiano subito e occupano spazio. Sconsigliati.

## Come si farebbe

- Due campi nuovi nel database: `durationSeconds` e `publishedAt` (migrazione Room alla versione successiva).
- Aggiungerli ai campi sincronizzati e al backup, con l'assenza accettata per i dati vecchi (come per `isPrivate`).
- `MetadataFetcher`: leggerli dove già si scarica la risposta (Vimeo, TikTok, pagine generiche). Per YouTube chiedere anche la pagina, solo per la durata.
- L'estensione di Chrome deve ignorare o mostrare i campi nuovi senza cancellarli.
- I salvataggi già presenti si completano con il ricontrollo prudente all'avvio, pochi alla volta.
- Video salvati come file: la durata si legge nel telefono con `MediaMetadataRetriever`.

Stima: circa mezza giornata per la durata, poco di più per la data.
