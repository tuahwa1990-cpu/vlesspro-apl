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

    fun buka(s: String): String = try {
        val b = Base64.decode(s, Base64.NO_WRAP)
        val c = Cipher.getInstance("AES/GCM/NoPadding"); c.init(Cipher.DECRYPT_MODE, kunci(), GCMParameterSpec(128, b, 0, 12))
        String(c.doFinal(b, 12, b.size - 12), Charsets.UTF_8)
    } catch (_: Exception) { "" }
}

class MdmInfo(val nama: String, val ip: String, val kata: String)

/** Senarai modem tersimpan (kata laluan disulitkan). */
object Modem {
    fun senarai(): List<MdmInfo> = try {
        val a = JSONArray(Store.str("modem", "[]"))
        (0 until a.length()).mapNotNull { i -> a.optJSONObject(i)?.let { MdmInfo(it.optString("n"), it.optString("i"), Kripto.buka(it.optString("k"))) } }.filter { it.ip.isNotBlank() && it.kata.isNotEmpty() }
    } catch (_: Exception) { listOf() }

    private fun tulis(l: List<MdmInfo>) {
        val a = JSONArray()
        l.forEach { a.put(JSONObject().put("n", it.nama).put("i", it.ip).put("k", Kripto.sulit(it.kata))) }
        Store.put("modem", a.toString())
    }

    fun simpan(nama: String, ip: String, kata: String) { tulis(senarai().filter { it.ip != ip } + MdmInfo(nama, ip, kata)) }
    fun buang(ip: String) { tulis(senarai().filter { it.ip != ip }) }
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
