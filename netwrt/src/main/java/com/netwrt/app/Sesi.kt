package com.netwrt.app

import android.content.Context
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.async
import android.net.ConnectivityManager
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.json.JSONArray
import org.json.JSONObject

/** Keadaan sesi: log masuk dan status lesen terkini (untuk mengunci ciri berlesen seperti panel web). */
object Sesi {
    var masuk by mutableStateOf(false)
    var lesen by mutableStateOf("")
    var versi by mutableStateOf("")
    /** true jika modem ialah AW1000 biasa (bukan Ultra). */
    var biasa by mutableStateOf(false)
    var vlessUrl by mutableStateOf("")
    fun buka() = lesen == "licensed" || lesen == "trial"
}

fun gatewayIp(c: Context): String? = try {
    val cm = c.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    val net = cm.activeNetwork
    val lp = if (net != null) cm.getLinkProperties(net) else null
    lp?.routes?.firstOrNull { it.isDefaultRoute && it.gateway != null }?.gateway?.hostAddress
} catch (_: Exception) { null }

fun JSONObject.ni(k: String): Int? = if (has(k) && !isNull(k)) optInt(k, Int.MIN_VALUE).let { if (it == Int.MIN_VALUE) null else it } else null
fun JSONObject.nd(k: String): Double? = if (has(k) && !isNull(k)) optDouble(k, Double.NaN).let { if (it.isNaN()) null else it } else null
fun JSONObject.o(k: String): JSONObject = optJSONObject(k) ?: JSONObject()
fun JSONObject.a(k: String): JSONArray = optJSONArray(k) ?: JSONArray()
fun JSONArray.objs(): List<JSONObject> = (0 until length()).mapNotNull { optJSONObject(it) }
fun JSONArray.nums(): List<Double> = (0 until length()).map { optDouble(it, 0.0) }

fun saizB(n: Double): String {
    var v = n; val u = arrayOf("B", "KB", "MB", "GB", "TB"); var i = 0
    while (v >= 1024 && i < 4) { v /= 1024; i++ }
    return (if (i == 0) "%.0f" else "%.2f").format(v) + " " + u[i]
}

fun masaHidup(s: Long): String {
    val d = s / 86400; val h = s % 86400 / 3600; val m = s % 3600 / 60
    return (if (d > 0) "$d ${t("hari")} " else "") + "$h ${t("jam")} $m ${t("min")}"
}

fun tarikh(epoch: Long): String {
    val c = java.util.Calendar.getInstance(); c.timeInMillis = epoch * 1000
    return "%02d/%02d %02d:%02d".format(c.get(java.util.Calendar.DAY_OF_MONTH), c.get(java.util.Calendar.MONTH) + 1, c.get(java.util.Calendar.HOUR_OF_DAY), c.get(java.util.Calendar.MINUTE))
}

/** Cari modem (port SSH terbuka): get laluan dan alamat lazim dahulu; jika tiada, imbas subnet /24 telefon. */
suspend fun cariModem(c: Context): List<String> = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
    fun buka(ip: String): Boolean = try { java.net.Socket().use { it.connect(java.net.InetSocketAddress(ip, 22), 700); true } } catch (_: Exception) { false }
    suspend fun semak(l: List<String>): List<String> = kotlinx.coroutines.coroutineScope { l.map { ip -> async { if (buka(ip)) ip else null } }.awaitAll().filterNotNull() }
    val gw = gatewayIp(c)
    val lazim = listOfNotNull(gw) + listOf("192.168.1.1", "192.168.0.1", "192.168.2.1", "192.168.8.1", "192.168.100.1", "10.0.0.1")
    val a = semak(lazim.distinct())
    if (a.isNotEmpty()) return@withContext a
    val sendiri = try {
        val cm = c.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        cm.getLinkProperties(cm.activeNetwork)?.linkAddresses?.map { it.address.hostAddress ?: "" }?.firstOrNull { Regex("\\d+\\.\\d+\\.\\d+\\.\\d+").matches(it) }
    } catch (_: Exception) { null }
    val pre = sendiri?.substringBeforeLast('.') ?: return@withContext emptyList()
    semak((1..254).map { "$pre.$it" }.filter { it != sendiri })
}

/** YYYYMMDD -> dd.MM.yyyy (tarikh tamat lesen). */
fun tarikhLesen(exp: String): String =
    if (exp.length == 8 && exp.all { it.isDigit() }) exp.substring(6, 8) + "." + exp.substring(4, 6) + "." + exp.substring(0, 4) else exp
