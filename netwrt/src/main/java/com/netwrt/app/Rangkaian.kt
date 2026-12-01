package com.netwrt.app

import androidx.compose.animation.core.animateFloat
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.shape.CircleShape
import org.json.JSONObject
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.background
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.horizontalScroll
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
import org.json.JSONArray

private fun masaSah(s: String) = Regex("^([01][0-9]|2[0-3]):[0-5][0-9]$").matches(s)

@Composable
fun Rangkaian() {
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(bottom = 12.dp)) {
        Hero { Teks("🌐 " + t("alat_rangkaian"), 24, Tema.pal.teks, true) }
        Kelajuan(); JadualWifi(); BandTerbaik(); if (!Sesi.biasa) JadualBand(); SaluranWifi(); KualitiIsyarat(); GrafTambahan()
    }
}

@Composable
private fun Kelajuan() {
    var jalan by remember { mutableStateOf(false) }
    var tahap by remember { mutableStateOf("") }
    var live by remember { mutableStateOf("0") }
    var hist by remember { mutableStateOf(listOf<List<Double>>()) }
    var mj by remember { mutableStateOf(0) }
    var msg by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    suspend fun ambil() {
        val j = Api.skrip("speed.sh", "get")
        if (j.optBoolean("ok")) {
            jalan = j.optBoolean("jalan"); tahap = j.optString("tahap"); live = j.optString("live", "0")
            val h = j.a("hist"); hist = (0 until h.length()).mapNotNull { h.optJSONArray(it)?.nums() }.filter { it.size >= 4 }
        }
    }
    LaunchedEffect(Unit) { ambil() }
    LaunchedEffect(jalan) { while (jalan) { delay(1000); ambil() } }
    Kad(t("ujian_kelajuan"), ikon = "⚡") {
        Sub(t("kelajuan_info"))
        val l = hist.lastOrNull()
        var d = l?.get(1)?.toString() ?: "-"; var u = l?.get(2)?.toString() ?: "-"; var p = l?.get(3)?.toString() ?: "-"
        if (jalan) when (tahap) { "ping" -> { d = "-"; u = "-"; p = "…" }; "turun" -> d = live; "naik" -> u = live }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) { Teks(d, 28, Color(0xFF38D6FF), true); Sub("Mbps " + t("turun")) }
            Column(horizontalAlignment = Alignment.CenterHorizontally) { Teks(u, 28, Color(0xFF8B7BFF), true); Sub("Mbps " + t("naik")) }
            Column(horizontalAlignment = Alignment.CenterHorizontally) { Teks(p, 28, Tema.pal.teks, true); Sub("ms ping") }
        }
        if (hist.size >= 2) Garis(listOf(hist.map { it[1].toFloat() }, hist.map { it[2].toFloat() }), listOf(Color(0xFF38D6FF), Color(0xFF8B7BFF)), 90, min = 0f)
        Btn(if (jalan) t("sedang_berjalan") else t("mula_ujian"), aktif = !jalan) {
            if (!Sesi.buka()) { msg = t("terkunci"); mj = 3 } else scope.launch {
                msg = t("memulakan"); mj = 3
                val r = Api.skrip("speed.sh", "start")
                if (r.optBoolean("ok")) { msg = ""; jalan = true } else { msg = r.ralat(); mj = 2 }
            }
        }
        Mesej(msg, mj)
    }
}

@Composable
private fun JadualWifi() {
    var on by remember { mutableStateOf(false) }
    var mati by remember { mutableStateOf("23:00") }
    var hidup by remember { mutableStateOf("06:00") }
    var padam by remember { mutableStateOf(false) }
    var msg by remember { mutableStateOf("") }
    var mj by remember { mutableStateOf(0) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(Unit) {
        val j = Api.skrip("wifi.sh", "get")
        if (j.optBoolean("ok")) { on = j.optBoolean("aktif"); if (j.optString("mati").isNotBlank()) mati = j.optString("mati"); if (j.optString("hidup").isNotBlank()) hidup = j.optString("hidup"); padam = j.optBoolean("padam") }
    }
    Kad(t("jadual_wifi"), ikon = "🌐") {
        Sub(t("jadual_wifi_info"))
        Suis(t("aktifkan_jadual"), on) { on = it }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Medan(mati, { mati = it }, t("wifi_mati"), Modifier.weight(1f))
            Medan(hidup, { hidup = it }, t("wifi_hidup"), Modifier.weight(1f))
        }
        if (padam) Mesej(t("wifi_dimatikan_jadual"), 3)
        Btn(t("simpan")) {
            if (!Sesi.buka()) { msg = t("terkunci"); mj = 3 }
            else if (!masaSah(mati) || !masaSah(hidup)) { msg = t("masa_hhmm"); mj = 2 }
            else scope.launch {
                msg = t("menyimpan"); mj = 3
                val r = Api.skrip("wifi.sh", "set", if (on) "1" else "0", mati, hidup)
                if (r.optBoolean("ok")) { msg = t("jadual_disimpan"); mj = 1 } else { msg = r.ralat(); mj = 2 }
            }
        }
        Mesej(msg, mj)
    }
}

