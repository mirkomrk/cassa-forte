# Scheda Google Play Store — Cassa Forte (v1.0.0 Beta)

## Metadati principali

- **Titolo app (max 30 caratteri):** `Cassa Forte` *(11 caratteri)*
- **Lingua predefinita:** Italiano (`it-IT`)
- **Categoria:** Produttività *(o Strumenti)*
- **Prezzo / Modello:** Gratuita, nessuna pubblicità, nessun acquisto in-app
- **Classificazione contenuto / Sicurezza dati:** Nessun dato raccolto né condiviso con terze parti; funzionamento offline per credenziali, Wallet e Documenti.

---

## Descrizione breve (max 80 caratteri)

```text
Cassaforte offline per password, carte Wallet e documenti con AES-256-GCM
```
*(73 caratteri — conforme al limite Google Play di 80 caratteri)*

---

## Descrizione completa

```text
Cassa Forte è la tua cassaforte digitale offline per custodire in sicurezza password, carte fedeltà Wallet e documenti personali direttamente sul dispositivo Android, protetti da cifratura locale AES-256-GCM.

SICUREZZA LOCALE PRIMA DI TUTTO
• Cifratura autenticata AES-256-GCM su database e allegati locali (PBKDF2-HMAC-SHA256 + Android Keystore).
• Protezione dell'accesso con PIN, sequenza 3x3 o biometria di sistema e chiave di recupero locale a 24 caratteri.
• Protezione attiva contro screenshot, registrazioni schermo e anteprima nelle app recenti (FLAG_SECURE).
• Pulizia automatica degli appunti dopo 30 secondi alla copia di dati sensibili e pulizia immediata al blocco.

PASSWORD E CREDENZIALI IN ORDINE
• Organizzazione per categorie, ricerca rapida, generatore password crittograficamente sicuro (8–64 caratteri, simboli, esclusione caratteri ambigui e indicatore robustezza) per creare password uniche per siti e app, e icone da preset, app installate o icon pack compatibili salvate localmente.
• Temi personalizzati su 10 slot colore (Chiaro / Scuro / Sistema) salvabili con nome, duplicabili, modificabili, esportabili e importabili tramite file JSON locale.

WALLET — CARTE FEDELTÀ E CARTE SPESA
• Raccogli tessere dei supermercati, carte carburante, negozi, farmacie e carte fedeltà.
• Acquisisci QR Code e codici a barre (EAN-8, EAN-13, UPC-A, UPC-E, Code 128, Code 39, PDF417) tramite fotocamera, immagine da galleria o inserimento manuale, con riconoscimento interamente locale sul dispositivo.
• Visualizza il codice ingrandito alle casse con filtri per categoria, preferiti e ricerca istantanea.

DOCUMENTI — ARCHIVIO PRIVATO AD ALTA SICUREZZA
• Conserva in locale copie cifrate di Codice fiscale, Tessera sanitaria, Carta d'identità, Patente di guida, Passaporto e altri documenti personalizzati.
• Richiede nuovamente PIN, sequenza o biometria all'ingresso della sezione e si riblocca automaticamente all'uscita.
• Acquisisci fronte e retro con la fotocamera direttamente in memoria (senza salvare copie in galleria), importa immagini o PDF e visualizzali a schermo intero con zoom (pinch-to-zoom) e lettore PDF multipagina.
• Evidenziazione in-app delle scadenze prossime e promemoria locale opzionale 1 mese prima della scadenza con notifica generica che non espone alcun dato sensibile.

BACKUP CIFRATI .VAULT E IMPORT/EXPORT CSV
• Esporta e ripristina l'intero archivio (credenziali, carte Wallet e documenti con fronte/retro e PDF) in un file .vault protetto da password dedicata (PBKDF2 + AES-256-GCM), con anteprima e gestione duplicati.
• Importazione ed esportazione CSV delle credenziali tramite il selettore di sistema Android con avviso esplicito.

Nessuna pubblicità, nessun tracciamento, nessun cloud proprietario per i tuoi dati personali.
```

---

## Note di rilascio — Versione 1.0.0 Beta

```text
Novità di Cassa Forte v1.0.0 Beta:
• Nuova sezione privata Documenti (pulsante centrale): archivio cifrato AES-256-GCM per documenti personali con ri-autenticazione dedicata, acquisizione fronte/retro in RAM, importazione PDF, zoom immagini, avvisi scadenza in-app e promemoria locale opzionale 1 mese prima del rinnovo (senza dati sensibili in notifica).
• Nuova sezione Wallet: gestione carte fedeltà e tessere con scanner locale QR Code e codici a barre (ML Kit / ZXing).
• Backup cifrati .vault v4 completi di credenziali, carte Wallet e documenti con allegati, anche su server privato Nextcloud / WebDAV.
• Nuovo generatore password configurabile per siti e app, temi personalizzati salvabili con "Applica tema" e deposito/importazione, ricerca aggiornamenti GitHub in-app e protezione anti-screenshot FLAG_SECURE rafforzata.
• Interfaccia Material 3 adattiva per ogni formato di display: smartphone compatti, orientamento orizzontale, pieghevoli e tablet (Navigation Rail laterale, griglie multi-colonna e schede a due pannelli).
```

---

## Checklist risorse grafiche Play Console

- `store-assets/icon-play-fullbleed-512x512.png` (`512x512` PNG pieno `#000000` consigliato per Google Play Console, che applica automaticamente la maschera circolare/squircle)
- `store-assets/icon-512x512.png` (`512x512` PNG circolare su fondo trasparente per vetrine esterne/GitHub)
- `store-assets/feature-graphic-1024x500.png` (`1024x500` PNG)
- `store-assets/screenshots/`: aggiungere screenshot reali acquisiti su dispositivo/emulatore prima della pubblicazione finale (vedi `store-assets/screenshots/README.md`).
