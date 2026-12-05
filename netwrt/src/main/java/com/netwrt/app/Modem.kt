package com.netwrt.app

import android.annotation.SuppressLint
import android.content.Context
import android.hardware.biometrics.BiometricManager
import android.hardware.biometrics.BiometricPrompt
import android.os.Build
import android.os.CancellationSignal
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import org.json.JSONArray
import org.json.JSONObject
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** Penyulitan ringan kata laluan modem dengan kunci Android Keystore. */
object Kripto {
    private const val ALIAS = "netwrt_kunci"

    private fun kunci(): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore"); ks.load(null)
        val ada = ks.getKey(ALIAS, null)
        if (ada is SecretKey) return ada
        val g = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        g.init(KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).setKeySize(256).build())
        return g.generateKey()
    }

    fun sulit(s: String): String {
        val c = Cipher.getInstance("AES/GCM/NoPadding"); c.init(Cipher.ENCRYPT_MODE, kunci())
        return Base64.encodeToString(c.iv + c.doFinal(s.toByteArray(Charsets.UTF_8)), Base64.NO_WRAP)
    }

    /** Salinan kedua dengan kunci dalam ruang peribadi apl: kekal walaupun Keystore Android gagal selepas kemaskini apl. */
    private fun kunciLembut(): SecretKey {
        var b64 = Store.str("kunci_lembut")
        if (b64.isEmpty()) { val r = ByteArray(32); java.security.SecureRandom().nextBytes(r); b64 = Base64.encodeToString(r, Base64.NO_WRAP); Store.put("kunci_lembut", b64) }
        return javax.crypto.spec.SecretKeySpec(Base64.decode(b64, Base64.NO_WRAP), "AES")
    }

    fun sulitLembut(s: String): String = try {
        val c = Cipher.getInstance("AES/GCM/NoPadding"); c.init(Cipher.ENCRYPT_MODE, kunciLembut())
        Base64.encodeToString(c.iv + c.doFinal(s.toByteArray(Charsets.UTF_8)), Base64.NO_WRAP)
    } catch (_: Exception) { "" }

    fun bukaLembut(s: String): String = try {
        if (s.isEmpty()) "" else {
            val b = Base64.decode(s, Base64.NO_WRAP)
            val c = Cipher.getInstance("AES/GCM/NoPadding"); c.init(Cipher.DECRYPT_MODE, kunciLembut(), GCMParameterSpec(128, b, 0, 12))
            String(c.doFinal(b, 12, b.size - 12), Charsets.UTF_8)
        }
    } catch (_: Exception) { "" }

    fun buka(s: String): String = try {
        val b = Base64.decode(s, Base64.NO_WRAP)
        val c = Cipher.getInstance("AES/GCM/NoPadding"); c.init(Cipher.DECRYPT_MODE, kunci(), GCMParameterSpec(128, b, 0, 12))
        String(c.doFinal(b, 12, b.size - 12), Charsets.UTF_8)
    } catch (_: Exception) { "" }
}

class MdmInfo(val nama: String, val ip: String, val kata: String, val id: String = "", val model: String = "")

/** Senarai modem tersimpan (kata laluan disulitkan). */
object Modem {
    fun senarai(): List<MdmInfo> = try {
        val a = JSONArray(Store.str("modem", "[]"))
        (0 until a.length()).mapNotNull { i -> a.optJSONObject(i)?.let { MdmInfo(it.optString("n"), it.optString("i"), Kripto.buka(it.optString("k")).ifEmpty { Kripto.bukaLembut(it.optString("k2")) }, it.optString("h"), it.optString("m")) } }.filter { it.ip.isNotBlank() }
    } catch (_: Exception) { listOf() }

    private fun tulis(l: List<MdmInfo>) {
        val a = JSONArray()
        l.forEach { a.put(JSONObject().put("n", it.nama).put("i", it.ip).put("h", it.id).put("m", it.model).put("k", try { Kripto.sulit(it.kata) } catch (_: Exception) { "" }).put("k2", Kripto.sulitLembut(it.kata))) }
        Store.put("modem", a.toString())
    }

    /** Simpan modem. Modem dikenal pasti oleh cap jari kunci hos, jadi beberapa modem dengan IP sama (cth 192.168.1.1) boleh disimpan. */
    fun simpan(nama: String, ip: String, kata: String, id: String = "", model: String = "") {
        val lama = senarai()
        val baki = lama.filterNot { m -> (id.isNotEmpty() && m.id == id) || (m.id.isEmpty() && m.ip == ip && (id.isEmpty() || m.nama.equals(nama, true))) }
        val idx = lama.indexOfFirst { m -> id.isNotEmpty() && m.id == id }
        val baru = MdmInfo(nama, ip, kata, id, model)
        tulis(if (idx >= 0) baki.toMutableList().apply { add(idx.coerceAtMost(size), baru) } else baki + baru)
    }
    fun buang(m: MdmInfo) { tulis(senarai().filterNot { it.nama == m.nama && it.ip == m.ip && it.id == m.id }) }
    fun untukId(id: String): MdmInfo? = if (id.isEmpty()) null else senarai().firstOrNull { it.id == id }

    /** Nama modem yang pernah ditulis dan berjaya log masuk (kekal walaupun kata laluan tidak disimpan). */
    fun senaraiNama(): List<String> = try {
        val a = JSONArray(Store.str("nama_modem", "[]")); (0 until a.length()).map { a.optString(it) }.filter { it.isNotBlank() }
    } catch (_: Exception) { listOf() }

    fun namaUntuk(ip: String): String = try { JSONObject(Store.str("nama_ip", "{}")).optString(ip) } catch (_: Exception) { "" }

    fun ingatNama(nama: String, ip: String) {
        val n = nama.trim(); if (n.isBlank() || n == ip) return
        val a = JSONArray(); a.put(n); senaraiNama().filter { it != n }.take(11).forEach { a.put(it) }
        Store.put("nama_modem", a.toString())
        val o = try { JSONObject(Store.str("nama_ip", "{}")) } catch (_: Exception) { JSONObject() }
        Store.put("nama_ip", o.put(ip, n).toString())
    }
}

@SuppressLint("NewApi")
object Bio {
    fun ada(ctx: Context): Boolean = try {
        Build.VERSION.SDK_INT >= 29 && ctx.getSystemService(BiometricManager::class.java)?.canAuthenticate() == BiometricManager.BIOMETRIC_SUCCESS
    } catch (_: Exception) { false }

    fun sahkan(ctx: Context, tajuk: String, batal: String, ok: () -> Unit, gagal: (String) -> Unit) {
        try {
            val ex = ctx.mainExecutor
            val bp = BiometricPrompt.Builder(ctx).setTitle(tajuk).setNegativeButton(batal, ex) { _, _ -> gagal("") }.build()
            bp.authenticate(CancellationSignal(), ex, object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult?) { ok() }
                override fun onAuthenticationError(errorCode: Int, errString: CharSequence?) { gagal(errString?.toString() ?: "") }
            })
        } catch (e: Exception) { gagal(e.message ?: "") }
    }
}
