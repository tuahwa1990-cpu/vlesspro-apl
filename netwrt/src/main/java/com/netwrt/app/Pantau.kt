package com.netwrt.app

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

private const val SALURAN = "netwrt_amaran"

fun jsonDari(o: String): JSONObject? {
    val i = o.indexOf('{'); val j = o.lastIndexOf('}')
    return if (i < 0 || j < i) null else try { JSONObject(o.substring(i, j + 1)) } catch (_: Exception) { null }
}

object Pantau {
    fun boleh(ctx: Context): Boolean = Build.VERSION.SDK_INT < 33 || ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    fun hantar(ctx: Context, id: Int, tajuk: String, isi: String) {
        if (!boleh(ctx)) return
        val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.createNotificationChannel(NotificationChannel(SALURAN, "NetWrt", NotificationManager.IMPORTANCE_HIGH))
        val pi = PendingIntent.getActivity(ctx, 0, Intent(ctx, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val n = NotificationCompat.Builder(ctx, SALURAN).setSmallIcon(R.drawable.ic_launcher_mono).setContentTitle(tajuk).setContentText(isi)
            .setStyle(NotificationCompat.BigTextStyle().bigText(isi)).setContentIntent(pi).setAutoCancel(true).setPriority(NotificationCompat.PRIORITY_HIGH).build()
        nm.notify(id, n)
    }

    fun jadual(ctx: Context) {
        val wm = WorkManager.getInstance(ctx)
        if (!Store.bool("pn_on")) { wm.cancelUniqueWork("netwrt-pantau"); return }
        val minit = (Store.str("pn_minit", "30").toLongOrNull() ?: 30L).coerceAtLeast(15L)
        val req = PeriodicWorkRequestBuilder<PantauWorker>(minit, TimeUnit.MINUTES)
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()).build()
        wm.enqueueUniquePeriodicWork("netwrt-pantau", ExistingPeriodicWorkPolicy.UPDATE, req)
    }
}

class PantauWorker(private val ctx: Context, p: WorkerParameters) : CoroutineWorker(ctx, p) {
    override suspend fun doWork(): Result {
        Store.init(ctx); Bhs.muat()
        val ev = Store.str("pn_ev", "wan kuota peranti isyarat").split(' ').filter { it.isNotBlank() }.toSet()
        for (m in Modem.senarai()) { try { semak(m, ev) } catch (_: Exception) {} }
        return Result.success()
    }

