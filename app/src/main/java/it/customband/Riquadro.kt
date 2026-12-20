package it.customband

import android.service.quicksettings.Tile
import android.service.quicksettings.TileService

/** Riquadro nelle impostazioni rapide: accende/spegne i tasti; se in pausa, li riprende. */
class Riquadro : TileService() {

    override fun onStartListening() { mostra() }

    override fun onClick() {
        val p = Prefs(this)
        when {
            p.attivo && Servizio.inPausa -> Servizio.avvia(this, Servizio.RIPRENDI)
            p.attivo -> { p.attivo = false; Servizio.ferma(this) }
            else -> { p.attivo = true; Servizio.avvia(this) }
        }
        mostra()
    }

    private fun mostra() {
        val t = qsTile ?: return
        val on = Prefs(this).attivo
        t.state = if (on) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        t.label = "CustomBand"
        if (android.os.Build.VERSION.SDK_INT >= 29) t.subtitle = when {
            !on -> "Spento"
            Servizio.inPausa -> "In pausa · tocca"
            else -> "Tasti band"
        }
        t.updateTile()
    }
}
