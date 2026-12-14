package gr.budget5030.app

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import gr.budget5030.core.Budget
import gr.budget5030.core.JV
import gr.budget5030.core.JV.Obj
import gr.budget5030.core.Json
import gr.budget5030.core.U

// ============================================================ βοηθητικά επιλογών
fun catOptions(app: AppState, none: Boolean = false, income: Boolean = false): List<Opt> {
    val b = app.b
    val out = mutableListOf<Opt>()
    if (none) out.add(Opt("", app.t("noLink")))
    if (income) out.add(Opt("income", "💶 " + app.t("asIncome")))
    Budget.GROUPS.forEach { g ->
        b.cats().filter { it.str("group") == g }.forEach { c -> out.add(Opt(c.str("id"), b.catName(c), Budget.GROUP_ICON[g] + " " + app.t("g_$g"))) }
    }
    return out
}
fun accOptions(app: AppState, none: String? = null): List<Opt> =
    (if (none != null) listOf(Opt("", none)) else emptyList()) + app.b.list("accounts").map { Opt(it.str("id"), it.str("name")) }
fun freqOptions(app: AppState): List<Opt> = Budget.FREQS.map { Opt(Json.fmtNum(it), app.t("fq_" + Json.fmtNum(it))) }
fun colorOptions(app: AppState): List<Opt> = listOf(Opt("", app.t("colorAuto"))) + Budget.CARD_COLORS.map { (k, h) -> Opt(k, app.t("col_$k"), color = C.hex(h)) }

private fun num(s: String) = U.parseNum(s)
private fun pos(x: Double) = !x.isNaN() && x > 0

// ============================================================ καταχώριση
@Composable
fun EntryForm(app: AppState, tr: Obj?, presetType: String? = null) {
    val b = app.b; val isNew = tr == null
    var type by remember { mutableStateOf(tr?.str("type") ?: presetType ?: "expense") }
    var amount by remember { mutableStateOf(if (tr != null) app.fmt.inNum(tr.num("amount")) else "") }
    var date by remember { mutableStateOf(tr?.str("date") ?: if (app.month == U.thisMonth()) U.today() else app.month + "-01") }
    var cat by remember { mutableStateOf(tr?.str("categoryId") ?: "") }
    var note by remember { mutableStateOf(tr?.str("note") ?: "") }
    FormDialog(app, if (isNew) app.t("newEntry") else app.t("editEntry"), { app.close() }, onSubmit = {
        val a = U.round2(num(amount))
        if (!(a > 0)) return@FormDialog app.t("err_amount")
        if (date.isEmpty()) return@FormDialog app.t("err_date")
        if (type == "expense" && cat.isEmpty()) return@FormDialog app.t("chooseCategory")
        val o = tr ?: Json.obj("id" to U.uid()).also { b.add("transactions", it) }
        o.put("type", type); o.put("date", date); o.put("amount", a); o.put("categoryId", if (type == "expense") cat else null); o.put("note", note.trim())
        if (!app.inPeriod(date) && (app.view == "entries" || app.view == "dashboard")) app.month = date.take(7)
        app.commit(); null
    }, onDelete = if (isNew) null else ({ b.removeWhere("transactions") { it === tr }; app.commit() })) {
        Seg(listOf("expense" to "− " + app.t("expense"), "income" to "+ " + app.t("income")), type, { type = it }, mapOf("expense" to C.neg, "income" to C.pos))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Field(app.t("amount"), amount, { amount = it }, Modifier.weight(1f), number = true, suffix = app.fmt.curSymbol())
            DateField(app, app.t("date"), date, { date = it }, Modifier.weight(1f))
        }
        if (type == "expense") PickField(app, app.t("category"), catOptions(app), cat, { cat = it })
        Field(app.t("description"), note, { note = it.take(200) })
    }
}

