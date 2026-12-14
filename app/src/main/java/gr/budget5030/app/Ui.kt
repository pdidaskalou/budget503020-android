package gr.budget5030.app

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Χρώματα ίδια με τη web εφαρμογή. */
object C {
    val navy = Color(0xFF22305A)
    val ink = Color(0xFF1E2440)
    val ink2 = Color(0xFF5C6482)
    val bg = Color(0xFFF4F5FB)
    val card = Color.White
    val line = Color(0xFFE3E5EF)
    val lav = Color(0xFFC9C3F0)
    val lavSoft = Color(0xFFEEF0FB)
    val needs = Color(0xFF2F6DB5)
    val wants = Color(0xFFE09A00)
    val save = Color(0xFF9A6BE0)
    val income = Color(0xFF00A888)
    val pos = Color(0xFF00875F)
    val neg = Color(0xFFC0392B)
    val green = Color(0xFF2E7D32)
    val yellowBg = Color(0xFFFFF8D6)
    val bgInc = Color(0xFFDDF5EE)
    val bgNeeds = Color(0xFFE3EDF9)
    val bgWants = Color(0xFFFDF0D3)
    val bgSave = Color(0xFFEFE7FB)
    val bgExp = Color(0xFFFFF3D6)
    fun hex(h: String): Color = try { Color(android.graphics.Color.parseColor(h)) } catch (e: Exception) { navy }
    fun bucket(b: String?): Color = when (b) { "needs" -> needs; "wants" -> wants; "save" -> save; "inc" -> income; else -> ink2 }
    fun bucketBg(b: String?): Color = when (b) { "needs" -> bgNeeds; "wants" -> bgWants; "save" -> bgSave; "inc" -> bgInc; else -> lavSoft }
}

val AppColors = lightColorScheme(
    primary = C.navy, onPrimary = Color.White, secondary = C.income, background = C.bg, surface = Color.White,
    onSurface = C.ink, onBackground = C.ink, surfaceVariant = C.lavSoft, outline = C.line, error = C.neg,
)

@Composable
fun BudgetTheme(content: @Composable () -> Unit) = MaterialTheme(colorScheme = AppColors, content = content)

@Composable
fun CardBox(modifier: Modifier = Modifier, bg: Color = C.card, pad: Dp = 14.dp, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier.fillMaxWidth().padding(vertical = 6.dp).clip(RoundedCornerShape(18.dp)).background(bg).padding(pad),
        content = content,
    )
}

@Composable
fun CardTitle(text: String, modifier: Modifier = Modifier, extra: @Composable RowScope.() -> Unit = {}) {
    Row(modifier.fillMaxWidth().padding(bottom = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(text, fontWeight = FontWeight.Bold, color = C.navy, fontSize = 16.sp, modifier = Modifier.weight(1f))
        extra()
    }
}

@Composable
fun Muted(text: String, modifier: Modifier = Modifier, size: Int = 13, align: TextAlign? = null) =
    Text(text, color = C.ink2, fontSize = size.sp, modifier = modifier, textAlign = align)

@Composable
fun Hint(text: String, modifier: Modifier = Modifier, bg: Color = C.lavSoft) {
    Text(text, color = C.ink, fontSize = 13.sp, modifier = modifier.fillMaxWidth().padding(vertical = 4.dp).clip(RoundedCornerShape(12.dp)).background(bg).padding(10.dp))
}

@Composable
fun Chip(text: String, bg: Color = C.lavSoft, fg: Color = C.ink, modifier: Modifier = Modifier) {
    Text(text, color = fg, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis,
        modifier = modifier.clip(RoundedCornerShape(50)).background(bg).padding(horizontal = 8.dp, vertical = 2.dp))
}

@Composable
fun SmallBtn(text: String, filled: Boolean = false, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    val pad = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 4.dp)
    if (filled) Button(onClick, modifier.height(36.dp), enabled = enabled, contentPadding = pad, shape = RoundedCornerShape(12.dp)) { Text(text, fontSize = 13.sp, maxLines = 1) }
    else OutlinedButton(onClick, modifier.height(36.dp), enabled = enabled, contentPadding = pad, shape = RoundedCornerShape(12.dp),
        colors = ButtonDefaults.outlinedButtonColors(containerColor = Color.White, contentColor = C.navy)) { Text(text, fontSize = 13.sp, maxLines = 1) }
}

@Composable
fun SoftBtn(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    TextButton(onClick, modifier.height(34.dp), contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp),
        colors = ButtonDefaults.textButtonColors(containerColor = C.lavSoft, contentColor = C.navy), shape = RoundedCornerShape(12.dp)) { Text(text, fontSize = 13.sp, maxLines = 1) }
}

