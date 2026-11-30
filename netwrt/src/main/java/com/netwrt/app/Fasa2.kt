package com.netwrt.app

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Skor kesihatan rangkaian 0-100 dengan sebab setiap tolakan. */
class Kesihatan(val skor: Int, val sebab: List<Pair<Int, String>>)

fun kiraKesihatan(up: Boolean, ping: Double?, rsrp: Int?, sinr: Int?, suhu: Double, cpu: Float, ram: Double): Kesihatan {
    val s = ArrayList<Pair<Int, String>>()
    if (!up) s.add(40 to tx("Internet terputus. Cuba mulakan semula sambungan WAN atau semak SIM dan isyarat.", "Internet is down. Restart the WAN connection or check the SIM and signal."))
    else if (ping == null) s.add(20 to tx("Ping gagal. Sambungan mungkin tidak stabil.", "Ping failed. The connection may be unstable."))
    else if (ping > 200) s.add(25 to tx("Ping sangat tinggi (" + ping.toInt() + " ms). Cuba tukar band atau lokasi modem.", "Ping is very high (" + ping.toInt() + " ms). Try another band or move the modem."))
    else if (ping > 100) s.add(15 to tx("Ping tinggi (" + ping.toInt() + " ms).", "High ping (" + ping.toInt() + " ms)."))
    else if (ping > 50) s.add(5 to tx("Ping sederhana (" + ping.toInt() + " ms).", "Moderate ping (" + ping.toInt() + " ms)."))
    if (rsrp == null || rsrp >= 0 || rsrp < -140) s.add(30 to tx("Tiada bacaan isyarat. Semak SIM dan antena.", "No signal reading. Check the SIM and antennas."))
    else if (rsrp < -110) s.add(30 to tx("Isyarat sangat lemah ($rsrp dBm). Alihkan modem dekat tingkap atau guna Pencari isyarat.", "Very weak signal ($rsrp dBm). Move the modem near a window or use the Signal finder."))
    else if (rsrp < -100) s.add(18 to tx("Isyarat lemah ($rsrp dBm). Cuba alihkan modem.", "Weak signal ($rsrp dBm). Try moving the modem."))
    else if (rsrp < -90) s.add(8 to tx("Isyarat sederhana ($rsrp dBm).", "Fair signal ($rsrp dBm)."))
    if (sinr != null && sinr < 3 && rsrp != null && rsrp < 0) s.add(7 to tx("Hingar tinggi (SINR $sinr). Cuba kunci band lain.", "High noise (SINR $sinr). Try locking another band."))
    if (suhu > 85) s.add(20 to tx("Modem terlalu panas (" + suhu.toInt() + " °C). Pastikan berudara.", "Modem is too hot (" + suhu.toInt() + " °C). Improve ventilation."))
    else if (suhu > 70) s.add(8 to tx("Modem hangat (" + suhu.toInt() + " °C).", "Modem is warm (" + suhu.toInt() + " °C)."))
    if (cpu > 90f) s.add(8 to tx("CPU modem sangat sibuk (" + cpu.toInt() + "%).", "Modem CPU is very busy (" + cpu.toInt() + "%)."))
    if (ram > 90.0) s.add(6 to tx("Memori modem hampir penuh (" + ram.toInt() + "%).", "Modem memory almost full (" + ram.toInt() + "%)."))
    val skor = (100 - s.sumOf { it.first }).coerceIn(0, 100)
    return Kesihatan(skor, s.sortedByDescending { it.first })
}

fun labelKesihatan(skor: Int) = if (skor >= 85) tx("Cemerlang", "Excellent") else if (skor >= 70) tx("Baik", "Good") else if (skor >= 50) tx("Sederhana", "Fair") else tx("Perlu perhatian", "Needs attention")

@Composable
fun BakiUssd() {
    var kod by remember { mutableStateOf("") }
    var hasil by remember { mutableStateOf("") }
    var mentah by remember { mutableStateOf("") }
    var sibuk by remember { mutableStateOf(false) }
    var msg by remember { mutableStateOf("") }; var mj by remember { mutableStateOf(0) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(Unit) { val j = Api.skrip("ussd.sh", "get"); if (j.optBoolean("ok")) kod = j.optString("kod") }
    Kad(tx("Semak baki (USSD)", "Check balance (USSD)"), ikon = "💳") {
        Sub(tx("Hantar kod USSD pembekal SIM anda terus dari modem dan lihat balasannya di sini. Kod boleh berbeza mengikut pembekal dan pelan, jadi ubah jika perlu.", "Send your SIM provider's USSD code from the modem and see the reply here. Codes can differ by provider and plan, so edit if needed."))
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("Digi *126#" to "*126#", "Maxis *124#" to "*124#", "Celcom *118#" to "*118#", "redONE *123#" to "*123#").forEach { (n, k) -> Pilih(n, kod == k) { kod = k } }
        }
        Medan(kod, { kod = it.filter { c -> c.isDigit() || c == '*' || c == '#' }.take(24) }, tx("Kod USSD", "USSD code"))
        Btn(if (sibuk) t("menyemak") else tx("Semak sekarang", "Check now"), aktif = !sibuk && kod.isNotBlank()) {
            if (!Sesi.buka()) { msg = t("terkunci"); mj = 3 } else scope.launch {
                sibuk = true; hasil = ""; mentah = ""; msg = tx("Menghantar kod, sila tunggu sehingga 15 saat...", "Sending code, please wait up to 15 seconds..."); mj = 3
                Api.skrip("ussd.sh", "set", kod)
                val r = Api.skrip("ussd.sh", "send", kod, saat = 60)
                sibuk = false
                if (r.optBoolean("ok")) { hasil = r.optString("teks"); msg = ""; mj = 0 } else { msg = r.ralat(); mj = 2; mentah = r.optString("mentah") }
            }
        }
        if (hasil.isNotBlank()) { Teks(tx("Balasan", "Reply"), 14, Tema.pal.teks, true); Teks(hasil, 15, Tema.ok) }
        Mesej(msg, mj)
        if (mentah.isNotBlank()) Sub(tx("Respons modem: ", "Modem response: ") + mentah)
        Sub(tx("Ciri eksperimen: sesetengah modem tidak memulangkan balasan USSD melalui arahan AT.", "Experimental: some modems do not return USSD replies through AT commands."))
    }
}

