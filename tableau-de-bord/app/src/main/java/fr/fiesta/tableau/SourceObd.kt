package fr.fiesta.tableau

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothSocket
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.util.UUID

/**
 * Connexion à un adaptateur ELM327 en Bluetooth "classique" (profil série SPP),
 * le type vendu avec la plupart des kits OBD2 à petit prix.
 * L'adaptateur doit d'abord être appairé dans les réglages Bluetooth de l'autoradio (code 1234 ou 0000).
 */
@SuppressLint("MissingPermission") // permission vérifiée dans MainActivity
class SourceObd(private val appareil: BluetoothDevice) : SourceDonnees {

    @Volatile private var actif = false
    private var socket: BluetoothSocket? = null
    private lateinit var entree: InputStream
    private lateinit var sortie: OutputStream

    override fun demarrer(surMesure: (Capteur, Double?) -> Unit, surEtat: (String) -> Unit) {
        actif = true
        Thread {
            while (actif) {
                try {
                    surEtat("Connexion à ${appareil.name ?: appareil.address}…")
                    connecter()
                    initialiser(surEtat)
                    val supportes = detecterPids()
                    val aLire = Capteur.values().filter { c ->
                        val pid = c.pid
                        val ok = pid == null || supportes.isEmpty() || pid in supportes
                        if (!ok) surMesure(c, null)
                        ok
                    }
                    surEtat("Connecté – ${appareil.name ?: appareil.address}")
                    boucle(aLire, surMesure)
                } catch (e: Exception) {
                    if (!actif) break
                    surEtat("Erreur : ${e.message ?: e.javaClass.simpleName} – nouvel essai dans 5 s")
                    fermer()
                    Thread.sleep(5000)
                }
            }
            fermer()
        }.apply { isDaemon = true; name = "obd" }.start()
    }

    override fun arreter() {
        actif = false
        fermer()
    }

    private fun connecter() {
        BluetoothAdapter.getDefaultAdapter()?.cancelDiscovery()
        val tentatives = listOf<() -> BluetoothSocket>(
            { appareil.createRfcommSocketToServiceRecord(SPP) },
            { appareil.createInsecureRfcommSocketToServiceRecord(SPP) },
            // Repli nécessaire pour beaucoup de clones ELM327 bon marché.
            {
                appareil.javaClass.getMethod("createRfcommSocket", Int::class.javaPrimitiveType)
                    .invoke(appareil, 1) as BluetoothSocket
            },
        )
        var derniere: Exception? = null
        for (creer in tentatives) {
            try {
                val s = creer()
                s.connect()
                socket = s
                entree = s.inputStream
                sortie = s.outputStream
                return
            } catch (e: Exception) {
                derniere = e
            }
        }
        throw IOException("connexion Bluetooth impossible", derniere)
    }

    private fun initialiser(surEtat: (String) -> Unit) {
        envoyer("ATZ", 3000)       // reset
        envoyer("ATE0")            // pas d'écho
        envoyer("ATL0")            // pas de saut de ligne
        envoyer("ATS0")            // pas d'espaces
        envoyer("ATH0")            // pas d'en-têtes
        envoyer("ATAT1")           // délai adaptatif
        envoyer("ATSP0")           // protocole auto (la Fiesta utilise le CAN 500 kbit/s)
        surEtat("Recherche du protocole du véhicule…")
        val r = envoyer("0100", 10000)
        if (r.contains("UNABLE TO CONNECT") || r.contains("NO DATA") && !r.contains("41")) {
            throw IOException("le véhicule ne répond pas (contact mis ?)")
        }
    }

    private fun detecterPids(): Set<Int> {
        val res = mutableSetOf<Int>()
        res += ObdParser.pidsSupportes(envoyer("0100"), 0x00)
        if (0x20 in res) res += ObdParser.pidsSupportes(envoyer("0120"), 0x20)
        if (0x40 in res) res += ObdParser.pidsSupportes(envoyer("0140"), 0x40)
        return res
    }

    private fun boucle(capteurs: List<Capteur>, surMesure: (Capteur, Double?) -> Unit) {
        // Régime et vitesse à chaque tour, le reste (qui varie lentement) un tour sur 5.
        val rapides = capteurs.filter { it == Capteur.REGIME || it == Capteur.VITESSE }
        val lents = capteurs - rapides.toSet()
        var tour = 0
        while (actif) {
            val lot = if (tour % 5 == 0) rapides + lents else rapides
            for (c in lot) {
                if (!actif) return
                surMesure(c, ObdParser.decoder(c, envoyer(c.commande)))
            }
            tour++
            if (rapides.isEmpty()) Thread.sleep(500)
        }
    }

    /** Envoie une commande et lit jusqu'à l'invite '>' de l'ELM327. */
    private fun envoyer(cmd: String, delaiMs: Long = 2000): String {
        while (entree.available() > 0) entree.read()
        sortie.write("$cmd\r".toByteArray(Charsets.US_ASCII))
        sortie.flush()
        val sb = StringBuilder()
        val fin = System.currentTimeMillis() + delaiMs
        while (System.currentTimeMillis() < fin) {
            if (entree.available() > 0) {
                val c = entree.read()
                if (c < 0) throw IOException("connexion fermée")
                if (c.toChar() == '>') return sb.toString()
                sb.append(c.toChar())
            } else {
                Thread.sleep(5)
            }
        }
        return sb.toString()
    }

    private fun fermer() {
        try { socket?.close() } catch (_: IOException) {}
        socket = null
    }

    companion object {
        val SPP: UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")
    }
}
