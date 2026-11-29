package com.netwrt.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Store.init(this)
        Bhs.muat()
        Tema.id = Store.str("tema", "aurora")
        setContent { Akar() }
    }
}

@Composable
private fun Akar() {
    val p = Tema.pal
    val cs = if (p.cerah) lightColorScheme(primary = p.ac, background = p.bg, surface = p.kad) else darkColorScheme(primary = p.ac, background = p.bg, surface = p.kad)
    MaterialTheme(colorScheme = cs) {
        Box(Modifier.fillMaxSize().background(p.bg).statusBarsPadding().navigationBarsPadding()) {
            if (Sesi.masuk && Sesi.vlessUrl.isNotEmpty()) VlessWeb() else if (Sesi.masuk) Rangka() else LogMasuk()
        }
    }
}

@Composable
private fun Rangka() {
    var tab by remember { mutableStateOf(0) }
    BackHandler(enabled = tab != 0) { tab = 0 }
    val p = Tema.pal
    Column(Modifier.fillMaxSize()) {
        Box(Modifier.weight(1f)) {
            when (tab) { 0 -> Utama(); 1 -> Rangkaian(); 2 -> Peranti(); else -> Lagi() }
        }
        Row(Modifier.fillMaxWidth().background(p.kad).padding(vertical = 6.dp)) {
            listOf("tab_utama", "tab_rangkaian", "tab_peranti", "tab_lagi").forEachIndexed { i, k ->
                Box(Modifier.weight(1f).clickable { tab = i }.padding(vertical = 12.dp), contentAlignment = Alignment.Center) {
                    Teks(t(k), 13, if (tab == i) p.ac else p.sub, tab == i)
                }
            }
        }
    }
}