@Composable
fun AksesJauh() {
    val ctx = LocalContext.current
    var ada by remember { mutableStateOf(true) }
    var jalan by remember { mutableStateOf(false) }
    var keadaan by remember { mutableStateOf("") }
    var ip by remember { mutableStateOf("") }
    var url by remember { mutableStateOf("") }
    var nama by remember { mutableStateOf("") }
    var sibuk by remember { mutableStateOf(false) }
    var msg by remember { mutableStateOf("") }; var mj by remember { mutableStateOf(0) }
    var tanya by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    fun isi(j: org.json.JSONObject) { jalan = j.optBoolean("jalan"); keadaan = j.optString("keadaan"); ip = j.optString("ip"); url = j.optString("url"); nama = j.optString("nama") }
    suspend fun muat() { val j = Api.skrip("akses.sh", "get"); if (j.optBoolean("ok")) { ada = true; isi(j) } else { ada = false; msg = j.ralat(); mj = 2 } }
    LaunchedEffect(Unit) { while (true) { muat(); delay(if (keadaan == "Running") 15000 else 4000) } }
    Kad(tx("Akses jauh (Tailscale)", "Remote access (Tailscale)"), ikon = "🌍") {
        Sub(tx("Urus modem dan peranti rumah (cth. CCTV) dari mana-mana tanpa buka port. Berfungsi walaupun SIM guna CGNAT.", "Reach the modem and home devices (e.g. CCTV) from anywhere without opening ports. Works even when the SIM uses CGNAT."))
        if (!ada) { Mesej(msg, 2); return@Kad }
        Baris(tx("Keadaan", "Status"), when (keadaan) { "Running" -> tx("Bersambung", "Connected"); "NeedsLogin" -> tx("Perlu log masuk", "Needs login"); "Stopped" -> tx("Dihentikan", "Stopped"); "" -> if (jalan) "-" else tx("Perkhidmatan mati", "Service off"); else -> keadaan }, if (keadaan == "Running") Tema.ok else Tema.amaran)
        if (ip.isNotBlank()) Baris(tx("IP Tailscale", "Tailscale IP"), ip)
        if (nama.isNotBlank()) Baris(tx("Nama peranti", "Device name"), nama)
        if (url.isNotBlank() && keadaan != "Running") {
            Mesej(tx("Buka pautan di bawah, log masuk ke akaun Tailscale anda, kemudian kembali ke sini.", "Open the link below, sign in to your Tailscale account, then come back here."), 3)
            Btn(tx("Buka pautan log masuk", "Open sign-in link")) { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
            Btn(tx("Salin pautan", "Copy link"), sekunder = true) { (ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("tailscale", url)) }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (keadaan != "Running") Btn(if (sibuk) tx("Menyambung...", "Connecting...") else tx("Sambung", "Connect"), aktif = !sibuk) {
                if (!Sesi.buka()) { msg = t("terkunci"); mj = 3 } else scope.launch {
                    sibuk = true; msg = tx("Memulakan Tailscale...", "Starting Tailscale..."); mj = 3
                    val r = Api.skrip("akses.sh", "login", saat = 60); sibuk = false
                    if (r.optBoolean("ok")) { isi(r); msg = ""; mj = 0 } else { msg = r.ralat(); mj = 2 }
                }
            } else Btn(tx("Putuskan", "Disconnect"), sekunder = true) { scope.launch { val r = Api.skrip("akses.sh", "down"); if (r.optBoolean("ok")) isi(r) } }
            if (keadaan == "Running" || url.isNotBlank()) Btn(tx("Log keluar akaun", "Sign out"), sekunder = true) { tanya = true }
        }
        Mesej(msg, mj)
        Sub(tx("Langkah: 1) Tekan Sambung dan log masuk. 2) Pasang apl Tailscale di telefon dengan akaun yang sama. 3) Dalam konsol admin Tailscale, benarkan laluan subnet untuk modem ini. Selepas itu buka NetWrt menggunakan IP modem biasa dari mana-mana.", "Steps: 1) Tap Connect and sign in. 2) Install the Tailscale app on your phone with the same account. 3) In the Tailscale admin console, approve the subnet route for this modem. After that open NetWrt with the normal modem IP from anywhere."))
    }
    if (tanya) Sahkan(tx("Log keluar akaun", "Sign out"), tx("Modem akan diputuskan daripada akaun Tailscale anda. Teruskan?", "The modem will be disconnected from your Tailscale account. Continue?"), {
        tanya = false; scope.launch { val r = Api.skrip("akses.sh", "logout"); if (r.optBoolean("ok")) { isi(r); msg = "" } }
    }, { tanya = false })
}
