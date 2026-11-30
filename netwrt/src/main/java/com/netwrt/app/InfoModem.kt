package com.netwrt.app

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject

/** Info Modem (AW1000 Ultra): sama seperti tab 3GInfo pada panel web. Semua dipanggil melalui SSH ke skrip firmware. */
private const val MS = "/bin/modem_status"
private const val G3 = "/usr/share/3ginfo-lite/"

private suspend fun jalan(cmd: String, saat: Int = 40): String = withContext(Dispatchers.IO) {
    try { Ssh.run(cmd, null, saat) } catch (e: SalahKata) { "ERR:" + t("kata_salah") } catch (e: Exception) { "ERR:" + (e.message ?: "") }
}
private suspend fun at(c: String, saat: Int = 30) = jalan("$MS --at_cmd " + Api.q(c), saat)
private fun atOk(s: String): Boolean { val x = s.replace("\r", "\n"); return Regex("(^|\\n)\\s*OK\\s*(\\n|$)").containsMatchIn(x) && !Regex("(^|\\n)\\s*(\\+CME ERROR|\\+CMS ERROR|ERROR)").containsMatchIn(x) }
private fun jsonDari(o: String): JSONObject? { val i = o.indexOf('{'); val k = o.lastIndexOf('}'); return if (i >= 0 && k > i) try { JSONObject(o.substring(i, k + 1)) } catch (_: Exception) { null } else null }

@Composable
fun InfoModem() {
    var tab by remember { mutableStateOf("butiran") }
    val tabs = listOf("butiran", "sel", "sim", "imei", "ttl", "apn", "sms", "at", "band")
    Kad {
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            tabs.forEach { Pilih(t("im_$it"), tab == it) { tab = it } }
        }
    }
    when (tab) {
        "butiran" -> TabButiran()
        "sel" -> TabSel()
        "sim" -> TabSim()
        "imei" -> TabImei()
        "ttl" -> TabTtl()
        "apn" -> TabApn()
        "sms" -> TabSms()
        "at" -> TabAt()
        "band" -> TabBand()
    }
}

// ---------- Butiran ----------
private fun saiz(b: String): String { val n = b.toDoubleOrNull() ?: return b; return when { n >= 1e9 -> "%.2f GB".format(n / 1e9); n >= 1e6 -> "%.1f MB".format(n / 1e6); else -> "%.0f KB".format(n / 1e3) } }

@Composable
private fun TabButiran() {
    var j by remember { mutableStateOf<JSONObject?>(null) }
    var err by remember { mutableStateOf("") }
    LaunchedEffect(Unit) {
        while (true) {
            val o = jalan(G3 + "3ginfo.sh json", 30)
            val x = jsonDari(o)
            if (x != null) { j = x; err = "" } else err = o.take(160).ifBlank { t("im_tiada") }
            delay(6000)
        }
    }
    val d = j
    if (d == null) { Kad(t("im_butiran"), ikon = "📶") { Mesej(if (err.isBlank()) t("memproses") else err, if (err.isBlank()) 3 else 2) }; return }
    fun v(k: String) = d.optString(k).ifBlank { "-" }
    Kad(t("im_butiran"), ikon = "📶") {
        Baris(t("im_operator"), v("operator_name"))
        Baris(t("im_mod"), v("mode"))
        Baris(t("im_daftar"), v("registration"))
        Baris(t("im_roaming"), v("roaming"))
        Baris(t("im_isyarat"), v("signal") + (if (v("signal") != "-") "%" else ""))
        Baris(t("im_lokasi"), v("location"))
    }
    Kad("RSRP / RSRQ / SINR", ikon = "📡") {
        Baris("RSRP", v("rsrp")); Baris("RSRQ", v("rsrq")); Baris("RSSI", v("rssi")); Baris("SINR", v("sinr"))
    }
    Kad(t("im_sel_kini"), ikon = "🗼") {
        Baris("Band", v("pband")); Baris("PCI", v("pci")); Baris("EARFCN", v("earfcn"))
        Baris("CID", v("cid_dec")); Baris("TAC", v("tac_dec")); Baris("LAC", v("lac_dec"))
        listOf("s1", "s2", "s3", "s4").forEach { s ->
            if (v(s + "band") != "-") Baris(s.uppercase(), v(s + "band") + " | PCI " + v(s + "pci") + " | RSRP " + v(s + "rsrp") + " | SINR " + v(s + "sinr"))
        }
    }
    Kad(t("im_modem"), ikon = "🧩") {
        Baris(t("im_model"), v("modem")); Baris(t("im_firmware"), v("firmware")); Baris(t("im_suhu"), v("mtemp"))
        Baris("IMEI", v("imei")); Baris("ICCID", v("iccid")); Baris("IMSI", v("imsi"))
        Baris(t("im_masa"), v("conn_time"))
        Baris(t("im_turun"), saiz(v("rx"))); Baris(t("im_naik"), saiz(v("tx")))
    }
}

