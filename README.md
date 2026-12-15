# Cassa Forte

**Cassa Forte** è un'app Android per custodire credenziali, carte fedeltà e documenti personali in una cassaforte locale protetta da cifratura.

> **Stato:** beta pubblica (`1.0.0-beta`). Prima di affidare all'app dati importanti, conserva una copia di backup e verifica di poterla ripristinare.

[Scarica l'ultima versione](https://github.com/mirkomrk/cassa-forte/releases) · [Registro modifiche](CHANGELOG.md) · [Informativa privacy](store-assets/PRIVACY_POLICY.md)

<p align="center">
  <img src="store-assets/photo_2026-12-16_00-31-30.jpg" alt="Panoramica grafica delle schermate e delle funzioni di Cassa Forte" width="800">
</p>
<p align="center"><em>Grafica illustrativa: alcune diciture mostrano obiettivi futuri e non funzioni già disponibili.</em></p>

## Funzionalità

- **Credenziali:** archivio ricercabile, categorie, preferiti, icone e generatore di password.
- **Wallet:** carte fedeltà e codici a barre o QR, inseriti manualmente, letti dalla fotocamera o importati da un'immagine.
- **Documenti:** archivio per documenti personali con immagini fronte/retro e PDF, date di scadenza e promemoria locali facoltativi.
- **Sblocco:** PIN, sequenza, biometria del dispositivo e codice di recupero. La sezione Documenti richiede una nuova autenticazione.
- **Backup e ripristino:** archivio `.vault` cifrato con password; invio facoltativo a un server WebDAV configurato dall'utente. È disponibile anche l'importazione e l'esportazione CSV delle credenziali; il CSV esportato contiene dati non cifrati.
- **Personalizzazione:** temi e icone configurabili; layout adattivo per telefoni, pieghevoli e tablet.

## Piattaforme

Al momento Cassa Forte è disponibile solo per Android. Una versione Linux è in programma, ma non è ancora implementata né distribuita.

## Sicurezza e privacy

I dati dell'archivio e gli allegati dei documenti sono cifrati localmente con AES-GCM. La chiave dell'archivio è protetta con Android Keystore; l'app usa PBKDF2-HMAC-SHA256 per la derivazione delle chiavi. Gli screenshot e le anteprime nelle app recenti sono bloccati. L'app non usa analytics o pubblicità.

La connessione Internet è usata quando l'utente controlla gli aggiornamenti su GitHub o avvia un trasferimento verso il proprio server WebDAV. Non è prevista la sincronizzazione automatica dei dati. I backup Android automatici sono disabilitati: per trasferire l'archivio tra dispositivi usa un backup `.vault` e conserva separatamente la relativa password. L'esportazione CSV contiene credenziali in chiaro.

Leggi l'[informativa privacy completa](store-assets/PRIVACY_POLICY.md) per dettagli su dati, permessi e trasferimenti.

## Requisiti

- Android 7.0 (API 24) o successivo.
- Per compilare: JDK 17 e Android SDK Platform 36, livello di estensione 1 (API 36.1).
- Per la fotocamera serve un dispositivo compatibile; l'app consente comunque l'inserimento manuale e l'importazione di immagini.

## Installazione

Scarica l'APK dalla [pagina delle release](https://github.com/mirkomrk/cassa-forte/releases) e installalo sul dispositivo Android. Se installi l'APK manualmente, Android potrebbe chiederti di autorizzare l'installazione da quella specifica app o sorgente.

## Compilazione da sorgente

Clona il repository e compila la variante debug:

```bash
git clone https://github.com/mirkomrk/cassa-forte.git
cd cassa-forte

# Crea il keystore debug locale richiesto dalla configurazione Gradle
keytool -genkeypair -v \
  -keystore debug.keystore \
  -storepass android \
  -alias androiddebugkey \
  -keypass android \
  -keyalg RSA -keysize 2048 -validity 10000 \
  -dname "CN=Android Debug,O=Android,C=US"

./gradlew :app:assembleDebug
```

Il keystore debug è locale e ignorato da Git. Una volta creato, puoi eseguire i test unitari:

```bash
./gradlew :app:testDebugUnitTest
```

Per creare APK e AAB release firmati, configura un keystore di upload e le variabili d'ambiente `KEYSTORE_PATH`, `STORE_PASSWORD` e `KEY_PASSWORD`, poi esegui:

```bash
./gradlew :app:packageCassaForteReleaseApk :app:packageCassaForteReleaseAab
```

Gli artefatti vengono salvati in `app/build/outputs/release-artifacts/`. Non condividere il keystore né le relative password. Per pubblicare release tramite GitHub Actions sono necessari i repository secrets `SIGNING_KEYSTORE_BASE64`, `SIGNING_STORE_PASSWORD` e `SIGNING_KEY_PASSWORD`.

## Struttura del repository

- `app/src/main/java/` — codice dell'app Android.
- `app/src/test/` — test unitari e Robolectric.
- `.github/workflows/android-release.yml` — workflow CI per test, build e pubblicazione delle release.
- `store-assets/` — informativa privacy, materiali e testi per la scheda dello store.
- `store-assets/` — immagini, informativa privacy, materiali e testi per la scheda dello store.
- `CHANGELOG.md` — cronologia delle modifiche.

### Aggiungere un'immagine al README

Metti il file nella cartella `store-assets/` e inseriscilo nel README con un percorso relativo:

```bash
mkdir -p store-assets
cp /percorso/della/immagine.jpg store-assets/nome-immagine.jpg
```

```markdown
![Descrizione dell'immagine](store-assets/nome-immagine.jpg)
```

### Licenza

Il codice di Cassa Forte è distribuito secondo i termini della **GNU General Public License v3.0** (`GPL-3.0-only`). Consulta il file [LICENSE](LICENSE).
