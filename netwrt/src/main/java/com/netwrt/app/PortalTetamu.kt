package com.netwrt.app

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONObject

private val TEMPOH = listOf(60 to ("1 jam" to "1 hour"), 120 to ("2 jam" to "2 hours"), 180 to ("3 jam" to "3 hours"), 720 to ("12 jam" to "12 hours"),
    1440 to ("1 hari" to "1 day"), 2880 to ("2 hari" to "2 days"), 10080 to ("7 hari" to "7 days"), 43200 to ("1 bulan" to "1 month"),
    86400 to ("2 bulan" to "2 months"), 525600 to ("1 tahun" to "1 year"), 0 to ("Selamanya" to "Forever"))
private val TEMPOH_V = listOf(60 to ("1 jam" to "1 hour"), 180 to ("3 jam" to "3 hours"), 720 to ("12 jam" to "12 hours"),
    1440 to ("1 hari" to "1 day"), 4320 to ("3 hari" to "3 days"), 10080 to ("7 hari" to "7 days"))

/** Jenis peranti tetamu yang dikesan automatik (daripada pelayar portal, nama DHCP atau alamat MAC). */
fun jenisTetamu(j: String): String = when (j) {
    "android" -> tx("Telefon Android", "Android phone"); "tablet" -> tx("Tablet Android", "Android tablet")
    "iphone" -> "iPhone"; "ipad" -> "iPad"; "mac" -> "Mac/MacBook"; "windows" -> tx("Komputer Windows", "Windows computer")
    "chromebook" -> "Chromebook"; "linux" -> tx("Komputer Linux", "Linux computer"); "rawak" -> tx("Telefon/tablet", "Phone/tablet")
    else -> tx("Peranti", "Device")
}
fun ikonTetamu(j: String) = when (j) { "android", "tablet", "iphone", "ipad", "rawak" -> "📱"; "mac", "windows", "chromebook", "linux" -> "💻"; else -> "🔌" }
fun namaTetamu(d: JSONObject): String {
    val n = d.optString("nama").let { if (it == "Tetamu") "" else it }
    return n.ifBlank { d.optString("model") }.ifBlank { d.optString("host") }.ifBlank { jenisTetamu(d.optString("jenis")) }
}
private fun bakiTeks(b: Int): String { val h = b / 86400; val j = b % 86400 / 3600; val m = b % 3600 / 60 + 1
    return if (h > 0) "$h " + tx("hari", if (h > 1) "days" else "day") + (if (j > 0) " $j " + tx("jam", "h") else "") else if (j > 0) "$j " + tx("jam", "h") + " $m min" else "$m min" }
private fun saizData(b: Long) = if (b >= 1073741824L) String.format("%.2f GB", b / 1073741824.0) else String.format(if (b < 10485760L) "%.1f MB" else "%.0f MB", b / 1048576.0)
private fun tempohTeks(m: Int) = if (m % 1440 == 0) "${m / 1440} " + tx("hari", "day") + (if (m / 1440 > 1 && Bhs.kod != "ms") "s" else "") else "${m / 60} " + tx("jam", if (m == 60) "hour" else "hours")