// ---------- Sel jiran ----------
@Composable
private fun TabSel() {
    val scope = rememberCoroutineScope()
    var mm by remember { mutableStateOf("") }; var mj by remember { mutableStateOf(0) }
    var data by remember { mutableStateOf<JSONObject?>(null) }
    var sibuk by remember { mutableStateOf(false) }
    fun cells(d: JSONObject, vararg k: String): List<JSONObject> { for (x in k) { val a = d.optJSONArray(x); if (a != null && a.length() > 0) return (0 until a.length()).mapNotNull { a.optJSONObject(it) } }; return emptyList() }
    Kad(t("im_sel"), ikon = "🗼") {
        Btn(if (sibuk) t("memproses") else t("im_imbas"), aktif = !sibuk) {
            scope.launch {
                sibuk = true; mm = t("im_mengimbas"); mj = 3
                val o = jalan("$MS --cell_info >/dev/null 2>&1; cat /tmp/modem_cell_info.json 2>/dev/null || cat /tmp/cell_info 2>/dev/null", 90)
                val x = jsonDari(o); sibuk = false
                if (x == null) { mm = o.take(160).ifBlank { t("im_tiada") }; mj = 2 } else { data = x; mm = t("im_siap_imbas"); mj = 1 }
            }
        }
        Mesej(mm, mj)
    }
    val d = data ?: return
    val lte = cells(d, "nsa_lte_info", "lte_info"); val nr = cells(d, "nsa_nr_info", "sa_info", "nr_info")
    if (lte.isEmpty() && nr.isEmpty()) { Kad { Sub(t("im_tiada_sel")) }; return }
    fun f(c: JSONObject, k: String) = c.optString(k).ifBlank { "-" }
    if (lte.isNotEmpty()) Kad("LTE (" + lte.size + ")", ikon = "4️⃣") {
        lte.forEachIndexed { i, c ->
            Teks("#" + (i + 1) + "  PCI " + f(c, "pci") + "  EARFCN " + f(c, "earfcn"), 14, Tema.pal.teks, true)
            Sub("RSRP " + f(c, "rsrp") + " | RSRQ " + f(c, "rsrq") + " | SINR " + f(c, "sinr") + " | RSSI " + f(c, "rssi"))
            Sub("CID " + f(c, "cid") + " | eNodeB " + f(c, "eNodeB_id") + " | TAC " + f(c, "tac") + " | " + f(c, "plmn"))
        }
    }
    if (nr.isNotEmpty()) Kad("NR (" + nr.size + ")", ikon = "5️⃣") {
        nr.forEachIndexed { i, c ->
            Teks("#" + (i + 1) + "  PCI " + f(c, "pci") + "  NR-ARFCN " + f(c, "nr_arfcn"), 14, Tema.pal.teks, true)
            Sub("RSRP " + f(c, "rsrp") + " | RSRQ " + f(c, "rsrq") + " | SINR " + f(c, "sinr") + " | RSSI " + f(c, "rssi"))
            Sub("CID " + f(c, "cid") + " | TAC " + f(c, "tac") + " | TA " + f(c, "ta") + " | " + f(c, "plmn"))
        }
    }
}

