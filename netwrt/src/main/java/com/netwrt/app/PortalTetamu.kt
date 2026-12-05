package com.netwrt.app

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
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

private val TEMPOH = listOf(60 to ("1 jam" to "1 hour"), 180 to ("3 jam" to "3 hours"), 720 to ("12 jam" to "12 hours"),
    1440 to ("1 hari" to "1 day"), 10080 to ("7 hari" to "7 days"), 0 to ("Tanpa had" to "No limit"))

/** Portal Wi-Fi tetamu: setuju syarat, kelulusan pemilik, penapis lucah/judi. AW1000 dan AW1000 Ultra. */
@Composable
fun PortalTetamu() {
    var j by remember { mutableStateOf<JSONObject?>(null) }
    var msg by remember { mutableStateOf("") }
    var mj by remember { mutableStateOf(0) }
    var tanya by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    suspend fun muat() { val r = Api.skrip("tetamu.sh", "status"); if (r.optBoolean("ok")) j = r else if (j == null) { msg = r.ralat(); mj = 2 } }
    LaunchedEffect(Unit) { while (true) { muat(); delay(6000) } }
    fun act(vararg a: String) {
        if (!Sesi.buka()) { msg = t("terkunci"); mj = 3; return }
        scope.launch { msg = t("memproses"); mj = 3; val r = Api.skrip("tetamu.sh", *a); if (r.optBoolean("ok")) { msg = t("disimpan"); mj = 1 } else { msg = r.ralat(); mj = 2 }; delay(800); muat() }
    }
    Kad(tx("Portal tetamu & kelulusan", "Guest portal & approval"), ikon = "🛎️") {
        Sub(tx("Tetamu perlu bersetuju dengan syarat penggunaan (dilarang laman lucah dan judi) dan menunggu kelulusan anda sebelum mendapat internet, seperti Wi-Fi hotel. Wi-Fi tetamu dipindahkan ke rangkaian berasingan 192.168.2.x.",
            "Guests must agree to the terms of use (no adult or gambling sites) and wait for your approval before getting internet, like hotel Wi-Fi. Guest Wi-Fi moves to a separate 192.168.2.x network."))
        val x = j
        if (x == null) { Sub(t("memuatkan")); Mesej(msg, mj); return@Kad }
        val on = x.optBoolean("portal")
        Baris(tx("Portal", "Portal"), if (on) tx("Hidup", "On") else tx("Mati", "Off"), if (on) Tema.ok else Tema.pal.sub)
        if (!on) Btn(tx("Hidupkan", "Turn on")) { if (!Sesi.buka()) { msg = t("terkunci"); mj = 3 } else tanya = true }
        else {
            Suis(tx("Lulus automatik selepas tetamu bersetuju", "Approve automatically after the guest agrees"), x.optBoolean("auto")) { v -> act("auto", if (v) "1" else "0") }
            Suis(tx("Sekat laman lucah dan judi untuk tetamu", "Block adult and gambling sites for guests"), x.optBoolean("penapis")) { v -> act("penapis", if (v) "1" else "0") }
            Suis(tx("Sekat iklan untuk tetamu (asas)", "Block ads for guests (basic)"), x.optBoolean("iklan")) { v -> act("iklan", if (v) "1" else "0"); if (v) { msg = tx("Muat turun senarai iklan bermula. Ia mengambil masa beberapa minit.", "Ad list download started. It takes a few minutes."); mj = 3 } }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Sub(tx("Senarai penapis: ", "Filter list: ") + x.optInt("senarai") + tx(" domain", " domains") + if (x.optBoolean("iklan")) tx(" · Iklan: ", " · Ads: ") + x.optInt("senarai_iklan") else "")
                Cip(tx("Kemas kini", "Update"), Tema.pal.ac) { act("senarai") }
            }
            Teks(tx("Tempoh kelulusan", "Approval period"), 13, Tema.pal.sub)
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                TEMPOH.forEach { (m, n) -> val p = x.optInt("minit") == m; Cip((if (p) "● " else "") + tx(n.first, n.second), if (p) Tema.pal.ac else Tema.pal.sub) { if (!p) act("minit", m.toString()) } }
            }
            val w = x.a("menunggu").objs()
            Teks(tx("Menunggu kelulusan", "Waiting for approval") + " (" + w.size + ")", 15, Tema.amaran, true, Modifier.padding(top = 8.dp))
            if (w.isEmpty()) Sub(tx("Tiada", "None"))
            w.forEach { d ->
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Teks("🛎️ " + d.optString("nama").let { if (it.isBlank() || it == "Tetamu") tx("Tetamu", "Guest") else it }, 14, Tema.pal.teks, true)
                    Sub(d.optString("mac") + "  ·  " + d.optString("ip"))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Btn(tx("Luluskan", "Approve")) { act("lulus", d.optString("mac"), x.optInt("minit").toString()) }
                        Btn(tx("Tolak", "Decline"), sekunder = true) { act("tolak", d.optString("mac")) }
                    }
                }
            }
            val l = x.a("lulus").objs()
            Teks(tx("Diluluskan", "Approved") + " (" + l.size + ")", 15, Tema.ok, true, Modifier.padding(top = 8.dp))
            if (l.isEmpty()) Sub(tx("Tiada", "None"))
            l.forEach { d ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Column(Modifier.weight(1f)) {
                        Teks(d.optString("nama").let { if (it.isBlank() || it == "Tetamu") tx("Tetamu", "Guest") else it }, 14, Tema.pal.teks, true)
                        Sub(d.optString("mac") + (if (d.optInt("baki") > 0) "  ·  " + (d.optInt("baki") / 60 + 1) + " min" else "  ·  " + tx("tanpa had", "no limit")))
                    }
                    Btn(tx("Putuskan", "Disconnect"), sekunder = true) { act("putus", d.optString("mac")) }
                }
            }
            Btn(tx("Matikan portal", "Turn off portal"), sekunder = true, mod = Modifier.fillMaxWidth()) { act("off") }
        }
        Mesej(msg, mj)
    }
    if (tanya) Sahkan(tx("Hidupkan portal tetamu?", "Turn on the guest portal?"),
        tx("Wi-Fi tetamu akan dipindahkan ke rangkaian berasingan dan Wi-Fi mungkin terputus seketika. Tunggu kira-kira 30 saat.",
            "Guest Wi-Fi will move to a separate network and Wi-Fi may drop briefly. Wait about 30 seconds."),
        ya = { tanya = false; act("on") }, tidak = { tanya = false })
}
