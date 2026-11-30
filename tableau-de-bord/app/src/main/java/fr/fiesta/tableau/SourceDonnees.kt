package fr.fiesta.tableau

/** Fournit les mesures au tableau de bord (adaptateur OBD réel ou mode démo). */
interface SourceDonnees {
    /**
     * @param surMesure appelé pour chaque capteur ; valeur null = non disponible sur ce véhicule.
     * @param surEtat   message d'état lisible (connexion, erreur...).
     * Les callbacks sont appelés depuis un thread de fond.
     */
    fun demarrer(surMesure: (Capteur, Double?) -> Unit, surEtat: (String) -> Unit)
    fun arreter()
}

class SourceDemo : SourceDonnees {
    @Volatile private var actif = false

    override fun demarrer(surMesure: (Capteur, Double?) -> Unit, surEtat: (String) -> Unit) {
        actif = true
        surEtat("Mode démo (valeurs simulées)")
        Thread {
            var t = 0.0
            var carburant = 62.0
            while (actif) {
                t += 0.25
                val regime = 900 + 1800 * (1 + Math.sin(t / 3)) + 300 * Math.sin(t * 1.7)
                carburant = (carburant - 0.01).coerceAtLeast(5.0)
                surMesure(Capteur.REGIME, regime)
                surMesure(Capteur.VITESSE, (regime - 900) / 30)
                surMesure(Capteur.CARBURANT, carburant)
                surMesure(Capteur.LIQUIDE_REFROIDISSEMENT, minOf(91.0, 20 + t * 2) + Math.sin(t / 5) * 2)
                surMesure(Capteur.HUILE, minOf(98.0, 18 + t * 1.5))
                surMesure(Capteur.ADMISSION, 24 + Math.sin(t / 7) * 4)
                surMesure(Capteur.EXTERIEUR, 14.0)
                surMesure(Capteur.BATTERIE, 14.1 + Math.sin(t) * 0.1)
                Thread.sleep(250)
            }
        }.apply { isDaemon = true; name = "demo" }.start()
    }

    override fun arreter() { actif = false }
}
