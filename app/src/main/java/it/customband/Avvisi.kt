package it.customband

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Comandi senza lettore musicale.
 * Ogni comando è un avviso che l'app della band copia sulla band. Se lo cancelli dalla band,
 * l'app della band lo cancella anche dal telefono, e Android dice che a farlo è stata un'altra app
 * (REASON_LISTENER_CANCEL), non il dito sul telefono: solo in quel caso il comando parte.
 *
 * Degli avvisi delle altre app non si legge né si salva il contenuto.
 */
class Avvisi : NotificationListenerService() {

    companion object {
        private const val CANALE = "comandi"
        private const val PREFISSO = "cmd:"
        private const val ID = 100
        private const val FINESTRA = 900L        // tempo per capire se è un «cancella tutto»
        private const val RIPUBBLICA = 1200L
        private const val CONFERMA = 20_000L

        @Volatile private var istanza: Avvisi? = null
        val collegato get() = istanza != null

        fun permesso(ctx: Context): Boolean =
            (Settings.Secure.getString(ctx.contentResolver, "enabled_notification_listeners") ?: "")
                .split(":").any { ComponentName.unflattenFromString(it)?.packageName == ctx.packageName }

        /** Da chiamare dopo ogni modifica ai comandi. */
        fun aggiorna(ctx: Context) {
            val i = istanza
            if (i != null) i.h.post { i.pubblicaTutti() }
            else if (permesso(ctx)) try {
                requestRebind(ComponentName(ctx, Avvisi::class.java))
            } catch (_: Exception) {}
        }
    }

    private val h = Handler(Looper.getMainLooper())
    private lateinit var prefs: Prefs
    private lateinit var nm: NotificationManager
    /** Avvisi appena cancellati da un'altra app: id del comando, oppure null se non è nostro. */
    private val cancellati = ArrayList<String?>()
    private var daConfermare: String? = null
    private val inCorso = HashSet<String>()

    private val valuta = Runnable { valutaCancellati() }
    private val scadeConferma = Runnable {
        val id = daConfermare ?: return@Runnable
        daConfermare = null
        prefs.annota("Conferma scaduta")
        trova(id)?.let { pubblica(it) }
    }

    override fun onCreate() {
        super.onCreate()
        prefs = Prefs(this)
        nm = getSystemService(NotificationManager::class.java)
        // importanza bassa: silenziosi sul telefono e ignorati dalla Dynamic Island; l'app della band li copia lo stesso
        nm.createNotificationChannel(NotificationChannel(CANALE, "Comandi sulla band", NotificationManager.IMPORTANCE_LOW).apply {
            description = "Un avviso per ogni comando: cancellalo dalla band per eseguirlo"
            setSound(null, null)
            enableVibration(false)
            setShowBadge(false)
        })
    }

    override fun onListenerConnected() {
        istanza = this
        h.post { pubblicaTutti() }
    }

    override fun onListenerDisconnected() {
        istanza = null
        pulisci()
        if (permesso(this)) try { requestRebind(ComponentName(this, Avvisi::class.java)) } catch (_: Exception) {}
    }

    override fun onDestroy() {
        istanza = null
        pulisci()
        super.onDestroy()
    }

    private fun pulisci() {
        inCorso.clear()
        h.removeCallbacksAndMessages(null)
        cancellati.clear()
        daConfermare = null
    }

    private fun trova(id: String) = prefs.comandiBand().firstOrNull { it.id == id && it.attivo }

    private fun idComando(s: StatusBarNotification): String? =
        s.tag?.takeIf { s.packageName == packageName && it.startsWith(PREFISSO) }?.removePrefix(PREFISSO)

    // ------------------------------------------------------------------ cancellazioni

