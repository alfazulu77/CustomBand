# ApriCancello — v1.0 (1)

Apre il **cancello di casa** (o qualsiasi cosa in Home Assistant) con i **tasti musicali**
della **Xiaomi Smart Band 11 Active**. La band non accetta app esterne, ma i suoi tasti
⏮ ⏯ ⏭ comandano il «lettore musicale» del telefono: ApriCancello si presenta come lettore
e trasforma ogni tasto in un comando per Home Assistant.

## Come funziona
- Sulla band apri i **comandi musicali**: il titolo del «brano» mostra `ApriCancello pronto`,
  sotto c'è cosa fa ogni tasto (es. `<< Garage   >> Cancello`).
- **Doppia pressione** (attiva di base): il primo tocco scrive sulla band `Premi ancora: Cancello`,
  il secondo entro 5 s esegue. Così non apri il cancello per sbaglio.
- L'esito compare sulla band (`OK: Cancello` / `ERRORE: Cancello`) e, se in **Mi Fitness** hai attivato
  le notifiche di ApriCancello, la band **vibra** con l'avviso.
- **Musica vera**: se un'altra app suona (Spotify, YouTube…), i tasti tornano a lei. Quando smette,
  ApriCancello se li riprende dopo 60 s (regolabile), oppure subito con «Riprendi i tasti»
  (app, notifica o riquadro delle impostazioni rapide).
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
7. (Facoltativo) In **Mi Fitness → Notifiche app** attiva ApriCancello per la vibrazione con l'esito.

## Opzioni
- **Tieni sempre i tasti (audio muto continuo)**: un audio silenzioso tiene l'app come «lettore attivo».
  Più affidabile; spento, l'audio muto dura solo un istante all'avvio (consuma meno, ma un'altra app
  che ha suonato per ultima può riprendersi i tasti).
- **Notifica con l'esito**.
- **Attesa prima di riprendere i tasti** dopo la musica di un'altra app.

## Novità
- **v1.0 (1)**: prima versione.

## Compilazione su GitHub
Ogni caricamento su `main` avvia **Actions → Compila APK**; l'APK è nell'artefatto **ApriCancello-apk**.

La firma fissa usa **3 Secrets** (Settings → Secrets and variables → Actions):

| Secret | Contenuto |
|---|---|
| `KEYSTORE_BASE64` | il file `.jks` in base64 |
| `KEYSTORE_PASSWORD` | password del keystore (vale anche per la chiave) |
| `KEY_ALIAS` | alias della chiave |

Puoi riusare gli stessi 3 valori di HomeVpn (una chiave può firmare più app) oppure crearne una nuova:

```
keytool -genkeypair -v -keystore apricancello.jks -alias apricancello -keyalg RSA -keysize 4096 -validity 36500
base64 -w0 apricancello.jks   # → KEYSTORE_BASE64
```

Con i Secrets la versione finisce con **k** (es. `v1.0 (1) · 20.12.26k`) e gli aggiornamenti si installano sopra.
Senza Secrets l'APK si firma con la chiave di debug (senza k).

## Versione
In `app/build.gradle.kts` aumenta `appVersion` e `appCode` a ogni aggiornamento; la data si mette da sola.
