# CustomBand — v1.2 (3)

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
- **Modalità discreta** (attiva di base): niente Dynamic Island; l'audio muto dura solo un istante all'avvio.
- **Tieni sempre i tasti (audio muto continuo)**, solo con la modalità discreta spenta: un audio silenzioso tiene l'app come «lettore attivo».
  Più affidabile; spento, l'audio muto dura solo un istante all'avvio (consuma meno, ma un'altra app
  che ha suonato per ultima può riprendersi i tasti).
- **Notifica con l'esito**.
- **Attesa prima di riprendere i tasti** dopo la musica di un'altra app.

## Novità
- **v1.2 (3)**: nuova icona (band con tasto ⏭) al posto del cancello, anche in notifica e nel riquadro rapido.
- **v1.1 (2)**: **modalità discreta** (attiva di base): il lettore resta «in pausa», così la Dynamic Island
  non si accende più; i tasti della band arrivano lo stesso. Se la band non li riceve, spegnila nelle Opzioni.
- **v1.0 (1)**: prima versione.

## Compilazione su GitHub
Ogni caricamento su `main` avvia **Actions → Compila APK**; l'APK è nell'artefatto **CustomBand-apk**.

La firma fissa usa **4 Secrets** (Settings → Secrets and variables → Actions → New repository secret):

| Secret | Contenuto |
|---|---|
| `KEYSTORE_PASSWORD` | password del keystore |
| `KEY_ALIAS` | `customband` |
| `KEY_PASSWORD` | password della chiave |
| `KEYSTORE_BASE64` | il file `customband.jks` in base64 (una riga lunga) |

I valori sono nei file `Secrets-CustomBand.txt` e `KEYSTORE_BASE64.txt` consegnati insieme al progetto
(non sono nel repo). Conserva `customband.jks` e le password: senza, gli aggiornamenti non si installano sopra.

Con i Secrets la versione finisce con **k** (es. `v1.0 (1) · 20.12.26k`) e gli aggiornamenti si installano sopra.
Senza Secrets l'APK si firma con la chiave di debug (senza k).

## Versione
In `app/build.gradle.kts` aumenta `appVersion` e `appCode` a ogni aggiornamento; la data si mette da sola.
