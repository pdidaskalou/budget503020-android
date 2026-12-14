package gr.budget5030.app

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

class DonutPart(val value: Double, val color: Color, val inner: String, val outer: String, val outerSub: String)

/** Δακτύλιος 50/30/20: ποσοστό μέσα στο κομμάτι, ποσό περιμετρικά, καθαρά έσοδα στο κέντρο. */
@Composable
fun Donut(parts: List<DonutPart>, centerTop: String, centerBottom: String) {
    val total = parts.sumOf { max(0.0, it.value) }
    Canvas(Modifier.fillMaxWidth().aspectRatio(1.35f)) {
        val w = size.width; val h = size.height
        val r = minOf(w * 0.22f, h * 0.34f)
        val c = Offset(w / 2, h / 2)
        val sw = r * 0.38f
        var a0 = -90f
        val paint = android.graphics.Paint().apply { isAntiAlias = true; textAlign = android.graphics.Paint.Align.CENTER }
        if (total <= 0) {
            drawCircle(C.line, r, c, style = Stroke(sw))
        }
        parts.forEach { p ->
            if (p.value <= 0 || total <= 0) return@forEach
            val sweep = (p.value / total * 360).toFloat()
            drawArc(p.color, a0, sweep - 1.2f, false, Offset(c.x - r, c.y - r), Size(2 * r, 2 * r), style = Stroke(sw))
            val mid = Math.toRadians((a0 + sweep / 2).toDouble())
            // ποσοστό μέσα
            paint.color = android.graphics.Color.WHITE; paint.textSize = sw * 0.42f; paint.isFakeBoldText = true
            drawContext.canvas.nativeCanvas.drawText(p.inner, (c.x + r * cos(mid)).toFloat(), (c.y + r * sin(mid) + paint.textSize / 3).toFloat(), paint)
            // ποσό περιμετρικά
            val ro = r + sw / 2 + 10.dp.toPx()
            var ox = (c.x + ro * cos(mid)).toFloat(); val oy = (c.y + ro * sin(mid)).toFloat()
            paint.textAlign = if (cos(mid) > 0.25) android.graphics.Paint.Align.LEFT else if (cos(mid) < -0.25) android.graphics.Paint.Align.RIGHT else android.graphics.Paint.Align.CENTER
            paint.color = android.graphics.Color.parseColor("#1E2440"); paint.textSize = 12.sp.toPx(); paint.isFakeBoldText = true
            // να μη βγαίνει το κείμενο έξω από την κάρτα
            val tw = maxOf(paint.measureText(p.outer), paint.measureText(p.outerSub) * 10f / 12f) + 2.dp.toPx()
            ox = when (paint.textAlign) {
                android.graphics.Paint.Align.LEFT -> minOf(ox, w - tw)
                android.graphics.Paint.Align.RIGHT -> maxOf(ox, tw)
                else -> ox.coerceIn(tw / 2, w - tw / 2)
            }
            val dy = if (sin(mid) > 0.3) paint.textSize else if (sin(mid) < -0.3) -paint.textSize * 0.6f else 0f
            drawContext.canvas.nativeCanvas.drawText(p.outer, ox, oy + dy, paint)
            paint.isFakeBoldText = false; paint.textSize = 10.sp.toPx(); paint.color = android.graphics.Color.parseColor("#5C6482")
            drawContext.canvas.nativeCanvas.drawText(p.outerSub, ox, oy + dy + 12.sp.toPx(), paint)
            paint.textAlign = android.graphics.Paint.Align.CENTER
            a0 += sweep
        }
        paint.textAlign = android.graphics.Paint.Align.CENTER
        paint.color = android.graphics.Color.parseColor("#5C6482"); paint.textSize = 11.sp.toPx(); paint.isFakeBoldText = false
        drawContext.canvas.nativeCanvas.drawText(centerTop, c.x, c.y - 4.dp.toPx(), paint)
        paint.color = android.graphics.Color.parseColor("#22305A"); paint.textSize = 14.sp.toPx(); paint.isFakeBoldText = true
        drawContext.canvas.nativeCanvas.drawText(centerBottom, c.x, c.y + 14.dp.toPx(), paint)
    }
}

class BarSeries(val label: String, val color: Color, val values: List<Double>)

/** Ομαδοποιημένες μπάρες ανά μήνα (Έσοδα / Έξοδα). */
@Composable
fun GroupedBars(series: List<BarSeries>, xLabels: List<String>) {
    val maxV = series.flatMap { it.values }.maxOrNull()?.takeIf { it > 0 } ?: 1.0
    Column {
        Canvas(Modifier.fillMaxWidth().height(170.dp)) {
            val n = xLabels.size
            val gw = size.width / n
            val bw = gw * 0.7f / series.size
            val hh = size.height - 16.dp.toPx()
            for (k in 0..4) { val y = hh * k / 4; drawLine(C.line, Offset(0f, y), Offset(size.width, y), 1f) }
            val paint = android.graphics.Paint().apply { isAntiAlias = true; textAlign = android.graphics.Paint.Align.CENTER; textSize = 9.sp.toPx(); color = android.graphics.Color.parseColor("#5C6482") }
            for (i in 0 until n) {
                series.forEachIndexed { si, s ->
                    val v = s.values.getOrNull(i) ?: 0.0
                    val bh = (v / maxV * hh).toFloat()
                    val x = gw * i + gw * 0.15f + bw * si
                    if (bh > 0) drawRoundRect(s.color, Offset(x, hh - bh), Size(bw - 1.5f, bh), androidx.compose.ui.geometry.CornerRadius(3f, 3f))
                }
                drawContext.canvas.nativeCanvas.drawText(xLabels[i], gw * i + gw / 2, size.height - 2.dp.toPx(), paint)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp), modifier = Modifier.padding(top = 6.dp)) {
            series.forEach { s -> Row(verticalAlignment = Alignment.CenterVertically) { Swatch(s.color); Text(" " + s.label, fontSize = 12.sp, color = C.ink2) } }
        }
    }
}

class HBarRow(val label: String, val value: Double, val color: Color)

/** «Πού πήγαν τα χρήματά μου»: οριζόντιες μπάρες με ποσό και ποσοστό του συνόλου. */
@Composable
fun HBars(app: AppState, rows: List<HBarRow>, total: Double) {
    if (rows.isEmpty()) { Empty(app.t("noSpend")); return }
    val maxV = rows.maxOf { it.value }.takeIf { it > 0 } ?: 1.0
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        rows.forEach { r ->
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(r.label, Modifier.weight(1f), fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(app.fmt.money(r.value), fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    Text("  " + (if (total > 0) app.fmt.nf(r.value / total * 100, 0) + "%" else ""), fontSize = 12.sp, color = C.ink2, modifier = Modifier.width(42.dp))
                }
                Box(Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(50)).background(C.lavSoft)) {
                    Box(Modifier.fillMaxWidth((r.value / maxV).toFloat().coerceIn(0f, 1f)).height(8.dp).clip(RoundedCornerShape(50)).background(r.color))
                }
            }
        }
    }
}
