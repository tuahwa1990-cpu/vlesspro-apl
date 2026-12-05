package com.netwrt.app

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun Teks(t: String, saiz: Int = 14, warna: Color = Tema.pal.teks, tebal: Boolean = false, mod: Modifier = Modifier, tengah: Boolean = false) {
    Text(t, fontSize = (saiz * Tema.skala / 100f).sp, fontFamily = Tema.fam, color = warna, fontWeight = if (tebal) FontWeight.SemiBold else FontWeight.Normal, modifier = mod,
        textAlign = if (tengah) TextAlign.Center else TextAlign.Start)
}

@Composable
fun Sub(t: String, mod: Modifier = Modifier) = Teks(t, 12, Tema.pal.sub, false, mod)

@Composable
fun Kad(judul: String? = null, mod: Modifier = Modifier, ikon: String? = null, klik: (() -> Unit)? = null, isi: @Composable ColumnScope.() -> Unit) {
    val p = Tema.pal
    val w = if (ikon != null) Tema.warnaIkon(ikon) else p.ac
    val b = RoundedCornerShape(24.dp)
    Box(
        mod.fillMaxWidth().padding(horizontal = 14.dp, vertical = 7.dp).clip(b)
            .then(if (klik != null) Modifier.clickable { klik() } else Modifier)
            .background(Brush.linearGradient(listOf(p.kad, w.copy(alpha = 0.14f).compositeOver(p.kad))), b)
            .border(1.dp, Brush.linearGradient(listOf(w.copy(alpha = 0.6f), p.teks.copy(alpha = 0.05f))), b)
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (judul != null) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (ikon != null) Box(Modifier.size(34.dp).clip(CircleShape).background(Brush.linearGradient(listOf(w, w.copy(alpha = 0.55f)))), contentAlignment = Alignment.Center) { Text(ikon, fontSize = 17.sp) }
                    Teks(judul, 17, p.teks, true)
                }
            }
            isi()
        }
    }
}

@Composable
fun Hero(mod: Modifier = Modifier, isi: @Composable ColumnScope.() -> Unit) {
    val p = Tema.pal
    val b = RoundedCornerShape(28.dp)
    Box(
        mod.fillMaxWidth().padding(horizontal = 14.dp, vertical = 7.dp).clip(b)
            .background(Brush.linearGradient(listOf(p.ac.copy(alpha = 0.55f).compositeOver(p.kad), p.ac2.copy(alpha = 0.45f).compositeOver(p.kad), p.kad)), b)
            .border(1.dp, Brush.linearGradient(listOf(p.ac.copy(alpha = 0.85f), p.ac2.copy(alpha = 0.35f))), b)
    ) { Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) { isi() } }
}

@Composable
fun Jubin(ikon: String, nilai: String, label: String, w: Color, mod: Modifier = Modifier, klik: (() -> Unit)? = null) {
    val b = RoundedCornerShape(18.dp)
    Column(
        mod.clip(b).then(if (klik != null) Modifier.clickable { klik() } else Modifier).background(Brush.verticalGradient(listOf(w.copy(alpha = 0.30f), w.copy(alpha = 0.08f))), b).border(1.dp, w.copy(alpha = 0.4f), b).padding(vertical = 10.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(ikon, fontSize = 18.sp)
        Teks(nilai, 14, Tema.pal.teks, true, tengah = true)
        Teks(label, 10, Tema.pal.sub, tengah = true)
    }
}

@Composable
fun Btn(t: String, aktif: Boolean = true, sekunder: Boolean = false, mod: Modifier = Modifier, klik: () -> Unit) {
    val p = Tema.pal
    val b = RoundedCornerShape(16.dp)
    val a = if (aktif) 1f else 0.4f
    val gaya = if (sekunder) Modifier.background(p.ac.copy(alpha = 0.12f * a), b).border(1.dp, p.ac.copy(alpha = 0.6f * a), b)
    else Modifier.background(Brush.horizontalGradient(listOf(p.ac.copy(alpha = a), p.ac2.copy(alpha = a))), b)
    Box(mod.clip(b).then(gaya).clickable(enabled = aktif) { klik() }.padding(horizontal = 18.dp, vertical = 11.dp), contentAlignment = Alignment.Center) {
        Text(t, fontSize = (14 * Tema.skala / 100f).sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center,
            color = if (sekunder) p.ac.copy(alpha = a) else if (p.cerah) Color.White else Color(0xFF1A1020))
    }
}

@Composable
fun Suis(label: String, nilai: Boolean, bila: (Boolean) -> Unit) {
    val p = Tema.pal
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
        Teks(label, 14, p.teks, false, Modifier.weight(1f))
        Switch(checked = nilai, onCheckedChange = bila, colors = SwitchDefaults.colors(checkedTrackColor = p.ac, checkedThumbColor = Color.White, uncheckedTrackColor = p.teks.copy(alpha = 0.12f), uncheckedThumbColor = p.sub))
    }
}

