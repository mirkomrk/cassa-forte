# Screenshot Google Play — Istruzioni acquisizione reale

Questa cartella non contiene screenshot pre-generati o mockup sintetici perché l'ambiente di build non dispone di un emulatore Android o di `adb` per eseguire rendering reali dell'interfaccia.

Prima di pubblicare **Cassa Forte v1.0.0** su Google Play Console, acquisisci almeno **4 screenshot reali** (consigliato formato verticale `9:16` / `1080x1920` o `1080x2400` PNG/JPEG) da uno smartphone reale o dall'emulatore di Android Studio:

1. `01_unlock.png` — Schermata di sblocco (PIN / Sequenza / Biometria)
2. `02_vault_list.png` — Lista credenziali nella cassaforte con filtri categoria *(usando solo voci fittizie non personali)*
3. `03_credential_detail.png` — Dettaglio o editor credenziale con icona personalizzata / scelta da pacchetto icone
4. `04_backup_settings.png` — Schermata Backup cifrato `.vault` / Import-Export CSV oppure Impostazioni tema colori

## Nota su `FLAG_SECURE` durante l'acquisizione

In `MainActivity.kt` la release `1.0.0` attiva `WindowManager.LayoutParams.FLAG_SECURE` per proteggere le credenziali da screenshot non autorizzati. Di conseguenza, i tasti fisici di screenshot dello smartphone producono schermate nere sull'app aperta.

Per acquisire gli screenshot promozionali su Android Studio:
- Avvia la build debug sull'emulatore di Android Studio utilizzando il pulsante **Take Screenshot** della toolbar dell'emulatore o **Layout Inspector / Device Explorer** (oppure disattiva temporaneamente `FLAG_SECURE` **solo** in locale su build debug non destinata a commit, ricordandoti di ripristinarlo prima del rilascio).
