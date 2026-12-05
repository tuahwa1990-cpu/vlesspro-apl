package com.netwrt.app

import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.media.ToneGenerator
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Teks ringkas dua bahasa untuk bahagian baharu: Melayu, selain itu Inggeris. */
fun tx(ms: String, en: String): String = if (Bhs.kod == "ms") ms else en

private fun semuaOk(set: (String, Int) -> Unit, j: JSONObject, ok: String) { if (j.optBoolean("ok")) set(ok, 1) else set(j.ralat(), 2) }

private fun kunciLagi(set: (String, Int) -> Unit): Boolean { if (Sesi.buka()) return false; set(t("terkunci"), 3); return true }

/* ---------- Kod QR Wi-Fi ---------- */
@Composable
fun QrWifi(ssid: String, kata: String) {
    fun e(s: String) = s.replace("\\", "\\\\").replace(";", "\\;").replace(",", "\\,").replace(":", "\\:").replace("\"", "\\\"")
    val teks = if (kata.isBlank()) "WIFI:T:nopass;S:${e(ssid)};;" else "WIFI:T:WPA;S:${e(ssid)};P:${e(kata)};;"
    val m = remember(teks) {
        try {
            val h = mapOf(com.google.zxing.EncodeHintType.MARGIN to 0, com.google.zxing.EncodeHintType.ERROR_CORRECTION to com.google.zxing.qrcode.decoder.ErrorCorrectionLevel.M)
            QRCodeWriter().encode(teks, BarcodeFormat.QR_CODE, 0, 0, h)
        } catch (_: Exception) { null }
    } ?: return
    val ungu = Color(0xFF5B21B6); val merah = Color(0xFFBE185D); val biru = Color(0xFF0E7490)
    val bingkai = androidx.compose.ui.graphics.Brush.linearGradient(listOf(Color(0xFFEC4899), Color(0xFF8B5CF6), Color(0xFF22D3EE)))
    Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        Box(Modifier.size(136.dp).clip(androidx.compose.foundation.shape.RoundedCornerShape(20.dp)).background(bingkai).padding(4.dp)
            .clip(androidx.compose.foundation.shape.RoundedCornerShape(16.dp)).background(Color.White).padding(9.dp)) {
            Canvas(Modifier.fillMaxSize()) {
                val n = m.width; val s = size.width / n
                val warna = androidx.compose.ui.graphics.Brush.linearGradient(listOf(ungu, merah, biru), Offset.Zero, Offset(size.width, size.height))
                fun dalamMata(x: Int, y: Int) = (x < 7 && y < 7) || (x >= n - 7 && y < 7) || (x < 7 && y >= n - 7)
                for (y in 0 until n) for (x in 0 until n) if (m.get(x, y) && !dalamMata(x, y))
                    drawRoundRect(warna, Offset(x * s, y * s), Size(s + 0.4f, s + 0.4f), androidx.compose.ui.geometry.CornerRadius(s * 0.2f))
                listOf(0 to 0, n - 7 to 0, 0 to n - 7).forEach { (cx, cy) ->
                    val o = Offset(cx * s, cy * s)
                    drawRoundRect(ungu, o, Size(7 * s, 7 * s), androidx.compose.ui.geometry.CornerRadius(s * 0.6f))
                    drawRoundRect(Color.White, Offset(o.x + s, o.y + s), Size(5 * s, 5 * s), androidx.compose.ui.geometry.CornerRadius(s * 0.42f))
                    drawRoundRect(if (cx == 0 && cy == 0) merah else biru, Offset(o.x + 2 * s, o.y + 2 * s), Size(3 * s, 3 * s), androidx.compose.ui.geometry.CornerRadius(s * 0.3f))
                }
            }
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Teks("📶 " + ssid, 15, Tema.pal.teks, true)
            Sub(if (kata.isBlank()) tx("🔓 Tanpa kata laluan", "🔓 No password") else "🔑 " + kata)
            Sub(tx("Imbas dengan kamera telefon untuk terus sambung.", "Scan with a phone camera to connect."))
        }
    }
}

