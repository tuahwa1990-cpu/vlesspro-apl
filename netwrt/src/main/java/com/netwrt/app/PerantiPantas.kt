package com.netwrt.app

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import org.json.JSONObject

/** MAC rawak (privasi) apabila bit "locally administered" ditetapkan: digit kedua 2, 6, A atau E. */
fun macRawak(mac: String): Boolean = mac.length >= 2 && mac[1].lowercaseChar() in "26ae"

/** Nama paparan: nama sendiri, kemudian nama hos DHCP, kemudian "Tanpa nama". "-" dianggap kosong. */
fun namaPeranti(d: JSONObject): String {
    val n = d.optString("nama").trim().let { if (it == "-") "" else it }
    if (n.isNotEmpty()) return n
    val h = d.optString("host").trim()
    return if (h.isEmpty() || h == "*") t("tanpa_nama") else h
}

/** Alamat IPv4 telefon ini dalam rangkaian setempat, untuk elak tersekat diri sendiri. */
fun ipSendiri(): Set<String> = try {
    java.net.NetworkInterface.getNetworkInterfaces().toList().flatMap { it.inetAddresses.toList() }
        .filterIsInstance<java.net.Inet4Address>().filter { it.isSiteLocalAddress }.map { it.hostAddress ?: "" }.toSet()
} catch (_: Exception) { emptySet() }

private fun kunciP(set: (String, Int) -> Unit): Boolean { if (Sesi.buka()) return false; set(t("terkunci"), 3); return true }

/** Tetapkan nama dan/atau mod sekatan sambil mengekalkan jadual sedia ada. */
suspend fun setPeranti(d: JSONObject, nama: String, mod: Int): JSONObject =
    Api.skrip("dev.sh", "set", d.optString("mac"), nama.trim().ifBlank { "-" }, mod.toString(),
        d.optString("mula").ifBlank { "22:00" }, d.optString("tamat").ifBlank { "06:00" },
        d.optString("hari").ifBlank { "mon tue wed thu fri sat sun" })

/** Senarai peranti tersambung dengan nama sendiri, butang Namakan dan Sekat/Buka (dengan pengesahan). */
@Composable
fun PerantiPantas() {
    var l by remember { mutableStateOf<List<JSONObject>?>(null) }
    var msg by remember { mutableStateOf("") }
    var mj by remember { mutableStateOf(0) }
    var ubah by remember { mutableStateOf("") }
    var namaBaru by remember { mutableStateOf("") }
    var sahkan by remember { mutableStateOf<JSONObject?>(null) }
    val scope = rememberCoroutineScope()
    val sendiri = remember { ipSendiri() }
    suspend fun muat() {
        val j = Api.skrip("dev.sh", "list")
        if (j.optBoolean("ok")) l = j.a("peranti").objs().filter { it.optBoolean("online") || it.optInt("mod") != 0 }
            .sortedWith(compareBy({ !it.optBoolean("online") }, { namaPeranti(it).lowercase() }))
        else { msg = j.ralat(); mj = 2 }
    }
    LaunchedEffect(Unit) { muat() }
    val x = l
    if (x == null) { Sub(t("memuatkan")); return }
    if (x.isEmpty()) Sub(t("tiada_peranti"))
    x.forEach { d ->
        val mac = d.optString("mac"); val mod = d.optInt("mod"); val nm = namaPeranti(d)
        val diri = d.optString("ip").isNotEmpty() && d.optString("ip") in sendiri
        Column(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Teks((if (d.optBoolean("online")) "🟢 " else "⚪ ") + nm, 15, Tema.pal.teks, true, Modifier.weight(1f))
                Teks(d.optString("ip").ifBlank { "-" }, 14, Tema.pal.teks, true)
            }
            Sub(mac)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (diri) Cip(tx("Telefon ini", "This phone"), Tema.pal.ac)
                if (macRawak(mac) && nm == t("tanpa_nama")) Cip(tx("MAC rawak", "Random MAC"), Tema.pal.sub)
                if (mod == 1) Cip(tx("Disekat", "Blocked"), Tema.buruk)
                if (mod == 2) Cip(tx("Berjadual ", "Scheduled ") + d.optString("mula") + "–" + d.optString("tamat"), Tema.amaran)
            }
            if (ubah == mac) {
                Medan(namaBaru, { namaBaru = it.filter { c -> c.isLetterOrDigit() || c in " ._-" }.take(24) }, tx("Nama peranti", "Device name"))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Btn(t("simpan")) {
                        if (!kunciP { a, b -> msg = a; mj = b }) scope.launch {
                            val r = setPeranti(d, namaBaru, mod)
                            if (r.optBoolean("ok")) { ubah = ""; msg = t("disimpan"); mj = 1; muat() } else { msg = r.ralat(); mj = 2 }
                        }
                    }
                    Btn(tx("Batal", "Cancel"), sekunder = true) { ubah = "" }
                }
            } else Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Btn(tx("Namakan", "Rename"), sekunder = true) { ubah = mac; namaBaru = d.optString("nama").let { if (it == "-") "" else it } }
                if (mod == 0) Btn(tx("Sekat", "Block"), sekunder = true) { if (!kunciP { a, b -> msg = a; mj = b }) sahkan = d }
                else Btn(tx("Buka sekatan", "Unblock")) {
                    if (!kunciP { a, b -> msg = a; mj = b }) scope.launch {
                        val r = setPeranti(d, d.optString("nama"), 0)
                        if (r.optBoolean("ok")) { msg = tx("Sekatan dibuka: ", "Unblocked: ") + nm; mj = 1; muat() } else { msg = r.ralat(); mj = 2 }
                    }
                }
            }
        }
    }
    Mesej(msg, mj)
    sahkan?.let { d ->
        val nm = namaPeranti(d)
        val diri = d.optString("ip").isNotEmpty() && d.optString("ip") in sendiri
        Sahkan(tx("Sekat internet peranti?", "Block this device's internet?"),
            (if (diri) tx("AMARAN: ini telefon yang anda sedang guna. Anda akan hilang internet; panel modem masih boleh dibuka untuk buka sekatan.\n\n",
                "WARNING: this is the phone you are using. You will lose internet; the modem panel stays reachable to unblock.\n\n") else "") +
                nm + "\n" + d.optString("ip") + "  ·  " + d.optString("mac") + "\n\n" +
                tx("Peranti ini tidak boleh melayari internet sehingga sekatan dibuka.", "This device cannot use the internet until it is unblocked."),
            ya = {
                sahkan = null
                scope.launch {
                    val r = setPeranti(d, d.optString("nama"), 1)
                    if (r.optBoolean("ok")) { msg = tx("Disekat: ", "Blocked: ") + nm; mj = 1; muat() } else { msg = r.ralat(); mj = 2 }
                }
            },
            tidak = { sahkan = null })
    }
}
