package gr.budget5030.app

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import gr.budget5030.core.Budget
import gr.budget5030.core.JV.Obj
import gr.budget5030.core.U

/** Ποσό που θολώνει στην «Απόκρυψη ποσών» (σε παλιά Android, πριν το 12, γίνεται ••••). */
@Composable
fun SecretText(text: String, hidden: Boolean, color: Color = C.ink, size: Int = 14, bold: Boolean = true, modifier: Modifier = Modifier) {
    val shown = if (hidden && Build.VERSION.SDK_INT < Build.VERSION_CODES.S) "••••••" else text
    Text(shown, color = color, fontSize = size.sp, fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal, maxLines = 1,
        modifier = if (hidden && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) modifier.blur(9.dp) else modifier)
}

/**
 * Λίστα που αλλάζει σειρά με σύρσιμο από τη λαβή ⠿ (με το δάχτυλο).
 * Για προσβασιμότητα: ενέργειες «Μετακίνηση πάνω/κάτω» στη λαβή.
 */
@Composable
fun ReorderColumn(app: AppState, ids: List<String>, enabled: Boolean, onOrder: (List<String>) -> Unit, item: @Composable (id: String, handle: @Composable () -> Unit) -> Unit) {
    val order = remember(ids) { mutableStateListOf<String>().also { it.addAll(ids) } }
    val heights = remember { mutableStateMapOf<String, Float>() }
    var dragging by remember { mutableStateOf<String?>(null) }
    var offset by remember { mutableFloatStateOf(0f) }
    Column {
        order.toList().forEach { id ->
            val isDrag = dragging == id
            Box(Modifier.zIndex(if (isDrag) 1f else 0f).graphicsLayer { translationY = if (isDrag) offset else 0f; scaleX = if (isDrag) 1.02f else 1f; scaleY = if (isDrag) 1.02f else 1f; shadowElevation = if (isDrag) 16f else 0f }
                .onGloballyPositioned { heights[id] = it.size.height.toFloat() }) {
                item(id) {
                    if (enabled) {
                        val idx = order.indexOf(id)
                        Box(Modifier.size(40.dp).clip(RoundedCornerShape(10.dp))
                            .semantics {
                                customActions = listOf(
                                    CustomAccessibilityAction(app.t("moveUp")) { if (idx > 0) { order.removeAt(idx); order.add(idx - 1, id); onOrder(order.toList()) }; true },
                                    CustomAccessibilityAction(app.t("moveDown")) { if (idx < order.size - 1) { order.removeAt(idx); order.add(idx + 1, id); onOrder(order.toList()) }; true },
                                )
                            }
                            .pointerInput(id) {
                                detectDragGestures(
                                    onDragStart = { dragging = id; offset = 0f },
                                    onDragEnd = { dragging = null; offset = 0f; if (order.toList() != ids) onOrder(order.toList()) },
                                    onDragCancel = { dragging = null; offset = 0f },
                                    onDrag = { change, amount ->
                                        change.consume()
                                        offset += amount.y
                                        val i = order.indexOf(id)
                                        val next = order.getOrNull(i + 1)
                                        val prev = order.getOrNull(i - 1)
                                        if (next != null && offset > (heights[next] ?: 200f) / 2) {
                                            offset -= heights[next] ?: 0f; order.removeAt(i); order.add(i + 1, id)
                                        } else if (prev != null && offset < -(heights[prev] ?: 200f) / 2) {
                                            offset += heights[prev] ?: 0f; order.removeAt(i); order.add(i - 1, id)
                                        }
                                    },
                                )
                            }, contentAlignment = Alignment.Center) { Text("⠿", fontSize = 20.sp, color = C.ink2) }
                    }
                }
            }
        }
    }
}

/** Κάρτα λογαριασμού/αυτοκινήτου με χρώμα (ή αυτόματο: λευκή, ή σκούρα για «Οφειλή»). */
@Composable
fun TintCard(colorKey: String?, dark: Boolean, selected: Boolean, onClick: () -> Unit, content: @Composable (fg: Color, muted: Color) -> Unit) {
    val hx = Budget.colorHex(colorKey)
    val bg = if (hx.isNotEmpty()) C.hex(hx) else if (dark) C.navy else Color.White
    val fg = if (hx.isNotEmpty() || dark) Color.White else C.ink
    val muted = if (hx.isNotEmpty() || dark) Color.White.copy(alpha = .9f) else C.ink2
    Column(Modifier.fillMaxWidth().padding(vertical = 5.dp).clip(RoundedCornerShape(18.dp)).background(bg)
        .border(if (selected) 3.dp else 0.dp, if (selected) C.lav else Color.Transparent, RoundedCornerShape(18.dp))
        .clickable(onClick = onClick).padding(12.dp)) { content(fg, muted) }
}

