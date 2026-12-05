package com.netwrt.app

import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import org.json.JSONObject

private val HARI = listOf("mon", "tue", "wed", "thu", "fri", "sat", "sun")
private val APLIKASI = listOf("tiktok" to "TikTok", "youtube" to "YouTube", "facebook" to "Facebook", "instagram" to "Instagram", "shopee" to "Shopee", "netflix" to "Netflix", "roblox" to "Roblox", "game" to "Games", "x" to "X")

@Composable
fun Peranti() {
    var senarai by remember { mutableStateOf(listOf<JSONObject>()) }
    var msg by remember { mutableStateOf("") }
    var mj by remember { mutableStateOf(0) }
    var pilih by remember { mutableStateOf<JSONObject?>(null) }
    var layari by remember { mutableStateOf<JSONObject?>(null) }
    var kw by remember { mutableStateOf<JSONObject?>(null) }
    var kwLama by remember { mutableStateOf(false) }
    var sekatSah by remember { mutableStateOf<JSONObject?>(null) }
    var sekatSah2 by remember { mutableStateOf<JSONObject?>(null) }
    var kelAktif by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    suspend fun muatKw() {
        val j = Api.skrip("kawal.sh", "list")
        if (j.optBoolean("ok")) { kw = j; kwLama = false } else if (Sesi.buka()) kwLama = true
    }
    suspend fun muat() {
        muatKw()
        val j = Api.skrip("dev.sh", "list")
        if (j.optBoolean("ok")) { kelAktif = j.optBoolean("kel"); senarai = j.a("peranti").objs().sortedWith(compareBy({ urutKump(it.optString("kump")) }, { !it.optBoolean("online") })) } else { msg = j.ralat(); mj = 2 }
    }
    LaunchedEffect(Unit) { muat() }
    val lj = layari
    if (lj != null) { Layari(lj) { layari = null }; return }
    val p = pilih
    val kwMap = kw?.a("peranti")?.objs()?.associateBy { it.optString("mac") } ?: emptyMap()
    if (p != null) { Sunting(p, kwMap[p.optString("mac")], kwLama, { pilih = null }) { scope.launch { muat() } }; return }
    sekatSah?.let { d ->
        val nm = namaPeranti(d); val diri = d.optString("ip").isNotEmpty() && d.optString("ip") in ipSendiri()
        Sahkan(tx("Sekat internet peranti?", "Block this device's internet?"),
            (if (diri) tx("AMARAN: ini telefon yang anda sedang guna. Anda akan hilang internet; panel modem masih boleh dibuka untuk buka sekatan.\n\n", "WARNING: this is the phone you are using. You will lose internet; the modem panel stays reachable to unblock.\n\n") else "") +
                nm + "\n" + d.optString("ip") + "  ·  " + d.optString("mac"),
            ya = { sekatSah = null; if (d.optString("kump") == "k") sekatSah2 = d else scope.launch { val r = setPeranti(d, d.optString("nama"), 1); if (r.optBoolean("ok")) muat() else { msg = r.ralat(); mj = 2 } } },
            tidak = { sekatSah = null })
    }
    sekatSah2?.let { d ->
        Sahkan(tx("Peranti Keluarga", "Family device"), tx("Peranti ini dalam kumpulan Keluarga. Anda pasti mahu menyekatnya?", "This device is in the Family group. Are you sure you want to block it?") + "\n\n" + namaPeranti(d),
            ya = { sekatSah2 = null; scope.launch { val r = setPeranti(d, d.optString("nama"), 1); if (r.optBoolean("ok")) muat() else { msg = r.ralat(); mj = 2 } } },
            tidak = { sekatSah2 = null })
    }
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(bottom = 12.dp)) {
        Hero {
            Teks("📱 " + t("peranti"), 24, Tema.pal.teks, true)
            Sub(t("peranti_info"))
            Btn(t("muat_semula"), sekunder = true) { scope.launch { muat() } }
            Mesej(msg, mj)
        }
        ModPantas(kw, kwLama) { muatKw() }
        KadKeluarga(kelAktif, senarai) { scope.launch { muat() } }
        senarai.forEach { d ->
            Kad(mod = Modifier, ikon = if (d.optBoolean("online")) "🟢" else "⚪") {
                val nama = namaPeranti(d)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Teks(nama, 16, Tema.pal.teks, true)
                    Cip(if (d.optBoolean("online")) t("online") else t("offline"), if (d.optBoolean("online")) Tema.ok else Tema.pal.sub)
                }
                Sub(d.optString("mac") + "  ·  " + d.optString("ip"))
                namaSambung(d.optString("sambung"))?.let { Sub(it) }
                d.optString("kump").let { k -> Cip(namaKump(if (k == "k" || k == "t" || k == "b") k else ""), if (k == "k") Tema.ok else if (k == "b") Tema.amaran else Tema.pal.sub) }
                val mod = d.optInt("mod")
                kwMap[d.optString("mac")]?.let { k ->
                    val r = ArrayList<String>()
                    if (k.optInt("had") > 0) r.add("⏱ " + k.optInt("guna") + "/" + k.optInt("had") + " " + t("min"))
                    if (k.optInt("down") > 0 || k.optInt("up") > 0) r.add("⚡ " + k.optInt("down") / 1000 + "/" + k.optInt("up") / 1000 + " Mbps")
                    if (k.optString("apps").isNotBlank()) r.add("🚫 " + k.optString("apps").replace(",", ", "))
                    if (k.optInt("jejak") == 1) r.add("🔔")
                    if (r.isNotEmpty()) Sub(r.joinToString("  "))
                }
                if (mod != 0) Teks(if (mod == 1) t("mod_sekat") else t("mod_jadual") + " " + d.optString("mula") + "–" + d.optString("tamat"), 13, Tema.amaran)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Btn(t("urus"), sekunder = true) { if (!Sesi.buka()) { msg = t("terkunci"); mj = 3 } else pilih = d }
                    Btn(t(if (mod == 1) "buka_sekat" else "sekat_pantas"), sekunder = mod != 1) {
                        if (!Sesi.buka()) { msg = t("terkunci"); mj = 3 } else if (mod != 1) sekatSah = d else scope.launch {
                            val r = Api.skrip("dev.sh", "set", d.optString("mac"), d.optString("nama").ifBlank { "-" }, (if (mod == 1) 0 else 1).toString(), d.optString("mula").ifBlank { "22:00" }, d.optString("tamat").ifBlank { "06:00" }, d.optString("hari").ifBlank { HARI.joinToString(" ") })
                            if (r.optBoolean("ok")) muat() else { msg = r.ralat(); mj = 2 }
                        }
                    }
                }
                Btn(t("layari"), sekunder = true) { if (!Sesi.buka()) { msg = t("terkunci"); mj = 3 } else layari = d }
            }
        }
    }
}

