package com.vlesspro.pemasang

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import org.json.JSONObject

private fun khUp(s: Int): String {
    val d = s / 86400; val h = s % 86400 / 3600; val m = s % 3600 / 60
    return if (d > 0) Bhs.f("{0} hari {1} jam", d, h) else if (h > 0) Bhs.f("{0} jam {1} minit", h, m) else Bhs.f("{0} minit", m)
}

private const val LAMA = "Modem ini belum ada ciri Kesihatan Modem. Kemas kini VLESS Pro pada modem ke 1.2.19 atau lebih baharu (Tetapan > Kemas kini), kemudian cuba lagi."

/** Modem lama tidak mengenali laluan baharu dan memulangkan halaman web (HTML), bukan JSON. */
private fun modemLama(s: String) = s.trimStart().startsWith("<")

/** Hasil semakan terakhir: true jika RAM rendah dan butang Lepas cache RAM patut dipaparkan. */
var khCachePerlu by mutableStateOf(false)
var khOk by mutableStateOf(false)
var khBaki by mutableStateOf(0)
var khParas by mutableStateOf(30)
var khPct by mutableStateOf(0)

/** Kesihatan modem: skor, butiran, proses paling banyak guna RAM, dan pelepasan cache RAM (bacaan sahaja + satu tindakan selamat). */
fun kesihatanModem(): List<Pair<Color, String>> {
    khOk = false; khCachePerlu = false
    val (_, s) = Modem.req("/api/kesihatan", null, 20000)
    if (modemLama(s)) return listOf(Wr.wn to Bhs.t(LAMA))
    val k = try { JSONObject(s) } catch (_: Exception) { return listOf(Wr.bad to Bhs.t("Tiada jawapan daripada modem")) }
    if (!k.has("skor")) return listOf(Wr.bad to Bhs.t("Tiada jawapan daripada modem"))
    val w = when (k.optString("tahap")) { "ok" -> Wr.ok; "mid" -> Wr.wn; else -> Wr.bad }
    val bd = when (k.optString("tahap")) { "ok" -> "Baik"; "mid" -> "Perhatian"; else -> "Masalah" }
    val h = ArrayList<Pair<Color, String>>()
    h += w to (Bhs.t("Skor kesihatan:") + " ${k.optInt("skor")} / 100 (" + Bhs.t(bd) + ")")
    val tips = k.optJSONArray("tips")
    if (tips != null) for (i in 0 until tips.length()) h += Wr.tx to Bhs.t(tips.optString(i))
    h += Wr.tx to (Bhs.t("RAM tersedia") + ": ${k.optInt("ram_sedia")} / ${k.optInt("ram_jum")} MB (${k.optInt("ram_pct")}%)")
    if (k.optInt("sampel") > 2) h += Wr.tx to (Bhs.t("RAM tersedia 24 jam") + ": ${k.optInt("min24")} - ${k.optInt("maks24")} MB")
    khCachePerlu = k.optBoolean("cache_perlu"); khOk = true
    khBaki = k.optInt("cache_baki"); khParas = k.optInt("cache_paras", 30); khPct = k.optInt("ram_pct")
    if (k.has("tmp_mb")) h += Wr.tx to (Bhs.t("Fail sementara (/tmp)") + ": ${k.optInt("tmp_mb")} MB" + if (k.optInt("tmp_had") > 0) " / ${k.optInt("tmp_had")} MB" else "")
    if (k.optInt("conn", -1) >= 0) h += Wr.tx to (Bhs.t("Sambungan aktif") + ": ${k.optInt("conn")} / ${k.optInt("conn_maks")}")
    if (k.optInt("cpu", -1) >= 0) h += Wr.tx to (Bhs.t("Penggunaan CPU") + ": ${k.optInt("cpu")}%")
    h += Wr.tx to (Bhs.t("Hidup modem") + ": " + khUp(k.optInt("hidup")))
    val p = k.optJSONArray("proses")
    if (p != null && p.length() > 0) {
        h += Wr.ac to Bhs.t("Proses paling banyak guna RAM")
        for (i in 0 until p.length()) h += Wr.tx to ("${p.getJSONObject(i).optString("nama")}: ${p.getJSONObject(i).optInt("mb")} MB")
    }
    return h
}

fun lepasCacheRam(): List<Pair<Color, String>> {
    val (_, s) = Modem.req("/api/kesihatan/cache", "", 20000)
    if (modemLama(s)) return listOf(Wr.wn to Bhs.t(LAMA))
    val r = try { JSONObject(s) } catch (_: Exception) { JSONObject() }
    if (r.optString("kod") == "rehat") khBaki = r.optInt("baki")
    if (r.optString("kod") == "cukup") khCachePerlu = false
    return if (r.optBoolean("ok")) listOf(Wr.ok to (Bhs.t("Cache dilepaskan. RAM tersedia") + " ${r.optInt("sebelum")} → ${r.optInt("selepas")} MB"))
    else listOf(Wr.bad to Bhs.t(r.optString("msg", "Tiada jawapan daripada modem")))
}

@Composable
fun KadKesihatan() {
    var jalan by remember { mutableStateOf(false) }
    var hasil by remember { mutableStateOf<List<Pair<Color, String>>>(emptyList()) }
    KadWr {
        Text("KESIHATAN MODEM", color = Wr.mu, fontSize = 11.sp, letterSpacing = 1.sp)
        Spacer(Modifier.height(8.dp))
        Btn(if (jalan) "Sedang menguji ..." else "Semak kesihatan", aktif = !jalan && St.status != null) {
            jalan = true
            Thread {
                try { hasil = kesihatanModem() } catch (e: Exception) { hasil = listOf(Wr.bad to (Bhs.t("Ralat") + ": ${e.message ?: e.javaClass.simpleName}")) }
                jalan = false
            }.start()
        }
        Spacer(Modifier.height(6.dp))
        LaunchedEffect(khBaki) { if (khBaki > 0) { delay(1000); khBaki-- } }
        Btn("Lepas cache RAM", utama = false, aktif = khOk && khCachePerlu && khBaki == 0 && !jalan && St.status != null) {
            jalan = true
            Thread {
                try {
                    val a = lepasCacheRam()
                    hasil = if (a.firstOrNull()?.first == Wr.ok) a + try { kesihatanModem() } catch (_: Exception) { emptyList() } else a
                } catch (e: Exception) { hasil = listOf(Wr.bad to (Bhs.t("Ralat") + ": ${e.message ?: e.javaClass.simpleName}")) }
                jalan = false
            }.start()
        }
        val nota = when {
            !khOk -> Bhs.t("Tekan Semak kesihatan dahulu.")
            khBaki > 0 -> Bhs.t("Boleh ditekan semula dalam") + " ${khBaki / 60}:" + (khBaki % 60).toString().padStart(2, '0')
            !khCachePerlu -> Bhs.t("Boleh ditekan bila RAM tersedia bawah") + " $khParas% (" + Bhs.t("sekarang") + " $khPct%)"
            else -> Bhs.t("RAM rendah. Tekan untuk melepaskan cache.")
        }
        Spacer(Modifier.height(4.dp))
        Text(nota, color = Wr.mu, fontSize = 12.sp, modifier = Modifier.fillMaxWidth(), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        hasil.forEach { (w, t) ->
            Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.Top) {
                Box(Modifier.padding(top = 5.dp).size(8.dp).clip(CircleShape).background(w))
                Spacer(Modifier.width(10.dp))
                Text(t, color = Wr.tx, fontSize = 13.sp)
            }
        }
    }
}