// ================================================================== Λογαριασμοί
@Composable
fun AccountsScreen(app: AppState, onExport: () -> Unit, onImport: () -> Unit) {
    val b = app.b; val f = app.fmt
    val accs = b.list("accounts")
    if (app.accId != null && accs.none { it.str("id") == app.accId }) app.accId = null
    if (app.accId == null && accs.isNotEmpty()) app.accId = accs[0].str("id")
    val hide = app.blurNums

    TopBar(app, app.t("accounts"))
    Chips {
        SmallBtn("+ " + app.t("newAccount"), true, { app.open { AccountForm(app, null) } })
        SmallBtn(if (hide) "👁 " + app.t("blurShortOff") else "🙈 " + app.t("blurShort"), filled = hide, onClick = { app.toggleBlur() })
        SmallBtn("📤 " + app.t("exportXlsx"), onClick = onExport)
        SmallBtn("📥 " + app.t("importXlsx"), onClick = onImport)
    }
    if (accs.isEmpty()) { CardBox { Empty(app.t("noAccounts")) { SmallBtn("+ " + app.t("newAccount"), true, { app.open { AccountForm(app, null) } }) } }; return }

    ReorderColumn(app, accs.map { it.str("id") }, accs.size > 1, { ids -> if (b.applyOrder("accounts", ids)) { app.commit(); app.show(app.t("orderSaved")) } }) { id, handle ->
        val a = b.findById("accounts", id) ?: return@ReorderColumn
        val bal = b.accountBalance(a)
        val isCard = b.isDebtAcc(a)
        TintCard(a.str("color"), isCard, app.accId == id, { app.accId = id }) { fg, muted ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(b.typeLabel(b.accTypeOf(a)).uppercase(), color = muted, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                handle()
                IconBtn("🗑", { app.open { DeleteAccountConfirm(app, a) { app.close() } } }, desc = app.t("deleteAccount"), tint = muted)
            }
            Text(a.str("name"), color = fg, fontWeight = FontWeight.Bold, fontSize = 17.sp)
            if (isCard) {
                Text(app.t("owed"), color = muted, fontSize = 12.sp)
                SecretText(f.money(maxOf(0.0, -bal)), hide, fg, 22)
                if (bal > 0) Row { Text(app.t("balance") + ": ", color = muted, fontSize = 12.sp); SecretText(f.money(bal), hide, fg, 12, false) }
                if (a.num("limit") > 0) Row { Text(app.t("available") + ": ", color = muted, fontSize = 12.sp); SecretText(f.money(a.num("limit") + bal), hide, muted, 12, false) }
            } else {
                Text(app.t("balance"), color = muted, fontSize = 12.sp)
                SecretText(f.money(bal), hide, if (bal < 0 && fg == C.ink) C.neg else fg, 22)
            }
        }
    }

    val acc = accs.firstOrNull { it.str("id") == app.accId } ?: return
    CardBox {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(acc.str("name"), fontWeight = FontWeight.Bold, color = C.navy, fontSize = 16.sp, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            IconBtn("✎", { app.open { AccountForm(app, acc) } }, desc = app.t("editAccount"))
        }
        Chips {
            SoftBtn("+ " + app.t("newMove"), { app.open { MoveForm(app, null) } })
            SoftBtn("⇄ " + app.t("transferShort"), { if (accs.size < 2) app.show(app.t("err_need_two")) else app.open { TransferForm(app, null) } })
            SmallBtn("🔍", filled = app.searchAccounts || app.qAccounts.isNotEmpty(), onClick = { if (app.searchAccounts || app.qAccounts.isNotEmpty()) { app.searchAccounts = false; app.qAccounts = "" } else app.searchAccounts = true })
        }
        if (app.searchAccounts || app.qAccounts.isNotEmpty()) SearchBox(app, app.qAccounts, app.t("searchAccPh"), { app.qAccounts = it }, { app.searchAccounts = false; app.qAccounts = "" })
        val aq = app.qAccounts.trim()
        val mvs = b.accountMoves(acc.str("id"))
        var bal = acc.num("opening")
        var fC = 0.0; var fD = 0.0; var fN = 0
        class L(val mv: Obj, val bal: Double, val tag: String, val tagBg: Color)
        val lines = mvs.mapNotNull { mv ->
            bal = U.round2(bal + mv.num("credit") - mv.num("debit"))
            val (tag, tagBg) = when {
                mv.bool("transferId") -> {
                    val other = b.list("moves").firstOrNull { it.str("transferId") == mv.str("transferId") && it !== mv }
                    "⇄ " + (other?.let { b.accName(it.str("accountId")) } ?: app.t("transferShort")) to C.lavSoft
                }
                mv.str("categoryId") == "income" -> app.t("income") to C.bgInc
                mv.str("categoryId").isNotEmpty() -> b.catById(mv.str("categoryId")).let { c -> b.catName(c) to C.bucketBg(b.catBucket(c)) }
                else -> "" to C.lavSoft
            }
            if (aq.isNotEmpty() && !U.searchMatch(aq, listOf(mv.str("desc"), tag, f.date(mv.str("date"))) + (if (mv.num("credit") != 0.0) amountTexts(f, mv.num("credit")) else emptyList()) + (if (mv.num("debit") != 0.0) amountTexts(f, mv.num("debit")) else emptyList()))) return@mapNotNull null
            if (aq.isNotEmpty()) { fN++; fC += mv.num("credit"); fD += mv.num("debit") }
            L(mv, bal, tag, tagBg)
        }.asReversed()
        if (aq.isNotEmpty()) Hint(app.t("found", mapOf("n" to fN)) + (if (fC != 0.0) " · " + app.t("credit") + " " + f.money(U.round2(fC)) else "") + (if (fD != 0.0) " · " + app.t("debit") + " " + f.money(U.round2(fD)) else ""))
        Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
            Muted(app.t("reason"), Modifier.weight(1f), 11)
            Muted(app.t("credit") + " / " + app.t("debit") + " · " + app.t("balance") + " (" + f.curSymbol() + ")", size = 11)
        }
        Divider()
        lines.forEach { l ->
            val mv = l.mv
            Row(Modifier.fillMaxWidth().clickable { app.open { if (mv.bool("transferId")) TransferForm(app, mv) else MoveForm(app, mv) } }.padding(vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Column(Modifier.weight(1f)) {
                    Muted(f.date(mv.str("date")), size = 11)
                    Text(mv.str("desc"), fontSize = 13.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    if (l.tag.isNotEmpty()) Chip(l.tag, l.tagBg)
                }
                Column(horizontalAlignment = Alignment.End) {
                    if (mv.num("credit") != 0.0) SecretText("+" + f.nf(mv.num("credit"), 2), hide, C.pos, 14)
                    if (mv.num("debit") != 0.0) SecretText("−" + f.nf(mv.num("debit"), 2), hide, C.neg, 14)
                    SecretText(f.nf(l.bal, 2), hide, C.ink2, 12, false)
                }
                IconBtn("🗑", { confirmDeleteRow(app, "move", mv.str("id")) }, desc = app.t("delete"))
            }
            Divider()
        }
        if (aq.isEmpty()) Row(Modifier.fillMaxWidth().padding(vertical = 7.dp)) {
            Column(Modifier.weight(1f)) { Muted(f.date(acc.str("openingDate")), size = 11); Muted(app.t("opening")) }
            SecretText(f.nf(acc.num("opening"), 2), hide, C.ink2, 12, false)
            HSpace(44)
        }
        if (mvs.isEmpty()) Empty(app.t("noMoves")) else if (aq.isNotEmpty() && fN == 0) Empty(app.t("noResults"))
    }
}

// ================================================================== MyCars
@Composable
fun CarsScreen(app: AppState, onExport: () -> Unit, onImport: () -> Unit) {
    val b = app.b; val f = app.fmt
    val cars = b.list("cars")
    TopBar(app, app.t("nav_cars"))
    if (cars.isEmpty()) {
        Chips { SmallBtn("+ " + app.t("newCar"), true, { app.open { CarForm(app, null) } }); SmallBtn("📤 " + app.t("exportXlsx"), onClick = onExport); SmallBtn("📥 " + app.t("importXlsx"), onClick = onImport) }
        CardBox { Empty(app.t("noCars")) { SmallBtn("+ " + app.t("newCar"), true, { app.open { CarForm(app, null) } }) } }
        return
    }
    if (app.carId == null) app.carId = b.defaultCarId()
    if (app.carId != "all" && b.carById(app.carId) == null) app.carId = b.defaultCarId()
    val years = b.list("fuel").map { it.str("datetime").take(4) }.filter { it.isNotEmpty() }.distinct().sortedDescending()
    val pf = b.carPeriodFilter(app.carPeriod)
    val shown = if (app.carId == "all") cars else cars.filter { it.str("id") == app.carId }

    Chips { SmallBtn("+ " + app.t("newCar"), onClick = { app.open { CarForm(app, null) } }); SmallBtn("📤 " + app.t("exportXlsx"), onClick = onExport); SmallBtn("📥 " + app.t("importXlsx"), onClick = onImport) }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        PickField(app, app.t("car"), listOf(Opt("all", app.t("allCars"))) + cars.map { Opt(it.str("id"), it.str("name")) }, app.carId, { app.carId = it }, Modifier.weight(1f))
        PickField(app, app.t("period"), listOf(Opt("last12", app.t("last12")), Opt("all", app.t("allTime"))) + years.map { Opt(it, it) }, app.carPeriod, { app.carPeriod = it }, Modifier.weight(1f))
    }

    ReorderColumn(app, shown.map { it.str("id") }, shown.size > 1, { ids -> if (b.applyOrder("cars", ids)) { app.commit(); app.show(app.t("orderSaved")) } }) { id, handle ->
        val c = b.carById(id) ?: return@ReorderColumn
        val st = b.carStats(id, pf)
        TintCard(c.str("color"), false, false, { app.open { CarForm(app, c) } }) { fg, muted ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("🚗 " + app.t("car").uppercase() + if (b.settings.str("defaultCar") == id) " · ★" else "", color = muted, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                handle()
                IconBtn("🗑", { app.open { CarForm(app, c) } }, desc = app.t("deleteCar"), tint = muted)
            }
            Text(c.str("name"), color = fg, fontWeight = FontWeight.Bold, fontSize = 17.sp)
            Text(app.t("currentOdo") + ": " + f.nf(st.odo, 0) + " km", color = fg, fontSize = 13.sp)
            Text(app.t("avgConsumption") + ": " + (st.avg?.let { f.nf(it, 2) + " L/100km" } ?: "—"), color = fg, fontSize = 13.sp)
            Text(app.t("totalKm") + ": " + f.nf(st.dist, 0) + " km · " + app.t("totalLiters") + ": " + f.nf(st.liters, 2) + " L", color = fg, fontSize = 13.sp)
            Text(app.t("totalCost") + ": " + f.money(st.cost), color = fg, fontSize = 13.sp)
        }
    }

    class E(val r: Budget.CarRow, val car: Obj, val avg: Double?)
    var entries = shown.flatMap { c -> val avg = b.carStats(c.str("id")).avgAll; b.carEntries(c.str("id")).map { E(it, c, avg) } }
    if (pf != null) entries = entries.filter { pf(it.r.f) }
    entries = entries.sortedByDescending { it.r.f.str("datetime") }
    Muted("${entries.size} " + app.t("records"), size = 12)
    if (entries.isEmpty()) CardBox { Empty(app.t("noFuel")) { SmallBtn("+ " + app.t("refuel"), true, { app.open { FuelForm(app, null) } }) } }
    entries.forEach { e ->
        val fu = e.r.f
        var arrow = ""; var col = C.ink
        if (e.r.cons != null && e.avg != null) {
            if (e.r.cons > e.avg + 0.005) { arrow = " ↑"; col = C.neg } else if (e.r.cons < e.avg - 0.005) { arrow = " ↓"; col = C.pos }
        }
        Column(Modifier.fillMaxWidth().padding(vertical = 4.dp).clip(RoundedCornerShape(16.dp)).background(Color.White).clickable { app.open { FuelForm(app, fu) } }.padding(12.dp)) {
            Row { Text("⛽ " + app.t("refuel"), Modifier.weight(1f), fontWeight = FontWeight.Bold, color = C.navy); Muted(f.dateTime(fu.str("datetime")), size = 12) }
            Row { Text(e.car.str("name"), Modifier.weight(1f), fontSize = 13.sp); Text(f.nf(e.r.dist, 0) + " / " + f.nf(fu.num("odo"), 0) + " km", fontSize = 13.sp) }
            Row { Muted(f.nf(fu.num("liters"), 2) + " L", Modifier.weight(1f)); Muted(f.nf(fu.num("price"), 3) + " " + f.curSymbol() + "/L") }
            Row { Text(e.r.cons?.let { f.nf(it, 2) + " L/100km" + arrow } ?: "—", Modifier.weight(1f), color = col, fontWeight = FontWeight.Bold, fontSize = 14.sp); Text(f.money(fu.num("cost")), fontWeight = FontWeight.Bold) }
            if (fu.str("note").isNotEmpty()) Muted(fu.str("note"), size = 12)
        }
    }
}