/* ---------- Wi-Fi dan APN ---------- */
@Composable
fun WifiApn() {
    var wl by remember { mutableStateOf(listOf<JSONObject>()) }
    var al by remember { mutableStateOf(listOf<JSONObject>()) }
    var msg by remember { mutableStateOf("") }
    var mj by remember { mutableStateOf(0) }
    val scope = rememberCoroutineScope()
    suspend fun muat() {
        val w = Api.skrip("xtra.sh", "wifi_get"); if (w.optBoolean("ok")) wl = w.a("wifi").objs() else { msg = w.ralat(); mj = 2 }
        val a = Api.skrip("xtra.sh", "apn_get"); if (a.optBoolean("ok")) al = a.a("apn").objs()
    }
    LaunchedEffect(Unit) { muat() }
    Kad(t("wifi_apn"), ikon = "📶") {
        Sub(tx("Tukar nama dan kata laluan Wi-Fi. Wi-Fi akan dimuat semula sebentar selepas simpan.", "Change the Wi-Fi name and password. Wi-Fi reloads briefly after saving."))
        if (wl.isEmpty()) Sub(tx("Tiada Wi-Fi ditemui.", "No Wi-Fi found."))
        wl.forEach { o ->
            val sec = o.optString("sec")
            var s by remember(sec, o.optString("ssid")) { mutableStateOf(o.optString("ssid")) }
            var k by remember(sec, o.optString("key")) { mutableStateOf(o.optString("key")) }
            var qr by remember(sec) { mutableStateOf(false) }
            Cip(o.optString("band").ifBlank { sec } + (if (o.optString("ch").isNotBlank()) " · ch " + o.optString("ch") else ""), Tema.pal.ac)
            Medan(s, { s = it }, "SSID")
            if (o.optString("enc") != "none") Medan(k, { k = it }, tx("Kata laluan Wi-Fi", "Wi-Fi password"))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Btn(t("simpan")) { if (!kunciLagi { a, b -> msg = a; mj = b }) scope.launch { semuaOk({ a, b -> msg = a; mj = b }, Api.skrip("xtra.sh", "wifi_set", sec, s, k), t("disimpan")) } }
                Btn("QR", sekunder = true) { qr = !qr }
            }
            if (qr) QrWifi(s, if (o.optString("enc") == "none") "" else k)
        }
        Mesej(msg, mj)
    }
    Kad("APN / SIM", ikon = "📡") {
        Sub(tx("APN operator. Ubah hanya jika data tidak berfungsi. Sambungan data akan dimulakan semula.", "Carrier APN. Change only if data does not work. The data connection restarts."))
        if (al.isEmpty()) Sub(tx("Tiada tetapan APN ditemui pada modem ini.", "No APN setting found on this modem."))
        al.forEach { o ->
            val sec = o.optString("sec")
            var v by remember(sec, o.optString("apn")) { mutableStateOf(o.optString("apn")) }
            Medan(v, { v = it }, "APN (" + sec + ")")
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("internet", "unifi", "celcom3g", "diginet", "my3g").forEach { p -> Cip(p, Tema.pal.ac2) { v = p } }
            }
            Btn(t("simpan")) { if (!kunciLagi { a, b -> msg = a; mj = b }) scope.launch { semuaOk({ a, b -> msg = a; mj = b }, Api.skrip("xtra.sh", "apn_set", sec, v), t("disimpan")) } }
        }
    }
}

