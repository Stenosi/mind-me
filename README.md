# Mind Me <img src="docs/icon.svg" width="34" alt="">

[![Italiano](https://img.shields.io/badge/lang-italiano-blue)](README.md) [![English](https://img.shields.io/badge/lang-english-lightgrey)](README.en.md)

[![Release](https://img.shields.io/github/v/release/Stenosi/mind-me)](https://github.com/Stenosi/mind-me/releases/latest)
[![Android 8.0+](https://img.shields.io/badge/Android-8.0%2B-3DDC84)](#installazione)

**Mind Me** è un'app Android per salvare «per dopo» link, foto, video, documenti e testi da qualsiasi app, e ritrovarli quando servono. Stile neobrutalista, tutto gratuito: niente pubblicità, niente limiti, nessun account obbligatorio.

**→ [Scarica l'ultima versione](https://github.com/Stenosi/mind-me/releases/latest)** · [Sito](https://stenosi.github.io/mind-me-site/)

---

## Cosa puoi fare

### Salvare

- 📥 **Salva da qualsiasi app** con il menu Condividi di Android: link, più link insieme, testi, foto, video e file. Puoi fissare il salvataggio già mentre lo salvi
- 📄 **Qualsiasi file**, copiato nell'app: documenti, fogli di calcolo, presentazioni, archivi, e-book, codice, font, grafica, calendari, contatti, APK. Ognuno si riconosce dalla sua icona
- 🖼️ **Anteprime dei link** salvate nel telefono, così restano anche offline

### Organizzare e ritrovare

- 🗂️ **Collezioni** con 27 colori e tante icone, ordinabili e fissabili in cima
- 👆 **Menu rapido**: tieni premuto un salvataggio o una collezione per aprire, spostare, fissare, condividere o eliminare
- ↕️ **Ordina** i salvataggi per data, titolo o sito, e le collezioni per data, nome o uso recente
- 🏷️ **Tag e note** per ritrovare le cose con le tue parole; i tag si danno anche a più salvataggi insieme
- 📌 **Pin** e badge **NEW** sui salvataggi non ancora aperti
- 🔎 **Ricerca** in titoli, indirizzi, descrizioni, note, siti, autori e tag, con filtri per tipo

### Guardare e ascoltare

- 🎧 **Lettore audio e video** nell'app, anche per i vocali di WhatsApp: forma d'onda, barra trascinabile, velocità 1× / 1,5× / 2× e tasto per togliere l'audio ai video
- ⏱️ **Durata** di video e brani, per i file salvati e per i link di YouTube, Vimeo, TikTok e Spotify
- 🧊 **Modelli 3D** (GLB, GLTF, STL, OBJ, FBX, BBMODEL di Blockbench): li ruoti e ingrandisci nell'app, senza rete, e scegli tu la vista da usare come anteprima. Per ora le parti in file separati (texture, materiali) e la compressione Draco/KTX2 non sono supportate

### Proteggere e non perdere nulla

- 🔒 **Collezioni private** e blocco dell'app con impronta o blocco schermo
- ☁️ **Sincronizzazione** facoltativa con il tuo Google Drive, in una cartella nascosta che solo l'app può aprire. Vedi l'avanzamento di ogni file e quando è al sicuro; scegli la dimensione massima (25, 50, 100 MB o illimitata) e se chiedere prima di usare i dati mobili
- 💾 **Backup e ripristino** in un unico file `.zip`
- ⬇️ **Scarica** sul telefono i file salvati, anche più insieme: foto e video nella galleria (album «Mind Me»), gli altri in `Download/Mind Me`

### E poi

- 🧩 **Widget** per la schermata Home: salva al volo, collezioni fissate, da rivedere, riscopri
- 🔄 **Aggiornamenti dall'app**: l'app ti avvisa quando c'è una versione nuova, e la scarichi e installi da lì
- 🎬 **Guide animate** dentro l'app (How To)
- 🌍 Italiano e inglese · 🌙 Tema chiaro e scuro

## Privacy

I salvataggi restano sul tuo telefono. Se attivi la sincronizzazione, vanno nella cartella nascosta del **tuo** Google Drive: l'app non vede gli altri tuoi file. All'apertura (al massimo una volta al giorno), quando trascini verso il basso o da Impostazioni, l'app chiede a GitHub qual è l'ultima versione, senza inviare nulla di te o dei tuoi salvataggi. L'app Windows fa lo stesso una volta al giorno. Le anteprime usano solo i dati pubblici delle pagine, e l'app si presenta sempre con la propria identità. Informativa: [privacy](https://stenosi.github.io/mind-me-site/privacy.html).

## Installazione

1. Dalla pagina dell'[ultima release](https://github.com/Stenosi/mind-me/releases/latest) scarica `MindMe-vX.Y.Z.apk` (il file `-debug` serve solo a cercare problemi).
2. Aprilo sul telefono e, se richiesto, consenti l'installazione da questa origine.
3. Dalla versione 0.5.0 le successive arrivano dall'app: quando te la propone (oppure trascinando verso il basso, o con **Cerca aggiornamenti** nelle Impostazioni), tocca **Aggiorna** e conferma. La prima volta Android chiede di consentire a Mind Me di installare app. I dati restano.

Serve Android 8.0 o successivo.

## Sul computer

Mind Me ha anche un'**app per Windows 11** e un'**estensione per Chrome**. Leggono e scrivono la stessa libreria del telefono tramite il tuo Google Drive (serve la sincronizzazione attiva).

- **App Windows:** dalla pagina delle [release](https://github.com/Stenosi/mind-me/releases) scegli quella intitolata «Mind Me for Windows» (tag `windows-v…`; quelle del telefono hanno il tag `v…`), scarica `MindMe-Windows-vX.Y.Z-setup.exe` ed eseguilo. Poi l'app avvisa da sola quando c'è una versione nuova, e si aggiorna da lì. Collezioni, ricerca (Ctrl+K), tag, note, ordine dei salvataggi, anteprime, apertura e download dei file.
- **Estensione Chrome:** non è sul Chrome Web Store. Si carica dalla cartella `web/extension` (Modalità sviluppatore, «Carica estensione non pacchettizzata»); i passi sono in [web/README.md](web/README.md).

## Stack tecnologico

| Ambito | Tecnologia |
| --- | --- |
| Linguaggio e interfaccia | Kotlin, Jetpack Compose, Material 3 |
| Dati | Room |
| Immagini | Coil |
| Modelli 3D | [three.js](licenses/three-MIT.txt) (MIT) in una WebView senza accesso alla rete |
| Sicurezza | AndroidX Biometric |
| Sincronizzazione | Google Drive API (`appDataFolder`) |
| Font | [Sora](licenses/Sora-OFL.txt) (SIL OFL) |

## Compilare dal codice

Servono JDK 17 e l'Android SDK.

```powershell
git clone https://github.com/Stenosi/mind-me
cd mind-me
.\gradlew.bat assembleRelease
```

Test unitari:

```powershell
.\gradlew.bat testDebugUnitTest
```

La sincronizzazione con Drive funziona solo con una build firmata con una chiave registrata nel proprio progetto Google Cloud.

Windows ed estensione (`web/`): servono Node e, per l'app, Rust; vedi [web/README.md](web/README.md). Il client Google dell'app Windows non è nel repository: per compilarla in proprio va messo in `web/desktop/google-client.json` (un client «App desktop» del proprio progetto Google Cloud); le release ufficiali lo ricevono da un segreto di GitHub.

## Ispirazione

Mind Me è ispirata per funzioni e stile a **[Tuckii](https://play.google.com/store/apps/details?id=com.myCku.tuckii)**. È un progetto indipendente, non affiliato a Tuckii né ai suoi autori: codice, grafica, testi e nome sono propri.

## Segnalare un bug

Apri una [issue](https://github.com/Stenosi/mind-me/issues/new) indicando cosa stavi facendo, cosa ti aspettavi, cosa è successo e il modello del telefono.
