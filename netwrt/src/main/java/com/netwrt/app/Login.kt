package com.netwrt.app

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.horizontalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun LogMasuk() {
    val ctx = LocalContext.current
    var senarai by remember { mutableStateOf(Modem.senarai()) }
    var ip by remember { mutableStateOf(gatewayIp(ctx) ?: "192.168.1.1") }
    var nama by remember { mutableStateOf(Modem.namaUntuk(ip)) }
    var namaAuto by remember { mutableStateOf(nama.isNotBlank()) }
    var namaLama by remember { mutableStateOf(Modem.senaraiNama()) }
    var kata by remember { mutableStateOf("") }
    var ingat by remember { mutableStateOf(true) }
    var msg by remember { mutableStateOf("") }; var mj by remember { mutableStateOf(0) }
    var sibuk by remember { mutableStateOf(false) }
    var pasang by remember { mutableStateOf(false) }
    var jumpa by remember { mutableStateOf(listOf<String>()) }
    var mencari by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    suspend fun cari(auto: Boolean) {
        mencari = true; if (!auto) { msg = t("mencari_modem"); mj = 3 }
        val l = cariModem(ctx); jumpa = l; mencari = false
        if (l.isNotEmpty()) { if (auto && gatewayIp(ctx) !in l || !auto) ip = l.first(); if (!auto) { msg = t("modem_dijumpai") + " " + l.joinToString(", "); mj = 1 } }
        else if (!auto) { msg = t("modem_tak_dijumpai"); mj = 2 }
    }
    LaunchedEffect(Unit) { cari(true) }
    LaunchedEffect(ip) { if (nama.isBlank() || namaAuto) { val x = Modem.namaUntuk(ip); if (x.isNotBlank()) { nama = x; namaAuto = true } } }

    suspend fun cuba(n: String, i: String, k: String, simpan: Boolean) {
        sibuk = true; msg = t("menyambung"); mj = 3
        Ssh.tutup(); Ssh.host = i; Ssh.pass = k
        val r = try { withContext(Dispatchers.IO) { Ssh.run("ubus call system board; test -x /usr/libexec/netwrt/apl.sh -o -x /usr/libexec/netwrt/licence.sh && echo NETWRT_ADA", null, 20) } } catch (e: SalahKata) { "AUTH" } catch (e: Exception) { "ERR:" + (e.message ?: "") }
        sibuk = false
        if (r == "AUTH") { msg = t("kata_salah"); mj = 2 }
        else if (r.startsWith("ERR:")) { msg = t("tiada_sambungan") + " " + r.drop(4); mj = 2 }
        else {
            Modem.ingatNama(n, i); namaLama = Modem.senaraiNama()
            if (simpan) { Modem.simpan(n.ifBlank { Modem.namaUntuk(i) }.ifBlank { i }, i, k); senarai = Modem.senarai() }
            Store.put("ip_terakhir", i)
            Sesi.biasa = r.contains("AW1000", true) && !r.contains("Ultra", true)
            if (!r.contains("NETWRT_ADA")) { pasang = true; msg = t("belum_dipasang"); mj = 3 } else Sesi.masuk = true
        }
    }

    fun sambung(m: MdmInfo) {
        if (m.kata.isEmpty()) { nama = m.nama; ip = m.ip; namaAuto = false; msg = t("masuk_kata_semula"); mj = 3; return }
        if (Store.bool("bio") && Bio.ada(ctx)) Bio.sahkan(ctx, t("bio_tajuk"), t("batal"), { scope.launch { cuba(m.nama, m.ip, m.kata, true) } }, { s -> if (s.isNotBlank()) { msg = s; mj = 2 } })
        else scope.launch { cuba(m.nama, m.ip, m.kata, true) }
    }

    LaunchedEffect(Unit) {
        if (Store.bool("bio") && Bio.ada(ctx)) { val m = senarai.firstOrNull { it.ip == Store.str("ip_terakhir") }; if (m != null) sambung(m) }
    }

    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(top = 24.dp)) {
        Hero {
            Teks("NetWrt", 34, Tema.pal.teks, true)
            Sub(t("log_info"))
        }
        if (senarai.isNotEmpty()) Kad(t("modem_saya"), ikon = "📡") {
            senarai.forEach { m ->
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Column(Modifier.weight(1f)) { Teks(m.nama, 16, Tema.pal.teks, true); Sub(m.ip) }
                    Btn(t("sambung"), aktif = !sibuk) { sambung(m) }
                    Btn("✕", sekunder = true, aktif = !sibuk) { Modem.buang(m.ip); senarai = Modem.senarai() }
                }
            }
        }
        Kad(t("tambah_modem"), ikon = "➕") {
            Medan(nama, { nama = it; namaAuto = false }, t("nama_modem"))
            if (namaLama.isNotEmpty()) Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) { namaLama.forEach { j -> Cip(j, Tema.pal.ac2) { nama = j; namaAuto = false } } }
            Medan(ip, { ip = it.trim() }, t("alamat_modem"))
            if (jumpa.size > 1) Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) { jumpa.forEach { j -> Cip(j, Tema.pal.ac) { ip = j } } }
            Btn(if (mencari) t("mencari_modem") else t("cari_modem"), aktif = !mencari && !sibuk, sekunder = true) { scope.launch { cari(false) } }
            Medan(kata, { kata = it }, t("kata_root"), kata = true)
            Suis(t("ingat"), ingat) { ingat = it }
            Btn(if (sibuk) t("menyambung") else t("masuk"), aktif = !sibuk, mod = Modifier.fillMaxWidth()) {
                if (ip.isBlank() || kata.isBlank()) { msg = t("isi_semua"); mj = 2 } else scope.launch { cuba(nama, ip, kata, ingat) }
            }
        }
        if (msg.isNotBlank()) Kad { Mesej(msg, mj) }
        Kad(t("cuba_demo"), ikon = "🎬") {
            Sub(t("demo_info"))
            Btn(t("cuba_demo"), sekunder = true, mod = Modifier.fillMaxWidth()) { Demo.mulaDemo() }
        }
        if (pasang) Kad(t("pasang_semula"), ikon = "🛠️") {
            Sub(t("pasang_info2"))
            Btn(t("pasang_sekarang"), mod = Modifier.fillMaxWidth()) {
                scope.launch {
                    sibuk = true; msg = t("memuat_naik"); mj = 3
                    try {
                        val b = withContext(Dispatchers.IO) { val st = Ssh.run("ubus call system board", null, 20); val ultra = st.contains("AW1000_Ultra"); val biasa = st.contains("AW1000", true) && !st.contains("Ultra", true); if (!ultra && !biasa) throw Exception(t("bukan_ultra")); Sesi.biasa = biasa; ctx.assets.open(if (biasa) "pasang-aw1000.tgz" else "pasang-0.3.tgz").readBytes() }
                        withContext(Dispatchers.IO) { Ssh.run("tar xzf - -C /", b, 90); Ssh.run("sh /usr/libexec/netwrt/post-install.sh", null, 120); Ssh.run("/usr/libexec/netwrt/update.sh check; /usr/libexec/netwrt/update.sh apply", null, 150) }
                        msg = t("pasang_siap"); mj = 1; pasang = false; Sesi.masuk = true
                    } catch (e: Exception) { msg = e.message ?: t("gagal"); mj = 2 }
                    sibuk = false
                }
            }
        }
        Spacer(Modifier.height(20.dp))
    }
}
