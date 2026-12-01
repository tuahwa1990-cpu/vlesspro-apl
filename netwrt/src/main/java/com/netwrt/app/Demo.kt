package com.netwrt.app

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.json.JSONArray
import org.json.JSONObject
import kotlin.random.Random

/** Mod demo: semua jawapan modem dipalsukan dengan data contoh supaya apl boleh ditunjuk tanpa modem. */
object Demo {
    var on by mutableStateOf(false)
    private val mula = System.currentTimeMillis()
    private var speedMula = 0L
    private val hist = mutableListOf<DoubleArray>()
    private val wifi = mutableMapOf("0" to arrayOf("NetWrt-2.4G", "demo12345"), "1" to arrayOf("NetWrt-5G", "demo12345"))
    private var apn = "internet"
    private var gOn = false; private var gSsid = "NetWrt-Tetamu"; private var gKey = "tetamu1234"; private var gTamat = 0L
    private var dnsAuto = true; private var dns = ""
    private val pf = mutableListOf(arrayOf("cfg_demo1", "CCTV", "tcp", "8080", "192.168.1.50", "80"))
    private val sekat = mutableMapOf<String, Int>()

    fun mulaDemo() {
        hist.clear()
        val t0 = System.currentTimeMillis() / 1000
        for (i in 9 downTo 1) hist.add(doubleArrayOf((t0 - i * 86400 + 3600).toDouble(), 180.0 + Random.nextInt(-40, 70), 38.0 + Random.nextInt(-8, 14), 22.0 + Random.nextInt(-3, 8)))
        Ssh.tutup(); Ssh.host = "demo"; Ssh.pass = "demo"
        on = true; Sesi.masuk = true
    }
    fun keluar() { on = false }

    private fun ok() = "{\"ok\":true}"
    private fun j(s: String) = s

    private fun status(): String {
        val s = (System.currentTimeMillis() - mula) / 1000
        val now = System.currentTimeMillis() / 1000
        val rx = 48_000_000_000L + s * (1_500_000 + Random.nextLong(0, 900_000))
        val tx = 6_000_000_000L + s * (180_000 + Random.nextLong(0, 90_000))
        val cpuT = 5_000_000L + s * 400; val cpuI = cpuT - (s * 400 * (10 + Random.nextInt(0, 20)) / 100)
        val rsrp = -92 + Random.nextInt(-3, 4)
        val cl = JSONArray().apply {
            listOf("Samsung-S24" to "192.168.1.101", "iPhone-Ali" to "192.168.1.102", "Smart-TV" to "192.168.1.103", "Laptop-Pejabat" to "192.168.1.104", "CCTV" to "192.168.1.50").forEachIndexed { i, p ->
                put(JSONObject().put("mac", "AA:BB:CC:00:00:0${i + 1}").put("ip", p.second).put("name", p.first))
            }
        }
        val nb = JSONArray().put(JSONObject().put("rsrp", rsrp).put("sinr", 18).put("rsrq", -10).put("rssi", -68).put("pci", 214).put("nr_arfcn", 633984).put("tac", 12345).put("plmn", "50212"))
            .put(JSONObject().put("rsrp", -101).put("sinr", 9).put("rsrq", -13).put("rssi", -74).put("pci", 87).put("nr_arfcn", 633984).put("tac", 12345).put("plmn", "50212"))
        val cc = JSONObject().put("ssb_rsrp_rx0", rsrp).put("ssb_rsrp_rx1", rsrp - 4).put("ssb_rsrp_rx2", rsrp + 2).put("ssb_rsrp_rx3", rsrp - 7)
        val o = JSONObject()
            .put("t", now).put("ver", "1.6.7")
            .put("lic", JSONObject().put("id", "1A2B-3C4D-5E6F/DEMO-0000-0000").put("state", "licensed").put("exp", "0").put("left", 0))
            .put("sys", JSONObject().put("model", "Arcadyan AW1000 Ultra (Demo)").put("host", "NetWrt").put("up", 345600 + s).put("load", "0.42").put("mem_total", 1000000).put("mem_avail", 610000 + Random.nextInt(0, 20000)).put("cpu_tot", cpuT).put("cpu_idle", cpuI).put("temp", 52.0 + Random.nextInt(0, 4)).put("conn", 318 + Random.nextInt(0, 30)))
            .put("wan", JSONObject().put("up", true).put("dev", "wwan0").put("ip", "10.64.12.34").put("rx", rx).put("tx", tx).put("ping", "${24 + Random.nextInt(0, 8)}"))
            .put("clients", cl)
            .put("cell", JSONObject().put("serving_rat", "NR5G-SA").put("sa_info", nb))
            .put("ca", JSONObject().put("nr_pcc_info", JSONArray().put(JSONObject().put("nr_pcc_band", 78))).put("nr_scc_info", JSONArray().put(JSONObject().put("nr_scc_band", 41))))
            .put("band", JSONObject().put("nr_cqi", 13))
            .put("sig", JSONObject().put("nr_info", JSONArray().put(JSONObject().put("rsrp", rsrp).put("snr", 18).put("rsrq", -10).put("rssi", -68).put("nr_cc_info", JSONArray().put(cc)))))
        return o.toString()
    }

