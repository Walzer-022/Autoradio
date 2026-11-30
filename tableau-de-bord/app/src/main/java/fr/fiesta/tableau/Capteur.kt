package fr.fiesta.tableau

/**
 * Valeurs affichées sur le tableau de bord.
 * [commande] est la requête envoyée à l'adaptateur ELM327 (mode 01 = données temps réel).
 * Les seuils servent à colorer la jauge : orange = attention, rouge = alerte.
 */
enum class Capteur(
    val commande: String,
    val libelle: String,
    val unite: String,
    val min: Double,
    val max: Double,
    val alerteBasse: Double? = null,
    val attentionBasse: Double? = null,
    val attentionHaute: Double? = null,
    val alerteHaute: Double? = null,
    val decimales: Int = 0,
) {
    CARBURANT("012F", "Carburant", "%", 0.0, 100.0, alerteBasse = 8.0, attentionBasse = 15.0),
    LIQUIDE_REFROIDISSEMENT("0105", "Temp. moteur", "°C", 40.0, 130.0, attentionHaute = 100.0, alerteHaute = 108.0),
    HUILE("015C", "Temp. huile", "°C", 40.0, 150.0, attentionHaute = 120.0, alerteHaute = 135.0),
    ADMISSION("010F", "Temp. admission", "°C", -20.0, 80.0, attentionHaute = 55.0, alerteHaute = 70.0),
    EXTERIEUR("0146", "Temp. extérieure", "°C", -20.0, 50.0, attentionBasse = 3.0),
    BATTERIE("ATRV", "Batterie", "V", 10.0, 16.0, alerteBasse = 11.8, attentionBasse = 12.2,
        attentionHaute = 14.8, alerteHaute = 15.2, decimales = 1),
    REGIME("010C", "Régime", "tr/min", 0.0, 7000.0, attentionHaute = 5500.0, alerteHaute = 6300.0),
    VITESSE("010D", "Vitesse", "km/h", 0.0, 200.0);

    /** Numéro de PID (ex. 0x2F), ou null pour les commandes AT internes à l'adaptateur. */
    val pid: Int? get() = if (commande.startsWith("01")) commande.substring(2).toInt(16) else null

    fun niveau(v: Double): Niveau = when {
        alerteBasse != null && v <= alerteBasse -> Niveau.ALERTE
        alerteHaute != null && v >= alerteHaute -> Niveau.ALERTE
        attentionBasse != null && v <= attentionBasse -> Niveau.ATTENTION
        attentionHaute != null && v >= attentionHaute -> Niveau.ATTENTION
        else -> Niveau.OK
    }
}

enum class Niveau { OK, ATTENTION, ALERTE }
