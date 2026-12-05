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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Kekuatan kata laluan: 0 terlalu pendek, 1 lemah, 2 sederhana, 3 kuat. */
fun kekuatanKata(k: String): Int {
    if (k.length < 8) return 0
    var s = 0
    if (k.length >= 12) s++; if (k.length >= 16) s++
    if (k.any { it.isLowerCase() } && k.any { it.isUpperCase() }) s++
    if (k.any { it.isDigit() }) s++; if (k.any { !it.isLetterOrDigit() }) s++
    return if (s <= 2) 1 else if (s <= 3) 2 else 3
}
fun janaKataKuat(): String {
    val a = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz23456789@#%+="; val r = java.security.SecureRandom()
    return (1..16).map { a[r.nextInt(a.length)] }.joinToString("")
}
@Composable
fun KekuatanKata(k: String, jana: () -> Unit) {
    val v = kekuatanKata(k)
    val lbl = listOf(tx("Terlalu pendek", "Too short"), tx("Lemah", "Weak"), tx("Sederhana", "Fair"), tx("Kuat", "Strong"))[v]
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Teks(tx("Kekuatan: ", "Strength: ") + lbl, 12, if (v >= 3) Tema.ok else if (v == 2) Tema.amaran else Tema.buruk, true)
        Cip("🔑 " + tx("Jana kata laluan kuat", "Generate strong password"), Tema.pal.ac, titik = false) { jana() }
    }
}

