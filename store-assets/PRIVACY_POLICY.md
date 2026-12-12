# Informativa sulla Privacy — Cassa Forte

**Ultimo aggiornamento:** Versione 1.0.0

**Cassa Forte** (`com.aistudio.vault.mrxkqp`) è un'applicazione Android progettata per funzionare **esclusivamente offline** sul dispositivo dell'utente.

## 1. Dati raccolti o trasmessi
- **Nessuna raccolta dati remota:** Cassa Forte **non** dichiara né utilizza il permesso `INTERNET` e **non** invia credenziali, metadati, telemetria o dati di utilizzo a server esterni o terze parti.
- **Nessuna analisi o pubblicità:** l'app non integra SDK pubblicitari, sistemi di tracciamento o librerie analytics.

## 2. Archiviazione locale dei dati
- Le credenziali inserite dall'utente vengono memorizzate esclusivamente nella memoria privata dell'applicazione su dispositivo, cifrate localmente con **AES-256-GCM**.
- Le preferenze di aspetto e comportamento sono salvate localmente tramite Jetpack DataStore / SharedPreferences private.
- L'auto-backup cloud di Android (`android:allowBackup="false"`) è disabilitato per evitare copie automatiche non gestite direttamente dall'utente.

## 3. Permessi di sistema e visibilità pacchetti
- **`USE_BIOMETRIC`:** utilizzato esclusivamente per verificare l'identità dell'utente tramite il prompt biometrico locale del sistema Android. I dati biometrici restano gestiti dal sistema operativo e non sono accessibili all'app.
- **Visibilità app/pacchetti icone (`<queries>`):** usata esclusivamente sul dispositivo per consentire all'utente di scegliere un'icona da associare a una credenziale dai launcher/icon pack compatibili installati, salvandone eventualmente una copia locale privata. L'elenco delle app installate non viene salvato né trasmesso all'esterno.
- **Selettore file di sistema (Storage Access Framework):** usato solo su azione esplicita dell'utente per scegliere dove salvare o da dove leggere un file `.vault` o `.csv`.

## 4. Backup `.vault` ed esportazione CSV
- I file `.vault` generati su richiesta dell'utente sono cifrati con password scelta dall'utente (PBKDF2-HMAC-SHA256 + AES-256-GCM). La responsabilità della custodia del file esportato e della relativa password spetta all'utente.
- I file `.csv` esportati su richiesta esplicita contengono **dati in chiaro non cifrati**: l'utente viene avvisato prima della scrittura su disco ed è responsabile della loro custodia o eliminazione sicura.

## 5. Sicurezza degli appunti e della schermata
- L'app abilita `FLAG_SECURE` per impedire la cattura della schermata da app terze e nascondere i contenuti sensibili nell'anteprima delle app recenti.
- Quando abilitata la relativa opzione (attiva per impostazione predefinita), password e chiavi di recupero copiate vengono marcate come sensibili (Android 13+) e rimosse automaticamente dagli appunti dopo 30 secondi o al blocco della cassaforte.

## 6. Eliminazione dei dati
- È possibile eliminare singole credenziali dall'app oppure cancellare l'intero archivio locale disinstallando l'applicazione o cancellandone i dati dalle impostazioni di Android.
