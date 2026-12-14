package gr.budget5030.app

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import gr.budget5030.core.Budget
import gr.budget5030.core.Budget.Companion.BUCKETS
import gr.budget5030.core.JV.Obj
import gr.budget5030.core.U

// ================================================================== κοινά
@Composable
fun TopBar(app: AppState, title: String, extra: @Composable () -> Unit = {}) {
    Row(Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, fontSize = 22.sp, fontWeight = FontWeight.Bold, color = C.navy, modifier = Modifier.weight(1f))
        if (app.saving) Muted(app.t("saving"), size = 11)
    }
    extra()
}

/** «‹ Δεκ26 ›» και διακόπτης Μήνας / Έτος, σε μία σειρά. */
@Composable
fun MonthNav(app: AppState) {
    val lbl = if (app.periodYear) app.t("wholeYear") + " " + app.month.take(4) else app.monthName(app.month.substring(5, 7).toInt(), true) + app.month.substring(2, 4)
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.clip(RoundedCornerShape(14.dp)).background(Color.White), verticalAlignment = Alignment.CenterVertically) {
            IconBtn("‹", { app.month = U.monthAdd(app.month, if (app.periodYear) -12 else -1) }, desc = "‹")
            Text(lbl, fontWeight = FontWeight.Bold, color = C.navy, fontSize = 15.sp)
            IconBtn("›", { app.month = U.monthAdd(app.month, if (app.periodYear) 12 else 1) }, desc = "›")
        }
        Box(Modifier.weight(1f)) {
            Seg(listOf("m" to app.t("periodMonth"), "y" to app.t("periodYear")), if (app.periodYear) "y" else "m", { app.periodYear = it == "y" })
        }
    }
}

@Composable
fun CatChip(app: AppState, c: Obj?) {
    if (c == null) return
    val bk = app.b.catBucket(c)
    Chip(app.t("g_" + c.str("group")), C.bucketBg(bk), C.bucket(bk))
}

