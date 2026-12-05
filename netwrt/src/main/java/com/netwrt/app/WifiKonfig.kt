package com.netwrt.app

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONObject

private fun namaEnc(e: String) = when (e) {
    "psk2" -> tx("WPA2-Personal (disyorkan)", "WPA2-Personal (recommended)")
    "sae-mixed" -> tx("WPA2/WPA3 (campuran)", "WPA2/WPA3 (mixed)")
    "sae" -> tx("WPA3 (paling selamat)", "WPA3 (most secure)")
    "psk-mixed" -> tx("WPA/WPA2 (peranti lama)", "WPA/WPA2 (older devices)")
    "none" -> tx("Terbuka (tanpa kata laluan)", "Open (no password)")
    else -> e
}

/** Konfigurasi Wi-Fi: sama seperti halaman Konfigurasi Wi-Fi pada panel (SSID, keselamatan, kata laluan, setiap jalur berasingan). */
@Composable
fun WifiKonfig() {
    var wl by remember { mutableStateOf(listOf<JSONObject>()) }
    var encs by remember { mutableStateOf(listOf("psk2", "none")) }
    var pend by remember { mutableStateOf(0) }
    var pulih by remember { mutableStateOf(false) }
    var muatan by remember { mutableStateOf(0) }
    var msg by remember { mutableStateOf("") }; var mj by remember { mutableStateOf(0) }
    var sibuk by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    suspend fun muat() {
        val w = Api.skrip("xtra.sh", "wifi_get")
        if (w.optBoolean("ok")) {
            wl = w.a("wifi").objs(); pend = w.optInt("pend"); if (w.optBoolean("reverted")) pulih = true
            encs = w.optString("encs", "psk2 none").split(" ").filter { it.isNotBlank() }.ifEmpty { listOf("psk2", "none") }
            muatan++
        } else { msg = w.ralat(); mj = 2 }
    }
    LaunchedEffect(Unit) { muat() }
    LaunchedEffect(pend) { if (pend > 0) { delay(1000); pend -= 1; if (pend == 0) { delay(4000); muat() } } }

    Kad(t("wifi_konfig"), ikon = "🔐") {
        Sub(tx("Tukar nama, keselamatan dan kata laluan setiap Wi-Fi. Simpan satu jalur tidak memutuskan jalur yang lain.", "Change the name, security and password of each Wi-Fi. Saving one band does not drop the other band."))
        if (pulih) Mesej(tx("Perubahan keselamatan sebelum ini tidak disahkan dalam 3 minit, jadi tetapan lama dipulihkan.", "The previous security change was not confirmed within 3 minutes, so the old settings were restored."), 3)
        if (pend > 0) {
            Mesej(tx("Keselamatan Wi-Fi telah ditukar. Jika anda masih boleh guna internet, tekan Sahkan. Jika tidak disahkan, tetapan lama dipulihkan dalam ", "Wi-Fi security was changed. If you still have internet, tap Confirm. If not confirmed, the old settings are restored in ") + "${pend / 60}:${(pend % 60).toString().padStart(2, '0')}", 3)
            Btn(tx("Sahkan", "Confirm"), aktif = !sibuk) {
                scope.launch { sibuk = true; val r = Api.skrip("xtra.sh", "wifi_ok"); sibuk = false
                    if (r.optBoolean("ok")) { pend = 0; msg = tx("Tetapan keselamatan disahkan.", "Security settings confirmed."); mj = 1 } else { msg = r.ralat(); mj = 2 } }
            }
        }
        if (wl.isEmpty()) Sub(tx("Memuat…", "Loading…"))
        wl.forEach { o ->
            val sec = o.optString("sec")
            var s by remember(sec, muatan) { mutableStateOf(o.optString("ssid")) }
            var k by remember(sec, muatan) { mutableStateOf(o.optString("key")) }
            var e by remember(sec, muatan) { mutableStateOf(o.optString("enc").ifBlank { "psk2" }) }
            var qr by remember(sec) { mutableStateOf(false) }
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Cip(o.optString("band").ifBlank { sec }, Tema.pal.ac)
                if (o.optString("ch").isNotBlank()) Cip(tx("Saluran ", "Channel ") + o.optString("ch"), Tema.pal.ac2)
                if (o.optBoolean("off")) Cip(tx("Dimatikan", "Off"), Tema.amaran)
            }
            Medan(s, { s = it }, tx("Nama Wi-Fi (SSID)", "Wi-Fi name (SSID)"))
            Sub(tx("Keselamatan", "Security"))
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                encs.forEach { x -> Cip((if (x == e) "✓ " else "") + namaEnc(x), if (x == e) Tema.ok else Tema.pal.ac2) { e = x } }
            }
            if (e == "none") Mesej(tx("Amaran: sesiapa dalam jangkauan boleh sambung tanpa kata laluan.", "Warning: anyone in range can connect without a password."), 3)
            if (e == "sae") Sub(tx("Sesetengah peranti lama tidak menyokong WPA3. Jika tidak dapat sambung, pilih WPA2/WPA3 campuran.", "Some older devices do not support WPA3. If they cannot connect, choose WPA2/WPA3 mixed."))
            if (e != "none") { Medan(k, { k = it }, tx("Kata laluan (8-63 aksara)", "Password (8-63 characters)")); KekuatanKata(k) { k = janaKataKuat() } }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Btn(t("simpan"), aktif = !sibuk) {
                    if (!Sesi.buka()) { msg = t("terkunci"); mj = 3 }
                    else if (s.isBlank() || s.length > 32) { msg = tx("Nama Wi-Fi 1-32 aksara", "Wi-Fi name must be 1-32 characters"); mj = 2 }
                    else if (e != "none" && (k.length < 8 || k.length > 63)) { msg = tx("Kata laluan 8-63 aksara", "Password must be 8-63 characters"); mj = 2 }
                    else scope.launch {
                        sibuk = true; msg = tx("Menyimpan…", "Saving…"); mj = 3
                        val r = Api.skrip("xtra.sh", "wifi_set", sec, s, if (e == "none") "" else k, e)
                        sibuk = false
                        if (!r.optBoolean("ok")) { msg = r.ralat(); mj = 2 }
                        else if (r.optInt("pend") > 0) { pend = r.optInt("pend"); msg = tx("Disimpan. Sila sahkan dalam 3 minit.", "Saved. Please confirm within 3 minutes."); mj = 3 }
                        else { msg = tx("Disimpan. Wi-Fi ini dimuat semula sebentar; sambung semula jika telefon terputus.", "Saved. This Wi-Fi reloads briefly; reconnect if your phone drops."); mj = 1 }
                    }
                }
                Btn("QR", sekunder = true) { qr = !qr }
            }
            if (qr) QrWifi(s, if (e == "none") "" else k)
        }
        Mesej(msg, mj)
    }
}