/* ---------- Data setiap peranti ---------- */
@Composable
fun DataPeranti() {
    var l by remember { mutableStateOf(listOf<JSONObject>()) }
    var msg by remember { mutableStateOf("") }
    var mj by remember { mutableStateOf(0) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(Unit) {
        while (true) {
            val j = Api.skrip("xtra.sh", "use")
            if (j.optBoolean("ok")) { l = j.a("usage").objs().sortedByDescending { it.optDouble("up") + it.optDouble("down") }; msg = "" } else { msg = j.ralat(); mj = 2 }
            delay(5000)
        }
    }
    Kad(t("data_peranti"), ikon = "📊") {
        Sub(tx("Jumlah data setiap peranti sejak pemantauan dimulakan (set semula bila modem dimulakan semula).", "Data used per device since monitoring started (resets when the modem restarts)."))
        val mx = (l.maxOfOrNull { it.optDouble("up") + it.optDouble("down") } ?: 0.0).coerceAtLeast(1.0)
        l.forEach { o ->
            val jum = o.optDouble("up") + o.optDouble("down")
            Baris(o.optString("name").ifBlank { o.optString("ip") }, saizB(jum))
            Bar((jum / mx).toFloat(), false)
            Sub("↓ " + saizB(o.optDouble("down")) + "   ↑ " + saizB(o.optDouble("up")) + "   " + o.optString("ip"))
        }
        if (l.isEmpty() && msg.isEmpty()) Sub(t("memuatkan"))
        Btn(tx("Set semula kiraan", "Reset counters"), sekunder = true) { scope.launch { Api.skrip("xtra.sh", "use_reset") } }
        Mesej(msg, mj)
    }
}

/* ---------- WoL, DNS, port forward ---------- */
@Composable
fun RangkaianLanjut() {
    var msg by remember { mutableStateOf("") }
    var mj by remember { mutableStateOf(0) }
    val scope = rememberCoroutineScope()
    val set = { a: String, b: Int -> msg = a; mj = b }
    var peranti by remember { mutableStateOf(listOf<JSONObject>()) }
    var mac by remember { mutableStateOf("") }
    var auto by remember { mutableStateOf(true) }
    var d1 by remember { mutableStateOf("") }
    var d2 by remember { mutableStateOf("") }
    var pf by remember { mutableStateOf(listOf<JSONObject>()) }
    var nm by remember { mutableStateOf("") }
    var pr by remember { mutableStateOf("tcp") }
    var lp by remember { mutableStateOf("") }
    var ip by remember { mutableStateOf("") }
    var dp by remember { mutableStateOf("") }
    suspend fun muat() {
        val p = Api.skrip("dev.sh", "list"); if (p.optBoolean("ok")) peranti = p.a("peranti").objs()
        val d = Api.skrip("xtra.sh", "dns_get"); if (d.optBoolean("ok")) { auto = d.optBoolean("auto"); val x = d.optString("dns").split(" ").filter { it.isNotBlank() }; d1 = x.getOrElse(0) { "" }; d2 = x.getOrElse(1) { "" } }
        val f = Api.skrip("xtra.sh", "pf_list"); if (f.optBoolean("ok")) pf = f.a("pf").objs()
    }
    LaunchedEffect(Unit) { muat() }
    Kad("Wake-on-LAN", ikon = "⏻") {
        Sub(tx("Bangunkan PC atau peranti dalam rangkaian rumah.", "Wake a PC or device on your home network."))
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            peranti.forEach { Cip(it.optString("nama").ifBlank { it.optString("host").ifBlank { it.optString("ip") } }, Tema.pal.ac) { mac = it.optString("mac") } }
        }
        Medan(mac, { mac = it }, "MAC (aa:bb:cc:dd:ee:ff)")
        Btn(tx("Hantar paket bangun", "Send wake packet")) { if (!kunciLagi(set)) scope.launch { semuaOk(set, Api.skrip("xtra.sh", "wol", mac.trim()), tx("Paket dihantar.", "Packet sent.")) } }
    }
    Kad("DNS", ikon = "🧭") {
        Sub(tx("DNS sambungan data modem. Auto = ikut operator.", "Modem WAN DNS. Auto = use the carrier's."))
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Cip("Auto", Tema.pal.ac) { auto = true; d1 = ""; d2 = "" }
            Cip("Cloudflare", Tema.pal.ac2) { auto = false; d1 = "1.1.1.1"; d2 = "1.0.0.1" }
            Cip("Google", Tema.pal.ac2) { auto = false; d1 = "8.8.8.8"; d2 = "8.8.4.4" }
            Cip("AdGuard", Tema.pal.ac2) { auto = false; d1 = "94.140.14.14"; d2 = "94.140.15.15" }
        }
        Medan(d1, { d1 = it; auto = it.isBlank() }, "DNS 1"); Medan(d2, { d2 = it }, "DNS 2")
        Btn(t("simpan")) { if (!kunciLagi(set)) scope.launch { semuaOk(set, if (auto || d1.isBlank()) Api.skrip("xtra.sh", "dns_set", "auto") else Api.skrip("xtra.sh", "dns_set", d1.trim(), d2.trim()), t("disimpan")) } }
    }
    Kad("Port forward", ikon = "🔀") {
        Sub(tx("Buka port dari internet ke peranti dalam rumah (CCTV, pelayan, permainan).", "Open a port from the internet to a device at home (CCTV, server, games)."))
        pf.forEach { o ->
            Baris(o.optString("nama"), o.optString("proto") + " " + o.optString("luar") + " → " + o.optString("ip") + ":" + o.optString("dalam"))
            Btn(t("padam"), sekunder = true) { if (!kunciLagi(set)) scope.launch { semuaOk(set, Api.skrip("xtra.sh", "pf_del", o.optString("sec")), t("disimpan")); muat() } }
        }
        Medan(nm, { nm = it }, tx("Nama", "Name"))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { listOf("tcp", "udp", "tcp udp").forEach { Cip(it, if (pr == it) Tema.pal.ac else Tema.pal.sub) { pr = it } } }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Medan(lp, { lp = it.filter { c -> c.isDigit() }.take(5) }, tx("Port luar", "External port"), Modifier.weight(1f), nombor = true)
            Medan(dp, { dp = it.filter { c -> c.isDigit() }.take(5) }, tx("Port dalam", "Internal port"), Modifier.weight(1f), nombor = true)
        }
        Medan(ip, { ip = it }, tx("IP peranti (cth 192.168.1.50)", "Device IP (e.g. 192.168.1.50)"))
        Btn(tx("Tambah peraturan", "Add rule")) {
            if (!kunciLagi(set)) scope.launch { semuaOk(set, Api.skrip("xtra.sh", "pf_add", nm.trim(), pr, lp, ip.trim(), dp), t("disimpan")); muat() }
        }
        Mesej(msg, mj)
    }
}

