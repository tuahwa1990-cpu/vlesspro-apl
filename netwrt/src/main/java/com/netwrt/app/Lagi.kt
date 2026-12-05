package com.netwrt.app

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.URL

const val VER_APL = "1.2"

val MENU = listOf(
    "lesen" to "🔑", "kemaskini_panel" to "🔄", "tema_bahasa" to "🎨",
    "vless" to "🛡️", "persediaan" to "✅", "data_kuota" to "💾", "wifi_konfig" to "🔐", "wifi_apn" to "📶", "sandar_pulih" to "💽", "alat_pintar" to "🧰",
    "notifikasi" to "🔔", "data_peranti" to "📊", "baki_ussd" to "💳", "tetamu" to "🎫", "akses_jauh" to "🌍", "rangkaian_lanjut" to "🧭",
    "diagnosis" to "🩺", "cari_isyarat" to "📡", "slot_ab" to "🔀", "log_terminal" to "📜", "laporan" to "📝", "tindakan" to "⚙️"
)

/** Menu mengikut model: AW1000 biasa tiada slot A/B tetapi ada Konfigurasi Modem. */
fun menuAsal(): List<Pair<String, String>> = MENU.filter { !(Sesi.biasa && it.first == "slot_ab") } + (if (Sesi.biasa) listOf("konfigurasi_modem" to "🧩") else listOf("info_modem" to "📟", "telefon" to "☎️"))

/** Susunan menu pilihan pengguna (disimpan); item baharu daripada kemas kini apl diletak di hujung. */
fun menuKini(): List<Pair<String, String>> {
    val asal = menuAsal()
    val urut = Store.str("menu_urut").split(",").filter { it.isNotEmpty() }
    if (urut.isEmpty()) return asal
    val peta = asal.toMap()
    val a = urut.filter { it in peta }.distinct().map { it to peta.getValue(it) }
    return a + asal.filter { x -> a.none { it.first == x.first } }
}

fun namaMenu(id: String) = if (id == "vless") "VLESS Pro" else if (id == "akses_jauh") tx("Akses jauh", "Remote access") else if (id == "baki_ussd") tx("Semak baki", "Check balance") else t(id)

@Composable
fun MenuGrid(pilih: (String) -> Unit, semasa: String) {
    var ubah by remember { mutableStateOf(false) }
    var dipilih by remember { mutableStateOf("") }
    var senarai by remember { mutableStateOf(menuKini()) }
    fun simpan(l: List<Pair<String, String>>) { senarai = l; Store.put("menu_urut", l.joinToString(",") { it.first }) }
    Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Btn(if (ubah) tx("Siap", "Done") else tx("✏️ Susun menu", "✏️ Arrange menu"), sekunder = !ubah, mod = Modifier.weight(1f)) { ubah = !ubah; dipilih = "" }
        if (ubah) Btn(tx("Set semula", "Reset"), sekunder = true, mod = Modifier.weight(1f)) { Store.buang("menu_urut"); senarai = menuAsal(); dipilih = "" }
    }
    if (ubah) Sub(if (dipilih.isEmpty()) tx("Ketik butang yang mahu dialih, kemudian ketik butang tempat ia hendak diletakkan.", "Tap the button to move, then tap where it should go.") else tx("Kini ketik butang tempat untuk meletakkannya.", "Now tap the spot to place it."))
    senarai.chunked(3).forEach { r ->
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            r.forEach { (id, e) ->
                val w = Tema.warnaIkon(e)
                val b = androidx.compose.foundation.shape.RoundedCornerShape(18.dp)
                val sel = id == semasa || id == dipilih
                Column(
                    Modifier.weight(1f).height(96.dp).clip(b)
                        .background(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(w.copy(alpha = if (sel) 0.5f else 0.28f), w.copy(alpha = 0.08f))), b)
                        .border(if (id == dipilih) 2.dp else 1.dp, w.copy(alpha = if (sel) 0.9f else 0.4f), b)
                        .clickable {
                            if (!ubah) pilih(id)
                            else if (dipilih.isEmpty()) dipilih = id
                            else if (dipilih == id) dipilih = ""
                            else {
                                val l = senarai.toMutableList(); val d = l.indexOfFirst { it.first == dipilih }; val x = l.removeAt(d)
                                l.add(l.indexOfFirst { it.first == id }.let { if (d < senarai.indexOfFirst { z -> z.first == id }) it + 1 else it }, x)
                                simpan(l); dipilih = ""
                            }
                        }.padding(vertical = 6.dp, horizontal = 4.dp),
                    horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    androidx.compose.material3.Text(e, fontSize = 22.sp)
                    Teks(namaMenu(id), 11, Tema.pal.teks, sel, tengah = true)
                }
            }
            repeat(3 - r.size) { androidx.compose.foundation.layout.Spacer(Modifier.weight(1f)) }
        }
    }
}