@Composable
fun IconBtn(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, desc: String = "", tint: Color = C.ink2, enabled: Boolean = true) {
    Box(modifier.size(38.dp).clip(CircleShape).clickable(enabled = enabled, onClickLabel = desc, onClick = onClick), contentAlignment = Alignment.Center) {
        Text(text, color = if (enabled) tint else C.line, fontSize = 15.sp)
    }
}

/** Σημείο-εικονίδιο στα αριστερά μιας γραμμής λίστας. */
@Composable
fun Dot(icon: String, bg: Color) {
    Box(Modifier.size(36.dp).clip(RoundedCornerShape(12.dp)).background(bg), contentAlignment = Alignment.Center) { Text(icon, fontSize = 16.sp) }
}

/** Γραμμή λίστας: εικονίδιο, τίτλος, υπότιτλος, ποσό, (κουμπιά). */
@Composable
fun ListItem(
    icon: String, iconBg: Color, title: String, sub: String, amount: String = "", amountColor: Color = C.ink,
    onClick: (() -> Unit)? = null, blurAmount: Boolean = false, trailing: @Composable RowScope.() -> Unit = {},
) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).let { if (onClick != null) it.clickable(onClick = onClick) else it }.padding(vertical = 7.dp, horizontal = 2.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Dot(icon, iconBg)
        Column(Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, color = C.ink)
            if (sub.isNotEmpty()) Text(sub, color = C.ink2, fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        if (amount.isNotEmpty()) Text(amount, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = amountColor, modifier = if (blurAmount) Modifier.blur(8.dp) else Modifier)
        trailing()
    }
}

@Composable
fun Kpi(label: String, value: String, modifier: Modifier = Modifier, color: Color = C.ink) {
    Column(modifier.clip(RoundedCornerShape(16.dp)).background(Color.White).padding(10.dp)) {
        Text(label, color = C.ink2, fontSize = 11.sp, maxLines = 2)
        Text(value, color = color, fontSize = 16.sp, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun Chips(content: @Composable () -> Unit) {
    FlowRow(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) { content() }
}

@Composable
fun Swatch(color: Color, size: Dp = 12.dp) { Box(Modifier.size(size).clip(CircleShape).background(color)) }

@Composable
fun ProgressBar(fraction: Float, color: Color, over: Boolean = false, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(50)).background(if (over) Color(0xFFFDE7E7) else C.lavSoft)) {
        Box(Modifier.fillMaxWidth(fraction.coerceIn(0f, 1f)).height(8.dp).clip(RoundedCornerShape(50)).background(if (over) C.neg else color))
    }
}

@Composable
fun GroupHeader(text: String) {
    Text(text, color = C.green, fontWeight = FontWeight.Bold, fontSize = 13.sp, modifier = Modifier.padding(top = 10.dp, bottom = 4.dp))
}

@Composable
fun DayHeader(text: String) {
    Text(text, color = C.ink2, fontWeight = FontWeight.Bold, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp, bottom = 2.dp))
}

@Composable
fun Empty(text: String, content: @Composable ColumnScope.() -> Unit = {}) {
    Column(Modifier.fillMaxWidth().padding(18.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Muted(text, align = TextAlign.Center)
        content()
    }
}

@Composable
fun VSpace(h: Int) = Spacer(Modifier.height(h.dp))

@Composable
fun HSpace(w: Int) = Spacer(Modifier.width(w.dp))

/** Πίνακας με στήλες ίσου πλάτους (πρώτη στήλη φαρδύτερη). */
@Composable
fun TableRow(cells: List<String>, bold: Boolean = false, header: Boolean = false, colors: List<Color?> = emptyList(), first: (@Composable RowScope.() -> Unit)? = null, onClick: (() -> Unit)? = null, firstWeight: Float = 1.6f, size: Float = 12f) {
    Row(
        Modifier.fillMaxWidth().let { if (header) it.clip(RoundedCornerShape(8.dp)).background(C.navy) else it }
            .let { if (onClick != null) it.clickable(onClick = onClick) else it }.padding(vertical = 6.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (first != null) Row(Modifier.weight(firstWeight), verticalAlignment = Alignment.CenterVertically, content = first)
        cells.forEachIndexed { i, c ->
            if (first != null || i > 0 || true) {
                val w = if (first == null && i == 0) firstWeight else 1f
                Text(c, Modifier.weight(w), fontSize = if (header) (size - 1).sp else size.sp, fontWeight = if (bold || header) FontWeight.Bold else FontWeight.Normal,
                    color = if (header) Color.White else (colors.getOrNull(i) ?: C.ink), textAlign = if (first == null && i == 0) TextAlign.Start else TextAlign.End, maxLines = 2)
            }
        }
    }
}

@Composable
fun Divider() { Box(Modifier.fillMaxWidth().height(1.dp).background(C.line)) }

@Composable
fun Bordered(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) =
    Column(modifier.fillMaxWidth().border(1.dp, C.line, RoundedCornerShape(12.dp)).padding(8.dp), content = content)