// ---------- SIM ----------
@Composable
private fun TabSim() {
    val scope = rememberCoroutineScope()
    var keadaan by remember { mutableStateOf("-") }
    var cubaan by remember { mutableStateOf("-") }
    var pin by remember { mutableStateOf("") }
    var mm by remember { mutableStateOf("") }; var mj by remember { mutableStateOf(0) }
    suspend fun muat() {
        val a = at("AT+CPIN?"); val b = at("AT+CPINR?")
        val m = Regex("\\+CPIN:\\s*\"?([^\"\\r\\n]+)").find(a)
        keadaan = m?.groupValues?.get(1)?.trim()?.uppercase() ?: (if (a.startsWith("ERR:")) a.drop(4) else "UNKNOWN")
        val r = Regex("\\+CPINR:\\s*\"?(SIM PIN|SIM PUK)\"?\\s*,\\s*(\\d+)", RegexOption.IGNORE_CASE).findAll(b).map { it.groupValues[1].uppercase() + ": " + it.groupValues[2] }.toList()
        cubaan = if (r.isEmpty()) "-" else r.joinToString("  ")
    }
    LaunchedEffect(Unit) { muat() }
    Kad(t("im_sim"), ikon = "💳") {
        Baris(t("im_keadaan"), keadaan)
        Baris(t("im_baki"), cubaan)
        Btn(t("im_muat"), sekunder = true) { scope.launch { muat() } }
        if (keadaan == "SIM PIN") {
            Medan(pin, { pin = it.filter { c -> c.isDigit() }.take(8) }, t("im_pin"), kata = true, nombor = true)
            Btn(t("im_buka_kunci"), aktif = pin.length >= 4) {
                if (!Sesi.buka()) { mm = t("terkunci"); mj = 3 } else scope.launch {
                    val r = at("AT+CPIN=\"$pin\""); pin = ""
                    if (atOk(r)) { mm = t("im_pin_ok"); mj = 1 } else { mm = r.take(120); mj = 2 }
                    delay(1500); muat()
                }
            }
        }
        Mesej(mm, mj)
    }
}

// ---------- IMEI ----------
@Composable
private fun TabImei() {
    val scope = rememberCoroutineScope()
    var imei by remember { mutableStateOf("") }
    var mm by remember { mutableStateOf("") }; var mj by remember { mutableStateOf(0) }
    var tanya by remember { mutableStateOf(false) }
    suspend fun muat() { val o = at("AT+EGMR=0,7"); imei = Regex("\\b\\d{15}\\b").find(o)?.value ?: ""; if (imei.isEmpty()) { mm = t("im_imei_tiada"); mj = 2 } }
    LaunchedEffect(Unit) { muat() }
    Kad(t("im_imei"), ikon = "🔢") {
        Medan(imei, { imei = it.filter { c -> c.isDigit() }.take(15) }, "IMEI", nombor = true)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Btn(t("im_muat"), sekunder = true) { scope.launch { mm = ""; muat() } }
            Btn(t("simpan"), aktif = imei.length == 15) { if (!Sesi.buka()) { mm = t("terkunci"); mj = 3 } else tanya = true }
        }
        Mesej(mm, mj)
    }
    if (tanya) Sahkan(t("im_imei"), t("im_imei_tanya"), {
        tanya = false
        scope.launch { val r = at("AT+EGMR=1,7,\"$imei\""); if (atOk(r)) { mm = t("im_imei_ok"); mj = 1 } else { mm = r.take(120).ifBlank { t("im_gagal") }; mj = 2 } }
    }, { tanya = false })
}

// ---------- TTL ----------
@Composable
private fun TabTtl() {
    val scope = rememberCoroutineScope()
    var hidup by remember { mutableStateOf(false) }
    var ttl by remember { mutableStateOf("64") }
    var mm by remember { mutableStateOf("") }; var mj by remember { mutableStateOf(0) }
    LaunchedEffect(Unit) {
        val o = jalan("echo \"\$(uci -q get 3ginfo_ttl.main.enable)|\$(uci -q get 3ginfo_ttl.main.ttl)\"")
        val p = o.trim().split("|"); if (p.size == 2) { hidup = p[0] == "1"; ttl = p[1].ifBlank { "64" } }
    }
    Kad(t("im_ttl"), ikon = "⏱️") {
        Suis(t("im_ttl_hidup"), hidup) { hidup = it }
        Medan(ttl, { ttl = it.filter { c -> c.isDigit() }.take(3) }, t("im_ttl_nilai"), nombor = true)
        Sub(t("im_ttl_info"))
        Btn(t("simpan"), aktif = ttl.toIntOrNull() in 1..255) {
            if (!Sesi.buka()) { mm = t("terkunci"); mj = 3 } else scope.launch {
                val r = jalan("uci set 3ginfo_ttl.main.enable=${if (hidup) 1 else 0}; uci set 3ginfo_ttl.main.ttl=$ttl; uci commit 3ginfo_ttl; /etc/init.d/3ginfo_ttl restart >/dev/null 2>&1; echo OK", 60)
                if (r.trim().endsWith("OK")) { mm = t("disimpan"); mj = 1 } else { mm = r.take(120); mj = 2 }
            }
        }
        Mesej(mm, mj)
    }
}