@Composable
fun Lagi(bahagian: String, pilih: (String) -> Unit) {
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(bottom = 12.dp)) {
        if (bahagian.isEmpty()) {
            Hero { Teks("✨ " + t("tab_lagi"), 24, Tema.pal.teks, true) }
            Kad { MenuGrid(pilih, "") }
        } else {
            Hero {
                Row(Modifier.fillMaxWidth(), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Teks((menuKini().firstOrNull { it.first == bahagian }?.second ?: "") + " " + namaMenu(bahagian), 22, Tema.pal.teks, true, Modifier.weight(1f))
                    Btn("‹ " + t("tab_lagi"), sekunder = true) { pilih("") }
                }
            }
            when (bahagian) {
                "persediaan" -> Persediaan()
                "vless" -> VlessKad()
                "data_kuota" -> DataKuota()
                "alat_pintar" -> AlatPintar()
                "notifikasi" -> { Notifikasi(); SmsTelegram(); NotifTelefon() }
                "sandar_pulih" -> { if (Sesi.biasa) MaklumatFw(); Sandar(); SandarFail(); Kritikal() }
                "slot_ab" -> { MaklumatFw(); Slot() }
                "konfigurasi_modem" -> KonfigModem()
                "telefon" -> Telefon()
                "info_modem" -> InfoModem()
                "kemaskini_panel" -> { KemaskiniApl(); KemaskiniPenuh() }
                "akses_jauh" -> AksesJauh()
                "baki_ussd" -> BakiUssd()
                "lesen" -> Lesen()
                "tema_bahasa" -> { TemaBahasa(); Keselamatan(); Tentang() }
                "tindakan" -> { Tindakan(); Pemasang() }
                "wifi_konfig" -> { WifiKonfig(); PerisaiWifi(); Tetamu(); PortalTetamu() }
                "wifi_apn" -> WifiApn()
                "data_peranti" -> DataPeranti()
                "rangkaian_lanjut" -> RangkaianLanjut()
                "tetamu" -> { Tetamu(); PortalTetamu() }
                "diagnosis" -> Diagnosis()
                "cari_isyarat" -> CariIsyarat()
                "log_terminal" -> LogTerminal()
                "laporan" -> Laporan()
            }
        }
    }
}

private fun tutupMsg(set: (String, Int) -> Unit, j: JSONObject, ok: String) { if (j.optBoolean("ok")) set(ok, 1) else set(j.ralat(), 2) }