    override fun onNotificationRemoved(sbn: StatusBarNotification?, rankingMap: RankingMap?, reason: Int) {
        if (sbn == null || !prefs.usaAvvisi) return
        val id = idComando(sbn)
        when (reason) {
            REASON_LISTENER_CANCEL -> {
                if (sbn.notification.flags and Notification.FLAG_GROUP_SUMMARY != 0) return
                cancellati.add(id)
                h.removeCallbacks(valuta)
                h.postDelayed(valuta, FINESTRA)
            }
            // tolto con il dito dal telefono: non esegue niente, l'avviso torna al suo posto
            REASON_CANCEL, REASON_CANCEL_ALL, REASON_CLICK ->
                if (id != null) h.postDelayed({ trova(id)?.let { if (daConfermare != id) pubblica(it) } }, RIPUBBLICA)
        }
    }

    private fun valutaCancellati() {
        val tutti = cancellati.toList()
        cancellati.clear()
        val nostri = tutti.filterNotNull().distinct()
        if (nostri.isEmpty()) return
        if (tutti.size > 1) {
            prefs.annota("Più avvisi cancellati insieme: nessun comando eseguito")
            annullaConferma()
            nostri.forEachIndexed { i, id -> h.postDelayed({ trova(id)?.let { pubblica(it) } }, RIPUBBLICA + i * 400L) }
            return
        }
        trova(nostri[0])?.let { ricevuto(it) }
    }

    private fun annullaConferma() {
        h.removeCallbacks(scadeConferma)
        val prima = daConfermare
        daConfermare = null
        if (prima != null) trova(prima)?.let { pubblica(it) }
    }

    private fun ricevuto(c: ComandoBand) {
        if (c.id in inCorso) return
        if (c.conferma && daConfermare != c.id) {
            annullaConferma()
            daConfermare = c.id
            pubblica(c, "Confermi ${c.titolo}?", "Cancella anche questo entro 20 secondi")
            h.postDelayed(scadeConferma, CONFERMA)
            return
        }
        h.removeCallbacks(scadeConferma)
        daConfermare = null
        inCorso.add(c.id)
        Thread {
            val e = HA.esegui(prefs, c.entita, c.servizio)
            h.post {
                inCorso.remove(c.id)
                val ora = SimpleDateFormat("HH:mm", Locale.ITALY).format(Date())
                prefs.annota((if (e.ok) "✓ " else "⚠ ") + "${c.titolo}${e.suffisso} (avviso sulla band) — ${e.messaggio}")
                // il comando torna sulla band con l'esito: la vibrazione fa da ricevuta
                trova(c.id)?.let { pubblica(it, testo = if (e.ok) "OK${e.suffisso} alle $ora" else "ERRORE alle $ora: ${e.messaggio}") }
            }
        }.start()
    }

    // ------------------------------------------------------------------ avvisi

    private fun pubblicaTutti() {
        pulisci()
        val attivi = if (prefs.usaAvvisi) prefs.comandiBand().filter { it.attivo && it.entita.isNotBlank() } else emptyList()
        val validi = attivi.map { PREFISSO + it.id }.toSet()
        try {
            nm.activeNotifications.filter { it.tag?.startsWith(PREFISSO) == true && it.tag !in validi }
                .forEach { nm.cancel(it.tag, it.id) }
        } catch (_: Exception) {}
        // dall'ultimo al primo: il primo comando resta in cima all'elenco della band
        attivi.reversed().forEachIndexed { i, c -> h.postDelayed({ pubblica(c) }, i * 400L) }
    }

    private fun pubblica(c: ComandoBand, titolo: String = c.titolo, testo: String = "Cancella questo avviso per eseguire") {
        if (!prefs.usaAvvisi) return
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return
        val apri = PendingIntent.getActivity(this, 2, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        try {
            nm.notify(PREFISSO + c.id, ID, Notification.Builder(this, CANALE)
                .setSmallIcon(R.drawable.ic_band)
                .setContentTitle(titolo)
                .setContentText(testo)
                .setContentIntent(apri)
                .setGroup(PREFISSO + c.id)      // separati: niente avviso riassuntivo
                .setWhen(System.currentTimeMillis())
                .setShowWhen(true)
                .build())
        } catch (e: Exception) {
            prefs.annota("Avviso non pubblicato: ${e.message}")
        }
    }
}