// ============================================================ επαναλαμβανόμενο έσοδο
@Composable
fun SourceForm(app: AppState, src: Obj?) {
    val b = app.b; val isNew = src == null
    var name by remember { mutableStateOf(src?.str("name") ?: "") }
    var amount by remember { mutableStateOf(if (src != null) app.fmt.inNum(src.num("amount")) else "") }
    var every by remember { mutableStateOf(Json.fmtNum(src?.num("every")?.takeIf { it in Budget.FREQS } ?: 1.0)) }
    var from by remember { mutableStateOf(src?.str("from") ?: if (app.month == U.thisMonth()) U.today() else app.month + "-01") }
    var to by remember { mutableStateOf(src?.str("to") ?: "") }
    FormDialog(app, if (isNew) app.t("newSource") else app.t("editSource"), { app.close() }, onSubmit = {
        val a = U.round2(num(amount))
        if (name.isBlank()) return@FormDialog app.t("name") + "?"
        if (!(a > 0)) return@FormDialog app.t("err_amount")
        if (from.isEmpty()) return@FormDialog app.t("err_from")
        if (to.isNotEmpty() && to < from) return@FormDialog app.t("toMonth") + " < " + app.t("fromMonth")
        val o = src ?: Json.obj("id" to U.uid()).also { b.add("incomeSources", it) }
        o.put("name", name.trim()); o.put("amount", a); o.put("from", from); o.put("to", to); o.put("every", every.toDouble())
        app.commit(); null
    }, onDelete = if (isNew) null else ({ b.removeWhere("incomeSources") { it === src }; app.commit() }), deleteConfirm = app.t("deleteSourceConfirm")) {
        Field(app.t("name"), name, { name = it.take(80) })
        Field(app.t("amount") + " (" + app.t("netIncome").lowercase() + ")", amount, { amount = it }, number = true, suffix = app.fmt.curSymbol())
        PickField(app, app.t("frequency"), freqOptions(app), every, { every = it })
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DateField(app, app.t("fromMonth"), from, { from = it }, Modifier.weight(1f))
            DateField(app, app.t("toMonth"), to, { to = it }, Modifier.weight(1f), allowEmpty = true)
        }
        Muted(app.t("freqHint"), size = 12)
    }
}

// ============================================================ επαναλαμβανόμενο έξοδο
@Composable
fun RecExpForm(app: AppState, rx: Obj?) {
    val b = app.b; val isNew = rx == null
    var name by remember { mutableStateOf(rx?.str("name") ?: "") }
    var amount by remember { mutableStateOf(if (rx != null) app.fmt.inNum(rx.num("amount")) else "") }
    var every by remember { mutableStateOf(Json.fmtNum(rx?.num("every")?.takeIf { it in Budget.FREQS } ?: 1.0)) }
    var cat by remember { mutableStateOf(rx?.str("categoryId") ?: "") }
    var from by remember { mutableStateOf(rx?.str("from") ?: if (app.month == U.thisMonth()) U.today() else app.month + "-01") }
    var to by remember { mutableStateOf(rx?.str("to") ?: "") }
    var acc by remember { mutableStateOf(rx?.str("accountId") ?: "") }
    var skipped by remember { mutableStateOf(if (rx != null) b.skipped(rx) else emptyList()) }
    FormDialog(app, if (isNew) app.t("newRecExp") else app.t("editRecExp"), { app.close() }, onSubmit = {
        val a = U.round2(num(amount))
        if (name.isBlank()) return@FormDialog app.t("name") + "?"
        if (!(a > 0)) return@FormDialog app.t("err_amount")
        if (cat.isEmpty()) return@FormDialog app.t("chooseCategory")
        if (from.isEmpty()) return@FormDialog app.t("err_from")
        if (to.isNotEmpty() && to < from) return@FormDialog app.t("toMonth") + " < " + app.t("fromMonth")
        val o = rx ?: Json.obj("id" to U.uid()).also { b.add("recurringExpenses", it) }
        o.put("name", name.trim()); o.put("amount", a); o.put("categoryId", cat); o.put("every", every.toDouble()); o.put("from", from); o.put("to", to); o.put("accountId", acc)
        o["skipped"] = JV.Arr(skipped.map { JV.Str(it) as JV }.toMutableList())
        app.commit(); null
    }, onDelete = if (isNew) null else ({ b.removeWhere("recurringExpenses") { it === rx }; app.commit() }), deleteConfirm = app.t("deleteRecExpConfirm")) {
        Field(app.t("name"), name, { name = it.take(80) }, placeholder = app.t("recExpPh"))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Field(app.t("expAmount"), amount, { amount = it }, Modifier.weight(1f), number = true, suffix = app.fmt.curSymbol())
            PickField(app, app.t("frequency"), freqOptions(app), every, { every = it }, Modifier.weight(1f))
        }
        PickField(app, app.t("category"), catOptions(app), cat, { cat = it })
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DateField(app, app.t("fromMonth"), from, { from = it }, Modifier.weight(1f))
            DateField(app, app.t("toMonth"), to, { to = it }, Modifier.weight(1f), allowEmpty = true)
        }
        PickField(app, app.t("payFrom"), accOptions(app, app.t("noAccountPay")), acc, { acc = it })
        Muted(app.t("recExpHint"), size = 12)
        if (skipped.isNotEmpty()) {
            Hint("⏭ " + app.t("skippedList") + ": " + skipped.sorted().joinToString(", ") { app.fmt.date(it) })
            SmallBtn(app.t("unskip"), onClick = { skipped = emptyList() })
        }
    }
}