@Composable
private fun Sunting(d: JSONObject, k: JSONObject?, kwLama: Boolean, tutup: () -> Unit, siap: () -> Unit) {
    var nama by remember { mutableStateOf(d.optString("nama").let { if (it == "-") "" else it }) }
    var mod by remember { mutableStateOf(d.optInt("mod")) }
    var mula by remember { mutableStateOf(d.optString("mula").ifBlank { "22:00" }) }
    var tamat by remember { mutableStateOf(d.optString("tamat").ifBlank { "06:00" }) }
    val pilihHari = remember { mutableStateOf(d.optString("hari").split(' ', ',').filter { it.isNotBlank() }.toSet().ifEmpty { HARI.toSet() }) }
    var had by remember { mutableStateOf((k?.optInt("had") ?: 0).toString()) }
    var jejak by remember { mutableStateOf((k?.optInt("jejak") ?: 0) == 1) }
    var dn by remember { mutableStateOf(((k?.optInt("down") ?: 0) / 1000).toString()) }
    var up by remember { mutableStateOf(((k?.optInt("up") ?: 0) / 1000).toString()) }
    val apps = remember { mutableStateOf((k?.optString("apps") ?: "").split(',').filter { it.isNotBlank() }.toSet()) }
    var tidur by remember { mutableStateOf((k?.optInt("tidur") ?: 0) == 1) }
    var kekal by remember { mutableStateOf((k?.optInt("kekal") ?: 0) == 1) }
    var utama by remember { mutableStateOf((k?.optInt("utama") ?: 0) == 1) }
    var msg by remember { mutableStateOf("") }
    var mj by remember { mutableStateOf(0) }
    var tanya by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    androidx.activity.compose.BackHandler { tutup() }
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(bottom = 12.dp)) {
        Kad(d.optString("mac"), ikon = "🏷️") {
            Medan(nama, { nama = it.take(32) }, t("nama_peranti"))
            Sub(t("mod_akses"))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Pilih(t("mod_bebas"), mod == 0) { mod = 0 }
                Pilih(t("mod_sekat"), mod == 1) { mod = 1 }
                Pilih(t("mod_jadual"), mod == 2) { mod = 2 }
            }
            if (mod == 2) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Medan(mula, { mula = it }, t("mula"), Modifier.weight(1f)); Medan(tamat, { tamat = it }, t("tamat"), Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    HARI.forEach { h -> Pilih(t("h_$h"), h in pilihHari.value) { pilihHari.value = if (h in pilihHari.value) pilihHari.value - h else pilihHari.value + h } }
                }
            }
            Teks(t("kl_tajuk"), 15, Tema.pal.teks, true)
            if (kwLama) Mesej(t("kawal_lama"), 3) else {
                Medan(had, { had = it.filter { c -> c.isDigit() }.take(4) }, t("kl_had_masa"), nombor = true)
                if ((k?.optInt("had") ?: 0) > 0) Sub(t("kl_guna") + ": " + (k?.optInt("guna") ?: 0) + " " + t("min") + (if (k?.optBoolean("habis") == true) "  🔒" else ""))
                Suis(t("kl_jejak"), jejak) { jejak = it }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Medan(dn, { dn = it.filter { c -> c.isDigit() }.take(4) }, t("kl_down"), Modifier.weight(1f), nombor = true)
                    Medan(up, { up = it.filter { c -> c.isDigit() }.take(4) }, t("kl_up"), Modifier.weight(1f), nombor = true)
                }
                Sub(t("kl_apps"))
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    APLIKASI.forEach { (id, nm) -> Pilih(nm, id in apps.value) { apps.value = if (id in apps.value) apps.value - id else apps.value + id } }
                }
                Sub(t("kl_apps_info"))
                Suis(t("kl_tidur"), tidur) { tidur = it }
                Suis(t("kl_kekal"), kekal) { kekal = it }
                Suis(t("kl_utama"), utama) { utama = it }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Btn(t("simpan")) {
                    val re = Regex("^([01][0-9]|2[0-3]):[0-5][0-9]$")
                    if (mod == 2 && (!re.matches(mula) || !re.matches(tamat))) { msg = t("masa_hhmm"); mj = 2 }
                    else if (mod == 2 && pilihHari.value.isEmpty()) { msg = t("pilih_hari"); mj = 2 }
                    else scope.launch {
                        val r = Api.skrip("dev.sh", "set", d.optString("mac"), nama.ifBlank { "-" }, mod.toString(), mula, tamat, HARI.filter { it in pilihHari.value }.joinToString(" "))
                        if (r.optBoolean("ok")) {
                            if (!kwLama) {
                                val z = Api.skrip("kawal.sh", "set", d.optString("mac"), (had.toIntOrNull() ?: 0).toString(), if (jejak) "1" else "0", ((dn.toIntOrNull() ?: 0) * 1000).toString(), ((up.toIntOrNull() ?: 0) * 1000).toString(), apps.value.joinToString(","), if (tidur) "1" else "0", if (kekal) "1" else "0", if (utama) "1" else "0")
                                if (!z.optBoolean("ok")) { msg = z.ralat(); mj = 2; return@launch }
                            }
                            siap(); tutup()
                        } else { msg = r.ralat(); mj = 2 }
                    }
                }
                Btn(t("lupakan"), sekunder = true) { tanya = true }
                Btn(t("batal"), sekunder = true) { tutup() }
            }
            Mesej(msg, mj)
        }
    }
    if (tanya) Sahkan(t("lupakan"), t("lupakan_tanya"), {
        tanya = false
        scope.launch { val r = Api.skrip("dev.sh", "forget", d.optString("mac")); if (!kwLama) Api.skrip("kawal.sh", "set", d.optString("mac"), "0", "0", "0", "0", "", "0", "0", "0"); if (r.optBoolean("ok")) { siap(); tutup() } else { msg = r.ralat(); mj = 2 } }
    }, { tanya = false })
}

