package fr.fiesta.tableau

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.view.View
import java.util.Locale

/** Jauge circulaire (arc de 240°) dessinée à la main, lisible de loin en conduisant. */
class JaugeView(context: Context, val capteur: Capteur) : View(context) {

    private var valeur: Double? = null
    private var indisponible = false

    private val fond = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; color = Color.parseColor("#2A2F36")
    }
    private val arc = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND
    }
    private val texteValeur = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE; textAlign = Paint.Align.CENTER; typeface = Typeface.DEFAULT_BOLD
    }
    private val texteUnite = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#9AA4AF"); textAlign = Paint.Align.CENTER
    }
    private val texteLibelle = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#C9D1D9"); textAlign = Paint.Align.CENTER
    }
    private val rect = RectF()

    fun maj(v: Double?) {
        indisponible = v == null
        valeur = v
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        val taille = minOf(width.toFloat(), height * 1.15f)
        val epaisseur = taille * 0.07f
        val rayon = taille / 2f - epaisseur
        val cx = width / 2f
        val cy = height * 0.48f
        rect.set(cx - rayon, cy - rayon, cx + rayon, cy + rayon)

        fond.strokeWidth = epaisseur
        arc.strokeWidth = epaisseur
        canvas.drawArc(rect, 150f, 240f, false, fond)

        val v = valeur
        if (v != null) {
            val frac = ((v - capteur.min) / (capteur.max - capteur.min)).coerceIn(0.0, 1.0)
            arc.color = when (capteur.niveau(v)) {
                Niveau.OK -> Color.parseColor("#3FB950")
                Niveau.ATTENTION -> Color.parseColor("#F0A020")
                Niveau.ALERTE -> Color.parseColor("#F85149")
            }
            canvas.drawArc(rect, 150f, (240 * frac).toFloat().coerceAtLeast(0.5f), false, arc)
        }

        texteValeur.textSize = rayon * 0.55f
        texteUnite.textSize = rayon * 0.22f
        texteLibelle.textSize = rayon * 0.24f

        val texte = when {
            v != null -> String.format(Locale.FRANCE, "%.${capteur.decimales}f", v)
            indisponible -> "n/d"
            else -> "—"
        }
        texteValeur.color = if (v != null && capteur.niveau(v) == Niveau.ALERTE) arc.color else Color.WHITE
        canvas.drawText(texte, cx, cy + texteValeur.textSize * 0.35f, texteValeur)
        canvas.drawText(capteur.unite, cx, cy + rayon * 0.5f, texteUnite)
        canvas.drawText(capteur.libelle, cx, cy + rayon + epaisseur * 0.6f, texteLibelle)
    }
}
