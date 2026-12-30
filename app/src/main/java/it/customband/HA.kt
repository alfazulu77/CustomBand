package it.customband

import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/** Chiamate a Home Assistant (API REST). Da usare sempre fuori dal thread principale. */
object HA {

    /** acceso = stato dopo il comando, per ciò che si accende e si spegne; null se non si sa. */
    data class Esito(val ok: Boolean, val messaggio: String, val acceso: Boolean? = null) {
        /** Da aggiungere al nome: " ON", " OFF" oppure niente. */
        val suffisso get() = when (acceso) { true -> " ON"; false -> " OFF"; null -> "" }
    }

    /** Interruttore creato da Home3D Dashboard per la simulazione di presenza. */
    private const val PRESENZA = "input_boolean.home3d_simula_presenza"

    /** Entità che hanno senso per un pulsante, con il servizio da chiamare. */
    private val SERVIZI = mapOf(
        "script" to "turn_on",
        "button" to "press",
        "input_button" to "press",
        "switch" to "turn_on",
        "input_boolean" to "toggle",
        "light" to "toggle",
        "cover" to "open_cover",
        "lock" to "unlock",
        "automation" to "trigger",
        "scene" to "turn_on",
        "fan" to "toggle"
    )

    /** Azioni fra cui scegliere per i comandi della band: (servizio, descrizione). */
    fun azioni(entita: String): List<Pair<String, String>> = when (dominio(entita)) {
        "cover" -> listOf("open_cover" to "Apri", "close_cover" to "Chiudi", "stop_cover" to "Ferma", "toggle" to "Apri / chiudi")
        "lock" -> listOf("unlock" to "Sblocca", "lock" to "Blocca")
        "switch" -> listOf("turn_on" to "Accendi", "turn_off" to "Spegni", "toggle" to "Inverti")
        "light", "input_boolean", "fan" -> listOf("toggle" to "Inverti", "turn_on" to "Accendi", "turn_off" to "Spegni")
        "automation" -> listOf("trigger" to "Esegui ora", "turn_on" to "Attiva", "turn_off" to "Disattiva")
        else -> servizio(entita)?.let { listOf(it to "Esegui") } ?: emptyList()
    }

    fun nomeAzione(entita: String, serv: String): String =
        azioni(entita).let { a -> (a.firstOrNull { it.first == serv } ?: a.firstOrNull())?.second } ?: "non supportata"

    fun dominio(entita: String) = entita.substringBefore('.', "")
    fun servizio(entita: String): String? = SERVIZI[dominio(entita)]

    /** Descrizione dell'azione, es. "cover.open_cover". */
    fun azione(entita: String): String = servizio(entita)?.let { "${dominio(entita)}.$it" } ?: "non supportata"

    fun normalizzaUrl(s: String): String {
        var u = s.trim()
        if (u.isEmpty()) return ""
        if (!u.startsWith("http://") && !u.startsWith("https://")) u = "http://$u"
        while (u.endsWith("/")) u = u.dropLast(1)
        return u
    }

    private fun indirizzi(p: Prefs) = listOf(p.urlCasa, p.urlFuori).filter { it.isNotBlank() }.distinct()

    private fun richiesta(base: String, percorso: String, token: String, corpo: String?): Pair<Int, String> {
        val c = URL(base + percorso).openConnection() as HttpURLConnection
        try {
            c.connectTimeout = 4000
            c.readTimeout = 10000
            c.requestMethod = if (corpo == null) "GET" else "POST"
            c.setRequestProperty("Authorization", "Bearer $token")
            c.setRequestProperty("Content-Type", "application/json")
            if (corpo != null) {
                c.doOutput = true
                c.outputStream.use { it.write(corpo.toByteArray()) }
            }
            val code = c.responseCode
            val testo = try {
                (if (code in 200..299) c.inputStream else c.errorStream)?.bufferedReader()?.use { it.readText() } ?: ""
            } catch (_: IOException) { "" }
            return code to testo
        } finally {
            c.disconnect()
        }
    }

