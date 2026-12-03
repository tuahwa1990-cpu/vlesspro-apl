package com.vlesspro.pemasang

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.net.HttpURLConnection
import java.net.URL

/** Bantuan rangkaian telefon: WiFi atau data mudah alih. */
object Rangkaian {
    private fun cm(ctx: Context) = ctx.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager

    /** "wifi", "data" atau "tiada" untuk rangkaian lalai telefon sekarang. */
    fun jenis(ctx: Context): String {
        val m = cm(ctx)
        val c = m.getNetworkCapabilities(m.activeNetwork) ?: return "tiada"
        return when {
            c.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "wifi"
            c.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "data"
            else -> "tiada"
        }
    }

    /** Rangkaian WiFi yang sedang bersambung (walaupun Android tidak menjadikannya lalai). */
    fun wifi(ctx: Context): Network? {
        val m = cm(ctx)
        return m.allNetworks.firstOrNull { m.getNetworkCapabilities(it)?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true }
    }

    /** Tunggu sehingga WiFi wujud. Kembali benar jika ada. */
    fun tungguWifi(ctx: Context, saat: Int): Boolean {
        var n = 0
        while (n < saat * 2) {
            if (wifi(ctx) != null) return true
            Thread.sleep(500)
            n++
        }
        return wifi(ctx) != null
    }

    /** Ikat semua sambungan apl kepada WiFi supaya tidak lompat ke data mudah alih. */
    fun ikat(ctx: Context) {
        try { cm(ctx).bindProcessToNetwork(wifi(ctx)) } catch (_: Exception) {}
    }

    fun lepas(ctx: Context) {
        try { cm(ctx).bindProcessToNetwork(null) } catch (_: Exception) {}
    }

    /** Ralat yang menunjukkan sambungan ke modem terputus di tengah jalan. */
    fun putus(e: Exception): Boolean {
        val m = (e.message ?: "").lowercase()
        return "session is down" in m || "socket is not established" in m || "connection reset" in m ||
            "broken pipe" in m || "timeout" in m || "unreachable" in m || "connection refused" in m
    }
}

/** Ujian sambungan satu butang: telefon, WiFi, VLESS Pro dan IP keluar. */
object Ujian {
    fun jalan(ctx: Context): List<Pair<Color, String>> {
        val h = ArrayList<Pair<Color, String>>()
        val jenis = Rangkaian.jenis(ctx)
        h += when (jenis) {
            "wifi" -> Wr.ok to Bhs.t("Telefon disambung ke WiFi.")
            "data" -> Wr.bad to Bhs.t("Telefon guna data mudah alih, bukan WiFi modem. Trafik tidak melalui modem.")
            else -> Wr.bad to Bhs.t("Telefon tiada sambungan internet.")
        }
        val st = try { Modem.status() } catch (e: Exception) {
            h += Wr.bad to Bhs.t("Tidak dapat hubungi modem.")
            return h
        }
        val vless = st.optString("mode") == "vless" && st.optBoolean("vless")
        h += if (vless) Wr.ok to Bhs.t("VLESS Pro hidup.")
        else Wr.wn to Bhs.t("VLESS Pro tidak aktif. Trafik guna Xray Sedia Ada atau SIM asal.")

        // IP melalui WiFi modem (dipaksa) dan IP lalai telefon (yang digunakan apl lain).
        fun ipLuar(n: Network?): Pair<String, Long> {
            return try {
                val t0 = System.currentTimeMillis()
                val u = URL("https://api.ipify.org")
                val c = (if (n != null) n.openConnection(u) else u.openConnection()) as HttpURLConnection
                c.connectTimeout = 6000
                c.readTimeout = 6000
                val ip = c.inputStream.bufferedReader().use { it.readText() }.trim()
                ip to (System.currentTimeMillis() - t0)
            } catch (_: Exception) { "" to -1L }
        }
        val wf = Rangkaian.wifi(ctx)
        val (ipWifi, msWifi) = if (wf != null) ipLuar(wf) else ("" to -1L)
        val (ipLalai, msLalai) = ipLuar(null)
        val tel = ipWifi.ifEmpty { ipLalai }
        val ms = if (ipWifi.isNotEmpty()) msWifi else msLalai
        if (tel.isEmpty()) {
            h += Wr.bad to Bhs.t("Telefon tidak dapat capai internet.")
            return h
        }
        h += Wr.tx to (if (ipWifi.isNotEmpty()) Bhs.f("IP melalui WiFi modem: {0} ({1} ms)", ipWifi, msWifi) else Bhs.f("IP telefon: {0} ({1} ms)", ipLalai, msLalai))
        if (ipWifi.isNotEmpty() && ipLalai.isNotEmpty() && ipWifi != ipLalai)
            h += Wr.bad to Bhs.f("Apl lain pada telefon guna IP {0}, bukan WiFi modem. Matikan data mudah alih.", ipLalai)

        val info = try { Modem.obj("/api/ip?force=1") } catch (_: Exception) { null }
        val ipM = info?.optString("ip").orEmpty()
        val neg = info?.optString("country").orEmpty()
        if (vless) {
            if (ipM.isEmpty()) h += Wr.wn to Bhs.t("IP keluar VLESS belum dapat disemak.")
            else if (tel == ipM) h += Wr.ok to Bhs.f("WiFi modem melalui VLESS Pro. IP keluar: {0} {1}", ipM, neg).trim()
            else h += Wr.bad to Bhs.f("IP telefon berbeza daripada IP VLESS ({0}). Trafik ini tidak melalui VLESS Pro.", ipM)
        } else {
            h += Wr.tx to Bhs.t("Trafik guna sambungan asal, bukan VLESS Pro.")
        }
        return h
    }
}

