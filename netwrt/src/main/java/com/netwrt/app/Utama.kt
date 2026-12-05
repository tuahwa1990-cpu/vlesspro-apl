package com.netwrt.app

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.foundation.layout.RowScope
import org.json.JSONObject

private val OP = mapOf("50212" to "Maxis", "50213" to "Celcom", "50219" to "Celcom", "50216" to "DiGi", "50218" to "U Mobile")

private class Kualiti(val kunci: String, val warna: Color, val pct: Float)

private fun kualiti(rsrp: Int?, sinr: Int?): Kualiti {
    if (rsrp == null || rsrp >= 0 || rsrp < -140) return Kualiti("q_tiada", Tema.pal.sub, 0f)
    val p = ((rsrp + 125f) / 55f).coerceIn(0f, 1f)
    var k = "q_sangat_lemah"; var c = Tema.buruk
    if (rsrp >= -80) { k = "q_cemerlang"; c = Tema.ok }
    else if (rsrp >= -90) { k = "q_baik"; c = Tema.ok }
    else if (rsrp >= -100) { k = "q_sederhana"; c = Tema.amaran }
    else if (rsrp >= -110) { k = "q_lemah"; c = Tema.amaran }
    if (sinr != null && sinr < 0 && rsrp >= -100) { k = "q_hingar"; c = Tema.amaran }
    return Kualiti(k, c, p)
}

private fun sah(v: Int?) = v != null && v != -255 && v != 0 && v > -200

