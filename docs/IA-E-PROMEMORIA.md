# Fattibilità dell'IA e progetto dei promemoria (2026-11-23)

## 1. IA: cosa è possibile

Ricerca fatta sui siti di Google il 2026-11-23. Condizioni e limiti cambiano spesso: prima di sviluppare, ricontrollare le pagine ufficiali.

### Le tre strade
| Strada | Cosa fa | Costo | Limiti |
|---|---|---|---|
| **ML Kit (modelli piccoli sul telefono)** | OCR, etichette di immagini, estrazione di date/indirizzi/link, traduzione | Gratis, offline | Non genera testo |
| **ML Kit GenAI / Gemini Nano (AICore)** | Riassunto, riscrittura, descrizione di immagini, sul telefono | Gratis, offline, nessun invio a Google | Solo su telefoni selezionati (Pixel 10, alcuni Samsung S25/S26, Xiaomi, vivo, OnePlus...); funziona solo con l'app in primo piano; troppe richieste ravvicinate danno errore "occupato". Il telefono dell'utente va controllato sull'elenco ufficiale |
| **Gemini API (Google AI Studio / Firebase AI Logic)** | Tutto: riassunti, smistamento, ricerca per significato (embedding), descrizione di foto | Livello gratuito con limiti bassi "per prove", poi a pagamento a consumo (minimo 5 $ di credito prepagato, tetto di spesa mensile impostabile) | Serve una rete; i dati vanno a Google; la chiave non può stare nell'app |

### Il piano studenti
Le offerte per studenti (Google AI Pro gratis un anno, o AI Plus fuori dagli USA) sono abbonamenti ai prodotti Gemini (app, Gmail, Docs, archivio). **Nessuna fonte trovata dice che includano quota per la Gemini API dentro un'app.** L'API si usa con una chiave di AI Studio e ha il suo livello gratuito, separato dall'abbonamento. Conclusione: il piano studenti non serve per l'app; per provare basta il livello gratuito dell'API.

### Sicurezza della chiave
- Mai la chiave dentro l'APK (si estrae in minuti).
- Soluzione di Google: **Firebase AI Logic** con **App Check** (Play Integrity). L'app chiama Gemini tramite Firebase senza chiave. Il livello gratuito (piano Spark) si può usare senza collegare la fatturazione. Nota: le fonti discordano sulla data in cui App Check diventa obbligatorio (luglio o 2 novembre 2026): controllare nella console Firebase.
- Con la firma di debug (la nostra) Play Integrity è meno affidabile: per l'IA online servirebbe una firma definitiva.

### Cosa conviene fare, per funzione
| Funzione | Strada consigliata | Fattibilità |
|---|---|---|
| Testo dentro immagini (OCR), cercabile | ML Kit OCR sul telefono | Facile, gratis, offline, nessun problema di privacy |
| Etichette per foto ("cane", "ricetta") | ML Kit Image Labeling | Facile |
| Riconoscere duplicati | Nessuna IA: confronto di indirizzi normalizzati (già parziale) | Facile |
| Suggerire tag e collezione | Prima regole (sito, tipo, parole simili ai salvataggi già nella collezione), poi Gemini Nano dove c'è | Media |
| Titolo e riassunto breve | Gemini Nano dove c'è, altrimenti niente (o API, su richiesta) | Media: dipende dal telefono |
| Ricerca per significato | Embedding via API (costo e invio dati) oppure parole chiave migliorate | Difficile e delicata |
| Reminder "intelligenti" | Non serve IA all'inizio: bastano regole (vedi sotto) | Facile con le regole |

### Privacy (regole da rispettare)
- Tutto spento di serie, un interruttore per funzione nelle Impostazioni, consenso esplicito prima del primo invio a Google.
- Mai inviare salvataggi di collezioni private.
- Dove possibile solo sul dispositivo. Se non c'è Gemini Nano, la funzione si spegne o chiede il permesso di usare la rete.
- L'app deve funzionare identica senza IA.

### Proposta di ordine
1. OCR + etichette immagini sul telefono (ML Kit): ricerca per testo dentro le foto. Nessun costo.
2. Suggerimento di collezione e tag con regole.
3. Se il telefono lo supporta: titolo/riassunto con Gemini Nano.
4. Solo se serve e c'è una firma definitiva: Gemini API tramite Firebase AI Logic + App Check.

Fonti: pagine Google AI for Developers (prezzi e limiti della Gemini API), Android Developers Blog "On-device GenAI APIs with ML Kit and Gemini Nano", panoramica ML Kit GenAI, Firebase AI Logic (prezzi, App Check), pagine Google sulle offerte studenti.