/* ---------- Log dan terminal ---------- */
@Composable
fun LogTerminal() {
    var log by remember { mutableStateOf("") }
    var tapis by remember { mutableStateOf("") }
    var cmd by remember { mutableStateOf("") }
    var out by remember { mutableStateOf("") }
    var jalan by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    suspend fun muat() { val j = Api.skrip("xtra.sh", "log", "150"); log = if (j.optBoolean("ok")) j.optString("log") else j.ralat() }
    LaunchedEffect(Unit) { muat() }
    Kad(tx("Log sistem", "System log"), ikon = "📜") {
        Medan(tapis, { tapis = it }, tx("Tapis (cth wan, netwrt)", "Filter (e.g. wan, netwrt)"))
        val baris = log.split("\n").filter { tapis.isBlank() || it.contains(tapis, true) }.takeLast(120)
        Box(Modifier.fillMaxWidth().height(260.dp).background(Color(0xFF0A0F14)).verticalScroll(rememberScrollState(), reverseScrolling = true).padding(8.dp)) {
            Text(baris.joinToString("\n"), color = Color(0xFF9EE6B0), fontSize = 10.sp, fontFamily = FontFamily.Monospace)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Btn(tx("Muat semula", "Refresh")) { scope.launch { muat() } }
            val ctx = LocalContext.current
            Btn(tx("Kongsi", "Share"), sekunder = true) { ctx.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, baris.joinToString("\n")), "NetWrt")) }
        }
    }
    Kad(tx("Terminal ringkas", "Quick terminal"), ikon = "⌨️") {
        Sub(tx("Jalankan arahan sebagai root pada modem. Berhati-hati.", "Run a command as root on the modem. Be careful."))
        Medan(cmd, { cmd = it }, tx("Arahan (cth: uptime)", "Command (e.g. uptime)"))
        Btn(if (jalan) t("sedang_berjalan") else tx("Jalankan", "Run"), aktif = !jalan && cmd.isNotBlank()) {
            if (!Sesi.buka()) out = t("terkunci") else scope.launch {
                jalan = true
                out = try { withContext(Dispatchers.IO) { Ssh.run(cmd, null, 30) } } catch (e: Exception) { e.message ?: "Ralat" }
                jalan = false
            }
        }
        if (out.isNotEmpty()) Box(Modifier.fillMaxWidth().height(200.dp).background(Color(0xFF0A0F14)).verticalScroll(rememberScrollState()).padding(8.dp)) {
            Text(out.take(8000), color = Color(0xFFE6EDF3), fontSize = 11.sp, fontFamily = FontFamily.Monospace)
        }
    }
}

