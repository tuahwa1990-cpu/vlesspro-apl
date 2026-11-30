package com.netwrt.app

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private data class Rekod(val t: Long, val arah: String, val nombor: String, val hasil: String, val saat: Int)

/** Telefon analog (port RJ11) pada AW1000 Ultra: dail, jawab, putuskan dan log panggilan. Sama seperti panel web. */
@Composable
fun Telefon() {
    val scope = rememberCoroutineScope()
    var hidup by remember { mutableStateOf(false) }
    var proses by remember { mutableStateOf(false) }
    var keadaan by remember { mutableStateOf("") }
    var gagang by remember { mutableStateOf("") }
    var nomborAktif by remember { mutableStateOf("") }
    var ada by remember { mutableStateOf(true) }
    var nombor by remember { mutableStateOf("") }
    var mm by remember { mutableStateOf("") }; var mmj by remember { mutableStateOf(0) }
    val log = remember { mutableStateListOf<Rekod>() }

    suspend fun muat() {
        val j = Api.skrip("phone.sh", "get")
        if (!j.optBoolean("ok")) { ada = false; return }
        ada = true
        hidup = j.optBoolean("hidup"); proses = j.optBoolean("proses")
        keadaan = j.optString("keadaan"); gagang = j.optString("gagang"); nomborAktif = j.optString("nombor")
        val a = j.optJSONArray("log")
        log.clear()
        if (a != null) for (i in 0 until a.length()) { val o = a.getJSONObject(i); log.add(Rekod(o.optLong("t"), o.optString("arah"), o.optString("nombor"), o.optString("hasil"), o.optInt("saat"))) }
    }
    LaunchedEffect(Unit) { while (true) { muat(); delay(3000) } }

    fun hantar(skrip: String, vararg arg: String, ok: String) {
        if (!Sesi.buka()) { mm = t("terkunci"); mmj = 3; return }
        scope.launch {
            mm = t("menghantar"); mmj = 3
            val r = Api.skrip("phone.sh", *arg)
            if (r.optBoolean("ok")) { mm = ok; mmj = 1 } else { mm = r.ralat(); mmj = 2 }
            muat()
        }
    }

    if (!ada) {
        Kad(t("telefon"), ikon = "☎️") { Sub(t("tel_tiada")) }
        return
    }
    val masuk = keadaan == "ringing"
    Kad(t("telefon"), ikon = "☎️") {
        Baris(t("tel_perkhidmatan"), if (hidup) t("tel_aktif") else if (proses) t("tel_memulakan") else t("tel_tidak_aktif"))
        Baris(t("tel_gagang"), when (gagang) { "up" -> t("tel_diangkat"); "down" -> t("tel_diletak"); else -> "-" })
        Teks(when (keadaan) {
            "ringing" -> t("tel_masuk") + (if (nomborAktif.isNotBlank()) ": $nomborAktif" else "")
            "call" -> t("tel_dalam_panggilan") + (if (nomborAktif.isNotBlank()) ": $nomborAktif" else "")
            "digits" -> t("tel_tunggu_nombor")
            "busy" -> t("tel_sibuk")
            else -> t("tel_tiada_panggilan")
        }, if (masuk) 20 else 14, Tema.pal.teks, masuk)
        if (masuk) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Btn(t("tel_jawab")) { hantar("phone.sh", "answer", ok = t("tel_dijawab")) }
            Btn(t("tel_tolak"), sekunder = true) { hantar("phone.sh", "hangup", ok = t("tel_diputuskan")) }
        }
        Teks(nombor.ifEmpty { " " }, 22, Tema.pal.teks, true)
        listOf("123", "456", "789", "*0#").forEach { r ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                r.forEach { c ->
                    val bt = androidx.compose.foundation.shape.RoundedCornerShape(18.dp)
                    androidx.compose.foundation.layout.Box(
                        Modifier.weight(1f).height(66.dp).clip(bt)
                            .background(Tema.pal.teks.copy(alpha = 0.09f), bt)
                            .border(1.dp, Tema.pal.teks.copy(alpha = 0.16f), bt)
                            .clickable { if (nombor.length < 20) nombor += c },
                        contentAlignment = androidx.compose.ui.Alignment.Center
                    ) { Teks(c.toString(), 28, Tema.pal.teks, true) }
                }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Btn(t("tel_dail"), mod = Modifier.weight(1f)) {
                if (nombor.length < 3) { mm = t("tel_masuk_nombor"); mmj = 2 } else hantar("phone.sh", "dial", nombor, ok = t("tel_mendail") + " " + nombor)
            }
            Btn(t("tel_putuskan"), sekunder = true, mod = Modifier.weight(1f)) { hantar("phone.sh", "hangup", ok = t("tel_diputuskan")) }
            Btn(t("tel_padam"), sekunder = true, mod = Modifier.weight(1f)) { nombor = nombor.dropLast(1) }
        }
        Mesej(mm, mmj)
        Sub(t("tel_info"))
    }
    Kad(t("tel_log"), ikon = "🕘") {
        if (log.isEmpty()) Sub(t("tel_tiada_rekod"))
        val f = SimpleDateFormat("dd MMM, HH:mm", Locale.getDefault())
        log.forEach { r ->
            val hasil = when (r.hasil) { "completed" -> t("tel_bersambung"); "missed" -> t("tel_terlepas"); "unanswered" -> t("tel_tidak_dijawab"); else -> r.hasil }
            Baris((if (r.arah == "incoming") "⬇ " else "⬆ ") + r.nombor.ifBlank { "-" }, hasil + (if (r.saat > 0) " ${r.saat}s" else "") + " · " + f.format(Date(r.t * 1000)))
        }
        if (log.isNotEmpty()) Btn(t("tel_kosongkan"), sekunder = true) { hantar("phone.sh", "clear", ok = t("tel_log_kosong")) }
    }
}
