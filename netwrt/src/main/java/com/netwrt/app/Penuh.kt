package com.netwrt.app

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.URL
import java.security.MessageDigest

private fun tm(set: (String, Int) -> Unit, j: JSONObject, ok: String) { if (j.optBoolean("ok")) set(ok, 1) else set(j.ralat(), 2) }

// ---------------- VLESS Pro ----------------
@Composable
fun VlessKad() {
    val ctx = LocalContext.current
    var d by remember { mutableStateOf<JSONObject?>(null) }
    var msg by remember { mutableStateOf("") }; var mj by remember { mutableStateOf(0) }
    val scope = rememberCoroutineScope()
    var tamat by remember { mutableStateOf("") }
    suspend fun muat() { val r = Api.skrip("apl.sh", "vless_status"); if (r.optBoolean("ok")) d = r else { msg = r.ralat(); mj = 2 }
        val l = Api.skrip("vllic.sh"); if (l.optBoolean("ok")) tamat = l.optString("exp") }
    LaunchedEffect(Unit) { while (true) { muat(); delay(6000) } }
    fun act(a: String, tunggu: Long) { scope.launch { msg = t("memproses"); mj = 3; val r = Api.skrip("apl.sh", "vless_act", a); delay(tunggu); muat(); tm({ x, y -> msg = x; mj = y }, r, t("arahan_dihantar")) } }
    Kad("VLESS Pro", ikon = "🛡️") {
        val x = d
        if (x == null) Sub(t("memuatkan")) else if (!x.optBoolean("pasang")) { Sub(t("vless_belum")); Btn(t("mula")) { act("start", 6000) } } else {
            Baris(t("servis_ui"), if (x.optBoolean("ui")) t("berjalan") else t("berhenti"), if (x.optBoolean("ui")) Tema.ok else Tema.buruk)
            val v = x.optString("vless") == "berjalan"
            Baris("VPN VLESS", if (v) t("berjalan") else t("berhenti"), if (v) Tema.ok else Tema.pal.sub)
            Baris(t("mod"), x.optString("mod").ifBlank { "-" })
            val ls = x.optString("lesen")
            Baris(t("lesen_vless"), if (ls == "active") t("aktif") else t("belum_aktif"), if (ls == "active") Tema.ok else Tema.amaran)
            if (ls == "active" && tamat.isNotEmpty()) Baris(tx("Tempoh lesen", "Licence period"), if (tamat == "0") tx("Seumur hidup", "Lifetime") else tx("Hingga ", "Until ") + tarikhLesen(tamat))
            Baris(t("id_peranti"), x.optString("id").ifBlank { "-" })
            Suis(t("auto_boot"), x.optBoolean("auto")) { v2 -> act(if (v2) "enable" else "disable", 1500) }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Btn(t("mula")) { act("start", 6000) }
                Btn(t("mula_semula"), sekunder = true) { act("restart", 7000) }
                Btn(t("henti"), sekunder = true) { act("stop", 2500) }
            }
            Btn(t("buka_vless"), aktif = x.optBoolean("ui"), mod = Modifier.fillMaxWidth()) { ctx.startActivity(Intent(ctx, VlessActivity::class.java).putExtra("url", "http://" + Ssh.host + ":" + x.optInt("port", 8990) + "/")) }
        }
        Mesej(msg, mj)
    }
}

