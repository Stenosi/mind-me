# Piano: estensione Chrome e app Windows per Mind Me

Stato: **decisioni confermate il 2026-11-08** (sezione 0). Le sezioni 5 e 11 sono la bozza di partenza: dove cambiano, vale la sezione 0.

## 0. Decisioni confermate

**Per ora si fa solo l'estensione Chrome (solo Chrome).** L'app Windows resta nel piano: Tauri 2, stessa interfaccia, stesse funzioni di Android. Rune è scartato.

**Salvataggio con la scorciatoia (funzione principale)**
1. Scorciatoia predefinita `Alt+Shift+S`, **modificabile a piacere** (vedi nota sotto).
2. La scorciatoia salva la scheda aperta e apre un **popup piccolo**, che parte dall'icona dell'estensione, con l'elenco delle collezioni.
3. Si sceglie la collezione con un clic **oppure con un tasto**: `1`…`9`, `0` per le prime dieci; dalla undicesima in poi lettere
   in ordine di tastiera (`q w e r t y u i o p a s d f g h j k l z x c v b n m`). Appena scelta, il popup si chiude.
4. **Niente tag al momento del salvataggio** (per ora).
5. Stesso comportamento dal **tasto destro**: si può salvare link, immagine, video, testo selezionato o la pagina, e compare lo stesso elenco di collezioni.

**Cosa c'è quando si clicca l'icona**
- Un pannello con un campo per **aggiungere un link a mano** (lo incolli, scegli la collezione, salva).
- **Nessuna vista della libreria** nella prima versione (né collezioni da sfogliare né media). Resta nel TODO come idea futura.