    /** Prova gli indirizzi in ordine finché uno risponde. */
    private fun chiama(p: Prefs, percorso: String, corpo: String?): Triple<String, Int, String> {
        if (p.token.isBlank()) throw IOException("manca il token di Home Assistant")
        val basi = indirizzi(p)
        if (basi.isEmpty()) throw IOException("manca l'indirizzo di Home Assistant")
        var ultimo: Exception? = null
        for (b in basi) {
            try {
                val (code, testo) = richiesta(b, percorso, p.token, corpo)
                return Triple(b, code, testo)
            } catch (e: Exception) {
                ultimo = e
            }
        }
        throw IOException("Home Assistant non raggiungibile (${ultimo?.javaClass?.simpleName}: ${ultimo?.message})")
    }

    private fun spiega(code: Int): String = when (code) {
        401 -> "token non valido (401)"
        400 -> "richiesta rifiutata (400): controlla l'entità"
        404 -> "servizio o entità inesistente (404)"
        else -> "Home Assistant ha risposto $code"
    }

    /** Esegue l'azione dell'entità (apri cancello, premi pulsante, avvia script…). */
    fun esegui(p: Prefs, entita: String, scelto: String = ""): Esito {
        val serv = azioni(entita).firstOrNull { it.first == scelto }?.first ?: servizio(entita) ?: return Esito(false, "tipo di entità non supportato: $entita")
        return try {
            val corpo = JSONObject().put("entity_id", entita).toString()
            val (base, code, _) = chiama(p, "/api/services/${dominio(entita)}/$serv", corpo)
            if (code in 200..299) Esito(true, "eseguito via ${base.substringAfter("://")}",
                if (serv == "toggle" && dominio(entita) != "cover") statoDopo(p, entita) else null)
            else Esito(false, spiega(code))
        } catch (e: Exception) {
            Esito(false, e.message ?: "errore")
        }
    }

    /** Dopo un «inverti» legge se l'entità è accesa o spenta. Se non riesce, il comando resta valido. */
    private fun statoDopo(p: Prefs, entita: String): Boolean? = try {
        if (dominio(entita) != "input_boolean") Thread.sleep(800)   // luci e ventole aggiornano lo stato con un attimo di ritardo
        val (_, code, testo) = chiama(p, "/api/states/$entita", null)
        if (code !in 200..299) null
        else when (JSONObject(testo).optString("state")) { "on" -> true; "off" -> false; else -> null }
    } catch (_: Exception) { null }

    /** Verifica indirizzo e token. */
    fun prova(p: Prefs): Esito = try {
        val (base, code, _) = chiama(p, "/api/", null)
        if (code in 200..299) Esito(true, "Collegato a ${base.substringAfter("://")}") else Esito(false, spiega(code))
    } catch (e: Exception) {
        Esito(false, e.message ?: "errore")
    }

    /** Elenco delle entità utilizzabili: (entity_id, nome). */
    fun elencoEntita(p: Prefs): List<Pair<String, String>> {
        val (_, code, testo) = chiama(p, "/api/states", null)
        if (code !in 200..299) throw IOException(spiega(code))
        val arr = JSONArray(testo)
        val out = ArrayList<Pair<String, String>>()
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            val id = o.optString("entity_id")
            if (servizio(id) == null) continue
            val nome = o.optJSONObject("attributes")?.optString("friendly_name")?.takeIf { it.isNotBlank() } ?: id
            out.add(id to nome)
        }
        val ordine = listOf("cover", "lock", "button", "input_button", "script", "switch")
        return out.sortedWith(compareBy({ if (it.first == PRESENZA) 0 else 1 }, { ordine.indexOf(dominio(it.first)).let { i -> if (i < 0) 99 else i } }, { it.second.lowercase() }))
    }
}
