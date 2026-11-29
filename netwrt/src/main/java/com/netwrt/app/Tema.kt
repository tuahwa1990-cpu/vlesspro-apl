package com.netwrt.app

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color

class Pal(val id: String, val nama: String, val bg: Color, val kad: Color, val teks: Color, val sub: Color, val ac: Color, val ac2: Color, val cerah: Boolean = false)

object Tema {
    val senarai = listOf(
        Pal("pelangi", "Pelangi", Color(0xFF120A24), Color(0xFF21163A), Color(0xFFFFF6FF), Color(0xFFC2AEE0), Color(0xFFFF4DA6), Color(0xFF22D3EE)),
        Pal("neon", "Neon", Color(0xFF04110F), Color(0xFF0B241F), Color(0xFFE8FFF8), Color(0xFF80BBAA), Color(0xFF00F5C4), Color(0xFF8B5CF6)),
        Pal("aurora", "Aurora", Color(0xFF14111C), Color(0xFF211C2E), Color(0xFFF4F1FA), Color(0xFFA79FBC), Color(0xFFFF7A3D), Color(0xFFFFB02E)),
        Pal("lautan", "Lautan", Color(0xFF0B1722), Color(0xFF12283A), Color(0xFFEAF6FF), Color(0xFF8FB3CC), Color(0xFF38BDF8), Color(0xFF6366F1)),
        Pal("senja", "Senja", Color(0xFF1C1118), Color(0xFF2E1B26), Color(0xFFFFF0F5), Color(0xFFCFA3B5), Color(0xFFF472B6), Color(0xFFFB923C)),
        Pal("hutan", "Hutan", Color(0xFF0E1A14), Color(0xFF16291F), Color(0xFFEBFAF1), Color(0xFF8DB8A0), Color(0xFF34D399), Color(0xFFA3E635)),
        Pal("emas", "Emas", Color(0xFF17140C), Color(0xFF262012), Color(0xFFFFF8E1), Color(0xFFBFB07A), Color(0xFFFBBF24), Color(0xFFF59E0B)),
        Pal("siang", "Siang", Color(0xFFF3F4F8), Color(0xFFFFFFFF), Color(0xFF1B1B26), Color(0xFF666B80), Color(0xFFEA580C), Color(0xFF7C3AED), true)
    )
    var id by mutableStateOf(Store.str("tema", "pelangi"))
    val pal: Pal get() = senarai.firstOrNull { it.id == id } ?: senarai[0]
    fun pilih(p: String) { id = p; Store.put("tema", p) }
    var skala by mutableStateOf(Store.str("skala", "100").toIntOrNull() ?: 100)
    var fon by mutableStateOf(Store.str("fon", "biasa"))
    fun ubahSkala(v: Int) { skala = v; Store.put("skala", v.toString()) }
    fun ubahFon(v: String) { fon = v; Store.put("fon", v) }
    val fam: androidx.compose.ui.text.font.FontFamily get() = when (fon) {
        "serif" -> androidx.compose.ui.text.font.FontFamily.Serif
        "mono" -> androidx.compose.ui.text.font.FontFamily.Monospace
        "cursive" -> androidx.compose.ui.text.font.FontFamily.Cursive
        else -> androidx.compose.ui.text.font.FontFamily.Default
    }
    private val IK = listOf(Color(0xFF38BDF8), Color(0xFFA78BFA), Color(0xFFF472B6), Color(0xFF34D399), Color(0xFFFBBF24), Color(0xFFFB7185), Color(0xFF22D3EE), Color(0xFFFB923C))
    fun warnaIkon(s: String): Color = IK[Math.abs(s.hashCode()) % IK.size]
    val ok = Color(0xFF34D399)
    val amaran = Color(0xFFFBBF24)
    val buruk = Color(0xFFF87171)
}