    private fun devList(): String {
        val a = JSONArray()
        listOf(Triple("Samsung-S24", "192.168.1.101", true), Triple("iPhone-Ali", "192.168.1.102", true), Triple("Smart-TV", "192.168.1.103", true), Triple("Laptop-Pejabat", "192.168.1.104", true), Triple("CCTV", "192.168.1.50", true), Triple("Tablet-Anak", "192.168.1.105", false)).forEachIndexed { i, d ->
            val mac = "AA:BB:CC:00:00:0${i + 1}"
            a.put(JSONObject().put("mac", mac).put("ip", d.second).put("host", d.first).put("nama", "").put("online", d.third).put("mod", sekat[mac] ?: 0).put("mula", "22:00").put("tamat", "06:00").put("hari", ""))
        }
        return JSONObject().put("ok", true).put("peranti", a).toString()
    }

    private fun speedGet(): String {
        var jalan = false; var tahap = ""; var live = 0.0
        if (speedMula > 0) {
            val e = (System.currentTimeMillis() - speedMula) / 1000.0
            if (e < 6) { jalan = true; tahap = if (e < 1.5) "ping" else if (e < 3.8) "turun" else "naik"; live = if (tahap == "turun") 120 + Random.nextDouble() * 80 else if (tahap == "naik") 30 + Random.nextDouble() * 15 else 0.0 }
            else { speedMula = 0; hist.add(doubleArrayOf((System.currentTimeMillis() / 1000).toDouble(), 196.4 + Random.nextInt(-20, 20), 41.7 + Random.nextInt(-4, 5), 24.0 + Random.nextInt(0, 6))) }
        }
        val h = JSONArray(); hist.takeLast(30).forEach { r -> h.put(JSONArray().put(r[0].toLong()).put(Math.round(r[1] * 10) / 10.0).put(Math.round(r[2] * 10) / 10.0).put(r[3].toLong())) }
        return JSONObject().put("ok", true).put("jalan", jalan).put("tahap", tahap).put("live", "%.1f".format(live)).put("hist", h).toString()
    }

    private fun dataGet(): String {
        val days = JSONArray(); val g = 1073741824L
        for (i in 0 until 31) days.put(JSONObject().put("rx", (g * (1.2 + (i * 7 % 11) * 0.35)).toLong()).put("tx", (g * (0.15 + (i * 5 % 7) * 0.05)).toLong()))
        val mon = JSONArray()
        listOf(Triple(2026, 9, 188), Triple(2026, 10, 214), Triple(2026, 11, 171)).forEach { m -> mon.put(JSONObject().put("date", JSONObject().put("year", m.first).put("month", m.second)).put("rx", (g * m.third).toLong()).put("tx", (g * m.third / 8).toLong())) }
        fun wrap(k: String, v: JSONArray) = JSONObject().put("interfaces", JSONArray().put(JSONObject().put("traffic", JSONObject().put(k, v))))
        return JSONObject().put("ok", true).put("iface", "wwan0").put("had_gb", 300).put("hari", 15).put("amaran", 80).put("guna", g * 171.0).put("mula", "20261115").put("hari_vn", wrap("day", days)).put("bulan_vn", wrap("month", mon)).toString()
    }

