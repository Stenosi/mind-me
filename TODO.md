# SaveForLater: cose da fare

Riferimento funzionale: `SPEC.md`. Riferimento visivo: `../tuckii-apk/screens/` e `../tuckii-apk/ANALISI.md`.

## Da provare dall'utente (già implementato)
- Condivisione di foto, più foto, video, PDF e documenti dal vero menu Condividi (finora provato solo link e testo)
- Aprire e condividere un file salvato da "Open" e "Share"
- Note, rinomina titolo, elimina salvataggio, rinomina e elimina collezione dal menu ⋮
- Tema scuro nelle schermate nuove (Impostazioni, How To)

## Prossimi passi, in ordine
(Ricerca fatta: lente nella home → campo, card "Your library" con Collections/Saves/Pinned/Tags, recenti, risultati dal vivo, filtri e tag; pressione lunga su un tag per eliminarlo. Cerca in titolo, indirizzo, descrizione, note, sito, autore e tag dei salvataggi, e nei nomi di collezioni e tag; maiuscole e accenti ignorati, ogni parola deve combaciare.)
(Multilingua fatto: inglese e italiano in `res/values/strings.xml` e `res/values-it/strings.xml`. Ogni nuovo testo va aggiunto e TRADOTTO in tutte le lingue implementate (oggi en e it), e letto con `s(R.string...)` / `plural(R.plurals...)`. Altre lingue: basta una nuova cartella `values-xx`, un `AppLanguage` e una bandiera. Da rivedere: `ui/debug/ComponentGallery.kt` resta in inglese, i testi dei siti (titoli dei link) non si traducono.)
(Il menu radiale con pressione lunga per collezioni e salvataggi è fatto; la modifica di nome, icona e colore passa da lì.)
00. **Rivedere in futuro "Share Collection"** (menu ⋮ della collezione). Oggi c'è il foglio "Choose what to share" come nell'originale (Root only / All links, "Share now"), ma:
    - condivide solo un testo con il nome della collezione e i link; foto, video e documenti non sono inclusi (il foglio lo dice)
    - "Root only" e "All links" per ora danno lo stesso risultato, perché le sotto-collezioni non esistono ancora
    - da decidere: formato della condivisione (solo testo, file importabile dall'app, pagina web), se includere anche i file, come gestire i salvataggi di tipo testo, anteprime, e una guida in How To
    - nell'originale il pulsante è a pagamento (corona Pro); da noi è gratuito
6. **Promemoria "N new saves waiting"**: banner nella home + notifica locale (WorkManager), collegato all'impostazione già presente
7. **Sotto-collezioni** e **selezione multipla** (sposta, elimina, tag)
8. **Condividi una collezione** (esporta JSON/ZIP o testo)
9. **Backup e ripristino** ZIP + importazione segnalibri (CSV/HTML/JSON); il selettore file di sistema si apre come nell'originale
10a. **Copertine (miniature) per i link** (a step). **Fatto (passo 1)**: YouTube e Vimeo dal servizio ufficiale (titolo, autore, copertina), TikTok dai dati pubblici della pagina (didascalia, autore, copertina), copertine scaricate e salvate nel telefono (restano offline e non scadono), campo autore nella pagina del salvataggio, ricontrollo all'avvio dei link già salvati, e per i link senza immagine il logo del sito su una tessera bianca al posto della lettera (il badge Play dell'app compare solo sui file video salvati nel telefono; i video da link mostrano l'immagine del sito così com'è, perché Instagram ci disegna già il suo Play). **Resta**: (passo 2) scelta a mano della copertina dalla galleria, per esempio per Instagram e Threads, che non danno nessuna immagine pubblica: provato, restano solo logo + nome; (passo 3) copertine per link a immagini dirette (`.jpg`, `.png`...), PDF e documenti online, X e Reddit, tasto Refresh che riprova la copertina; (passo 4) mostrare durata e conteggi dove i siti li danno. Regole: niente identità finte per aggirare blocchi, niente servizi di terzi per le anteprime, solo dati che il sito mostra a chiunque
    - link a video e a reel (Instagram, YouTube, TikTok, X, Facebook...): provare `og:image`, `twitter:image`, poi l'oEmbed del sito (`thumbnail_url`) e, dove serve, un servizio di anteprima; se niente funziona, restare sulla lettera ma con il badge Play
    - link a immagini dirette (`.jpg`, `.png`, `.webp`, `.gif`): usare l'immagine stessa come copertina
    - link a pagine generiche: oltre a `og:image`, provare la prima immagine grande della pagina, poi la favicon grande o l'apple-touch-icon
    - link a PDF e documenti online: prima pagina, se scaricabile
    - immagini e video salvati da file: verificare che la copertina si generi sempre (video: fotogramma, ora a 1 secondo; PDF: prima pagina), anche per formati insoliti
    - pulsante Refresh e riprova automatica all'avvio per i link rimasti senza copertina; salvare la copertina in locale così resta anche offline
    - da tenere presente: rispetto dei diritti e dei termini dei siti (niente scraping aggressivo, solo i metadati pubblici che l'utente può vedere)
10c. **Collezioni private protette** (idea, da strutturare): una collezione che si apre solo dopo aver confermato la propria identità. Cosa offre Android di serie, senza librerie di terze parti:
    - **BiometricPrompt** (libreria `androidx.biometric`): impronta, volto o altro sensore biometrico, con ripiego sul PIN, sulla sequenza o sulla password dello schermo del telefono (`DEVICE_CREDENTIAL`). Nessun dato biometrico passa dall'app: Android risponde solo "riuscito" o "non riuscito"
    - **Android Keystore**: chiave crittografica legata all'autenticazione, per cifrare davvero i contenuti delle collezioni private (non solo nasconderli). Opzione più sicura, ma più lavoro: va cifrato il database di quelle collezioni e i file copiati
    - **FLAG_SECURE**: impedisce screenshot e anteprima nella schermata dei recenti mentre si guarda una collezione privata
    Da decidere quando si struttura: per ogni collezione o un'area unica "Private"; ripetere la richiesta a ogni apertura o dopo un tempo (per esempio 1 minuto); cosa si vede nella home (nome e contatore nascosti? icona lucchetto?); se i salvataggi privati compaiono nella ricerca, nel Focus e nei promemoria (di norma no); come si comporta la condivisione verso una collezione privata; cosa succede se si cambiano o si tolgono le impronte (la chiave del Keystore viene invalidata); backup ed esportazione; una guida nella pagina How To
10d. **Info più ricche dai link** (collegato al punto 10a): fatto autore e didascalia per TikTok e YouTube (la didascalia diventa il titolo). Resta: durata e conteggi (mi piace, commenti) dove il sito li dà; per Instagram e Threads il sito non dà nulla senza accesso, quindi restano titolo generico, logo e la possibilità di scrivere un titolo a mano
10k. **Altri formati di file da supportare e riconoscere** (oggi: immagini, GIF, video, PDF, documenti, fogli di calcolo, presentazioni, audio, archivi, altro): **modelli 3D** (`.glb`, `.gltf`, `.obj`, `.stl`, `.fbx`, `.usdz`; anteprima e visualizzatore con rotazione, icona dedicata), e-book (`.epub`, `.mobi`), file di codice e di dati (`.json`, `.xml`, `.md`, `.py`...), font (`.ttf`, `.otf`), disegni e vettoriali (`.svg`, `.ai`), progetti di design (`.psd`, `.fig`), sottotitoli, calendari e contatti (`.ics`, `.vcf`), pacchetti app (`.apk`), file di database. Per ogni gruppo servono icona (`FileGroup` in `ui/ItemUi.kt`), anteprima se possibile, e un'azione di apertura
11. **Onboarding** breve
12. **Mascotte** (facoltativa): nome dell'app deciso, **Mind Me**, e icona scelta (quella attuale). Resta solo un'eventuale mascotte originale (non riusare quella di Tuckii)
12b. **Notifiche** (oltre al promemoria "N new saves waiting" del punto 6): da decidere quali, per esempio promemoria periodico dei salvataggi non ancora visti, conferma di un salvataggio fatto in background; richiedono il permesso notifiche di Android 13+ e un canale dedicato. Ogni notifica va collegata a un interruttore nelle Impostazioni
12c. **Widget** nella schermata Home di Android (da decidere cosa mostra): campo "incolla link" per salvare al volo, ultimi salvataggi, collezioni fissate. Probabile uso di Jetpack Glance. Valutare una guida su come aggiungerlo
12d. (Opzionale) **Focus Mode**: schermata scura a tutto schermo per rivedere i salvataggi di una collezione uno alla volta. Pulsante giallo accanto al menu ⋮ della collezione; in alto il nome della collezione con la posizione (per esempio "DESIGN 03 / 13") e una barra di avanzamento gialla; al centro una card grande con anteprima, collezione, titolo e tag; frecce precedente/successivo (e scorrimento di lato) e pulsante Apri. Aprire un salvataggio nuovo qui toglie il badge NUOVO. Si collega al promemoria "N salvataggi in attesa" (punto 6). Schermate di riferimento nell'analisi dell'app originale (punto 6 di ANALISI.md). Stima: circa un giorno
13. (Opzionale) **Sincronizzazione Google Drive** (appDataFolder): richiede un progetto Google Cloud e un client OAuth dell'utente
13b. **Informarsi sull'AI di Google per funzioni intelligenti** (ricerca da fare prima di qualsiasi sviluppo; l'utente ha il piano Google per studenti). Possibili usi, tutti **attivabili/disattivabili** dalle Impostazioni:
    - **Reminder intelligenti**: ricordare al momento giusto i salvataggi non visti, scegliendo quali e quando in base al contenuto e alle abitudini
    - **Smistamento automatico**: proporre o scegliere la collezione giusta per un nuovo salvataggio, suggerire tag, riconoscere duplicati
    - **Riassunti e titoli**: titolo e descrizione quando mancano (per esempio per i reel senza metadati), riassunto breve di una pagina o di un PDF
    - **Ricerca per significato**: trovare un salvataggio da una frase, non solo dalle parole esatte
    - **Dagli allegati**: testo dentro le immagini (OCR), descrizione di foto, etichette per i video
    Cose da verificare nella ricerca:
    - le opzioni di Google: **Gemini API** (Google AI Studio e Firebase AI Logic), **modelli sul dispositivo** (Gemini Nano tramite ML Kit GenAI/AICore, disponibile solo su alcuni telefoni) e le **API ML Kit on-device** (OCR, etichettatura immagini, estrazione di entità, traduzione), che funzionano offline e gratis
    - **cosa copre davvero il piano studenti**: di norma è un abbonamento ai prodotti Gemini per uso personale (app, Gemini in Gmail/Docs), mentre l'uso via API dentro un'app è un'altra cosa, con quote e costi propri (livello gratuito limitato, poi a pagamento). Da controllare sul sito di Google, perché condizioni e limiti cambiano
    - **privacy**: cosa viene inviato a Google (testo dei link, immagini, note), consenso esplicito dell'utente, modalità solo-sul-dispositivo quando possibile, niente invio dei salvataggi nelle collezioni private (10c)
    - **chiavi API**: mai dentro l'app; se serve un servizio online, passare da un backend o da Firebase con controllo dell'app (App Check)
    - costi e limiti d'uso se un giorno l'app sarà pubblica, e cosa succede quando la quota finisce (l'app deve continuare a funzionare senza AI)
    Da decidere dopo la ricerca: quali funzioni valgono lo sforzo, se partire con quelle sul dispositivo e se aggiungere una guida in How To
14. Test automatici (Room, MetadataFetcher, kindFor, normalizeUrl) e verifica con R8/release

## Idee future (scelte fatte, ma in un futuro lontano)
- **Estensione per Chrome**: per aggiungere alla propria raccolta i media trovati online (link, immagini, video) direttamente dal browser del PC
- **App per Windows 11** per gestire tutto (sfogliare e organizzare collezioni e salvataggi) e per mandare notifiche, per esempio i promemoria dei salvataggi non ancora visti, e altro
- Tutto questo collegato all'app mobile (stima: grande, da progettare). Fattibile: richiede un modo per tenere sincronizzati i dati e un'app o estensione sul PC. Strade da valutare:
  - *Estensione per Chrome/Edge* (la più rapida e utile): pulsante "salva nel mio archivio" per link e pagine dal browser del PC, più una pagina per sfogliare le collezioni
  - *App desktop vera*: con Kotlin Multiplatform e Compose Multiplatform si può riusare buona parte del codice e dello stile (Room supporta già più piattaforme); alternativa web (Tauri o Electron) con più lavoro duplicato. Il menu Condividi di Windows richiede un'app pacchettizzata (MSIX); le notifiche di Windows si possono mandare dall'app
  - *Sincronizzazione*: oggi non esiste (tutto è locale). Opzioni: cartella cloud dell'utente (per esempio Google Drive appDataFolder, già nel punto 13), un piccolo server proprio, oppure rete locale diretta telefono-PC (senza cloud, ma solo quando i due sono sulla stessa rete). La parte difficile è unire le modifiche fatte su due dispositivi (conflitti) e trasferire i file copiati (foto, video, PDF): l'app di riferimento usa versioni per campo e un identificativo per dispositivo, un modello da imitare
  - Prima di partire serve decidere la sincronizzazione, perché condiziona tutto il resto. Collegare con le collezioni private (10c): le chiavi di cifratura non dovrebbero uscire dal telefono

## Fatto
Condivisione di un testo con più link, uno per riga, verso l'app: ogni link diventa un salvataggio nella collezione scelta (anche il testo di "Share Collection", con titolo iniziale) · Menu ⋮ della collezione come l'originale: Add Link (foglio con campo e Save Link), Select Links (selezione con All / Share / Move / Delete e X per uscire), Share Collection, Sort saves (con Website A–Z, ricordato per collezione); restano in più Rename e Delete collection (senza Create Sub-collection, voluto) · Font Sora (Regular, SemiBold, Bold, ExtraBold; licenza OFL in `licenses/Sora-OFL.txt`) · tutti i dialoghi in stile neobrutalista che compaiono dal centro con dissolvenza e scala (conferme di eliminazione, Add link, rinomina, titolo) · pagina Lingua con English (🇬🇧 🇺🇸) · App Lock con impronta o blocco schermo (interruttore in Impostazioni > Security; la condivisione verso l'app funziona anche con il blocco attivo) · Sort delle saves dal menu ⋮ della collezione (foglio "Sort saves") · pin con sfondo a sagoma · nuove icone collezioni (controller, codice, computer, finestra al posto del logo Windows, Android, telefono, partner) riordinate A–Z, a contorno, con "…" che apre 2 righe in più · Foglio "Sort collections" (Oldest/Newest/A–Z/Recently saved) · errori "No URL" / "Invalid URL" · incolla dalla clipboard salva subito · Fase 0 tema e componenti · Fase 1 database e collezioni · Fase 2 collezione e dettaglio · Fase 3 condivisione link/testo e anteprime · Fase 4 file (immagini, video, PDF, documenti) · Impostazioni (tema, vibrazione, promemoria, cancella tutto) · How To con 5 guide · foglio di condivisione unico che si ridimensiona · effetto "premuto" su pulsanti e card · interruttori allineati · navigazione protetta contro il doppio tap

## Note
- Solo https: il traffico http è disattivato (un link `http://` viene provato come `https://`)
- Lo screenshot `50_user_android_share_sheet_PERSONAL.jpg` contiene dati personali: non pubblicarlo
- Nessun commit ancora: il repository git è inizializzato ma vuoto

## Idee da valutare
- **Aggiornamento dall'app (via GitHub)**: GitHub Actions compila l'APK firmato a ogni versione e lo pubblica come Release; nelle impostazioni "Controlla aggiornamenti" legge l'ultima Release, scarica l'APK e lo installa (serve il permesso "installa app sconosciute" una volta). Prima di partire: scegliere la chiave di firma definitiva (passare dalla chiave di debug a quella di release costringe a disinstallare, quindi serve prima il backup/ripristino dei dati) e tenere versionCode crescente.
- Restare in debug finché si fanno modifiche; la build release (R8 + baseline profile) si misura alla fine, perché il debug non si può compilare in AOT.

