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
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import org.json.JSONObject

private val HARI = listOf("mon", "tue", "wed", "thu", "fri", "sat", "sun")

@Composable
fun Peranti() {
    var senarai by remember { mutableStateOf(listOf<JSONObject>()) }
    var msg by remember { mutableStateOf("") }
    var mj by remember { mutableStateOf(0) }
    var pilih by remember { mutableStateOf<JSONObject?>(null) }
    var layari by remember { mutableStateOf<JSONObject?>(null) }
    val scope = rememberCoroutineScope()
    suspend fun muat() {
        val j = Api.skrip("dev.sh", "list")
        if (j.optBoolean("ok")) senarai = j.a("peranti").objs() else { msg = j.ralat(); mj = 2 }
    }
    LaunchedEffect(Unit) { muat() }
    val lj = layari
    if (lj != null) { Layari(lj) { layari = null }; return }
    val p = pilih
    if (p != null) { Sunting(p, { pilih = null }) { scope.launch { muat() } }; return }
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(bottom = 12.dp)) {
        Hero {
            Teks("📱 " + t("peranti"), 24, Tema.pal.teks, true)
            Sub(t("peranti_info"))
            Btn(t("muat_semula"), sekunder = true) { scope.launch { muat() } }
            Mesej(msg, mj)
        }
        senarai.forEach { d ->
            Kad(mod = Modifier, ikon = if (d.optBoolean("online")) "🟢" else "⚪") {
                val nama = d.optString("nama").ifBlank { d.optString("host").let { if (it == "*" || it.isBlank()) t("tanpa_nama") else it } }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Teks(nama, 16, Tema.pal.teks, true)
                    Cip(if (d.optBoolean("online")) t("online") else t("offline"), if (d.optBoolean("online")) Tema.ok else Tema.pal.sub)
                }
                Sub(d.optString("mac") + "  ·  " + d.optString("ip"))
                val mod = d.optInt("mod")
                if (mod != 0) Teks(if (mod == 1) t("mod_sekat") else t("mod_jadual") + " " + d.optString("mula") + "–" + d.optString("tamat"), 13, Tema.amaran)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Btn(t("urus"), sekunder = true) { if (!Sesi.buka()) { msg = t("terkunci"); mj = 3 } else pilih = d }
                    Btn(t(if (mod == 1) "buka_sekat" else "sekat_pantas"), sekunder = mod != 1) {
                        if (!Sesi.buka()) { msg = t("terkunci"); mj = 3 } else scope.launch {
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
private fun Sunting(d: JSONObject, tutup: () -> Unit, siap: () -> Unit) {
    var nama by remember { mutableStateOf(d.optString("nama")) }
    var mod by remember { mutableStateOf(d.optInt("mod")) }
    var mula by remember { mutableStateOf(d.optString("mula").ifBlank { "22:00" }) }
    var tamat by remember { mutableStateOf(d.optString("tamat").ifBlank { "06:00" }) }
    val pilihHari = remember { mutableStateOf(d.optString("hari").split(' ', ',').filter { it.isNotBlank() }.toSet().ifEmpty { HARI.toSet() }) }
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
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Btn(t("simpan")) {
                    val re = Regex("^([01][0-9]|2[0-3]):[0-5][0-9]$")
                    if (mod == 2 && (!re.matches(mula) || !re.matches(tamat))) { msg = t("masa_hhmm"); mj = 2 }
                    else if (mod == 2 && pilihHari.value.isEmpty()) { msg = t("pilih_hari"); mj = 2 }
                    else scope.launch {
                        val r = Api.skrip("dev.sh", "set", d.optString("mac"), nama.ifBlank { "-" }, mod.toString(), mula, tamat, HARI.filter { it in pilihHari.value }.joinToString(" "))
                        if (r.optBoolean("ok")) { siap(); tutup() } else { msg = r.ralat(); mj = 2 }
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
        scope.launch { val r = Api.skrip("dev.sh", "forget", d.optString("mac")); if (r.optBoolean("ok")) { siap(); tutup() } else { msg = r.ralat(); mj = 2 } }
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