@Composable
fun ConfirmExpForm(app: AppState, rx: Obj, occ: String) {
    val b = app.b
    val accOk = rx.str("accountId").isNotEmpty() && b.findById("accounts", rx.str("accountId")) != null
    var amount by remember { mutableStateOf(app.fmt.inNum(rx.num("amount"))) }
    var date by remember { mutableStateOf(occ) }
    var acc by remember { mutableStateOf(if (accOk) rx.str("accountId") else "") }
    var note by remember { mutableStateOf(rx.str("name")) }
    FormDialog(app, app.t("confirmExp") + " · " + rx.str("name"), { app.close() }, submitLabel = "✓ " + app.t("confirmExp"), onSubmit = {
        val a = U.round2(num(amount))
        if (!(a > 0)) return@FormDialog app.t("err_amount")
        if (date.isEmpty()) return@FormDialog app.t("err_date")
        b.confirmExpected(rx, occ, a, date, acc, note.trim())
        app.commit(); app.show(app.t("confirmedToast")); null
    }) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Field(app.t("amount"), amount, { amount = it }, Modifier.weight(1f), number = true, suffix = app.fmt.curSymbol())
            DateField(app, app.t("date"), date, { date = it }, Modifier.weight(1f))
        }
        PickField(app, app.t("payFrom"), accOptions(app, app.t("noAccountPay")), acc, { acc = it })
        Field(app.t("description"), note, { note = it.take(200) })
        Muted(b.catName(b.catById(rx.str("categoryId"))) + " · " + app.t("expected") + " " + app.fmt.date(occ) + ": " + app.fmt.money(rx.num("amount")), size = 12)
    }
}

// ============================================================ λογαριασμοί
@Composable
fun AccountForm(app: AppState, acc: Obj?) {
    val b = app.b; val isNew = acc == null
    var kind by remember { mutableStateOf(if (acc != null) b.accTypeOf(acc).str("id") else "bank") }
    val debt0 = acc != null && b.isDebtAcc(acc)
    var name by remember { mutableStateOf(acc?.str("name") ?: "") }
    var opening by remember { mutableStateOf(app.fmt.inNum(if (acc == null) 0.0 else if (debt0) -acc.num("opening") else acc.num("opening"))) }
    var openingDate by remember { mutableStateOf(acc?.str("openingDate") ?: U.today()) }
    var limit by remember { mutableStateOf(acc?.numOrNull("limit")?.let { app.fmt.inNum(it) } ?: "") }
    var color by remember { mutableStateOf(acc?.str("color") ?: "") }
    var askDelete by remember { mutableStateOf(false) }
    val debt = (b.typeById(kind) ?: b.accTypeOf(null)).str("behavior") == "debt"
    FormDialog(app, if (isNew) app.t("newAccount") else app.t("editAccount"), { app.close() }, onSubmit = {
        if (name.isBlank()) return@FormDialog app.t("name") + "?"
        var op = num(opening); if (op.isNaN()) op = 0.0
        val lim = num(limit)
        val o = acc ?: Json.obj("id" to U.uid()).also { b.add("accounts", it); app.accId = it.str("id") }
        o.put("name", name.trim()); o.put("kind", if (b.typeById(kind) != null) kind else "bank"); o.put("opening", U.round2(if (debt) -op else op))
        o.put("openingDate", openingDate); o.put("limit", if (debt && pos(lim)) U.round2(lim) else null); o.put("color", if (Budget.colorHex(color).isNotEmpty()) color else "")
        app.commit(); null
    }, onDelete = null) {
        PickField(app, app.t("kind"), b.accountTypes().map { Opt(it.str("id"), b.typeLabel(it)) }, kind, { kind = it })
        Field(app.t("name"), name, { name = it.take(80) })
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Field(if (debt) app.t("openingDebt") else app.t("openingBalance"), opening, { opening = it }, Modifier.weight(1f), number = true, suffix = app.fmt.curSymbol())
            DateField(app, app.t("asOf"), openingDate, { openingDate = it }, Modifier.weight(1f), allowEmpty = true)
        }
        if (debt) Field(app.t("creditLimit"), limit, { limit = it }, number = true, suffix = app.fmt.curSymbol())
        PickField(app, app.t("color"), colorOptions(app), color, { color = it })
        if (!isNew) SmallBtn("🗑 " + app.t("deleteAccount"), onClick = { askDelete = true })
    }
    if (askDelete && acc != null) DeleteAccountConfirm(app, acc) { askDelete = false }
}