@Composable
private fun DataKuota() {
    var iface by remember { mutableStateOf("-") }
    var guna by remember { mutableStateOf(0.0) }
    var had by remember { mutableStateOf("0") }
    var hari by remember { mutableStateOf("1") }
    var amaran by remember { mutableStateOf("80") }
    var mula by remember { mutableStateOf("-") }
    var harian by remember { mutableStateOf(listOf<Double>()) }
    var bulan by remember { mutableStateOf(listOf<List<String>>()) }
    var msg by remember { mutableStateOf("") }
    var mj by remember { mutableStateOf(0) }
    val scope = rememberCoroutineScope()
    suspend fun muat() {
        val j = Api.skrip("data.sh", "get")
        if (!j.optBoolean("ok")) { msg = j.ralat(); mj = 2; return }
        iface = j.optString("iface"); guna = j.optDouble("guna"); had = j.optString("had_gb"); hari = j.optString("hari"); amaran = j.optString("amaran")
        mula = j.optString("mula").replace(Regex("(\\d{4})(\\d{2})(\\d{2})"), "$1-$2-$3")
        harian = try { j.o("hari_vn").a("interfaces").getJSONObject(0).o("traffic").a("day").objs().takeLast(31).map { it.optDouble("rx") + it.optDouble("tx") } } catch (_: Exception) { listOf() }
        bulan = try { j.o("bulan_vn").a("interfaces").getJSONObject(0).o("traffic").a("month").objs().takeLast(12).reversed().map { listOf("%d-%02d".format(it.o("date").optInt("year"), it.o("date").optInt("month")), saizB(it.optDouble("rx")), saizB(it.optDouble("tx"))) } } catch (_: Exception) { listOf() }
    }
    LaunchedEffect(Unit) { muat() }
    Kad(t("data_kuota"), ikon = "💾") {
        val lim = (had.toDoubleOrNull() ?: 0.0) * 1073741824
        val p = if (lim > 0) (guna / lim).toFloat().coerceIn(0f, 1f) else 0f
        Baris(t("antara_muka"), iface); Baris(t("mula_kitaran"), mula)
        Baris(t("digunakan"), saizB(guna) + if (lim > 0) " / $had GB (${Math.round(p * 100)}%)" else "")
        Bar(p, p * 100 >= (amaran.toDoubleOrNull() ?: 80.0) && lim > 0)
        if (harian.size > 1) Garis(listOf(harian.map { (it / 1048576).toFloat() }), listOf(Tema.pal.ac), 80, min = 0f)
        bulan.forEach { Baris(it[0], "↓ ${it[1]}  ↑ ${it[2]}") }
        Medan(had, { had = it.filter { c -> c.isDigit() } }, t("had_gb"), nombor = true)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Medan(hari, { hari = it.filter { c -> c.isDigit() }.take(2) }, t("hari_set"), Modifier.weight(1f), nombor = true)
            Medan(amaran, { amaran = it.filter { c -> c.isDigit() }.take(3) }, t("amaran_pct"), Modifier.weight(1f), nombor = true)
        }
        Btn(t("simpan")) {
            val h = hari.toIntOrNull(); val w = amaran.toIntOrNull()
            if (!Sesi.buka()) { msg = t("terkunci"); mj = 3 }
            else if (h == null || h !in 1..28 || w == null || w !in 10..100) { msg = t("nilai_tidak_sah"); mj = 2 }
            else scope.launch { val r = Api.skrip("data.sh", "set", had.ifBlank { "0" }, h.toString(), w.toString()); tutupMsg({ a, b -> msg = a; mj = b }, r, t("disimpan")); muat() }
        }
        Mesej(msg, mj)
    }
}

