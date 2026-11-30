package com.netwrt.app

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import org.json.JSONObject
import kotlin.concurrent.thread

/** Widget skrin utama: isyarat, kelajuan trafik, peranti dan baki kuota modem pertama yang disimpan. Ketik untuk muat semula. */
class WidgetNetWrt : AppWidgetProvider() {
    override fun onUpdate(ctx: Context, mgr: AppWidgetManager, ids: IntArray) { segar(ctx, mgr, ids) }

    override fun onReceive(ctx: Context, intent: Intent) {
        super.onReceive(ctx, intent)
        if (intent.action == "com.netwrt.app.WIDGET_SEGAR") {
            val mgr = AppWidgetManager.getInstance(ctx)
            segar(ctx, mgr, mgr.getAppWidgetIds(ComponentName(ctx, WidgetNetWrt::class.java)))
        }
    }

    private fun segar(ctx: Context, mgr: AppWidgetManager, ids: IntArray) {
        val pr = goAsync()
        thread {
            val rv = RemoteViews(ctx.packageName, R.layout.widget)
            try {
                Store.init(ctx)
                val m = Modem.senarai().firstOrNull()
                if (m == null) { rv.setTextViewText(R.id.wg_isyarat, "—"); rv.setTextViewText(R.id.wg_butir, if (Bhs.kod == "ms") "Tambah modem dalam apl" else "Add a modem in the app") }
                else {
                    rv.setTextViewText(R.id.wg_tajuk, "NetWrt · " + m.nama.ifBlank { m.ip })
                    val st = jsonDari(Ssh.satu(m.ip, m.kata, Api.LX + "apl.sh status", 25))
                    if (st == null) { rv.setTextViewText(R.id.wg_isyarat, (if (Bhs.kod == "ms") "Tiada sambungan" else "No connection")); rv.setTextViewText(R.id.wg_butir, if (Bhs.kod == "ms") "Pastikan Wi-Fi modem" else "Connect to the modem Wi-Fi") }
                    else {
                        val cell = st.optJSONObject("cell") ?: JSONObject()
                        val r = cell.optJSONArray("sa_info")?.optJSONObject(0)?.optInt("rsrp", 0) ?: cell.optJSONArray("lte_info")?.optJSONObject(0)?.optInt("rsrp", 0) ?: 0
                        rv.setTextViewText(R.id.wg_isyarat, if (r < 0) "$r dBm" else "—")
                        val w = st.optJSONObject("wan"); val up = st.optJSONObject("sys")?.optLong("up") ?: 0
                        rv.setTextViewText(R.id.wg_butir, (if (w?.optBoolean("up") == true) "🟢 " else "🔴 ") + "ping " + (w?.optString("ping") ?: "-") + " ms · " + (st.optJSONArray("clients")?.length() ?: 0) + " peranti")
                        val d = jsonDari(Ssh.satu(m.ip, m.kata, Api.LX + "data.sh get", 25))
                        if (d != null) {
                            val had = d.optString("had_gb").toDoubleOrNull() ?: 0.0; val guna = d.optDouble("guna", 0.0)
                            rv.setTextViewText(R.id.wg_kuota, if (had > 0) "Baki " + saizB(had * 1073741824 - guna) else "Guna " + saizB(guna))
                        }
                    }
                }
            } catch (_: Exception) { rv.setTextViewText(R.id.wg_isyarat, (if (Bhs.kod == "ms") "Tiada sambungan" else "No connection")) }
            val pi = PendingIntent.getBroadcast(ctx, 0, Intent(ctx, WidgetNetWrt::class.java).setAction("com.netwrt.app.WIDGET_SEGAR"), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            rv.setOnClickPendingIntent(R.id.wg_akar, pi)
            for (id in ids) mgr.updateAppWidget(id, rv)
            pr.finish()
        }
    }
}