@Composable
fun DeleteAccountConfirm(app: AppState, acc: Obj, onDone: () -> Unit) {
    val (own, other) = app.b.deleteAccountCounts(acc.str("id"))
    val msg = app.t("deleteAccConfirmN", mapOf("name" to acc.str("name"), "n" to own)) + (if (other > 0) "\n" + app.t("deleteAccTransfers", mapOf("x" to other)) else "") + "\n" + app.t("noUndo")
    ConfirmDialog(app, msg, onYes = {
        val nm = acc.str("name")
        app.b.deleteAccount(acc.str("id"))
        if (app.accId == acc.str("id")) app.accId = null
        app.commit(); app.close(); app.show(app.t("deletedToast", mapOf("name" to nm))); onDone()
    }, onNo = onDone)
}

@Composable
fun AccTypeForm(app: AppState, tp: Obj?) {
    val b = app.b; val isNew = tp == null
    val builtin = tp?.bool("builtin") == true
    var name by remember { mutableStateOf(if (tp == null) "" else if (builtin) b.typeName(tp) else tp.str("name")) }
    var icon by remember { mutableStateOf(tp?.str("icon") ?: Budget.TYPE_ICONS[0]) }
    var behavior by remember { mutableStateOf(tp?.str("behavior") ?: "balance") }
    var msg by remember { mutableStateOf<String?>(null) }
    var askDelete by remember { mutableStateOf(false) }
    val icons = if (icon in Budget.TYPE_ICONS) Budget.TYPE_ICONS else listOf(icon) + Budget.TYPE_ICONS
    FormDialog(app, if (isNew) app.t("newAccType") else app.t("editAccType"), { app.close() }, onSubmit = {
        if (name.isBlank()) return@FormDialog app.t("name") + "?"
        if (builtin) {
            val dflt = b.typeName(Json.obj("id" to tp!!.str("id"), "name" to ""))
            tp.put("name", if (name.trim() == dflt) "" else name.trim()); tp.put("icon", icon)
        } else {
            if (tp != null && behavior == "balance") b.list("accounts").forEach { if (it.str("kind") == tp.str("id")) it.putNull("limit") }
            val o = tp ?: Json.obj("id" to "t" + U.uid()).also { b.add("accountTypes", it) }
            o.put("name", name.trim()); o.put("icon", icon); o.put("behavior", behavior); o.put("builtin", false)
        }
        app.commit(); null
    }) {
        Field(app.t("name"), name, { name = it.take(40) }, placeholder = if (app.lang == "en") "e.g. Debit card" else "π.χ. Χρεωστική κάρτα")
        PickField(app, app.t("icon"), icons.map { Opt(it, it) }, icon, { icon = it }, grid = true)
        if (builtin) { Text(app.t("behavior"), color = C.ink2, fontSize = 12.sp); Text(app.t("beh_$behavior"), fontWeight = FontWeight.Bold); Muted(app.t("builtinBehavior"), size = 12) }
        else PickField(app, app.t("behavior"), listOf(Opt("balance", app.t("beh_balance")), Opt("debt", app.t("beh_debt"))), behavior, { behavior = it })
        if (!isNew && !builtin) SmallBtn("🗑 " + app.t("delete"), onClick = { askDelete = true })
    }
    if (askDelete && tp != null) {
        val n = b.list("accounts").count { it.str("kind") == tp.str("id") }
        if (n > 0) InfoDialog(app, app.t("typeInUse", mapOf("name" to b.typeName(tp), "n" to n))) { askDelete = false }
        else ConfirmDialog(app, app.t("deleteTypeConfirm", mapOf("name" to b.typeName(tp))), onYes = {
            val nm = b.typeName(tp); b.deleteAccType(tp.str("id")); app.commit(); app.close(); app.show(app.t("deletedToast", mapOf("name" to nm)))
        }, onNo = { askDelete = false })
    }
    msg?.let { InfoDialog(app, it) { msg = null } }
}

