package it.customband

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioPlaybackConfiguration
import android.media.AudioTrack
import android.media.MediaMetadata
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.SystemClock

/**
 * Servizio sempre attivo che si presenta al telefono come un «lettore musicale».
 * I tasti musicali della band (avanti, indietro, play/pausa) arrivano qui
 * e diventano comandi per Home Assistant.
 */
class Servizio : Service() {

    companion object {
        private const val CANALE = "stato"
        private const val CANALE_ESITI = "esiti"
        private const val ID = 1
        private const val ID_ESITO = 2
        const val RIPRENDI = "it.customband.RIPRENDI"
        const val PREMI = "it.customband.PREMI"
        const val EXTRA_TASTO = "tasto"

        @Volatile var inEsecuzione = false
        @Volatile var inPausa = false
        @Volatile var ultimoMessaggio = ""
        @Volatile var ascoltatore: (() -> Unit)? = null

        fun avvia(ctx: Context, azione: String? = null, tasto: Tasto? = null) {
            val i = Intent(ctx, Servizio::class.java)
            if (azione != null) i.action = azione
            if (tasto != null) i.putExtra(EXTRA_TASTO, tasto.name)
            try {
                if (Build.VERSION.SDK_INT >= 26) ctx.startForegroundService(i) else ctx.startService(i)
            } catch (e: Exception) {
                Prefs(ctx).annota("Avvio del servizio non riuscito: ${e.message}")
            }
        }

        fun ferma(ctx: Context) { ctx.stopService(Intent(ctx, Servizio::class.java)) }
    }

    private val h = Handler(Looper.getMainLooper())
    private lateinit var prefs: Prefs
    private lateinit var am: AudioManager
    private var sessione: MediaSession? = null
    private var muto: AudioTrack? = null
    @Volatile private var mutoAttivo = false
    private var fineMuto = 0L
    private var altriSuonano = false
    private var inAttesa: Tasto? = null
    private val ultimaPressione = HashMap<Tasto, Long>()

    private val annullaAttesa = Runnable {
        inAttesa = null
        mostra(null)
    }
    private val tornaPronto = Runnable { mostra(null) }
    private val riprendi = Runnable { riprendiTasti("musica finita") }