// ================================================================== Πίνακας
@Composable
fun DashboardScreen(app: AppState) {
    val b = app.b; val f = app.fmt
    val months = app.periodMonths()
    val sm = b.periodSummary(months)
    val sp = BUCKETS.associateWith { b.splitOf(it) }
    val expTotal = U.round2(sm.expenses.filter { it.expected }.sumOf { it.amount })
    val budget = BUCKETS.associateWith { U.round2(sm.income * sp[it]!! / 100) }

    TopBar(app, app.t("nav_dashboard")) { MonthNav(app) }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Kpi(app.t("netIncome"), f.money(sm.income), Modifier.weight(1f))
        Kpi(app.t("b_needs") + " + " + app.t("b_wants"), f.money(sm.byBucket["needs"]!! + sm.byBucket["wants"]!!), Modifier.weight(1f))
    }
    VSpace(8)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Kpi(app.t("b_save_long"), f.money(sm.byBucket["save"]!!), Modifier.weight(1f))
        Kpi(app.t("unallocated"), f.money(sm.left), Modifier.weight(1f), if (sm.left < 0) C.neg else C.ink)
    }

    // έσοδα
    CardBox(bg = Color(0xFFFFFBEA)) {
        CardTitle(app.t("income")) {
            SoftBtn("+ " + app.t("recurring"), { app.open { SourceForm(app, null) } })
            SoftBtn("+ " + app.t("addIncome"), { app.open { EntryForm(app, null, "income") } })
        }
        Text(f.money(sm.income), fontSize = 26.sp, fontWeight = FontWeight.Bold, color = C.navy)
        if (sm.incomeItems.isEmpty()) Muted(app.t("noIncome"))
        sm.incomeItems.forEach { it0 ->
            val sub = when (it0.kind) {
                "recurring" -> it0.freq + " · " + (if (it0.count > 1) "${it0.count} " + app.t("times") else f.date(it0.date))
                "move" -> app.t("fromAccount") + " · " + f.date(it0.date)
                else -> f.date(it0.date)
            }
            ListItem("💶", C.bgInc, it0.label, sub, f.money(it0.amount), onClick = when (it0.kind) {
                "entry" -> ({ b.findById("transactions", it0.ref)?.let { tr -> app.open { EntryForm(app, tr) } } })
                "recurring" -> ({ b.findById("incomeSources", it0.ref)?.let { s -> app.open { SourceForm(app, s) } } })
                else -> null
            })
        }
        if (b.list("incomeSources").isEmpty()) Hint(app.t("setupIncome"), bg = C.yellowBg)
    }

    // δακτύλιος
    CardBox {
        CardTitle(Budget.BUCKETS.joinToString("/") { f.nf(sp[it]!!, 0) })
        Donut(BUCKETS.map { bk -> DonutPart(sp[bk]!!, C.bucket(bk), f.pct(sp[bk]!!), f.money(budget[bk]!!), app.t("b_$bk")) }, app.t("netIncome"), f.money(sm.income))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            BUCKETS.forEach { bk -> Row(verticalAlignment = Alignment.CenterVertically) { Swatch(C.bucket(bk)); Text(" " + app.t("b_$bk") + " " + f.pct(sp[bk]!!), fontSize = 12.sp) } }
        }
    }

    // κανόνας
    CardBox {
        CardTitle(app.t("rule") + " " + BUCKETS.joinToString("/") { f.nf(sp[it]!!, 0) } + " · " + app.periodLabel() + " (" + f.curSymbol() + ")")
        TableRow(listOf(app.t("category"), "%", app.t("budgeted"), app.t("spent"), app.t("left")), header = true)
        BUCKETS.forEach { bk ->
            val spent = sm.byBucket[bk]!!; val bu = budget[bk]!!; val rest = U.round2(bu - spent)
            val over = spent > bu && bk != "save"
            Column(Modifier.padding(vertical = 2.dp)) {
                TableRow(listOf(f.pct(sp[bk]!!), f.amt2(bu), f.amt2(spent), f.amt2(rest)), colors = listOf(null, null, null, if (rest < 0 && bk != "save") C.neg else null), first = {
                    Swatch(C.bucket(bk)); Text(" " + app.t("b_$bk"), fontWeight = FontWeight.Bold, fontSize = 12.sp)
                })
                ProgressBar(if (bu > 0) (spent / bu).toFloat() else if (spent > 0) 1f else 0f, C.bucket(bk), over, Modifier.padding(horizontal = 4.dp))
            }
        }
        Divider()
        TableRow(listOf(app.t("total"), f.pct(sp.values.sum()), f.amt2(sm.income), f.amt2(sm.out), f.amt2(sm.left)), bold = true, colors = listOf(null, null, null, null, if (sm.left < 0) C.neg else null))
        Muted(app.t("b_save") + " = " + app.t("b_save_long").lowercase() + if (expTotal != 0.0) " · ⏳ " + app.t("inclExpected", mapOf("amt" to f.money(expTotal))) else "", size = 12)
    }

    // πού πήγαν
    CardBox {
        CardTitle(app.t("whereMoney") + " · " + app.periodLabel())
        val where = sm.byCat.map { (id, v) -> val c = b.catById(id); HBarRow(b.catName(c), U.round2(v), if (c != null) C.bucket(b.catBucket(c)) else C.ink2) }
            .filter { it.value > 0 }.sortedByDescending { it.value }
        HBars(app, where, sm.out)
    }

    // πραγματικά vs προϋπολογισμένα
    CardBox {
        CardTitle(app.t("planVsActual") + " · " + app.periodLabel() + " (" + f.curSymbol() + ")")
        val rows = b.catsInGroupOrder().filter { it.num("planned") > 0 || sm.byCat.containsKey(it.str("id")) }
        if (rows.isEmpty()) Empty(app.t("noSpend")) else {
            TableRow(listOf(app.t("category"), app.t("planned"), app.t("actual"), app.t("diff")), header = true)
            rows.forEach { c ->
                val pl = U.round2(c.num("planned") * months.size); val ac = U.round2(sm.byCat[c.str("id")] ?: 0.0); val d = U.round2(pl - ac)
                TableRow(listOf(if (pl != 0.0) f.amt2(pl) else "—", f.amt2(ac), if (pl != 0.0) f.amt2(d) else "—"), colors = listOf(null, null, if (pl != 0.0 && d < 0) C.neg else null), first = {
                    Column { Text(b.catName(c), fontSize = 12.sp); CatChip(app, c) }
                })
            }
        }
        if (b.cats().none { it.num("planned") > 0 }) Muted(app.t("noPlanned"), size = 12)
    }
}