private val BAND_NR = listOf(78, 28, 1, 3, 41, 40)
private val BAND_LTE = listOf(1, 3, 7, 8, 28, 38, 40, 41)

private fun nombor(s: String) = s.split('/').mapNotNull { it.trim().toIntOrNull() }.filter { it > 0 }

@Composable
private fun BandTerbaik() {
    var nr by remember { mutableStateOf(listOf<Int>()) }
    var lte by remember { mutableStateOf(listOf<Int>()) }
    val pilih = remember { mutableStateListOf<String>() }
    var semasa by remember { mutableStateOf("") }
    var jalan by remember { mutableStateOf(false) }
    var tahap by remember { mutableStateOf("") }
    var hasil by remember { mutableStateOf(listOf<List<String>>()) }
    var autoOn by remember { mutableStateOf(false) }
    var autoJam by remember { mutableStateOf("4") }
    var bestTok by remember { mutableStateOf("") }
    var mod by remember { mutableStateOf("seimbang") }
    var terakhir by remember { mutableStateOf("") }
    var jagaOn by remember { mutableStateOf(false) }
    var jagaMula by remember { mutableStateOf("2") }
    var jagaTamat by remember { mutableStateOf("6") }
    var jagaAkhir by remember { mutableStateOf("") }
    var panelLama by remember { mutableStateOf(false) }
    var msg by remember { mutableStateOf("") }
    var mj by remember { mutableStateOf(0) }
    var tanya by remember { mutableStateOf(false) }
    var tanyaPulih by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    suspend fun ambil() {
        val j = Api.skrip("bestband.sh", "get")
        if (!j.optBoolean("ok")) { if (jalan) tahap = tahap.ifBlank { "mula" }; return }
        nr = nombor(j.optString("sokong_nr")); lte = nombor(j.optString("sokong_lte"))
        if (pilih.isEmpty()) { BAND_NR.filter { it in nr }.forEach { pilih.add("5:$it") }; BAND_LTE.filter { it in lte }.forEach { pilih.add("4:$it") } }
        val sn = j.optString("semasa_nr"); val sl = j.optString("semasa_lte")
        semasa = if (sn.isBlank() && sl.isBlank()) t("tiada_auto") else (if (sn.isNotBlank()) "NR $sn  " else "") + (if (sl.isNotBlank()) "LTE $sl" else "")
        bestTok = j.optString("terbaik")
        val b = j.optString("terbaik"); if (b.isNotBlank()) semasa += "  |  " + t("terbaik") + ": " + (if (b.startsWith("5")) "n" else "B") + b.substringAfter(':')
        val was = jalan
        jalan = j.optBoolean("jalan"); tahap = j.optString("tahap")
        val h = j.a("hasil"); hasil = (0 until h.length()).mapNotNull { i -> h.optJSONArray(i)?.let { a -> (0 until a.length()).map { a.opt(it).toString() } } }
        if (!jalan && was) { if (tahap == "siap") { msg = t("band_siap"); mj = 1 } else if (tahap == "gagal") { msg = t("band_gagal"); mj = 2 } }
    }
    LaunchedEffect(Unit) {
        ambil()
        val a = Api.skrip("bestband.sh", "autoget")
        if (a.optBoolean("ok")) {
            autoOn = a.optBoolean("aktif"); if (a.optString("jam").isNotBlank()) autoJam = a.optString("jam")
            panelLama = !a.has("mod")
            if (a.optString("mod").isNotBlank()) mod = a.optString("mod")
            terakhir = a.optString("terakhir"); jagaOn = a.optBoolean("jaga"); jagaAkhir = a.optString("jaga_akhir")
            if (a.optString("jaga_mula").isNotBlank()) jagaMula = a.optString("jaga_mula"); if (a.optString("jaga_tamat").isNotBlank()) jagaTamat = a.optString("jaga_tamat")
        }
    }
    LaunchedEffect(jalan) { while (jalan) { delay(3000); ambil() } }
    Kad(t("band_terbaik"), ikon = "🎯") {
        Sub(t("band_info"))
        Sub(t("band_5g"))
        nr.chunked(4).forEach { r -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { r.forEach { b -> val k = "5:$b"; Pilih("n$b", k in pilih) { if (k in pilih) pilih.remove(k) else pilih.add(k) } } } }
        Sub(t("band_4g"))
        lte.chunked(4).forEach { r -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { r.forEach { b -> val k = "4:$b"; Pilih("B$b", k in pilih) { if (k in pilih) pilih.remove(k) else pilih.add(k) } } } }
        Sub(t("kunci_semasa") + " " + semasa)
        if (jalan) {
            val tt = tahap.split(' ')
            Mesej(if (tt[0] == "uji") t("menukar_kepada") + " " + tt.getOrElse(1) { "" } + " " + t("menunggu_sambungan") else if (tt[0] == "kelajuan") t("mengukur_kelajuan") + " " + tt.getOrElse(1) { "" } else t("sedang_berjalan"), 3)
        }
        hasil.forEach { r ->
            val tg = r[0].split(':'); val asal = r[0] == "0:0"
            val nm = if (asal) tx("Tetapan asal", "Original setting") else (if (tg[0] == "5") "n" else "B") + tg.getOrElse(1) { "" }
            val dl = r.getOrElse(1) { "0" }.toDoubleOrNull() ?: 0.0
            val terbaik = r[0] == bestTok
            val butir = if (r.size >= 8) "↓ %s Mbps · ping %s ms · jitter %s · %s dBm · %s %s".format(r[1], r[2], r[4], r[3], tx("skor", "score"), r[7])
                        else "↓ %s Mbps · ping %s ms · %s dBm".format(r.getOrElse(1) { "-" }, r.getOrElse(2) { "-" }, r.getOrElse(3) { "-" })
            Baris((if (terbaik) "★ " else "") + nm, if (dl > 0) butir else t("gagal"), if (dl > 0) (if (terbaik) Tema.ok else Tema.pal.teks) else Tema.buruk)
        }
        if (!panelLama) {
            Teks(tx("Mod pemilihan band", "Band selection mode"), 14, Tema.pal.teks, true)
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("terpantas" to tx("Terpantas", "Fastest"), "stabil" to tx("Paling stabil", "Most stable"), "seimbang" to tx("Seimbang", "Balanced")).forEach { (id, n) -> Pilih(n, mod == id) { mod = id } }
            }
            Sub(when (mod) {
                "terpantas" -> tx("Pilih band dengan kelajuan muat turun tertinggi.", "Picks the band with the highest download speed.")
                "stabil" -> tx("Setiap band diukur 3 kali (kelajuan, ping, jitter, kehilangan paket). Dipilih yang paling konsisten, bukan sekadar puncak sekali.", "Each band is measured 3 times (speed, ping, jitter, packet loss). The most consistent wins, not just a single peak.")
                else -> tx("Gabungan kelajuan (50%), kestabilan (35%) dan ping (15%). Disyorkan untuk kegunaan harian.", "A mix of speed (50%), stability (35%) and ping (15%). Recommended for daily use.")
            })
        } else Mesej(tx("Kemas kini Panel ke 1.11.0 untuk mod Terpantas, Stabil dan Seimbang serta jaga-jaga automatik.", "Update the Panel to 1.11.0 for Fastest, Stable and Balanced modes and automatic watch."), 3)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (!jalan) Btn(t("mula_uji_band")) {
                if (!Sesi.buka()) { msg = t("terkunci"); mj = 3 }
                else if (pilih.isEmpty()) { msg = t("pilih_satu_band"); mj = 2 }
                else if (pilih.size > 8) { msg = t("maks_8_band"); mj = 2 }
                else tanya = true
            } else Btn(t("henti_pulih"), sekunder = true) { scope.launch { msg = t("menghentikan"); mj = 3; Api.skrip("bestband.sh", "stop"); ambil() } }
            Btn(t("pulih_kunci"), aktif = !jalan, sekunder = true) { tanyaPulih = true }
        }
        Suis(t("uji_auto_harian"), autoOn) { autoOn = it }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Medan(autoJam, { autoJam = it.filter { c -> c.isDigit() }.take(2) }, t("pada_jam"), Modifier.weight(1f), nombor = true)
            Btn(t("simpan_jadual_band"), sekunder = true) {
                val jam = autoJam.toIntOrNull()
                if (!Sesi.buka()) { msg = t("terkunci"); mj = 3 }
                else if (jam == null || jam !in 0..23) { msg = t("jam_0_23"); mj = 2 }
                else scope.launch {
                    val r = (if (panelLama) Api.skrip("bestband.sh", "autoset", if (autoOn) "1" else "0", jam.toString(), pilih.joinToString(" ")) else Api.skrip("bestband.sh", "autoset", if (autoOn) "1" else "0", jam.toString(), pilih.joinToString(" "), mod))
                    if (r.optBoolean("ok")) { msg = t("jadual_disimpan"); mj = 1 } else { msg = r.ralat(); mj = 2 }
                }
            }
        }
        Sub(t("band_auto_info"))
        if (terakhir.isNotBlank()) {
            val p = terakhir.split("|")
            if (p.size >= 6) Baris(tx("Keputusan terakhir", "Last result"), p[0] + " · " + (if (p[1] == "0:0") tx("kekal tetapan asal", "kept original setting") else (if (p[1].startsWith("5")) "n" else "B") + p[1].substringAfter(':') + " · " + p[2] + " Mbps · " + p[3] + " ms"))
        }
        if (!panelLama) {
            Teks(tx("Jaga-jaga automatik", "Automatic watch"), 14, Tema.pal.teks, true)
            Sub(tx("Setiap 5 minit modem memeriksa ping, kehilangan paket dan isyarat. Jika lemah 3 kali berturut-turut, ujian band dijalankan sendiri dan band terbaik dipilih. Dihadkan sekali sejam dan hanya dalam waktu di bawah.", "Every 5 minutes the modem checks ping, packet loss and signal. If weak 3 times in a row, a band test runs by itself and the best band is chosen. Limited to once an hour and only within the hours below."))
            Suis(tx("Hidupkan jaga-jaga", "Enable watch"), jagaOn) { jagaOn = it }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Medan(jagaMula, { jagaMula = it.filter { c -> c.isDigit() }.take(2) }, tx("Dari jam", "From hour"), Modifier.weight(1f), nombor = true)
                Medan(jagaTamat, { jagaTamat = it.filter { c -> c.isDigit() }.take(2) }, tx("Hingga jam", "Until hour"), Modifier.weight(1f), nombor = true)
            }
            Btn(tx("Simpan jaga-jaga", "Save watch"), sekunder = true) {
                val m1 = jagaMula.toIntOrNull(); val m2 = jagaTamat.toIntOrNull()
                if (!Sesi.buka()) { msg = t("terkunci"); mj = 3 }
                else if (m1 == null || m2 == null || m1 !in 0..23 || m2 !in 0..23) { msg = t("jam_0_23"); mj = 2 }
                else scope.launch {
                    val r = Api.skrip("bestband.sh", "jagaset", if (jagaOn) "1" else "0", m1.toString(), m2.toString())
                    if (r.optBoolean("ok")) { msg = t("disimpan"); mj = 1 } else { msg = r.ralat(); mj = 2 }
                }
            }
            if (jagaAkhir.isNotBlank()) Sub(tx("Terakhir dicetuskan: ", "Last triggered: ") + jagaAkhir)
        }
        Mesej(msg, mj)
    }
    if (tanya) Sahkan(t("mula_uji_band"), t("band_amaran").replace("{n}", pilih.size.toString()), {
        tanya = false
        scope.launch { val r = (if (panelLama) Api.skrip("bestband.sh", "start", pilih.joinToString(" ")) else Api.skrip("bestband.sh", "start", pilih.joinToString(" "), mod)); if (r.optBoolean("ok")) { msg = ""; hasil = emptyList(); tahap = "mula"; jalan = true; ambil() } else { msg = r.ralat(); mj = 2 } }
    }, { tanya = false })
    if (tanyaPulih) Sahkan(t("pulih_kunci"), t("pulih_kunci_tanya"), {
        tanyaPulih = false
        scope.launch { val r = Api.skrip("bestband.sh", "restore"); if (r.optBoolean("ok")) { msg = t("kunci_dipulihkan"); mj = 1 } else { msg = r.ralat(); mj = 2 }; ambil() }
    }, { tanyaPulih = false })
}

