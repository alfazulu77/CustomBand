# CustomBand — v1.0 (1)

Apre il **cancello di casa** (o qualsiasi cosa in Home Assistant) con i **tasti musicali**
della **Xiaomi Smart Band 11 Active**. La band non accetta app esterne, ma i suoi tasti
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
- Fuori casa il comando passa da Home Assistant come sempre (WireGuard / HomeVpn, oppure l'indirizzo di riserva).
- Riparte da solo all'accensione del telefono.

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

> Consiglio: se il cancello è un relè `switch`, crea in Home Assistant uno **script** «Apri cancello»
> che lo accende e lo rispegne dopo 1 s, e assegna lo script al tasto.

## Prima configurazione
1. **Home Assistant → Indirizzo**: es. `http://192.168.1.50:8123`. «Riserva» (facoltativo): indirizzo esterno o Nabu Casa.
2. **Token**: in Home Assistant profilo → Sicurezza → *Token di accesso a lunga durata* → Crea. Incollalo nell'app.
3. **Prova collegamento**.
4. **Tasti → Imposta**: «Scegli da Home Assistant» mostra cancelli, serrature, pulsanti e script. Usa «Prova» per verificare.
5. **Permessi e batteria**: notifiche, batteria senza restrizioni e, su Xiaomi/HyperOS, **Avvio automatico**.
6. Accendi l'interruttore in alto, poi sulla band apri i comandi musicali.
7. (Facoltativo) In **Mi Fitness → Notifiche app** attiva CustomBand per la vibrazione con l'esito.

## Opzioni
- **Tieni sempre i tasti (audio muto continuo)**: un audio silenzioso tiene l'app come «lettore attivo».
  Più affidabile; spento, l'audio muto dura solo un istante all'avvio (consuma meno, ma un'altra app
  che ha suonato per ultima può riprendersi i tasti).
- **Notifica con l'esito**.
- **Attesa prima di riprendere i tasti** dopo la musica di un'altra app.

## Novità
- **v1.0 (1)**: prima versione.

## Compilazione su GitHub
Ogni caricamento su `main` avvia **Actions → Compila APK**; l'APK è nell'artefatto **CustomBand-apk**.

La firma fissa usa **4 Secrets** (Settings → Secrets and variables → Actions → New repository secret):

| Secret | Contenuto |
|---|---|
| `KEYSTORE_PASSWORD` | password del keystore, scelta da te (almeno 6 caratteri) |
| `KEY_ALIAS` | `customband` |
| `KEY_PASSWORD` | password della chiave, scelta da te (almeno 6 caratteri) |
| `KEYSTORE_BASE64` | il file `customband.jks` in base64 (lo crea GitHub, vedi sotto) |

### Creare la chiave dal telefono
1. Crea i primi 3 Secrets: `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`.
2. **Actions → Crea chiave di firma (una volta sola) → Run workflow**.
3. Apri l'esecuzione finita e scarica l'artefatto **chiave-CustomBand** (resta 3 giorni).
4. Apri `KEYSTORE_BASE64.txt`, copia tutto il testo e crea il Secret **`KEYSTORE_BASE64`**.
5. Conserva `customband.jks` e le password in un posto sicuro (es. il gestore password): senza,
   gli aggiornamenti futuri non si installano sopra. Poi elimina l'artefatto da GitHub.
6. **Actions → Compila APK → Run workflow**: la versione finirà con **k**.

Il workflow si rifiuta di creare una seconda chiave se `KEYSTORE_BASE64` esiste già.

Con i Secrets la versione finisce con **k** (es. `v1.0 (1) · 20.12.26k`) e gli aggiornamenti si installano sopra.
Senza Secrets l'APK si firma con la chiave di debug (senza k).

## Versione
In `app/build.gradle.kts` aumenta `appVersion` e `appCode` a ogni aggiornamento; la data si mette da sola.