// ================================================================== Καταχωρίσεις
private class Row0(val date: String, val amount: Double, val cat: Obj?, val kind: String, val label: String, val sub: String, val act: String, val id: String, val bucket: String?, val badge: String? = null)

@Composable
fun EntriesScreen(app: AppState, onExport: () -> Unit, onImport: () -> Unit) {
    val b = app.b; val f = app.fmt
    val q = app.qEntries.trim()
    fun inScope(d: String?) = if (q.isNotEmpty()) !d.isNullOrEmpty() else app.inPeriod(d)
    val rows = mutableListOf<Row0>()
    b.list("transactions").forEach { tr ->
        if (inScope(tr.str("date"))) {
            val c = if (tr.str("type") == "expense") b.catById(tr.str("categoryId")) else null
            rows.add(Row0(tr.str("date"), if (tr.str("type") == "income") tr.num("amount") else -tr.num("amount"), c, tr.str("type"),
                tr.str("note").ifEmpty { if (c != null) b.catName(c) else app.t("income") }, if (c != null) b.catName(c) else app.t("income"), "entry", tr.str("id"),
                if (tr.str("type") == "income") "inc" else b.catBucket(c)))
        }
    }
    b.list("moves").forEach { mv ->
        if (mv.str("categoryId").isNotEmpty() && !mv.bool("transferId") && inScope(mv.str("date"))) {
            val isInc = mv.str("categoryId") == "income"
            val c = if (isInc) null else b.catById(mv.str("categoryId"))
            rows.add(Row0(mv.str("date"), U.round2(mv.num("credit") - mv.num("debit")), c, "move", mv.str("desc").ifEmpty { if (c != null) b.catName(c) else app.t("income") },
                (if (c != null) b.catName(c) else app.t("income")) + " · " + b.accName(mv.str("accountId")), "move", mv.str("id"), if (isInc) "inc" else b.catBucket(c), "🏦"))
        }
    }
    b.list("fuel").forEach { fu ->
        if (fu.str("categoryId").isNotEmpty() && inScope(fu.str("datetime"))) {
            val c = b.catById(fu.str("categoryId")); val car = b.carById(fu.str("carId"))
            rows.add(Row0(fu.str("datetime").take(10), -fu.num("cost"), c, "fuel", app.t("refuel") + (if (car != null) " · " + car.str("name") else ""),
                b.catName(c) + " · " + f.nf(fu.num("liters"), 2) + " L", "fuel", fu.str("id"), b.catBucket(c), "⛽"))
        }
    }
    val flt = app.entryFilter
    val filtered = rows.filter { flt == "all" || it.bucket == flt }
        .filter { q.isEmpty() || U.searchMatch(q, listOf(it.label, it.sub, if (it.cat != null) app.t("g_" + it.cat.str("group")) else app.t("income"), f.date(it.date)) + amountTexts(f, it.amount)) }
        .sortedByDescending { it.date }
    val months = app.periodMonths()
    val ps = b.periodSummary(months)

    TopBar(app, app.t("nav_entries")) { MonthNav(app) }
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Kpi(app.t("income"), f.money(ps.income), Modifier.weight(1f), C.pos)
        Kpi(app.t("outflow"), f.money(ps.out), Modifier.weight(1f))
        Kpi(app.t("unallocated"), f.money(ps.left), Modifier.weight(1f), if (ps.left < 0) C.neg else C.ink)
    }
    Chips {
        listOf("all", "inc", "needs", "wants", "save").forEach { k ->
            SmallBtn(when (k) { "all" -> app.t("all"); "inc" -> app.t("income"); else -> app.t("b_$k") }, filled = flt == k, onClick = { app.entryFilter = k })
        }
        SmallBtn("🔍", filled = app.searchEntries || q.isNotEmpty(), onClick = { if (app.searchEntries || q.isNotEmpty()) { app.searchEntries = false; app.qEntries = "" } else app.searchEntries = true })
        SmallBtn("📤 " + app.t("exportXlsx"), onClick = onExport)
        SmallBtn("📥 " + app.t("importXlsx"), onClick = onImport)
    }
    if (app.searchEntries || q.isNotEmpty()) SearchBox(app, app.qEntries, app.t("searchEntriesPh"), { app.qEntries = it }, { app.searchEntries = false; app.qEntries = "" })
    if (q.isNotEmpty()) {
        val inc = U.round2(filtered.filter { it.amount >= 0 }.sumOf { it.amount }); val out = U.round2(filtered.filter { it.amount < 0 }.sumOf { -it.amount })
        Hint(app.t("found", mapOf("n" to filtered.size)) + " · " + app.t("allPeriods") + (if (inc != 0.0) " · +" + f.money(inc) else "") + (if (out != 0.0) " · −" + f.money(out) else ""))
    }

    // αναμενόμενα
    var expMonths = months
    if (q.isNotEmpty()) {
        val first = b.list("recurringExpenses").map { it.str("from").take(7) }.filter { it.isNotEmpty() }.minOrNull()
        expMonths = if (first == null) emptyList() else generateSequence(first) { U.monthAdd(it, 1) }.takeWhile { it <= U.thisMonth().take(4) + "-12" }.toList()
    }
    var exps = expMonths.flatMap { b.expectedFor(it) }
    if (q.isNotEmpty()) exps = exps.filter { e -> U.searchMatch(q, listOf(e.rx.str("name"), b.catName(e.cat), app.t("expected"), f.date(e.occ), b.accName(e.rx.str("accountId"))) + amountTexts(f, e.amount)) }
    if (flt != "all") exps = exps.filter { flt != "inc" && e(it.cat) && b.catBucket(it.cat) == flt }
    exps = exps.sortedBy { it.occ }
    if (exps.isNotEmpty() || q.isEmpty()) CardBox(bg = Color(0xFFFFFBEF)) {
        CardTitle("⏳ " + app.t("expectedTitle") + if (exps.isNotEmpty()) "  (" + exps.size + " · " + f.money(U.round2(exps.sumOf { it.amount })) + ")" else "") {
            SoftBtn("+ " + app.t("newShort"), { app.open { RecExpForm(app, null) } })
        }
        if (exps.isEmpty()) Muted(if (b.list("recurringExpenses").isNotEmpty()) app.t("noExpected") else app.t("noRecExp"), size = 12)
        exps.forEach { e ->
            ListItem("⏳", C.bgExp, e.rx.str("name"), app.t("expected") + " · " + f.date(e.occ) + " · " + b.catName(e.cat) + (b.accName(e.rx.str("accountId")).let { if (it.isNotEmpty()) " · $it" else "" }),
                "−" + f.money(e.amount), onClick = { app.open { RecExpForm(app, e.rx) } }) {
                IconBtn("✓", { app.open { ConfirmExpForm(app, e.rx, e.occ) } }, desc = app.t("confirmExp"), tint = C.pos)
                IconBtn("⏭", { app.open { ConfirmDialog(app, app.t("skipConfirm", mapOf("name" to e.rx.str("name"), "date" to f.date(e.occ))), onYes = { b.skipOccurrence(e.rx, e.occ); app.commit(); app.close() }, onNo = { app.close() }, danger = false) } }, desc = app.t("skipExp"))
            }
        }
    }

    CardBox {
        val recurring = b.list("incomeSources").map { s -> s to months.flatMap { m -> b.sourceOccurrences(s, m) } }.filter { it.second.isNotEmpty() }
        if (q.isEmpty() && recurring.isNotEmpty() && (flt == "all" || flt == "inc")) {
            DayHeader(app.t("recurring"))
            recurring.forEach { (s, occ) ->
                ListItem("🔁", C.bgInc, s.str("name"), b.freqLabel(s) + " · " + (if (occ.size > 1) "${occ.size} " + app.t("times") + " × " + f.money(s.num("amount")) else f.date(occ[0])),
                    "+" + f.money(U.round2(occ.size * s.num("amount"))), C.pos, onClick = { app.open { SourceForm(app, s) } }) {
                    IconBtn("🗑", { app.open { ConfirmDialog(app, app.t("deleteSourceConfirm"), onYes = { b.removeWhere("incomeSources") { it === s }; app.commit(); app.close() }, onNo = { app.close() }) } }, desc = app.t("delete"))
                }
            }
        }
        var lastDay = ""
        filtered.forEach { r ->
            if (r.date != lastDay) { DayHeader(f.date(r.date)); lastDay = r.date }
            val ic = r.badge ?: if (r.kind == "income") "💶" else if (r.cat != null) Budget.GROUP_ICON[r.cat.str("group")] ?: "•" else "•"
            ListItem(ic, C.bucketBg(r.bucket), r.label, r.sub, (if (r.amount >= 0) "+" else "−") + f.money(Math.abs(r.amount)), if (r.amount >= 0) C.pos else C.ink,
                onClick = { openRow(app, r.act, r.id) }) {
                IconBtn("🗑", { confirmDeleteRow(app, r.act, r.id) }, desc = app.t("delete"))
            }
        }
        if (filtered.isEmpty() && !(q.isEmpty() && recurring.isNotEmpty())) {
            if (q.isNotEmpty()) Empty(app.t("noResults")) else Empty(app.t("noEntries")) { SmallBtn("+ " + app.t("newEntry"), true, { app.open { EntryForm(app, null) } }) }
        }
    }
}