@Composable
private fun SaluranWifi() {
    var imbas by remember { mutableStateOf(false) }
    var msg by remember { mutableStateOf("") }
    var mj by remember { mutableStateOf(0) }
    var g24 by remember { mutableStateOf<org.json.JSONObject?>(null) }
    var g5 by remember { mutableStateOf<org.json.JSONObject?>(null) }
    var but by remember { mutableStateOf(false) }
    var tanya by remember { mutableStateOf<Pair<String, String>?>(null) }
    var tanyaBut by remember { mutableStateOf(false) }
    var kini by remember { mutableStateOf(mapOf<String, String>()) }
    var autoOn by remember { mutableStateOf(false) }
    var autoJam by remember { mutableStateOf("4") }
    var autoTerakhir by remember { mutableStateOf("") }
    var lama by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(Unit) {
        if (!Sesi.biasa) {
            val n = Api.skrip("wifichan.sh", "now")
            if (n.optBoolean("ok")) kini = mapOf("24" to n.optString("g24"), "5" to n.optString("g5")) else lama = true
            val a = Api.skrip("wifichan.sh", "auto", "get")
            if (a.optBoolean("ok")) { autoOn = a.optBoolean("aktif"); if (a.optString("jam").isNotBlank()) autoJam = a.optString("jam"); autoTerakhir = a.optString("terakhir") }
        }
    }
    suspend fun ambil() {
        val j = Api.skrip("wifichan.sh", "get")
        if (!j.optBoolean("ok")) return
        if (j.optBoolean("selesai")) { imbas = false; msg = t("imbasan_selesai"); mj = 1; g24 = j.optJSONObject("g24"); g5 = j.optJSONObject("g5"); kini = mapOf("24" to (g24?.optString("semasa") ?: ""), "5" to (g5?.optString("semasa") ?: "")) }
        else if (j.optBoolean("jalan")) { msg = t("mengimbas"); mj = 3 }
    }
    LaunchedEffect(imbas) { while (imbas) { delay(2500); ambil() } }
    Kad(t("saluran_terbaik"), ikon = "🧭") {
        Sub(t("saluran_info"))
        if (!Sesi.biasa) {
            if (lama) Mesej(t("saluran_panel_lama"), 3) else {
                Teks(t("saluran_digunakan"), 14, Tema.pal.teks, true)
                Baris("2.4 GHz", kini["24"]?.ifBlank { "-" } ?: "-", Tema.pal.teks)
                Baris("5 GHz", kini["5"]?.ifBlank { "-" } ?: "-", Tema.pal.teks)
            }
        }
        Btn(if (imbas) t("mengimbas") else t("imbas_sekarang"), aktif = !imbas) {
            imbas = true; msg = t("memulakan_imbasan"); mj = 3
            scope.launch { Api.skrip("wifichan.sh", "start") }
        }
        listOf(Triple("24", "2.4 GHz", g24), Triple("5", "5 GHz", g5)).forEach { (kod, nama, g) ->
            if (g != null) {
                Baris(nama, t("saluran_semasa") + " " + g.optString("semasa"), Tema.pal.teks)
                Sub(g.optString("jiran") + " " + t("rangkaian_jiran") + ", " + g.optString("kuat") + " " + t("kuat"))
                if (g.optBoolean("ubah")) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        Teks(t("cadangan_saluran") + " " + g.optString("cadangan"), 14, Tema.ok, true)
                        Btn(t("tukar"), sekunder = true) {
                            if (!Sesi.buka()) { msg = t("terkunci"); mj = 3 } else tanya = kod to g.optString("cadangan")
                        }
                    }
                } else Teks(t("saluran_baik"), 13, Tema.ok)
            }
        }
        if (!Sesi.biasa) {
            Teks(t("saluran_manual"), 14, Tema.pal.teks, true)
            listOf(Triple("24", "2.4 GHz", (1..13).map { it.toString() }), Triple("5", "5 GHz", listOf("36", "40", "44", "48", "149", "153", "157", "161", "165"))).forEach { (kod, nama, senarai) ->
                Sub(nama)
                androidx.compose.foundation.layout.Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    senarai.forEach { c -> Pilih(c, c == kini[kod]) { if (!Sesi.buka()) { msg = t("terkunci"); mj = 3 } else tanya = kod to c } }
                }
            }
        }
        if (!Sesi.biasa && !lama) {
            Suis(t("saluran_auto"), autoOn) { v ->
                if (!Sesi.buka()) { msg = t("terkunci"); mj = 3 } else scope.launch {
                    val jam = autoJam.toIntOrNull()
                    if (v && (jam == null || jam !in 0..23)) { msg = t("jam_0_23"); mj = 2 }
                    else {
                        val r = Api.skrip("wifichan.sh", "auto", if (v) "on" else "off", (jam ?: 4).toString())
                        if (r.optBoolean("ok")) { autoOn = v; msg = t(if (v) "saluran_auto_hidup" else "saluran_auto_mati"); mj = 1 } else { msg = r.ralat(); mj = 2 }
                    }
                }
            }
            Sub(t("saluran_auto_info"))
            if (autoOn) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Medan(autoJam, { autoJam = it.filter { c -> c.isDigit() }.take(2) }, t("pada_jam"), Modifier.weight(1f), nombor = true)
                    Btn(t("simpan_jadual_band"), sekunder = true) {
                        val jam = autoJam.toIntOrNull()
                        if (jam == null || jam !in 0..23) { msg = t("jam_0_23"); mj = 2 }
                        else scope.launch { val r = Api.skrip("wifichan.sh", "auto", "on", jam.toString()); if (r.optBoolean("ok")) { msg = t("saluran_auto_hidup"); mj = 1 } else { msg = r.ralat(); mj = 2 } }
                    }
                }
                if (autoTerakhir.isNotBlank()) Sub(t("saluran_auto_terakhir") + " " + autoTerakhir)
            }
        }
        if (but) Btn(t("but_semula_modem"), sekunder = true) { tanyaBut = true }
        Mesej(msg, mj)
    }
    val q = tanya
    if (q != null) Sahkan(t("tukar"), t("tukar_saluran_tanya").replace("{c}", q.second), {
        tanya = null
        scope.launch {
            msg = t("menukar_saluran"); mj = 3
            val r = Api.skrip("wifichan.sh", "apply", q.first, q.second, saat = 60)
            if (!r.optBoolean("ok")) { msg = r.ralat(); mj = 2 }
            else if (r.optBoolean("hidup")) { msg = t("saluran_ditukar").replace("{c}", r.optString("saluran")); mj = 1; kini = kini + (q.first to r.optString("saluran")) }
            else { msg = t("tetapan_disimpan_but"); mj = 3; but = true }
        }
    }, { tanya = null })
    if (tanyaBut) Sahkan(t("but_semula_modem"), t("but_tanya"), {
        tanyaBut = false
        scope.launch { Api.skrip("apl.sh", "act", "reboot"); msg = t("modem_dimulakan"); mj = 3 }
    }, { tanyaBut = false })
}

