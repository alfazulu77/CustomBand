package it.apricancello

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Riaccende i tasti della band dopo l'accensione del telefono o un aggiornamento dell'app. */
class Avvio : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        val p = Prefs(ctx)
        if (!p.attivo) return
        p.annota(if (intent.action == Intent.ACTION_BOOT_COMPLETED) "Telefono acceso: tasti riattivati" else "App aggiornata: tasti riattivati")
        Servizio.avvia(ctx)
    }
}
