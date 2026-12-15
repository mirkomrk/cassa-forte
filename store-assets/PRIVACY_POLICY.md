# Informativa sulla Privacy — Cassa Forte

**Ultimo aggiornamento:** Versione 1.0.0-beta

**Cassa Forte** (`com.aistudio.vault.mrxkqp`) è un'applicazione Android progettata per custodire credenziali, carte fedeltà (**Wallet**) e copie digitali di documenti personali (**Documenti**) **esclusivamente in locale** sul dispositivo dell'utente.

## 1. Dati raccolti o trasmessi
- **Nessuna raccolta dati o telemetria:** Cassa Forte **non** invia mai dati di nascosto, né esegue sincronizzazioni automatiche verso server dello sviluppatore o di terze parti.
- **Elaborazione 100% locale:** la scansione dei codici a barre / QR Code del Wallet e l'acquisizione fotografica o PDF dei Documenti avvengono interamente sul dispositivo.
- **Uso limitato di `INTERNET` (solo su azione esplicita):** il permesso `INTERNET` è utilizzato esclusivamente quando l'utente avvia manualmente la verifica in *Impostazioni → Aggiornamenti* (API pubblica di **GitHub Releases**) oppure quando configura e avvia esplicitamente l'invio o il download di un backup `.vault` cifrato verso un proprio server privato (**Nextcloud / ownCloud / WebDAV locale**).
- **Nessuna pubblicità o analytics:** l'app non integra SDK pubblicitari né librerie di tracciamento.

## 2. Archiviazione locale e sicurezza dei dati
- **Credenziali, Wallet, Documenti e collegamenti server cifrati:** tutti i record in archivio (credenziali, carte fedeltà del Wallet, metadati dei Documenti e configurazioni dei server privati di backup) sono memorizzati esclusivamente nel database privato dell'applicazione, cifrati localmente con **AES-256-GCM**.
- **Allegati sensibili di Documenti:** le immagini fronte/retro e i file PDF importati o fotografati sono salvati esclusivamente nella cartella privata dell'applicazione (`filesDir/vault_documents_enc`) in file cifrati **AES-256-GCM** (`.enc`). Nessuna copia in chiaro viene salvata nella galleria fotografica o in cartelle pubbliche del telefono.
- **Visualizzazione temporanea PDF:** per il rendering multipagina tramite `PdfRenderer`, l'eventuale buffer temporaneo in area privata viene distrutto immediatamente al termine della decodifica e alla chiusura della sezione.
- **Ri-autenticazione sezione Documenti:** l'accesso alla sezione **Documenti** richiede un'ulteriore verifica locale tramite PIN, sequenza o biometria; all'uscita dalla sezione l'accesso viene nuovamente bloccato e la cache decifrata in RAM viene azzerata.
- **Preferenze grafiche e temi portabili:** i temi personalizzati salvati e le impostazioni dell'app sono conservati localmente tramite Jetpack DataStore / SharedPreferences private; l'utente può inoltre esportare (depositare) o importare temi personalizzati in file `.json` locali tramite il selettore di sistema Android senza alcun account o server esterno.
- **Esclusione dai backup non cifrati:** `android:allowBackup="false"` insieme alle regole in `backup_rules.xml` e `data_extraction_rules.xml` impediscono backup cloud automatici o trasferimenti automatici non cifrati di database, preferenze e file allegati.

## 3. Permessi di sistema e selettori Android
- **`USE_BIOMETRIC`:** utilizzato esclusivamente per verificare l'identità dell'utente tramite il prompt biometrico locale di Android per lo sblocco dell'app e della sezione Documenti. I dati biometrici non sono accessibili all'applicazione.
- **`CAMERA`:** richiesto a runtime **solo** quando l'utente apre esplicitamente lo scanner codici del **Wallet** o la fotocamera fronte/retro nella sezione **Documenti**. Gli scatti vengono acquisiti direttamente in memoria RAM e mai salvati nella galleria di sistema.
- **`INTERNET`:** utilizzato solo su richiesta manuale dell'utente per leggere le release pubbliche su GitHub (`api.github.com`) e aprire nel browser il link ufficiale dell'eventuale `.apk` di aggiornamento, oppure per comunicare direttamente tramite WebDAV con il server privato Nextcloud / NAS scelto e configurato dall'utente (con obbligo di `HTTPS` sui domini pubblici e `HTTP` consentito solo su indirizzi della rete locale).
- **Android Photo Picker e Storage Access Framework (`OpenDocument` / `CreateDocument`):** usati solo su azione esplicita dell'utente per selezionare immagini o file PDF e per esportare o importare file `.vault`, `.csv` o temi `.json`, senza richiedere permessi ampi di accesso alla memoria (`READ_EXTERNAL_STORAGE`, `READ_MEDIA_IMAGES`).
- **`POST_NOTIFICATIONS` *(Android 13+)*:** richiesto a runtime **solo** quando l'utente abilita il promemoria opzionale di scadenza su un documento (1 mese prima della data di scadenza). Nessuna notifica viene programmata o inviata senza attivazione esplicita dell'utente.
- **Visibilità app/pacchetti icone (`<queries>`):** usata esclusivamente in locale per selezionare un'icona da associare a una credenziale dai launcher o icon pack installati. L'elenco delle app non viene salvato né trasmesso all'esterno.

## 4. Backup cifrati `.vault`, Server Privati ed esportazione CSV
- I file `.vault` (formato v4) generati su richiesta dell'utente racchiudono in un unico contenitore cifrato (PBKDF2-HMAC-SHA256 + AES-256-GCM con password scelta dall'utente) credenziali, carte Wallet con loghi e Documenti con immagini fronte/retro e PDF. La custodia del file esportato e della password di backup spetta all'utente.
- Quando l'utente sceglie di inviare un backup a un proprio **server privato (Nextcloud / WebDAV)**, viene trasmesso esclusivamente il contenitore `.vault` già cifrato localmente con la password di backup scelta dall'utente; il server remoto non riceve mai credenziali o documenti in chiaro.
- I file `.csv` esportabili su richiesta esplicita contengono esclusivamente credenziali **in chiaro non cifrate**: l'utente viene avvisato prima del salvataggio ed è responsabile della loro custodia o eliminazione sicura.

## 5. Sicurezza della schermata, appunti e notifiche
- L'app impone **`FLAG_SECURE`** a livello di finestra e sui dialoghi modali (`SecureFlagPolicy.SecureOn`) per bloccare screenshot, registrazioni dello schermo e anteprime nella lista delle app recenti.
- Le scadenze dei documenti vengono evidenziate **all'interno dell'app**. Quando l'utente attiva il **promemoria locale 1 mese prima della scadenza**, il sistema pianifica un avviso locale (`AlarmManager`) privo di dati sensibili (`VISIBILITY_PRIVATE`): il testo della notifica è generico e **non** include nomi, numeri di documento, intestatari, enti o tipologie sulla schermata di blocco o nelle preferenze di sistema.
- Quando abilitata la pulizia automatica degli appunti, password, chiavi di recupero e numeri documento copiati vengono marcati come sensibili (Android 13+) e cancellati automaticamente dopo 30 secondi o al blocco del vault.

## 6. Eliminazione dei dati
- È possibile eliminare singole credenziali, carte Wallet, documenti o singoli allegati (fronte/retro/PDF) direttamente dall'app, oppure rimuovere l'intero archivio locale cancellando i dati dell'app o disinstallandola.
