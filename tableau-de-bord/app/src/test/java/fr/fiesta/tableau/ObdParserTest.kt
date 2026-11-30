package fr.fiesta.tableau

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ObdParserTest {
    private fun d(c: Capteur, r: String) = ObdParser.decoder(c, r)!!

    @Test fun carburant() = assertEquals(50.2, d(Capteur.CARBURANT, "412F80\r\r>"), 0.1)
    @Test fun temperatureMoteur() = assertEquals(90.0, d(Capteur.LIQUIDE_REFROIDISSEMENT, "41 05 82\r>"), 0.0)
    @Test fun regime() = assertEquals(1726.0, d(Capteur.REGIME, "410C1AF8"), 0.0)
    @Test fun avecSearching() = assertEquals(60.0, d(Capteur.VITESSE, "SEARCHING...\r410D3C\r>"), 0.0)
    @Test fun batterie() = assertEquals(12.6, d(Capteur.BATTERIE, "12.6V\r>"), 0.0)
    @Test fun nonSupporte() = assertNull(ObdParser.decoder(Capteur.HUILE, "NO DATA\r>"))

    @Test fun pidsSupportes() {
        // BE1FA813 : réponse typique ; bit 1 du 1er octet = PID 01, etc.
        val s = ObdParser.pidsSupportes("4100BE1FA813", 0x00)
        assertTrue(0x05 in s && 0x0C in s && 0x0D in s && 0x0F in s && 0x20 in s)
        assertTrue(0x02 !in s)
    }
}