@Composable
private fun AlatPintar() {
    var wd by remember { mutableStateOf(false) }; var tg by remember { mutableStateOf("1.1.1.1 8.8.8.8") }
    var iv by remember { mutableStateOf("60") }; var fl by remember { mutableStateOf("3") }; var ra by remember { mutableStateOf("0") }
    var rb by remember { mutableStateOf(false) }; var rt by remember { mutableStateOf("04:00") }
    var qs by remember { mutableStateOf(false) }; var qd by remember { mutableStateOf("0") }; var qu by remember { mutableStateOf("0") }; var qi by remember { mutableStateOf("") }
    var qstate by remember { mutableStateOf("") }
    var menala by remember { mutableStateOf(false) }
    var msg by remember { mutableStateOf("") }; var mj by remember { mutableStateOf(0) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(Unit) {
        val j = Api.skrip("apl.sh", "tools_get")
        if (j.optBoolean("ok")) {
            val w = j.o("watchdog"); val r = j.o("reboot"); val q = j.o("qos")
            wd = w.optString("enabled") == "1"; tg = w.optString("targets"); iv = w.optString("interval"); fl = w.optString("fails"); ra = w.optString("reboot_after")
            rb = r.optString("enabled") == "1"; rt = r.optString("time")
            qs = q.optString("enabled") == "1"; qd = q.optString("down"); qu = q.optString("up"); qi = q.optString("iface"); qstate = q.optString("state")
        }
    }
    Kad(t("alat_pintar"), ikon = "🧰") {
        Sub(t("alat_info"))
        Suis(t("pengawas_wan"), wd) { wd = it }
        Medan(tg, { tg = it }, t("sasaran_ping"))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Medan(iv, { iv = it.filter { c -> c.isDigit() } }, t("sela_saat"), Modifier.weight(1f), nombor = true)
            Medan(fl, { fl = it.filter { c -> c.isDigit() } }, t("gagal_kali"), Modifier.weight(1f), nombor = true)
        }
        Medan(ra, { ra = it.filter { c -> c.isDigit() } }, t("reboot_selepas"), nombor = true)
        Suis(t("reboot_berjadual"), rb) { rb = it }
        Medan(rt, { rt = it }, t("masa_reboot"))
        Suis(t("had_kelajuan"), qs) { qs = it }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Medan(qd, { qd = it.filter { c -> c.isDigit() } }, t("turun_kbps"), Modifier.weight(1f), nombor = true)
            Medan(qu, { qu = it.filter { c -> c.isDigit() } }, t("naik_kbps"), Modifier.weight(1f), nombor = true)
        }
        Medan(qi, { qi = it.trim() }, t("antara_muka_qos"))
        Btn(if (menala) tx("Menala...", "Tuning...") else tx("Tala automatik (ujian kelajuan)", "Auto-tune (speed test)"), sekunder = true, aktif = !menala) {
            if (!Sesi.buka()) { msg = t("terkunci"); mj = 3 } else scope.launch {
                menala = true; msg = tx("Menjalankan ujian kelajuan, sila tunggu kira-kira 40 saat...", "Running speed test, please wait about 40 seconds..."); mj = 3
                val m = Api.skrip("speed.sh", "start")
                if (!m.optBoolean("ok")) { msg = m.ralat(); mj = 2; menala = false; return@launch }
                var siap = false; var n = 0
                while (n < 40 && !siap) { delay(3000); n++; val g = Api.skrip("speed.sh", "get"); if (g.optBoolean("ok") && !g.optBoolean("jalan") && g.optString("tahap") == "siap") { siap = true
                    val h = g.a("hist"); val l = h.optJSONArray(h.length() - 1)
                    if (l != null && l.optDouble(1) > 0 && l.optDouble(2) > 0) { qd = Math.round(l.optDouble(1) * 1000 * 0.9).toString(); qu = Math.round(l.optDouble(2) * 1000 * 0.9).toString(); qs = true; msg = tx("Dicadangkan 90% daripada kelajuan sebenar: turun " + qd + " kbps, naik " + qu + " kbps. Tekan Simpan untuk pakai.", "Suggested 90% of measured speed: down " + qd + " kbps, up " + qu + " kbps. Tap Save to apply."); mj = 1 }
                    else { msg = tx("Ujian tidak mendapat bacaan. Cuba lagi.", "The test returned no reading. Try again."); mj = 2 } } }
                if (!siap) { msg = tx("Ujian mengambil masa terlalu lama.", "The test took too long."); mj = 2 }
                menala = false
            }
        }
        Sub(tx("Had kelajuan sedikit di bawah kelajuan sebenar mengurangkan lag semasa muat turun besar (bufferbloat).", "Capping slightly below the real speed reduces lag during big downloads (bufferbloat)."))
        if (qstate.isNotBlank()) Baris(t("status_had"), if (qstate == "mati") t("mati") else qstate)
        Btn(t("simpan")) {
            if (!Sesi.buka()) { msg = t("terkunci"); mj = 3 } else scope.launch {
                val r = Api.skrip("apl.sh", "tools_set", if (wd) "1" else "0", tg.trim(), iv, fl, ra.ifBlank { "0" }, if (rb) "1" else "0", rt, if (qs) "1" else "0", qd.ifBlank { "0" }, qu.ifBlank { "0" }, qi)
                tutupMsg({ a, b -> msg = a; mj = b }, r, t("disimpan"))
            }
        }
        Mesej(msg, mj)
    }
}

