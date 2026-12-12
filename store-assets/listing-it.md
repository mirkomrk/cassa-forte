# Scheda Google Play Store — Cassa Forte (v1.0.0)

## Metadati principali

- **Titolo app (max 30 caratteri):** `Cassa Forte` *(11 caratteri)*
- **Lingua predefinita:** Italiano (`it-IT`)
- **Categoria:** Produttività *(o Strumenti)*
- **Prezzo / Modello:** Gratuita, nessuna pubblicità, nessun acquisto in-app
- **Classificazione contenuto / Sicurezza dati:** Nessun dato raccolto né condiviso con terze parti; funzionamento 100% offline.

---

## Descrizione breve (max 80 caratteri)

```text
Cassaforte offline per credenziali con AES-256-GCM, biometria e backup .vault
```
*(77 caratteri — conforme al limite Google Play di 80 caratteri)*

---

## Descrizione completa

```text
Cassa Forte è un archivio offline minimalista per proteggere password, account e note sensibili direttamente sul tuo dispositivo Android, senza cloud e senza connessione Internet.

SICUREZZA LOCALE PRIMA DI TUTTO
• Cifratura autenticata AES-256-GCM per le credenziali salvate sul dispositivo.
• Protezione dell'accesso con PIN, sequenza di sblocco o biometria di sistema.
• Chiave di recupero locale per riottenere l'accesso in caso di dimenticanza del PIN o della sequenza.
• Protezione della schermata contro acquisizioni accidentali e app recenti (FLAG_SECURE).
• Pulizia automatica degli appunti dopo 30 secondi alla copia di password o chiavi sensibili (disattivabile dalle impostazioni) e pulizia immediata al blocco.

BACKUP CIFRATI .VAULT E IMPORT/EXPORT CSV
• Esporta l'intero archivio (credenziali, categorie, note, icone e metadati) in un file proprietario .vault protetto da password dedicata (PBKDF2 + AES-256-GCM), indipendente dal vecchio dispositivo.
• Ripristina in sicurezza con anteprima del contenuto, rilevamento dei duplicati e scelta tra aggiunta o sostituzione senza alterare i dati esistenti in caso di errore.
• Importa ed esporta in formato CSV tramite il selettore di sistema Android (Storage Access Framework), con avviso esplicito prima di esportare dati non cifrati.

ORDINE E PERSONALIZZAZIONE ESSENZIALE
• Organizzazione per categorie, ricerca rapida e badge informativi essenziali.
• Icone predefinite, icone delle app installate o selezione diretta dai pacchetti icone compatibili presenti sul telefono, salvate localmente per resistere a riavvii o disinstallazioni del pacchetto.
• Interfaccia pulita, tema chiaro/scuro personalizzabile e nessuna distrazione.

Cassa Forte non richiede permessi di rete, non mostra pubblicità e non invia mai le tue credenziali all'esterno.
```

---

## Note di rilascio — Versione 1.0.0

```text
Prima release ufficiale 1.0.0 di Cassa Forte:
• Archivio offline cifrato con sblocco tramite PIN, sequenza, chiave di recupero e biometria.
• Esportazione e ripristino sicuro tramite backup cifrati .vault indipendenti dal dispositivo.
• Importazione ed esportazione CSV tramite selettore di sistema Android.
• Selezione icone da preset, app installate e pacchetti icone compatibili con salvataggio locale.
• Tema personalizzabile, protezione schermata FLAG_SECURE e pulizia automatica degli appunti.
```

---

## Checklist risorse grafiche Play Console

- `store-assets/icon-play-fullbleed-512x512.png` (`512x512` PNG pieno `#000000` consigliato per Google Play Console, che applica automaticamente la maschera circolare/squircle)
- `store-assets/icon-512x512.png` (`512x512` PNG circolare su fondo trasparente per vetrine esterne/GitHub)
- `store-assets/feature-graphic-1024x500.png` (`1024x500` PNG)
- `store-assets/screenshots/`: aggiungere almeno 4 screenshot reali acquisiti su dispositivo/emulatore prima dell'invio a Google Play (vedi `store-assets/screenshots/README.md`).