/** IP awam peranti ini (melalui WiFi modem jika ada). Kosong jika gagal. */
fun ipSaya(ctx: Context): String {
    val n = Rangkaian.wifi(ctx)
    return try {
        val u = URL("https://api.ipify.org")
        val c = (if (n != null) n.openConnection(u) else u.openConnection()) as HttpURLConnection
        c.connectTimeout = 6000
        c.readTimeout = 6000
        c.inputStream.bufferedReader().use { it.readText() }.trim()
    } catch (_: Exception) { "" }
}

/** Ujian melalui VLESS dan/atau data SIM asal (dijalankan oleh modem). cepat = IP sahaja. sumber = tentukan dari mana internet peranti ini. */
fun ujiModem(ctx: Context, vias: List<String>, cepat: Boolean = false, sumber: Boolean = false): List<Pair<Color, String>> {
    val h = ArrayList<Pair<Color, String>>()
    val ips = HashMap<String, String>()
    val res = HashMap<String, org.json.JSONObject>()
    for (via in vias) {
        val nama = Bhs.t(if (via == "vless") "Melalui VLESS" else "Data SIM asal")
        val r = try { Modem.uji(via, cepat) } catch (e: Exception) { org.json.JSONObject() }
        res[via] = r
        if (r.optBoolean("ok")) ips[via] = r.optString("ip")
        if (cepat) continue
        if (!r.optBoolean("ok")) {
            val m = r.optString("msg").ifEmpty { "Tiada jawapan daripada modem" }
            h += Wr.bad to "$nama: " + Bhs.t("Gagal") + ". " + Bhs.t(m)
            if (r.has("kod")) h += Wr.tx to Bhs.t(if (r.optString("kod") == "off") "Tekan Sambung pada skrin Utama, kemudian uji semula." else if (via == "vless") "Node atau profil mungkin rosak. Cuba tukar profil lain." else "Semak liputan atau pakej data SIM.")
            continue
        }
        val ms = r.optInt("ms")
        val (v, w) = if (ms < 150) "Sangat baik" to Wr.ok else if (ms < 400) "Sederhana sahaja" to Wr.wn else "Agak perlahan" to Wr.bad
        h += w to "$nama: " + Bhs.t(v)
        h += Wr.tx to Bhs.f("Kependaman: {0} ms ({1}-{2}), kehilangan {3}%", ms, r.optInt("min"), r.optInt("max"), r.optInt("loss"))
        val k = r.optInt("kbps")
        if (k > 0) h += Wr.tx to Bhs.f("Kelajuan muat turun: {0}", if (k >= 1024) "%.1f MB/s".format(k / 1024.0) else "$k KB/s")
        val ip = r.optString("ip")
        if (ip.isNotEmpty()) h += Wr.tx to Bhs.f("IP awam: {0} {1}", ip, listOf(r.optString("country"), r.optString("isp")).filter { it.isNotEmpty() }.joinToString(" · "))
    }
    if (sumber && vias.size >= 2) {
        val v = ips["vless"].orEmpty()
        val m = ips["sim"].orEmpty()
        val vOk = res["vless"]?.optBoolean("ok") == true
        val mOk = res["sim"]?.optBoolean("ok") == true
        val vOff = res["vless"]?.optString("kod") == "off"
        val me = if (vOk && mOk) ipSaya(ctx) else ""
        val k: Triple<Color, String, String> =
            if (!vOk && !mOk) Triple(Wr.bad, "Tiada internet melalui VLESS dan SIM.", "Semak SIM, pakej data dan liputan isyarat.")
            else if (!vOk && vOff) Triple(Wr.wn, "SIM berfungsi, VLESS tidak aktif.", "Tekan Sambung pada skrin Utama, kemudian uji semula.")
            else if (!vOk) Triple(Wr.wn, "SIM berfungsi, tetapi VLESS aktif tanpa internet.", "Node atau profil mungkin rosak. Cuba tukar profil lain.")
            else if (!mOk) Triple(Wr.wn, "VLESS berfungsi, tetapi data SIM tiada jawapan.", "Semak liputan atau pakej data SIM. Jika modem memang disekat keluar terus, ini normal.")
            else if (me.isEmpty()) Triple(Wr.wn, "VLESS dan SIM berfungsi. Sumber internet peranti ini tidak dapat dipastikan.", "Peranti tidak dapat menyemak IP sendiri. Cuba lagi.")
            else if (v.isNotEmpty() && v == m) Triple(Wr.wn, "IP VLESS dan SIM sama, tidak dapat dibezakan.", "Mungkin mod TUN. VLESS dan SIM kedua-duanya berfungsi.")
            else if (me == v) Triple(Wr.ok, "Internet peranti ini melalui node VLESS.", "Semuanya berfungsi.")
            else if (me == m) Triple(Wr.wn, "Internet peranti ini melalui data SIM asal, bukan VLESS.", "VLESS berfungsi tetapi peranti ini tidak melaluinya. Semak mod VLESS atau tetapan peranti.")
            else Triple(Wr.wn, "IP peranti ini tidak sepadan dengan VLESS atau SIM modem. Mungkin guna WiFi atau VPN lain.", "Sambung peranti ke WiFi modem ini dan matikan VPN lain.")
        val top = listOf(k.first to (Bhs.t("Kesimpulan") + ": " + Bhs.t(k.second)), Wr.tx to Bhs.t(k.third),
            Wr.tx to Bhs.f("IP melalui VLESS: {0}", v.ifEmpty { "-" }),
            Wr.tx to Bhs.f("IP melalui data SIM: {0}", m.ifEmpty { "-" }),
            Wr.tx to Bhs.f("IP peranti ini: {0}", me.ifEmpty { "-" }))
        h.addAll(0, top)
    }
    return h
}