@Composable
private fun Notifikasi() {
    var on by remember { mutableStateOf(false) }; var token by remember { mutableStateOf("") }; var ada by remember { mutableStateOf(false) }
    var chat by remember { mutableStateOf("") }
    val ev = remember { mutableStateOf(setOf<String>()) }
    var msg by remember { mutableStateOf("") }; var mj by remember { mutableStateOf(0) }
    val scope = rememberCoroutineScope()
    val semua = listOf("wan", "kuota", "kemaskini", "boot", "isyarat", "sandaran", "peranti", "harian")
    LaunchedEffect(Unit) {
        val j = Api.skrip("notif.sh", "get")
        if (j.optBoolean("ok")) { on = j.optBoolean("aktif"); ada = j.optBoolean("ada_token"); token = ""; chat = j.optString("chat"); ev.value = semua.filter { j.optBoolean(it) }.toSet() }
    }
    suspend fun simpan(): JSONObject {
        val tk = token.trim().ifBlank { if (ada) "KEKAL" else "" }
        return Api.skrip("notif.sh", "set", tk, chat.trim(), semua.filter { it in ev.value }.joinToString(" "), if (on) "1" else "0", saat = 30)
    }
    Kad(t("notifikasi"), ikon = "🔔") {
        Sub(t("notif_info"))
        Suis(t("aktifkan"), on) { on = it }
        Medan(token, { token = it }, if (ada) t("token_kekal") else t("token_bot"), kata = true)
        Medan(chat, { chat = it }, t("id_sembang"))
        Teks(t("peristiwa"), 14, Tema.pal.teks, true)
        semua.chunked(3).forEach { r -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { r.forEach { e -> Pilih(t("ev_$e"), e in ev.value) { ev.value = if (e in ev.value) ev.value - e else ev.value + e } } } }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Btn(t("simpan")) { if (!Sesi.buka()) { msg = t("terkunci"); mj = 3 } else scope.launch { val r = simpan(); tutupMsg({ a, b -> msg = a; mj = b }, r, t("disimpan")); if (r.optBoolean("ok") && token.isNotBlank()) { ada = true; token = "" } } }
            Btn(t("uji_hantar"), sekunder = true) { if (!Sesi.buka()) { msg = t("terkunci"); mj = 3 } else scope.launch { val s = simpan(); if (!s.optBoolean("ok")) { msg = s.ralat(); mj = 2 } else { val r = Api.skrip("notif.sh", "test", saat = 40); tutupMsg({ a, b -> msg = a; mj = b }, r, t("mesej_dihantar")) } } }
        }
        Mesej(msg, mj)
    }
}