/** Keselamatan Wi-Fi dan panel: WPS, cubaan kata laluan salah, peranti baharu, PMF, log masuk panel. */
@Composable
fun PerisaiWifi() {
    var j by remember { mutableStateOf<JSONObject?>(null) }
    var msg by remember { mutableStateOf("") }; var mj by remember { mutableStateOf(0) }
    var pmfTanya by remember { mutableStateOf<Boolean?>(null) }
    val scope = rememberCoroutineScope()
    var tiada by remember { mutableStateOf(false) }
    suspend fun muat() { val r = Api.skrip("selamat.sh", "status"); if (r.optBoolean("ok")) { j = r; tiada = false } else if (j == null) tiada = true }
    LaunchedEffect(Unit) { while (true) { muat(); delay(15000) } }
    fun act(vararg a: String) {
        if (!Sesi.buka()) { msg = t("terkunci"); mj = 3; return }
        scope.launch { msg = t("memproses"); mj = 3; val r = Api.skrip("selamat.sh", *a); if (r.optBoolean("ok")) { msg = t("disimpan"); mj = 1 } else { msg = r.ralat(); mj = 2 }; delay(800); muat() }
    }
    val fm = SimpleDateFormat("dd.MM HH:mm", Locale.getDefault())
    if (tiada) return
    Kad(tx("Keselamatan Wi-Fi & panel", "Wi-Fi & panel security"), ikon = "🛡️") {
        Sub(tx("Lindungi Wi-Fi dan panel modem daripada dicuri atau digodam.", "Protect your Wi-Fi and modem panel from being stolen or hacked."))
        val x = j
        if (x == null) { Sub(t("memuatkan")); Mesej(msg, mj); return@Kad }
        val enc = x.optJSONObject("enkripsi")
        enc?.keys()?.forEach { s -> val v = enc.optString(s)
            if (!Regex("^(psk2|sae|sae-mixed|psk2\\+.*)$").matches(v)) Mesej("⚠️ $s " + (if (v == "none") tx("terbuka tanpa kata laluan.", "is open with no password.") else tx("guna keselamatan WPA lama yang mudah dipecahkan.", "uses old WPA security that is easy to crack.")) + " " +
                tx("Tukar ke WPA2 atau WPA2/WPA3 dalam Konfigurasi Wi-Fi.", "Change to WPA2 or WPA2/WPA3 in Wi-Fi Configuration."), 2) }
        Baris("WPS", if (x.optString("wps") == "hidup") tx("Hidup", "On") else tx("Mati", "Off"), if (x.optString("wps") == "hidup") Tema.buruk else Tema.ok)
        Suis(tx("Pastikan WPS sentiasa mati", "Keep WPS always off"), x.optBoolean("wps_auto")) { v -> act("set", "wps", if (v) "1" else "0") }
        Suis(tx("Kesan dan sekat cubaan kata laluan Wi-Fi salah (5 kali dalam 10 minit, disekat 24 jam)", "Detect and block wrong Wi-Fi password attempts (5 times in 10 minutes, blocked for 24 hours)"), x.optBoolean("kesan")) { v -> act("set", "kesan", if (v) "1" else "0") }
        Suis(tx("Butang Luluskan atau Sekat dalam Telegram untuk peranti baharu", "Approve or Block buttons in Telegram for new devices"), x.optBoolean("tgperanti")) { v -> act("set", "tgperanti", if (v) "1" else "0") }
        Suis(tx("PMF: lindungi daripada serangan deauth", "PMF: protect against deauth attacks"), x.optBoolean("pmf")) { v -> pmfTanya = v }
        Suis(tx("Amaran Telegram setiap kali log masuk panel", "Telegram alert on every panel login"), x.optBoolean("panelnotif")) { v -> act("set", "panelnotif", if (v) "1" else "0") }
        Suis(tx("Sekat IP selepas 5 kali kata laluan panel atau SSH salah (15 minit)", "Block an IP after 5 wrong panel or SSH passwords (15 minutes)"), x.optBoolean("kunci")) { v -> act("set", "kunci", if (v) "1" else "0") }
        Sub("🔒 " + tx("Panel tidak boleh dibuka dari Wi-Fi tetamu (sentiasa aktif).", "The panel cannot be opened from guest Wi-Fi (always on)."))
        if (!x.optBoolean("tg")) Sub("⚠️ " + tx("Hidupkan Notifikasi Telegram untuk menerima amaran dan butang.", "Turn on Telegram Notifications to receive alerts and buttons."))

        val w = x.a("wifi_sekat").objs()
        Teks(tx("Disekat daripada Wi-Fi", "Blocked from Wi-Fi") + " (" + w.size + ")", 15, Tema.buruk, true, Modifier.padding(top = 8.dp))
        if (w.isEmpty()) Sub(tx("Tiada", "None"))
        w.forEach { d -> Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) { Teks(d.optString("nama"), 14, Tema.pal.teks, true); Sub(d.optString("mac") + "  ·  " + tx("hingga ", "until ") + fm.format(Date(d.optLong("tamat") * 1000))) }
            Cip(tx("Nyahsekat", "Unblock"), Tema.ok, titik = false) { act("nyahsekat_wifi", d.optString("mac")) } } }
        val ip = x.a("ip_sekat").objs()
        Teks(tx("IP disekat daripada panel", "IPs blocked from the panel") + " (" + ip.size + ")", 15, Tema.buruk, true, Modifier.padding(top = 8.dp))
        if (ip.isEmpty()) Sub(tx("Tiada", "None"))
        ip.forEach { d -> Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) { Teks(d.optString("ip") + d.optString("nama").let { if (it.isBlank()) "" else " ($it)" }, 14, Tema.pal.teks, true); Sub(tx("hingga ", "until ") + fm.format(Date(d.optLong("tamat") * 1000))) }
            Cip(tx("Nyahsekat", "Unblock"), Tema.ok, titik = false) { act("nyahsekat_ip", d.optString("ip")) } } }
        val lg = x.a("log").objs().reversed()
        Teks(tx("Log keselamatan", "Security log"), 15, Tema.pal.teks, true, Modifier.padding(top = 8.dp))
        if (lg.isEmpty()) Sub(tx("Tiada", "None"))
        lg.take(12).forEach { d -> Sub(fm.format(Date(d.optLong("masa") * 1000)) + "  " + d.optString("teks")) }
        Mesej(msg, mj)
    }
    pmfTanya?.let { v -> Sahkan(tx("Tukar tetapan PMF?", "Change PMF setting?"),
        tx("Wi-Fi utama akan dimuat semula sebentar dan peranti bersambung semula sendiri.", "Main Wi-Fi will reload briefly and devices will reconnect by themselves."),
        ya = { pmfTanya = null; act("pmf", if (v) "1" else "0") }, tidak = { pmfTanya = null }) }
}
