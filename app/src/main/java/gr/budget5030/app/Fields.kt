package gr.budget5030.app

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

/** Επιλογή σε λίστα: τιμή, κείμενο, (ομάδα), (χρώμα). */
data class Opt(val value: String, val label: String, val group: String? = null, val color: Color? = null)

/**
 * Παράθυρο φόρμας (όπως το modal της web): τίτλος, πεδία, σφάλμα, Διαγραφή / Ακύρωση / Αποθήκευση.
 * onSubmit επιστρέφει μήνυμα σφάλματος ή null για επιτυχία (κλείνει).
 */
@Composable
fun FormDialog(
    app: AppState, title: String, onDismiss: () -> Unit, onSubmit: (() -> String?)?,
    submitLabel: String? = null, onDelete: (() -> Unit)? = null, deleteConfirm: String? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    var err by remember { mutableStateOf<String?>(null) }
    var askDelete by remember { mutableStateOf(false) }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            Modifier.padding(12.dp).widthIn(max = 560.dp).fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(C.card).imePadding(),
        ) {
            Text(title, fontWeight = FontWeight.Bold, fontSize = 18.sp, color = C.navy, modifier = Modifier.padding(start = 18.dp, end = 18.dp, top = 16.dp, bottom = 6.dp))
            Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).padding(horizontal = 18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                content()
                if (err != null) Text(err!!, color = C.neg, fontSize = 13.sp)
            }
            Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                if (onDelete != null) TextButton({ askDelete = true }) { Text("🗑 " + app.t("delete"), color = C.neg) }
                Box(Modifier.weight(1f))
                TextButton(onDismiss) { Text(app.t("cancel")) }
                if (onSubmit != null) Button({ val e = onSubmit(); if (e == null) onDismiss() else err = e }, Modifier.testTag("dlg_submit"), shape = RoundedCornerShape(12.dp)) { Text(submitLabel ?: app.t("save")) }
            }
        }
    }
    if (askDelete) ConfirmDialog(app, deleteConfirm ?: app.t("confirmDelete"), onYes = { askDelete = false; onDelete?.invoke(); onDismiss() }, onNo = { askDelete = false })
}

@Composable
fun ConfirmDialog(app: AppState, text: String, onYes: () -> Unit, onNo: () -> Unit, yes: String? = null, danger: Boolean = true) {
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onNo,
        text = { Text(text, fontSize = 15.sp) },
        confirmButton = { TextButton(onYes) { Text(yes ?: app.t("ok"), color = if (danger) C.neg else C.navy, fontWeight = FontWeight.Bold) } },
        dismissButton = { TextButton(onNo) { Text(app.t("cancel")) } },
    )
}

@Composable
fun InfoDialog(app: AppState, text: String, onClose: () -> Unit) {
    androidx.compose.material3.AlertDialog(onDismissRequest = onClose, text = { Text(text, fontSize = 15.sp) },
        confirmButton = { TextButton(onClose) { Text(app.t("ok")) } })
}

@Composable
fun Field(label: String, value: String, onChange: (String) -> Unit, modifier: Modifier = Modifier, number: Boolean = false, suffix: String? = null,
          placeholder: String? = null, password: Boolean = false, singleLine: Boolean = true, digitsOnly: Boolean = false) {
    OutlinedTextField(
        value = value, onValueChange = onChange, modifier = modifier.fillMaxWidth(), singleLine = singleLine,
        label = { Text(label, maxLines = 1) },
        placeholder = placeholder?.let { { Text(it, color = C.ink2) } },
        suffix = suffix?.let { { Text(it, color = C.ink2) } },
        keyboardOptions = KeyboardOptions(keyboardType = when { digitsOnly -> KeyboardType.NumberPassword; number -> KeyboardType.Decimal; password -> KeyboardType.Password; else -> KeyboardType.Text }),
        visualTransformation = if (password) PasswordVisualTransformation() else VisualTransformation.None,
        shape = RoundedCornerShape(12.dp),
    )
}

/** Πεδίο που ανοίγει επιλογή (ίδια εμφάνιση με τα πεδία κειμένου). */
@Composable
fun ClickField(label: String, text: String, onClick: () -> Unit, modifier: Modifier = Modifier, swatch: Color? = null) {
    Column(modifier.fillMaxWidth()) {
        Text(label, color = C.ink2, fontSize = 12.sp, modifier = Modifier.padding(start = 4.dp, bottom = 2.dp))
        Row(
            Modifier.fillMaxWidth().heightIn(min = 50.dp).clip(RoundedCornerShape(12.dp)).border(1.dp, C.ink2.copy(alpha = .5f), RoundedCornerShape(12.dp))
                .clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (swatch != null) Swatch(swatch, 16.dp)
            Text(text, Modifier.weight(1f), fontSize = 15.sp, color = C.ink)
            Text("▾", color = C.ink2)
        }
    }
}

