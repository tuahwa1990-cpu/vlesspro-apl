package com.netwrt.app

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.text.KeyboardOptions

@Composable
fun Teks(t: String, saiz: Int = 14, warna: Color = Tema.pal.teks, tebal: Boolean = false, mod: Modifier = Modifier, tengah: Boolean = false) {
    Text(t, fontSize = (saiz * Tema.skala / 100f).sp, fontFamily = Tema.fam, color = warna, fontWeight = if (tebal) FontWeight.SemiBold else FontWeight.Normal, modifier = mod,
        textAlign = if (tengah) TextAlign.Center else TextAlign.Start)
}

@Composable
fun Sub(t: String, mod: Modifier = Modifier) = Teks(t, 12, Tema.pal.sub, false, mod)

@Composable
fun Kad(judul: String? = null, mod: Modifier = Modifier, isi: @Composable ColumnScope.() -> Unit) {
    val p = Tema.pal
    Surface(
        modifier = mod.fillMaxWidth().padding(horizontal = 14.dp, vertical = 6.dp),
        shape = RoundedCornerShape(22.dp), color = p.kad,
        border = BorderStroke(1.dp, p.teks.copy(alpha = 0.08f))
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (judul != null) Teks(judul, 16, p.teks, true)
            isi()
        }
    }
}

@Composable
fun Btn(t: String, aktif: Boolean = true, sekunder: Boolean = false, mod: Modifier = Modifier, klik: () -> Unit) {
    val p = Tema.pal
    if (sekunder) OutlinedButton(onClick = klik, enabled = aktif, modifier = mod, shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, p.ac.copy(alpha = if (aktif) 0.7f else 0.25f))) { Text(t, color = p.ac, fontSize = 14.sp) }
    else Button(onClick = klik, enabled = aktif, modifier = mod, shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.buttonColors(containerColor = p.ac, contentColor = Color(0xFF1A1A1A), disabledContainerColor = p.ac.copy(alpha = 0.3f), disabledContentColor = Color(0xFF1A1A1A).copy(alpha = 0.5f))) {
        Text(t, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
fun Suis(label: String, nilai: Boolean, bila: (Boolean) -> Unit) {
    val p = Tema.pal
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
        Teks(label, 14, p.teks, false, Modifier.weight(1f))
        Switch(checked = nilai, onCheckedChange = bila, colors = SwitchDefaults.colors(checkedTrackColor = p.ac, checkedThumbColor = Color.White))
    }
}

@Composable
fun Medan(nilai: String, bila: (String) -> Unit, label: String, mod: Modifier = Modifier, kata: Boolean = false, nombor: Boolean = false, satu: Boolean = true) {
    val p = Tema.pal
    OutlinedTextField(
        value = nilai, onValueChange = bila, label = { Text(label, fontSize = 12.sp) }, singleLine = satu, modifier = mod.fillMaxWidth(),
        visualTransformation = if (kata) PasswordVisualTransformation() else VisualTransformation.None,
        keyboardOptions = KeyboardOptions(keyboardType = if (kata) KeyboardType.Password else if (nombor) KeyboardType.Number else KeyboardType.Text),
        shape = RoundedCornerShape(14.dp),
        colors = OutlinedTextFieldDefaults.colors(focusedTextColor = p.teks, unfocusedTextColor = p.teks, focusedBorderColor = p.ac, unfocusedBorderColor = p.teks.copy(alpha = 0.25f),
            focusedLabelColor = p.ac, unfocusedLabelColor = p.sub, cursorColor = p.ac)
    )
}

@Composable
fun Mesej(t: String, jenis: Int = 0) {
    if (t.isBlank()) return
    val w = when (jenis) { 1 -> Tema.ok; 2 -> Tema.buruk; 3 -> Tema.amaran; else -> Tema.pal.sub }
    Teks(t, 13, w)
}

@Composable
fun Baris(a: String, b: String, warna: Color = Tema.pal.teks) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Sub(a)
        Teks(b, 14, warna, true)
    }
}

@Composable
fun Cip(t: String, warna: Color, klik: (() -> Unit)? = null) {
    Row(
        Modifier.clip(RoundedCornerShape(50)).background(warna.copy(alpha = 0.16f))
            .then(if (klik != null) Modifier.clickable { klik() } else Modifier).padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(8.dp).clip(RoundedCornerShape(50)).background(warna))
        Spacer(Modifier.size(7.dp))
        Teks(t, 12, Tema.pal.teks, true)
    }
}