// ---------- APN ----------
@Composable
private fun TabApn() {
    val scope = rememberCoroutineScope()
    var apn by remember { mutableStateOf("") }
    var auth by remember { mutableStateOf("none") }
    var user by remember { mutableStateOf("") }
    var pass by remember { mutableStateOf("") }
    var iptype by remember { mutableStateOf("3") }
    var iaapn by remember { mutableStateOf("") }
    var auto by remember { mutableStateOf(true) }
    var mm by remember { mutableStateOf("") }; var mj by remember { mutableStateOf(0) }
    var tanya by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        val o = jalan("for o in apn auth username password iptype iaapn auto_conf; do echo \"\$o=\$(uci -q get network.wan.\$o)\"; done")
        o.lines().forEach { l ->
            val i = l.indexOf('='); if (i > 0) { val k = l.substring(0, i); val x = l.substring(i + 1)
                when (k) { "apn" -> apn = x; "auth" -> auth = x.ifBlank { "none" }; "username" -> user = x; "password" -> pass = x; "iptype" -> iptype = x.ifBlank { "3" }; "iaapn" -> iaapn = x; "auto_conf" -> auto = x != "0" } }
        }
    }
    Kad(t("im_apn"), ikon = "🌐") {
        Medan(apn, { apn = it.trim() }, "APN")
        Sub(t("im_auth"))
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("none" to "NONE", "pap" to "PAP", "chap" to "CHAP", "both" to "PAP/CHAP").forEach { (k, n) -> Pilih(n, auth == k) { auth = k } }
        }
        if (auth != "none") { Medan(user, { user = it }, t("im_pengguna")); Medan(pass, { pass = it }, t("im_katalaluan"), kata = true) }
        Sub("IP")
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { listOf("1" to "IPv4", "2" to "IPv6", "3" to "IPv4/IPv6").forEach { (k, n) -> Pilih(n, iptype == k) { iptype = k } } }
        Medan(iaapn, { iaapn = it.trim() }, "IAAPN")
        Suis(t("im_auto_sim"), auto) { auto = it }
        Btn(t("simpan"), mod = Modifier.fillMaxWidth()) { if (!Sesi.buka()) { mm = t("terkunci"); mj = 3 } else tanya = true }
        Mesej(mm, mj)
    }
    if (tanya) Sahkan(t("im_apn"), t("im_apn_tanya"), {
        tanya = false
        scope.launch {
            fun set(k: String, x: String) = if (x.isBlank()) "uci -q delete network.wan.$k; uci -q delete 3ginfo.@3ginfo[0].apn_profile_$k; " else "uci set network.wan.$k=${Api.q(x)}; uci set 3ginfo.@3ginfo[0].apn_profile_$k=${Api.q(x)}; "
            val c = set("apn", apn) + set("auth", auth) + set("username", if (auth == "none") "" else user) + set("password", if (auth == "none") "" else pass) + set("iptype", iptype) + set("iaapn", iaapn) + set("auto_conf", if (auto) "1" else "0") +
                "uci commit network; uci commit 3ginfo; (ifup wan >/dev/null 2>&1 &); echo OK"
            val r = jalan(c, 60)
            if (r.trim().endsWith("OK")) { mm = t("im_apn_ok"); mj = 1 } else { mm = r.take(120); mj = 2 }
        }
    }, { tanya = false })
}