**Altre decisioni**
- **Media dal web**: si salva l'indirizzo con l'anteprima (come un link); il file vero più avanti.
- **Sincronizzazione con Drive: sì**, stessa cartella nascosta di Android.
- **Impostazioni**: tema (segue il sistema di default; se lo cambi, se lo ricorda) e lingua (italiano e inglese come su Android).
- **App Google**: pubblicata (confermato dall'utente; lo verifico comunque con un account non di prova).
- **Cartella del progetto**: separata, `C:\Users\david\Downloads\mindme-web`.

**Nota sulla scorciatoia modificabile.** Chrome decide da solo quali tasti attivano un'estensione: non si può costruire dentro l'estensione un
campo che "registra" una combinazione e la rende attiva. Quindi il modo corretto è la pagina di Chrome `chrome://extensions/shortcuts`.
Nelle impostazioni dell'estensione metto un pulsante "Cambia scorciatoia" che apre quella pagina, e mostro la combinazione attuale.

**Punti tecnici da verificare nella prova iniziale**
- Aprire il popup anche dal menu del tasto destro (`chrome.action.openPopup`, disponibile nelle versioni recenti di Chrome); in caso contrario, una finestrella separata.
- Quanti caratteri di scelta rapida stanno comodi con molte collezioni (oltre 36 si torna al clic).

## 1. Cosa vogliamo (dalle tue indicazioni)

1. Estensione Chrome, app Windows 11 e app Android devono avere **lo stesso stile** (neobrutalista, Sora, giallo).
2. L'app Windows deve avere **le stesse funzionalità** dell'app Android.
3. L'estensione ha solo le **funzioni essenziali**: aggiungere link e media dal web, e poco altro (vedi sezione 5).
4. Tutto si sincronizza con la **cartella nascosta di Google Drive** già usata dall'app Android.
5. Prima l'estensione (è la più veloce), poi l'app Windows.

## 2. Idea di fondo: scrivere l'interfaccia una volta sola

Costruiamo **un'unica interfaccia web** e **un unico modulo di sincronizzazione in TypeScript**, e li mettiamo in due involucri:

```
mindme-web/                  (cartella nuova, separata dall'app Android)
  packages/
    tokens/                  colori, spessori, ombre, font: un solo file di verità
    core/                    modelli, file JSON dei record, unione per campo, client Drive
    ui/                      componenti dell'interfaccia (bottoni, schede, finestre...)
  apps/
    extension/               involucro Chrome (Manifest V3)
    desktop/                 involucro Windows (Tauri 2)
```

Vantaggi: lo stile è identico per costruzione, ogni correzione vale per entrambi, e l'app Windows
nasce già in buona parte quando l'estensione è finita.

## 3. Stile condiviso

Dai valori dell'app Android (`ui/theme/Theme.kt`) generiamo `tokens.json`, da cui nascono le variabili CSS.

| Elemento | Tema chiaro (predefinito) | Tema scuro |
| --- | --- | --- |
| Sfondo / superficie | `#F9F9F9` / `#FFFFFF` | `#121316` / `#2D3037` |
| Testo / testo attenuato | `#111111` / `#5F5F66` | `#F4F4F5` / `#9A9DA3` |
| Bordo | 2,5 px nero `#111111` | 1 px `#454952` |
| Ombra | piena, spostata di 4 px, nera | nessuna |
| Accento | giallo `#FFD166` | giallo `#FFD166` |
| Pericolo | `#E5405E` | `#FF6B88` |
| Font | Sora (400, 600, 700, 800) | Sora |

Palette extra: verde `#06D6A0`, rosa `#FF5C8A`, blu `#4A90E2`, viola `#B07FFF`, arancio `#FF7A1A`, lime `#B5E04A`
e le 16 tinte delle collezioni. Da estrarre ancora: raggi degli angoli, scala dei testi in px, tempi dei tocchi.

Regole che portiamo anche sul web: niente effetto "ripple"; il feedback è lo spostamento dell'ombra alla pressione;
il tema chiaro è quello di partenza anche se il sistema è scuro; **ogni testo in file di traduzione** (italiano e inglese),
mai nel codice.

## 4. Sincronizzazione sul web

- **Compatibilità**: stessa cartella nascosta (`appDataFolder`), stessi file `c_<id>.json`, `i_<id>.json`, `t_<id>.json`,
  `l_<itemId>_<tagId>.json`, stesse proprietà `rev` e `device`, stessa unione per campo con orologio logico ibrido,
  stesse lapidi per le cancellazioni.
- **Documento di regole**: prima di scrivere codice estraggo da `SyncEngine.kt` un `SYNC-SPEC.md` (algoritmo, formati, casi limite)
  e un insieme di **casi di prova** (JSON di ingresso e risultato atteso). Gli stessi casi devono passare su Android e su TypeScript:
  è l'unico modo per non far divergere le due implementazioni.
- **Dati locali**: IndexedDB (estensione) e lo stesso nell'app Windows; una tabella `sync_meta` equivalente a quella di Android.
- **File e copertine**: nei file JSON non c'è il percorso locale. Le anteprime stanno su Drive come `p_<id>.jpg`: l'estensione le
  scarica e le tiene in cache. I file (`f_<id>_<nome>`, limite 25 MB) li vedremo nell'app Windows; nell'estensione solo se serve.
- **Accesso Google**: due vie. `chrome.identity.getAuthToken` (comoda, ma solo Chrome con profilo Google) oppure il flusso OAuth nel browser
  con PKCE (vale anche per Edge e Brave). Si sceglie dopo la prova della sezione 6.

## 5. Estensione Chrome: funzioni proposte

**Nella prima versione (essenziali) [DA CONFERMARE]**

1. **Salva la scheda aperta** con un clic sulla barra o con una scorciatoia (proposta `Alt+Shift+S`). Titolo, descrizione, immagine e autore
   vengono letti **dalla pagina che stai guardando**, quindi funziona anche su siti che chiudono le richieste esterne
   (compreso Instagram, se sei già loggato).
2. **Menu del tasto destro**: "Salva il link", "Salva l'immagine", "Salva il video", "Salva il testo selezionato".
3. **Finestrina di salvataggio**: scegli collezione (predefinita Unsorted), tag e una nota, oppure salva subito senza chiedere.
4. **Libreria**: pannello laterale o scheda con le collezioni, gli elementi, la **ricerca** (testo, tag, tipo) e il pulsante "Apri link".
5. **Modifiche semplici**: sposta in un'altra collezione, aggiungi o togli tag, modifica nota e titolo, elimina.
6. **Sincronizzazione** con Drive (all'apertura, dopo ogni modifica, ogni 5 minuti, pulsante "Sincronizza ora").
7. **Impostazioni minime**: lingua, tema, account Google (collega e scollega).
8. **Guida "How To"** breve, in italiano e inglese.

**Fuori dalla prima versione (restano all'app Windows e ad Android)**: caricare file dal computer, esportare e ripristinare il backup,
blocco con impronta, promemoria, menu radiale, selezione multipla, condivisione.

**Media dal web: due livelli [DA CONFERMARE]**

- *Livello 1 (proposto)*: si salva l'indirizzo del media con la sua anteprima (come un link). Leggero e veloce.
- *Livello 2 (dopo)*: si scarica anche il file (immagine o video fino a 25 MB) e lo si sincronizza come fa Android. Più pesante,
  con più casi limite (diritti, dimensioni, tempi).

## 6. Prove da fare PRIMA di costruire (mezza giornata circa)

1. **Cartella condivisa tra client OAuth.** Non so se un'estensione, con un altro ID client del *progetto Google*, vede la stessa
   `appDataFolder` dell'app Android. Provo con un file di prova creato da Android e letto dall'estensione. Se la risposta è no,
   cambia l'architettura (per esempio un solo client "web" usato da tutti).
2. **Stato dell'app Google.** Mi hai detto che è pubblicata: lo verifico provando l'accesso con un **account Google non incluso tra
   quelli di prova**. Se compare "App non verificata" o un blocco, ne parliamo prima di andare avanti. (Lo scope `drive.appdata` non è
   tra quelli "sensibili", quindi dovrebbe bastare la verifica del marchio.)
3. **Chiamate a Drive dall'estensione** (permessi di host, intestazioni, caricamento a più parti).
4. **Lettura dei dati dalla pagina** su 5 o 6 siti diversi (YouTube, Instagram da loggato, un articolo, un'immagine) per capire
   quanto è affidabile.

## 7. App Windows 11

- **Stack proposto: Tauri 2** con la stessa interfaccia dell'estensione (WebView2, già presente in Windows 11). Pesa pochi MB,
  parte di solito in meno di un secondo, e il codice Rust serve solo per le cose di sistema.
- **Parità con Android [DA CONFERMARE]**: collezioni (colori, icone, fissate, ordinamento), elementi di ogni tipo (link, testo,
  immagine, video, file), tag, note, ricerca con filtri, selezione multipla, spostamento, condivisione, esporta e ripristina backup,
  Cloud Sync con file, tema chiaro/scuro/sistema, italiano e inglese, guide How To, blocco app.
- **Cose di Windows che dobbiamo risolvere** (da verificare, non le do per scontate):
  - **Salvare da altre app**: Android ha il "Condividi"; su Windows propongo incolla, trascina link e file sulla finestra,
    un indirizzo `mindme://` e il collegamento con l'estensione. Il contratto di condivisione di Windows da Tauri è complicato.
  - **Blocco app**: con Windows Hello, se un plugin Tauri lo permette; altrimenti PIN dell'app.
  - **Aggiornamenti**: dalle release GitHub (con il repository privato serve una chiave; da decidere).
  - **Installer e firma**: senza firma Windows mostra un avviso SmartScreen. Per uso personale si accetta.
- **Funzioni in più, comode sul PC**: vassoio di sistema, scorciatoia globale per salvare dagli appunti, apertura all'avvio.

## 8. Rune (il framework che mi hai indicato)

Letto il repository. In sintesi:

- È un framework **grafico in Rust con renderer proprio su GPU**, per macOS, Windows, Linux e (sperimentale) web con WebGPU.
- Non usa CSS: lo stile si scrive in codice Rust. Ha bordi, raggi e ombre, e probabilmente un'ombra piena si ottiene con sfocatura 0, ma
  **non l'ho verificato** (spostamento orizzontale e "spread" non risultano documentati).
- È dichiarato **pre-release**: bisogna fissare una revisione del ramo `dev`, il progetto non accetta contributi, non ho trovato versioni
  numerate né informazioni su installer e dimensioni dell'eseguibile. Ho letto solo parte del README (era troncato): potrebbero mancare
  sezioni sul pacchetto Windows.
- **Non gira come estensione Chrome**, non è citato per Android e non condividerebbe nulla con l'estensione.

**Perché non lo scelgo per ora**: perderemmo il vantaggio principale del piano (un solo codice per interfaccia e stile), dovremmo riscrivere
tutto in Rust, e il progetto è ancora instabile. Ha senso solo se vuoi un'app Windows nativa e sei disposto a mantenere due interfacce.
**[DA CONFERMARE]** Tauri e interfaccia web condivisa, salvo tuo parere diverso.

## 9. Tappe e controlli

| Tappa | Contenuto | Come lo verifichi |
| --- | --- | --- |
| 0 | Prove della sezione 6 | ti mostro l'esito di ognuna prima di proseguire |
| 1 | Cartella `mindme-web`, `tokens`, `ui` con i componenti base | pagina di prova nel browser: confronti colori, bordi e ombre con l'app Android |
| 2 | `core`: modelli, unione, Drive, casi di prova comuni | test automatici verdi; sincronizzazione reale con il telefono |
| 3 | Estensione: salva scheda, menu destro, finestrina | carichi l'estensione non pacchettizzata e salvi tre pagine; compaiono sul telefono |
| 4 | Estensione: libreria, ricerca, modifiche, impostazioni, guida | uso quotidiano per qualche giorno |
| 5 | App Windows: involucro Tauri con la stessa interfaccia e le funzioni di parità | installi il file, confronti funzione per funzione con una lista |

A ogni tappa aggiorno il TODO, dico **dove e come verificare**, e valuto la guida How To per la funzione nuova.

## 10. Rischi

- Cartella nascosta non condivisa tra client OAuth (prova 1): potrebbe cambiare l'architettura.
- Due implementazioni dell'unione (Kotlin e TypeScript) che divergono: mitigato dai casi di prova comuni.
- Pagine che cambiano: l'estrazione dalla pagina corrente è più robusta del download esterno, ma non infallibile.
- Chrome Web Store: non serve per uso personale; se lo vorrai, c'è una registrazione a pagamento una tantum (importo da verificare) e una revisione.
- Altri browser (Edge, Brave): l'estensione dovrebbe funzionare ma l'accesso Google può comportarsi diversamente.

## 11. Decisioni (risolte il 2026-11-08)

Tutte risolte: vedi la sezione 0. Aperto solo: confermare che nella finestrina "aggiungi link a mano" si scelga la collezione
(serve il solo elenco dei nomi, non la libreria).