private fun e(c: Obj?) = c != null

fun amountTexts(f: gr.budget5030.core.Fmt, n: Double): List<String> { val a = Math.abs(n); return listOf(f.nf(a, 2), gr.budget5030.core.Json.fmtNum(U.round2(a)), f.inNum(a)) }

fun openRow(app: AppState, act: String, id: String) {
    val b = app.b
    when (act) {
        "entry" -> b.findById("transactions", id)?.let { x -> app.open { EntryForm(app, x) } }
        "move" -> b.findById("moves", id)?.let { x -> app.open { if (x.bool("transferId")) TransferForm(app, x) else MoveForm(app, x) } }
        "fuel" -> b.findById("fuel", id)?.let { x -> app.open { FuelForm(app, x) } }
    }
}

fun confirmDeleteRow(app: AppState, act: String, id: String) {
    val b = app.b
    val m = b.findById("moves", id)
    val transfer = act == "move" && m != null && m.bool("transferId")
    app.open {
        ConfirmDialog(app, if (transfer) app.t("deleteTransferConfirm") else app.t("confirmDelete"), onYes = {
            when (act) {
                "entry" -> b.removeWhere("transactions") { it.str("id") == id }
                "move" -> if (transfer) b.removeWhere("moves") { it.str("transferId") == m!!.str("transferId") } else b.removeWhere("moves") { it.str("id") == id }
                "fuel" -> b.removeWhere("fuel") { it.str("id") == id }
            }
            app.commit(); app.close()
        }, onNo = { app.close() })
    }
}