/** Portal Wi-Fi tetamu: setuju syarat, kelulusan pemilik, voucher, jadual, paparan portal. AW1000 dan AW1000 Ultra. */
@Composable
fun PortalTetamu() {
    var j by remember { mutableStateOf<JSONObject?>(null) }
    var msg by remember { mutableStateOf("") }
    var mj by remember { mutableStateOf(0) }
    var tanya by remember { mutableStateOf(false) }
    var sekatTanya by remember { mutableStateOf<JSONObject?>(null) }
    var vMin by remember { mutableStateOf(1440) }; var vBil by remember { mutableStateOf(1) }
    var isi by remember { mutableStateOf(false) }
    var jdOn by remember { mutableStateOf(false) }; var jdM by remember { mutableStateOf("08:00") }; var jdT by remember { mutableStateOf("23:00") }
    var poTj by remember { mutableStateOf("") }; var poAlu by remember { mutableStateOf("") }; var poWa by remember { mutableStateOf("") }; var poSy by remember { mutableStateOf("") }
    val klip = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    suspend fun muat() {
        val r = Api.skrip("tetamu.sh", "status")
        if (r.optBoolean("ok")) {
            j = r
            if (!isi) {
                isi = true; jdOn = r.optBoolean("jadual")
                fun hm(s: String) = if (s.length == 4) s.substring(0, 2) + ":" + s.substring(2) else s
                jdM = hm(r.optString("jmula", "0800")); jdT = hm(r.optString("jtamat", "2300"))
                poTj = r.optString("ptajuk"); poAlu = r.optString("palu"); poWa = r.optString("pwa")
                poSy = r.a("syarat").let { a -> (0 until a.length()).joinToString("\n") { a.optString(it) } }
            }
        } else if (j == null) { msg = r.ralat(); mj = 2 }
    }
    LaunchedEffect(Unit) { while (true) { muat(); delay(6000) } }
    fun act(vararg a: String) {
        if (!Sesi.buka()) { msg = t("terkunci"); mj = 3; return }
        scope.launch { msg = t("memproses"); mj = 3; val r = Api.skrip("tetamu.sh", *a); if (r.optBoolean("ok")) { msg = t("disimpan"); mj = 1 } else { msg = r.ralat(); mj = 2 }; delay(800); muat() }
    }
    @Composable
    fun Peranti(d: JSONObject, lain: String) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Teks(ikonTetamu(d.optString("jenis")) + " " + namaTetamu(d), 14, Tema.pal.teks, true)
            Sub(jenisTetamu(d.optString("jenis")) + "  ·  " + d.optString("mac") + lain)
        }
    }
    Kad(tx("Portal tetamu & kelulusan", "Guest portal & approval"), ikon = "🛎️") {
        Sub(tx("Tetamu perlu bersetuju dengan syarat penggunaan (dilarang laman lucah dan judi) dan menunggu kelulusan anda sebelum mendapat internet, seperti Wi-Fi hotel. Wi-Fi tetamu dipindahkan ke rangkaian berasingan 192.168.2.x.",
            "Guests must agree to the terms of use (no adult or gambling sites) and wait for your approval before getting internet, like hotel Wi-Fi. Guest Wi-Fi moves to a separate 192.168.2.x network."))
        val x = j
        if (x == null) { Sub(t("memuatkan")); Mesej(msg, mj); return@Kad }
        val on = x.optBoolean("portal")
        Baris(tx("Portal", "Portal"), if (on) tx("Hidup", "On") else tx("Mati", "Off"), if (on) Tema.ok else Tema.pal.sub)
        if (!on) Btn(tx("Hidupkan", "Turn on")) { if (!Sesi.buka()) { msg = t("terkunci"); mj = 3 } else tanya = true }
        else {
            Suis(tx("Lulus automatik selepas tetamu bersetuju", "Approve automatically after the guest agrees"), x.optBoolean("auto")) { v -> act("auto", if (v) "1" else "0") }
            Suis(tx("Sekat laman lucah dan judi untuk tetamu", "Block adult and gambling sites for guests"), x.optBoolean("penapis")) { v -> act("penapis", if (v) "1" else "0") }
            Suis(tx("Sekat iklan untuk tetamu (asas)", "Block ads for guests (basic)"), x.optBoolean("iklan")) { v -> act("iklan", if (v) "1" else "0"); if (v) { msg = tx("Muat turun senarai iklan bermula. Ia mengambil masa beberapa minit.", "Ad list download started. It takes a few minutes."); mj = 3 } }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Sub(tx("Senarai penapis: ", "Filter list: ") + x.optInt("senarai") + tx(" domain", " domains") + if (x.optBoolean("iklan")) tx(" · Iklan: ", " · Ads: ") + x.optInt("senarai_iklan") else "", Modifier.weight(1f))
                Cip(tx("Kemas kini", "Update"), Tema.pal.ac, titik = false) { act("senarai") }
            }
            Sub("🔒 " + tx("Peranti tetamu diasingkan antara satu sama lain (sentiasa aktif).", "Guest devices are isolated from each other (always on)."))
            if (x.has("had")) {
                Suis(tx("Sekat torrent untuk tetamu (asas)", "Block torrents for guests (basic)"), x.optBoolean("torrent")) { v -> act("torrent", if (v) "1" else "0") }
                if (x.has("hotspot")) {
                    Suis(tx("Sekat perkongsian hotspot tetamu", "Block guest hotspot sharing"), x.optBoolean("hotspot")) { v -> act("hotspot", if (v) "1" else "0") }
                    Sub("📵 " + tx("Telefon tetamu masih dapat internet, tetapi peranti lain yang bersambung ke hotspot telefon itu tidak dapat internet.", "The guest's phone still gets internet, but other devices connected to that phone's hotspot get no internet."))
                }
                Teks(tx("Had kelajuan setiap peranti tetamu", "Speed limit per guest device"), 13, Tema.pal.sub)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(0, 2, 5, 10, 20, 50, 100).forEach { m -> val p = x.optInt("had") == m
                        Cip((if (p) "✓ " else "") + if (m == 0) tx("Tiada had", "No limit") else "$m Mbps", if (p) Tema.pal.ac else Tema.pal.sub, titik = false) { if (!p) act("had", m.toString()) } }
                }
                if (x.optInt("had") > 0 && !x.optBoolean("had_ok")) Sub(tx("Had kelajuan sedang dipasang. Jika mesej ini kekal, pastikan Wi-Fi tetamu hidup.", "The speed limit is being applied. If this message stays, make sure guest Wi-Fi is on."))
                Teks(tx("Kuota data sehari setiap tetamu", "Daily data quota per guest"), 13, Tema.pal.sub)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(0 to tx("Tiada kuota", "No quota"), 500 to "500 MB", 1024 to "1 GB", 2048 to "2 GB", 5120 to "5 GB", 10240 to "10 GB").forEach { (m, n) -> val p = x.optInt("kuota") == m
                        Cip((if (p) "✓ " else "") + n, if (p) Tema.pal.ac else Tema.pal.sub, titik = false) { if (!p) act("kuota", m.toString()) } }
                }
            }
            Teks(tx("Tempoh kelulusan", "Approval period"), 13, Tema.pal.sub)
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                TEMPOH.forEach { (m, n) -> val p = x.optInt("minit") == m; Cip((if (p) "✓ " else "") + tx(n.first, n.second), if (p) Tema.pal.ac else Tema.pal.sub, titik = false) { if (!p) act("minit", m.toString()) } }
            }

            val w = x.a("menunggu").objs()
            Teks(tx("Menunggu kelulusan", "Waiting for approval") + " (" + w.size + ")", 15, Tema.amaran, true, Modifier.padding(top = 8.dp))
            if (w.isEmpty()) Sub(tx("Tiada", "None"))
            w.forEach { d ->
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Peranti(d, "  ·  " + d.optString("ip"))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Btn(tx("Luluskan", "Approve")) { act("lulus", d.optString("mac"), x.optInt("minit").toString()) }
                        Btn(tx("Tolak", "Decline"), sekunder = true) { act("tolak", d.optString("mac")) }
                        Btn(tx("Sekat", "Block"), sekunder = true) { sekatTanya = d }
                    }
                }
            }

            val l = x.a("lulus").objs()
            Teks(tx("Diluluskan", "Approved") + " (" + l.size + ")", 15, Tema.ok, true, Modifier.padding(top = 8.dp))
            if (l.isEmpty()) Sub(tx("Tiada", "None"))
            l.forEach { d ->
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Peranti(d, if (d.optInt("baki") > 0) "  ·  " + bakiTeks(d.optInt("baki")) else "  ·  " + tx("selamanya", "forever"))
                    if (d.has("guna")) Sub((if (d.optBoolean("kuota_habis")) "📊 " + tx("Kuota habis", "Quota used up") + "  ·  " else "📶 ") + tx("Data hari ini: ", "Data today: ") + saizData(d.optLong("guna")))
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (d.optLong("tamat") > 0) {
                            Cip("+1 " + tx("jam", "hour"), Tema.pal.ac, titik = false) { act("tambah", d.optString("mac"), "60") }
                            Cip("+1 " + tx("hari", "day"), Tema.pal.ac, titik = false) { act("tambah", d.optString("mac"), "1440") }
                        }
                        Cip(tx("Putuskan", "Disconnect"), Tema.amaran, titik = false) { act("putus", d.optString("mac")) }
                        Cip(tx("Sekat", "Block"), Tema.buruk, titik = false) { sekatTanya = d }
                    }
                }
            }

            val k = x.a("sekat").objs()
            if (k.isNotEmpty()) {
                Teks(tx("Disekat", "Blocked") + " (" + k.size + ")", 15, Tema.buruk, true, Modifier.padding(top = 8.dp))
                k.forEach { d ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) { Peranti(d, "") }
                        Cip(tx("Nyahsekat", "Unblock"), Tema.ok, titik = false) { act("nyahsekat", d.optString("mac")) }
                    }
                }
            }

            // ---- kod voucher ----
            Teks("🎟️ " + tx("Kod voucher", "Voucher codes"), 15, Tema.pal.teks, true, Modifier.padding(top = 12.dp))
            Sub(tx("Beri kod kepada tetamu. Tetamu masukkan kod di portal dan terus dapat internet tanpa menunggu kelulusan. Setiap kod untuk satu peranti sahaja.",
                "Give a code to a guest. The guest enters it on the portal and gets internet straight away without waiting for approval. Each code works for one device only."))
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                TEMPOH_V.forEach { (m, n) -> val p = vMin == m; Cip((if (p) "✓ " else "") + tx(n.first, n.second), if (p) Tema.pal.ac else Tema.pal.sub, titik = false) { vMin = m } }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                Sub(tx("Bilangan:", "Count:"))
                listOf(1, 5, 10).forEach { b -> val p = vBil == b; Cip((if (p) "✓ " else "") + b, if (p) Tema.pal.ac else Tema.pal.sub, titik = false) { vBil = b } }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Btn(tx("Jana kod", "Generate codes")) {
                    if (!Sesi.buka()) { msg = t("terkunci"); mj = 3 } else scope.launch {
                        val r = Api.skrip("tetamu.sh", "voucher_jana", vMin.toString(), vBil.toString())
                        if (r.optBoolean("ok")) { val a = r.a("kod"); val kod = (0 until a.length()).joinToString("  ") { a.optString(it) }; msg = tx("Kod baharu: ", "New codes: ") + kod; mj = 1 } else { msg = r.ralat(); mj = 2 }
                        muat()
                    }
                }
                Btn(tx("Buang belum guna", "Delete unused"), sekunder = true) { act("voucher_buang", "semua") }
            }
            val v = x.a("voucher").objs().reversed()
            if (v.isEmpty()) Sub(tx("Tiada kod", "No codes"))
            v.forEach { d ->
                val guna = d.optLong("guna") > 0
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Teks(d.optString("kod"), 18, if (guna) Tema.pal.sub else Tema.pal.teks, true)
                        Sub(tempohTeks(d.optInt("minit")) + if (guna) "  ·  " + tx("digunakan", "used") else "")
                    }
                    if (!guna) {
                        Cip(tx("Salin", "Copy"), Tema.pal.ac, titik = false) { klip.setText(AnnotatedString(d.optString("kod"))); msg = tx("Kod disalin: ", "Code copied: ") + d.optString("kod"); mj = 1 }
                        Cip("✕", Tema.pal.sub, titik = false) { act("voucher_buang", d.optString("kod")) }
                    }
                }
            }

            // ---- jadual ----
            Teks("⏰ " + tx("Jadual Wi-Fi tetamu", "Guest Wi-Fi schedule"), 15, Tema.pal.teks, true, Modifier.padding(top = 12.dp))
            Sub(tx("Wi-Fi tetamu hidup dan padam sendiri setiap hari mengikut masa ini (format 24 jam, cth 08:00 dan 23:00).", "Guest Wi-Fi turns on and off by itself every day at these times (24-hour format, e.g. 08:00 and 23:00)."))
            Suis(tx("Hidupkan jadual", "Turn on schedule"), jdOn) { jdOn = it }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Medan(jdM, { jdM = it.filter { c -> c.isDigit() || c == ':' }.take(5) }, tx("Hidup pada", "On at"), Modifier.weight(1f))
                Medan(jdT, { jdT = it.filter { c -> c.isDigit() || c == ':' }.take(5) }, tx("Padam pada", "Off at"), Modifier.weight(1f))
            }
            Btn(tx("Simpan jadual", "Save schedule")) {
                fun j4(s: String): String { val p = s.split(":"); return if (p.size == 2) p[0].padStart(2, '0') + p[1].padStart(2, '0') else s.filter { it.isDigit() }.padStart(4, '0') }
                act("jadual", if (jdOn) "1" else "0", j4(jdM), j4(jdT))
            }

            // ---- paparan portal ----
            Teks("🎨 " + tx("Paparan portal", "Portal display"), 15, Tema.pal.teks, true, Modifier.padding(top = 12.dp))
            Sub(tx("Nama premis, mesej alu-aluan, WhatsApp dan syarat sendiri yang dipaparkan kepada tetamu. Kosongkan untuk guna paparan asal.",
                "Your premises name, welcome message, WhatsApp and own terms shown to guests. Leave empty to use the default display."))
            Medan(poTj, { poTj = it.take(40) }, tx("Nama premis (cth Homestay Seri Indah)", "Premises name (e.g. Seri Indah Homestay)"))
            Medan(poAlu, { poAlu = it.take(200) }, tx("Mesej alu-aluan", "Welcome message"), satu = false)
            Medan(poWa, { poWa = it.filter { c -> c.isDigit() || c == '+' }.take(16) }, tx("Nombor WhatsApp pemilik", "Owner's WhatsApp number"), nombor = true)
            Medan(poSy, { poSy = it }, tx("Syarat penggunaan (satu syarat setiap baris; kosong = syarat asal)", "Terms of use (one rule per line; empty = default terms)"), satu = false)
            Btn(tx("Simpan paparan portal", "Save portal display")) { act("portal_set", poTj, poAlu, poWa, poSy) }

            Btn(tx("Matikan portal", "Turn off portal"), sekunder = true, mod = Modifier.fillMaxWidth().padding(top = 10.dp)) { act("off") }
        }
        Mesej(msg, mj)
    }
    if (tanya) Sahkan(tx("Hidupkan portal tetamu?", "Turn on the guest portal?"),
        tx("Wi-Fi tetamu akan dipindahkan ke rangkaian berasingan dan Wi-Fi mungkin terputus seketika. Tunggu kira-kira 30 saat.",
            "Guest Wi-Fi will move to a separate network and Wi-Fi may drop briefly. Wait about 30 seconds."),
        ya = { tanya = false; act("on") }, tidak = { tanya = false })
    sekatTanya?.let { d ->
        Sahkan(tx("Sekat peranti ini?", "Block this device?"),
            namaTetamu(d) + " (" + d.optString("mac") + ")\n" + tx("Peranti ini tidak boleh meminta akses Wi-Fi tetamu lagi sehingga anda nyahsekat.", "This device cannot request guest Wi-Fi access again until you unblock it."),
            ya = { sekatTanya = null; act("sekat", d.optString("mac")) }, tidak = { sekatTanya = null })
    }
}