@Composable
fun Medan(nilai: String, bila: (String) -> Unit, label: String, mod: Modifier = Modifier, kata: Boolean = false, nombor: Boolean = false, satu: Boolean = true) {
    val p = Tema.pal
    OutlinedTextField(
        value = nilai, onValueChange = bila, label = { Text(label, fontSize = 12.sp) }, singleLine = satu, modifier = mod.fillMaxWidth(),
        visualTransformation = if (kata) PasswordVisualTransformation() else VisualTransformation.None,
        keyboardOptions = KeyboardOptions(keyboardType = if (kata) KeyboardType.Password else if (nombor) KeyboardType.Number else KeyboardType.Text),
        shape = RoundedCornerShape(16.dp),
        colors = OutlinedTextFieldDefaults.colors(focusedTextColor = p.teks, unfocusedTextColor = p.teks, focusedBorderColor = p.ac, unfocusedBorderColor = p.teks.copy(alpha = 0.22f),
            focusedLabelColor = p.ac, unfocusedLabelColor = p.sub, cursorColor = p.ac, focusedContainerColor = p.teks.copy(alpha = 0.04f), unfocusedContainerColor = p.teks.copy(alpha = 0.03f))
    )
}

@Composable
fun Mesej(t: String, jenis: Int = 0) {
    if (t.isBlank()) return
    val w = when (jenis) { 1 -> Tema.ok; 2 -> Tema.buruk; 3 -> Tema.amaran; else -> Tema.pal.sub }
    val b = RoundedCornerShape(12.dp)
    Box(Modifier.fillMaxWidth().clip(b).background(w.copy(alpha = 0.13f), b).padding(10.dp)) { Teks(t, 13, w) }
}

@Composable
fun Baris(a: String, b: String, warna: Color = Tema.pal.teks) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Sub(a, Modifier.weight(1f))
        Teks(b, 14, warna, true)
    }
}

@Composable
fun Cip(t: String, warna: Color, titik: Boolean = true, klik: (() -> Unit)? = null) {
    val b = RoundedCornerShape(50)
    Row(
        Modifier.clip(b).background(warna.copy(alpha = 0.18f), b).border(1.dp, warna.copy(alpha = 0.4f), b)
            .then(if (klik != null) Modifier.clickable { klik() } else Modifier).padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (titik) { Box(Modifier.size(8.dp).clip(CircleShape).background(warna)); Spacer(Modifier.size(7.dp)) }
        Teks(t, 12, Tema.pal.teks, true)
    }
}

@Composable
fun Pilih(t: String, aktif: Boolean, klik: () -> Unit) {
    val p = Tema.pal
    val b = RoundedCornerShape(14.dp)
    val gaya = if (aktif) Modifier.background(Brush.horizontalGradient(listOf(p.ac, p.ac2)), b) else Modifier.background(p.teks.copy(alpha = 0.07f), b).border(1.dp, p.teks.copy(alpha = 0.12f), b)
    Box(Modifier.clip(b).then(gaya).clickable { klik() }.padding(horizontal = 13.dp, vertical = 8.dp)) {
        Teks(t, 13, if (aktif) (if (p.cerah) Color.White else Color(0xFF1A1020)) else p.teks, aktif)
    }
}

