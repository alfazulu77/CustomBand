package it.customband

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.provider.Settings
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.WindowInsets
import android.widget.CheckBox
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView

class MainActivity : Activity() {

    private lateinit var ui: Ui
    private lateinit var prefs: Prefs
    private val h = Handler(Looper.getMainLooper())

    private lateinit var swAttivo: Switch
    private lateinit var txtStato: TextView
    private lateinit var txtDettaglio: TextView
    private lateinit var pallino: View
    private lateinit var btnRiprendi: TextView
    private lateinit var txtHa: TextView
    private lateinit var boxTasti: LinearLayout
    private lateinit var swAvvisi: Switch
    private lateinit var txtAvvisi: TextView
    private lateinit var boxAvvisi: LinearLayout
    private lateinit var swDiscreta: Switch
    private lateinit var swContinuo: Switch
    private lateinit var swEsito: Switch
    private lateinit var txtAttesa: TextView
    private lateinit var boxPermessi: LinearLayout
    private lateinit var txtRegistro: TextView

    private val tic = object : Runnable {
        override fun run() { aggiornaStato(); h.postDelayed(this, 1500) }
    }

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        ui = Ui(this)
        prefs = Prefs(this)
        costruisci()
    }

    override fun onResume() {
        super.onResume()
        Servizio.ascoltatore = { runOnUiThread { aggiornaStato() } }
        if (prefs.attivo && !Servizio.inEsecuzione) Servizio.avvia(this)
        aggiornaTutto()
        h.post(tic)
    }

    override fun onPause() {
        super.onPause()
        Servizio.ascoltatore = null
        h.removeCallbacks(tic)
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        aggiornaTutto()
    }

    // ------------------------------------------------------------------ costruzione schermata

    private fun spazio(w: Int = 8) = View(this).also { it.layoutParams = LinearLayout.LayoutParams(ui.dp(w), 1) }

    private fun costruisci() {
        val scroll = ScrollView(this).apply { setBackgroundColor(ui.sfondo); isFillViewport = true }
        val p = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(ui.dp(16), ui.dp(12), ui.dp(16), ui.dp(28))
        }
        scroll.addView(p)
        scroll.setOnApplyWindowInsetsListener { v, ins ->
            val (top, bottom) = margini(ins)
            v.setPadding(0, top, 0, bottom); ins
        }
        setContentView(scroll)

        // intestazione con versione
        p.addView(ui.riga(
            ui.peso(ui.testo("CustomBand", 30f, grassetto = true)),
            ui.testo(versione(), 13f, ui.tenue)
        ), ui.lp(top = 8))

        // ---- stato
        val st = ui.scheda(null)
        pallino = View(this).apply { background = ui.tondo(ui.tenue, 8f) }
        txtStato = ui.testo("", 19f, grassetto = true)
        swAttivo = Switch(this)
        st.addView(ui.riga(pallino.also { it.layoutParams = LinearLayout.LayoutParams(ui.dp(14), ui.dp(14)).apply { rightMargin = ui.dp(12) } },
            ui.peso(txtStato), swAttivo))
        txtDettaglio = ui.testo("", 14f, ui.tenue)
        st.addView(txtDettaglio, ui.lp(top = 8))
        btnRiprendi = ui.bottone("Riprendi i tasti ora", pieno = true) { Servizio.avvia(this, Servizio.RIPRENDI); toast("Tasti ripresi") }
        st.addView(ui.riga(btnRiprendi), ui.lp(top = 12))
        swAttivo.setOnCheckedChangeListener { _, on -> cambiaAttivo(on) }
        p.addView(st, ui.lp(top = 14))

        // ---- Home Assistant
        val ha = ui.scheda("Home Assistant")
        txtHa = ui.testo("", 14.5f)
        ha.addView(txtHa, ui.lp(top = 8))
        ha.addView(ui.riga(
            ui.peso(ui.bottone("Indirizzo") { chiediUrl(false) }), spazio(),
            ui.peso(ui.bottone("Riserva") { chiediUrl(true) }), spazio(),
            ui.peso(ui.bottone("Token") { chiediToken() })
        ), ui.lp(top = 10))
        ha.addView(ui.bottone("Prova collegamento", pieno = true) { provaHa() }, ui.lp(top = 8))
        p.addView(ha, ui.lp(top = 14))

        // ---- comandi come avvisi (senza lettore musicale)
        val av = ui.scheda("Comandi sulla band (senza musica)")
        swAvvisi = Switch(this)
        av.addView(ui.riga(ui.peso(ui.testo("Mostra i comandi fra gli avvisi della band", 15f)), swAvvisi), ui.lp(top = 8))
        av.addView(ui.testo("Ogni comando arriva sulla band come avviso: cancellalo dalla band per eseguirlo. " +
            "Poi torna da solo con l'esito. «Cancella tutto» non esegue niente. " +
            "Accendendo questa voce si spengono i tasti musicali, così CustomBand non è più un lettore musicale.", 13f, ui.tenue), ui.lp(top = 6))
        txtAvvisi = ui.testo("", 13.5f, ui.giallo)
        av.addView(txtAvvisi, ui.lp(top = 8))
        boxAvvisi = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        av.addView(boxAvvisi, ui.lp(top = 4))
        av.addView(ui.bottone("+ Nuovo comando", pieno = true) { modificaComando(null) }, ui.lp(top = 12))
        p.addView(av, ui.lp(top = 14))

        // ---- tasti
        val ta = ui.scheda("Tasti musicali della band")
        ta.addView(ui.testo("Sulla band apri i comandi musicali: ogni tasto esegue il comando scelto. " +
            "Con «doppia pressione» il primo tocco chiede conferma sulla band, il secondo (entro 5 s) esegue.", 13f, ui.tenue), ui.lp(top = 6))
        boxTasti = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        ta.addView(boxTasti, ui.lp(top = 4))
        p.addView(ta, ui.lp(top = 14))

        // ---- opzioni
        val op = ui.scheda("Opzioni")
        swDiscreta = Switch(this)
        op.addView(ui.riga(ui.peso(ui.testo("Modalità discreta: il lettore resta «in pausa», niente Dynamic Island. " +
            "Se la band non riceve i tasti, spegnila.", 14f)), swDiscreta), ui.lp(top = 8))
        swDiscreta.setOnCheckedChangeListener { _, on -> prefs.discreta = on; aggiornaTutto(); riavviaSeAttivo() }
        swContinuo = Switch(this)
        op.addView(ui.riga(ui.peso(ui.testo("Tieni sempre i tasti (audio muto continuo). Solo con la modalità discreta spenta; " +
            "più affidabile, consuma un po' di più.", 14f)), swContinuo), ui.lp(top = 10))
        swContinuo.setOnCheckedChangeListener { _, on -> prefs.continuo = on; riavviaSeAttivo() }
        swEsito = Switch(this)
        op.addView(ui.riga(ui.peso(ui.testo("Notifica con l'esito (la band vibra se in Mi Fitness hai attivato le notifiche di CustomBand)", 14f)), swEsito), ui.lp(top = 10))
        swEsito.setOnCheckedChangeListener { _, on -> prefs.notificaEsito = on }
        txtAttesa = ui.testo("", 14f)
        op.addView(ui.riga(ui.peso(txtAttesa), ui.bottone("Cambia") { chiediAttesa() }), ui.lp(top = 10))
        p.addView(op, ui.lp(top = 14))

        // ---- permessi
        val pe = ui.scheda("Permessi e batteria")
        boxPermessi = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        pe.addView(boxPermessi, ui.lp(top = 4))
        p.addView(pe, ui.lp(top = 14))

        // ---- registro
        val rg = ui.scheda("Registro")
        txtRegistro = ui.testo("", 12.5f, ui.tenue).apply { typeface = android.graphics.Typeface.MONOSPACE }
        rg.addView(txtRegistro, ui.lp(top = 8))
        rg.addView(ui.riga(ui.bottone("Svuota") { prefs.svuotaRegistro(); aggiornaRegistro() }), ui.lp(top = 10))
        p.addView(rg, ui.lp(top = 14))

        p.addView(ui.testo("CustomBand ${versione()}", 12f, ui.tenue).apply { gravity = Gravity.CENTER }, ui.lp(top = 20))
    }

    private fun versione(): String =
        try { packageManager.getPackageInfo(packageName, 0).versionName ?: "" } catch (e: Exception) { "" }

    @Suppress("DEPRECATION")
    private fun margini(ins: WindowInsets): Pair<Int, Int> =
        if (Build.VERSION.SDK_INT >= 30) {
            val s = ins.getInsets(WindowInsets.Type.systemBars()); s.top to s.bottom
        } else ins.systemWindowInsetTop to ins.systemWindowInsetBottom

    // ------------------------------------------------------------------ aggiornamenti

    private fun aggiornaTutto() {
        swAttivo.setOnCheckedChangeListener(null)
        swAttivo.isChecked = prefs.attivo
        swAttivo.setOnCheckedChangeListener { _, on -> cambiaAttivo(on) }
        swDiscreta.setOnCheckedChangeListener(null)
        swDiscreta.isChecked = prefs.discreta
        swDiscreta.setOnCheckedChangeListener { _, on -> prefs.discreta = on; aggiornaTutto(); riavviaSeAttivo() }
        swContinuo.setOnCheckedChangeListener(null)
        swContinuo.isChecked = prefs.continuo
        swContinuo.isEnabled = !prefs.discreta
        swContinuo.setOnCheckedChangeListener { _, on -> prefs.continuo = on; riavviaSeAttivo() }
        swEsito.isChecked = prefs.notificaEsito
        swAvvisi.setOnCheckedChangeListener(null)
        swAvvisi.isChecked = prefs.usaAvvisi
        swAvvisi.setOnCheckedChangeListener { _, on -> cambiaAvvisi(on) }
        aggiornaAvvisi()
        txtAttesa.text = "Dopo la musica di altre app, riprendi i tasti dopo ${prefs.attesaRipresa} s"
        aggiornaHa()
        aggiornaTasti()
        aggiornaPermessi()
        aggiornaStato()
    }

    private fun aggiornaStato() {
        val (titolo, colore, dettaglio) = when {
            !prefs.attivo -> Triple("Tasti musicali spenti", ui.tenue, "Accendi l'interruttore solo se vuoi usare anche i tasti musicali della band.")
            !Servizio.inEsecuzione -> Triple("Avvio…", ui.giallo, "Il servizio si sta avviando.")
            Servizio.inPausa -> Triple("In pausa", ui.giallo, Servizio.ultimoMessaggio + "\nQuando la musica finisce riprende da solo, oppure tocca qui sotto.")
            else -> Triple("Tasti musicali attivi", ui.accento, "Ultimo: " + Servizio.ultimoMessaggio)
        }
        txtStato.text = titolo
        pallino.background = ui.tondo(colore, 8f)
        val mancaHa = prefs.token.isBlank() || prefs.urlCasa.isBlank()
        txtDettaglio.text = if (mancaHa && prefs.attivo) "$dettaglio\n⚠ Imposta indirizzo e token di Home Assistant." else dettaglio
        btnRiprendi.visibility = if (prefs.attivo && Servizio.inPausa) View.VISIBLE else View.GONE
        aggiornaRegistro()
    }

    private fun aggiornaHa() {
        val righe = mutableListOf<String>()
        righe += "Indirizzo: " + prefs.urlCasa.ifBlank { "— non impostato" }
        if (prefs.urlFuori.isNotBlank()) righe += "Riserva: ${prefs.urlFuori}"
        righe += "Token: " + if (prefs.token.isBlank()) "— non impostato" else "impostato (…${prefs.token.takeLast(4)})"
        txtHa.text = righe.joinToString("\n")
    }

    private fun aggiornaTasti() {
        boxTasti.removeAllViews()
        for (t in listOf(Tasto.AVANTI, Tasto.CENTRO, Tasto.INDIETRO)) {
            val c = prefs.comando(t)
            boxTasti.addView(ui.separatore())
            boxTasti.addView(ui.testo(t.etichetta, 13f, ui.accento, true))
            val desc = if (c.impostato)
                "${c.nome.ifBlank { c.entita }}\n${c.entita} → ${HA.azione(c.entita)}" + (if (c.conferma) "\nDoppia pressione" else "\nPressione singola")
            else "Nessun comando"
            boxTasti.addView(ui.testo(desc, 14.5f, if (c.impostato) ui.testo else ui.tenue), ui.lp(top = 4))
            val riga = ui.riga(ui.bottone("Imposta") { modificaTasto(t) })
            if (c.impostato) { riga.addView(spazio()); riga.addView(ui.bottone("Prova") { provaTasto(t) }) }
            boxTasti.addView(riga, ui.lp(top = 8))
        }
    }

    private fun aggiornaAvvisi() {
        txtAvvisi.text = when {
            !prefs.usaAvvisi -> ""
            !Avvisi.permesso(this) -> "⚠ Manca l'accesso alle notifiche: vedi «Permessi e batteria»."
            !Avvisi.collegato -> "⚠ In attesa di Android: se resta così, spegni e riaccendi l'accesso alle notifiche."
            else -> "In Mi Fitness → Notifiche app deve essere attiva CustomBand."
        }
        txtAvvisi.visibility = if (txtAvvisi.text.isBlank()) View.GONE else View.VISIBLE
        boxAvvisi.removeAllViews()
        for (c in prefs.comandiBand()) {
            boxAvvisi.addView(ui.separatore())
            val sw = Switch(this).apply {
                isChecked = c.attivo
                setOnCheckedChangeListener { _, on -> prefs.salvaComandoBand(c.copy(attivo = on)); Avvisi.aggiorna(this@MainActivity) }
            }
            boxAvvisi.addView(ui.riga(ui.peso(ui.testo(c.titolo, 16f, grassetto = true)), sw))
            boxAvvisi.addView(ui.testo("${HA.nomeAzione(c.entita, c.servizio)} · ${c.entita}" +
                (if (c.conferma) "\nCon conferma" else "\nSenza conferma"), 13.5f, ui.tenue), ui.lp(top = 2))
            boxAvvisi.addView(ui.riga(ui.bottone("Modifica") { modificaComando(c) }, spazio(),
                ui.bottone("Prova") { prova(c.titolo, c.entita, c.servizio) }), ui.lp(top = 8))
        }
    }

    private fun aggiornaRegistro() {
        val r = prefs.registro()
        txtRegistro.text = if (r.isEmpty()) "Nessun evento" else r.take(15).joinToString("\n")
    }

    private fun aggiornaPermessi() {
        boxPermessi.removeAllViews()
        if (Build.VERSION.SDK_INT >= 33) {
            val n = checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
            voce(n, "Notifiche (stato ed esito)", "Concedi") {
                requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 12)
            }
        }
        if (prefs.usaAvvisi)
            voce(Avvisi.permesso(this), "Accesso alle notifiche (per sapere quando cancelli un comando dalla band)", "Concedi") { chiediAccesso() }
        val pm = getSystemService(PowerManager::class.java)
        voce(pm.isIgnoringBatteryOptimizations(packageName), "Batteria senza restrizioni", "Imposta") { chiediBatteria() }
        boxPermessi.addView(ui.riga(
            ui.peso(ui.testo("Xiaomi/HyperOS: attiva anche «Avvio automatico» per CustomBand.", 13f, ui.tenue)),
            ui.bottone("Apri") { apriAvvioAutomatico() }
        ), ui.lp(top = 8))
    }

    private fun voce(ok: Boolean, testo: String, azione: String, click: () -> Unit) {
        val icona = ui.testo(if (ok) "✓" else "⚠", 17f, if (ok) ui.accento else ui.giallo, true).apply {
            layoutParams = LinearLayout.LayoutParams(ui.dp(28), ViewGroup.LayoutParams.WRAP_CONTENT)
        }
        val r = ui.riga(icona, ui.peso(ui.testo(testo, 14.5f)))
        if (!ok) r.addView(ui.bottone(azione, click = click))
        boxPermessi.addView(r, ui.lp(top = 6))
    }

    // ------------------------------------------------------------------ azioni

    private fun cambiaAttivo(on: Boolean) {
        prefs.attivo = on
        if (on) {
            if (Build.VERSION.SDK_INT >= 33 &&
                checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED)
                requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 12)
            Servizio.avvia(this)
        } else Servizio.ferma(this)
        h.postDelayed({ aggiornaStato() }, 400)
    }

    private fun riavviaSeAttivo() {
        if (!prefs.attivo) return
        Servizio.ferma(this)
        h.postDelayed({ Servizio.avvia(this) }, 500)
    }

    private fun chiediUrl(riserva: Boolean) {
        val e = EditText(this).apply {
            inputType = InputType.TYPE_TEXT_VARIATION_URI
            setText(if (riserva) prefs.urlFuori else prefs.urlCasa)
            hint = if (riserva) "https://xxxx.ui.nabu.casa (facoltativo)" else "http://192.168.1.50:8123"
        }
        dialogo(if (riserva) "Indirizzo di riserva" else "Indirizzo di Home Assistant", e) {
            if (riserva) prefs.urlFuori = it else prefs.urlCasa = it
            aggiornaHa()
        }
    }

    private fun chiediToken() {
        val e = EditText(this).apply {
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
            hint = "Token di accesso a lunga durata"
        }
        AlertDialog.Builder(this).setTitle("Token di Home Assistant")
            .setMessage("In Home Assistant: profilo → Sicurezza → Token di accesso a lunga durata → Crea token. Incollalo qui.")
            .setView(FrameLayout(this).apply { setPadding(ui.dp(22), ui.dp(8), ui.dp(22), 0); addView(e) })
            .setPositiveButton("OK") { _, _ -> if (e.text.isNotBlank()) { prefs.token = e.text.toString(); aggiornaHa() } }
            .setNegativeButton("Annulla", null).show()
    }

    private fun provaHa() {
        toast("Provo…")
        Thread {
            val r = HA.prova(prefs)
            runOnUiThread {
                AlertDialog.Builder(this).setTitle(if (r.ok) "✓ Collegato" else "⚠ Non collegato")
                    .setMessage(r.messaggio).setPositiveButton("OK", null).show()
            }
        }.start()
    }

    private fun modificaTasto(t: Tasto) {
        val c = prefs.comando(t)
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(ui.dp(22), ui.dp(8), ui.dp(22), 0) }
        val nome = EditText(this).apply { setText(c.nome); hint = "Nome breve (es. Cancello)"; inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES }
        val ent = EditText(this).apply { setText(c.entita); hint = "Entità (es. cover.cancello)"; inputType = InputType.TYPE_CLASS_TEXT }
        val conf = CheckBox(this).apply { text = "Doppia pressione per confermare"; isChecked = c.conferma }
        box.addView(nome)
        box.addView(ent)
        box.addView(ui.bottone("Scegli da Home Assistant") { scegliEntita { id, n -> ent.setText(id); if (nome.text.isBlank()) nome.setText(n) } }, ui.lp(top = 6))
        box.addView(conf, ui.lp(top = 8))
        box.addView(ui.testo("Tipi supportati: cover (apre), lock (sblocca), button, script, switch, automation, scene, light, input_boolean.", 12.5f, ui.tenue), ui.lp(top = 6))
        AlertDialog.Builder(this).setTitle(t.etichetta).setView(ScrollView(this).apply { addView(box) })
            .setPositiveButton("Salva") { _, _ ->
                val id = ent.text.toString().trim()
                if (id.isNotBlank() && HA.servizio(id) == null) toast("Tipo di entità non supportato: $id")
                prefs.salvaComando(t, Comando(nome.text.toString(), id, conf.isChecked))
                aggiornaTasti()
                riavviaSeAttivo()   // aggiorna la legenda mostrata sulla band
            }
            .setNeutralButton("Togli") { _, _ ->
                prefs.salvaComando(t, Comando("", "", true)); aggiornaTasti(); riavviaSeAttivo()
            }
            .setNegativeButton("Annulla", null).show()
    }

    private fun cambiaAvvisi(on: Boolean) {
        prefs.usaAvvisi = on
        // il «lettore musicale» accende la Dynamic Island: con gli avvisi non serve più
        if (on && prefs.attivo) {
            prefs.attivo = false
            Servizio.ferma(this)
            toast("Tasti musicali spenti: non servono più")
        }
        if (on && Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED)
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 12)
        if (on && !Avvisi.permesso(this)) chiediAccesso()
        Avvisi.aggiorna(this)
        aggiornaTutto()
    }

    private fun chiediAccesso() {
        AlertDialog.Builder(this).setTitle("Accesso alle notifiche")
            .setMessage("Serve a CustomBand per accorgersi quando cancelli un comando dalla band. " +
                "Degli avvisi delle altre app non legge né salva il contenuto.\n\n" +
                "Se Android dice «impostazione con restrizioni»: Info app di CustomBand → menu ⋮ → Consenti impostazioni con restrizioni.")
            .setPositiveButton("Apri") { _, _ -> startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) }
            .setNegativeButton("Annulla", null).show()
    }

    private fun modificaComando(c: ComandoBand?) {
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(ui.dp(22), ui.dp(8), ui.dp(22), 0) }
        val nome = EditText(this).apply { setText(c?.nome ?: ""); hint = "Nome sulla band (es. Luci sala)"; inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES }
        val ent = EditText(this).apply { setText(c?.entita ?: ""); hint = "Entità (es. light.sala)"; inputType = InputType.TYPE_CLASS_TEXT }
        val conf = CheckBox(this).apply { text = "Chiedi conferma sulla band (consigliato per cancelli e serrature)"; isChecked = c?.conferma ?: true }
        var serv = c?.servizio ?: ""
        fun id() = ent.text.toString().trim()
        lateinit var azione: TextView
        azione = ui.bottone("Azione") {
            val a = HA.azioni(id())
            if (a.isEmpty()) toast("Prima scegli un'entità supportata")
            else AlertDialog.Builder(this).setTitle("Cosa deve fare?")
                .setItems(a.map { it.second }.toTypedArray()) { _, i -> serv = a[i].first; azione.text = "Azione: ${a[i].second}" }.show()
        }
        if (c != null) azione.text = "Azione: ${HA.nomeAzione(c.entita, c.servizio)}"
        box.addView(nome)
        box.addView(ent)
        box.addView(ui.bottone("Scegli da Home Assistant") {
            scegliEntita { e, n ->
                ent.setText(e); serv = ""
                azione.text = "Azione: ${HA.nomeAzione(e, "")}"
                if (nome.text.isBlank()) nome.setText(n)
            }
        }, ui.lp(top = 6))
        box.addView(azione, ui.lp(top = 8))
        box.addView(conf, ui.lp(top = 8))
        val d = AlertDialog.Builder(this).setTitle(if (c == null) "Nuovo comando" else "Modifica comando")
            .setView(ScrollView(this).apply { addView(box) })
            .setPositiveButton("Salva", null)
            .setNegativeButton("Annulla", null)
        if (c != null) d.setNeutralButton("Elimina") { _, _ -> prefs.togliComandoBand(c.id); Avvisi.aggiorna(this); aggiornaAvvisi() }
        val f = d.show()
        // «Salva» non chiude la finestra se l'entità non va bene
        f.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
            if (HA.servizio(id()) == null) { toast("Entità mancante o non supportata"); return@setOnClickListener }
            if (HA.azioni(id()).none { it.first == serv }) serv = ""
            prefs.salvaComandoBand(ComandoBand(c?.id ?: java.util.UUID.randomUUID().toString().take(8),
                nome.text.toString().trim(), id(), serv, conf.isChecked, c?.attivo ?: true))
            Avvisi.aggiorna(this); aggiornaAvvisi(); f.dismiss()
        }
    }

    private fun scegliEntita(scelta: (String, String) -> Unit) {
        toast("Leggo le entità…")
        Thread {
            val r = runCatching { HA.elencoEntita(prefs) }
            runOnUiThread {
                r.onSuccess { lista ->
                    if (lista.isEmpty()) { toast("Nessuna entità utilizzabile trovata"); return@onSuccess }
                    val voci = lista.map { "${it.second}\n${it.first}" }.toTypedArray()
                    AlertDialog.Builder(this).setTitle("Scegli l'entità")
                        .setItems(voci) { _, i -> scelta(lista[i].first, lista[i].second) }
                        .setNegativeButton("Annulla", null).show()
                }.onFailure { e ->
                    AlertDialog.Builder(this).setTitle("⚠ Non riesco a leggere le entità")
                        .setMessage(e.message ?: "errore").setPositiveButton("OK", null).show()
                }
            }
        }.start()
    }

    private fun provaTasto(t: Tasto) { val c = prefs.comando(t); prova(c.nome.ifBlank { c.entita }, c.entita, "") }

    private fun prova(nome: String, entita: String, serv: String) {
        AlertDialog.Builder(this).setTitle("Eseguire «$nome»?")
            .setMessage("Il comando parte davvero ($entita → ${HA.nomeAzione(entita, serv)}).")
            .setPositiveButton("Esegui") { _, _ ->
                Thread {
                    val r = HA.esegui(prefs, entita, serv)
                    prefs.annota((if (r.ok) "✓ " else "⚠ ") + "$nome${r.suffisso} (prova dall'app) — ${r.messaggio}")
                    runOnUiThread { toast(if (r.ok) "✓ Eseguito${r.suffisso}" else "⚠ ${r.messaggio}"); aggiornaRegistro() }
                }.start()
            }
            .setNegativeButton("Annulla", null).show()
    }

    private fun chiediAttesa() {
        val e = EditText(this).apply { inputType = InputType.TYPE_CLASS_NUMBER; setText(prefs.attesaRipresa.toString()) }
        dialogo("Secondi di attesa (0–600)", e) {
            prefs.attesaRipresa = (it.toIntOrNull() ?: 60).coerceIn(0, 600)
            aggiornaTutto()
        }
    }

    private fun dialogo(titolo: String, e: EditText, ok: (String) -> Unit) {
        val box = FrameLayout(this).apply { setPadding(ui.dp(22), ui.dp(8), ui.dp(22), 0); addView(e) }
        AlertDialog.Builder(this).setTitle(titolo).setView(box)
            .setPositiveButton("OK") { _, _ -> ok(e.text.toString()) }
            .setNegativeButton("Annulla", null).show()
        e.requestFocus()
    }

    private fun chiediBatteria() {
        try {
            startActivity(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:$packageName")))
        } catch (e: Exception) {
            startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
        }
    }

    private fun apriAvvioAutomatico() {
        val miui = Intent().setComponent(ComponentName("com.miui.securitycenter",
            "com.miui.permcenter.autostart.AutoStartManagementActivity"))
        try { startActivity(miui) } catch (e: Exception) {
            startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")))
        }
    }

    private fun toast(t: String) = android.widget.Toast.makeText(this, t, android.widget.Toast.LENGTH_SHORT).show()
}