// ---------------- Persediaan Pantas ----------------
@Composable
fun Persediaan() {
    var j by remember { mutableStateOf<JSONObject?>(null) }
    var p1 by remember { mutableStateOf("") }; var p2 by remember { mutableStateOf("") }
    var msg by remember { mutableStateOf("") }; var mj by remember { mutableStateOf(0) }
    val scope = rememberCoroutineScope()
    suspend fun muat() { val r = Api.skrip("apl.sh", "wiz_status"); if (r.optBoolean("ok")) j = r }
    LaunchedEffect(Unit) { muat() }
    val x = j
    if (x != null && x.optBoolean("selesai")) { Kad(t("persediaan"), ikon = "✅") { Mesej(t("persediaan_selesai"), 1) }; return }
    Kad(t("persediaan"), ikon = "✅") {
        Sub(t("persediaan_info"))
        Baris("1. " + t("kata_panel"), if (x?.optBoolean("kata_laluan") == true) "✓" else "-", if (x?.optBoolean("kata_laluan") == true) Tema.ok else Tema.amaran)
        Medan(p1, { p1 = it }, t("kata_baharu"), kata = true); Medan(p2, { p2 = it }, t("ulang_kata"), kata = true)
        Btn(t("tetapkan_kata")) {
            if (p1 != p2) { msg = t("kata_tak_sama"); mj = 2 } else if (p1.length < 6 || p1.length > 64) { msg = t("kata_panjang"); mj = 2 }
            else scope.launch {
                val r = Api.skrip("apl.sh", "wiz_pass", p1)
                if (r.optBoolean("ok")) { Ssh.tutup(); Ssh.pass = p1; if (Store.str("kata").isNotEmpty()) Store.put("kata", p1); p1 = ""; p2 = ""; msg = t("kata_ditetapkan"); mj = 1; muat() } else { msg = r.ralat(); mj = 2 }
            }
        }
        Baris("2. " + t("sandar_auto_pendek"), if (x?.optBoolean("sandaran") == true) "✓" else "-", if (x?.optBoolean("sandaran") == true) Tema.ok else Tema.amaran)
        Suis(t("pulih_selepas_reset"), x?.optBoolean("sandaran") == true) { v -> scope.launch { Api.skrip("backup.sh", "autoset", if (v) "1" else "0"); muat() } }
        Baris("3. " + t("lesen"), x?.optString("lesen")?.ifBlank { "-" } ?: "-")
        Sub(t("persediaan_lain"))
        Btn(t("tanda_selesai"), sekunder = true) { scope.launch { val r = Api.skrip("apl.sh", "wiz_done"); tm({ a, b -> msg = a; mj = b }, r, t("disimpan")); muat() } }
        Mesej(msg, mj)
    }
}

// ---------------- Sandar & pulih fail ----------------
@Composable
fun SandarFail() {
    val ctx = LocalContext.current
    var msg by remember { mutableStateOf("") }; var mj by remember { mutableStateOf(0) }
    var sibuk by remember { mutableStateOf(false) }
    var tanya by remember { mutableStateOf<Uri?>(null) }
    val scope = rememberCoroutineScope()
    val simpanFail = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/gzip")) { uri ->
        if (uri != null) scope.launch {
            sibuk = true; msg = t("mencipta_sandaran"); mj = 3
            try {
                val bytes = withContext(Dispatchers.IO) {
                    val r = Api.skrip("apl.sh", "bak_make", saat = 90)
                    if (!r.optBoolean("ok")) throw Exception(r.ralat())
                    val b = Ssh.runBytes("cat /tmp/netwrt-sandaran.tgz; rm -f /tmp/netwrt-sandaran.tgz", null, 120)
                    if (b.size < 20) throw Exception(t("sandaran_kosong"))
                    ctx.contentResolver.openOutputStream(uri)?.use { it.write(b) }
                    b.size
                }
                msg = t("sandaran_disimpan") + " (" + saizB(bytes.toDouble()) + ")"; mj = 1
            } catch (e: Exception) { msg = e.message ?: t("gagal"); mj = 2 }
            sibuk = false
        }
    }
    val pilihFail = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> if (uri != null) tanya = uri }
    Kad(t("sandaran_fail"), ikon = "📦") {
        Sub(t("sandaran_fail_info"))
        Btn(t("muat_turun_sandaran"), aktif = !sibuk) { simpanFail.launch("NetWrt-sandaran-AW1000-Ultra.tgz") }
        Btn(t("pulih_daripada_fail"), aktif = !sibuk, sekunder = true) { pilihFail.launch(arrayOf("*/*")) }
        Mesej(msg, mj)
    }
    val u = tanya
    if (u != null) Sahkan(t("pulih_daripada_fail"), t("pulih_fail_tanya"), {
        tanya = null
        scope.launch {
            sibuk = true; msg = t("memulihkan"); mj = 3
            try {
                val b = withContext(Dispatchers.IO) { ctx.contentResolver.openInputStream(u)?.use { it.readBytes() } ?: ByteArray(0) }
                if (b.isEmpty() || b.size > 30_000_000) throw Exception(t("fail_tidak_sah"))
                withContext(Dispatchers.IO) { Ssh.run("cat > /tmp/netwrt-up.tgz", b, 120) }
                val r = Api.skrip("apl.sh", "bak_restore", saat = 90)
                if (r.optBoolean("ok")) { msg = t("pulih_siap"); mj = 1 } else { msg = r.ralat(); mj = 2 }
            } catch (e: Exception) { msg = e.message ?: t("gagal"); mj = 2 }
            sibuk = false
        }
    }, { tanya = null })
}

