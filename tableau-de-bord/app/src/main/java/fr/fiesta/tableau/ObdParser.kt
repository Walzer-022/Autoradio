package fr.fiesta.tableau

/** Décodage des réponses texte de l'ELM327. Code pur, testé dans ObdParserTest. */
object ObdParser {

    /** Nettoie une réponse brute : retire espaces, invite '>' et messages "SEARCHING...". */
    fun nettoyer(brut: String): List<String> =
        brut.replace(">", "")
            .split('\r', '\n')
            .map { it.replace(" ", "").trim().uppercase() }
            .filter { it.isNotEmpty() && !it.startsWith("SEARCHING") && it != "OK" }

    /** Extrait les octets de données qui suivent l'en-tête "41 <pid>". */
    fun octets(brut: String, pid: Int): IntArray? {
        val entete = "41%02X".format(pid)
        for (ligne in nettoyer(brut)) {
            val i = ligne.indexOf(entete)
            if (i < 0) continue
            val hex = ligne.substring(i + entete.length)
            if (hex.length < 2) continue
            return try {
                IntArray(hex.length / 2) { hex.substring(it * 2, it * 2 + 2).toInt(16) }
            } catch (e: NumberFormatException) { null }
        }
        return null
    }

    /** Convertit la réponse d'un capteur en valeur physique, ou null si absente / non supportée. */
    fun decoder(capteur: Capteur, brut: String): Double? {
        if (capteur == Capteur.BATTERIE) return tension(brut)
        val pid = capteur.pid ?: return null
        val o = octets(brut, pid) ?: return null
        val a = o.getOrNull(0)?.toDouble() ?: return null
        val b = o.getOrNull(1)?.toDouble() ?: 0.0
        return when (pid) {
            0x2F -> a * 100.0 / 255.0                     // niveau carburant %
            0x05, 0x0F, 0x46, 0x5C -> a - 40.0            // températures °C
            0x0C -> (256 * a + b) / 4.0                   // régime
            0x0D -> a                                     // vitesse km/h
            0x42 -> (256 * a + b) / 1000.0                // tension calculateur
            else -> null
        }
    }

    /** Réponse à ATRV, ex. "12.6V". */
    fun tension(brut: String): Double? =
        Regex("""(\d{1,2}[.,]\d)\s*V""", RegexOption.IGNORE_CASE)
            .find(brut)?.groupValues?.get(1)?.replace(',', '.')?.toDoubleOrNull()

    /**
     * Décode une réponse aux requêtes 0100 / 0120 / 0140 : bitmap des 32 PID suivants.
     * Renvoie l'ensemble des PID supportés par le calculateur.
     */
    fun pidsSupportes(brut: String, base: Int): Set<Int> {
        val o = octets(brut, base) ?: return emptySet()
        val res = mutableSetOf<Int>()
        for (i in 0 until minOf(4, o.size)) for (bit in 0 until 8) {
            if (o[i] and (0x80 shr bit) != 0) res += base + i * 8 + bit + 1
        }
        return res
    }
}