@Composable
fun Utama() {
    var d by remember { mutableStateOf<JSONObject?>(null) }
    var ralat by remember { mutableStateOf("") }
    val sc = rememberCoroutineScope()
    val dl = remember { mutableStateListOf<Float>() }
    val ul = remember { mutableStateListOf<Float>() }
    var lastT by remember { mutableStateOf(0L) }
    var lastRx by remember { mutableStateOf(0.0) }
    var lastTx by remember { mutableStateOf(0.0) }
    var lastDev by remember { mutableStateOf("") }
    var cpuT by remember { mutableStateOf(0.0) }
    var cpuI by remember { mutableStateOf(0.0) }
    var cpu by remember { mutableStateOf(-1f) }
    var baseRx by remember { mutableStateOf(-1.0) }
    var baseTx by remember { mutableStateOf(0.0) }
    var papan by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        while (true) {
            val r = Api.skrip("apl.sh", "status", saat = 20)
            if (r.optBoolean("ok", true) && r.has("sys")) {
                ralat = ""
                d = r
                Sesi.lesen = r.o("lic").optString("state", "")
                Sesi.versi = r.optString("ver", "")
                val w = r.o("wan"); val s = r.o("sys"); val now = r.optLong("t")
                val rx = w.optDouble("rx"); val tx = w.optDouble("tx"); val dev = w.optString("dev")
                if (lastT > 0 && now > lastT && dev == lastDev) {
                    val dt = (now - lastT).toDouble()
                    dl.add(maxOf(0.0, (rx - lastRx) * 8 / dt / 1e6).toFloat()); ul.add(maxOf(0.0, (tx - lastTx) * 8 / dt / 1e6).toFloat())
                    while (dl.size > 60) { dl.removeAt(0); ul.removeAt(0) }
                }
                if (baseRx < 0 || dev != lastDev) { baseRx = rx; baseTx = tx }
                lastT = now; lastRx = rx; lastTx = tx; lastDev = dev
                val ct = s.optDouble("cpu_tot"); val ci = s.optDouble("cpu_idle")
                if (cpuT > 0 && ct > cpuT) cpu = (100 * (1 - (ci - cpuI) / (ct - cpuT))).toFloat()
                cpuT = ct; cpuI = ci
            } else {
                ralat = r.ralat()
                if (r.optBoolean("auth")) { Sesi.masuk = false }
            }
            delay(3000)
        }
    }

    val x = d
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(bottom = 12.dp)) {
        if (x == null) {
            Kad { Teks(t("memuatkan"), 15); if (ralat.isNotBlank()) Mesej(ralat, 2) }
            return@Column
        }
        val lic = x.o("lic"); val w = x.o("wan"); val s = x.o("sys")
        val cell = x.o("cell"); val ca = x.o("ca"); val band = x.o("band"); val sig = x.o("sig")
        val sa = cell.a("sa_info").objs().firstOrNull() ?: cell.a("lte_info").objs().firstOrNull()
        val sg = sig.a("nr_info").objs().firstOrNull() ?: sig.a("lte_info").objs().firstOrNull() ?: JSONObject()
        val rsrp = if (sa != null) sa.ni("rsrp") else sg.ni("rsrp")
        val sinr = if (sa != null) sa.ni("sinr") else sg.ni("snr")
        val q = kualiti(rsrp, sinr)
        val plmn = sa?.opt("plmn")?.toString() ?: ""
        val pg = w.optString("ping").toDoubleOrNull()
        val kes = kiraKesihatan(w.optBoolean("up"), pg, rsrp, sinr, s.optDouble("temp").let { if (it.isNaN()) 0.0 else it }, cpu, if (s.optDouble("mem_total") > 0) 100 * (1 - s.optDouble("mem_avail") / s.optDouble("mem_total")) else 0.0)

        Hero {
            Teks(t("tajuk_utama"), 26, Tema.pal.teks, true)
            Sub(s.optString("model") + "  ·  NetWrt " + x.optString("ver"))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Cip(if (w.optBoolean("up")) t("online") else t("offline"), if (w.optBoolean("up")) Tema.ok else Tema.buruk) { papan = "online" }
                Cip(if (plmn.isNotEmpty()) (OP[plmn] ?: "PLMN $plmn") else t("operator") + " -", if (plmn.isNotEmpty()) Tema.ok else Tema.pal.sub) { papan = "isyarat" }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Cip(if (pg == null) t("ping_gagal") else "Ping %.0f ms".format(pg), if (pg == null) Tema.buruk else if (pg < 80) Tema.ok else Tema.amaran) { papan = "ping" }
                val st = lic.optString("state")
                val h = lic.optLong("left") / 3600
                when (st) {
                    "licensed" -> Cip(if (lic.optString("exp", "0") != "0") t("berlesen_hingga") + " " + tarikhLesen(lic.optString("exp")) else t("berlesen_hidup"), Tema.ok) { papan = "lesen" }
                    "trial" -> Cip(t("percubaan") + " " + (h / 24) + " " + t("hari") + " " + (h % 24) + " " + t("jam"), Tema.amaran) { papan = "lesen" }
                    else -> Cip(t("asas"), Tema.buruk) { papan = "lesen" }
                }
            }
        }

        Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val up = s.optLong("up"); val tp0 = s.optDouble("temp")
            Jubin("🏓", if (pg == null) "-" else "%.0f ms".format(pg), "Ping", Color(0xFF34D399), Modifier.weight(1f)) { papan = "ping" }
            Jubin("🌡️", if (tp0 > 0) "%.0f°C".format(tp0) else "-", t("suhu"), Color(0xFFFB923C), Modifier.weight(1f)) { papan = "suhu" }
            Jubin("👥", x.a("clients").length().toString(), t("peranti"), Color(0xFF38BDF8), Modifier.weight(1f)) { papan = "peranti" }
            Jubin("⏱️", if (up >= 86400) "${up / 86400} " + (if (up / 86400 == 1L && Bhs.kod == "en") "day" else t("hari")) else "${up / 3600} " + t("jam"), t("masa_hidup"), Color(0xFFA78BFA), Modifier.weight(1f)) { papan = "hidup" }
        }
        Kad(tx("Kesihatan rangkaian", "Network health"), ikon = "💚", klik = { papan = "kesihatan" }) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Gelang(kes.skor / 100f, kes.skor.toString(), "/100", if (kes.skor >= 85) Tema.ok else if (kes.skor >= 60) Tema.amaran else Tema.buruk, 112)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Teks(labelKesihatan(kes.skor), 17, if (kes.skor >= 85) Tema.ok else if (kes.skor >= 60) Tema.amaran else Tema.buruk, true)
                    if (kes.sebab.isEmpty()) Sub(tx("Semua baik. Tiada tindakan diperlukan.", "All good. No action needed.")) else kes.sebab.take(2).forEach { Sub("• " + it.second) }
                }
            }
        }
        Sub(t("u_hint"), Modifier.padding(horizontal = 18.dp))
        Kad(t("isyarat"), ikon = "📶", klik = { papan = "isyarat" }) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Gelang(q.pct, if (rsrp != null && rsrp < 0) rsrp.toString() else "-", "RSRP dBm", q.warna)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Teks(t(q.kunci), 18, q.warna, true)
                    Sub((cell.optString("serving_rat").ifBlank { "-" }) + if (plmn.isNotEmpty()) "  |  PLMN $plmn" else "")
                    val pcc = ca.a("nr_pcc_info").objs()
                    val scc = ca.a("nr_scc_info").objs()
                    pcc.forEach { Cip("n" + it.opt("nr_pcc_band") + " PCC", Tema.pal.ac) }
                    scc.forEach { Cip("n" + it.opt("nr_scc_band") + " SCC", Tema.pal.sub) }
                    if (pcc.isEmpty() && band.has("lte_band")) Cip("B" + band.optString("lte_band"), Tema.pal.ac)
                }
            }
            Kv(listOf(
                "RSRP" to (rsrp?.toString() ?: "-"), "SINR" to (sinr?.toString() ?: "-"),
                "RSRQ" to ((if (sa != null) sa.ni("rsrq") else sg.ni("rsrq"))?.toString() ?: "-"), "RSSI" to ((if (sa != null) sa.ni("rssi") else sg.ni("rssi"))?.toString() ?: "-"),
                "PCI" to (sa?.opt("pci")?.toString() ?: "-"), "ARFCN" to (sa?.opt("nr_arfcn")?.toString() ?: "-"),
                "TAC" to (sa?.opt("tac")?.toString() ?: "-"), "CQI" to (if (band.has("nr_cqi")) band.opt("nr_cqi").toString() else "-")
            ))
        }

        Kad(t("trafik"), ikon = "🚀", klik = { papan = "trafik" }) {
            val ld = dl.lastOrNull(); val lu = ul.lastOrNull()
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) { Teks("%.1f".format(ld ?: 0f), 28, Color(0xFF38D6FF), true); Sub("Mbps " + t("turun")) }
                Column(horizontalAlignment = Alignment.CenterHorizontally) { Teks("%.1f".format(lu ?: 0f), 28, Color(0xFF8B7BFF), true); Sub("Mbps " + t("naik")) }
            }
            Garis(listOf(dl.toList(), ul.toList()), listOf(Color(0xFF38D6FF), Color(0xFF8B7BFF)), 90, min = 0f)
            Baris(t("jumlah"), t("turun") + " " + saizB(w.optDouble("rx") - maxOf(baseRx, 0.0)) + " | " + t("naik") + " " + saizB(w.optDouble("tx") - baseTx))
            Baris("IP WAN", w.optString("ip").ifBlank { "-" })
        }

        Kad(t("sistem"), ikon = "🖥️", klik = { papan = "sistem" }) {
            val mu = if (s.optDouble("mem_total") > 0) (100 * (1 - s.optDouble("mem_avail") / s.optDouble("mem_total"))).toFloat() else 0f
            val tp = s.optDouble("temp").toFloat()
            Baris("CPU", if (cpu >= 0) "%.0f%%".format(cpu) else "-"); Bar(maxOf(cpu, 0f) / 100f, cpu > 85)
            Baris("RAM", "%.0f%%  (%s / %s)".format(mu, saizB((s.optDouble("mem_total") - s.optDouble("mem_avail")) * 1024), saizB(s.optDouble("mem_total") * 1024))); Bar(mu / 100f, mu > 90)
            Baris(t("suhu"), if (tp > 0) "%.0f °C".format(tp) else "-"); Bar(tp / 90f, tp > 70)
            Baris(t("masa_hidup"), masaHidup(s.optLong("up")))
            Baris(t("beban_sambungan"), s.optString("load") + " / " + s.optInt("conn"))
        }

        Kad(t("antena"), ikon = "📡", klik = { papan = "antena" }) {
            if (!Sesi.buka()) Kunci() else {
                val cc = sg.a("nr_cc_info").objs().firstOrNull()
                if (cc == null) Sub(t("tiada_antena")) else {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                        for (i in 0..3) {
                            var v = cc.ni("ssb_rsrp_rx$i"); if (!sah(v) || (v ?: 0) >= 0) v = cc.ni("rssi_rx$i")
                            val ok = sah(v) && (v ?: 0) < 0
                            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Teks(if (ok) v.toString() else "-", 15, Tema.pal.teks, true)
                                Sub("RX$i")
                                Spacer(Modifier.height(1.dp))
                                androidx.compose.foundation.layout.Box(Modifier.size(width = 40.dp, height = 8.dp)) { Bar(if (ok) ((v ?: -125) + 125f) / 55f else 0.05f) }
                            }
                        }
                    }
                }
            }
        }

        Kad(t("sel_berhampiran"), ikon = "🗼", klik = { papan = "sel" }) {
            if (!Sesi.buka()) Kunci() else {
                val nb = (cell.a("sa_info").objs().ifEmpty { cell.a("lte_info").objs() })
                if (nb.isEmpty()) Sub(t("tiada_data"))
                nb.forEachIndexed { i, c ->
                    Baris("PCI " + c.opt("pci") + (if (i == 0) " (" + t("bersambung") + ")" else ""), "ARFCN " + (c.opt("nr_arfcn") ?: c.opt("earfcn")) + "  RSRP " + c.opt("rsrp") + "  SINR " + c.opt("sinr"))
                }
            }
        }

        Kad("Carrier Aggregation", ikon = "🔗", klik = { papan = "ca" }) {
            if (!Sesi.buka()) Kunci() else {
                val pcc = ca.a("nr_pcc_info").objs(); val scc = ca.a("nr_scc_info").objs()
                if (pcc.isEmpty() && scc.isEmpty()) Sub(t("tiada_ca"))
                pcc.forEach { Baris("PCC  n" + it.opt("nr_pcc_band"), "PCI " + it.opt("nr_pcc_pci") + "  ARFCN " + it.opt("nr_pcc_arfcn")) }
                scc.forEachIndexed { i, it -> Baris("SCC" + (i + 1) + "  n" + it.opt("nr_scc_band"), "PCI " + it.opt("nr_scc_pci") + "  ARFCN " + it.opt("nr_scc_arfcn")) }
            }
        }

        Kad(t("peranti_sambung") + " (" + x.a("clients").length() + ")", ikon = "📱", klik = { papan = "peranti" }) {
            if (!Sesi.buka()) Kunci() else {
                val cl = x.a("clients").objs()
                if (cl.isEmpty()) Sub(t("tiada_peranti"))
                cl.forEach { Baris(it.optString("name").let { n -> if (n == "*") t("tanpa_nama") else n }, it.optString("ip")) }
            }
        }
        Kad {
            var tanya by remember { mutableStateOf("") }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Btn(t("mula_semula_wan"), sekunder = true, mod = Modifier.weight(1f)) { tanya = "wan" }
                Btn(t("reboot_modem"), sekunder = true, mod = Modifier.weight(1f)) { tanya = "reboot" }
            }
            if (tanya.isNotEmpty()) Sahkan(t(if (tanya == "wan") "mula_semula_wan" else "reboot_modem"), t(if (tanya == "wan") "wan_tanya" else "reboot_tanya"), {
                val q = tanya; tanya = ""; if (Sesi.buka()) sc.launch { Api.skrip("apl.sh", "act", q) }
            }, { tanya = "" })
        }

        if (papan.isNotEmpty()) {
            val up = s.optLong("up"); val tp = s.optDouble("temp"); val now = x.optLong("t")
            val mu = if (s.optDouble("mem_total") > 0) (100 * (1 - s.optDouble("mem_avail") / s.optDouble("mem_total"))) else 0.0
            val cc = sg.a("nr_cc_info").objs().firstOrNull()
            val pcc = ca.a("nr_pcc_info").objs(); val scc = ca.a("nr_scc_info").objs()
            val nb = (cell.a("sa_info").objs().ifEmpty { cell.a("lte_info").objs() })
            val tajuk: String; val nota: String; val baris = ArrayList<Pair<String, String>>()
            when (papan) {
                "ping" -> { tajuk = "🏓 Ping"; nota = t("u_ping_n")
                    baris.add("Ping" to (if (pg == null) t("ping_gagal") else "%.0f ms".format(pg)))
                    if (pg != null) baris.add(t("u_keadaan") to t(if (pg < 50) "u_cemerlang" else if (pg < 80) "u_baik" else "u_perlahan"))
                    baris.add("WAN" to w.optString("dev").ifBlank { "-" }); baris.add("IP WAN" to w.optString("ip").ifBlank { "-" }) }
                "online" -> { tajuk = "🌐 " + (if (w.optBoolean("up")) t("online") else t("offline")); nota = t("u_online_n")
                    baris.add(t("u_keadaan") to (if (w.optBoolean("up")) t("online") else t("offline"))); baris.add("WAN" to w.optString("dev").ifBlank { "-" }); baris.add("IP WAN" to w.optString("ip").ifBlank { "-" })
                    baris.add("Ping" to (if (pg == null) "-" else "%.0f ms".format(pg))) }
                "suhu" -> { tajuk = "🌡️ " + t("suhu"); nota = t("u_suhu_n")
                    baris.add(t("suhu") to (if (tp > 0) "%.0f °C".format(tp) else "-"))
                    if (tp > 0) baris.add(t("u_keadaan") to t(if (tp < 70) "u_normal" else if (tp < 85) "u_hangat" else "u_panas"))
                    baris.add("CPU" to (if (cpu >= 0) "%.0f%%".format(cpu) else "-")); baris.add("RAM" to "%.0f%%".format(mu)) }
                "peranti" -> { tajuk = "👥 " + t("peranti_sambung"); nota = t("u_peranti_n") }
                "hidup" -> { tajuk = "⏱️ " + t("masa_hidup"); nota = t("u_hidup_n")
                    baris.add(t("masa_hidup") to masaHidup(up)); if (now > up) baris.add(t("u_dihidupkan") to tarikh(now - up))
                    baris.add(t("beban_sambungan") to (s.optString("load") + " / " + s.optInt("conn"))); baris.add("NetWrt" to x.optString("ver")) }
                "isyarat" -> { tajuk = "📶 " + t("isyarat"); nota = t("u_isyarat_n")
                    baris.add("RSRP" to (rsrp?.toString() ?: "-")); baris.add("SINR" to (sinr?.toString() ?: "-"))
                    baris.add("RSRQ" to ((if (sa != null) sa.ni("rsrq") else sg.ni("rsrq"))?.toString() ?: "-")); baris.add("RSSI" to ((if (sa != null) sa.ni("rssi") else sg.ni("rssi"))?.toString() ?: "-"))
                    baris.add(t("u_keadaan") to t(q.kunci)); baris.add("RAT" to cell.optString("serving_rat").ifBlank { "-" }); baris.add("PLMN" to (if (plmn.isNotEmpty()) (OP[plmn] ?: plmn) else "-"))
                    baris.add("PCI" to (sa?.opt("pci")?.toString() ?: "-")); baris.add("ARFCN" to (sa?.opt("nr_arfcn")?.toString() ?: "-")); baris.add("TAC" to (sa?.opt("tac")?.toString() ?: "-")) }
                "trafik" -> { tajuk = "🚀 " + t("trafik"); nota = t("u_trafik_n")
                    baris.add(t("turun") + " (" + t("u_semasa") + ")" to "%.1f Mbps".format(dl.lastOrNull() ?: 0f)); baris.add(t("naik") + " (" + t("u_semasa") + ")" to "%.1f Mbps".format(ul.lastOrNull() ?: 0f))
                    baris.add(t("turun") + " (" + t("u_puncak") + ")" to "%.1f Mbps".format(dl.maxOrNull() ?: 0f)); baris.add(t("naik") + " (" + t("u_puncak") + ")" to "%.1f Mbps".format(ul.maxOrNull() ?: 0f))
                    baris.add(t("jumlah") to (t("turun") + " " + saizB(w.optDouble("rx") - maxOf(baseRx, 0.0)) + " | " + t("naik") + " " + saizB(w.optDouble("tx") - baseTx)))
                    baris.add("WAN" to w.optString("dev").ifBlank { "-" }); baris.add("IP WAN" to w.optString("ip").ifBlank { "-" }) }
                "sistem" -> { tajuk = "🖥️ " + t("sistem"); nota = t("u_sistem_n")
                    baris.add("CPU" to (if (cpu >= 0) "%.0f%%".format(cpu) else "-"))
                    baris.add("RAM" to "%.0f%%  (%s / %s)".format(mu, saizB((s.optDouble("mem_total") - s.optDouble("mem_avail")) * 1024), saizB(s.optDouble("mem_total") * 1024)))
                    baris.add(t("suhu") to (if (tp > 0) "%.0f °C".format(tp) else "-")); baris.add(t("masa_hidup") to masaHidup(up))
                    baris.add(t("beban_sambungan") to (s.optString("load") + " / " + s.optInt("conn"))); baris.add("Model" to s.optString("model")) }
                "antena" -> { tajuk = "📡 " + t("antena"); nota = t("u_antena_n")
                    for (i in 0..3) { var v = cc?.ni("ssb_rsrp_rx$i"); if (!sah(v) || (v ?: 0) >= 0) v = cc?.ni("rssi_rx$i"); baris.add("RX$i" to (if (sah(v) && (v ?: 0) < 0) "$v dBm" else "-")) } }
                "sel" -> { tajuk = "🗼 " + t("sel_berhampiran"); nota = t("u_sel_n")
                    nb.forEachIndexed { i, c -> baris.add("PCI " + c.opt("pci") + (if (i == 0) " (" + t("bersambung") + ")" else "") to ("ARFCN " + (c.opt("nr_arfcn") ?: c.opt("earfcn")) + "  RSRP " + c.opt("rsrp") + "  SINR " + c.opt("sinr"))) } }
                "ca" -> { tajuk = "🔗 Carrier Aggregation"; nota = t("u_ca_n")
                    pcc.forEach { baris.add("PCC  n" + it.opt("nr_pcc_band") to ("PCI " + it.opt("nr_pcc_pci") + "  ARFCN " + it.opt("nr_pcc_arfcn"))) }
                    scc.forEachIndexed { i, it -> baris.add("SCC" + (i + 1) + "  n" + it.opt("nr_scc_band") to ("PCI " + it.opt("nr_scc_pci") + "  ARFCN " + it.opt("nr_scc_arfcn"))) } }
                "kesihatan" -> { tajuk = "💚 " + tx("Kesihatan rangkaian", "Network health")
                    nota = tx("Skor bermula 100 dan ditolak mengikut ping, isyarat, suhu dan beban modem.", "The score starts at 100 and loses points for ping, signal, temperature and modem load.") + (if (kes.sebab.isEmpty()) "\n\n" + tx("Semua baik. Tiada tindakan diperlukan.", "All good. No action needed.") else "\n\n" + kes.sebab.joinToString("\n\n") { "• (-" + it.first + ") " + it.second })
                    baris.add(tx("Skor", "Score") to (kes.skor.toString() + "/100 (" + labelKesihatan(kes.skor) + ")")) }
                "lesen" -> { tajuk = "🔑 " + t("lesen"); nota = t("u_lesen_n")
                    baris.add(t("u_keadaan") to lic.optString("state").ifBlank { "-" }); if (lic.optString("exp", "0") != "0") baris.add("Exp" to lic.optString("exp"))
                    if (lic.optLong("left") > 0) baris.add(t("masa_hidup") to masaHidup(lic.optLong("left"))) }
                else -> { tajuk = ""; nota = "" }
            }
            val kunciPerlu = (papan == "peranti" || papan == "antena" || papan == "sel" || papan == "ca") && !Sesi.buka()
            androidx.compose.material3.AlertDialog(
                onDismissRequest = { papan = "" },
                containerColor = Tema.pal.kad,
                title = { Teks(tajuk, 17, Tema.pal.teks, true) },
                text = {
                    Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Sub(nota)
                        if (kunciPerlu) Kunci() else {
                            baris.forEach { (a, b) -> Baris(a, b) }
                            if (papan == "peranti") {
                                val cl = x.a("clients").objs()
                                if (cl.isEmpty()) Sub(t("tiada_peranti"))
                                cl.forEach { Baris(it.optString("name").let { n -> if (n == "*") t("tanpa_nama") else n }, it.optString("ip")); Sub(it.optString("mac")) }
                            }
                            if (baris.isEmpty() && papan != "peranti") Sub(t("tiada_data"))
                        }
                    }
                },
                confirmButton = { androidx.compose.material3.TextButton(onClick = { papan = "" }) { Teks(t("tutup"), 14, Tema.pal.ac, true) } }
            )
        }
        if (ralat.isNotBlank()) Kad { Mesej(ralat, 2) }
    }
}