// ---------- SMS ----------
private const val GSM7 = "@\u00a3\$\u00a5\u00e8\u00e9\u00f9\u00ec\u00f2\u00c7\n\u00d8\u00f8\r\u00c5\u00e5\u0394_\u03a6\u0393\u039b\u03a9\u03a0\u03a8\u03a3\u0398\u039e\u001b\u00c6\u00e6\u00df\u00c9 !\"#\u00a4%&'()*+,-./0123456789:;<=>?\u00a1ABCDEFGHIJKLMNOPQRSTUVWXYZ\u00c4\u00d6\u00d1\u00dc\u00a7\u00bfabcdefghijklmnopqrstuvwxyz\u00e4\u00f6\u00f1\u00fc\u00e0"
private class Sms(val indexes: List<Int>, val dari: String, val masa: String, val isi: String, val ref: Int?, val jumlah: Int?, val bahagian: Int?)

private fun hexBytes(h: String): List<Int> { val s = h.trim(); return (0 until s.length / 2).map { s.substring(it * 2, it * 2 + 2).toInt(16) } }
private fun semi(b: List<Int>, digits: Int): String { val o = StringBuilder(); for (x in b) { if (o.length >= digits) break; val lo = x and 15; val hi = (x shr 4) and 15; if (lo <= 9) o.append(lo); if (o.length < digits && hi <= 9) o.append(hi) }; return o.toString() }
private fun gsm7(b: List<Int>, n: Int): String {
    val v = ArrayList<Int>(); var buf = 0; var bits = 0
    for (x in b) { if (v.size >= n) break; buf = buf or (x shl bits); bits += 8; while (bits >= 7 && v.size < n) { v.add(buf and 0x7f); buf = buf shr 7; bits -= 7 } }
    return v.joinToString("") { (GSM7.getOrNull(it) ?: '?').toString() }
}
private fun ucs2(b: List<Int>): String { val o = StringBuilder(); var i = 0; while (i + 1 < b.size) { o.append(((b[i] shl 8) or b[i + 1]).toChar()); i += 2 }; return o.toString() }

private fun parsePdu(pdu: String, index: Int): Sms? {
    val b = try { hexBytes(pdu) } catch (_: Exception) { return null }
    if (b.isEmpty()) return null
    var p = 0
    p += 1 + b[0]; if (p >= b.size) return null
    val first = b[p++]; val udhi = (first and 0x40) != 0
    if ((first and 3) != 0) return null
    val al = b[p++]; val at = b[p++]; val abl = (al + 1) / 2
    val dari = if (at == 0xd0) gsm7(b.subList(p, p + abl), al * 4 / 7) else (if (at == 0x91) "+" else "") + semi(b.subList(p, p + abl), al)
    p += abl; p++
    val dcs = b[p++]
    val ts = b.subList(p, p + 7); p += 7
    fun d2(i: Int) = semi(listOf(ts[i]), 2)
    val masa = "20" + d2(0) + "-" + d2(1) + "-" + d2(2) + " " + d2(3) + ":" + d2(4) + ":" + d2(5)
    val udl = b[p++]; val ud = b.subList(p, b.size)
    var ref: Int? = null; var tot: Int? = null; var part: Int? = null
    val text: String
    if (udhi && ud.isNotEmpty()) {
        val ul = ud[0]
        if (ud.size > 5 && ud[1] == 0 && ud[2] == 3) { ref = ud[3]; tot = ud[4]; part = ud[5] }
        else if (ud.size > 6 && ud[1] == 8 && ud[2] == 4) { ref = (ud[3] shl 8) or ud[4]; tot = ud[5]; part = ud[6] }
        text = if (dcs == 8) ucs2(ud.subList(minOf(ul + 1, ud.size), minOf(udl, ud.size))) else gsm7(ud, udl).drop(((ul + 1) * 8 + 6) / 7)
    } else text = if (dcs == 8) ucs2(ud.take(udl)) else gsm7(ud, udl)
    return Sms(listOf(index), dari.ifBlank { "-" }, masa, text, ref, tot, part)
}