@Composable
private fun Sandar() {
    var ada by remember { mutableStateOf(false) }; var waktu by remember { mutableStateOf(0L) }; var saiz by remember { mutableStateOf(0.0) }; var auto by remember { mutableStateOf(false) }
    var msg by remember { mutableStateOf("") }; var mj by remember { mutableStateOf(0) }
    val scope = rememberCoroutineScope()
    suspend fun muat() { val j = Api.skrip("backup.sh", "info"); if (j.optBoolean("ok")) { ada = j.optBoolean("ada"); waktu = j.optLong("waktu"); saiz = j.optDouble("saiz"); auto = j.optBoolean("auto") } }
    LaunchedEffect(Unit) { muat() }
    Kad(t("sandar_pulih"), ikon = "💽") {
        Sub(t("sandar_info"))
        Baris(t("sandaran_auto"), if (ada) tarikh(waktu) + "  (" + saizB(saiz) + ")" else t("tiada"))
        Suis(t("sandar_auto_tutup"), auto) { v ->
            if (!Sesi.buka()) { msg = t("terkunci"); mj = 3 } else { auto = v; scope.launch { val r = Api.skrip("backup.sh", "autoset", if (v) "1" else "0"); tutupMsg({ a, b -> msg = a; mj = b }, r, t("disimpan")) } }
        }
        Btn(t("sandar_sekarang"), sekunder = true) { if (!Sesi.buka()) { msg = t("terkunci"); mj = 3 } else scope.launch { msg = t("memulakan"); mj = 3; val r = Api.skrip("backup.sh", "auto", saat = 60); tutupMsg({ a, b -> msg = a; mj = b }, r, t("sandar_siap")); muat() } }
        Mesej(msg, mj)
    }
}

@Composable
private fun Slot() {
    var j by remember { mutableStateOf<JSONObject?>(null) }
    var job by remember { mutableStateOf<JSONObject?>(null) }
    var msg by remember { mutableStateOf("") }; var mj by remember { mutableStateOf(0) }
    var tanya by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    suspend fun muat() { val r = Api.skrip("slot.sh", "status"); if (r.optBoolean("ok")) j = r else { msg = r.ralat(); mj = 2 } }
    LaunchedEffect(Unit) { muat() }
    val sibuk = j?.optBoolean("sibuk") == true
    LaunchedEffect(sibuk) { while (sibuk) { delay(2500); val r = Api.skrip("slot.sh", "job"); job = r; if (r.optBoolean("selesai")) { muat(); break } } }
    Kad(t("slot_ab"), ikon = "🔀") {
        Sub(t("slot_info"))
        val x = j
        if (x == null) Sub(t("memuatkan")) else {
            Baris(t("slot_semasa"), x.optString("semasa").uppercase()); Baris(t("slot_seterusnya"), x.optString("seterusnya").uppercase())
            listOf("a", "b").forEach { s ->
                val o = x.o(s); val sz = o.optDouble("imej", 0.0); val sah = sz > 20000000
                Baris("Slot " + s.uppercase() + if (s == x.optString("semasa")) " ✓" else "", if (sah) t("firmware_sah") + " " + Math.round(sz / 1048576) + " MB" else t("tiada_firmware"), if (sah) Tema.ok else Tema.buruk)
                Sub(t("keutamaan") + " " + (o.optString("prio").toIntOrNull(16) ?: 0) + "  ·  " + t("cuba_kali") + " " + (o.optString("cuba").toIntOrNull(16) ?: 0))
            }
        }
        job?.let { if (sibuk) Teks(it.optString("tahap") + " " + it.optString("peratus"), 13, Tema.amaran) }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Btn(t("salin_slot"), aktif = !sibuk, sekunder = true) { tanya = "copy" }
            Btn(t("tukar_slot"), aktif = !sibuk, sekunder = true) { tanya = "switch" }
        }
        Mesej(msg, mj)
    }
    val q = tanya
    if (q != null) Sahkan(t(if (q == "copy") "salin_slot" else "tukar_slot"), t(if (q == "copy") "salin_tanya" else "tukar_tanya"), {
        tanya = null
        scope.launch {
            val x = j; val lain = if (x?.optString("semasa") == "a") "b" else "a"
            val r = if (q == "copy") Api.skrip("slot.sh", "copy", saat = 60) else Api.skrip("slot.sh", "switch", lain, saat = 60)
            tutupMsg({ a, b -> msg = a; mj = b }, r, t("arahan_dihantar")); muat()
        }
    }, { tanya = null })
}

