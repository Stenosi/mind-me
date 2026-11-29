# Mind Me (nome in codice del progetto: SaveForLater): istruzioni per chi lavora al progetto

App Android nativa (Kotlin, Jetpack Compose, Room) in stile neobrutalista, ispirata per funzioni e stile a un'app esistente. Non riusare codice, grafica, mascotte, testi o nome dell'app di riferimento. Specifica in `SPEC.md`, prossimi passi in `TODO.md`, analisi e screenshot dell'originale in `../tuckii-apk/` (`ANALISI.md`, `screens/`).

## Regole di collaborazione
- **Quando si aggiunge una funzione importante, valutare se serve una guida.** Le guide stanno in `app/src/main/java/com/saveforlater/app/ui/settings/HowToScreen.kt` (lista `Guides`, raggruppate per `section`). Dire all'utente se si è aggiunta una guida o perché non serve. Serve di norma per ciò che l'utente non scoprirebbe da solo (gesti come la pressione lunga, la condivisione da altre app, backup e ripristino); non serve per azioni ovvie.
- **Dopo ogni modifica da verificare, dire all'utente dove e come verificarla**: quale schermata aprire, cosa toccare e cosa deve succedere. Indicare anche cosa è stato provato sul telefono e cosa no.
- Lingua delle risposte: italiano. Testi dell'interfaccia: inglese e italiano, sempre in `strings.xml` (ogni testo nuovo va tradotto in tutte le lingue implementate).
- **README in due lingue** (`README.md` in italiano, `README.en.md` in inglese): a ogni cambiamento importante che un utente deve conoscere (funzione nuova o rimossa, requisiti, installazione, privacy) aggiornarli entrambi nello stesso commit. Il repository è pubblico: niente dati personali, percorsi del PC o screenshot privati.
- Solo https: il traffico http è disattivato.
- Lo screenshot `50_user_android_share_sheet_PERSONAL.jpg` contiene dati personali: non pubblicarlo né copiarlo nel progetto.
- Commit, push e download di file esterni (per esempio il font Sora) solo su richiesta o con il via libera dell'utente.

## Convenzioni UI (stile neobrutalista)
- Tema chiaro: bordi neri spessi, ombra piena in basso a destra senza sfocatura. Tema scuro: piatto, bordo sottile, nessuna ombra.
- Ogni elemento tappabile con ombra deve "premersi" a ogni tap, anche rapido: usare `NeoButton` / `NeoCard(onClick = ...)`, che lo fanno già (`rememberTapPress`). Niente effetto onda di Android.
- Le bottom sheet usano `NeoBottomSheet` e si chiudono sempre scorrendo verso il basso: chiamare il `close` ricevuto, mai togliere la sheet dalla composizione direttamente.
- Navigazione: usare `safeNavigate` / `safeBack` in `MainActivity.kt` (evitano la pagina bianca con i doppi tap); transizioni brevi.
- Interruttori: `NeoToggle`.

## Test sul telefono
- `adb` è in `%LOCALAPPDATA%\Android\Sdk\platform-tools`. Compilare con `./gradlew.bat :app:assembleDebug`, installare con `adb install -r app/build/outputs/apk/debug/app-debug.apk`.
- Con `adb shell input text` la tastiera aggiunge spazi dopo i punti negli URL: per provare la condivisione usare `am start -a android.intent.action.SEND ... -n com.saveforlater.app/.share.ShareActivity`.
- Gli screenshot di prova stanno in `shots/`.
