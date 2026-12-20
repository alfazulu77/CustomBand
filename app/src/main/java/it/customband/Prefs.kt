package it.customband

import android.content.Context
import android.content.SharedPreferences
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** I tre tasti musicali della band. sigla = come appare sulla band (solo caratteri semplici). */
enum class Tasto(val chiave: String, val etichetta: String, val sigla: String) {
    AVANTI("avanti", "⏭  Brano successivo", ">>"),
    CENTRO("centro", "⏯  Play / Pausa", "||"),
    INDIETRO("indietro", "⏮  Brano precedente", "<<");
}

/** Cosa fa un tasto: nome breve, entità di Home Assistant, conferma con doppia pressione. */
data class Comando(val nome: String, val entita: String, val conferma: Boolean) {
    val impostato get() = entita.isNotBlank()
}

/** Impostazioni salvate dell'app. */
class Prefs(ctx: Context) {
    private val sp: SharedPreferences = ctx.applicationContext.getSharedPreferences("customband", Context.MODE_PRIVATE)

    /** Tasti della band attivi (servizio acceso). */
    var attivo: Boolean
        get() = sp.getBoolean("attivo", false)
        set(v) = sp.edit().putBoolean("attivo", v).apply()

    /** Indirizzo di Home Assistant in casa, es. http://192.168.1.50:8123 */
    var urlCasa: String
        get() = sp.getString("urlCasa", "") ?: ""
        set(v) = sp.edit().putString("urlCasa", HA.normalizzaUrl(v)).apply()

    /** Indirizzo di riserva (es. Nabu Casa o indirizzo esterno). Facoltativo. */
    var urlFuori: String
        get() = sp.getString("urlFuori", "") ?: ""
        set(v) = sp.edit().putString("urlFuori", HA.normalizzaUrl(v)).apply()

    /** Token di accesso a lunga durata di Home Assistant. */
    var token: String
        get() = sp.getString("token", "") ?: ""
        set(v) = sp.edit().putString("token", v.trim()).apply()

    fun comando(t: Tasto): Comando = Comando(
        nome = sp.getString("nome_${t.chiave}", if (t == Tasto.AVANTI) "Cancello" else "") ?: "",
        entita = sp.getString("entita_${t.chiave}", "") ?: "",
        conferma = sp.getBoolean("conferma_${t.chiave}", true)
    )

    fun salvaComando(t: Tasto, c: Comando) = sp.edit()
        .putString("nome_${t.chiave}", c.nome.trim())
        .putString("entita_${t.chiave}", c.entita.trim())
        .putBoolean("conferma_${t.chiave}", c.conferma)
        .apply()

    /** Modalità discreta: il lettore resta «in pausa», così la Dynamic Island non si accende. */
    var discreta: Boolean
        get() = sp.getBoolean("discreta", true)
        set(v) = sp.edit().putBoolean("discreta", v).apply()

    /** Audio muto continuo: i tasti restano sempre all'app (più affidabile, consuma un po' di più). */
    var continuo: Boolean
        get() = sp.getBoolean("continuo", true)
        set(v) = sp.edit().putBoolean("continuo", v).apply()

    /** Dopo che un'altra app smette di suonare, aspetta questi secondi prima di riprendersi i tasti. */
    var attesaRipresa: Int
        get() = sp.getInt("attesaRipresa", 60)
        set(v) = sp.edit().putInt("attesaRipresa", v).apply()

    /** Manda una notifica con l'esito: se la band riceve le notifiche dell'app, vibra. */
    var notificaEsito: Boolean
        get() = sp.getBoolean("notificaEsito", true)
        set(v) = sp.edit().putBoolean("notificaEsito", v).apply()

    // ---------- Registro degli eventi ----------
    fun registro(): List<String> =
        (sp.getString("registro", "") ?: "").split("\n").filter { it.isNotBlank() }

    fun annota(testo: String) {
        val ora = SimpleDateFormat("dd/MM HH:mm:ss", Locale.ITALY).format(Date())
        val righe = (listOf("$ora  $testo") + registro()).take(40)
        sp.edit().putString("registro", righe.joinToString("\n")).apply()
    }

    fun svuotaRegistro() = sp.edit().remove("registro").apply()
}