// ---------------- Kemas kini panel penuh ----------------
@Composable
fun KemaskiniPenuh() {
    var info by remember { mutableStateOf<JSONObject?>(null) }
    var semasa by remember { mutableStateOf(Sesi.versi) }
    var boleh by remember { mutableStateOf(false) }
    var msg by remember { mutableStateOf("") }; var mj by remember { mutableStateOf(0) }
    var sibuk by remember { mutableStateOf(false) }
    var job by remember { mutableStateOf(false) }
    var reboot by remember { mutableStateOf(false) }
    var tanya by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    suspend fun status() { val r = Api.skrip("update.sh", "status"); if (r.optBoolean("ok")) { semasa = r.optString("semasa", semasa); boleh = r.optBoolean("sandaran") } }
    LaunchedEffect(Unit) { status() }
    LaunchedEffect(job) {
        while (job) {
            delay(3000)
            val r = Api.skrip("slot.sh", "job")
            msg = r.optString("tahap").ifBlank { t("memproses") }; mj = 3
            if (r.optBoolean("selesai")) {
                job = false; sibuk = false
                if (r.optBoolean("ok")) { msg = t("imej_siap"); mj = 1; reboot = true } else { msg = r.optString("ralat", t("gagal")); mj = 2 }
            }
        }
    }
    Kad(t("kemaskini_tajuk_panel"), ikon = "🔄") {
        val x = info
        Baris(t("versi_semasa"), semasa.ifBlank { "-" })
        if (x != null) {
            Baris(t("versi_terkini"), x.optString("terkini"))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Btn(t("semak"), aktif = !sibuk, sekunder = true) {
                scope.launch {
                    sibuk = true; msg = t("menyemak"); mj = 3
                    val r = Api.skrip("update.sh", "check", saat = 60); sibuk = false
                    if (r.optBoolean("ok")) { info = r; semasa = r.optString("semasa", semasa); msg = if (r.optBoolean("baru")) (if (r.optString("jenis") == "imej") t("imej_tersedia") else t("ada_baru")) else t("terkini_sudah"); mj = if (r.optBoolean("baru")) 3 else 1 } else { msg = r.ralat(); mj = 2 }
                }
            }
            Btn(t("kemaskini"), aktif = !sibuk && info?.optBoolean("baru") == true) { if (!Sesi.buka()) { msg = t("terkunci"); mj = 3 } else tanya = "apply" }
            if (boleh) Btn(t("pulih_lama"), aktif = !sibuk, sekunder = true) { tanya = "rollback" }
        }
        if (reboot) Btn(t("mula_semula_sekarang"), mod = Modifier.fillMaxWidth()) { tanya = "reboot" }
        Mesej(msg, mj)
        val n = info?.optString("nota").orEmpty()
        if (n.isNotBlank()) {
            Teks(t("apa_baharu"), 14, Tema.pal.teks, true)
            n.split(" | ").forEach { s -> val p = s.split("::"); val e = Bhs.kod != "ms" && p.size >= 5; if (p.size >= 3) { Teks(if (e) p[3] else p[1], 13, Tema.pal.ac, true); Sub(if (e) p[4] else p[2]) } else if (p.size == 2) { Teks(p[0], 13, Tema.pal.ac, true); Sub(p[1]) } else Sub(s) }
        }
    }
    if (tanya.isNotEmpty()) Sahkan(t(if (tanya == "rollback") "pulih_lama" else if (tanya == "reboot") "reboot_modem" else "kemaskini"), t(if (tanya == "rollback") "pulih_lama_tanya" else if (tanya == "reboot") "reboot_tanya" else if (info?.optString("jenis") == "imej") "imej_tanya" else "kemaskini_tanya"), {
        val q = tanya; tanya = ""
        scope.launch {
            if (q == "reboot") { Api.skrip("apl.sh", "act", "reboot"); msg = t("modem_dimulakan"); mj = 3; reboot = false; return@launch }
            sibuk = true; msg = t(if (q == "apply") "mengemaskini" else "memulihkan"); mj = 3
            val r = Api.skrip("update.sh", q, saat = 180)
            if (!r.optBoolean("ok")) { msg = r.ralat(); mj = 2; sibuk = false }
            else if (r.optBoolean("job")) { msg = t("imej_ditulis"); job = true }
            else { sibuk = false; Sesi.versi = r.optString("versi"); semasa = r.optString("versi"); msg = t("dikemaskini_ke") + " " + r.optString("versi"); mj = 1; info = null; status() }
        }
    }, { tanya = "" })
}