    private fun xtra(c: String, a: List<String>): String = when (c) {
        "wifi_get" -> { val ar = JSONArray(); wifi.forEach { (k, v) -> ar.put(JSONObject().put("sec", k).put("ssid", v[0]).put("key", v[1]).put("enc", "psk2").put("band", if (k == "0") "2.4G" else "5G").put("ch", if (k == "0") "6" else "36").put("off", false)) }; JSONObject().put("ok", true).put("wifi", ar).toString() }
        "wifi_set" -> { if (a.size >= 3) wifi[a[0]] = arrayOf(a[1], a[2]); ok() }
        "apn_get" -> JSONObject().put("ok", true).put("apn", JSONArray().put(JSONObject().put("sec", "wan").put("apn", apn).put("user", "").put("proto", "dhcp"))).toString()
        "apn_set" -> { if (a.size >= 2) apn = a[1]; ok() }
        "use" -> { val ar = JSONArray(); listOf("Samsung-S24" to 18.4, "Smart-TV" to 42.9, "iPhone-Ali" to 9.6, "Laptop-Pejabat" to 25.1, "CCTV" to 3.2).forEachIndexed { i, p -> ar.put(JSONObject().put("ip", "192.168.1.10${i + 1}").put("mac", "AA:BB:CC:00:00:0${i + 1}").put("name", p.first).put("up", (p.second * 1.3e8).toLong()).put("down", (p.second * 1.07e9).toLong())) }; JSONObject().put("ok", true).put("usage", ar).toString() }
        "dns_get" -> JSONObject().put("ok", true).put("auto", dnsAuto).put("dns", dns).toString()
        "dns_set" -> { dnsAuto = a.firstOrNull() == "auto"; dns = if (dnsAuto) "" else a.take(2).joinToString(" "); ok() }
        "pf_list" -> { val ar = JSONArray(); pf.forEach { ar.put(JSONObject().put("sec", it[0]).put("nama", it[1]).put("proto", it[2]).put("luar", it[3]).put("ip", it[4]).put("dalam", it[5])) }; JSONObject().put("ok", true).put("pf", ar).toString() }
        "pf_add" -> { if (a.size >= 5) pf.add(arrayOf("cfg_" + Random.nextInt(1000, 9999), a[0], a[1], a[2], a[3], a[4])); ok() }
        "pf_del" -> { pf.removeAll { it[0] == a.firstOrNull() }; ok() }
        "log" -> JSONObject().put("ok", true).put("log", listOf("daemon.notice netifd: Interface 'wan' is now up", "daemon.info dnsmasq-dhcp[1234]: DHCPACK(br-lan) 192.168.1.101 AA:BB:CC:00:00:01 Samsung-S24", "user.notice netwrt: lesen sah", "daemon.info dnsmasq-dhcp[1234]: DHCPACK(br-lan) 192.168.1.103 AA:BB:CC:00:00:03 Smart-TV", "kern.info kernel: [345600.12] br-lan: port 3(ra0) entered forwarding state", "user.notice netwrt: ujian kelajuan selesai", "daemon.notice netifd: Interface 'wan' ping 1.1.1.1 ok").joinToString("\n") + "\n").toString()
        "guest_get" -> { val left = if (gOn && gTamat > 0) maxOf(0L, (gTamat - System.currentTimeMillis()) / 1000) else 0L; if (gOn && gTamat > 0 && left == 0L) gOn = false; JSONObject().put("ok", true).put("ada", true).put("on", gOn).put("ssid", gSsid).put("key", gKey).put("left", left).toString() }
        "guest_set" -> { if (a.firstOrNull() == "1") { gOn = true; gSsid = a.getOrElse(1) { gSsid }; gKey = a.getOrElse(2) { gKey }; val m = a.getOrElse(3) { "0" }.toLongOrNull() ?: 0L; gTamat = if (m > 0) System.currentTimeMillis() + m * 60000 else 0L } else { gOn = false; gTamat = 0 }; ok() }
        "diag" -> JSONObject().put("ok", true).put("wan", true).put("ping", "27").put("dns", true).put("rsrp", "-92").toString()
        else -> ok()
    }

