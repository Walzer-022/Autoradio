package fr.fiesta.tableau

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.app.AlertDialog
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.view.WindowManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

class MainActivity : Activity() {

    private val jauges = mutableMapOf<Capteur, JaugeView>()
    private lateinit var etat: TextView
    private var source: SourceDonnees? = null
    private val prefs by lazy { getSharedPreferences("reglages", MODE_PRIVATE) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        setContentView(construireEcran())

        when (prefs.getString("source", null)) {
            "demo" -> lancer(SourceDemo())
            "obd" -> if (permissionOk()) reconnecterDernier() else demanderPermission()
            else -> etat.text = "Appuie sur « Adaptateur OBD » pour te connecter, ou « Démo » pour essayer."
        }
    }

    override fun onDestroy() {
        source?.arreter()
        super.onDestroy()
    }

    private fun construireEcran(): LinearLayout {
        val racine = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#0D1117"))
            setPadding(16, 8, 16, 8)
        }

        val barre = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        etat = TextView(this).apply {
            setTextColor(Color.parseColor("#9AA4AF"))
            textSize = 16f
        }
        barre.addView(etat, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
        barre.addView(bouton("Adaptateur OBD") { choisirAdaptateur() })
        barre.addView(bouton("Démo") { lancer(SourceDemo()); prefs.edit().putString("source", "demo").apply() })
        racine.addView(barre, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))

        // 2 rangées de 4 jauges, adaptées aux écrans larges d'autoradio (1024×600, 1280×720…).
        Capteur.values().toList().chunked(4).forEach { rangee ->
            val ligne = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            rangee.forEach { c ->
                val j = JaugeView(this, c)
                jauges[c] = j
                ligne.addView(j, LinearLayout.LayoutParams(0, MATCH_PARENT, 1f))
            }
            racine.addView(ligne, LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f))
        }
        return racine
    }

    private fun bouton(texte: String, action: () -> Unit) = Button(this).apply {
        text = texte
        isAllCaps = false
        setOnClickListener { action() }
    }

    private fun lancer(nouvelle: SourceDonnees) {
        source?.arreter()
        jauges.values.forEach { it.maj(null); it.invalidate() }
        source = nouvelle
        nouvelle.demarrer(
            surMesure = { c, v -> runOnUiThread { jauges[c]?.maj(v) } },
            surEtat = { msg -> runOnUiThread { etat.text = msg } },
        )
    }

    // ---- Bluetooth -------------------------------------------------------------------------

    private fun permissionOk() =
        Build.VERSION.SDK_INT < 31 ||
            checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED

    private fun demanderPermission() {
        if (Build.VERSION.SDK_INT >= 31) {
            requestPermissions(arrayOf(Manifest.permission.BLUETOOTH_CONNECT), REQ_BT)
        }
    }

    override fun onRequestPermissionsResult(code: Int, perms: Array<out String>, res: IntArray) {
        if (code == REQ_BT && res.firstOrNull() == PackageManager.PERMISSION_GRANTED) {
            if (prefs.getString("adresse", null) != null) reconnecterDernier() else choisirAdaptateur()
        } else if (code == REQ_BT) {
            etat.text = "Permission Bluetooth refusée."
        }
    }

    @SuppressLint("MissingPermission")
    private fun reconnecterDernier() {
        val adresse = prefs.getString("adresse", null) ?: return choisirAdaptateur()
        val bt = BluetoothAdapter.getDefaultAdapter() ?: return
        lancer(SourceObd(bt.getRemoteDevice(adresse)))
    }

    @SuppressLint("MissingPermission")
    private fun choisirAdaptateur() {
        if (!permissionOk()) return demanderPermission()
        val bt = BluetoothAdapter.getDefaultAdapter()
        if (bt == null) { etat.text = "Pas de Bluetooth sur cet appareil."; return }
        if (!bt.isEnabled) { etat.text = "Active le Bluetooth de l'autoradio puis réessaie."; return }

        // Les adaptateurs OBD apparaissent souvent sous « OBDII », « OBD2 », « V-LINK », « Vgate »…
        val appaires: List<BluetoothDevice> = bt.bondedDevices.sortedByDescending {
            val n = (it.name ?: "").uppercase()
            n.contains("OBD") || n.contains("ELM") || n.contains("LINK") || n.contains("VGATE")
        }
        if (appaires.isEmpty()) {
            AlertDialog.Builder(this)
                .setTitle("Aucun appareil appairé")
                .setMessage("Branche l'adaptateur OBD2 sous le volant, mets le contact, puis appaire-le dans " +
                    "les réglages Bluetooth de l'autoradio (code 1234 ou 0000). Reviens ensuite ici.")
                .setPositiveButton("OK", null).show()
            return
        }
        AlertDialog.Builder(this)
            .setTitle("Choisir l'adaptateur OBD2")
            .setItems(appaires.map { "${it.name ?: "?"}  (${it.address})" }.toTypedArray()) { _, i ->
                val d = appaires[i]
                prefs.edit().putString("source", "obd").putString("adresse", d.address).apply()
                lancer(SourceObd(d))
            }
            .show()
    }

    companion object { private const val REQ_BT = 1 }
}