@Composable
fun MoveForm(app: AppState, mv: Obj?) {
    val b = app.b; val isNew = mv == null
    var accountId by remember { mutableStateOf(mv?.str("accountId") ?: app.accId ?: b.list("accounts").firstOrNull()?.str("id") ?: "") }
    var dir by remember { mutableStateOf(if ((mv?.num("credit") ?: 0.0) > 0) "credit" else "debit") }
    var amount by remember { mutableStateOf(if (mv != null) app.fmt.inNum(if (mv.num("credit") > 0) mv.num("credit") else mv.num("debit")) else "") }
    var date by remember { mutableStateOf(mv?.str("date") ?: U.today()) }
    var desc by remember { mutableStateOf(mv?.str("desc") ?: "") }
    var cat by remember { mutableStateOf(mv?.str("categoryId") ?: "") }
    FormDialog(app, if (isNew) app.t("newMove") else app.t("editMove"), { app.close() }, onSubmit = {
        val a = U.round2(num(amount))
        if (!(a > 0)) return@FormDialog app.t("err_amount")
        if (date.isEmpty()) return@FormDialog app.t("err_date")
        val o = mv ?: Json.obj("id" to U.uid()).also { b.add("moves", it) }
        o.put("accountId", accountId); o.put("date", date); o.put("desc", desc.trim())
        o.put("credit", if (dir == "credit") a else 0.0); o.put("debit", if (dir == "debit") a else 0.0)
        o.put("categoryId", cat.ifEmpty { null }); o.putNull("transferId")
        o.put("created", if (isNew) System.currentTimeMillis() else mv!!.num("created").toLong())
        app.accId = accountId
        app.commit(); null
    }, onDelete = if (isNew) null else ({ b.removeWhere("moves") { it === mv }; app.commit() })) {
        PickField(app, app.t("nav_accounts"), accOptions(app), accountId, { accountId = it })
        Seg(listOf("debit" to "− " + app.t("debit"), "credit" to "+ " + app.t("credit")), dir, { dir = it }, mapOf("debit" to C.neg, "credit" to C.pos))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Field(app.t("amount"), amount, { amount = it }, Modifier.weight(1f), number = true, suffix = app.fmt.curSymbol())
            DateField(app, app.t("date"), date, { date = it }, Modifier.weight(1f))
        }
        Field(app.t("reason"), desc, { desc = it.take(200) })
        PickField(app, app.t("budgetLink"), catOptions(app, none = true, income = true), cat, { cat = it })
    }
}

@Composable
fun TransferForm(app: AppState, existing: Obj?) {
    val b = app.b
    val pair = if (existing != null) b.list("moves").filter { it.str("transferId") == existing.str("transferId") } else emptyList()
    val fromMv = pair.firstOrNull { it.num("debit") > 0 }; val toMv = pair.firstOrNull { it.num("credit") > 0 }
    val isNew = fromMv == null
    val accs = b.list("accounts")
    val defFrom = fromMv?.str("accountId") ?: (accs.firstOrNull { !b.isDebtAcc(it) } ?: accs[0]).str("id")
    val defTo = toMv?.str("accountId") ?: (accs.firstOrNull { it.str("id") != defFrom && it.str("id") == app.accId } ?: accs.first { it.str("id") != defFrom }).str("id")
    var from by remember { mutableStateOf(defFrom) }
    var to by remember { mutableStateOf(defTo) }
    var amount by remember { mutableStateOf(if (fromMv != null) app.fmt.inNum(fromMv.num("debit")) else "") }
    var date by remember { mutableStateOf(fromMv?.str("date") ?: U.today()) }
    var desc by remember { mutableStateOf(fromMv?.str("desc") ?: app.t("transferShort")) }
    FormDialog(app, app.t("newTransfer"), { app.close() }, onSubmit = {
        if (from == to) return@FormDialog app.t("err_same_acc")
        val a = U.round2(num(amount))
        if (!(a > 0)) return@FormDialog app.t("err_amount")
        if (date.isEmpty()) return@FormDialog app.t("err_date")
        b.saveTransfer(if (isNew) null else existing!!.str("transferId"), from, to, a, date, desc.trim())
        app.commit(); null
    }, onDelete = if (isNew) null else ({ b.removeWhere("moves") { it.str("transferId") == existing!!.str("transferId") }; app.commit() }), deleteConfirm = app.t("deleteTransferConfirm")) {
        Hint(app.t("transferNote"))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PickField(app, app.t("from"), accOptions(app), from, { from = it }, Modifier.weight(1f))
            PickField(app, app.t("to"), accOptions(app), to, { to = it }, Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Field(app.t("amount"), amount, { amount = it }, Modifier.weight(1f), number = true, suffix = app.fmt.curSymbol())
            DateField(app, app.t("date"), date, { date = it }, Modifier.weight(1f))
        }
        Field(app.t("reason"), desc, { desc = it.take(200) })
    }
}