private fun parseInbox(out: String): List<Sms> {
    val lines = out.replace("\r", "\n").split("\n").map { it.trim() }
    val m = ArrayList<Sms>(); var idx = -1
    for (l in lines) {
        if (l.isEmpty() || l == "OK") continue
        if (l.startsWith("+CMGL:")) idx = Regex("\\+CMGL:\\s*(\\d+)").find(l)?.groupValues?.get(1)?.toInt() ?: -1
        else if (idx >= 0 && Regex("^[0-9A-Fa-f]+$").matches(l)) { try { parsePdu(l, idx)?.let { m.add(it) } } catch (_: Exception) { }; idx = -1 }
    }
    val sendiri = ArrayList<Sms>(); val kump = LinkedHashMap<String, MutableList<Sms>>()
    for (s in m) { if (s.ref != null && (s.jumlah ?: 0) > 1 && (s.bahagian ?: 0) > 0) kump.getOrPut(s.dari + ":" + s.ref + ":" + s.jumlah) { ArrayList() }.add(s) else sendiri.add(s) }
    kump.values.forEach { ps -> val x = ps.sortedBy { it.bahagian }; sendiri.add(Sms(x.flatMap { it.indexes }, x[0].dari, x[0].masa, x.joinToString("") { it.isi }, x[0].ref, x[0].jumlah, 1)) }
    return sendiri.sortedWith(compareByDescending<Sms> { it.masa }.thenByDescending { it.indexes.firstOrNull() ?: 0 })
}

private fun hex2(v: Int) = "%02X".format(v and 255)
private fun buatPdu(nombor: String, teks: String): List<String> {
    val n = nombor.trim(); val intl = n.startsWith("+"); val dg = n.filter { it.isDigit() }
    require(dg.isNotEmpty())
    val pad = if (dg.length % 2 == 1) dg + "F" else dg
    val addr = pad.chunked(2).joinToString("") { "" + it[1] + it[0] }
    val atype = if (intl) "91" else "81"
    val tot = if (teks.length > 70) (teks.length + 66) / 67 else 1
    val ref = (Math.random() * 255).toInt()
    return (0 until tot).map { i ->
        val c = if (tot == 1) teks else teks.substring(i * 67, minOf(teks.length, (i + 1) * 67))
        val udh = if (tot == 1) "" else "050003" + hex2(ref) + hex2(tot) + hex2(i + 1)
        val ud = udh + c.map { "%04X".format(it.code) }.joinToString("")
        "00" + (if (tot == 1) "01" else "41") + "00" + hex2(dg.length) + atype + addr + "00" + "08" + hex2(ud.length / 2) + ud
    }
}

