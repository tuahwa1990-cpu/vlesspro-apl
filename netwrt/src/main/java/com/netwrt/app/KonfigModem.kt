package com.netwrt.app

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONObject

/** Konfigurasi Modem (AW1000 biasa): mod rangkaian, kunci band, TTL, IMEI, mulakan semula modul 5G. Sama seperti panel web. */
@Composable
fun KonfigModem() {
    val scope = rememberCoroutineScope()
    var mode by remember { mutableStateOf("AUTO") }
    var nrmode by remember { mutableStateOf("0") }
    val supNr = remember { mutableStateListOf<String>() }
    val supLte = remember { mutableStateListOf<String>() }
    val selNr = remember { mutableStateListOf<String>() }
    val selLte = remember { mutableStateListOf<String>() }
    var kini by remember { mutableStateOf("") }
    var mm by remember { mutableStateOf("") }; var mmj by remember { mutableStateOf(0) }
    var bm by remember { mutableStateOf("") }; var bmj by remember { mutableStateOf(0) }
    var tm by remember { mutableStateOf("") }; var tmj by remember { mutableStateOf(0) }
    var im by remember { mutableStateOf("") }; var imj by remember { mutableStateOf(0) }
    var rm by remember { mutableStateOf("") }; var rmj by remember { mutableStateOf(0) }
    var ttl by remember { mutableStateOf("") }
    var ttlAda by remember { mutableStateOf(true) }
    var imeiKini by remember { mutableStateOf("-") }
    var imeiAsal by remember { mutableStateOf("") }
    var imeiBaru by remember { mutableStateOf("") }
    var faham by remember { mutableStateOf(false) }
    var sahkanImei by remember { mutableStateOf(false) }
    var sahkanPulih by remember { mutableStateOf(false) }
    var sahkanRs by remember { mutableStateOf(false) }

    fun senarai(s: String) = s.split("/").filter { it.isNotBlank() && it != "0" }
    suspend fun muat() {
        val j = Api.skrip("modemcfg.sh", "get")
        if (j.optBoolean("ok")) {
            val b = j.o("band")
            supNr.clear(); supNr.addAll(senarai(b.optString("support_nr_band"))); supLte.clear(); supLte.addAll(senarai(b.optString("support_lte_band")))
            val cn = senarai(b.optString("current_nr_band")); val cl = senarai(b.optString("current_lte_band"))
            selNr.clear(); selNr.addAll(if (cn.isEmpty()) supNr else cn); selLte.clear(); selLte.addAll(if (cl.isEmpty()) supLte else cl)
            kini = "5G " + (if (cn.isEmpty()) "Auto" else cn.joinToString("/")) + " | 4G " + (if (cl.isEmpty()) "Auto" else cl.joinToString("/"))
            val m = j.optString("mode"); if (m.isNotBlank()) mode = m
            val n = j.optString("nrmode"); if (n.isNotBlank()) nrmode = n
        } else { bm = j.ralat(); bmj = 2 }
        val k = Api.skrip("ttlimei.sh", "get")
        if (k.optBoolean("ok")) {
            ttlAda = k.optBoolean("ttl_ada"); ttl = if (ttlAda) k.optInt("ttl").toString() else ""
            imeiKini = k.optString("imei").ifBlank { "-" }; imeiAsal = k.optString("imei_asal")
        }
    }
    LaunchedEffect(Unit) { muat() }

    fun kunci() { if (!Sesi.buka()) { bm = t("terkunci"); bmj = 3 } }

    Kad(t("mod_rangkaian"), ikon = "📡") {
        Sub(t("mod_rangkaian_info"))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("AUTO" to "Auto", "LTE:NR5G" to "4G + 5G", "LTE" to "4G", "NR5G" to "5G").forEach { (v, l) -> Pilih(l, mode == v) { mode = v } }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("0" to "NSA + SA", "1" to "NSA", "2" to "SA").forEach { (v, l) -> Pilih(l, nrmode == v) { nrmode = v } }
        }
        Btn(t("guna_mod")) {
            if (!Sesi.buka()) { mm = t("terkunci"); mmj = 3 } else scope.launch {
                mm = t("menghantar"); mmj = 3
                val a = Api.skrip("modemcfg.sh", "mode", mode)
                if (!a.optBoolean("ok")) { mm = a.ralat(); mmj = 2 } else { val b = Api.skrip("modemcfg.sh", "nrmode", nrmode); if (b.optBoolean("ok")) { mm = t("mod_dikemas"); mmj = 1 } else { mm = b.ralat(); mmj = 2 } }
            }
        }
        Mesej(mm, mmj)
    }

    Kad(t("kunci_band"), ikon = "🔒") {
        Sub(t("kunci_band_info"))
        Teks(t("band_5g"), 13, Tema.pal.sub)
        supNr.chunked(4).forEach { r -> Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) { r.forEach { b -> Pilih("n$b", b in selNr) { if (b in selNr) selNr.remove(b) else selNr.add(b) } } } }
        Teks(t("band_4g"), 13, Tema.pal.sub)
        supLte.chunked(4).forEach { r -> Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) { r.forEach { b -> Pilih("B$b", b in selLte) { if (b in selLte) selLte.remove(b) else selLte.add(b) } } } }
        if (kini.isNotBlank()) Sub(t("kunci_semasa") + ": " + kini)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Btn(t("kunci_dipilih")) {
                if (!Sesi.buka()) { kunci() } else if (selNr.isEmpty() && selLte.isEmpty()) { bm = t("pilih_band"); bmj = 2 } else scope.launch {
                    bm = t("mengunci"); bmj = 3
                    val r = Api.skrip("modemcfg.sh", "band", selLte.sortedBy { it.toInt() }.joinToString("/"), selNr.sortedBy { it.toInt() }.joinToString("/"))
                    if (r.optBoolean("ok")) { bm = t("band_dikunci"); bmj = 1; delay(6000); muat() } else { bm = r.ralat(); bmj = 2 }
                }
            }
            Btn(t("auto_buka"), sekunder = true) {
                if (!Sesi.buka()) { kunci() } else scope.launch {
                    bm = t("mengunci"); bmj = 3
                    val r = Api.skrip("modemcfg.sh", "bandauto")
                    if (r.optBoolean("ok")) { bm = t("semua_band"); bmj = 1; delay(6000); muat() } else { bm = r.ralat(); bmj = 2 }
                }
            }
        }
        Mesej(bm, bmj)
    }

    Kad("TTL", ikon = "⏱️") {
        Sub(t("ttl_info"))
        if (!ttlAda) Sub(t("ttl_tiada"))
        Medan(ttl, { ttl = it.filter { c -> c.isDigit() }.take(3) }, t("ttl_baharu"), nombor = true)
        Btn(t("simpan"), aktif = ttlAda) {
            val v = ttl.toIntOrNull()
            if (!Sesi.buka()) { tm = t("terkunci"); tmj = 3 } else if (v == null || v !in 1..255) { tm = t("nilai_tidak_sah"); tmj = 2 } else scope.launch {
                tm = t("menyimpan"); tmj = 3
                val r = Api.skrip("ttlimei.sh", "ttl", v.toString())
                if (r.optBoolean("ok")) { tm = t("ttl_diset"); tmj = 1 } else { tm = r.ralat(); tmj = 2 }
            }
        }
        Mesej(tm, tmj)
    }

    Kad("IMEI", ikon = "🪪") {
        Sub(t("imei_info"))
        Baris(t("imei_semasa"), imeiKini)
        Baris(t("imei_asal"), imeiAsal.ifBlank { t("belum_ditukar") })
        Medan(imeiBaru, { imeiBaru = it.filter { c -> c.isDigit() }.take(15) }, t("imei_baharu"), nombor = true)
        Suis(t("faham_sah"), faham) { faham = it }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Btn(t("tukar_imei")) {
                if (!Sesi.buka()) { im = t("terkunci"); imj = 3 } else if (!faham) { im = t("tanda_pengakuan"); imj = 2 } else if (imeiBaru.length != 15) { im = t("imei_15"); imj = 2 } else sahkanImei = true
            }
            Btn(t("pulih_imei"), sekunder = true, aktif = imeiAsal.isNotBlank()) { if (Sesi.buka()) sahkanPulih = true else { im = t("terkunci"); imj = 3 } }
        }
        Sub(t("imei_mula_semula"))
        Mesej(im, imj)
    }

    Kad(t("modem_5g"), ikon = "🔄") {
        Sub(t("mula_semula_info"))
        Btn(t("mula_semula_modem"), sekunder = true) { if (Sesi.buka()) sahkanRs = true else { rm = t("terkunci"); rmj = 3 } }
        Mesej(rm, rmj)
    }

    if (sahkanImei) Sahkan(t("tukar_imei"), t("sahkan_imei") + " " + imeiBaru + "?", {
        sahkanImei = false
        scope.launch { im = t("menghantar"); imj = 3; val r = Api.skrip("ttlimei.sh", "imei", imeiBaru); if (r.optBoolean("ok")) { im = t("imei_ditukar"); imj = 1; delay(70000); muat() } else { im = r.ralat(); imj = 2 } }
    }, { sahkanImei = false })
    if (sahkanPulih) Sahkan(t("pulih_imei"), t("sahkan_pulih"), {
        sahkanPulih = false
        scope.launch { im = t("menghantar"); imj = 3; val r = Api.skrip("ttlimei.sh", "pulih"); if (r.optBoolean("ok")) { im = t("imei_dipulih"); imj = 1; delay(70000); muat() } else { im = r.ralat(); imj = 2 } }
    }, { sahkanPulih = false })
    if (sahkanRs) Sahkan(t("mula_semula_modem"), t("sahkan_mula_semula"), {
        sahkanRs = false
        scope.launch { val r = Api.skrip("modemcfg.sh", "restart"); if (r.optBoolean("ok")) { rm = t("modem_dimulakan"); rmj = 1 } else { rm = r.ralat(); rmj = 2 } }
    }, { sahkanRs = false })
}