private data class PilUji(val nama: String, val vias: List<String>, val cepat: Boolean, val sumber: Boolean)

@Composable
fun KadUjian() {
    val ctx = LocalContext.current
    var jalan by remember { mutableStateOf(false) }
    var hasil by remember { mutableStateOf<List<Pair<Color, String>>>(emptyList()) }
    KadWr {
        Text("UJI SAMBUNGAN", color = Wr.mu, fontSize = 11.sp, letterSpacing = 1.sp)
        Spacer(Modifier.height(8.dp))
        Btn(if (jalan) "Sedang menguji ..." else "Uji sambungan", aktif = !jalan && St.status != null) {
            jalan = true; hasil = emptyList()
            Thread {
                try { hasil = Ujian.jalan(ctx) } catch (e: Exception) { hasil = listOf(Wr.bad to (Bhs.t("Ralat") + ": ${e.message ?: e.javaClass.simpleName}")) }
                jalan = false
            }.start()
        }
        Spacer(Modifier.height(6.dp))
        listOf(PilUji("Uji melalui VLESS", listOf("vless"), false, false), PilUji("Uji melalui data SIM asal", listOf("sim"), false, false),
            PilUji("Uji kedua-duanya", listOf("vless", "sim"), false, true), PilUji("Dari mana internet saya?", listOf("vless", "sim"), true, true)).forEach { p ->
            Btn(Bhs.t(p.nama), utama = false, aktif = !jalan && St.status != null) {
                jalan = true; hasil = emptyList()
                Thread {
                    try { hasil = ujiModem(ctx, p.vias, p.cepat, p.sumber) } catch (e: Exception) { hasil = listOf(Wr.bad to (Bhs.t("Ralat") + ": ${e.message ?: e.javaClass.simpleName}")) }
                    jalan = false
                }.start()
            }
        }
        hasil.forEach { (w, t) ->
            Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.Top) {
                Box(Modifier.padding(top = 5.dp).size(8.dp).clip(CircleShape).background(w))
                Spacer(Modifier.width(10.dp))
                Text(t, color = Wr.tx, fontSize = 13.sp)
            }
        }
    }
}