@Composable
fun SearchBox(app: AppState, value: String, placeholder: String, onChange: (String) -> Unit, onClose: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 4.dp)) {
        OutlinedTextField(value, onChange, Modifier.weight(1f), singleLine = true, placeholder = { Text(placeholder, fontSize = 13.sp) },
            leadingIcon = { Text("🔍") }, shape = RoundedCornerShape(12.dp))
        IconBtn("✕", onClose, desc = app.t("cancel"))
    }
}

// ================================================================== Έτος
@Composable
fun YearScreen(app: AppState) {
    val b = app.b; val f = app.fmt
    val y = app.year
    val months = (1..12).map { "$y-" + U.pad(it) }
    val sums = months.map { b.monthSummary(it) }
    val inc = U.round2(sums.sumOf { it.income }); val needs = U.round2(sums.sumOf { it.byBucket["needs"]!! }); val wants = U.round2(sums.sumOf { it.byBucket["wants"]!! })
    val save = U.round2(sums.sumOf { it.byBucket["save"]!! }); val out = U.round2(sums.sumOf { it.out }); val left = U.round2(sums.sumOf { it.left })
    val tot = mapOf("needs" to needs, "wants" to wants, "save" to save)
    TopBar(app, app.t("yearTotal")) {
        Row(Modifier.clip(RoundedCornerShape(14.dp)).background(Color.White), verticalAlignment = Alignment.CenterVertically) {
            IconBtn("‹", { app.year-- }); Text("$y", fontWeight = FontWeight.Bold, color = C.navy); IconBtn("›", { app.year++ })
        }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 6.dp)) {
        Kpi(app.t("income"), f.money(inc), Modifier.weight(1f)); Kpi(app.t("b_needs") + " + " + app.t("b_wants"), f.money(needs + wants), Modifier.weight(1f))
    }
    VSpace(8)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Kpi(app.t("b_save_long"), f.money(save), Modifier.weight(1f)); Kpi(app.t("unallocated"), f.money(left), Modifier.weight(1f), if (left < 0) C.neg else C.ink)
    }
    CardBox {
        CardTitle(app.t("monthly"))
        GroupedBars(listOf(BarSeries(app.t("income"), C.income, sums.map { it.income }), BarSeries(app.t("outflow"), C.needs, sums.map { it.out })), (1..12).map { app.monthName(it, true) })
    }
    CardBox {
        CardTitle(app.t("yearTotal") + " $y (" + f.curSymbol() + ")")
        TableRow(listOf(app.t("month"), app.t("income"), app.t("b_needs"), app.t("b_wants"), app.t("b_save"), app.t("unallocated")), header = true, firstWeight = 0.8f, size = 10.5f)
        sums.forEachIndexed { i, s ->
            TableRow(listOf(app.monthName(i + 1, true), f.amt2(s.income), f.amt2(s.byBucket["needs"]!!), f.amt2(s.byBucket["wants"]!!), f.amt2(s.byBucket["save"]!!), f.amt2(s.left)),
                colors = listOf(null, null, null, null, null, if (s.left < 0) C.neg else null), firstWeight = 0.8f, size = 10.5f,
                onClick = { app.month = months[i]; app.periodYear = false; app.view = "dashboard" })
        }
        Divider()
        TableRow(listOf(app.t("total"), f.amt2(inc), f.amt2(needs), f.amt2(wants), f.amt2(save), f.amt2(left)), bold = true, firstWeight = 0.8f, size = 10.5f)
    }
    CardBox {
        CardTitle(app.t("rule") + " " + BUCKETS.joinToString("/") { f.nf(b.splitOf(it), 0) } + " · $y")
        TableRow(listOf(app.t("category"), app.t("target"), app.t("share"), app.t("budgeted"), app.t("spent")), header = true)
        BUCKETS.forEach { bk ->
            val actual = if (inc > 0) tot[bk]!! / inc * 100 else 0.0
            TableRow(listOf(f.pct(b.splitOf(bk)), f.nf(actual, 1) + "%", f.amt2(U.round2(inc * b.splitOf(bk) / 100)), f.amt2(tot[bk]!!)), first = { Swatch(C.bucket(bk)); Text(" " + app.t("b_$bk"), fontSize = 12.sp) })
        }
    }
    CardBox {
        CardTitle(app.t("whereMoney") + " · $y")
        val byCat = LinkedHashMap<String, Double>()
        sums.forEach { s -> s.byCat.forEach { (k, v) -> byCat[k] = (byCat[k] ?: 0.0) + v } }
        HBars(app, byCat.map { (id, v) -> val c = b.catById(id); HBarRow(b.catName(c), U.round2(v), if (c != null) C.bucket(b.catBucket(c)) else C.ink2) }.filter { it.value > 0 }.sortedByDescending { it.value }, out)
    }
}