// ============================================================ αυτοκίνητα
@Composable
fun CarForm(app: AppState, car: Obj?) {
    val b = app.b; val isNew = car == null
    var name by remember { mutableStateOf(car?.str("name") ?: "") }
    var startOdo by remember { mutableStateOf(if (car != null) Json.fmtNum(car.num("startOdo")) else "") }
    var color by remember { mutableStateOf(car?.str("color") ?: "") }
    var isDefault by remember { mutableStateOf(car != null && b.settings.str("defaultCar") == car.str("id")) }
    var askDelete by remember { mutableStateOf(false) }
    FormDialog(app, if (isNew) app.t("newCar") else app.t("editCar"), { app.close() }, onSubmit = {
        if (name.isBlank()) return@FormDialog app.t("name") + "?"
        val so = (U.parseInt0(startOdo) ?: 0).toDouble()
        if (car != null) b.shiftCarOdo(car.str("id"), so - car.num("startOdo"))
        val o = car ?: Json.obj("id" to U.uid()).also { b.add("cars", it); app.carId = it.str("id") }
        o.put("name", name.trim()); o.put("startOdo", so); o.put("color", if (Budget.colorHex(color).isNotEmpty()) color else "")
        if (isDefault) { b.settings.put("defaultCar", o.str("id")); app.carId = o.str("id") }
        else if (b.settings.str("defaultCar") == o.str("id")) b.settings.putNull("defaultCar")
        app.commit(); null
    }) {
        Field(app.t("name"), name, { name = it.take(60) }, placeholder = "π.χ. TALENTO")
        Field(app.t("startOdo"), startOdo, { startOdo = it }, digitsOnly = true, suffix = "km")
        PickField(app, app.t("color"), colorOptions(app), color, { color = it })
        CheckRow(app.t("defaultCar"), isDefault) { isDefault = it }
        Muted(app.t("fullTankNote") + if (isNew) "" else " " + app.t("startOdoShift"), size = 12)
        if (!isNew) SmallBtn("🗑 " + app.t("deleteCar"), onClick = { askDelete = true })
    }
    if (askDelete && car != null) {
        val n = b.list("fuel").count { it.str("carId") == car.str("id") }
        ConfirmDialog(app, app.t("deleteCarConfirmN", mapOf("name" to car.str("name"), "n" to n)) + "\n" + app.t("noUndo"), onYes = {
            val nm = car.str("name"); b.deleteCar(car.str("id")); if (app.carId == car.str("id")) app.carId = null
            app.commit(); app.close(); app.show(app.t("deletedToast", mapOf("name" to nm)))
        }, onNo = { askDelete = false })
    }
}

