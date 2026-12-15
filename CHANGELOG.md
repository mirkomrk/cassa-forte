# Registro delle modifiche — Cassa Forte

## [1.0.0-beta]

### Sicurezza e Architettura Core
- Cifratura locale autenticata **AES-256-GCM** con derivazione **PBKDF2-HMAC-SHA256** (`210.000` iterazioni) e Android Keystore.
- Sblocco multi-fattore con PIN, sequenza 3x3, biometria di sistema (`USE_BIOMETRIC`) e chiave di recupero a 24 caratteri con gestione caratteri ambigui (`0`/`O`, `1`/`I`).
- Protezione anti-acquisizione **`FLAG_SECURE`** attiva sull'intera app e su tutti i dialoghi (`SecureFlagPolicy.SecureOn`), oltre alla pulizia automatica degli appunti dopo 30 secondi.
- Esclusione totale da backup automatici cloud/dispositivo (`android:allowBackup="false"`, `backup_rules.xml`, `data_extraction_rules.xml`).

### Credenziali e Personalizzazione
- Archivio credenziali con ricerca, filtri per categoria e icone da preset, app installate e icon pack compatibili salvate localmente.
- **Generatore password sicuro (`SecureRandom`)** configurabile (`8–64` caratteri, maiuscole, minuscole, numeri, simboli, esclusione caratteri ambigui `0/O/1/l/I`, barra di robustezza/entropia e copia protetta), accessibile dalla barra superiore della dashboard, dalle Impostazioni e dalla schermata Aggiungi/Modifica credenziale per generare e salvare rapidamente password uniche per siti e app.
- Sistema **Temi personalizzati salvabili (`Salva tema` / `Applica tema`)** su 10 slot colore separati per modalità Chiaro, Scuro e Sistema, con applicazione immediata del tema generato o di qualsiasi tema salvato tramite pulsante dedicato **Applica tema**, modifica, duplicazione, eliminazione con conferma, **deposito/esportazione** e **importazione** di file tema `.cassafortetheme.json` tramite Storage Access Framework con validazione rigida e gestione automatica dei nomi duplicati.
- Controllo manuale aggiornamenti in-app (**Impostazioni → Aggiornamenti**) tramite GitHub Releases API con riconoscimento release stabili/beta, changelog e download diretto dell'asset `.apk`.

### Wallet — Carte Fedeltà e Carte Spesa
- Sezione **Wallet** nella barra di navigazione inferiore (a sinistra) per carte fedeltà, tessere supermercati e carte spesa.
- Categorie (`Supermercato`, `Carburante`, `Negozi`, `Farmacia`, `Abbigliamento`, `Altro`), preferiti, ricerca per nome/numero e ordinamento alfabetico o per preferiti.
- Acquisizione codici locale sul dispositivo tramite **CameraX + ML Kit + ZXing**, importazione immagine da Photo Picker o inserimento manuale, con supporto a **QR Code, EAN-8, EAN-13, UPC-A, UPC-E, Code 128, Code 39 e PDF417**.
- Preservazione esatta di codice e formato originali e scheda di visualizzazione ingrandita per la lettura alle casse.