// ================================================================== Στόχοι
@Composable
fun GoalsScreen(app: AppState) {
    val b = app.b; val f = app.fmt
    val avg = b.avgMonthlyOutflow()
    TopBar(app, app.t("goals"))
    CardBox {
        CardTitle(app.t("goals")) { SoftBtn("+ " + app.t("newGoal"), { app.open { GoalForm(app, null) } }) }
        val order = mapOf("debt" to 1, "emergency" to 2, "invest" to 3, "purchase" to 4, "other" to 5)
        val goals = b.list("goals").sortedBy { order[it.str("type")] ?: 9 }
        if (goals.isEmpty()) Empty(app.t("noGoals"))
        goals.forEach { g ->
            val target = g.num("target"); val saved = g.num("saved")
            val p = if (target > 0) minOf(100.0, saved / target * 100) else 0.0
            val rest = U.round2(target - saved)
            Column(Modifier.padding(vertical = 8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(Budget.GOAL_ICON[g.str("type")] ?: "🎯", fontSize = 18.sp)
                    Text(g.str("name"), Modifier.weight(1f), fontWeight = FontWeight.Bold)
                    SoftBtn("+ " + app.t("addAmount"), { app.open { GoalAddForm(app, g) } })
                    IconBtn("✎", { app.open { GoalForm(app, g) } }, desc = app.t("editGoal"))
                }
                Muted(app.t("gt_" + g.str("type")), size = 12)
                ProgressBar((p / 100).toFloat(), if (g.str("type") == "debt") C.wants else C.save, modifier = Modifier.padding(vertical = 6.dp))
                val meta = mutableListOf(f.money(saved) + " / " + f.money(target) + " (" + f.nf(p, 0) + "%)")
                if (rest <= 0 && target > 0) meta.add(app.t("done"))
                else if (g.str("deadline").isNotEmpty()) {
                    val ml = U.monthDiff(U.thisMonth(), g.str("deadline"))
                    if (ml > 0) meta.add(f.money(rest / ml) + " " + app.t("perMonth") + " · " + ml + " " + app.t("monthsLeft")) else meta.add(app.monthLabel(g.str("deadline")))
                }
                Text(meta.joinToString("  ·  "), fontSize = 12.sp, color = if (rest <= 0 && target > 0) C.pos else C.ink2)
            }
            Divider()
        }
    }
    CardBox {
        CardTitle(app.t("priorityTitle"))
        (1..4).forEach { Text("$it. " + app.t("prio$it"), fontSize = 14.sp, modifier = Modifier.padding(vertical = 3.dp)) }
        Hint(if (avg > 0) app.t("emergencyCalc", mapOf("avg" to f.money(avg), "min" to f.money(avg * 3), "max" to f.money(avg * 6))) else app.t("emergencyNoData"))
    }
}
