package com.netwrt.app

import android.content.Context
import android.content.SharedPreferences

/** Tetapan setempat apl (IP modem, kata laluan, bahasa, tema). Kata laluan disimpan dalam ruang peribadi apl sahaja. */
object Store {
    private lateinit var sp: SharedPreferences
    fun init(c: Context) { sp = c.getSharedPreferences("netwrt", Context.MODE_PRIVATE) }
    fun str(k: String, d: String = "") = sp.getString(k, d) ?: d
    fun put(k: String, v: String) { sp.edit().putString(k, v).apply() }
    fun bool(k: String, d: Boolean = false) = sp.getBoolean(k, d)
    fun putB(k: String, v: Boolean) { sp.edit().putBoolean(k, v).apply() }
    fun buang(k: String) { sp.edit().remove(k).apply() }
}