    private fun semak(m: MdmInfo, ev: Set<String>) {
        val LX = "/usr/libexec/netwrt/"
        val st = jsonDari(Ssh.satu(m.ip, m.kata, LX + "apl.sh status", 30)) ?: return
        val kunci = "ps_" + m.ip
        val prev = jsonDari(Store.str(kunci, "{}")) ?: JSONObject()
        val now = JSONObject()
        val id = Math.abs(m.ip.hashCode() % 1000) * 10
        val nama = m.nama.ifBlank { m.ip }

        val wanUp = st.optJSONObject("wan")?.optBoolean("up", true) ?: true
        now.put("wd", !wanUp)
        if ("wan" in ev && !wanUp && !prev.optBoolean("wd")) Pantau.hantar(ctx, id + 1, t("n_wan") + " · " + nama, t("n_wan_b"))

        val cl = st.optJSONArray("clients") ?: JSONArray()
        val macs = JSONArray(); val baru = mutableListOf<String>()
        val lama = prev.optJSONArray("macs")
        for (i in 0 until cl.length()) {
            val c = cl.optJSONObject(i) ?: continue
            val mac = c.optString("mac"); macs.put(mac)
            if (lama != null) { var ada = false; for (j in 0 until lama.length()) if (lama.optString(j) == mac) { ada = true; break }; if (!ada) baru.add(c.optString("name").let { if (it == "*" || it.isBlank()) c.optString("ip") else it } + " (" + mac + ")") }
        }
        now.put("macs", macs)
        if ("peranti" in ev && baru.isNotEmpty()) Pantau.hantar(ctx, id + 2, t("n_peranti") + " · " + nama, baru.joinToString("\n"))

        val cell = st.optJSONObject("cell")
        val rsrp = cell?.optJSONArray("sa_info")?.optJSONObject(0)?.optInt("rsrp", 0) ?: cell?.optJSONArray("lte_info")?.optJSONObject(0)?.optInt("rsrp", 0) ?: 0
        var rendah = prev.optBoolean("sg")
        if (rsrp < 0 && rsrp > -200) { if (rsrp < -110 && !rendah) { rendah = true; if ("isyarat" in ev) Pantau.hantar(ctx, id + 3, t("n_isyarat") + " · " + nama, t("n_isyarat_b").replace("{d}", rsrp.toString())) } else if (rsrp > -105) rendah = false }
        now.put("sg", rendah)

        var lvl = 0
        if ("kuota" in ev) {
            val d = jsonDari(Ssh.satu(m.ip, m.kata, LX + "data.sh get", 30))
            if (d != null && d.optBoolean("ok")) {
                val had = d.optDouble("had_gb", 0.0) * 1073741824.0
                if (had > 0) {
                    val pct = d.optDouble("guna", 0.0) * 100 / had; val amaran = d.optDouble("amaran", 80.0)
                    lvl = if (pct >= 100) 2 else if (pct >= amaran) 1 else 0
                    if (lvl > prev.optInt("kv", 0)) Pantau.hantar(ctx, id + 4, t("n_kuota") + " · " + nama, t("n_kuota_b").replace("{p}", Math.round(pct).toString()))
                }
            }
        }
        now.put("kv", lvl)
        Store.put(kunci, now.toString())
    }
}

@Composable
fun NotifTelefon() {
    val ctx = LocalContext.current
    var on by remember { mutableStateOf(Store.bool("pn_on")) }
    var ev by remember { mutableStateOf(Store.str("pn_ev", "wan kuota peranti isyarat").split(' ').filter { it.isNotBlank() }.toSet()) }
    var minit by remember { mutableStateOf(Store.str("pn_minit", "30")) }
    var msg by remember { mutableStateOf("") }; var mj by remember { mutableStateOf(0) }
    val minta = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (ok) { on = true; Store.putB("pn_on", true); Pantau.jadual(ctx); msg = t("notif_aktif"); mj = 1 } else { msg = t("benarkan_notif"); mj = 3 }
    }
    Kad(t("notif_telefon"), ikon = "📲") {
        Sub(t("notif_telefon_info"))
        Suis(t("aktifkan"), on) { v ->
            if (v && Modem.senarai().isEmpty()) { msg = t("simpan_modem_dulu"); mj = 3 }
            else if (v && !Pantau.boleh(ctx)) { if (Build.VERSION.SDK_INT >= 33) minta.launch(Manifest.permission.POST_NOTIFICATIONS) }
            else { on = v; Store.putB("pn_on", v); Pantau.jadual(ctx); msg = if (v) t("notif_aktif") else ""; mj = 1 }
        }
        Teks(t("peristiwa"), 14, Tema.pal.teks, true)
        listOf("wan", "kuota", "peranti", "isyarat").chunked(2).forEach { r ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                r.forEach { e -> Pilih(t("ev_$e"), e in ev) { ev = if (e in ev) ev - e else ev + e; Store.put("pn_ev", ev.joinToString(" ")) } }
            }
        }
        Sub(t("sela_semak"))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("15", "30", "60", "180").forEach { v -> Pilih(v + " " + t("min"), minit == v) { minit = v; Store.put("pn_minit", v); if (on) Pantau.jadual(ctx) } }
        }
        Btn(t("uji_notif"), sekunder = true) {
            if (!Pantau.boleh(ctx)) { if (Build.VERSION.SDK_INT >= 33) minta.launch(Manifest.permission.POST_NOTIFICATIONS) }
            else { Pantau.hantar(ctx, 9999, t("n_uji"), t("n_uji_b")); msg = t("notif_diuji"); mj = 1 }
        }
        Sub(t("notif_nota"))
        Mesej(msg, mj)
    }
}

@Composable
fun Keselamatan() {
    val ctx = LocalContext.current
    if (!Bio.ada(ctx)) return
    var on by remember { mutableStateOf(Store.bool("bio")) }
    var msg by remember { mutableStateOf("") }; var mj by remember { mutableStateOf(0) }
    Kad(t("keselamatan"), ikon = "🔐") {
        Sub(t("bio_info"))
        Suis(t("kunci_bio"), on) { v ->
            Bio.sahkan(ctx, t("bio_tajuk"), t("batal"), { on = v; Store.putB("bio", v); msg = t("disimpan"); mj = 1 }, { s -> if (s.isNotBlank()) { msg = s; mj = 2 } })
        }
        Mesej(msg, mj)
    }
}