## 2. Promemoria e notifiche: progetto

### Idea
Un salvataggio salvato e poi dimenticato non deve restare perso. Il promemoria **non cancella mai nulla**: l'utente toglie a mano quando ha finito (letto, ascoltato, copiato altrove).

### Cosa entra in "Da rivedere"
Un salvataggio entra se vale **almeno una** di queste:
1. **Fissato** (pin): importante, da verificare o usare. Riproposto ogni tanto finché resta fissato.
2. **Nuovo** (badge NEW): salvato e mai gestito.
3. **Mai aperto**: mai aperto da dentro Mind Me (né dal menu radiale né con "apri collegamento"), anche se non è nuovo né fissato. Serve un campo nuovo: `lastOpenedAt` / `openCount` (si aggiornano solo con l'apertura voluta, non con la semplice visita alla pagina).
Un'apertura "per sbaglio" non conta come lavoro fatto per i fissati: un fissato continua a comparire finché l'utente lo toglie dal pin o lo elimina.

Esclusi sempre: collezioni private, salvataggi silenziati, salvataggi in pausa (rimandati).

### Azioni su ogni voce
- **Apri** (registra l'apertura)
- **Fatto**: toglie dal pin e da "Da rivedere" (l'eliminazione resta una scelta separata e manuale)
- **Dopo**: rimanda di 1 giorno / 3 giorni / 1 settimana / data a scelta
- **Non notificare**: silenzia questo salvataggio (resta nella libreria)

### Notifiche
- Canale Android dedicato, permesso notifiche Android 13+ chiesto solo quando l'utente attiva i promemoria.
- Un solo riepilogo, non una notifica per salvataggio: "3 fissati e 2 nuovi ti aspettano". Toccandolo si apre la vista Da rivedere.
- Frequenza scelta dall'utente: ogni giorno / ogni 3 giorni / settimanale / spenta, e orario (default 19:00). Modalità "non disturbare": niente notifiche se la lista è vuota.
- Fissati: ricompaiono con ritmo più lento di nuovi e mai aperti (per esempio ogni 7 giorni), per non diventare rumore.
- Più passa il tempo senza che l'utente agisca, meno si insiste (si dirada), poi la voce passa a "Mai aperti, vecchi" senza notificare.
- Tecnologia: WorkManager (lavoro periodico) + notifica locale. Nessun server.
- Interruttori in Impostazioni: promemoria on/off, frequenza, orario, includere fissati / nuovi / mai aperti.

### Statistiche utili (locali)
Per ogni salvataggio: `lastOpenedAt`, `openCount`, `snoozedUntil`, `muted`. Servono anche per una futura schermata "Da rivedere" nell'app e per il Focus Mode (punto 12d).

### PC: estensione Chrome
- **Nessun promemoria o notifica sul PC** (deciso 2026-11-23). Al suo posto, una sezione "Libreria" in sola lettura (collezioni e salvataggi, apertura nel browser): vedi TODO.

### Da decidere
- Se "Mai aperto" vale anche per i salvataggi vecchi già presenti (al primo avvio sarebbero tutti "mai aperti": conviene partire da zero con una data di inizio).
- Se la notifica di Chrome sul PC serve o basta il numero.
- Cosa succede ai salvataggi di tipo file (foto/documenti): di norma esclusi dai "mai aperti", solo se fissati.
- Orario e frequenze di default.

## 3. Promemoria su un singolo link (idea del 2026-11-29, da progettare)

Un promemoria legato a un salvataggio scelto, anche gia aperto e usato: "a questo orario, su questo link succede qualcosa". Esempio: la pagina dei giochi gratis dell Epic Games Store, che cambia il giovedi verso le 17: l app ricorda di aprirla.

- Per un salvataggio: una volta, ogni giorno, in certi giorni della settimana (o ogni mese), a un orario scelto.
- La notifica apre il link o la pagina del salvataggio; azioni Apri / Dopo / Disattiva.
- Una vista tipo calendario, costruita sui salvataggi: non eventi, ma "in questo giorno e ora apri questo link".
- Si aggiunge al riepilogo "Da rivedere" (fissati, nuovi e mai aperti), che resta separato; anche il widget "Da rivedere" potra tenerne conto.
- Da decidere: permesso notifiche (Android 13+) e orari esatti (permesso a parte), cosa succede con le collezioni private, sincronizzazione tra dispositivi.