@Composable
fun FuelForm(app: AppState, f: Obj?) {
    val b = app.b; val isNew = f == null
    val cars = b.list("cars")
    val defCar = if (app.carId != null && app.carId != "all" && b.carById(app.carId) != null) app.carId!! else cars.last().str("id")
    var carId by remember { mutableStateOf(f?.str("carId") ?: defCar) }
    var datetime by remember { mutableStateOf(f?.str("datetime") ?: U.nowLocal()) }
    var mode by remember { mutableStateOf("distance") }
    val initDist = if (f == null) "" else app.fmt.inNum(f.num("odo") - b.odoNeighbors(f.str("carId"), f.str("datetime"), f.str("id")).first)
    var km by remember { mutableStateOf(initDist) }
    var price by remember { mutableStateOf(if (f != null) app.fmt.inNum(f.num("price"), 3) else "") }
    var liters by remember { mutableStateOf(if (f != null) app.fmt.inNum(f.num("liters"), 2) else "") }
    var cost by remember { mutableStateOf(if (f != null) app.fmt.inNum(f.num("cost"), 2) else "") }
    var note by remember { mutableStateOf(f?.str("note") ?: "") }
    var cat by remember { mutableStateOf(f?.str("categoryId") ?: (if (isNew) b.settings.str("fuelCat") else "")) }
    val lastEdited = remember { mutableStateListOf<String>() }
    val (prevOdo, nextOdo) = b.odoNeighbors(carId, datetime, f?.str("id"))
    val v = num(km)
    val dist = if (v.isNaN()) Double.NaN else if (mode == "distance") v else v - prevOdo
    val odoNew = if (v.isNaN()) Double.NaN else if (mode == "distance") Math.round(prevOdo + v).toDouble() else v
    fun calc(changed: String) {
        lastEdited.remove(changed); lastEdited.add(changed); while (lastEdited.size > 2) lastEdited.removeAt(0)
        val p = num(price); val l = num(liters); val c = num(cost)
        if ("price" in lastEdited && "liters" in lastEdited && pos(p) && pos(l)) cost = app.fmt.inNum(p * l, 2)
        else if ("price" in lastEdited && "cost" in lastEdited && pos(p) && pos(c)) liters = app.fmt.inNum(c / p, 2)
        else if ("liters" in lastEdited && "cost" in lastEdited && pos(l) && pos(c)) price = app.fmt.inNum(c / l, 3)
    }
    FormDialog(app, if (isNew) app.t("newRefuel") else app.t("editRefuel"), { app.close() }, onSubmit = {
        if (carId.isEmpty()) return@FormDialog app.t("err_car")
        if (datetime.isEmpty()) return@FormDialog app.t("err_date")
        val (prev, next) = b.odoNeighbors(carId, datetime, f?.str("id"))
        val kv = num(km)
        if (!pos(kv)) return@FormDialog app.t("distance") + "?"
        val odo = if (mode == "distance") Math.round(prev + kv).toDouble() else Math.round(kv).toDouble()
        if (odo <= prev) return@FormDialog app.t("err_odo_low", mapOf("prev" to app.fmt.nf(prev, 0)))
        if (next != null && odo >= next) return@FormDialog app.t("err_odo_high", mapOf("next" to app.fmt.nf(next, 0)))
        var p = num(price); var l = num(liters); var c = num(cost)
        if (!pos(l) && pos(p) && pos(c)) l = c / p
        if (!pos(c) && pos(p) && pos(l)) c = p * l
        if (!pos(p) && pos(l) && pos(c)) p = c / l
        if (!pos(l) || !pos(c)) return@FormDialog app.t("err_liters")
        val o = f ?: Json.obj("id" to U.uid()).also { b.add("fuel", it) }
        o.put("carId", carId); o.put("datetime", datetime); o.put("odo", odo); o.put("liters", U.round2(l)); o.put("price", if (p.isNaN()) 0.0 else U.round3(p)); o.put("cost", U.round2(c))
        o.put("note", note.trim()); o.put("categoryId", cat.ifEmpty { null })
        b.settings.put("fuelCat", cat.ifEmpty { null })
        app.commit(); null
    }, onDelete = if (isNew) null else ({ b.removeWhere("fuel") { it === f }; app.commit() })) {
        DateTimeField(app, app.t("dateTime"), datetime, { datetime = it })
        PickField(app, app.t("car"), cars.map { Opt(it.str("id"), it.str("name")) }, carId, { carId = it })
        Seg(listOf("distance" to app.t("distance"), "odo" to app.t("odometer")), mode, { nm ->
            val kv = num(km)
            if (nm != mode && !kv.isNaN()) km = if (nm == "odo") Math.round(prevOdo + kv).toString() else app.fmt.inNum(kv - prevOdo)
            mode = nm
        })
        Field(if (mode == "distance") app.t("distance") else app.t("odoLong"), km, { km = it }, number = true, suffix = "km")
        Muted(app.t("prevOdo") + ": " + app.fmt.nf(prevOdo, 0) + " km" + (if (!v.isNaN()) (if (mode == "distance") " · " + app.t("newOdo") + ": " + app.fmt.nf(odoNew, 0) + " km" else " · " + app.t("distance") + ": " + app.fmt.nf(dist, 0) + " km") else ""), size = 12)
        GroupHeader("⛽ " + app.t("qtyCost"))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Field(app.t("price"), price, { price = it; calc("price") }, Modifier.weight(1f), number = true, suffix = app.fmt.curSymbol() + "/L")
            Field(app.t("liters"), liters, { liters = it; calc("liters") }, Modifier.weight(1f), number = true, suffix = "L")
        }
        Field(app.t("cost"), cost, { cost = it; calc("cost") }, number = true, suffix = app.fmt.curSymbol())
        val lit = num(liters)
        Row(Modifier.fillMaxWidth()) {
            Text(app.t("consumption"), Modifier.weight(1f), color = C.ink2)
            Text(if (pos(dist) && pos(lit)) app.fmt.nf(lit / dist * 100, 2) + " L/100km" else "—", fontWeight = FontWeight.Bold)
        }
        Field(app.t("note"), note, { note = it.take(200) })
        PickField(app, app.t("fuelCatHint"), catOptions(app, none = true), cat, { cat = it })
    }
}

