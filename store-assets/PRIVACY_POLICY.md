# Informativa sulla Privacy — Cassa Forte

**Ultimo aggiornamento:** Versione 1.0.0-beta

**Cassa Forte** (`com.aistudio.vault.mrxkqp`) è un'applicazione Android progettata per custodire credenziali, carte fedeltà (**Wallet**) e copie digitali di documenti personali (**Documenti**) **esclusivamente in locale** sul dispositivo dell'utente.

## 1. Dati raccolti o trasmessi
- **Nessuna raccolta dati o telemetria:** Cassa Forte **non** invia credenziali, carte Wallet, codici a barre, documenti, immagini, PDF, note, backup o identificativi personali a nessun server esterno.
- **Elaborazione 100% locale:** la scansione dei codici a barre / QR Code del Wallet e l'acquisizione fotografica o PDF dei Documenti avvengono interamente sul dispositivo.
- **Uso limitato di `INTERNET` (solo aggiornamenti):** il permesso `INTERNET` è utilizzato esclusivamente quando l'utente avvia manualmente la verifica in *Impostazioni → Aggiornamenti* per interrogare l'API pubblica di **GitHub Releases**.
- **Nessuna pubblicità o analytics:** l'app non integra SDK pubblicitari né librerie di tracciamento.

## 2. Archiviazione locale e sicurezza dei dati
- **Credenziali, Wallet e Documenti cifrati:** tutti i record in archivio (credenziali, carte fedeltà del Wallet e metadati dei Documenti) sono memorizzati esclusivamente nel database privato dell'applicazione, cifrati localmente con **AES-256-GCM**.
- **Allegati sensibili di Documenti:** le immagini fronte/retro e i file PDF importati o fotografati sono salvati esclusivamente nella cartella privata dell'applicazione (`filesDir/vault_documents_enc`) in file cifrati **AES-256-GCM** (`.enc`). Nessuna copia in chiaro viene salvata nella galleria fotografica o in cartelle pubbliche del telefono.
- **Visualizzazione temporanea PDF:** per il rendering multipagina tramite `PdfRenderer`, l'eventuale buffer temporaneo in area privata viene distrutto immediatamente al termine della decodifica e alla chiusura della sezione.
- **Ri-autenticazione sezione Documenti:** l'accesso alla sezione **Documenti** richiede un'ulteriore verifica locale tramite PIN, sequenza o biometria; all'uscita dalla sezione l'accesso viene nuovamente bloccato e la cache decifrata in RAM viene azzerata.
- **Preferenze grafiche:** i temi personalizzati salvati e le impostazioni dell'app sono conservati localmente tramite Jetpack DataStore / SharedPreferences private.
- **Esclusione dai backup non cifrati:** `android:allowBackup="false"` insieme alle regole in `backup_rules.xml` e `data_extraction_rules.xml` impediscono backup cloud automatici o trasferimenti automatici non cifrati di database, preferenze e file allegati.

## 3. Permessi di sistema e selettori Android
- **`USE_BIOMETRIC`:** utilizzato esclusivamente per verificare l'identità dell'utente tramite il prompt biometrico locale di Android per lo sblocco dell'app e della sezione Documenti. I dati biometrici non sono accessibili all'applicazione.
- **`CAMERA`:** richiesto a runtime **solo** quando l'utente apre esplicitamente lo scanner codici del **Wallet** o la fotocamera fronte/retro nella sezione **Documenti**. Gli scatti vengono acquisiti direttamente in memoria RAM e mai salvati nella galleria di sistema.
- **`INTERNET`:** utilizzato solo su richiesta manuale dell'utente per leggere le release pubbliche su GitHub (`api.github.com`) e aprire nel browser il link ufficiale dell'eventuale `.apk` di aggiornamento.
- **Android Photo Picker e Storage Access Framework (`OpenDocument`):** usati solo su azione esplicita dell'utente per selezionare immagini o file PDF e per scegliere dove salvare o da dove leggere un file `.vault` o `.csv`, senza richiedere permessi ampi di accesso alla memoria (`READ_EXTERNAL_STORAGE`, `READ_MEDIA_IMAGES`).
- **Visibilità app/pacchetti icone (`<queries>`):** usata esclusivamente in locale per selezionare un'icona da associare a una credenziale dai launcher o icon pack installati. L'elenco delle app non viene salvato né trasmesso all'esterno.

## 4. Backup cifrati `.vault` ed esportazione CSV
- I file `.vault` (formato v4) generati su richiesta dell'utente racchiudono in un unico contenitore cifrato (PBKDF2-HMAC-SHA256 + AES-256-GCM con password scelta dall'utente) credenziali, carte Wallet con loghi e Documenti con immagini fronte/retro e PDF. La custodia del file esportato e della password di backup spetta all'utente.
- I file `.csv` esportabili su richiesta esplicita contengono esclusivamente credenziali **in chiaro non cifrate**: l'utente viene avvisato prima del salvataggio ed è responsabile della loro custodia o eliminazione sicura.

## 5. Sicurezza della schermata, appunti e notifiche
- L'app impone **`FLAG_SECURE`** a livello di finestra e sui dialoghi modali (`SecureFlagPolicy.SecureOn`) per bloccare screenshot, registrazioni dello schermo e anteprime nella lista delle app recenti.
- Le scadenze dei documenti vengono evidenziate esclusivamente **all'interno dell'app**, senza inviare notifiche di sistema che possano esporre dati personali sulla schermata di blocco.
- Quando abilitata la pulizia automatica degli appunti, password, chiavi di recupero e numeri documento copiati vengono marcati come sensibili (Android 13+) e cancellati automaticamente dopo 30 secondi o al blocco del vault.

## 6. Eliminazione dei dati
- È possibile eliminare singole credenziali, carte Wallet, documenti o singoli allegati (fronte/retro/PDF) direttamente dall'app, oppure rimuovere l'intero archivio locale cancellando i dati dell'app o disinstallandola.