@Composable
private fun Lesen() {
    var st by remember { mutableStateOf<JSONObject?>(null) }
    var id by remember { mutableStateOf("") }
    var kunci by remember { mutableStateOf("") }
    var msg by remember { mutableStateOf("") }; var mj by remember { mutableStateOf(0) }
    var tanya by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val ctx = androidx.compose.ui.platform.LocalContext.current
    suspend fun muat() { st = Api.skrip("licence.sh", "status"); id = withContext(Dispatchers.IO) { try { Ssh.run("/usr/libexec/netwrt/licence.sh id", null, 20).lineSequence().firstOrNull { it.isNotBlank() }?.trim() ?: "" } catch (_: Exception) { "" } }; Sesi.lesen = st?.optString("state") ?: "" }
    LaunchedEffect(Unit) { muat() }
    Kad(t("lesen"), ikon = "🔑") {
        val s = st?.optString("state") ?: ""
        Baris(t("status"), when (s) { "licensed" -> t("berlesen"); "trial" -> t("percubaan"); "expired" -> t("tamat"); "revoked" -> t("dibatalkan"); "" -> "-"; else -> t("tidak_sah") }, if (s == "licensed" || s == "trial") Tema.ok else Tema.buruk)
        run {
            val exp = st?.optString("exp") ?: "0"
            if (s == "licensed") {
                val tgl = if (exp.length == 8) try { java.text.SimpleDateFormat("yyyyMMdd", java.util.Locale.US).parse(exp) } catch (_: Exception) { null } else null
                if (tgl == null) Baris(tx("Tempoh", "Period"), tx("Seumur hidup", "Lifetime"), Tema.ok)
                else {
                    val hari = java.util.Calendar.getInstance().also { it.set(java.util.Calendar.HOUR_OF_DAY, 0); it.set(java.util.Calendar.MINUTE, 0); it.set(java.util.Calendar.SECOND, 0); it.set(java.util.Calendar.MILLISECOND, 0) }
                    val baki = Math.round((tgl.time - hari.timeInMillis) / 86400000.0).toInt().coerceAtLeast(0)
                    Baris(tx("Tamat pada", "Expires on"), tarikhLesen(exp), if (baki <= 3) Tema.amaran else Tema.ok)
                    Baris(tx("Baki", "Remaining"), baki.toString() + tx(" hari", " days"), if (baki <= 3) Tema.amaran else Tema.ok)
                }
            } else if (s == "trial") {
                val h = (st?.optLong("left") ?: 0L) / 3600
                Baris(tx("Baki percubaan", "Trial remaining"), (h / 24).toString() + tx(" hari ", " d ") + (h % 24) + tx(" jam", " h"), Tema.amaran)
            }
        }
        if (id.isNotBlank()) {
            Sub(t("id_peranti"))
            val bhg = id.split("/")
            Teks((if (bhg.size > 1) "NetWrt  " else "") + bhg[0], 16, Tema.pal.teks, true)
            if (bhg.size > 1) Teks("VLESS Pro  " + bhg[1], 16, Tema.pal.teks, true)
            fun salin(v: String) { (ctx.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager).setPrimaryClip(android.content.ClipData.newPlainText("id", v)); msg = tx("ID disalin: ", "ID copied: ") + v; mj = 1 }
            Btn(tx("Salin ID", "Copy ID"), sekunder = true) { salin(id) }
        }
        Medan(kunci, { kunci = it.trim() }, t("kunci_lesen"))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Btn(t("aktifkan_lesen")) { if (kunci.isBlank()) { msg = t("masuk_kunci"); mj = 2 } else scope.launch { val r = Api.skrip("licence.sh", "activate", kunci, saat = 40); tutupMsg({ a, b -> msg = a; mj = b }, r, t("lesen_aktif")); muat() } }
            Btn(t("buang_lesen"), sekunder = true) { tanya = true }
        }
        Mesej(msg, mj)
    }
    if (tanya) Sahkan(t("buang_lesen"), t("buang_tanya"), { tanya = false; scope.launch { val r = Api.skrip("licence.sh", "remove"); tutupMsg({ a, b -> msg = a; mj = b }, r, t("lesen_dibuang")); muat() } }, { tanya = false })
}

