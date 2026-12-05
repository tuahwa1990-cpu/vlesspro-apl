package com.netwrt.app

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.rememberScrollState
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

/** Jenis sambungan peranti dari modem: 24, 5, t24, t5, lan, wifi. */
fun namaSambung(j: String): String? = when (j) {
    "24" -> "📶 Wi-Fi 2.4GHz"; "5" -> "📶 Wi-Fi 5GHz"; "6" -> "📶 Wi-Fi 6GHz"
    "t24", "t5", "t6", "t" -> "🎫 " + tx("Wi-Fi Tetamu", "Guest Wi-Fi") + (if (j == "t24") " 2.4GHz" else if (j == "t5") " 5GHz" else "")
    "lan" -> "🔌 " + tx("Kabel LAN", "LAN cable"); "wifi" -> "📶 Wi-Fi"
    else -> null
}

fun namaKump(k: String): String = when (k) { "k" -> tx("Keluarga", "Family"); "t" -> tx("Tetamu", "Guest"); "b" -> tx("Baharu", "New"); else -> tx("Lain-lain", "Others") }
fun urutKump(k: String): Int = when (k) { "k" -> 0; "t" -> 1; "b" -> 2; else -> 3 }

/** Kad mod Keluarga sahaja: hanya Keluarga dan Tetamu mendapat internet. */
@Composable
fun KadKeluarga(aktif: Boolean, senarai: List<JSONObject>, siap: () -> Unit) {
    var msg by remember { mutableStateOf("") }
    var mj by remember { mutableStateOf(0) }
    var tanya by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    Kad(tx("Mod Keluarga sahaja", "Family-only mode"), ikon = "👨‍👩‍👧") {
        Sub(tx("Apabila dihidupkan, hanya peranti dalam kumpulan Keluarga dan Tetamu mendapat internet. Peranti baharu disekat sehingga anda luluskan. Panel dan apl modem tetap boleh dibuka.",
            "When on, only devices in the Family and Guest groups get internet. New devices are blocked until you approve them. The modem panel and app stay reachable."))
        Baris(tx("Status", "Status"), if (aktif) tx("Hidup", "On") else tx("Mati", "Off"), if (aktif) Tema.ok else Tema.pal.sub)
        if (aktif) Btn(tx("Matikan", "Turn off"), sekunder = true) {
            scope.launch { val r = Api.skrip("dev.sh", "kel", "off"); if (r.optBoolean("ok")) { msg = tx("Dimatikan.", "Turned off."); mj = 1; siap() } else { msg = r.ralat(); mj = 2 } }
        } else Btn(tx("Hidupkan", "Turn on")) { if (!Sesi.buka()) { msg = t("terkunci"); mj = 3 } else tanya = true }
        Mesej(msg, mj)
    }
    if (tanya) Sahkan(tx("Hidupkan mod Keluarga sahaja?", "Turn on Family-only mode?"),
        tx("Peranti yang bukan Keluarga atau Tetamu akan hilang internet serta-merta. Telefon ini mesti berada dalam kumpulan Keluarga.",
            "Devices that are not Family or Guest will lose internet immediately. This phone must be in the Family group."),
        ya = {
            tanya = false
            scope.launch {
                val ips = ipSendiri(); val ip = senarai.firstOrNull { it.optString("ip") in ips }?.optString("ip") ?: ips.firstOrNull() ?: ""
                val r = Api.skrip("dev.sh", "kel", "on", ip)
                if (r.optBoolean("ok")) { msg = tx("Mod Keluarga sahaja dihidupkan.", "Family-only mode turned on."); mj = 1; siap() } else { msg = r.ralat(); mj = 2 }
            }
        }, tidak = { tanya = false })
}

