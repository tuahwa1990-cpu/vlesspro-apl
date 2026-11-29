package com.netwrt.app

import android.content.Context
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
