# Cassa Forte — v1.0.0 Beta

> **Stato rilascio:** **Prima versione BETA pubblica (`1.0.0-beta`)** — destinata ai test pubblici prima del rilascio definitivo su Google Play.

## Scarica Cassa Forte v1.0.0 Beta (Android APK)

- **Pagina Release GitHub (`v1.0.0-beta`):** [`https://github.com/mirkomrk/cassa-forte/releases/tag/v1.0.0-beta`](https://github.com/mirkomrk/cassa-forte/releases/tag/v1.0.0-beta)
- **Download diretto APK (`CassaForte-v1.0.0-beta.apk`):** [`https://github.com/mirkomrk/cassa-forte/releases/download/v1.0.0-beta/CassaForte-v1.0.0-beta.apk`](https://github.com/mirkomrk/cassa-forte/releases/download/v1.0.0-beta/CassaForte-v1.0.0-beta.apk)

### Come installare l'APK su Android

1. Scarica **`CassaForte-v1.0.0-beta.apk`** direttamente dalla sezione **Releases** di GitHub sullo smartphone.
2. Tocca il file `.apk` completato nelle notifiche o nel file manager.
3. Se richiesto da Android, autorizza l'installazione da app sconosciute per il browser o file manager e conferma l'installazione.

---

## Identità e Versionamento

| Parametro | Valore |
|---|---|
| Nome applicazione | `Cassa Forte` |
| `applicationId` | `com.aistudio.vault.mrxkqp` |
| `namespace` | `com.example` |
| `versionName` | `1.0.0-beta` |
| `versionCode` | `1` |
| `minSdk` / `targetSdk` / `compileSdk` | `24` (Android 7.0) / `36` / `36.1` |

> **Nota di stabilità (`applicationId`):** `com.aistudio.vault.mrxkqp` è l'identificativo univoco dell'app. **Non modificarlo** nelle versioni future affinché gli aggiornamenti da GitHub o Google Play sovrascrivano correttamente la versione installata.

---

## Funzionalità principali (`v1.0.0-beta`)

### 1. Cassaforte Credenziali e Sicurezza Core
- **Sblocco multi-fattore locale:** PIN, sequenza (pattern 3x3), chiave di recupero a 24 caratteri (con normalizzazione dei caratteri ambigui) e sblocco biometrico (`androidx.biometric`).
- **Cifratura locale AES-256-GCM:** ogni record usa una master key derivata/protetta con Android Keystore e PBKDF2-HMAC-SHA256 (`210.000` iterazioni) con AAD dedicata per ciascuna entità.
- **Protezione anti-cattura (`FLAG_SECURE`):** screenshot e registrazione dello schermo disabilitati su tutta l'applicazione e su tutti i dialoghi modali (`SecureFlagPolicy.SecureOn`), oltre alla schermatura nelle app recenti.
- **Pulizia automatica appunti:** i dati sensibili copiati (password, chiave di recupero, numero documento) vengono marcati come sensibili su Android 13+ e rimossi dagli appunti dopo 30 secondi o al blocco dell'app.
- **Gestione credenziali, generatore password e icone:** creazione, modifica, ricerca, filtri per categoria, **generatore password crittograficamente sicuro (`SecureRandom`)** configurabile da `8` a `64` caratteri (maiuscole, minuscole, numeri, simboli, esclusione caratteri ambigui `0/O/1/l/I`, barra di robustezza/entropia, copia protetta e salvataggio rapido per siti e app accessibile dalla barra superiore, dalle Impostazioni o durante la creazione/modifica), icone predefinite, icone app installate e pacchetti icone compatibili.

### 2. Wallet — Carte Fedeltà e Carte Spesa
Accessibile dal pulsante **Wallet** in basso a sinistra nella schermata principale:
- **Gestione completa delle carte:** negozio/catena, nome personalizzato, categoria (`Supermercato`, `Carburante`, `Negozi`, `Farmacia`, `Abbigliamento`, `Altro`), numero tessera, codice a barre, QR Code, logo/immagine personalizzata, preferiti e note personali.
- **Tre modalità di acquisizione codici (100% locali):**
  1. **Scansione tramite fotocamera** (CameraX + Google ML Kit Barcode Scanning con fallback ZXing).
  2. **Inserimento manuale** con validazione formato e preservazione fedele del valore originale (inclusi gli zeri iniziali).
  3. **Importazione da immagine** tramite Android Photo Picker con riconoscimento automatico sul dispositivo.
- **Formati supportati:** `QR Code`, `EAN-8`, `EAN-13`, `UPC-A`, `UPC-E`, `Code 128`, `Code 39`, `PDF417`.
- **Visualizzazione dedicata:** scheda carta ad alta leggibilità con codice a barre / QR Code ingrandito per la lettura alle casse, filtro per categoria, preferiti, ricerca e ordinamento alfabetico o per preferenza.

### 3. Documenti — Archivio Privato Sensibile
Accessibile dal **pulsante circolare centrale** nella barra inferiore della schermata principale:
- **Accesso con ri-autenticazione dedicata:** prima di aprire la sezione **Documenti**, l'app richiede nuovamente la verifica tramite **PIN**, **Sequenza** o **Biometria**; uscendo dalla sezione o bloccando il vault, Documenti si riblocca automaticamente e svuota la cache decifrata in RAM.
- **Tipologie gestite:** `Codice fiscale`, `Tessera sanitaria`, `Carta d'identità`, `Patente di guida`, `Passaporto` e `Altro documento` (tipologia personalizzata).
- **Dati e allegati completi:** nome, tipologia, intestatario, numero documento (opzionale con copia rapida protetta), data di emissione, data di scadenza, ente di rilascio, **immagine fronte**, **immagine retro** separate, allegato **PDF** e note personali.
- **Acquisizione privata e sicura:**
  - Fotocamera **CameraX** dedicata per **Fronte** e **Retro** con cattura diretta in memoria RAM (**nessuna copia salvata in galleria o cartelle pubbliche**).
  - Importazione immagini da Android Photo Picker (`PickVisualMedia`) senza permessi di lettura galleria.
  - Importazione PDF (`OpenDocument` per `application/pdf`).
- **Visualizzazione avanzata:**
  - Scheda dettaglio con sezioni **Fronte** e **Retro** ordinate e indipendenti.
  - Visualizzatore immagini a schermo intero con **pinch-to-zoom (`1x–5x`)** e trascinamento.
  - Visualizzatore **PDF multipagina** a schermo intero tramite `PdfRenderer` con pulizia immediata dei buffer temporanei al termine.
  - Modifica, eliminazione con conferma, sostituzione/rimozione individuale di fronte, retro e PDF.
  - Ricerca per nome, tipologia, intestatario, ente o numero; filtri per tipologia o scadenza; evidenziazione in-app delle **scadenze prossime** (entro 60 giorni) o scadute e **promemoria locale opzionale 1 mese prima della scadenza** (`AlarmManager` + `POST_NOTIFICATIONS` su Android 13+) con testo generico non sensibile (`VISIBILITY_PRIVATE`, zero nomi, numeri o dettagli del documento sulla schermata di blocco o nelle notifiche).
- **Archiviazione cifrata locale:** metadati cifrati in Room (`vault_documents`) e file binari cifrati **AES-256-GCM** (`.enc`) nella directory privata `filesDir/vault_documents_enc`, esclusi dai backup cloud/dispositivo non cifrati (`android:allowBackup="false"`).

### 4. Design Adattivo (Smartphone, Pieghevoli e Tablet), Temi, Aggiornamenti, Backup e Server Privati
- **Layout adattivo multi-formato (`VaultAdaptiveContainer`):** interfaccia calcolata in tempo reale sui vincoli del contenitore (*container-based*) senza valori fissi di risoluzione, compatibile con:
  - **Smartphone ultra-compatti (`< 360dp`) e modalità orizzontale (*landscape*):** padding e spaziature adattivi, tastierino PIN e griglia sequenza scalati dinamicamente mantenendo target touch `>= 48dp`, troncamento sicuro dei pulsanti su una riga, scorrimento e `imePadding()` sui moduli, e gestione automatica di notch/fori display (`displayCutout`).
  - **Smartphone compatti (`360–599dp`):** barra superiore con **Generatore password**, **Backup e Ripristino** e **Impostazioni**; barra inferiore circolare coerente con **Wallet** (solo icona portafoglio) a sinistra, pulsante circolare centrale prominente **Documenti** e **`+`** (Nuove credenziali) a destra.
  - **Pieghevoli e Tablet (`600–839dp` Medium / `>= 840dp` Expanded):** sostituzione automatica della barra inferiore con **Navigation Rail** laterale dedicata (**Credenziali**, **Documenti**, **Wallet**, **Nuovo**), elenchi in griglia multi-colonna (**2–3 colonne** per Credenziali, Wallet e Documenti), schermate **Sblocco / Setup / Accesso Documenti** a due pannelli affiancati e viste **due colonne (*split-pane*)** su Impostazioni, Backup/Server privati, Aggiornamenti e schede dettaglio/inserimento di Credenziali, Wallet e Documenti, oltre a dialoghi modali vincolati in larghezza e altezza.
- **Temi personalizzati salvabili, `Applica tema`, deposito ed importazione:** personalizzazione di tutti i 10 slot colore separata per modalità **Chiaro / Scuro / Sistema**, anteprima in tempo reale, verifica contrasto WCAG, preset modificabili, pulsanti dedicati **`Salva tema`** e **`Applica tema`** sia per la palette personalizzata corrente (con disattivazione automatica dei colori dinamici) sia su ogni scheda in **Temi salvati** (insieme a modifica, duplicazione, esportazione ed eliminazione con conferma), oltre a **`Deposita tema`** e **`Importa tema`** in formato portabile `.cassafortetheme.json` tramite selettore di sistema Android (SAF) con validazione schema/colori e disambiguazione automatica dei nomi duplicati.
- **Ricerca aggiornamenti in-app (`Impostazioni → Aggiornamenti`):** interrogazione manuale delle **GitHub Releases API** (`https://api.github.com/repos/{owner}/{repo}/releases`), confronto strutturato tra versioni stabili e beta, lettura changelog e apertura del download diretto dell'asset `.apk` nel browser di sistema (con installazione confermata dall'utente tramite Android).
- **Backup cifrati `.vault` (v4) e Import/Export CSV (SAF):** i backup `.vault` proteggono con password dedicata (PBKDF2-HMAC-SHA256 + AES-256-GCM) credenziali, icone, carte Wallet (con loghi) e documenti (con immagini fronte/retro e PDF cifrati), mantenendo la retrocompatibilità con i backup precedenti v1/v2/v3. L'esportazione CSV riguarda le credenziali ed è protetta da avviso esplicito prima del salvataggio in chiaro.
- **Backup e Ripristino su Server Privato (Nextcloud / ownCloud / WebDAV locale):**
  - Configurazione e salvataggio di più server privati (**Nextcloud / ownCloud** oppure **WebDAV / NAS locale** come CasaOS, Synology, TrueNAS) con credenziali cifrate localmente in AES-256-GCM nel database Room (`private_backup_servers`, migrazione v6).
  - **Test connessione** diretto (`PROPFIND`) e creazione automatica della cartella remota (`MKCOL`).
  - Invio su server sia di un **nuovo backup cifrato `.vault`** generato al momento, sia di una **copia di un file `.vault` già salvato** sul dispositivo (validato prima dell'invio).
  - **Sfoglia e ripristina da server:** elenco dei file `.vault` remoti, download controllato ed esecuzione del flusso completo di verifica passphrase e anteprima prima dell'importazione.
  - **Sicurezza di rete:** `HTTPS` obbligatorio per domini pubblici, `HTTP` consentito esclusivamente per host locali/LAN/VPN privati (`192.168.x.x`, `10.x.x.x`, `172.16-31.x.x`, `100.64.x.x`, `.local`, `.lan`), supporto certificati CA utente per homelab (`network_security_config.xml`), blocco dei reindirizzamenti HTTP e parser XML protetto contro entità esterne.

---

## Configurare GitHub Actions e pubblicare una release

Il workflow `.github/workflows/android-release.yml` esegue automaticamente i test unitari, compila e firma `CassaForte-v<versionName>.apk` e `.aab`, verifica che gli artefatti esistano e li allega alla GitHub Release corrispondente (gestendo automaticamente `versionCode` da `github.run_number` o input manuale).

1. **Genera una upload key (se non ne possiedi già una):**
   ```bash
   keytool -genkeypair -v \
     -keystore my-upload-key.jks \
     -alias upload \
     -keyalg RSA -keysize 2048 -validity 10000
   ```
2. **Codifica il keystore e aggiungi i 3 Secrets su GitHub** (*Settings → Secrets and variables → Actions*):
   ```bash
   base64 -w 0 my-upload-key.jks
   ```
   - `SIGNING_KEYSTORE_BASE64`
   - `SIGNING_STORE_PASSWORD`
   - `SIGNING_KEY_PASSWORD`
3. **Crea e invia il tag (oppure avvia manualmente da *Actions → Run workflow*):**
   ```bash
   git add .
   git commit -m "Update Cassa Forte features and GitHub documentation"
   git push origin main
   git tag -a v1.0.0-beta -m "Cassa Forte v1.0.0 Beta"
   git push origin v1.0.0-beta
   ```

*(Nota: la build in GitHub Actions imposta automaticamente `GITHUB_REPOSITORY` nel `BuildConfig`, così l'APK compilato punta al repository ufficiale senza configurazione manuale.)*

---

## Compilazione manuale da sorgente (Android Studio / Terminale)

Prerequisiti: **JDK 17**, **Android SDK** (`compileSdk 36`), **Gradle Wrapper** (`./gradlew`).

```bash
# 1. Prepara debug.keystore per i test unitari (se hai clonato da Git)
base64 -d debug.keystore.base64 > debug.keystore

# 2. Esegui i test unitari JVM e Robolectric
./gradlew :app:testDebugUnitTest

# 3. Compila APK e AAB Release firmati
export KEYSTORE_PATH="$(pwd)/my-upload-key.jks"
export STORE_PASSWORD="<la-tua-store-password>"
export KEY_PASSWORD="<la-tua-key-password>"
export GITHUB_REPOSITORY="mirkomrk/cassa-forte"

./gradlew :app:packageCassaForteReleaseApk :app:packageCassaForteReleaseAab
```

Output generati:
- `app/build/outputs/release-artifacts/CassaForte-v1.0.0-beta.apk`
- `app/build/outputs/release-artifacts/CassaForte-v1.0.0-beta.aab`
- `app/build/outputs/mapping/release/`

---

## Permessi Android (`AndroidManifest.xml`)

- **`android.permission.USE_BIOMETRIC`**: sblocco locale del vault e della sezione Documenti tramite sensore biometrico di sistema.
- **`android.permission.CAMERA`**: richiesto a runtime **solo** quando l'utente sceglie di scansionare un codice a barre / QR Code nel **Wallet** o di fotografare fronte/retro in **Documenti**. Tutte le immagini vengono acquisite ed elaborate localmente sul dispositivo senza salvataggio nella galleria pubblica né invio in rete.
- **`android.permission.POST_NOTIFICATIONS`** *(Android 13+)*: richiesto a runtime **solo** se l'utente attiva l'interruttore *Promemoria 1 mese prima* su un documento con scadenza. Le notifiche locali usano `VISIBILITY_PRIVATE` e testo generico privo di dati personali, numeri o tipologie di documento.
- **`android.permission.INTERNET`**: utilizzato **esclusivamente** su azione esplicita dell'utente in due casi: quando avvia manualmente il controllo aggiornamenti in *Impostazioni → Aggiornamenti* (API pubblica GitHub Releases) e quando testa, invia o ripristina un backup `.vault` cifrato verso un server privato **Nextcloud / WebDAV** configurato dall'utente stesso. Nessuna telemetria né invio automatico in background verso server esterni.
- **`<queries>` mirate**: visibilità limitata a launcher e pacchetti icone compatibili per scegliere icone personalizzate locali (senza `QUERY_ALL_PACKAGES` né permessi di archiviazione `READ_EXTERNAL_STORAGE` / `READ_MEDIA_IMAGES`).
- **`android:allowBackup="false"`** (+ `backup_rules.xml` / `data_extraction_rules.xml`): backup cloud e trasferimenti automatici non cifrati di Android disabilitati per database, preferenze e file allegati.

---

## Documentazione aggiuntiva nel repository

- [`CHANGELOG.md`](CHANGELOG.md) — Registro delle funzionalità introdotte in `v1.0.0-beta`.
- [`store-assets/PRIVACY_POLICY.md`](store-assets/PRIVACY_POLICY.md) — Informativa sulla privacy offline, gestione locale di credenziali/Wallet/Documenti e trasferimenti espliciti cifrati verso server privati.
- [`store-assets/listing-it.md`](store-assets/listing-it.md) — Testi e checklist per la scheda Google Play Store.
- [`store-assets/screenshots/README.md`](store-assets/screenshots/README.md) — Guida all'acquisizione degli screenshot reali con `FLAG_SECURE`.