    // ------------------------------------------------------------------ ciclo di vita

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        prefs = Prefs(this)
        am = getSystemService(AudioManager::class.java)
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(CANALE, "Servizio tasti della band", NotificationManager.IMPORTANCE_MIN).apply { setShowBadge(false) })
        nm.createNotificationChannel(NotificationChannel(CANALE_ESITI, "Esito dei comandi", NotificationManager.IMPORTANCE_DEFAULT).apply {
            description = "Avvisi «Cancello aperto»: attivali anche in Mi Fitness per sentirli sulla band"
            setShowBadge(false)
        })
        ultimoMessaggio = "Pronto"
        val n = notifica()
        if (Build.VERSION.SDK_INT >= 34) startForeground(ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        else startForeground(ID, n)
        inEsecuzione = true

        sessione = MediaSession(this, "CustomBand").apply {
            setCallback(callback, h)
            setPlaybackState(statoLettore())
            setMetadata(metadati("CustomBand pronto"))
            isActive = true
        }
        am.registerAudioPlaybackCallback(ascoltoAudio, h)
        if (altreAppSuonano(am.activePlaybackConfigurations)) {
            altriSuonano = true
            cedi()
        } else {
            avviaMuto()
        }
        prefs.annota("Tasti della band attivi")
        aggiorna()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (!prefs.attivo) { stopSelf(); return START_NOT_STICKY }
        when (intent?.action) {
            RIPRENDI -> riprendiTasti("a mano")
            PREMI -> intent.getStringExtra(EXTRA_TASTO)
                ?.let { n -> Tasto.values().firstOrNull { it.name == n } }
                ?.let { esegui(it, daProva = true) }
        }
        return START_STICKY
    }

    override fun onDestroy() {
        h.removeCallbacksAndMessages(null)
        try { am.unregisterAudioPlaybackCallback(ascoltoAudio) } catch (_: Exception) {}
        fermaMuto()
        sessione?.run { isActive = false; release() }
        sessione = null
        inEsecuzione = false
        inPausa = false
        prefs.annota("Tasti della band spenti")
        ascoltatore?.invoke()
        super.onDestroy()
    }

    // ------------------------------------------------------------------ tasti della band

    private val callback = object : MediaSession.Callback() {
        override fun onSkipToNext() = premuto(Tasto.AVANTI)
        override fun onSkipToPrevious() = premuto(Tasto.INDIETRO)
        override fun onPlay() = premuto(Tasto.CENTRO)
        override fun onPause() = premuto(Tasto.CENTRO)
    }

    private fun premuto(t: Tasto) {
        val ora = SystemClock.elapsedRealtime()
        if (ora - (ultimaPressione[t] ?: 0L) < 400) return   // doppio invio dello stesso tasto
        ultimaPressione[t] = ora
        // lo stato non cambia mai, così la band mostra sempre gli stessi tasti
        sessione?.setPlaybackState(statoLettore())

        val c = prefs.comando(t)
        if (!c.impostato) {
            prefs.annota("Tasto ${t.sigla} premuto, ma non è impostato")
            mostra("Tasto ${t.sigla} non impostato")
            return
        }
        if (c.conferma && inAttesa != t) {
            inAttesa = t
            h.removeCallbacks(annullaAttesa)
            h.postDelayed(annullaAttesa, 5000)
            mostra("Premi ancora: ${nome(c)}", durata = 0)
            return
        }
        inAttesa = null
        h.removeCallbacks(annullaAttesa)
        esegui(t, daProva = false)
    }

    private fun nome(c: Comando) = c.nome.ifBlank { c.entita }

    /** Manda il comando a Home Assistant (in un thread a parte). */
    private fun esegui(t: Tasto, daProva: Boolean) {
        val c = prefs.comando(t)
        if (!c.impostato) { mostra("Tasto ${t.sigla} non impostato"); return }
        mostra("Invio: ${nome(c)}…", durata = 0)
        Thread {
            val e = HA.esegui(prefs, c.entita)
            h.post {
                val origine = if (daProva) "prova dall'app" else "band ${t.sigla}"
                if (e.ok) {
                    prefs.annota("✓ ${nome(c)}${e.suffisso} ($origine) — ${e.messaggio}")
                    mostra("OK: ${nome(c)}${e.suffisso}")
                    esito("✓ ${nome(c)}${e.suffisso}", "Comando eseguito")
                } else {
                    prefs.annota("⚠ ${nome(c)} ($origine) — ${e.messaggio}")
                    mostra("ERRORE: ${nome(c)}")
                    esito("⚠ ${nome(c)} non riuscito", e.messaggio)
                }
            }
        }.start()
    }

    // ------------------------------------------------------------------ chi ha i tasti

    private val ascoltoAudio = object : AudioManager.AudioPlaybackCallback() {
        override fun onPlaybackConfigChanged(configs: MutableList<AudioPlaybackConfiguration>) {
            val altri = altreAppSuonano(configs)
            if (altri && !altriSuonano) {
                altriSuonano = true
                h.removeCallbacks(riprendi)
                cedi()
            } else if (!altri && altriSuonano) {
                altriSuonano = false
                val s = prefs.attesaRipresa
                ultimoMessaggio = "Musica finita: riprendo i tasti fra $s s"
                aggiorna()
                h.removeCallbacks(riprendi)
                h.postDelayed(riprendi, s * 1000L)
            }
        }
    }

    /** Conta i flussi «musica» attivi, tolto il nostro audio muto. */
    private fun altreAppSuonano(configs: List<AudioPlaybackConfiguration>): Boolean {
        val musica = configs.count { it.audioAttributes.usage == AudioAttributes.USAGE_MEDIA }
        // subito dopo aver fermato l'audio muto, Android può elencarlo ancora per un attimo
        val nostri = if (mutoAttivo || SystemClock.elapsedRealtime() - fineMuto < 2000) 1 else 0
        return musica - nostri > 0
    }

    /** Un'altra app sta suonando: i tasti vanno a lei, noi ci facciamo da parte. */
    private fun cedi() {
        fermaMuto(segna = false)
        inPausa = true
        sessione?.isActive = false
        ultimoMessaggio = "In pausa: un'altra app sta suonando, i tasti vanno a lei"
        prefs.annota("In pausa: musica di un'altra app")
        aggiorna()
    }

    private fun riprendiTasti(motivo: String) {
        h.removeCallbacks(riprendi)
        if (altriSuonano && motivo != "a mano") return
        inPausa = false
        sessione?.run {
            isActive = false   // spegni e riaccendi: torna in cima alla lista dei lettori
            setPlaybackState(statoLettore())
            isActive = true
        }
        avviaMuto()
        prefs.annota("Tasti ripresi ($motivo)")
        mostra(null)
    }

    // ------------------------------------------------------------------ audio muto

    /** Un audio silenzioso fa sì che Android consideri l'app «il lettore» a cui mandare i tasti. */
    private fun avviaMuto() {
        fermaMuto()
        try {
            val sr = 8000
            val campioni = sr  // 1 secondo
            val t = AudioTrack.Builder()
                .setAudioAttributes(AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build())
                .setAudioFormat(AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(sr)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build())
                .setBufferSizeInBytes(campioni * 2)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()
            t.write(ShortArray(campioni), 0, campioni)
            val sempre = prefs.continuo && !prefs.discreta
            if (sempre) t.setLoopPoints(0, campioni, -1)
            t.setVolume(0f)
            mutoAttivo = true
            t.play()
            muto = t
            if (!sempre) h.postDelayed({ fermaMuto() }, 1500)
        } catch (e: Exception) {
            mutoAttivo = false
            prefs.annota("Audio muto non avviato: ${e.message}")
        }
    }

    private fun fermaMuto(segna: Boolean = true) {
        val t = muto ?: return
        muto = null
        if (segna && mutoAttivo) fineMuto = SystemClock.elapsedRealtime()
        try { t.stop() } catch (_: Exception) {}
        try { t.release() } catch (_: Exception) {}
        mutoAttivo = false
    }

    // ------------------------------------------------------------------ cosa vede la band

    /** In modalità discreta il lettore risulta «in pausa»: niente Dynamic Island, i tasti arrivano lo stesso. */
    private fun statoLettore(): PlaybackState = PlaybackState.Builder()
        .setActions(PlaybackState.ACTION_PLAY or PlaybackState.ACTION_PAUSE or PlaybackState.ACTION_PLAY_PAUSE or
            PlaybackState.ACTION_SKIP_TO_NEXT or PlaybackState.ACTION_SKIP_TO_PREVIOUS)
        .setState(if (prefs.discreta) PlaybackState.STATE_PAUSED else PlaybackState.STATE_PLAYING,
            PlaybackState.PLAYBACK_POSITION_UNKNOWN, if (prefs.discreta) 0f else 1f)
        .build()

    /** Riga sotto al titolo: cosa fa ogni tasto, es. "<< Garage   >> Cancello". */
    private fun legenda(): String = listOf(Tasto.INDIETRO, Tasto.CENTRO, Tasto.AVANTI)
        .mapNotNull { t -> prefs.comando(t).takeIf { it.impostato }?.let { "${t.sigla} ${nome(it)}" } }
        .joinToString("   ")
        .ifBlank { "Imposta i tasti nell'app" }

    private fun metadati(titolo: String): MediaMetadata = MediaMetadata.Builder()
        .putString(MediaMetadata.METADATA_KEY_TITLE, titolo)
        .putString(MediaMetadata.METADATA_KEY_ARTIST, legenda())
        .putString(MediaMetadata.METADATA_KEY_ALBUM, "CustomBand")
        .build()

    /** Mostra un messaggio sulla band (titolo del «brano»); null = torna a «pronto». durata 0 = resta. */
    private fun mostra(msg: String?, durata: Long = 6000) {
        h.removeCallbacks(tornaPronto)
        sessione?.setMetadata(metadati(msg ?: "CustomBand pronto"))
        if (!inPausa) ultimoMessaggio = msg ?: "Pronto"
        aggiorna()
        if (msg != null && durata > 0) h.postDelayed(tornaPronto, durata)
    }

    // ------------------------------------------------------------------ notifiche

    private fun aggiorna() {
        try { getSystemService(NotificationManager::class.java).notify(ID, notifica()) } catch (_: Exception) {}
        ascoltatore?.invoke()
    }

    private fun esito(titolo: String, testo: String) {
        if (!prefs.notificaEsito) return
        try {
            val n = Notification.Builder(this, CANALE_ESITI)
                .setSmallIcon(R.drawable.ic_band)
                .setContentTitle(titolo)
                .setContentText(testo)
                .setAutoCancel(true)
                .setTimeoutAfter(15000)
                .build()
            getSystemService(NotificationManager::class.java).notify(ID_ESITO, n)
        } catch (_: Exception) {}
    }

    private fun notifica(): Notification {
        val apri = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val b = Notification.Builder(this, CANALE)
            .setSmallIcon(R.drawable.ic_band)
            .setContentTitle(if (inPausa) "CustomBand in pausa" else "CustomBand · tasti della band attivi")
            .setContentText(ultimoMessaggio)
            .setContentIntent(apri)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setShowWhen(false)
        if (inPausa || altriSuonano) {
            val ri = PendingIntent.getService(this, 1,
                Intent(this, Servizio::class.java).setAction(RIPRENDI),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
            b.addAction(Notification.Action.Builder(null as android.graphics.drawable.Icon?, "Riprendi i tasti", ri).build())
        }
        return b.build()
    }
}
