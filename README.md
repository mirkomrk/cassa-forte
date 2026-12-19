# Cassa Forte

**Cassa Forte** è un'app Android per custodire credenziali, carte fedeltà e documenti personali in una cassaforte locale protetta da cifratura.

> **Stato:** beta pubblica (`1.0.0-beta`). Prima di affidare all'app dati importanti, conserva una copia di backup e verifica di poterla ripristinare.

[Scarica l'ultima versione](https://github.com/mirkomrk/cassa-forte/releases) · [Registro modifiche](CHANGELOG.md) · [Informativa privacy](store-assets/PRIVACY_POLICY.md)

<p align="center">
  <img src="store-assets/photo_2026-12-16_00-31-30.jpg" alt="Panoramica grafica delle schermate e delle funzioni di Cassa Forte" width="800">
</p>
<p align="center"><em>Grafica illustrativa: alcune diciture mostrano obiettivi futuri e non funzioni già disponibili.</em></p>

# Cassa Forte

**Cassa Forte** è un'app Android per custodire credenziali, carte fedeltà e copie digitali di documenti personali in un archivio protetto sul dispositivo.

> **Versione:** `2.0.0-beta`. Il progetto è in beta: conserva backup aggiornati e verifica il ripristino prima di affidare all'app dati importanti.

[Release](https://github.com/mirkomrk/cassa-forte/releases) · [Registro modifiche](CHANGELOG.md) · [Informativa privacy](store-assets/PRIVACY_POLICY.md)

<p align="center">
  <img src="store-assets/photo_2026-12-16_00-31-30.jpg" alt="Schermate di Cassa Forte" width="800">
</p>

## Funzioni

- **Credenziali:** archivio ricercabile, categorie, preferiti, icone, generatore di password e importazione/esportazione CSV. Il CSV esportato contiene dati in chiaro.
- **Wallet:** carte fedeltà e codici a barre o QR, inseriti manualmente, letti dalla fotocamera o importati da un'immagine.
- **Documenti:** archivio di documenti personali con immagini fronte/retro e PDF, date di scadenza e promemoria locali opzionali.
- **Accesso:** PIN, sequenza di sblocco e biometria forte del dispositivo (se disponibile); è presente anche il recupero dell'accesso. Documenti richiede una nuova autenticazione.
- **Backup e ripristino:** file `.vault` cifrati con una password scelta dall'utente, con anteprima e opzioni di unione o sostituzione. È possibile usare un server WebDAV configurato dall'utente.
- **Temi:** personalizzazione, salvataggio, importazione ed esportazione di temi.
- **Interfaccia adattiva:** layout per telefoni, orientamento orizzontale, pieghevoli e tablet.

## Sicurezza e privacy

I record e gli allegati dei documenti sono cifrati nell'archivio privato dell'app. Il codice implementa AES-GCM e usa PBKDF2-HMAC-SHA256 per derivare chiavi; il PIN è protetto con una chiave gestita tramite Android Keystore. Queste caratteristiche descrivono l'implementazione software e non costituiscono una certificazione di sicurezza.

L'app non esegue sincronizzazioni automatiche: la rete è usata per le operazioni avviate dall'utente, come il controllo degli aggiornamenti e il trasferimento di backup WebDAV. I backup Android automatici sono disabilitati. Il file CSV esportato non è cifrato: conservalo con attenzione ed eliminalo quando non serve più.

Consulta l'[informativa privacy](store-assets/PRIVACY_POLICY.md) per i dettagli su dati e permessi.

## Requisiti

- Android 7.0 (API 24) o successivo.
- Per compilare: JDK 17 e Android SDK Platform 36, livello di estensione 1 (API 36.1).
- La fotocamera è facoltativa: codici e documenti possono essere aggiunti anche tramite inserimento manuale o selezione di file.

## Installazione

Scarica l'APK dalla [pagina delle release](https://github.com/mirkomrk/cassa-forte/releases). Per installarlo manualmente, Android potrebbe chiedere di autorizzare l'installazione da quella specifica app o sorgente.

## Compilazione da sorgente

Estrai lo ZIP del progetto, apri un terminale nella cartella che contiene `gradlew` e configura JDK 17 e Android SDK Platform 36.1. Su Linux/macOS, esegui:

```bash
chmod +x gradlew
printf 'sdk.dir=%s\n' "$HOME/Android/Sdk" > local.properties

# Crea il keystore debug richiesto dal progetto, solo la prima volta
keytool -genkeypair -v \
  -keystore debug.keystore \
  -storepass android \
  -alias androiddebugkey \
  -keypass android \
  -keyalg RSA -keysize 2048 -validity 10000 \
  -dname "CN=Android Debug,O=Android,C=US"

./gradlew :app:assembleDebug
```

Se Android SDK è installato in un percorso diverso, sostituisci `$HOME/Android/Sdk` con il suo percorso. L'APK debug si trova in `app/build/outputs/apk/debug/app-debug.apk`. Per eseguire i test unitari:

```bash
./gradlew :app:testDebugUnitTest
```

Per generare APK e AAB release firmati servono un keystore di pubblicazione e le variabili d'ambiente `KEYSTORE_PATH`, `STORE_PASSWORD` e `KEY_PASSWORD`:

```bash
./gradlew :app:packageCassaForteReleaseApk :app:packageCassaForteReleaseAab
```

Gli artefatti release sono salvati in `app/build/outputs/release-artifacts/`. Non condividere il keystore o le password. Per pubblicare release tramite GitHub Actions sono richiesti i repository secrets `SIGNING_KEYSTORE_BASE64`, `SIGNING_STORE_PASSWORD` e `SIGNING_KEY_PASSWORD`.

## Struttura del repository

- `app/src/main/` — codice e risorse Android.
- `app/src/test/` — test unitari e test Robolectric.
- `.github/workflows/android-release.yml` — workflow GitHub Actions per test, build e release.
- `store-assets/` — immagini, informativa privacy e materiali dello store.
- `CHANGELOG.md` — cronologia delle modifiche.

## Licenza

Nel repository distribuito non è presente un file `LICENSE`; verifica i termini di licenza con il titolare del progetto prima di riutilizzare o redistribuire il codice.