@Composable
private fun Layari(d: JSONObject, tutup: () -> Unit) {
    var aktif by remember { mutableStateOf(false) }
    var senarai by remember { mutableStateOf(listOf<JSONObject>()) }
    var ip by remember { mutableStateOf("") }
    var msg by remember { mutableStateOf("") }
    var mj by remember { mutableStateOf(0) }
    var sedia by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    suspend fun muat() {
        val j = Api.skrip("dev.sh", "log", d.optString("mac"))
        if (j.optBoolean("ok")) { aktif = j.optBoolean("aktif"); ip = j.optString("ip"); senarai = j.a("log").objs(); msg = "" } else { msg = j.ralat(); mj = 2 }
        sedia = true
    }
    LaunchedEffect(Unit) { muat() }
    androidx.activity.compose.BackHandler { tutup() }
    val nama = d.optString("nama").ifBlank { d.optString("host").let { if (it == "*" || it.isBlank()) t("tanpa_nama") else it } }
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(bottom = 12.dp)) {
        Hero {
            Teks("🌐 " + t("layari_tajuk"), 22, Tema.pal.teks, true)
            Teks(nama, 15, Tema.pal.teks, true)
            Sub(d.optString("mac") + "  ·  " + d.optString("ip"))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Btn(t("muat_semula"), sekunder = true) { scope.launch { muat() } }
                Btn(t("tutup"), sekunder = true) { tutup() }
            }
            Mesej(msg, mj)
        }
        Kad(t("layari_rakam"), ikon = "🔎") {
            Suis(t("layari_rakam"), aktif) { v ->
                scope.launch {
                    val r = Api.skrip("dev.sh", "dnslog", if (v) "on" else "off")
                    if (r.optBoolean("ok")) { aktif = v; if (!v) senarai = emptyList() } else { msg = r.ralat(); mj = 2 }
                }
            }
            Sub(t("layari_info"))
        }
        if (aktif) {
            Kad(t("layari_senarai") + " (" + senarai.size + ")", ikon = "🕘") {
                if (senarai.isEmpty() && sedia) Sub(t("layari_kosong"))
                senarai.forEach { e -> Baris(e.optString("d"), e.optString("t") + "  ×" + e.optInt("n")) }
                if (senarai.isNotEmpty()) Btn(t("padam_log"), sekunder = true) {
                    scope.launch { Api.skrip("dev.sh", "clearlog"); muat() }
                }
            }
        }
    }
}