@Composable
private fun TemaBahasa() {
    Kad(t("tema_bahasa"), ikon = "🎨") {
        Sub(t("tema"))
        Tema.senarai.chunked(3).forEach { r -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { r.forEach { p -> Pilih(p.nama, Tema.id == p.id) { Tema.pilih(p.id) } } } }
        Sub(t("gaya_tulisan"))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { listOf("biasa" to "Aa", "serif" to "Serif", "mono" to "Mono", "cursive" to "Script").forEach { (k, n) -> Pilih(n, Tema.fon == k) { Tema.ubahFon(k) } } }
        Sub(t("saiz_tulisan") + " " + Tema.skala + "%")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { listOf(85, 100, 115, 130).forEach { v -> Pilih("$v%", Tema.skala == v) { Tema.ubahSkala(v) } } }
        Btn(t("set_semula"), sekunder = true) { Tema.pilih("aurora"); Tema.ubahFon("biasa"); Tema.ubahSkala(100) }
        Sub(t("bahasa"))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { Bhs.nama.forEach { (k, n) -> Pilih(n, Bhs.kod == k) { Bhs.pilih(k) } } }
    }
}

@Composable
private fun Tindakan() {
    var msg by remember { mutableStateOf("") }; var mj by remember { mutableStateOf(0) }
    var tanya by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    Kad(t("tindakan"), ikon = "⚙️") {
        Btn(t("mula_semula_wan"), sekunder = true, mod = Modifier.fillMaxWidth()) { if (!Sesi.buka()) { msg = t("terkunci"); mj = 3 } else tanya = "wan" }
        Btn(t("reboot_modem"), sekunder = true, mod = Modifier.fillMaxWidth()) { if (!Sesi.buka()) { msg = t("terkunci"); mj = 3 } else tanya = "reboot" }
        Btn(t("tukar_modem"), sekunder = true, mod = Modifier.fillMaxWidth()) { logKeluar() }
        Btn(t("log_keluar"), mod = Modifier.fillMaxWidth()) { logKeluar() }
        Mesej(msg, mj)
    }
    val q = tanya
    if (q != null) Sahkan(t(if (q == "wan") "mula_semula_wan" else "reboot_modem"), t(if (q == "wan") "wan_tanya" else "reboot_tanya"), {
        tanya = null; scope.launch { Api.skrip("apl.sh", "act", q); msg = t("arahan_dihantar"); mj = 1 }
    }, { tanya = null })
}

@Composable
private fun Pemasang() {
    val ctx = LocalContext.current
    var msg by remember { mutableStateOf("") }; var mj by remember { mutableStateOf(0) }
    var sibuk by remember { mutableStateOf(false) }
    var tanya by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    Kad(t("pasang_semula"), ikon = "🛠️") {
        Sub(t("pasang_info"))
        Btn(t("pasang_semula"), aktif = !sibuk, sekunder = true) { tanya = true }
        Mesej(msg, mj)
    }
    if (tanya) Sahkan(t("pasang_semula"), t("pasang_tanya"), {
        tanya = false
        scope.launch {
            sibuk = true; msg = t("memuat_naik"); mj = 3
            try {
                val pek = withContext(Dispatchers.IO) { ctx.assets.open("pasang-0.3.tgz").readBytes() }
                withContext(Dispatchers.IO) {
                    Ssh.run("tar xzf - -C /", pek, 90)
                    Ssh.run("sh /usr/libexec/netwrt/post-install.sh", null, 120)
                }
                msg = t("pasang_siap"); mj = 1
            } catch (e: SalahKata) { msg = t("kata_salah"); mj = 2 } catch (e: Exception) { msg = e.message ?: t("gagal"); mj = 2 }
            sibuk = false
        }
    }, { tanya = false })
}