/* ---------- Wi-Fi tetamu ---------- */
@Composable
fun Tetamu() {
    var on by remember { mutableStateOf(false) }
    var ssid by remember { mutableStateOf(tx("NetWrt-Tetamu", "NetWrt-Guest")) }
    var kata by remember { mutableStateOf("") }
    var min by remember { mutableStateOf("") }
    var left by remember { mutableStateOf(0) }
    var perluReboot by remember { mutableStateOf(false) }
    var msg by remember { mutableStateOf("") }
    var mj by remember { mutableStateOf(0) }
    val scope = rememberCoroutineScope()
    suspend fun muat() {
        val j = Api.skrip("xtra.sh", "guest_get")
        if (j.optBoolean("ok")) { on = j.optBoolean("on"); perluReboot = j.optBoolean("reboot"); left = j.optInt("left"); if (j.optString("ssid").isNotBlank()) ssid = j.optString("ssid"); if (j.optString("key").isNotBlank()) kata = j.optString("key") }
    }
    LaunchedEffect(Unit) { muat() }
    Kad(t("tetamu"), ikon = "🎫") {
        Sub(tx("Wi-Fi berasingan untuk tetamu dengan masa tamat automatik. Imbas kod QR untuk sambung.", "Separate guest Wi-Fi with an automatic expiry. Scan the QR code to connect."))
        if (!on && perluReboot) Mesej(tx("Perlu reboot modem sekali untuk mengaktifkan Wi-Fi tetamu (hanya kali pertama).", "Reboot the modem once to activate guest Wi-Fi (first time only)."), 3)
        if (on) Mesej(tx("Wi-Fi tetamu AKTIF", "Guest Wi-Fi ACTIVE") + if (left > 0) " · " + tx("tamat dalam ", "ends in ") + (if (left >= 86400) "${left / 86400} " + tx("hari ", "d ") else "") + (if (left >= 3600) "${left % 86400 / 3600} " + tx("jam ", "h ") else "") + "${left % 3600 / 60 + 1} min" else "", 1)
        Medan(ssid, { ssid = it }, "SSID"); Medan(kata, { kata = it }, tx("Kata laluan (8-63; kosong = tanpa kata laluan)", "Password (8-63; empty = no password)"))
        Sub(tx("Tamat selepas (semua 0 = tiada had masa):", "Expires after (all 0 = no time limit):"))
        val mn = min.toIntOrNull() ?: 0
        var hH by remember { mutableStateOf("") }; var hJ by remember { mutableStateOf("") }; var hM by remember { mutableStateOf("") }
        fun setM() { min = ((hH.toIntOrNull() ?: 0).coerceIn(0, 30) * 1440 + (hJ.toIntOrNull() ?: 0).coerceIn(0, 23) * 60 + (hM.toIntOrNull() ?: 0).coerceIn(0, 59)).toString() }
        LaunchedEffect(min) { if (min.isNotBlank() && min != "0" && hH.isEmpty() && hJ.isEmpty() && hM.isEmpty()) { val x = mn; if (x / 1440 > 0) hH = (x / 1440).toString(); if (x % 1440 / 60 > 0) hJ = (x % 1440 / 60).toString(); if (x % 60 > 0) hM = (x % 60).toString() } }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Medan(hH, { v -> hH = v.filter { c -> c.isDigit() }.take(2); setM() }, tx("Hari", "Days"), Modifier.weight(1f), nombor = true)
            Medan(hJ, { v -> hJ = v.filter { c -> c.isDigit() }.take(2); setM() }, tx("Jam", "Hours"), Modifier.weight(1f), nombor = true)
            Medan(hM, { v -> hM = v.filter { c -> c.isDigit() }.take(2); setM() }, tx("Minit", "Minutes"), Modifier.weight(1f), nombor = true)
        }
        Teks(tx("Kod tetamu berjangka masa", "Timed guest code"), 14, Tema.pal.teks, true)
        Sub(tx("Jana kata laluan rawak baharu dan hidupkan Wi-Fi tetamu untuk tempoh pilihan. Selepas tamat, Wi-Fi tetamu padam sendiri dan kod lama tidak sah.", "Generate a new random password and turn on guest Wi-Fi for a chosen period. When it ends, guest Wi-Fi turns off and the old code stops working."))
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            Sub(tx("Jana kod:", "Generate code:"))
            listOf(60 to "1 " + t("jam"), 180 to "3 " + t("jam"), 720 to "12 " + t("jam"), 1440 to "24 " + t("jam")).forEach { (m, n) ->
                Cip("⚡ " + n, Tema.pal.ac, titik = false) {
                    if (!kunciLagi { a, b -> msg = a; mj = b }) scope.launch {
                        val aksara = "ABCDEFGHJKMNPQRSTUVWXYZ23456789"; val kod = (1..8).map { aksara[java.security.SecureRandom().nextInt(aksara.length)] }.joinToString("")
                        kata = kod; min = m.toString(); hH = if (m >= 1440) (m / 1440).toString() else ""; hJ = if (m % 1440 / 60 > 0) (m % 1440 / 60).toString() else ""; hM = ""
                        semuaOk({ a, b -> msg = a; mj = b }, Api.skrip("xtra.sh", "guest_set", "1", ssid, kod, m.toString()), tx("Kod baharu: ", "New code: ") + kod); delay(1500); muat()
                    }
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Btn(tx("Hidupkan", "Turn on")) { if (!kunciLagi { a, b -> msg = a; mj = b }) scope.launch { semuaOk({ a, b -> msg = a; mj = b }, Api.skrip("xtra.sh", "guest_set", "1", ssid, kata, min.ifBlank { "0" }), if (kata.isEmpty()) tx("Wi-Fi tetamu terbuka (tanpa kata laluan)", "Guest Wi-Fi open (no password)") else t("disimpan")); delay(1500); muat() } }
            Btn(tx("Matikan", "Turn off"), sekunder = true) { if (!kunciLagi { a, b -> msg = a; mj = b }) scope.launch { semuaOk({ a, b -> msg = a; mj = b }, Api.skrip("xtra.sh", "guest_set", "0"), t("disimpan")); delay(1500); muat() } }
        }
        Mesej(msg, mj)
        if (on && (kata.length >= 8 || kata.isEmpty())) QrWifi(ssid, kata)
    }
}