private fun gradQ(r: Int?): Triple<String, Color, Float> {
    if (r == null || r >= 0 || r < -140) return Triple("q_tiada", Tema.pal.sub, 0f)
    val p = ((r + 125f) / 55f).coerceIn(0f, 1f)
    return when {
        r >= -80 -> Triple("q_cemerlang", Tema.ok, p)
        r >= -90 -> Triple("q_baik", Tema.ok, p)
        r >= -100 -> Triple("q_sederhana", Tema.amaran, p)
        r >= -110 -> Triple("q_lemah", Tema.amaran, p)
        else -> Triple("q_sangat_lemah", Tema.buruk, p)
    }
}

@Composable
private fun KualitiIsyarat() {
    var sig by remember { mutableStateOf(listOf<List<Double>>()) }
    var putus by remember { mutableStateOf(listOf<List<Double>>()) }
    var pulih by remember { mutableStateOf(false) }
    var julat by remember { mutableStateOf(24) }
    var msg by remember { mutableStateOf("") }
    var mj by remember { mutableStateOf(0) }
    val rl = remember { mutableStateListOf<Float>() }
    val sl = remember { mutableStateListOf<Float>() }
    var rsrp by remember { mutableStateOf<Int?>(null) }
    var sinr by remember { mutableStateOf<Int?>(null) }
    var rsrq by remember { mutableStateOf<Int?>(null) }
    var rssi by remember { mutableStateOf<Int?>(null) }
    var pci by remember { mutableStateOf("-") }
    var bandKini by remember { mutableStateOf("-") }
    var rat by remember { mutableStateOf("-") }
    var hidup by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    suspend fun sejarah() {
        val j = Api.skrip("pantau.sh", "get")
        if (j.optBoolean("ok")) {
            pulih = j.optBoolean("pulih")
            val s = j.a("sig"); sig = (0 until s.length()).mapNotNull { s.optJSONArray(it)?.let { a -> listOf(a.optDouble(0), a.optDouble(1), a.optDouble(2)) } }.filter { it[1] < 0 && it[1] > -140 }
            val o = j.a("putus"); putus = (0 until o.length()).mapNotNull { o.optJSONArray(it)?.nums() }.reversed()
        }
    }
    LaunchedEffect(Unit) { while (true) { sejarah(); delay(60000) } }
    LaunchedEffect(Unit) {
        while (true) {
            val r = Api.skrip("apl.sh", "status", saat = 20)
            if (r.has("cell") || r.has("sig")) {
                val cell = r.o("cell"); val sg0 = r.o("sig"); val bd = r.o("band")
                val sa = cell.a("sa_info").objs().firstOrNull() ?: cell.a("lte_info").objs().firstOrNull()
                val sg = sg0.a("nr_info").objs().firstOrNull() ?: sg0.a("lte_info").objs().firstOrNull() ?: JSONObject()
                val a = if (sa != null) sa.ni("rsrp") else sg.ni("rsrp")
                val b = if (sa != null) sa.ni("sinr") else sg.ni("snr")
                rsrp = a; sinr = b
                rsrq = if (sa != null) sa.ni("rsrq") else sg.ni("rsrq"); rssi = if (sa != null) sa.ni("rssi") else sg.ni("rssi")
                pci = sa?.opt("pci")?.toString() ?: "-"; rat = cell.optString("serving_rat").ifBlank { "-" }
                val pc = r.o("ca").a("nr_pcc_info").objs().firstOrNull()
                bandKini = if (pc != null) "n" + pc.opt("nr_pcc_band") else if (bd.has("lte_band")) "B" + bd.optString("lte_band") else "-"
                hidup = true
                if (a != null && a < 0 && a > -140) { rl.add(a.toFloat()); if (b != null && b > -30 && b < 50) sl.add(b.toFloat()) else sl.add(if (sl.isEmpty()) 0f else sl.last()) }
                while (rl.size > 90) { rl.removeAt(0); sl.removeAt(0) }
            }
            delay(3000)
        }
    }
    val denyut = androidx.compose.animation.core.rememberInfiniteTransition(label = "d").animateFloat(0.25f, 1f, androidx.compose.animation.core.infiniteRepeatable(androidx.compose.animation.core.tween(900), androidx.compose.animation.core.RepeatMode.Reverse), label = "d")
    val kq = gradQ(rsrp)
    Kad(t("kualiti_isyarat"), ikon = "📈") {
        Sub(t("isyarat_info"))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(Modifier.size(10.dp).clip(CircleShape).background((if (hidup) Tema.ok else Tema.pal.sub).copy(alpha = if (hidup) denyut.value else 0.5f)))
            Teks(t("sig_hidup"), 14, Tema.pal.teks, true)
            Sub(t("sig_hidup_info"))
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Gelang(kq.third, rsrp?.toString() ?: "-", "dBm", kq.second, 118)
            Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.weight(1f)) {
                Teks(t(kq.first), 18, kq.second, true)
                Sub(rat + "  |  " + bandKini)
                Sub("SINR " + (sinr?.toString() ?: "-") + " dB")
                val tip = if (kq.first == "q_lemah" || kq.first == "q_sangat_lemah") "sig_tip_lemah" else if ((sinr ?: 99) < 3 && rsrp != null) "sig_tip_hingar" else if (rsrp == null) "sig_tip_tiada" else "sig_tip_baik"
                Sub(t(tip))
            }
        }
        Kv(listOf("RSRP" to (rsrp?.let { "$it dBm" } ?: "-"), "SINR" to (sinr?.let { "$it dB" } ?: "-"), "RSRQ" to (rsrq?.takeIf { it < 0 && it > -40 }?.let { "$it dB" } ?: "-"), "RSSI" to (rssi?.takeIf { it < 0 && it > -140 }?.let { "$it dBm" } ?: "-"), "PCI" to pci, "Band" to bandKini))
        if (rl.size > 1) {
            Sub("RSRP (dBm)")
            Garis(listOf(rl.toList()), listOf(kq.second), 90, min = (rl.minOrNull() ?: -130f).coerceAtMost(-100f) - 4f, max = (rl.maxOrNull() ?: -60f).coerceAtLeast(-85f) + 4f)
            Sub("SINR (dB)")
            Garis(listOf(sl.toList()), listOf(Color(0xFF34D399)), 70, min = (sl.minOrNull() ?: 0f).coerceAtMost(0f) - 2f, max = (sl.maxOrNull() ?: 30f).coerceAtLeast(25f) + 2f)
            Sub(t("sig_min") + " " + Math.round(rl.minOrNull() ?: 0f) + "  |  " + t("sig_maks") + " " + Math.round(rl.maxOrNull() ?: 0f) + " dBm  |  " + rl.size * 3 + " s")
        }
        Teks(t("sig_sejarah"), 14, Tema.pal.teks, true)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(1 to "sig_1j", 6 to "sig_6j", 24 to "sig_24j").forEach { (h, k) -> Pilih(t(k), julat == h) { julat = h } }
        }
        val tamat = sig.lastOrNull()?.get(0) ?: 0.0
        val tp = sig.filter { it[0] >= tamat - julat * 3600 }
        if (tp.size > 1) {
            Garis(listOf(tp.map { it[1].toFloat() }), listOf(Color(0xFF38BDF8)), 110, min = (tp.minOf { it[1] }.toFloat() - 4f).coerceAtMost(-100f), max = (tp.maxOf { it[1] }.toFloat() + 4f).coerceAtLeast(-85f))
            Garis(listOf(tp.map { it[2].toFloat() }), listOf(Color(0xFF34D399)), 60, min = (tp.minOf { it[2] }.toFloat() - 2f).coerceAtMost(0f), max = (tp.maxOf { it[2] }.toFloat() + 2f).coerceAtLeast(25f))
            val l = tp.last(); val avg = tp.map { it[1] }.average()
            val baik = 100.0 * tp.count { it[1] >= -100 && it[2] >= 5 } / tp.size
            Baris(t("terkini"), l[1].toInt().toString() + " dBm, SINR " + l[2].toInt())
            Baris(t("purata"), Math.round(avg).toString() + " dBm, SINR " + Math.round(tp.map { it[2] }.average()))
            Baris(t("sig_min") + " / " + t("sig_maks"), Math.round(tp.minOf { it[1] }).toString() + " / " + Math.round(tp.maxOf { it[1] }) + " dBm")
            Baris(t("sig_baik"), Math.round(baik).toString() + "%", if (baik >= 70) Tema.ok else if (baik >= 40) Tema.amaran else Tema.buruk)
            Sub(tarikh(tp.first()[0].toLong()) + " " + t("hingga") + " " + tarikh(l[0].toLong()))
        } else Sub(t("data_dikumpul"))
        Suis(t("pulih_15"), pulih) { v ->
            if (!Sesi.buka()) { msg = t("terkunci"); mj = 3 } else {
                pulih = v
                scope.launch { val r = Api.skrip("pantau.sh", "pulih", if (v) "1" else "0"); if (r.optBoolean("ok")) { msg = t("disimpan"); mj = 1 } else { msg = r.ralat(); mj = 2 } }
            }
        }
        Teks(t("putus_talian"), 14, Tema.pal.teks, true)
        Sub(t("putus_info"))
        if (putus.isEmpty()) Sub(t("tiada_putus")) else Baris(t("sig_jumlah_putus"), putus.size.toString() + "  (" + Math.round(putus.sumOf { it[1] } / 60) + " " + t("min") + ")", Tema.amaran)
        putus.take(10).forEach { Baris(tarikh(it[0].toLong()), Math.round(it[1] / 60).toString() + " " + t("min")) }
        Mesej(msg, mj)
    }
}

