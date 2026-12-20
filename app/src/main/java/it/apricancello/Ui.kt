package it.apricancello

import android.app.Activity
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.content.res.ColorStateList
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView

/** Piccoli mattoncini grafici costruiti da codice (niente librerie esterne). */
class Ui(private val a: Activity) {
    val scuro = (a.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
    val sfondo = if (scuro) 0xFF16120F.toInt() else 0xFFF7F4F1.toInt()
    val scheda = if (scuro) 0xFF221C17.toInt() else Color.WHITE
    val testo = if (scuro) 0xFFF3ECE6.toInt() else 0xFF221A14.toInt()
    val tenue = if (scuro) 0xFFB3A398.toInt() else 0xFF73655B.toInt()
    val accento = if (scuro) 0xFFFFAA6B.toInt() else 0xFFB4531A.toInt()
    val accentoChiaro = if (scuro) 0xFF3A2A1E.toInt() else 0xFFFBE9DC.toInt()
    val giallo = if (scuro) 0xFFFFC94D.toInt() else 0xFFB7791F.toInt()
    val rosso = if (scuro) 0xFFFF7A7A.toInt() else 0xFFC53030.toInt()
    val linea = if (scuro) 0xFF352C25.toInt() else 0xFFEDE5DE.toInt()

    fun dp(v: Int): Int = (v * a.resources.displayMetrics.density).toInt()
    fun dpf(v: Float): Float = v * a.resources.displayMetrics.density

    fun tondo(colore: Int, raggio: Float = 18f, bordo: Int? = null): GradientDrawable =
        GradientDrawable().apply {
            setColor(colore); cornerRadius = dpf(raggio)
            if (bordo != null) setStroke(dp(1), bordo)
        }

    fun testo(t: String, size: Float = 15f, colore: Int = testo, grassetto: Boolean = false): TextView =
        TextView(a).apply {
            text = t; textSize = size; setTextColor(colore)
            if (grassetto) typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setLineSpacing(0f, 1.12f)
        }

    fun lp(w: Int = ViewGroup.LayoutParams.MATCH_PARENT, h: Int = ViewGroup.LayoutParams.WRAP_CONTENT, top: Int = 0) =
        LinearLayout.LayoutParams(w, h).apply { topMargin = dp(top) }

    fun scheda(titolo: String?): LinearLayout = LinearLayout(a).apply {
        orientation = LinearLayout.VERTICAL
        background = tondo(scheda, 22f)
        setPadding(dp(18), dp(16), dp(18), dp(16))
        elevation = if (scuro) 0f else dpf(1.5f)
        if (titolo != null) addView(this@Ui.testo(titolo, 13f, accento, true).apply {
            letterSpacing = 0.06f; isAllCaps = true
        })
    }

    /** Pulsante a pillola. pieno = colore pieno, altrimenti tenue. */
    fun bottone(t: String, pieno: Boolean = false, click: () -> Unit): TextView = TextView(a).apply {
        text = t; textSize = 14f; gravity = Gravity.CENTER
        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        setTextColor(if (pieno) (if (scuro) 0xFF1E1008.toInt() else Color.WHITE) else accento)
        setPadding(dp(16), dp(10), dp(16), dp(10))
        val base = tondo(if (pieno) accento else accentoChiaro, 30f)
        background = RippleDrawable(ColorStateList.valueOf(0x33000000), base, null)
        isClickable = true
        setOnClickListener { click() }
    }

    fun riga(vararg viste: View): LinearLayout = LinearLayout(a).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        viste.forEach { addView(it) }
    }

    fun peso(v: View, top: Int = 0): View {
        v.layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { topMargin = dp(top) }
        return v
    }

    fun separatore(): View = View(a).apply {
        setBackgroundColor(linea)
        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(1)).apply {
            topMargin = dp(8); bottomMargin = dp(8)
        }
    }
}