/* ---------- Penyelesaian masalah satu ketukan ---------- */
@Composable
fun Diagnosis() {
    var d by remember { mutableStateOf<JSONObject?>(null) }
    var jalan by remember { mutableStateOf(false) }
    var msg by remember { mutableStateOf("") }
    var mj by remember { mutableStateOf(0) }
    val scope = rememberCoroutineScope()
    Kad(t("diagnosis"), ikon = "🩺") {
        Sub(tx("Semak sambungan data, internet, DNS dan isyarat, kemudian cadangkan pembetulan.", "Checks the data link, internet, DNS and signal, then suggests fixes."))
        Btn(if (jalan) t("sedang_berjalan") else tx("Semak sekarang", "Check now"), aktif = !jalan) { scope.launch { jalan = true; msg = ""; d = Api.skrip("xtra.sh", "diag", saat = 40); jalan = false } }
        d?.let { x ->
            if (!x.optBoolean("ok")) Mesej(x.ralat(), 2) else {
                val wan = x.optBoolean("wan"); val ping = x.optString("ping").toDoubleOrNull(); val dns = x.optBoolean("dns"); val rsrp = x.optString("rsrp").toIntOrNull()
                Baris(tx("Sambungan data (WAN)", "Data link (WAN)"), if (wan) "✅" else "❌")
                Baris("Internet (ping)", if (ping != null) "✅ ${ping.toInt()} ms" else "❌")
                Baris("DNS", if (dns) "✅" else "❌")
                Baris(tx("Isyarat", "Signal"), if (rsrp != null) "$rsrp dBm" + if (rsrp < -110) " ⚠️" else " ✅" else "—")
                if (!wan) { Mesej(tx("Sambungan data terputus. Cuba mulakan semula WAN.", "Data link is down. Try restarting WAN."), 2); Btn(tx("Mulakan semula WAN", "Restart WAN")) { scope.launch { semuaOk({ a, b -> msg = a; mj = b }, Api.skrip("xtra.sh", "diag_fix", "wan"), tx("Arahan dihantar. Semak semula dalam 30 saat.", "Sent. Check again in 30 s.")) } } }
                else if (ping == null) { Mesej(tx("WAN hidup tetapi tiada internet. Mulakan semula WAN atau semak SIM dan kuota.", "WAN is up but no internet. Restart WAN or check the SIM and quota."), 2); Btn(tx("Mulakan semula WAN", "Restart WAN")) { scope.launch { semuaOk({ a, b -> msg = a; mj = b }, Api.skrip("xtra.sh", "diag_fix", "wan"), tx("Arahan dihantar.", "Sent.")) } } }
                else if (!dns) { Mesej(tx("Internet ada tetapi DNS gagal. Mulakan semula DNS atau tukar DNS.", "Internet works but DNS fails. Restart DNS or change it."), 3); Btn(tx("Mulakan semula DNS", "Restart DNS")) { scope.launch { semuaOk({ a, b -> msg = a; mj = b }, Api.skrip("xtra.sh", "diag_fix", "dns"), tx("Selesai.", "Done.")) } } }
                else if (rsrp != null && rsrp < -110) Mesej(tx("Isyarat lemah. Alihkan modem ke tempat lebih tinggi atau dekat tingkap; guna Pencari Isyarat.", "Weak signal. Move the modem higher or near a window; use the Signal Finder."), 3)
                else if (ping > 150) Mesej(tx("Ping tinggi. Cuba ujian band terbaik atau pilih saluran lain.", "High ping. Try the best-band test."), 3)
                else Mesej(tx("Semuanya nampak baik.", "Everything looks good."), 1)
            }
        }
        Mesej(msg, mj)
    }
}

