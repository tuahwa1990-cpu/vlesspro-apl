package com.netwrt.app

import com.jcraft.jsch.ChannelExec
import com.jcraft.jsch.JSch
import com.jcraft.jsch.Session
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream

class SalahKata : Exception("Kata laluan salah")

/** Sambungan SSH ke modem (pengguna root). Satu sesi dikongsi, disambung semula bila terputus. */
object Ssh {
    var host = ""
    var pass = ""
    /** Cap jari kunci hos modem terakhir yang disambung (identiti unik modem walaupun IP sama). */
    var hostId = ""
    private var sess: Session? = null

    private fun cap(n: Session): String = try { n.hostKey?.getFingerPrint(JSch()) ?: "" } catch (_: Exception) { "" }

    /** Kenal pasti modem pada alamat ini tanpa log masuk (cap jari kunci hos sahaja). */
    fun kenal(h: String): String {
        if (Demo.on) return ""
        val n = JSch().getSession("root", h, 22)
        n.setPassword("netwrt-semak")
        n.setConfig("StrictHostKeyChecking", "no")
        n.setConfig("PreferredAuthentications", "password")
        n.setConfig("server_host_key", "ssh-ed25519,ecdsa-sha2-nistp256,ecdsa-sha2-nistp384,ecdsa-sha2-nistp521,rsa-sha2-512,rsa-sha2-256,ssh-rsa")
        try { n.connect(6000) } catch (_: Exception) {}
        val c = cap(n)
        try { n.disconnect() } catch (_: Exception) {}
        return c
    }

    private fun buat(h: String, kata: String): Session {
        val n = JSch().getSession("root", h, 22)
        n.setPassword(kata)
        n.setConfig("StrictHostKeyChecking", "no")
        n.setConfig("PreferredAuthentications", "password,keyboard-interactive")
        n.setConfig("server_host_key", "ssh-ed25519,ecdsa-sha2-nistp256,ecdsa-sha2-nistp384,ecdsa-sha2-nistp521,rsa-sha2-512,rsa-sha2-256,ssh-rsa,ssh-dss")
        n.setConfig("kex", "curve25519-sha256,curve25519-sha256@libssh.org,ecdh-sha2-nistp256,diffie-hellman-group-exchange-sha256,diffie-hellman-group14-sha256,diffie-hellman-group14-sha1,diffie-hellman-group-exchange-sha1,diffie-hellman-group1-sha1")
        val ciphers = "aes128-ctr,aes192-ctr,aes256-ctr,aes128-gcm@openssh.com,aes256-gcm@openssh.com,chacha20-poly1305@openssh.com,aes128-cbc,aes192-cbc,aes256-cbc,3des-cbc"
        n.setConfig("cipher.s2c", ciphers)
        n.setConfig("cipher.c2s", ciphers)
        val macs = "hmac-sha2-256,hmac-sha2-512,hmac-sha1,hmac-md5"
        n.setConfig("mac.s2c", macs)
        n.setConfig("mac.c2s", macs)
        try {
            n.connect(10000)
            hostId = cap(n)
        } catch (e: com.jcraft.jsch.JSchException) {
            if ((e.message ?: "").contains("Auth fail", true) || (e.message ?: "").contains("auth cancel", true)) throw SalahKata()
            throw e
        }
        return n
    }

    @Synchronized
    private fun sedia(): Session {
        val s = sess
        if (s != null && s.isConnected) return s
        val n = buat(host, pass)
        sess = n
        return n
    }

    /** Satu arahan pada sesi berasingan (untuk kerja latar belakang). */
    fun satu(h: String, kata: String, cmd: String, saat: Int = 40): String {
        if (Demo.on) return Demo.jawab(cmd)
        val s = buat(h, kata)
        try {
            val ch = s.openChannel("exec") as ChannelExec
            ch.setCommand(cmd)
            ch.setInputStream(ByteArrayInputStream(ByteArray(0)))
            val out = ByteArrayOutputStream()
            ch.setOutputStream(out); ch.setErrStream(out)
            ch.connect(10000)
            val tamat = System.currentTimeMillis() + saat * 1000L
            while (!ch.isClosed && System.currentTimeMillis() < tamat) Thread.sleep(80)
            ch.disconnect()
            return out.toString("UTF-8").trim()
        } finally { try { s.disconnect() } catch (_: Exception) {} }
    }

    @Synchronized
    fun tutup() {
        try { sess?.disconnect() } catch (_: Exception) {}
        sess = null
    }

    /** Jalankan arahan (blok). Kembali output gabungan stdout+stderr. */
    fun run(cmd: String, input: ByteArray? = null, saat: Int = 40): String = if (Demo.on) Demo.jawab(cmd) else runBytes(cmd, input, saat, true).toString(Charsets.UTF_8).trim()

    fun runBytes(cmd: String, input: ByteArray? = null, saat: Int = 40, gabungRalat: Boolean = false): ByteArray {
        val s = sedia()
        val ch = s.openChannel("exec") as ChannelExec
        ch.setCommand(cmd)
        ch.setInputStream(ByteArrayInputStream(input ?: ByteArray(0)))
        val out = ByteArrayOutputStream()
        ch.setOutputStream(out)
        if (gabungRalat) ch.setErrStream(out) else ch.setErrStream(ByteArrayOutputStream())
        ch.connect(10000)
        val tamat = System.currentTimeMillis() + saat * 1000L
        while (!ch.isClosed && System.currentTimeMillis() < tamat) Thread.sleep(80)
        ch.disconnect()
        return out.toByteArray()
    }
}

/** Skrip NetWrt pada modem. Semua kembali JSON. */
object Api {
    const val LX = "/usr/libexec/netwrt/"

    /** Jalankan skrip NetWrt dan huraikan JSON. Jika gagal: {"ok":false,"ralat":...}. */
    suspend fun js(cmd: String, saat: Int = 40): JSONObject = withContext(Dispatchers.IO) {
        try {
            val o = Ssh.run(cmd, null, saat)
            val i = o.indexOf('{')
            if (i < 0) JSONObject().put("ok", false).put("ralat", o.take(200).ifBlank { t("tiada_jawapan") })
            else JSONObject(o.substring(i, o.lastIndexOf('}') + 1))
        } catch (e: SalahKata) {
            JSONObject().put("ok", false).put("ralat", t("kata_salah")).put("auth", true)
        } catch (e: Exception) {
            JSONObject().put("ok", false).put("ralat", e.message ?: t("tiada_sambungan"))
        }
    }

    suspend fun skrip(nama: String, vararg arg: String, saat: Int = 40): JSONObject =
        js(LX + nama + arg.joinToString("") { " " + q(it) }, saat)

    fun q(s: String) = "'" + s.replace("'", "'\\''") + "'"
}

fun JSONObject.ralat(): String = optString("ralat", optString("err", t("gagal")))
