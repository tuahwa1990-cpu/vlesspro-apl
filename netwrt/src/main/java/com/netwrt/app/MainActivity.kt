package com.netwrt.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Store.init(this)
        Bhs.muat()
        Tema.id = Store.str("tema", "pelangi")
        setContent { Akar() }
    }
}

@Composable
private fun Akar() {
    val p = Tema.pal
    val cs = if (p.cerah) lightColorScheme(primary = p.ac, background = p.bg, surface = p.kad) else darkColorScheme(primary = p.ac, background = p.bg, surface = p.kad)
    MaterialTheme(colorScheme = cs) {
        Box(Modifier.fillMaxSize().background(p.bg)) {
            Canvas(Modifier.fillMaxSize()) {
                drawRect(Brush.radialGradient(listOf(p.ac.copy(alpha = 0.28f), Color.Transparent), center = Offset(size.width * 0.95f, 0f), radius = size.width * 1.1f))
                drawRect(Brush.radialGradient(listOf(p.ac2.copy(alpha = 0.22f), Color.Transparent), center = Offset(0f, size.height * 0.85f), radius = size.width * 1.2f))
            }
            Box(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
                if (Sesi.masuk) Rangka() else LogMasuk()
            }
        }
    }
}

@Composable
private fun Rangka() {
    var tab by remember { mutableStateOf(0) }
    var menuBuka by remember { mutableStateOf(false) }
    var bahagian by remember { mutableStateOf("") }
    BackHandler(enabled = menuBuka || tab != 0) { if (menuBuka) menuBuka = false else if (tab == 3 && bahagian.isNotEmpty()) bahagian = "" else tab = 0 }
    val p = Tema.pal
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 10.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("NetWrt", style = TextStyle(brush = Brush.horizontalGradient(listOf(p.ac, p.ac2)), fontSize = 26.sp, fontWeight = FontWeight.ExtraBold))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Pilih("🎨", false) { val i = Tema.senarai.indexOfFirst { it.id == Tema.id }; Tema.pilih(Tema.senarai[(i + 1) % Tema.senarai.size].id) }
                Pilih(Bhs.kod.uppercase(), false) { val k = Bhs.nama.map { it.first }; Bhs.pilih(k[(k.indexOf(Bhs.kod) + 1) % k.size]) }
            }
        }
        Box(Modifier.weight(1f)) {
            Crossfade(targetState = tab, label = "tab") { k ->
                when (k) { 0 -> Utama(); 1 -> Rangkaian(); 2 -> Peranti(); else -> Lagi(bahagian) { bahagian = it; menuBuka = false } }
            }
            MenuTimbul(menuBuka && bahagian.isNotEmpty(), bahagian) { bahagian = it; tab = 3; menuBuka = false }
        }
        val b = RoundedCornerShape(26.dp)
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp).clip(b).background(p.kad.copy(alpha = 0.96f), b)
                .border(1.dp, Brush.horizontalGradient(listOf(p.ac.copy(alpha = 0.6f), p.ac2.copy(alpha = 0.6f))), b).padding(6.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            listOf("🏠" to "tab_utama", "🌐" to "tab_rangkaian", "📱" to "tab_peranti", "☰" to "tab_lagi").forEachIndexed { i, (e, k) ->
                val on = tab == i
                val ib = RoundedCornerShape(20.dp)
                Column(
                    Modifier.weight(1f).clip(ib).then(if (on) Modifier.background(Brush.horizontalGradient(listOf(p.ac.copy(alpha = 0.35f), p.ac2.copy(alpha = 0.35f))), ib) else Modifier)
                        .clickable { if (i == 3) { if (tab == 3) menuBuka = !menuBuka else { tab = 3; menuBuka = bahagian.isNotEmpty() } } else { tab = i; menuBuka = false } }.padding(vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(e, fontSize = if (on) 22.sp else 19.sp)
                    Teks(t(k), 11, if (on) p.teks else p.sub, on)
                }
            }
        }
    }
}

@Composable
private fun MenuTimbul(buka: Boolean, bahagian: String, pilih: (String) -> Unit) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
        AnimatedVisibility(visible = buka, enter = fadeIn() + slideInVertically { it / 2 }, exit = fadeOut() + slideOutVertically { it / 2 }) {
            val tinggi = (androidx.compose.ui.platform.LocalConfiguration.current.screenHeightDp * 0.6f).dp
            Kad(mod = Modifier.padding(bottom = 96.dp).heightIn(max = tinggi)) {
                Column(Modifier.verticalScroll(androidx.compose.foundation.rememberScrollState())) { MenuGrid(pilih, bahagian) }
            }
        }
    }
}