/** Δική μας λίστα επιλογής σε παράθυρο στη μέση (όπως στη web), με μέγεθος Μικρά/Μεσαία/Μεγάλα. */
@Composable
fun PickField(app: AppState, label: String, options: List<Opt>, value: String?, onPick: (String) -> Unit, modifier: Modifier = Modifier, grid: Boolean = false) {
    var open by remember { mutableStateOf(false) }
    val cur = options.firstOrNull { it.value == value }
    ClickField(label, cur?.label ?: "—", { open = true }, modifier, swatch = cur?.color)
    if (open) PickDialog(app, label, options, value, grid, onDismiss = { open = false }, onPick = { open = false; onPick(it) })
}

@Composable
fun PickDialog(app: AppState, title: String, options: List<Opt>, value: String?, grid: Boolean, onDismiss: () -> Unit, onPick: (String) -> Unit) {
    val size = app.b.settings.str("pickSize").let { if (it in listOf("sm", "md", "lg")) it else "sm" }
    val fs = when (size) { "lg" -> 18; "md" -> 16; else -> 14 }
    val vp = when (size) { "lg" -> 14; "md" -> 11; else -> 8 }
    Dialog(onDismissRequest = onDismiss) {
        Column(Modifier.widthIn(max = 460.dp).fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(C.card).padding(vertical = 10.dp)) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(title, fontWeight = FontWeight.Bold, color = C.navy, fontSize = 16.sp, modifier = Modifier.weight(1f))
                IconBtn("✕", onDismiss, desc = app.t("close"))
            }
            if (grid) {
                LazyVerticalGrid(GridCells.Adaptive(56.dp), Modifier.heightIn(max = 460.dp).padding(8.dp)) {
                    items(options) { o ->
                        Box(Modifier.padding(3.dp).size(52.dp).clip(RoundedCornerShape(12.dp)).background(if (o.value == value) C.lavSoft else Color.Transparent)
                            .border(if (o.value == value) 2.dp else 0.dp, if (o.value == value) C.navy else Color.Transparent, RoundedCornerShape(12.dp))
                            .clickable { onPick(o.value) }, contentAlignment = Alignment.Center) { Text(o.label, fontSize = 24.sp) }
                    }
                }
            } else {
                LazyColumn(Modifier.heightIn(max = 520.dp)) {
                    var lastGroup: String? = null
                    options.forEach { o ->
                        if (o.group != null && o.group != lastGroup) {
                            val g = o.group
                            item { Text(g, color = C.green, fontWeight = FontWeight.Bold, fontSize = (fs - 1).sp, modifier = Modifier.padding(start = 16.dp, top = 8.dp, bottom = 2.dp)) }
                            lastGroup = g
                        }
                        item {
                            Row(Modifier.fillMaxWidth().clickable { onPick(o.value) }.background(if (o.value == value) C.lavSoft else Color.Transparent)
                                .padding(horizontal = 16.dp, vertical = vp.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                if (o.color != null) Swatch(o.color, 18.dp)
                                Text(o.label, Modifier.weight(1f), fontSize = fs.sp, color = C.ink)
                                if (o.value == value) Text("✓", color = C.navy, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Δύο (ή περισσότερα) κουμπιά επιλογής δίπλα-δίπλα. */
@Composable
fun Seg(options: List<Pair<String, String>>, value: String, onPick: (String) -> Unit, colors: Map<String, Color> = emptyMap()) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { (v, l) ->
            val on = v == value
            val col = colors[v] ?: C.navy
            Box(Modifier.weight(1f).heightIn(min = 44.dp).clip(RoundedCornerShape(12.dp)).background(if (on) col.copy(alpha = .14f) else Color.White)
                .border(if (on) 2.dp else 1.dp, if (on) col else C.line, RoundedCornerShape(12.dp)).clickable { onPick(v) }, contentAlignment = Alignment.Center) {
                Text(l, fontWeight = FontWeight.SemiBold, color = if (on) col else C.ink2, textAlign = TextAlign.Center)
            }
        }
    }
}

@Composable
fun CheckRow(text: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().clickable { onChange(!checked) }, verticalAlignment = Alignment.CenterVertically) {
        Checkbox(checked, onChange); Text(text, fontSize = 14.sp)
    }
}

private fun isoToMillis(iso: String?): Long? = try { LocalDate.parse(iso!!.take(10)).atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli() } catch (e: Exception) { null }
private fun millisToIso(ms: Long): String = Instant.ofEpochMilli(ms).atOffset(ZoneOffset.UTC).toLocalDate().toString()

/** Ημερομηνία 'YYYY-MM-DD' (κενό επιτρέπεται αν allowEmpty). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DateField(app: AppState, label: String, value: String, onChange: (String) -> Unit, modifier: Modifier = Modifier, allowEmpty: Boolean = false) {
    var open by remember { mutableStateOf(false) }
    ClickField(label, if (value.isEmpty()) "—" else app.fmt.date(value), { open = true }, modifier)
    if (open) {
        val st = rememberDatePickerState(initialSelectedDateMillis = isoToMillis(value) ?: isoToMillis(gr.budget5030.core.U.today()))
        DatePickerDialog(
            onDismissRequest = { open = false },
            confirmButton = { TextButton({ st.selectedDateMillis?.let { onChange(millisToIso(it)) }; open = false }) { Text(app.t("ok")) } },
            dismissButton = {
                Row {
                    if (allowEmpty) TextButton({ onChange(""); open = false }) { Text(app.t("clear")) }
                    TextButton({ open = false }) { Text(app.t("cancel")) }
                }
            },
        ) { DatePicker(st, showModeToggle = true) }
    }
}

/** Ημερομηνία και ώρα 'YYYY-MM-DDTHH:MM'. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DateTimeField(app: AppState, label: String, value: String, onChange: (String) -> Unit) {
    var openTime by remember { mutableStateOf(false) }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        DateField(app, label, value.take(10), { d -> onChange(d + "T" + value.drop(11).take(5).ifEmpty { "00:00" }) }, Modifier.weight(1.3f))
        ClickField(app.t("time").let { if (it == "time") "⏱" else it }, value.drop(11).take(5).ifEmpty { "00:00" }, { openTime = true }, Modifier.weight(1f))
    }
    if (openTime) {
        val hh = value.drop(11).take(2).toIntOrNull() ?: 0
        val mm = value.drop(14).take(2).toIntOrNull() ?: 0
        val st = rememberTimePickerState(hh, mm, true)
        Dialog(onDismissRequest = { openTime = false }) {
            Column(Modifier.clip(RoundedCornerShape(20.dp)).background(C.card).padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                TimePicker(st)
                Row { TextButton({ openTime = false }) { Text(app.t("cancel")) }; TextButton({ onChange(value.take(10) + "T" + gr.budget5030.core.U.pad(st.hour) + ":" + gr.budget5030.core.U.pad(st.minute)); openTime = false }) { Text(app.t("ok")) } }
            }
        }
    }
}

/** Μήνας 'YYYY-MM' (για προθεσμίες στόχων). */
@Composable
fun MonthField(app: AppState, label: String, value: String, onChange: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    ClickField(label, if (value.isEmpty()) "—" else app.monthLabel(value), { open = true })
    if (open) {
        var y by remember { mutableStateOf(value.take(4).toIntOrNull() ?: gr.budget5030.core.U.thisMonth().take(4).toInt()) }
        Dialog(onDismissRequest = { open = false }) {
            Column(Modifier.clip(RoundedCornerShape(20.dp)).background(C.card).padding(14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconBtn("‹", { y-- }); Text("$y", Modifier.weight(1f), textAlign = TextAlign.Center, fontWeight = FontWeight.Bold); IconBtn("›", { y++ })
                }
                LazyVerticalGrid(GridCells.Fixed(3), Modifier.heightIn(max = 300.dp)) {
                    items((1..12).toList()) { m ->
                        val v = "$y-" + gr.budget5030.core.U.pad(m)
                        Box(Modifier.padding(4.dp).heightIn(min = 44.dp).clip(RoundedCornerShape(10.dp)).background(if (v == value) C.lavSoft else Color.Transparent)
                            .clickable { onChange(v); open = false }, contentAlignment = Alignment.Center) { Text(app.monthName(m, true)) }
                    }
                }
                Row { TextButton({ onChange(""); open = false }) { Text(app.t("clear")) }; Box(Modifier.weight(1f)); TextButton({ open = false }) { Text(app.t("cancel")) } }
            }
        }
    }
}