@Composable
private fun ModPantas(kw: JSONObject?, lama: Boolean, segar: suspend () -> Unit) {
    val scope = rememberCoroutineScope()
    var aktif by remember(kw) { mutableStateOf((kw?.optString("mod") ?: "").ifBlank { "bebas" }) }
    var gam by remember(kw) { mutableStateOf(((kw?.optInt("gaming") ?: 5000) / 1000).toString()) }
    var iklan by remember(kw) { mutableStateOf(kw?.optBoolean("iklan") == true) }
    var msg by remember { mutableStateOf("") }
    var mj by remember { mutableStateOf(0) }
    suspend fun tetap(m: String) {
        val g = (gam.toIntOrNull() ?: 5).coerceAtLeast(1) * 1000
        val r = Api.skrip("kawal.sh", "mod", "set", m, g.toString())
        if (r.optBoolean("ok")) { aktif = m; msg = t("disimpan"); mj = 1; segar() } else { msg = r.ralat(); mj = 2 }
    }
    Kad(t("mod_pantas"), ikon = "⚡") {
        if (lama) { Mesej(t("kawal_lama"), 3); return@Kad }
        Sub(t("mp_${aktif}_n"))
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("bebas" to "mod_bebas", "tidur" to "mp_tidur", "keluar" to "mp_keluar", "gaming" to "mp_gaming").forEach { (id, k) ->
                Pilih(t(k), aktif == id) { if (!Sesi.buka()) { msg = t("terkunci"); mj = 3 } else scope.launch { tetap(id) } }
            }
        }
        if (aktif == "gaming" || aktif == "bebas") {
            Medan(gam, { gam = it.filter { c -> c.isDigit() }.take(3) }, t("mp_had_gaming"), nombor = true)
            if (aktif == "gaming") Btn(t("simpan"), sekunder = true) { scope.launch { tetap("gaming") } }
        }
        Suis(t("iklan_dns"), iklan) { v ->
            if (!Sesi.buka()) { msg = t("terkunci"); mj = 3 } else scope.launch {
                val r = Api.skrip("kawal.sh", "iklan", if (v) "on" else "off")
                if (r.optBoolean("ok")) { iklan = v; msg = t("disimpan"); mj = 1 } else { msg = r.ralat(); mj = 2 }
            }
        }
        Sub(t("iklan_info"))
        Mesej(msg, mj)
    }
}