// ---------------- Tentang + kemas kini apl ----------------
fun pasangApk(ctx: Context, url: String, sha: String) {
    val dir = File(ctx.cacheDir, "apk").apply { mkdirs() }
    val f = File(dir, "NetWrt.apk")
    URL(url).openStream().use { i -> f.outputStream().use { o -> i.copyTo(o) } }
    if (sha.isNotBlank()) {
        val h = MessageDigest.getInstance("SHA-256").digest(f.readBytes()).joinToString("") { "%02x".format(it) }
        if (!h.equals(sha, true)) { f.delete(); throw Exception("SHA-256 tidak sepadan") }
    }
    val u = FileProvider.getUriForFile(ctx, ctx.packageName + ".fp", f)
    val i = Intent(Intent.ACTION_VIEW).setDataAndType(u, "application/vnd.android.package-archive").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
    ctx.startActivity(i)
}

@Composable
fun Tentang() {
    val ctx = LocalContext.current
    val kod = remember { try { ctx.packageManager.getPackageInfo(ctx.packageName, 0).longVersionCode } catch (_: Exception) { 0L } }
    Kad(t("tentang"), ikon = "ℹ️") {
        Baris(t("versi_apl"), VER_APL + " (" + kod + ")")
        Baris(t("model"), if (Sesi.biasa) "Arcadyan AW1000" else "Arcadyan AW1000 Ultra")
        Btn(t("log_keluar"), sekunder = true, mod = Modifier.fillMaxWidth()) { logKeluar() }
    }
}

/** Keluar dari modem semasa dan kembali ke skrin log masuk (tanpa auto-masuk semula). */
fun logKeluar() { Ssh.tutup(); Demo.keluar(); Store.buang("ip_terakhir"); Sesi.lesen = ""; Sesi.versi = ""; Sesi.masuk = false }

