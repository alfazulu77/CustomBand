# CustomBand — v1.4 (5)

> **EN** — Android app that turns the music buttons of a Xiaomi Smart Band (tested target: Smart Band 11 Active)
> into Home Assistant actions, e.g. opening a gate. It registers itself as a media player, so the band's
> ⏮ ⏯ ⏭ buttons reach the app. No root, no band firmware changes. UI in Italian. License: MIT.

Apre il **cancello di casa** (o qualsiasi cosa in Home Assistant) con i **tasti musicali**
della **Xiaomi Smart Band 11 Active** (e, in teoria, di qualsiasi band o smartwatch che comandi la musica del telefono). La band non accetta app esterne, ma i suoi tasti
⏮ ⏯ ⏭ comandano il «lettore musicale» del telefono: CustomBand si presenta come lettore
e trasforma ogni tasto in un comando per Home Assistant.

## Come funziona
- Sulla band apri i **comandi musicali**: il titolo del «brano» mostra `CustomBand pronto`,
  sotto c'è cosa fa ogni tasto (es. `<< Garage   >> Cancello`).
- **Doppia pressione** (attiva di base): il primo tocco scrive sulla band `Premi ancora: Cancello`,
  il secondo entro 5 s esegue. Così non apri il cancello per sbaglio.
- L'esito compare sulla band (`OK: Cancello` / `ERRORE: Cancello`) e, se in **Mi Fitness** hai attivato
  le notifiche di CustomBand, la band **vibra** con l'avviso.
- **Musica vera**: se un'altra app suona (Spotify, YouTube…), i tasti tornano a lei. Quando smette,
  CustomBand se li riprende dopo 60 s (regolabile), oppure subito con «Riprendi i tasti»
  (app, notifica o riquadro «CustomBand» nelle impostazioni rapide).
- Fuori casa il comando arriva a Home Assistant tramite la tua VPN (es. WireGuard) oppure l'indirizzo di riserva (es. Nabu Casa).
- Riparte da solo all'accensione del telefono.

### Comandi senza lettore musicale (sperimentale)
Ogni comando appare **fra gli avvisi della band**. Lo **cancelli dalla band** e parte; poi torna da solo con l'esito.
- Accendendoli si spengono i tasti musicali: CustomBand non risulta più un lettore musicale (era quello a far comparire la Dynamic Island).
- Quanti comandi vuoi, ognuno con nome, entità e azione (es. apri, chiudi, accendi, spegni).
- **Conferma** (attiva di base): arriva «Confermi …?», da cancellare entro 20 s.
- Cancellare più avvisi insieme, o toglierli dal telefono, **non esegue niente**.
- Servono l'**accesso alle notifiche** per CustomBand e, in Mi Fitness, le notifiche di CustomBand attive.
- Attenzione: un'altra app con accesso alle notifiche che cancella l'avviso è indistinguibile dalla band. Per cancelli e serrature lascia la conferma.

### Entità supportate
| Tipo | Azione |
|---|---|
| `cover.*` (cancello motorizzato) | `open_cover` |
| `button.*`, `input_button.*` (es. relè Shelly) | `press` |
| `script.*` | `turn_on` |
| `switch.*` | `turn_on` (relè impulsivo) |
| `lock.*` | `unlock` |
| `automation.*` | `trigger` |
| `scene.*` | `turn_on` |
| `light.*`, `input_boolean.*`, `fan.*` | `toggle` |

Per le voci con `toggle` la band mostra anche il risultato: `OK: Presenza ON` oppure `OK: Presenza OFF`.

### Simula presenza (Home3D Dashboard)
Con [Home3D Dashboard](https://github.com/alfazulu77/Home3D-Dashboard) puoi accendere e spegnere la simulazione di presenza da un tasto:
1. Nella plancia prepara e salva **Simula presenza**.
2. In CustomBand: **Tasti → Imposta → Scegli da Home Assistant**. «Home3D simula presenza» è la prima voce.
3. Come nome breve scrivi per esempio `Presenza` e salva.

> Consiglio: se il cancello è un relè `switch`, crea in Home Assistant uno **script** «Apri cancello»
> che lo accende e lo rispegne dopo 1 s, e assegna lo script al tasto.

## Requisiti
- Android 8.0 o successivo.
- Home Assistant raggiungibile dal telefono e un **token di accesso a lunga durata**.
- La band collegata al telefono con la sua app (Mi Fitness) e i **comandi musicali** attivi.

## Installazione
Scarica l'APK da **Actions → Compila APK → ultima esecuzione → artefatto CustomBand-apk**,
oppure compilalo tu (vedi sotto).

## Privacy
L'indirizzo di Home Assistant e il token restano **solo sul telefono** (memoria privata dell'app, esclusa dal backup).
L'app parla solo con il tuo Home Assistant: nessun server esterno, nessuna statistica.