/* ---------- Pencari isyarat dengan bip ---------- */
@Composable
fun CariIsyarat() {
    var rsrp by remember { mutableStateOf<Int?>(null) }
    var sinr by remember { mutableStateOf<Int?>(null) }
    var terbaik by remember { mutableStateOf(-200) }
    var bunyi by remember { mutableStateOf(true) }
    var msg by remember { mutableStateOf("") }
    LaunchedEffect(Unit) {
        while (true) {
            val x = Api.skrip("apl.sh", "status", saat = 15)
            if (x.optBoolean("ok", true) && x.has("sys")) {
                val cell = x.o("cell"); val sig = x.o("sig")
                val sa = cell.a("sa_info").objs().firstOrNull() ?: cell.a("lte_info").objs().firstOrNull()
                val sg = sig.a("nr_info").objs().firstOrNull() ?: sig.a("lte_info").objs().firstOrNull() ?: JSONObject()
                val r = (if (sa != null) sa.optInt("rsrp", 0) else sg.optInt("rsrp", 0)).takeIf { it < 0 && it > -200 }
                sinr = (if (sa != null) sa.optInt("sinr", 99) else sg.optInt("snr", 99)).takeIf { it != 99 }
                rsrp = r; if (r != null && r > terbaik) terbaik = r; msg = ""
            } else msg = x.ralat()
            delay(1200)
        }
    }
    val tone = remember { try { ToneGenerator(AudioManager.STREAM_MUSIC, 90) } catch (_: Exception) { null } }
    DisposableEffect(Unit) { onDispose { tone?.release() } }
    LaunchedEffect(bunyi) {
        while (true) {
            val r = rsrp
            if (bunyi && r != null) {
                tone?.startTone(ToneGenerator.TONE_PROP_BEEP, 70)
                delay((150 + (((-70 - r).coerceIn(0, 50)) / 50f) * 1350).toLong())
            } else delay(500)
        }
    }
    Kad(t("cari_isyarat"), ikon = "📡") {
        Sub(tx("Alihkan modem perlahan-lahan. Bip makin laju bila isyarat makin kuat. Tunggu beberapa saat di setiap tempat.", "Move the modem slowly. Beeps speed up as the signal improves. Wait a few seconds at each spot."))
        val r = rsrp
        val p = if (r == null) 0f else ((r + 125f) / 55f).coerceIn(0f, 1f)
        val w = if (r == null) Tema.pal.sub else if (r >= -90) Tema.ok else if (r >= -105) Tema.amaran else Tema.buruk
        Gelang(p, r?.toString() ?: "—", "RSRP dBm" + if (sinr != null) " · SINR $sinr" else "", w, 190)
        Baris(tx("Terbaik setakat ini", "Best so far"), if (terbaik > -200) "$terbaik dBm" else "—")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Btn(if (bunyi) tx("🔊 Bunyi hidup", "🔊 Sound on") else tx("🔇 Bunyi mati", "🔇 Sound off"), sekunder = !bunyi) { bunyi = !bunyi }
            Btn(tx("Set semula terbaik", "Reset best"), sekunder = true) { terbaik = -200 }
        }
        Mesej(msg, 2)
    }
}

