package com.netwrt.app

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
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

const val VER_APL = "1.0"

@Composable
fun Lagi() {
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(bottom = 12.dp)) {
        Kad { Teks(t("lagi"), 22, Tema.pal.teks, true) }
        DataKuota(); AlatPintar(); Notifikasi(); Sandar(); Slot(); Kemaskini(); Lesen(); TemaBahasa(); Tindakan(); Pemasang(); Tentang()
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
    Kad(t("data_kuota")) {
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
    Kad(t("alat_pintar")) {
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
        if (qstate.isNotBlank()) Sub(qstate)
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
    Kad(t("notifikasi")) {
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
    Kad(t("sandar_pulih")) {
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
    Kad(t("slot_ab")) {
        Sub(t("slot_info"))
        val x = j
        if (x == null) Sub(t("memuatkan")) else {
            Baris(t("slot_semasa"), x.optString("semasa").uppercase()); Baris(t("slot_seterusnya"), x.optString("seterusnya").uppercase())
            listOf("a", "b").forEach { s -> val o = x.o(s); Baris("Slot " + s.uppercase(), t("slot_imej") + " " + (if (o.optString("imej") == "true") t("ada") else t("tiada")) + "  ·  prio " + o.optString("prio")) }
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
private fun Kemaskini() {
    var info by remember { mutableStateOf<JSONObject?>(null) }
    var msg by remember { mutableStateOf("") }; var mj by remember { mutableStateOf(0) }
    var sibuk by remember { mutableStateOf(false) }
    var tanya by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    Kad(t("kemaskini_panel")) {
        val x = info
        Baris(t("versi_semasa"), x?.optString("semasa") ?: Sesi.versi.ifBlank { "-" })
        if (x != null) { Baris(t("versi_terkini"), x.optString("terkini")); if (x.optBoolean("baru")) Teks(t("ada_baru"), 14, Tema.ok, true); val n = x.optString("nota"); if (n.isNotBlank()) Sub(n.split(" | ").joinToString("\n") { it.split("::").drop(1).joinToString(": ") }) }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Btn(t("semak"), aktif = !sibuk, sekunder = true) { scope.launch { sibuk = true; msg = t("menyemak"); mj = 3; val r = Api.skrip("update.sh", "check", saat = 60); sibuk = false; if (r.optBoolean("ok")) { info = r; msg = if (r.optBoolean("baru")) "" else t("terkini_sudah"); mj = 1 } else { msg = r.ralat(); mj = 2 } } }
            Btn(t("kemaskini"), aktif = !sibuk && info?.optBoolean("baru") == true) { if (!Sesi.buka()) { msg = t("terkunci"); mj = 3 } else tanya = true }
        }
        Mesej(msg, mj)
    }
    if (tanya) Sahkan(t("kemaskini"), t("kemaskini_tanya"), {
        tanya = false
        scope.launch { sibuk = true; msg = t("mengemaskini"); mj = 3; val r = Api.skrip("update.sh", "apply", saat = 120); sibuk = false; if (r.optBoolean("ok")) { msg = t("dikemaskini_ke") + " " + r.optString("versi"); mj = 1; Sesi.versi = r.optString("versi") } else { msg = r.ralat(); mj = 2 } }
    }, { tanya = false })
}

@Composable
private fun Lesen() {
    var st by remember { mutableStateOf<JSONObject?>(null) }
    var id by remember { mutableStateOf("") }
    var kunci by remember { mutableStateOf("") }
    var msg by remember { mutableStateOf("") }; var mj by remember { mutableStateOf(0) }
    var tanya by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    suspend fun muat() { st = Api.skrip("licence.sh", "status"); id = withContext(Dispatchers.IO) { try { Ssh.run("/usr/libexec/netwrt/licence.sh id", null, 20).lineSequence().firstOrNull { it.isNotBlank() }?.trim() ?: "" } catch (_: Exception) { "" } }; Sesi.lesen = st?.optString("state") ?: "" }
    LaunchedEffect(Unit) { muat() }
    Kad(t("lesen")) {
        val s = st?.optString("state") ?: ""
        Baris(t("status"), when (s) { "licensed" -> t("berlesen"); "trial" -> t("percubaan"); "expired" -> t("tamat"); "revoked" -> t("dibatalkan"); "" -> "-"; else -> t("tidak_sah") }, if (s == "licensed" || s == "trial") Tema.ok else Tema.buruk)
        if (id.isNotBlank()) Baris(t("id_peranti"), id)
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
    Kad(t("tema_bahasa")) {
        Sub(t("tema"))
        Tema.senarai.chunked(3).forEach { r -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { r.forEach { p -> Pilih(p.nama, Tema.id == p.id) { Tema.pilih(p.id) } } } }
        Sub(t("bahasa"))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { Bhs.nama.forEach { (k, n) -> Pilih(n, Bhs.kod == k) { Bhs.pilih(k) } } }
    }
}

@Composable
private fun Tindakan() {
    var msg by remember { mutableStateOf("") }; var mj by remember { mutableStateOf(0) }
    var tanya by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    Kad(t("tindakan")) {
        Btn(t("mula_semula_wan"), sekunder = true, mod = Modifier.fillMaxWidth()) { if (!Sesi.buka()) { msg = t("terkunci"); mj = 3 } else tanya = "wan" }
        Btn(t("reboot_modem"), sekunder = true, mod = Modifier.fillMaxWidth()) { if (!Sesi.buka()) { msg = t("terkunci"); mj = 3 } else tanya = "reboot" }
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
    Kad(t("pasang_semula")) {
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
            } catch (e: SalahKata) { msg = t("kata_salah"); mj = 2 } catch (e: Exception) { msg = e.message ?: "Gagal"; mj = 2 }
            sibuk = false
        }
    }, { tanya = false })
}

@Composable
private fun Tentang() {
    val ctx = LocalContext.current
    val kodSemasa = remember { try { ctx.packageManager.getPackageInfo(ctx.packageName, 0).longVersionCode } catch (_: Exception) { 0L } }
    var msg by remember { mutableStateOf("") }; var mj by remember { mutableStateOf(0) }
    val scope = rememberCoroutineScope()
    Kad(t("tentang")) {
        Baris(t("versi_apl"), VER_APL + " (" + kodSemasa + ")")
        Baris(t("model"), "Arcadyan AW1000 Ultra")
        Btn(t("semak_apl"), sekunder = true) {
            scope.launch {
                msg = t("menyemak"); mj = 3
                try {
                    val txt = withContext(Dispatchers.IO) { URL("https://github.com/tuahwa1990-cpu/vlesspro-apl/releases/download/netwrt-terkini/versi-netwrt.json").readText() }
                    val j = JSONObject(txt); val v = j.optString("name")
                    msg = if (j.optLong("code") > kodSemasa) t("apl_baru") + " " + v + "  github.com/tuahwa1990-cpu/vlesspro-apl/releases/tag/netwrt-terkini" else t("apl_terkini")
                    mj = 1
                } catch (e: Exception) { msg = t("tiada_sambungan"); mj = 2 }
            }
        }
        Mesej(msg, mj)
    }
}

