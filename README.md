# Cassa Forte — v1.0.0 Beta

> **Stato rilascio:** **Prima versione BETA pubblica (`1.0.0-beta`)** — destinata ai test pubblici prima del rilascio definitivo su Google Play.

## Scarica Cassa Forte v1.0.0 Beta (Android APK)

- **Pagina Release GitHub (`v1.0.0-beta`):** [`https://github.com/mirkomrk/cassa-forte/releases/tag/v1.0.0-beta`](https://github.com/mirkomrk/cassa-forte/releases/tag/v1.0.0-beta)
- **Download diretto APK (`CassaForte-v1.0.0-beta.apk`):** [`https://github.com/mirkomrk/cassa-forte/releases/download/v1.0.0-beta/CassaForte-v1.0.0-beta.apk`](https://github.com/mirkomrk/cassa-forte/releases/download/v1.0.0-beta/CassaForte-v1.0.0-beta.apk)

*(Sostituisci `<OWNER>/<REPO>` con il percorso del tuo repository GitHub dopo aver eseguito il push e avviato la pipeline di release con i Secret di firma.)*

### Come installare l'APK su Android

1. Scarica **`CassaForte-v1.0.0-beta.apk`** direttamente dalla sezione **Releases** di GitHub sullo smartphone.
2. Tocca il file `.apk` completato nelle notifiche o nel file manager.
3. Se richiesto da Android, autorizza l'installazione da app sconosciute per il browser/file manager e conferma l'installazione.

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

- **Sblocco multi-fattore locale:** PIN, sequenza (pattern 3x3), chiave di recupero a 24 caratteri e sblocco biometrico (`androidx.biometric`).
- **Cifratura locale AES-256-GCM:** ogni credenziale usa una chiave dati casuale cifrata con PBKDF2-HMAC-SHA256 (`210.000` iterazioni), con protezione anti-screenshot (`FLAG_SECURE`) e pulizia automatica degli appunti sensibili dopo 30 secondi.
- **Gestione credenziali e icone:** creazione, modifica, ricerca, filtri per categoria, icone predefinite, icone app installate e pacchetti icone compatibili con salvataggio locale persistente.
- **Temi personalizzati salvabili (`Salva tema`):** personalizzazione completa di tutti i 10 slot colore (pulsanti, testo, testo secondario, selezione, bordi, icone, sfondo, superfici, ecc.) separata per modalità **Chiaro / Scuro / Sistema**, con possibilità di salvare temi con nome personalizzato, applicarli istantaneamente, modificarli, duplicarli ed eliminarli con conferma.
- **Ricerca aggiornamenti in-app (`Impostazioni → Aggiornamenti`):** interrogazione manuale delle **GitHub Releases API** (`https://api.github.com/repos/{owner}/{repo}/releases`), confronto strutturato tra versioni stabili e beta, visualizzazione del changelog e apertura del download diretto dell'asset `.apk` nel browser di sistema (con conferma di installazione tramite Android).
- **Backup cifrati `.vault` e Import/Export CSV (SAF):** backup cross-dispositivo indipendenti da Android Keystore e scambio CSV UTF-8 con avviso esplicito.

---

## Configurare GitHub Actions e pubblicare `v1.0.0-beta`

Il workflow `.github/workflows/android-release.yml` compila e firma automaticamente `CassaForte-v1.0.0-beta.apk`, verifica che il file esista e lo pubblica nella Release GitHub corrispondente.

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
3. **Crea e invia il tag `v1.0.0-beta` (oppure avvia manualmente da *Actions → Run workflow*):**
   ```bash
   git add .
   git commit -m "Prepare Cassa Forte v1.0.0-beta"
   git push origin main
   git tag -a v1.0.0-beta -m "Cassa Forte v1.0.0 Beta"
   git push origin v1.0.0-beta
   ```

*(Nota: la build in GitHub Actions imposta automaticamente `GITHUB_REPOSITORY` nel `BuildConfig`, così l'APK `CassaForte-v1.0.0-beta.apk` punta già al repository ufficiale senza configurazione manuale.)*

---

## Compilazione manuale da sorgente (Android Studio / Terminale)

Prerequisiti: **JDK 17**, **Android SDK** (`compileSdk 36`), **Gradle Wrapper** (`./gradlew`).

```bash
# 1. Prepara debug.keystore per i test unitari (se hai clonato da Git)
base64 -d debug.keystore.base64 > debug.keystore

# 2. Esegui i test unitari JVM
./gradlew :app:testDebugUnitTest

# 3. Compila l'APK Release firmato (CassaForte-v1.0.0-beta.apk)
export KEYSTORE_PATH="$(pwd)/my-upload-key.jks"
export STORE_PASSWORD="<la-tua-store-password>"
export KEY_PASSWORD="<la-tua-key-password>"
export GITHUB_REPOSITORY="<OWNER>/<REPO>"

./gradlew :app:packageCassaForteReleaseApk :app:packageCassaForteReleaseAab
```

Output generati:
- `app/build/outputs/release-artifacts/CassaForte-v1.0.0-beta.apk`
- `app/build/outputs/release-artifacts/CassaForte-v1.0.0-beta.aab`
- `app/build/outputs/mapping/release/`

---

## Permessi Android (`AndroidManifest.xml`)

- **`android.permission.USE_BIOMETRIC`**: sblocco locale con sensore biometrico di sistema.
- **`android.permission.INTERNET`**: utilizzato **esclusivamente** quando l'utente avvia manualmente il controllo aggiornamenti in *Impostazioni → Aggiornamenti* per interrogare l'API pubblica GitHub Releases. Nessuna credenziale lascia il dispositivo.
- **`<queries>` mirate**: visibilità limitata a launcher e pacchetti icone per selezionare icone personalizzate locali (senza `QUERY_ALL_PACKAGES` né permessi di archiviazione esterni).
- **`android:allowBackup="false"`**: backup cloud Android di sistema disabilitato.