@Composable
private fun GrafTambahan() {
    var jalan by remember { mutableStateOf(false) }
    var msg by remember { mutableStateOf("") }
    var mj by remember { mutableStateOf(0) }
    val scope = rememberCoroutineScope()
    suspend fun ambil() {
        val j = Api.skrip("statplus.sh", "get")
        if (!j.optBoolean("ok")) return
        jalan = j.optBoolean("jalan")
        if (jalan) { msg = t("sedang_memasang"); mj = 3 }
        else if (j.optString("ralat").isNotBlank()) { msg = j.optString("ralat"); mj = 2 }
        else if (j.optBoolean("selesai")) { msg = t("graf_siap"); mj = 1 }
        else if (j.optBoolean("terpasang")) { msg = t("graf_sudah"); mj = 1 }
    }
    LaunchedEffect(Unit) { ambil() }
    LaunchedEffect(jalan) { while (jalan) { delay(3000); ambil() } }
    Kad(t("graf_tambahan"), ikon = "📊") {
        Sub(t("graf_info"))
        Btn(t("pasang_graf"), aktif = !jalan) {
            if (!Sesi.buka()) { msg = t("terkunci"); mj = 3 } else scope.launch {
                msg = t("memulakan"); mj = 3
                val r = Api.skrip("statplus.sh", "start")
                if (r.optBoolean("ok")) { jalan = true } else { msg = r.ralat(); mj = 2 }
            }
        }
        Mesej(msg, mj)
    }
}