    /** Jawapan palsu untuk arahan SSH. Kembali teks JSON seperti skrip sebenar. */
    fun jawab(cmd: String): String {
        if (cmd.contains("ubus call system board")) return "{\"model\":\"Arcadyan AW1000 Ultra (Demo)\"}\nNETWRT_ADA"
        if (cmd.contains("licence.sh id")) return "1A2B-3C4D-5E6F/DEMO-0000-0000"
        val m = Regex("netwrt/([a-z_]+\\.sh)\\s*(.*)$").find(cmd) ?: return ok()
        val sk = m.groupValues[1]
        val a = Regex("'((?:[^']|'\\\\'')*)'|(\\S+)").findAll(m.groupValues[2]).map { it.groupValues[1].ifEmpty { it.groupValues[2] } }.toList()
        val c = a.firstOrNull() ?: ""
        val r = a.drop(1)
        return when (sk) {
            "apl.sh" -> when (c) {
                "status" -> status()
                "tools_get" -> "{\"ok\":true,\"watchdog\":{\"enabled\":\"1\",\"targets\":\"1.1.1.1 8.8.8.8\",\"interval\":\"60\",\"fails\":\"3\",\"reboot_after\":\"0\"},\"reboot\":{\"enabled\":\"0\",\"time\":\"04:00\"},\"qos\":{\"enabled\":\"0\",\"down\":\"0\",\"up\":\"0\",\"iface\":\"\",\"state\":\"\"},\"wdstate\":\"ok\"}"
                "wiz_status" -> "{\"ok\":true,\"kata_laluan\":true,\"ada_kata\":true,\"sandaran\":true,\"selesai\":true,\"lesen\":\"licensed\"}"
                "vless_status" -> "{\"ok\":true,\"pasang\":true,\"jalan\":true,\"url\":\"\"}"
                else -> ok()
            }
            "dev.sh" -> when (c) { "list" -> devList(); "log" -> "{\"ok\":true,\"aktif\":true,\"ip\":\"192.168.1.101\",\"log\":[{\"d\":\"www.youtube.com\",\"n\":42,\"t\":\"21:14:08\"},{\"d\":\"i.ytimg.com\",\"n\":18,\"t\":\"21:14:05\"},{\"d\":\"www.facebook.com\",\"n\":9,\"t\":\"21:02:51\"},{\"d\":\"shopee.com.my\",\"n\":6,\"t\":\"20:47:30\"},{\"d\":\"www.google.com\",\"n\":4,\"t\":\"20:31:12\"}]}"; "dnslog" -> "{\"ok\":true,\"aktif\":true}"; "set" -> { if (r.size >= 3) sekat[r[0]] = r[2].toIntOrNull() ?: 0; ok() }; else -> ok() }
            "smstg.sh" -> "{\"ok\":true,\"aktif\":false,\"telegram\":true,\"terakhir\":\"\"}"
            "bandjadual.sh" -> if (c == "bands") "{\"ok\":true,\"nr\":\"1/28/78\",\"lte\":\"1/3/7/28\"}" else if (c == "get") "{\"ok\":true,\"aktif\":false,\"baris\":[],\"semasa\":\"\"}" else ok()
            "ussd.sh" -> if (c == "send") "{\"ok\":true,\"teks\":\"Baki anda RM25.40. Data 12GB sah hingga 30/12.\"}" else "{\"ok\":true,\"kod\":\"*126#\"}"
            "akses.sh" -> "{\"ok\":true,\"jalan\":true,\"keadaan\":\"Running\",\"ip\":\"100.64.0.7\",\"url\":\"\",\"nama\":\"netwrt-demo\"}"
            "kawal.sh" -> if (c == "list") "{\"ok\":true,\"mod\":\"bebas\",\"gaming\":5000,\"iklan\":false,\"peranti\":[]}" else ok()
            "speed.sh" -> when (c) { "get" -> speedGet(); "start" -> { speedMula = System.currentTimeMillis(); ok() }; else -> ok() }
            "data.sh" -> if (c == "get") dataGet() else ok()
            "xtra.sh" -> xtra(c, r)
            "licence.sh" -> when (c) { "status" -> "{\"id\":\"1A2B-3C4D-5E6F/DEMO-0000-0000\",\"state\":\"licensed\",\"exp\":\"0\",\"left\":0}"; else -> ok() }
            "update.sh" -> when (c) { "status" -> "{\"ok\":true,\"semasa\":\"1.6.7\",\"sandaran\":false}"; "check" -> "{\"ok\":true,\"semasa\":\"1.6.7\",\"terkini\":\"1.6.7\",\"baru\":false,\"jenis\":\"ui\",\"nota\":\"\"}"; else -> ok() }
            "slot.sh" -> when (c) { "status" -> "{\"ok\":true,\"semasa\":\"a\",\"seterusnya\":\"a\",\"a\":{\"prio\":\"1\",\"cuba\":\"0\",\"ok\":\"1\",\"imej\":true},\"b\":{\"prio\":\"0\",\"cuba\":\"0\",\"ok\":\"0\",\"imej\":false},\"sibuk\":false}"; "job" -> "{\"nama\":\"\",\"tahap\":\"\",\"pct\":0,\"selesai\":true,\"ok\":true,\"ralat\":\"\"}"; else -> ok() }
            "backup.sh" -> if (c == "info") "{\"ok\":true,\"ada\":true,\"waktu\":${System.currentTimeMillis() / 1000 - 7200},\"saiz\":48213,\"auto\":true}" else ok()
            "notif.sh" -> if (c == "get") "{\"ok\":true,\"aktif\":false,\"token\":\"\",\"ada_token\":false,\"chat\":\"\",\"wan\":true,\"kuota\":true,\"kemaskini\":true,\"boot\":true,\"isyarat\":true,\"sandaran\":true,\"peranti\":true,\"harian\":false}" else ok()
            "wifi.sh" -> if (c == "get") "{\"ok\":true,\"aktif\":false,\"mati\":\"00:00\",\"hidup\":\"06:00\",\"padam\":false}" else ok()
            "pantau.sh" -> if (c == "get") "{\"ok\":true,\"pulih\":false,\"sig\":[],\"putus\":[]}" else ok()
            "bestband.sh" -> when (c) { "get" -> "{\"ok\":true,\"jalan\":false,\"tahap\":\"\",\"sokong_nr\":\"n1 n3 n28 n40 n41 n78\",\"sokong_lte\":\"1 3 7 28 40\",\"semasa_nr\":\"78\",\"semasa_lte\":\"3\",\"terbaik\":\"78\",\"asal\":\"78\",\"hasil\":[]}"; "autoget" -> "{\"ok\":true,\"aktif\":false,\"jam\":\"04\",\"senarai\":\"\",\"mod\":\"seimbang\",\"terakhir\":\"\",\"jaga\":false,\"jaga_mula\":\"2\",\"jaga_tamat\":\"6\",\"jaga_akhir\":\"\"}"; else -> ok() }
            "statplus.sh" -> if (c == "get") "{\"ok\":true,\"terpasang\":false,\"jalan\":false,\"selesai\":false,\"ralat\":\"\"}" else ok()
            else -> ok()
        }
    }
}
