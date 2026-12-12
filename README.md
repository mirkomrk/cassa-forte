# Cassa Forte — Password Manager Android Offline (v1.0.0)

**Cassa Forte** è un gestore di credenziali Android nativo scritto in **Kotlin** e **Jetpack Compose**, progettato per funzionare completamente **offline** senza accesso a Internet e senza dipendenze cloud.

---

## Identità e Versionamento

| Parametro | Valore |
|---|---|
| Nome applicazione | `Cassa Forte` |
| `applicationId` | `com.aistudio.vault.mrxkqp` |
| `namespace` | `com.example` |
| `versionName` | `1.0.0` |
| `versionCode` | `1` |
| `minSdk` / `targetSdk` / `compileSdk` | `24` (Android 7.0) / `36` / `36.1` |

> **Nota di stabilità (`applicationId`):** `com.aistudio.vault.mrxkqp` è l'identificativo univoco pubblicato per Android e Google Play. **Non modificarlo** nelle release successive (`1.0.1`, `1.1.0`, ecc.), altrimenti gli aggiornamenti non sovrascriveranno le installazioni esistenti e Google Play rifiuterà l'AAB.

---

## Funzionalità principali (v1.0.0)

- **Sblocco multi-fattore locale:** PIN, sequenza (pattern 3x3), chiave di recupero a 24 caratteri e sblocco biometrico tramite `androidx.biometric`.
- **Cifratura locale per voce:** ogni credenziale usa una chiave dati casuale AES-256-GCM; le chiavi utente sono derivate con PBKDF2-HMAC-SHA256 (`210.000` iterazioni) con protezioni anti-brute-force progressive e rilevamento base delle credenziali con blocco schermata (`FLAG_SECURE`).
- **Gestione completa delle credenziali:** creazione, modifica, ricerca, filtro per categoria, icone predefinite, icone app installate e consultazione di pacchetti icone compatibili installati sul dispositivo con copia locale persistente.
- **Appunti protetti:** pulizia automatica degli appunti dopo 30 secondi per password e chiavi di recupero (con flag `ClipDescription.EXTRA_IS_SENSITIVE` su Android 13+) e pulizia immediata al blocco della cassaforte.
- **Backup cifrati proprietari `.vault`:** esportazione e ripristino cross-dispositivo indipendenti da Android Keystore, protetti da password utente + PBKDF2-HMAC-SHA256 + AES-256-GCM, con anteprima contenuti, rilevamento duplicati e scelta *Aggiungi* / *Sostituisci* atomica.
- **Importazione ed esportazione CSV (SAF):** tramite Android Storage Access Framework con encoding UTF-8, escaping RFC 4180 e avviso esplicito prima dell'esportazione in chiaro.
- **Personalizzazione minimalista:** tema chiaro/scuro/sistema e personalizzazione palette colori persistita con Jetpack DataStore.

---

## Prerequisiti di compilazione

- **JDK 17** (raccomandato per Android Gradle Plugin `9.1.1`)
- **Android SDK** (`compileSdk 36`, Android Build-Tools compatibili)
- **Gradle Wrapper** incluso (`./gradlew`, Gradle `9.3.1`)

> **Keystore Debug dopo clone da GitHub:** il file `debug.keystore` è escluso da Git (`.gitignore`), ma è incluso `debug.keystore.base64`. Prima della prima build locale, esegui:
> ```bash
> base64 -d debug.keystore.base64 > debug.keystore
> ```

---

## Compilazione e installazione locale

### 1. Eseguire i test unitari JVM

```bash
./gradlew :app:testDebugUnitTest
```

### 2. Generare l'APK Debug installabile (`CassaForte-debug.apk`)

```bash
./gradlew :app:packageCassaForteDebugApk
```

Output generati:
- `app/build/outputs/apk/debug/app-debug.apk`
- `app/build/outputs/release-artifacts/CassaForte-debug.apk`

Installazione diretta su smartphone:
- **Tramite USB / ADB:** `adb install -r app/build/outputs/release-artifacts/CassaForte-debug.apk`
- **Senza ADB:** copia `CassaForte-debug.apk` sul telefono e aprilo dal file manager (abilitando *Installa app sconosciute*).

---

## Firma Release e generazione APK / AAB firmati

La configurazione `signingConfigs.release` in `app/build.gradle.kts` legge la firma esclusivamente da variabili d'ambiente:

| Variabile d'ambiente | Significato | Note |
|---|---|---|
| `KEYSTORE_PATH` | Percorso del file `.jks` | Default locale: `${rootDir}/my-upload-key.jks` |
| `STORE_PASSWORD` | Password del keystore | Mai salvarla nel repository |
| `KEY_PASSWORD` | Password della chiave privata | Mai salvarla nel repository |
| *(fisso in Gradle)* | `keyAlias` | Deve essere `"upload"` |

La build release abilita automaticamente **R8** (`isMinifyEnabled = true`, `isShrinkResources = true`) con regole dedicate in `app/proguard-rules.pro`.

### Generare una upload key locale (una sola volta)

```bash
keytool -genkeypair -v \
  -keystore my-upload-key.jks \
  -alias upload \
  -keyalg RSA -keysize 2048 -validity 10000
```

> Conserva `my-upload-key.jks` e le relative password fuori dal repository (i file `*.jks`, `*.keystore`, `*.p12` sono già bloccati in `.gitignore`).

### Generare Release APK e Android App Bundle (AAB) in locale

