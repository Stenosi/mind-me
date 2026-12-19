# Windows ed estensione di Chrome (`web/`)

Mind Me sul computer: l'**estensione di Chrome** (`extension/`) e l'**app per Windows 11** (`desktop/`, più sotto). Stanno nello stesso repository dell'app Android; l'app Windows usa parte del codice dell'estensione. Piano e decisioni: `docs/PLAN-estensione-e-windows.md`.

JavaScript semplice, **senza build e senza dipendenze** (niente da scaricare): Chrome carica direttamente la cartella `extension/`.

## Provarla

1. In `chrome://extensions` attiva **Modalità sviluppatore** → **Carica estensione non pacchettizzata** → scegli la cartella `extension`.
2. L'ID deve essere `bkbbpcedbpmgoheddompoofjmeamdogl` (è legato all'ID client Google del manifest).
3. Si apre la pagina delle impostazioni: premi **Collega Google Drive** e scegli l'account del telefono.
4. Su una pagina qualsiasi premi `Alt+Shift+S`: scegli la collezione con il tasto indicato o con un clic.

Se il link è già salvato, la finestrella dice in quale collezione (quelle private non vengono mai nominate).

## Cartelle

| Cartella | Contenuto |
| --- | --- |
| `extension/src/core` | modelli dei file di Drive, client Drive, sincronizzazione, bozze di salvataggio |
| `extension/src/popup` | la finestrella (scorciatoia, tasto destro, incolla un link) |
| `extension/src/settings` | la vista delle impostazioni (account, lingua, tema, scorciatoia, guida), usata nel popup e nella pagina `options` |
| `extension/src/options` | la pagina che Chrome apre dai dettagli dell'estensione (stessa vista) |
| `extension/src/i18n` | testi in inglese e italiano (mai testi nel codice) |
| `extension/src/ui` | stile condiviso con l'app Android (`tokens.css`, `neo.css`, font Sora) |
| `tests` | prove automatiche: `npm test` oppure `node --test "tests/**/*.test.js"` |
| `dev` | anteprima delle pagine in una scheda normale: `node dev/server.mjs` poi `http://localhost:8765/src/popup/popup.html?mode=tab&lang=it&theme=dark` |
| `tools` | `extract-icons.py`: rigenera `extension/src/ui/icons.js` (le icone di Material usate dall'app per le collezioni); da rilanciare se nell'app si aggiunge un'icona |

## Come funziona la sincronizzazione (prima versione)

L'estensione **legge** le collezioni (`c_<id>.json`) e **scrive** solo i salvataggi fatti da lei (`i_<id>.json`, più la miniatura `p_<id>.jpg`).
Non modifica mai un record fatto altrove, quindi non c'è nulla da unire: l'app Android li prende con la sua sincronizzazione normale.
L'unione completa servirà quando l'estensione mostrerà e modificherà la libreria.

## Permessi

- `identity`: accesso a Google Drive (solo la cartella nascosta dell'app, `drive.appdata`).
- `storage`, `alarms`, `contextMenus`, `activeTab`, `scripting`: impostazioni, sincronizzazione ogni 5 minuti, menu del tasto destro, lettura del titolo e dell'immagine della pagina.
- `<all_urls>`: serve per scaricare la miniatura di un'immagine da qualsiasi sito. Si può restringere in futuro.

## Dopo una modifica: cosa ricaricare

Se cambiano il manifest o i file usati dal processo in background, il popup e le impostazioni mostrano un avviso con il pulsante **Ricarica** (`core/update.js`: confronta i file sul PC con quelli caricati). Vale solo per l'estensione caricata da cartella, su questo PC.

- **Ricarica l'estensione** (pulsante ⟳ in `chrome://extensions`) se cambiano `manifest.json`, `background.js`, i file in `core/` usati dal background, le icone o i testi dei menu del tasto destro.
- **Basta richiudere e riaprire il popup** (o la pagina delle impostazioni) se cambiano `popup/`, `settings/`, `ui/` o i testi mostrati nel popup: Chrome rilegge i file ogni volta. Se una modifica non compare, ricarica l'estensione.

## Prova: leggere una pagina come Instagram (usa-e-getta)

`extension/src/lab/ig-probe.html` serve a capire cosa si riesce a leggere da una pagina con il tuo accesso (titolo, descrizione, immagine, autore). Non salva e non modifica niente. Si apre scrivendo nella barra degli indirizzi `chrome-extension://bkbbpcedbpmgoheddompoofjmeamdogl/src/lab/ig-probe.html` (nessun collegamento nell'estensione). Non serve ricaricare l'estensione: è un file nuovo.

## Recupero delle info mancanti

Pulsante "Recupera le info mancanti" nelle impostazioni (sotto Google Drive): completa i salvataggi arrivati senza titolo o immagine (Instagram, Threads, altri siti) leggendo le loro pagine con il tuo accesso. Codice in `extension/src/core/recover.js`; parte dal processo in background, quindi chiudere il popup non lo ferma.

- Solo su richiesta; al massimo 20 pagine per pressione (a gruppi di 5, una ogni 6 secondi, 40 secondi di pausa tra i gruppi, circa 4 minuti in tutto), senza limite giornaliero; si ferma al primo segnale di pagina di accesso o blocco.
- Un salvataggio si prova al massimo 3 volte, a 24 ore di distanza.
- Si riempiono solo i campi vuoti o generici (mai un titolo scritto da te) e non si tocca la data di aggiunta.
- Titolo = prime parole della didascalia, descrizione = didascalia intera, autore = `@nome` dall'inizio del titolo, anteprima scaricata e caricata su Drive.

## App Windows (`desktop/`)

Tauri 2. Prima versione: accesso a Google Drive, collezioni, salvataggi e dettaglio a tre colonne, ricerca, Ctrl+K (collezioni e salvataggi), mini ricerca da qualsiasi programma (Ctrl+Alt+K, modificabile), apri e copia link, menu col tasto destro, icona vicino all'orologio (la X chiude la finestra, l'app resta), tema (parte da quello di Windows), lingua e avvio con Windows. Collezioni private apribili con Windows Hello (si richiudono mettendo via la finestra o dopo cinque minuti). Si salva un link con +, Ctrl+N, incollandolo o trascinandolo: i salvataggi nuovi hanno la forma dell'estensione (`extension/src/core`, copiata in `web/shared/core`). Col tasto destro si elimina (con «Annulla» per qualche secondo), si fissa e si sposta un salvataggio; si fissa ed elimina (con conferma) una collezione; immagini e file presenti su Drive si aprono, si scaricano e le immagini si copiano (i programmi non si aprono mai). I file su Drive si aprono e scaricano di qualsiasi dimensione (il limite di caricamento si sceglie sul telefono, dalla 0.10.0). Nelle impostazioni si vede quanto è pieno lo spazio Google (Drive, Gmail e Foto). Modifiche ed eliminazioni seguono le regole del telefono (`web/edit.js`): si rilegge il file su Drive e si cambiano solo i campi toccati. Eliminare una collezione richiede sul telefono almeno la versione 0.9.2. La copia locale della libreria non è cifrata: il blocco riguarda ciò che l'app mostra. Studio e scelte: `SaveForLater - App/docs/STUDIO-APP-WINDOWS.md`. Ogni funzione dell'app Android va portata anche qui.

- Come sul telefono (versione 0.2.x): ordine dei salvataggi (più recenti, più vecchi, titolo, sito; ricordato per ogni collezione, in `web/organise.js`), nome e note modificabili, collezioni da creare e cambiare (nome, 27 colori, icone, privata), tag dati e tolti ai salvataggi e eliminati dal menu del tag, icone per famiglia di file (fogli, archivi, e-book, codice...). Collezioni e tag nuovi sono file come quelli del telefono, quindi si vedono da entrambe le parti. Il recupero delle info non ha più il limite giornaliero. Il pannello del dettaglio si allarga trascinandone il bordo (doppio clic: larghezza di prima) e un cursore accanto all'ordine sceglie quante colonne ha la griglia; passando da una collezione all'altra le schede in comune si spostano invece di ricomporsi (`web/motion.js`). I tag hanno il colore del telefono: il suo, o quello scelto dal nome con la stessa regola (`tagColor` in `web/organise.js`). La barra di scorrimento (`web/scrollbars.js`) perde la rotondità dal lato che tocca l'estremità.
- Finestre e menu compaiono animati e si chiudono con Esc o cliccando fuori (`web/motion.js` e `motion.css`: ogni nuovo modal usa `openModal`, `closeModal` e `dismissible`); le liste animano i filtri.
- Le finestre si creano quando servono e si chiudono quando si mettono via (`src-tauri/src/windows.rs`): vicino all'orologio restano pochi MB. Prima di chiudersi la pagina invia ciò che è in attesa; la sincronizzazione avviene a finestra aperta e all'apertura della ricerca rapida.
- Info dei link (`web/pages.js`, `web/recover.js`, `src-tauri/src/web.rs`): un link salvato dal PC prende titolo, copertina e durata dalla pagina; per gli altri c'è «Recupera» nelle impostazioni (stessi limiti dell'estensione, solo campi vuoti). L'app si presenta col proprio nome, senza cookie e solo su indirizzi pubblici. Instagram e Threads restano all'estensione; TikTok finora non risponde. Le regole di lettura sono in `extension/src/core/pageinfo.js`, comuni ai due programmi.
- Non si aggiorna da sola: l'installer nuovo va eseguito sopra (senza finestre: `/S /NS`, che non crea collegamenti). Il collegamento sul desktop non è spuntato (`src-tauri/installer-hooks.nsh`).
- Le regole di sicurezza della pagina (`tauri.conf.json`, `style-src 'self'`) vietano gli stili scritti negli elementi (`style="..."`): si usano le classi, o `element.style` da codice. `node dev/desktop-server.mjs` apre la pagina in un browser con un finto Drive e le stesse regole, per guardarla senza toccare la libreria vera.
- Servono Rust e Node; poi `npm install` in `desktop/`.
- Provare: `npx tauri dev`. Installer: `npx tauri build` (in `src-tauri/target/release/bundle/nsis`).
- Lo stile viene da `extension/src/ui`, copiato in `web/shared` prima di ogni avvio: si modifica solo l'originale.
- Testi in `web/i18n.js` (en e it). Il file del client Google (`google-client.json`, un client «App desktop» dello stesso progetto del telefono) non va mai pubblicato: senza, l'app si compila ma non si collega.
- Test della libreria: `npm test` nella cartella principale (`tests/desktop-library.test.js`).