/* ---------- Laporan dan sejarah kelajuan ---------- */
@Composable
fun Laporan() {
    var teks by remember { mutableStateOf("") }
    var hist by remember { mutableStateOf(listOf<List<Double>>()) }
    var jalan by remember { mutableStateOf(true) }
    val ctx = LocalContext.current
    LaunchedEffect(Unit) {
        val s = Api.skrip("speed.sh", "get")
        hist = if (s.optBoolean("ok")) s.a("hist").let { h -> (0 until h.length()).mapNotNull { h.optJSONArray(it)?.nums() }.filter { it.size >= 4 } } else listOf()
        val d = Api.skrip("data.sh", "get")
        val hari = try { d.o("hari_vn").a("interfaces").getJSONObject(0).o("traffic").a("day").objs().takeLast(7).map { it.optDouble("rx") + it.optDouble("tx") } } catch (_: Exception) { listOf() }
        val st = Api.skrip("apl.sh", "status", saat = 20)
        val tujuh = hist.takeLast(7)
        val sb = StringBuilder()
        sb.append("📝 NetWrt · ").append(tx("Laporan mingguan", "Weekly report")).append("\n").append(SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault()).format(Date())).append("\n\n")
        if (hari.isNotEmpty()) sb.append("💾 ").append(tx("Data 7 hari: ", "7-day data: ")).append(saizB(hari.sum())).append(tx(" (purata ", " (avg ")).append(saizB(hari.sum() / hari.size)).append(tx("/hari)\n", "/day)\n"))
        if (tujuh.isNotEmpty()) sb.append("⚡ ").append(tx("Kelajuan purata: ↓ ", "Average speed: ↓ ")).append("%.1f".format(tujuh.map { it[1] }.average())).append(" Mbps  ↑ ").append("%.1f".format(tujuh.map { it[2] }.average())).append(" Mbps  ping ").append("%.0f".format(tujuh.map { it[3] }.average())).append(" ms\n")
        if (st.has("sys")) sb.append("⏱ ").append(tx("Hidup: ", "Uptime: ")).append(masaHidup(st.o("sys").optLong("up"))).append("\n📱 ").append(tx("Peranti: ", "Devices: ")).append(st.a("clients").length()).append("\n")
        teks = sb.toString(); jalan = false
    }
    Kad(t("laporan"), ikon = "📝") {
        if (jalan) Sub(t("memuatkan")) else {
            Text(teks, color = Tema.pal.teks, fontSize = 13.sp)
            Btn(tx("Kongsi laporan", "Share report")) { ctx.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, teks), "NetWrt")) }
        }
    }
    Kad(tx("Sejarah ujian kelajuan", "Speed test history"), ikon = "⚡") {
        if (hist.isEmpty()) Sub(tx("Belum ada ujian. Jalankan ujian kelajuan di tab Rangkaian.", "No tests yet. Run a speed test in the Network tab."))
        hist.takeLast(15).reversed().forEach { h ->
            Baris(SimpleDateFormat("dd/MM HH:mm", Locale.getDefault()).format(Date(h[0].toLong() * 1000)), "↓ %.1f  ↑ %.1f  %.0f ms".format(h[1], h[2], h[3]))
        }
    }
}