@Composable
fun Pilih(t: String, aktif: Boolean, klik: () -> Unit) {
    val p = Tema.pal
    Box(
        Modifier.clip(RoundedCornerShape(12.dp)).background(if (aktif) p.ac.copy(alpha = 0.25f) else p.teks.copy(alpha = 0.06f))
            .clickable { klik() }.padding(horizontal = 12.dp, vertical = 8.dp)
    ) { Teks(t, 13, if (aktif) p.ac else p.teks, aktif) }
}

@Composable
fun Bar(pct: Float, panas: Boolean = false) {
    val p = Tema.pal
    Box(Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(50)).background(p.teks.copy(alpha = 0.1f))) {
        Box(Modifier.fillMaxWidth(pct.coerceIn(0f, 1f)).height(8.dp).clip(RoundedCornerShape(50)).background(if (panas) Tema.buruk else p.ac))
    }
}

@Composable
fun Gelang(pct: Float, tengah: String, bawah: String, warna: Color, saiz: Int = 150) {
    val p = Tema.pal
    Box(Modifier.size(saiz.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val w = 14.dp.toPx()
            drawArc(p.teks.copy(alpha = 0.1f), 135f, 270f, false, topLeft = Offset(w / 2, w / 2), size = Size(size.width - w, size.height - w), style = Stroke(w, cap = StrokeCap.Round))
            drawArc(warna, 135f, 270f * pct.coerceIn(0f, 1f), false, topLeft = Offset(w / 2, w / 2), size = Size(size.width - w, size.height - w), style = Stroke(w, cap = StrokeCap.Round))
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Teks(tengah, 30, p.teks, true)
            Sub(bawah)
        }
    }
}

/** Graf garis ringkas. Setiap siri mempunyai warna sendiri; skala dikongsi. */
@Composable
fun Garis(siri: List<List<Float>>, warna: List<Color>, tinggi: Int = 110, min: Float? = null, max: Float? = null) {
    val p = Tema.pal
    Canvas(Modifier.fillMaxWidth().height(tinggi.dp).clip(RoundedCornerShape(12.dp)).background(p.teks.copy(alpha = 0.04f))) {
        var mn = min ?: Float.MAX_VALUE
        var mx = max ?: Float.MIN_VALUE
        if (min == null || max == null) siri.forEach { s -> s.forEach { v -> if (min == null && v < mn) mn = v; if (max == null && v > mx) mx = v } }
        if (mn == Float.MAX_VALUE || mx == Float.MIN_VALUE) return@Canvas
        if (mx - mn < 1e-3f) { mx = mn + 1f }
        siri.forEachIndexed { k, s ->
            if (s.size < 2) return@forEachIndexed
            val path = Path()
            s.forEachIndexed { i, v ->
                val x = 6f + i * (size.width - 12f) / (s.size - 1)
                val y = size.height - 8f - ((v - mn) / (mx - mn)).coerceIn(0f, 1f) * (size.height - 16f)
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            drawPath(path, warna[k % warna.size], style = Stroke(3.dp.toPx(), cap = StrokeCap.Round))
        }
    }
}

@Composable
fun Kv(pasang: List<Pair<String, String>>) {
    pasang.chunked(2).forEach { r ->
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            r.forEach { (k, v) -> Row(Modifier.weight(1f), horizontalArrangement = Arrangement.SpaceBetween) { Sub(k); Teks(v, 14, Tema.pal.teks, true) } }
            if (r.size == 1) Spacer(Modifier.weight(1f))
        }
    }
}

@Composable
fun Kunci() {
    Teks(t("terkunci"), 13, Tema.amaran)
}

@Composable
fun Sahkan(tajuk: String, teks: String, ya: () -> Unit, tidak: () -> Unit) {
    val p = Tema.pal
    AlertDialog(
        onDismissRequest = tidak,
        containerColor = p.kad,
        title = { Text(tajuk, color = p.teks, fontSize = 17.sp) },
        text = { Text(teks, color = p.sub, fontSize = 14.sp) },
        confirmButton = { TextButton(onClick = ya) { Text(t("ya"), color = p.ac) } },
        dismissButton = { TextButton(onClick = tidak) { Text(t("tidak"), color = p.sub) } }
    )
}