## Prima configurazione
1. **Home Assistant → Indirizzo**: es. `http://192.168.1.50:8123`. «Riserva» (facoltativo): indirizzo esterno o Nabu Casa.
2. **Token**: in Home Assistant profilo → Sicurezza → *Token di accesso a lunga durata* → Crea. Incollalo nell'app.
3. **Prova collegamento**.
4. **Tasti → Imposta**: «Scegli da Home Assistant» mostra cancelli, serrature, pulsanti e script. Usa «Prova» per verificare.
5. **Permessi e batteria**: notifiche, batteria senza restrizioni e, su Xiaomi/HyperOS, **Avvio automatico**.
6. Accendi l'interruttore in alto, poi sulla band apri i comandi musicali.
7. (Facoltativo) In **Mi Fitness → Notifiche app** attiva CustomBand per la vibrazione con l'esito.

## Opzioni
- **Modalità discreta** (attiva di base): niente Dynamic Island; l'audio muto dura solo un istante all'avvio.
- **Tieni sempre i tasti (audio muto continuo)**, solo con la modalità discreta spenta: un audio silenzioso tiene l'app come «lettore attivo».
  Più affidabile; spento, l'audio muto dura solo un istante all'avvio (consuma meno, ma un'altra app
  che ha suonato per ultima può riprendersi i tasti).
- **Notifica con l'esito**.
- **Attesa prima di riprendere i tasti** dopo la musica di un'altra app.

## Novità
- **v1.4 (5)**: comandi **senza lettore musicale**, come avvisi sulla band, con azione a scelta e conferma.
- **v1.3 (4)**: dopo aver acceso o spento qualcosa la band dice com'è adesso (`ON` / `OFF`);
  «Home3D simula presenza» in cima all'elenco, per comandare la simulazione di presenza di Home3D Dashboard.
- **v1.2 (3)**: nuova icona (band con tasto ⏭) al posto del cancello, anche in notifica e nel riquadro rapido.
- **v1.1 (2)**: **modalità discreta** (attiva di base): il lettore resta «in pausa», così la Dynamic Island
  non si accende più; i tasti della band arrivano lo stesso. Se la band non li riceve, spegnila nelle Opzioni.
- **v1.0 (1)**: prima versione.

## Compilare
**Su GitHub**: fai un fork; ogni caricamento su `main` avvia **Actions → Compila APK** e l'APK finisce nell'artefatto **CustomBand-apk**.

**In locale**: `./gradlew assembleRelease` (JDK 17 e Android SDK).

### Firma fissa (facoltativa)
Senza chiave l'APK si firma con la chiave di debug e funziona lo stesso. Per poter installare gli aggiornamenti
sopra la versione precedente serve sempre la stessa chiave, fornita con **4 Secrets**
(Settings → Secrets and variables → Actions):

| Secret | Contenuto |
|---|---|
| `KEYSTORE_BASE64` | il file `.jks` in base64 (una riga) |
| `KEYSTORE_PASSWORD` | password del keystore |
| `KEY_ALIAS` | alias della chiave |
| `KEY_PASSWORD` | password della chiave |

Per creare una chiave:

```
keytool -genkeypair -v -storetype JKS -keystore customband.jks -alias customband -keyalg RSA -keysize 4096 -validity 36500
base64 -w0 customband.jks   # → KEYSTORE_BASE64
```

In locale puoi usare invece un file `keystore.properties` (escluso da git) con `storeFile`, `storePassword`, `keyAlias`, `keyPassword`.
**Non caricare mai la chiave o le password nel repository.**

Con la chiave fissa la versione finisce con **k** (es. `v1.2 (3) · 20.12.26k`).

## Versione
In `app/build.gradle.kts` aumenta `appVersion` e `appCode` a ogni aggiornamento; la data si mette da sola.

## Licenza
[MIT](LICENSE) — © 2026 alfazulu77. Xiaomi, Mi Fitness e Home Assistant sono marchi dei rispettivi proprietari;
questo progetto non è affiliato a loro.