@Composable
private fun TabSms() {
    val scope = rememberCoroutineScope()
    var peti by remember { mutableStateOf<List<Sms>?>(null) }
    var simpanan by remember { mutableStateOf("SM") }
    var no by remember { mutableStateOf("") }
    var isi by remember { mutableStateOf("") }
    var mm by remember { mutableStateOf("") }; var mj by remember { mutableStateOf(0) }
    var sibuk by remember { mutableStateOf(false) }
    var padam by remember { mutableStateOf<Sms?>(null) }
    suspend fun muat() {
        val o = jalan(G3 + "sms-mtk-at.sh " + simpanan + " 'AT+CMGL=4'", 90)
        if (!atOk(o)) { mm = o.take(160).ifBlank { t("im_gagal") }; mj = 2; if (peti == null) peti = emptyList() } else { peti = parseInbox(o); mm = "" }
    }
    LaunchedEffect(Unit) {
        val s = jalan("uci -q get 3ginfo.@3ginfo[0].sms_storage").trim().uppercase()
        if (Regex("^(SM|ME|MT|SR)$").matches(s)) simpanan = s
        muat()
    }
    Kad(t("im_hantar_sms"), ikon = "✉️") {
        Medan(no, { no = it.filter { c -> c.isDigit() || c == '+' }.take(20) }, t("im_nombor"), nombor = true)
        Medan(isi, { isi = it.take(6700) }, t("im_mesej"), satu = false)
        Sub(isi.length.toString() + " " + t("im_aksara"))
        Btn(if (sibuk) t("memproses") else t("im_hantar"), aktif = !sibuk && no.filter { it.isDigit() }.length >= 3 && isi.isNotBlank(), mod = Modifier.fillMaxWidth()) {
            if (!Sesi.buka()) { mm = t("terkunci"); mj = 3 } else scope.launch {
                sibuk = true; mm = t("im_menghantar"); mj = 3
                try {
                    val pdus = buatPdu(no, isi)
                    for (p in pdus) {
                        val a = jalan(G3 + "sms-mtk-send.sh --async " + p + " " + simpanan, 60)
                        val job = Regex("SMS_SEND_JOB=(\\S+)").find(a)?.groupValues?.get(1) ?: throw Exception(a.take(160).ifBlank { t("im_gagal") })
                        val mula = System.currentTimeMillis(); var siap = false
                        while (!siap) {
                            if (System.currentTimeMillis() - mula > 90000) throw Exception(t("im_tamat"))
                            delay(1200)
                            val s = jalan(G3 + "sms-mtk-send.sh --status " + job, 30)
                            if (s.contains("SMS_SEND_STATUS=done")) {
                                val rc = Regex("SMS_SEND_RC=(\\d+)").find(s)?.groupValues?.get(1)?.toInt() ?: 1
                                if (rc != 0 || Regex("(^|\\n)\\s*(ERROR|\\+CME ERROR|\\+CMS ERROR)", RegexOption.IGNORE_CASE).containsMatchIn(s)) throw Exception(t("im_gagal_hantar"))
                                siap = true
                            }
                        }
                    }
                    mm = t("im_dihantar"); mj = 1; isi = ""
                } catch (e: Exception) { mm = e.message ?: t("im_gagal"); mj = 2 }
                sibuk = false
            }
        }
        Mesej(mm, mj)
    }
    Kad(t("im_peti"), ikon = "📥") {
        Btn(t("im_muat"), sekunder = true) { scope.launch { mm = ""; peti = null; muat() } }
        val p = peti
        if (p == null) Sub(t("memproses")) else if (p.isEmpty()) Sub(t("im_tiada_sms")) else p.forEach { s ->
            Teks(s.dari, 15, Tema.pal.teks, true)
            Sub(s.masa)
            Teks(s.isi, 14)
            Btn(t("padam"), sekunder = true) { padam = s }
        }
    }
    padam?.let { s ->
        Sahkan(t("padam"), t("im_padam_tanya"), {
            padam = null
            scope.launch {
                for (i in s.indexes) { val r = jalan(G3 + "sms-mtk-at.sh " + simpanan + " 'AT+CMGD=$i'", 40); if (!atOk(r)) { mm = r.take(120); mj = 2; return@launch } }
                muat()
            }
        }, { padam = null })
    }
}

// ---------- AT Debug ----------
@Composable
private fun TabAt() {
    val scope = rememberCoroutineScope()
    var cmd by remember { mutableStateOf("") }
    var log by remember { mutableStateOf("") }
    var sibuk by remember { mutableStateOf(false) }
    val pra = listOf("ATI", "AT+CPIN?", "AT+CSQ", "AT+CESQ", "AT+COPS?", "AT+CGDCONT?", "AT+CGPADDR", "AT+CGSN", "AT+CBC", "AT+GTACT?", "AT+GTCELLLOCK?", "AT+GTCCINFO?", "AT+GTCAINFO?")
    Kad(t("im_at"), ikon = "🖥️") {
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) { pra.forEach { Pilih(it, cmd == it) { cmd = it } } }
        Medan(cmd, { cmd = it }, t("im_arahan_at"))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Btn(if (sibuk) t("memproses") else t("im_hantar"), aktif = !sibuk && cmd.isNotBlank()) {
                if (!Sesi.buka()) { log = t("terkunci") + "\n" + log } else scope.launch {
                    sibuk = true
                    val c = cmd.trim(); val r = at(c, 60).replace("\r", "")
                    log = (c + "\n" + r.trim() + "\n\n" + log).take(6000); sibuk = false
                }
            }
            Btn(t("im_kosongkan"), sekunder = true) { log = "" }
        }
        if (log.isNotEmpty()) Teks(log, 12, Tema.pal.teks)
    }
}