### Documenti — Archivio Privato Sensibile
- Nuovo **pulsante circolare centrale** nella barra inferiore dedicato alla sezione privata **Documenti**.
- **Ri-autenticazione obbligatoria** all'apertura di Documenti (PIN, Sequenza o Biometria) e blocco automatico immediato con pulizia della cache in RAM quando si esce dalla sezione o si blocca la cassaforte.
- Supporto per `Codice fiscale`, `Tessera sanitaria`, `Carta d'identità`, `Patente di guida`, `Passaporto` e `Altro documento` personalizzato, con intestatario, numero documento, data emissione, data scadenza, ente di rilascio, **fronte**, **retro**, **PDF** e note.
- Acquisizione fotografica fronte/retro **CameraX** diretta in memoria RAM (nessuna copia in galleria), importazione immagini tramite **Photo Picker** e importazione **PDF** tramite **Storage Access Framework**.
- Scheda dettaglio con separazione Fronte/Retro, zoom immagini a schermo intero (**pinch-to-zoom `1x–5x`**), visualizzatore **PDF multipagina** (`PdfRenderer`), sostituzione/rimozione individuale allegati, ricerca/filtri, evidenziazione scadenze prossime in-app e **promemoria locale opzionale 1 mese prima della scadenza** (`POST_NOTIFICATIONS` su Android 13+, notifica generica priva di dati sensibili e compatibile con i backup cifrati `.vault` v4).
- Cifratura locale AES-256-GCM dei record in Room (`vault_documents`, `MIGRATION_4_5`) e degli allegati binari `.enc` nella cartella privata `filesDir/vault_documents_enc`.

### Backup `.vault` (v4) e Server Privati (Nextcloud / WebDAV)
- Formato cifrato `.vault` aggiornato alla versione 4 per includere in modo integrale e cifrato credenziali, carte Wallet (con loghi) e documenti (con immagini fronte/retro e PDF), mantenendo compatibilità con i backup v1, v2 e v3.
- Aggiunta sezione **Server privato (Nextcloud / WebDAV)** in *Backup e Ripristino* per collegare server **Nextcloud / ownCloud** e host **WebDAV / NAS locali** (es. CasaOS, Synology, TrueNAS).
- Credenziali dei server cifrate localmente con **AES-256-GCM** in Room (`private_backup_servers`, `MIGRATION_5_6`), test connessione WebDAV (`PROPFIND`), creazione automatica cartella remota (`MKCOL`), invio di un nuovo backup `.vault` cifrato oppure di un file `.vault` già salvato sul dispositivo, e ripristino diretto dai file `.vault` presenti sul server.
- Validazione rigorosa degli URL (HTTPS obbligatorio su domini pubblici, HTTP limitato alla rete locale/LAN), blocco dei redirect automatici con credenziali e parser XML protetto.
- Dashboard principale snellita rimuovendo la card backup duplicata sotto la ricerca (l'accesso rapido resta accanto alle Impostazioni nella barra superiore) e reso omogeneo il pulsante circolare solo-icona del Wallet rispetto al pulsante `+`.

### Design Adattivo Multi-Formato (Smartphone, Landscape, Pieghevoli e Tablet)
- Introdotto sistema adattivo basato su vincoli reali del contenitore (`VaultAdaptiveContainer` / `VaultAdaptiveSpec`) per classi `ULTRA_COMPACT` (`< 360dp`), `COMPACT` (`360–599dp`), `MEDIUM` (`600–839dp`) ed `EXPANDED` (`>= 840dp`), oltre alla gestione altezza compatta in *landscape* (`< 520dp`).
- **Navigazione adattiva:** barra inferiore circolare sui display compatti (`< 600dp`) e **`VaultNavigationRail`** laterale su pieghevoli e tablet (`>= 600dp`) con accesso immediato a **Credenziali**, **Documenti**, **Wallet** e **Nuova credenziale**.
- **Griglie e layout a due pannelli (*split-pane*):** griglie `LazyVerticalGrid` a `2–3` colonne per Credenziali, Wallet e Documenti sui tablet; sblocco e setup affiancati su tablet e *landscape*; viste a due colonne per Impostazioni, Backup/Server privati, Aggiornamenti e schede aggiunta/dettaglio di Credenziali, Wallet e Documenti.
- **Ergonomia su schermi piccoli e dialoghi:** padding/spaziature scalate, tastierino PIN e griglia sequenza sempre cliccabili (`>= 48dp`), dialoghi modali con larghezza massima (`540dp`), altezza vincolata con scroll verticale, `imePadding()` per tastiera e gestione `displayCutout` su schermi edge-to-edge e visualizzatori a schermo intero.


