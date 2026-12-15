# Screenshot GitHub & Google Play — Istruzioni acquisizione reale

Questa cartella non contiene screenshot pre-generati o mockup sintetici perché l'ambiente di build non dispone di un emulatore Android o di `adb` per eseguire rendering reali dell'interfaccia.

Prima di pubblicare gli screenshot su GitHub o Google Play Console per **Cassa Forte v1.0.0 Beta**, acquisisci screenshot reali (formato verticale consigliato `9:16`, es. `1080x1920` o `1080x2400` PNG/JPEG, utilizzando **solo dati fittizi**):

1. `01_unlock.png` — Schermata di sblocco (PIN / Sequenza / Biometria)
2. `02_vault_list.png` — Schermata principale Credenziali con barra superiore (**Generatore password**, **Backup**, **Impostazioni**) e barra inferiore a 3 pulsanti circolari (**Wallet** solo icona a sinistra, **Documenti** al centro, **`+`** a destra)
3. `03_credential_detail.png` — Dettaglio o editor credenziale con generatore password e icona personalizzata
4. `04_wallet_list_detail.png` — Sezione **Wallet** con carte fedeltà e schermata barcode / QR Code
5. `05_documents_gate_list.png` — Sezione **Documenti** (blocco accesso dedicato o elenco documenti con badge scadenza e promemoria)
6. `06_document_detail.png` — Scheda dettaglio documento con immagini **Fronte / Retro** separate o visualizzatore PDF
7. `07_backup_themes_updates.png` — Backup cifrato `.vault` (locale e server privato Nextcloud / WebDAV), personalizzazione/applicazione/deposito temi o controllo aggiornamenti GitHub
8. `08_tablet_adaptive_rail.png` *(opzionale Play Store tablet 7"/10")* — Vista tablet/orizzontale con `NavigationRail` laterale, griglia multi-colonna e schede a due pannelli

## Nota su `FLAG_SECURE` durante l'acquisizione

In `MainActivity.kt` e su tutti i dialoghi dell'app (`SecureFlagPolicy.SecureOn`), **Cassa Forte** attiva `WindowManager.LayoutParams.FLAG_SECURE` per bloccare screenshot e registrazioni schermo su dispositivi reali. Di conseguenza, la combinazione tasti di screenshot dello smartphone produrrà schermate nere.

Per acquisire gli screenshot promozionali su Android Studio:
- Avvia la build `debug` sull'**emulatore di Android Studio** (o con `scrcpy` / **Take Screenshot** della toolbar dell'emulatore / **Device Explorer**) usando esclusivamente voci e documenti fittizi. Non rimuovere `FLAG_SECURE` dalle build rilasciate pubblicamente.