@Composable
fun Bar(pct: Float, panas: Boolean = false) {
    val p = Tema.pal
    val b = RoundedCornerShape(50)
    Box(Modifier.fillMaxWidth().height(10.dp).clip(b).background(p.teks.copy(alpha = 0.1f))) {
        Box(Modifier.fillMaxWidth(pct.coerceIn(0.02f, 1f)).height(10.dp).clip(b).background(
            Brush.horizontalGradient(if (panas) listOf(Tema.amaran, Tema.buruk) else listOf(p.ac, p.ac2))))
    }
}

@Composable
fun Gelang(pct: Float, tengah: String, bawah: String, warna: Color, saiz: Int = 150) {
    val p = Tema.pal
    Box(Modifier.size(saiz.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val w = (saiz * 0.09f).coerceIn(8f, 14f).dp.toPx()
            val tl = Offset(w, w); val sz = Size(size.width - 2 * w, size.height - 2 * w)
            drawArc(p.teks.copy(alpha = 0.1f), 135f, 270f, false, topLeft = tl, size = sz, style = Stroke(w, cap = StrokeCap.Round))
            drawArc(warna.copy(alpha = 0.22f), 135f, 270f * pct.coerceIn(0f, 1f), false, topLeft = tl, size = sz, style = Stroke(w + 10.dp.toPx(), cap = StrokeCap.Round))
            drawArc(warna, 135f, 270f * pct.coerceIn(0f, 1f), false, topLeft = tl, size = sz, style = Stroke(w, cap = StrokeCap.Round))
        }
        Column(Modifier.padding((saiz * 0.2f).dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Teks(tengah, (saiz * 0.24f).toInt().coerceIn(16, 30), p.teks, true, tengah = true)
            Teks(bawah, if (saiz < 130) 10 else 12, p.sub, false, tengah = true)
        }
    }
}

/** Graf garis dengan isian gradien. Skala dikongsi antara siri. */
@Composable
fun Garis(siri: List<List<Float>>, warna: List<Color>, tinggi: Int = 110, min: Float? = null, max: Float? = null) {
    val p = Tema.pal
    Canvas(Modifier.fillMaxWidth().height(tinggi.dp).clip(RoundedCornerShape(14.dp)).background(p.teks.copy(alpha = 0.05f))) {
        var mn = min ?: Float.MAX_VALUE
        var mx = max ?: Float.MIN_VALUE
        if (min == null || max == null) siri.forEach { s -> s.forEach { v -> if (min == null && v < mn) mn = v; if (max == null && v > mx) mx = v } }
        if (mn == Float.MAX_VALUE || mx == Float.MIN_VALUE) return@Canvas
        if (mx - mn < 1e-3f) { mx = mn + 1f }
        siri.forEachIndexed { k, s ->
            if (s.size < 2) return@forEachIndexed
            val c = warna[k % warna.size]
            val pts = s.mapIndexed { i, v -> Offset(6f + i * (size.width - 12f) / (s.size - 1), size.height - 8f - ((v - mn) / (mx - mn)).coerceIn(0f, 1f) * (size.height - 16f)) }
            val line = Path()
            pts.forEachIndexed { i, o -> if (i == 0) line.moveTo(o.x, o.y) else line.lineTo(o.x, o.y) }
            val area = Path()
            area.addPath(line)
            area.lineTo(pts.last().x, size.height); area.lineTo(pts.first().x, size.height); area.close()
            drawPath(area, Brush.verticalGradient(listOf(c.copy(alpha = 0.35f), Color.Transparent)))
            drawPath(line, c, style = Stroke(3.dp.toPx(), cap = StrokeCap.Round))
        }
    }
}

@Composable
fun Kv(pasang: List<Pair<String, String>>) {
    val p = Tema.pal
    pasang.chunked(2).forEach { r ->
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            r.forEach { (k, v) ->
                Column(Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).background(p.teks.copy(alpha = 0.06f)).padding(horizontal = 12.dp, vertical = 8.dp)) {
                    Sub(k); Teks(v, 16, p.ac, true)
                }
            }
            if (r.size == 1) Spacer(Modifier.weight(1f))
        }
    }
}

@Composable
fun Kunci() {
    Mesej("🔒 " + t("terkunci"), 3)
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