```bash
export KEYSTORE_PATH="$(pwd)/my-upload-key.jks"
export STORE_PASSWORD="<la-tua-store-password>"
export KEY_PASSWORD="<la-tua-key-password>"

# Prima versione stabile (1.0.0)
./gradlew :app:packageCassaForteReleaseApk :app:packageCassaForteReleaseAab

# Oppure build v1 beta (1.0.0-beta.1)
./gradlew :app:packageCassaForteReleaseApk :app:packageCassaForteReleaseAab -PversionName=1.0.0-beta.1 -PversionCode=1
```

Output generati:
- `app/build/outputs/release-artifacts/CassaForte-release.apk`
- `app/build/outputs/release-artifacts/CassaForte-1.0.0.aab` *(o `CassaForte-1.0.0-beta.1.aab`)*
- `app/build/outputs/mapping/release/` (file di mapping R8 da caricare su Play Console)

---

## CI/CD e Pubblicazione su GitHub Releases (`.github/workflows/android-release.yml`)

Il workflow esegue automaticamente a ogni push su `main`, push di tag `v*`, pull request o avvio manuale (`workflow_dispatch`):

1. Test unitari (`./gradlew :app:testDebugUnitTest`)
2. Packaging di `CassaForte-debug.apk`
3. Se configurati i **GitHub Repository Secrets**, generazione di `CassaForte-<version>-release.apk`, `CassaForte-<version>.aab` e mapping R8
4. Su push di un tag `v*` (es. `v1.0.0-beta.1` marcato automaticamente **Pre-release** o `v1.0.0` marcato **Stable**), pubblicazione automatica della **GitHub Release** con APK e AAB allegati pronti per il download diretto su smartphone.

### Configurare i GitHub Secrets per la firma Release

1. Codifica in Base64 la tua upload key (alias `upload`):
   ```bash
   base64 -w 0 my-upload-key.jks
   ```
2. In GitHub → **Settings → Secrets and variables → Actions → New repository secret**, aggiungi:
   - `SIGNING_KEYSTORE_BASE64`: stringa Base64 del file `.jks`
   - `SIGNING_STORE_PASSWORD`: password del keystore
   - `SIGNING_KEY_PASSWORD`: password della chiave `upload`
3. Carica codice e tag su GitHub:
   ```bash
   git tag -a v1.0.0-beta.1 -m "Cassa Forte v1.0.0-beta.1"
   git push origin v1.0.0-beta.1

   git tag -a v1.0.0 -m "Cassa Forte v1.0.0"
   git push origin v1.0.0
   ```

---

## Dipendenze principali (`gradle/libs.versions.toml`)

- **Kotlin** `2.4.21` / **AGP** `9.1.1` / **KSP** `2.3.14`
- **Jetpack Compose BOM** `2024.09.00` (Material 3, UI, Foundation, Material Icons Core & Extended)
- **AndroidX Activity Compose** `1.10.1` & **Core KTX** `1.18.0`
- **Lifecycle / ViewModel Compose** `2.8.7`
- **Navigation Compose** `2.8.9`
- **Room** `2.7.0` (`room-runtime`, `room-ktx`, KSP `room-compiler`)
- **Jetpack DataStore Preferences** `1.1.7`
- **AndroidX Biometric** `1.1.0`
- **Moshi** `1.15.2` (`moshi-kotlin` + KSP `moshi-kotlin-codegen`)
- **Kotlinx Coroutines** `1.10.2`
- **Test:** JUnit `4.13.2`, Robolectric `4.16.1`, Coroutines Test `1.10.2`, AndroidX Test Core `1.6.1`

*(Le dipendenze Firebase / Retrofit / OkHttp / CameraX presenti commentate nel file Gradle di template non sono incluse nella build.)*

---

## Permessi Android e visibilità pacchetti (`AndroidManifest.xml`)

- **`android.permission.USE_BIOMETRIC`**: sblocco locale tramite sensore biometrico di sistema.
- **Nessun permesso di rete (`INTERNET`)**: l'app non apre connessioni di rete.
- **Nessun permesso storage ampio** (`READ_EXTERNAL_STORAGE`, `READ_MEDIA_IMAGES`) né `QUERY_ALL_PACKAGES`:
  - Esportazione/importazione `.vault` e CSV tramite Android Storage Access Framework (SAF).
  - `<queries>` mirate esclusivamente agli intent di launcher e icon pack standard (ADW, Nova, Apex, Go, Smart Launcher, Atom, LG, OnePlus, Turbo) per consentire la selezione locale delle icone.
- **`android:allowBackup="false"`** con `backup_rules.xml` e `data_extraction_rules.xml` configurati per escludere l'auto-backup di sistema Android.

---

## Risorse Google Play (`store-assets/`)

- `store-assets/icon-512x512.png` — Icona circolare `512x512` (cassaforte minimalista bianca su cerchio nero con trasparenza esterna)
- `store-assets/icon-play-fullbleed-512x512.png` — Variante full-bleed `512x512` su sfondo `#000000` consigliata per Google Play Console
- `store-assets/feature-graphic-1024x500.png` — Feature graphic `1024x500`
- `store-assets/listing-it.md` — Testi scheda Google Play in italiano e note di rilascio v1.0.0
- `store-assets/PRIVACY_POLICY.md` — Informativa sulla privacy
- `store-assets/screenshots/README.md` — Elenco degli screenshot reali richiesti da acquisire su dispositivo/emulatore prima della pubblicazione