@Composable
fun KemaskiniApl() {
    val ctx = LocalContext.current
    val kod = remember { try { ctx.packageManager.getPackageInfo(ctx.packageName, 0).longVersionCode } catch (_: Exception) { 0L } }
    var msg by remember { mutableStateOf("") }; var mj by remember { mutableStateOf(0) }
    var baru by remember { mutableStateOf<JSONObject?>(null) }
    var nota by remember { mutableStateOf("") }
    var sibuk by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val base = "https://github.com/tuahwa1990-cpu/vlesspro-apl/releases/download/netwrt-terkini/"
    suspend fun semak(senyap: Boolean) {
        try {
            val txt = withContext(Dispatchers.IO) { URL(base + "versi-netwrt.json").readText() }
            val j = JSONObject(txt)
            nota = j.optString("nota")
            if (j.optLong("code") > kod) { baru = j; msg = t("apl_baru") + " " + j.optString("name"); mj = 3 } else if (!senyap) { msg = t("apl_terkini"); mj = 1 }
        } catch (e: Exception) { if (!senyap) { msg = t("tiada_sambungan"); mj = 2 } }
    }
    LaunchedEffect(Unit) { semak(true) }
    Kad(t("kemaskini_apl"), ikon = "📲") {
        Baris(t("versi_apl"), VER_APL + " (" + kod + ")")
        Btn(t("semak_apl"), sekunder = true, aktif = !sibuk) { scope.launch { msg = t("menyemak"); mj = 3; semak(false) } }
        val b = baru
        if (b != null) Btn(t("muat_pasang_apl"), aktif = !sibuk) {
            scope.launch {
                sibuk = true; msg = t("memuat_turun"); mj = 3
                try {
                    if (android.os.Build.VERSION.SDK_INT >= 26 && !ctx.packageManager.canRequestPackageInstalls()) {
                        ctx.startActivity(Intent(android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:" + ctx.packageName)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                        msg = t("benarkan_pasang"); mj = 3
                    } else { withContext(Dispatchers.IO) { pasangApk(ctx, base + "NetWrt-Apl-AW1000-dan-AW1000-Ultra.apk", b.optString("sha256")) }; msg = t("pasang_dibuka"); mj = 1 }
                } catch (e: Exception) { msg = e.message ?: t("gagal"); mj = 2 }
                sibuk = false
            }
        }
        Mesej(msg, mj)
        if (nota.isNotBlank()) {
            Teks(t("apa_baharu"), 14, Tema.pal.teks, true)
            nota.split(" | ").forEach { s -> val p = s.split("::"); val e = Bhs.kod != "ms" && p.size >= 5; if (p.size >= 3) { Teks(if (e) p[3] else p[1], 13, Tema.pal.ac, true); Sub(if (e) p[4] else p[2]) } else Sub(s) }
        }
    }
}

// ---------------- Maklumat firmware (baca sahaja) ----------------
@Composable
fun MaklumatFw() {
    var j by remember { mutableStateOf<JSONObject?>(null) }
    LaunchedEffect(Unit) { val r = Api.skrip("fwinfo.sh"); if (r.optBoolean("ok")) j = r }
    val x = j
    Kad(tx("Maklumat firmware", "Firmware information"), ikon = "ℹ️") {
        if (x == null) { Sub(t("memuatkan")); return@Kad }
        Teks("NetWrt " + x.optString("netwrt"), 18, Tema.ok, true)
        if (x.optString("slot").isNotBlank()) Sub("Slot " + x.optString("slot").uppercase() + tx(" berjalan", " running")) else Sub(x.optString("model"))
    }
    if (x == null) return
    val up = x.optLong("uptime")
    Kad(tx("Sistem", "System"), ikon = "⚙️") {
        Baris("Model", x.optString("model")); Baris("OpenWrt", x.optString("openwrt")); Baris("Platform", x.optString("sasaran"))
        Baris("Kernel", x.optString("kernel")); Sub(x.optString("bina"))
    }
    Kad(tx("Modem 5G", "5G modem"), ikon = "📡") {
        Baris(tx("Cip", "Chip"), x.optString("modem"))
        Baris("Firmware", x.optString("modem_fw").ifBlank { tx("Tidak dapat dibaca", "Unreadable") })
    }
    Kad("WiFi", ikon = "📶") {
        Baris(tx("Cip", "Chip"), x.optString("wifi_cip")); Baris(tx("Pemacu", "Driver"), x.optString("wifi_pemacu")); Baris("Firmware", x.optString("wifi_fw"))
    }
    Kad(tx("Storan dan masa", "Storage and uptime"), ikon = "💾") {
        Baris(if (Sesi.biasa) "Flash NAND" else "eMMC", saizB(x.optDouble("emmc_mb") * 1048576.0))
        Baris(tx("Masa hidup", "Uptime"), (up / 86400).toString() + tx(" hari ", " d ") + (up % 86400 / 3600) + tx(" jam", " h"))
        if (up > 2592000) Teks(tx("Modem sudah hidup lebih 30 hari. Mulakan semula sekali sekala.", "Modem has been up over 30 days. Restart it now and then."), 12, Tema.amaran)
        Teks(tx("Buat Sandaran kritikal sebelum menukar firmware atau slot.", "Make a Critical backup before changing firmware or slot."), 12, Tema.amaran)
    }
}

// ---------------- Sandaran kritikal (identiti dan kalibrasi) ----------------
@Composable
fun Kritikal() {
    val ctx = LocalContext.current
    var msg by remember { mutableStateOf("") }; var mj by remember { mutableStateOf(0) }
    var sibuk by remember { mutableStateOf(false) }
    var ada by remember { mutableStateOf(false) }; var waktu by remember { mutableStateOf(0L) }; var saiz by remember { mutableStateOf(0.0) }
    var tanyaWifi by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    suspend fun muat(): Boolean {
        val r = Api.skrip("kritikal.sh", "status")
        if (r.optBoolean("ok")) { ada = r.optBoolean("ada"); waktu = r.optLong("waktu"); saiz = r.optDouble("saiz"); if (r.optBoolean("sibuk")) { msg = r.optString("tahap"); mj = 3 }; return r.optBoolean("sibuk") }
        return false
    }
    LaunchedEffect(Unit) { if (muat()) { sibuk = true; while (muat()) delay(3000); sibuk = false; msg = tx("Sandaran kritikal siap.", "Critical backup is ready."); mj = 1 } }
    val simpan = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/gzip")) { uri ->
        if (uri != null) scope.launch {
            sibuk = true; msg = tx("Memuat turun…", "Downloading…"); mj = 3
            try {
                val n = withContext(Dispatchers.IO) {
                    val b = Ssh.runBytes("cat " + (if (Sesi.biasa) "/etc/netwrt-data/kritikal/kritikal.tgz" else "/data/netwrt-kritikal/kritikal.tgz"), null, 240)
                    if (b.size < 1000) throw Exception(tx("Tiada sandaran. Buat sandaran dahulu.", "No backup yet. Make one first."))
                    ctx.contentResolver.openOutputStream(uri)?.use { it.write(b) }
                    b.size
                }
                msg = tx("Disimpan", "Saved") + " (" + saizB(n.toDouble()) + "). " + tx("Simpan di tempat selamat, jangan kongsi.", "Keep it safe, do not share."); mj = 1
            } catch (e: Exception) { msg = e.message ?: t("gagal"); mj = 2 }
            sibuk = false
        }
    }
    Kad(tx("Sandaran kritikal (identiti dan kalibrasi)", "Critical backup (identity and calibration)"), ikon = "🛡️") {
        Sub(tx("Menyalin data yang tidak boleh diganti jika rosak: IMEI, MAC, kalibrasi radio 5G, data papan, sijil dan kalibrasi WiFi. Partition hanya dibaca. Fail mengandungi identiti peranti: simpan sendiri, jangan kongsi.", "Copies data that cannot be replaced if damaged: IMEI, MAC, 5G radio calibration, board data, certificates and WiFi calibration. Partitions are only read. The file contains device identity: keep it yourself, do not share."))
        Baris(tx("Sandaran terakhir", "Last backup"), if (ada) tarikh(waktu) + " (" + saizB(saiz) + ")" else t("tiada"))
        Btn(tx("Buat sandaran kritikal", "Make critical backup"), aktif = !sibuk) {
            if (!Sesi.buka()) { msg = t("terkunci"); mj = 3 } else scope.launch {
                sibuk = true; msg = t("memulakan"); mj = 3
                val r = Api.skrip("kritikal.sh", "start")
                if (!r.optBoolean("ok")) { msg = r.ralat(); mj = 2 } else { delay(3000); while (muat()) delay(3000); msg = tx("Sandaran kritikal siap. Tekan Muat turun.", "Critical backup ready. Tap Download."); mj = 1 }
                sibuk = false
            }
        }
        Btn(tx("Muat turun", "Download"), aktif = !sibuk && ada, sekunder = true) { simpan.launch(if (Sesi.biasa) "NetWrt-kritikal-AW1000.tgz" else "NetWrt-kritikal-AW1000-Ultra.tgz") }
        if (!Sesi.biasa) Btn(tx("Pulihkan fail WiFi", "Restore WiFi files"), aktif = !sibuk && ada, sekunder = true) { tanyaWifi = true }
        Mesej(msg, mj)
    }
    if (tanyaWifi) Sahkan(tx("Pulihkan fail WiFi", "Restore WiFi files"), tx("Hanya menulis semula fail tetapan dan kalibrasi WiFi, kemudian modem perlu dimulakan semula.", "Only rewrites the WiFi settings and calibration files; the modem then needs a restart."), {
        tanyaWifi = false
        scope.launch { val r = Api.skrip("kritikal.sh", "wifi", saat = 60); if (r.optBoolean("ok")) { msg = tx("Fail WiFi dipulihkan. Mulakan semula modem.", "WiFi files restored. Restart the modem."); mj = 1 } else { msg = r.ralat(); mj = 2 } }
    }, { tanyaWifi = false })
}