// ---------- Lock band ----------
@Composable
private fun TabBand() {
    val scope = rememberCoroutineScope()
    val kump = listOf("3" to "WCDMA", "4" to "LTE", "5" to "NR")
    val sokong = remember { mutableStateMapOf<String, List<String>>() }
    val pilih = remember { mutableStateMapOf<String, List<String>>() }
    var mm by remember { mutableStateOf("") }; var mj by remember { mutableStateOf(0) }
    var mod5 by remember { mutableStateOf("") }
    var sibuk by remember { mutableStateOf(false) }
    fun senarai(s: String) = s.split("/").map { it.filter { c -> c.isDigit() } }.filter { it.isNotBlank() && it != "0" }
    suspend fun muat() {
        val o = jalan("$MS --get_bandlock", 40); val j = jsonDari(o)
        if (j == null) { mm = o.take(160).ifBlank { t("im_tiada") }; mj = 2 } else {
            val k = mapOf("3" to "umts", "4" to "lte", "5" to "nr")
            kump.forEach { (r, _) -> val s = senarai(j.optString("support_" + k[r] + "_band")); sokong[r] = s; val c = senarai(j.optString("current_" + k[r] + "_band")); pilih[r] = if (c.isEmpty()) s else c }
        }
        val e = at("AT+E5GOPT?"); mod5 = Regex("\\+E5GOPT\\s*:\\s*([1357])").find(e)?.groupValues?.get(1) ?: ""
    }
    LaunchedEffect(Unit) { muat() }
    kump.forEach { (r, nama) ->
        val s = sokong[r] ?: emptyList()
        if (s.isNotEmpty()) Kad(nama, ikon = "📶") {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Btn(t("im_semua"), sekunder = true) { pilih[r] = s }
                Btn(t("im_kosong"), sekunder = true) { pilih[r] = emptyList() }
            }
            val sel = pilih[r] ?: emptyList()
            s.chunked(4).forEach { b ->
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    b.forEach { x -> Pilih((if (r == "5") "n" else "B") + x, x in sel) { pilih[r] = if (x in sel) sel - x else sel + x } }
                }
            }
        }
    }
    Kad(t("im_band"), ikon = "🔒") {
        Btn(if (sibuk) t("memproses") else t("im_guna"), aktif = !sibuk, mod = Modifier.fillMaxWidth()) {
            val arg = kump.mapNotNull { (r, _) -> val b = pilih[r] ?: emptyList(); if (b.isEmpty()) null else r + "," + b.joinToString("/") }.joinToString(";")
            if (arg.isEmpty()) { mm = t("im_tiada_band"); mj = 2 } else if (!Sesi.buka()) { mm = t("terkunci"); mj = 3 } else scope.launch {
                sibuk = true; mm = t("memproses"); mj = 3
                val r = jalan("$MS --set_bandlock " + Api.q(arg) + "; uci -q set 3ginfo.@3ginfo[0].bandlock=" + Api.q(arg) + "; uci -q commit 3ginfo; echo DONE", 90)
                sibuk = false
                if (r.contains("DONE") && !r.startsWith("ERR:")) { mm = t("im_band_ok"); mj = 1 } else { mm = r.take(160); mj = 2 }
            }
        }
        Mesej(mm, mj)
    }
    Kad(t("im_mod5g"), ikon = "5️⃣") {
        listOf("1" to "NSA + SA off", "3" to "SA", "5" to "NSA", "7" to "NSA + SA").let { l ->
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) { l.forEach { (k, n) -> Pilih(n, mod5 == k) { mod5 = k } } }
        }
        var m5 by remember { mutableStateOf("") }; var m5j by remember { mutableStateOf(0) }
        Btn(t("simpan"), aktif = mod5.isNotEmpty() && !sibuk) {
            if (!Sesi.buka()) { m5 = t("terkunci"); m5j = 3 } else scope.launch {
                sibuk = true; m5 = t("memproses"); m5j = 3
                val r = at("AT+E5GOPT=$mod5")
                if (!atOk(r)) { m5 = r.take(120); m5j = 2 } else { at("AT+CFUN=4"); delay(2000); at("AT+CFUN=1"); m5 = t("disimpan"); m5j = 1 }
                sibuk = false
            }
        }
        Mesej(m5, m5j)
    }
}