// ============================================================ στόχοι
@Composable
fun GoalForm(app: AppState, g: Obj?) {
    val b = app.b; val isNew = g == null
    var name by remember { mutableStateOf(g?.str("name") ?: "") }
    var type by remember { mutableStateOf(g?.str("type") ?: "emergency") }
    var target by remember { mutableStateOf(if (g != null) app.fmt.inNum(g.num("target")) else "") }
    var saved by remember { mutableStateOf(app.fmt.inNum(g?.num("saved") ?: 0.0)) }
    var deadline by remember { mutableStateOf(g?.str("deadline") ?: "") }
    FormDialog(app, if (isNew) app.t("newGoal") else app.t("editGoal"), { app.close() }, onSubmit = {
        if (name.isBlank()) return@FormDialog app.t("name") + "?"
        val tg = U.round2(num(target)); if (!(tg > 0)) return@FormDialog app.t("err_amount")
        var sv = U.round2(num(saved)); if (sv.isNaN()) sv = 0.0
        val o = g ?: Json.obj("id" to U.uid(), "history" to JV.Arr()).also { b.add("goals", it) }
        o.put("name", name.trim()); o.put("type", type); o.put("target", tg); o.put("saved", sv); o.put("deadline", deadline)
        if (o.arr("history") == null) o["history"] = JV.Arr()
        app.commit(); null
    }, onDelete = if (isNew) null else ({ b.removeWhere("goals") { it === g }; app.commit() })) {
        Field(app.t("name"), name, { name = it.take(80) })
        PickField(app, app.t("goalType"), Budget.GOAL_TYPES.map { Opt(it, Budget.GOAL_ICON[it] + " " + app.t("gt_$it")) }, type, { type = it })
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Field(app.t("targetAmount"), target, { target = it }, Modifier.weight(1f), number = true, suffix = app.fmt.curSymbol())
            Field(app.t("savedSoFar"), saved, { saved = it }, Modifier.weight(1f), number = true, suffix = app.fmt.curSymbol())
        }
        MonthField(app, app.t("deadline"), deadline, { deadline = it })
    }
}

@Composable
fun GoalAddForm(app: AppState, g: Obj) {
    var amount by remember { mutableStateOf("") }
    var date by remember { mutableStateOf(U.today()) }
    FormDialog(app, app.t("addAmount") + " · " + g.str("name"), { app.close() }, onSubmit = {
        val a = U.round2(num(amount))
        if (amount.isBlank() || U.parseNum(amount).isNaN() || a == 0.0) return@FormDialog app.t("err_amount")
        app.b.goalAdd(g, a, date.ifEmpty { U.today() })
        app.commit(); null
    }) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Field(app.t("amount"), amount, { amount = it }, Modifier.weight(1f), number = true, suffix = app.fmt.curSymbol())
            DateField(app, app.t("date"), date, { date = it }, Modifier.weight(1f))
        }
    }
}