/** Senarai peranti tersambung dengan nama sendiri, butang Namakan dan Sekat/Buka (dengan pengesahan). */
@Composable
fun PerantiPantas() {
    var l by remember { mutableStateOf<List<JSONObject>?>(null) }
    var msg by remember { mutableStateOf("") }
    var mj by remember { mutableStateOf(0) }
    var ubah by remember { mutableStateOf("") }
    var namaBaru by remember { mutableStateOf("") }
    var sahkan by remember { mutableStateOf<JSONObject?>(null) }
    var sahkan2 by remember { mutableStateOf<JSONObject?>(null) }
    var kel by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val sendiri = remember { ipSendiri() }
    suspend fun muat() {
        val j = Api.skrip("dev.sh", "list")
        if (j.optBoolean("ok")) { kel = j.optBoolean("kel"); l = j.a("peranti").objs().filter { it.optBoolean("online") || it.optInt("mod") != 0 || it.optString("kump") == "k" }
            .sortedWith(compareBy({ urutKump(it.optString("kump")) }, { !it.optBoolean("online") }, { namaPeranti(it).lowercase() })) }
        else { msg = j.ralat(); mj = 2 }
    }
    LaunchedEffect(Unit) { muat() }
    val x = l
    if (x == null) { Sub(t("memuatkan")); return }
    if (x.isEmpty()) Sub(t("tiada_peranti"))
    KadKeluarga(kel, x) { scope.launch { muat() } }
    var kumpLalu = "?"
    x.forEach { d ->
        val mac = d.optString("mac"); val mod = d.optInt("mod"); val nm = namaPeranti(d); val kp = d.optString("kump")
        val kg = if (kp == "k" || kp == "t" || kp == "b") kp else ""
        if (kg != kumpLalu) { kumpLalu = kg; Teks(namaKump(kg) + "  (" + x.count { val a = it.optString("kump"); (if (a == "k" || a == "t" || a == "b") a else "") == kg } + ")", 16, Tema.pal.ac, true, Modifier.padding(top = 10.dp)) }
        val diri = d.optString("ip").isNotEmpty() && d.optString("ip") in sendiri
        Column(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Teks((if (d.optBoolean("online")) "🟢 " else "⚪ ") + nm, 15, Tema.pal.teks, true, Modifier.weight(1f))
                Teks(d.optString("ip").ifBlank { "-" }, 14, Tema.pal.teks, true)
            }
            Sub(mac)
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                namaSambung(d.optString("sambung"))?.let { Cip(it, if (d.optString("sambung").startsWith("t")) Tema.amaran else Tema.pal.ac2) }
                if (diri) Cip(tx("Telefon ini", "This phone"), Tema.pal.ac)
                if (macRawak(mac) && nm == t("tanpa_nama")) Cip(tx("MAC rawak", "Random MAC"), Tema.pal.sub)
                if (mod == 1) Cip(tx("Disekat", "Blocked"), Tema.buruk)
                if (mod == 2) Cip(tx("Berjadual ", "Scheduled ") + d.optString("mula") + "–" + d.optString("tamat"), Tema.amaran)
            }
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (kp == "b") {
                    Cip("✓ " + tx("Luluskan: Keluarga", "Approve: Family"), Tema.ok) { if (!kunciP { a, b -> msg = a; mj = b }) scope.launch { val r = Api.skrip("dev.sh", "kump", mac, "k"); if (r.optBoolean("ok")) muat() else { msg = r.ralat(); mj = 2 } } }
                    Cip("✓ " + tx("Tetamu", "Guest"), Tema.pal.ac2) { if (!kunciP { a, b -> msg = a; mj = b }) scope.launch { val r = Api.skrip("dev.sh", "kump", mac, "t"); if (r.optBoolean("ok")) muat() else { msg = r.ralat(); mj = 2 } } }
                } else listOf("k", "t", "l").forEach { g ->
                    val pilih = (g == "l" && kp != "k" && kp != "t") || g == kp
                    Cip((if (pilih) "● " else "") + namaKump(if (g == "l") "" else g), if (pilih) Tema.pal.ac else Tema.pal.sub) {
                        if (!pilih && !kunciP { a, b -> msg = a; mj = b }) scope.launch { val r = Api.skrip("dev.sh", "kump", mac, g); if (r.optBoolean("ok")) muat() else { msg = r.ralat(); mj = 2 } }
                    }
                }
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
                if (d.optString("kump") == "k") { sahkan2 = d; return@Sahkan }
                scope.launch {
                    val r = setPeranti(d, d.optString("nama"), 1)
                    if (r.optBoolean("ok")) { msg = tx("Disekat: ", "Blocked: ") + nm; mj = 1; muat() } else { msg = r.ralat(); mj = 2 }
                }
            },
            tidak = { sahkan = null })
    }
    sahkan2?.let { d ->
        Sahkan(tx("Peranti Keluarga", "Family device"), tx("Peranti ini dalam kumpulan Keluarga. Anda pasti mahu menyekatnya?", "This device is in the Family group. Are you sure you want to block it?") + "\n\n" + namaPeranti(d),
            ya = {
                sahkan2 = null
                scope.launch { val r = setPeranti(d, d.optString("nama"), 1); if (r.optBoolean("ok")) { msg = tx("Disekat: ", "Blocked: ") + namaPeranti(d); mj = 1; muat() } else { msg = r.ralat(); mj = 2 } }
            }, tidak = { sahkan2 = null })
    }
}
