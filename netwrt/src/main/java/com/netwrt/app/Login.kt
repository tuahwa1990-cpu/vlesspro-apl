package com.netwrt.app

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun LogMasuk() {
    val ctx = LocalContext.current
    var ip by remember { mutableStateOf(Store.str("ip").ifBlank { gatewayIp(ctx) ?: "192.168.1.1" }) }
    var kata by remember { mutableStateOf(Store.str("kata")) }
    var ingat by remember { mutableStateOf(Store.bool("ingat", true)) }
    var msg by remember { mutableStateOf("") }; var mj by remember { mutableStateOf(0) }
    var sibuk by remember { mutableStateOf(false) }
    var pasang by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(top = 40.dp)) {
        Hero {
            Teks("NetWrt", 34, Tema.pal.teks, true)
            Sub(t("log_info"))
            Medan(ip, { ip = it.trim() }, t("alamat_modem"))
            Medan(kata, { kata = it }, t("kata_root"), kata = true)
            Suis(t("ingat"), ingat) { ingat = it }
            Btn(if (sibuk) t("menyambung") else t("masuk"), aktif = !sibuk, mod = Modifier.fillMaxWidth()) {
                if (ip.isBlank() || kata.isBlank()) { msg = t("isi_semua"); mj = 2 } else scope.launch {
                    sibuk = true; msg = t("menyambung"); mj = 3
                    Ssh.tutup(); Ssh.host = ip; Ssh.pass = kata
                    val r = try { withContext(Dispatchers.IO) { Ssh.run("ubus call system board; test -x /usr/libexec/netwrt/apl.sh -o -x /usr/libexec/netwrt/licence.sh && echo NETWRT_ADA", null, 20) } } catch (e: SalahKata) { "AUTH" } catch (e: Exception) { "ERR:" + (e.message ?: "") }
                    sibuk = false
                    if (r == "AUTH") { msg = t("kata_salah"); mj = 2 }
                    else if (r.startsWith("ERR:")) { msg = t("tiada_sambungan") + " " + r.drop(4); mj = 2 }
                    else {
                        Store.put("ip", ip); if (ingat) Store.put("kata", kata) else Store.buang("kata"); Store.putB("ingat", ingat)
                        if (!r.contains("NETWRT_ADA")) { pasang = true; msg = t("belum_dipasang"); mj = 3 }
                        else Sesi.masuk = true
                    }
                }
            }
            Mesej(msg, mj)
        }
        if (pasang) Kad(t("pasang_semula"), ikon = "🛠️") {
            Sub(t("pasang_info2"))
            val ctx2 = LocalContext.current
            Btn(t("pasang_sekarang"), mod = Modifier.fillMaxWidth()) {
                scope.launch {
                    sibuk = true; msg = t("memuat_naik"); mj = 3
                    try {
                        val b = withContext(Dispatchers.IO) { val st = Ssh.run("ubus call system board", null, 20); if (!st.contains("AW1000_Ultra")) throw Exception(t("bukan_ultra")); ctx2.assets.open("pasang-0.3.tgz").readBytes() }
                        withContext(Dispatchers.IO) { Ssh.run("tar xzf - -C /", b, 90); Ssh.run("sh /usr/libexec/netwrt/post-install.sh", null, 120); Ssh.run("/usr/libexec/netwrt/update.sh check; /usr/libexec/netwrt/update.sh apply", null, 150) }
                        msg = t("pasang_siap"); mj = 1; pasang = false; Sesi.masuk = true
                    } catch (e: Exception) { msg = e.message ?: "Gagal"; mj = 2 }
                    sibuk = false
                }
            }
        }
        Spacer(Modifier.height(20.dp))
    }
}
