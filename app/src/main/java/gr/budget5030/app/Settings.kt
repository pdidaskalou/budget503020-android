package gr.budget5030.app

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import gr.budget5030.core.Budget
import gr.budget5030.core.ExcelIO
import gr.budget5030.core.JV.Obj
import gr.budget5030.core.Json
import gr.budget5030.core.Pin
import gr.budget5030.core.U

@Composable
fun SettingsScreen(app: AppState, onExportJson: () -> Unit, onImportJson: () -> Unit, bioAvailable: Boolean) {
    val b = app.b; val f = app.fmt; val st = b.settings
    TopBar(app, app.t("nav_settings"))

    CardBox {
        CardTitle(app.t("general"))
        PickField(app, app.t("language"), listOf(Opt("el", "Ελληνικά"), Opt("en", "English")), app.lang, { app.setLang(it) })
        VSpace(6)
        PickField(app, app.t("currency"), Budget.CURRENCIES.map { Opt(it, it) }, b.currency(), { st.put("currency", it); app.commit() })
        VSpace(6)
        PickField(app, app.t("pickSize"), listOf("sm", "md", "lg").map { Opt(it, app.t("size_$it")) }, st.str("pickSize").ifEmpty { "sm" }, { st.put("pickSize", it); app.commit() })
    }

    SplitCard(app)

    CardBox {
        CardTitle(app.t("incomeSources")) { SoftBtn("+ " + app.t("addCategory"), { app.open { SourceForm(app, null) } }) }
        val srcs = b.list("incomeSources")
        if (srcs.isEmpty()) Empty(app.t("noSources"))
        srcs.forEach { s -> ListItem("🔁", C.bgInc, s.str("name"), b.freqLabel(s) + " · " + f.date(s.str("from")) + " → " + f.date(s.str("to")), f.money(s.num("amount")), onClick = { app.open { SourceForm(app, s) } }) }
    }

    CardBox {
        CardTitle(app.t("recExpTitle")) { SoftBtn("+ " + app.t("addCategory"), { app.open { RecExpForm(app, null) } }) }
        val rxs = b.list("recurringExpenses")
        if (rxs.isEmpty()) Empty(app.t("noRecExp"))
        rxs.forEach { rx ->
            ListItem("🔁", C.bgExp, rx.str("name"), b.freqLabel(rx) + " · " + b.catName(b.catById(rx.str("categoryId"))) + " · " + f.date(rx.str("from")) + " → " + f.date(rx.str("to")) +
                (b.accName(rx.str("accountId")).let { if (it.isNotEmpty()) " · $it" else "" }), "−" + f.money(rx.num("amount")), onClick = { app.open { RecExpForm(app, rx) } })
        }
    }

    CardBox {
        CardTitle(app.t("accTypes")) { SoftBtn("+ " + app.t("addCategory"), { app.open { AccTypeForm(app, null) } }) }
        Muted(app.t("accTypesHint"), size = 12)
        b.accountTypes().forEach { tp ->
            val n = b.list("accounts").count { b.accTypeOf(it).str("id") == tp.str("id") }
            ListItem(tp.str("icon"), if (tp.str("behavior") == "debt") Color(0xFFE3E6F3) else C.bgInc,
                b.typeName(tp) + if (tp.bool("builtin")) " (" + app.t("builtinType") + ")" else "",
                app.t("beh_" + tp.str("behavior")) + " · " + (if (n == 1) app.t("typeUsedBy1") else app.t("typeUsedBy", mapOf("n" to n))), onClick = { app.open { AccTypeForm(app, tp) } })
        }
    }

    CardBox {
        CardTitle(app.t("data"))
        Hint(app.t("localData"))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SmallBtn("⬇ " + app.t("exportJson"), onClick = onExportJson, modifier = Modifier.weight(1f))
            SmallBtn("⬆ " + app.t("importJson"), onClick = onImportJson, modifier = Modifier.weight(1f))
        }
    }

    LockCard(app, bioAvailable)

    CardBox {
        CardTitle(app.t("categories"))
        Muted(app.t("name") + " · " + app.t("plannedMonthly") + " (" + f.curSymbol() + ")", size = 12)
        Budget.GROUPS.forEach { g ->
            val list = b.cats().filter { it.str("group") == g }
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 10.dp)) {
                Text(Budget.GROUP_ICON[g] + " " + app.t("g_$g"), color = C.green, fontWeight = FontWeight.Bold, fontSize = 14.sp, modifier = Modifier.weight(1f))
                Chip(app.t("b_" + Budget.BUCKET_OF[g]), C.bucketBg(Budget.BUCKET_OF[g]), C.bucket(Budget.BUCKET_OF[g]))
            }
            list.forEachIndexed { i, c -> CatRow(app, c, i == 0, i == list.size - 1) }
            SmallBtn("+ " + app.t("addCategory"), onClick = { b.addCategory(g); app.commit() })
        }
    }
}

@Composable
private fun CatRow(app: AppState, c: Obj, first: Boolean, last: Boolean) {
    val b = app.b
    var name by remember(c, app.lang) { mutableStateOf(b.catName(c)) }
    var planned by remember(c) { mutableStateOf(if (c.num("planned") > 0) app.fmt.inNum(c.num("planned")) else "") }
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 2.dp)) {
        OutlinedTextField(name, { name = it }, Modifier.weight(1f).onFocusChanged { if (!it.isFocused && name != b.catName(c)) { b.renameCategory(c, name); name = b.catName(c); app.commit() } },
            singleLine = true, shape = RoundedCornerShape(10.dp), textStyle = androidx.compose.ui.text.TextStyle(fontSize = 14.sp))
        OutlinedTextField(planned, { planned = it }, Modifier.width(92.dp).padding(start = 4.dp).onFocusChanged {
            if (!it.isFocused) {
                val v = U.parseNum(planned)
                val nv = if (!v.isNaN() && v > 0) U.round2(v) else 0.0
                if (nv != c.num("planned")) { c.put("planned", nv); app.commit() }
                planned = if (nv > 0) app.fmt.inNum(nv) else ""
            }
        }, singleLine = true, shape = RoundedCornerShape(10.dp), placeholder = { Text(app.fmt.curSymbol()) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), textStyle = androidx.compose.ui.text.TextStyle(fontSize = 14.sp))
        IconBtn("▲", { b.moveCategory(c.str("id"), -1); app.commit() }, desc = app.t("moveUp"), enabled = !first)
        IconBtn("▼", { b.moveCategory(c.str("id"), 1); app.commit() }, desc = app.t("moveDown"), enabled = !last)
        IconBtn("🗑", {
            val n = b.list("transactions").count { it.str("categoryId") == c.str("id") } + b.list("moves").count { it.str("categoryId") == c.str("id") } + b.list("fuel").count { it.str("categoryId") == c.str("id") }
            if (n > 0) app.show(app.t("catInUse", mapOf("n" to n)))
            else app.open { ConfirmDialog(app, app.t("confirmDelete"), onYes = { b.deleteCategory(c.str("id")); app.commit(); app.close() }, onNo = { app.close() }) }
        }, desc = app.t("delete"))
    }
}

@Composable
private fun SplitCard(app: AppState) {
    val b = app.b; val f = app.fmt
    val vals = remember(app.rev) { Budget.BUCKETS.map { f.inNum(b.splitOf(it)) }.toMutableList() }
    var v0 by remember(app.rev) { mutableStateOf(vals[0]) }
    var v1 by remember(app.rev) { mutableStateOf(vals[1]) }
    var v2 by remember(app.rev) { mutableStateOf(vals[2]) }
    var err by remember { mutableStateOf("") }
    val sum = listOf(v0, v1, v2).sumOf { U.parseNum(it).let { x -> if (x.isNaN()) 0.0 else x } }
    CardBox {
        CardTitle(app.t("splitTitle"))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Field(app.t("b_needs"), v0, { v0 = it }, Modifier.weight(1f), number = true, suffix = "%")
            Field(app.t("b_wants"), v1, { v1 = it }, Modifier.weight(1f), number = true, suffix = "%")
            Field(app.t("b_save"), v2, { v2 = it }, Modifier.weight(1f), number = true, suffix = "%")
        }
        Muted(app.t("splitSum") + ": " + f.nf(sum, 1) + "%", size = 12)
        if (Math.abs(sum - 100) > 0.001) Text(app.t("err_split", mapOf("sum" to f.nf(sum, 1))), color = C.neg, fontSize = 12.sp)
        if (err.isNotEmpty()) Text(err, color = C.neg, fontSize = 12.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 6.dp)) {
            SmallBtn(app.t("resetSplit"), onClick = { b.settings["split"] = Json.obj("needs" to 50, "wants" to 30, "save" to 20); app.commit(); app.show(app.t("splitSaved")) }, modifier = Modifier.weight(1f))
            SmallBtn(app.t("save"), true, {
                val xs = listOf(v0, v1, v2).map { U.parseNum(it) }
                val s = xs.sum()
                if (xs.any { it.isNaN() || it < 0 } || Math.abs(s - 100) > 0.001) { err = app.t("err_split", mapOf("sum" to if (s.isNaN()) "?" else f.nf(s, 1))); return@SmallBtn }
                b.settings["split"] = Json.obj("needs" to xs[0], "wants" to xs[1], "save" to xs[2]); err = ""; app.commit(); app.show(app.t("splitSaved"))
            }, Modifier.weight(1f))
        }
    }
}

// ================================================================== PIN
@Composable
private fun LockCard(app: AppState, bioAvailable: Boolean) {
    app.rev
    val has = app.pinHash != null
    CardBox {
        CardTitle("🔒 " + app.t("lockTitle")) { Chip(if (has) app.t("lockOn") else app.t("lockOff"), if (has) C.bgInc else C.lavSoft) }
        Muted(app.t("lockHint"), size = 12)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 6.dp)) {
            SmallBtn(if (has) app.t("lockChange") else app.t("lockSet"), true, { app.open { PinSetForm(app) } }, Modifier.weight(1f))
            if (has) SmallBtn(app.t("lockRemove"), onClick = { app.open { PinRemoveForm(app) } }, modifier = Modifier.weight(1f))
        }
        if (has) Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 6.dp)) {
            Text(app.t("bioUse"), Modifier.weight(1f), fontSize = 14.sp, color = if (bioAvailable) C.ink else C.ink2)
            Switch(app.bioEnabled && bioAvailable, { app.bioEnabled = it }, enabled = bioAvailable)
        }
        if (has && !bioAvailable) Muted(app.t("bioUnavailable"), size = 12)
        if (has) Muted(app.t("pinForgotHint"), size = 12)
    }
}

@Composable
fun PinSetForm(app: AppState) {
    val has = app.pinHash != null
    var cur by remember { mutableStateOf("") }
    var p1 by remember { mutableStateOf("") }
    var p2 by remember { mutableStateOf("") }
    FormDialog(app, if (has) app.t("lockChange") else app.t("lockSet"), { app.close() }, onSubmit = {
        if (has && !Pin.verify(cur, app.pinHash)) return@FormDialog app.t("pinWrong")
        if (!Pin.valid(p1)) return@FormDialog app.t("pinShort")
        if (p1 != p2) return@FormDialog app.t("pinMismatch")
        app.setPin(Pin.hash(p1)); app.show(app.t("pinSaved")); null
    }) {
        if (has) Field(app.t("pinCurrent"), cur, { cur = it.filter(Char::isDigit).take(8) }, password = true, digitsOnly = true)
        Field(app.t("pinNew"), p1, { p1 = it.filter(Char::isDigit).take(8) }, password = true, digitsOnly = true)
        Field(app.t("pinRepeat"), p2, { p2 = it.filter(Char::isDigit).take(8) }, password = true, digitsOnly = true)
        Muted(app.t("pinForgotHint"), size = 12)
    }
}

@Composable
fun PinRemoveForm(app: AppState) {
    var cur by remember { mutableStateOf("") }
    FormDialog(app, app.t("lockRemove"), { app.close() }, onSubmit = {
        if (!Pin.verify(cur, app.pinHash)) return@FormDialog app.t("pinWrong")
        app.setPin(null); app.show(app.t("pinRemoved")); null
    }) { Field(app.t("pinCurrent"), cur, { cur = it.filter(Char::isDigit).take(8) }, password = true, digitsOnly = true) }
}

// ================================================================== Εισαγωγή Excel
@Composable
fun ImportDialog(app: AppState, io: ExcelIO, st: ExcelIO.State) {
    val b = app.b; val f = app.fmt
    var tick by remember { mutableStateOf(0) }
    tick
    val res = remember(tick) { io.build(st) }
    fun upd() { tick++ }
    val title = app.t("importXlsx") + " · " + when (st.target) { "entries" -> app.t("nav_entries"); "moves" -> app.t("nav_accounts"); else -> "MyCars" }
    FormDialog(app, title, { app.close() }, submitLabel = app.t("imp_do"), onSubmit = {
        if (res.error != null) return@FormDialog res.error
        if (res.count == 0) return@FormDialog if (res.bad > 0 && res.dup == 0) app.t("imp_allBad") else app.t("imp_nothing")
        io.apply(st, res)
        if (st.target == "moves") app.accId = st.opts["accountId"]
        if (st.target == "fuel") { if (app.carId != "all" && b.carById(app.carId) == null) app.carId = "all"; app.carPeriod = "all" }
        app.commit(); app.show(app.t("imp_done", mapOf("n" to res.count))); null
    }) {
        Muted(st.fileName, size = 12)
        if (st.sheets.size > 1) PickField(app, app.t("imp_sheet"), st.sheets.mapIndexed { i, s -> Opt(i.toString(), s.name) }, st.sheet.toString(), { st.sheet = it.toInt(); io.setupSheet(st); upd() })
        if (st.header < 0) { Text(app.t("imp_noHeader"), color = C.neg); return@FormDialog }
        if (st.saved) Hint(app.t("imp_saved"))
        GroupHeader(app.t("imp_columns"))
        val colOpts = listOf(Opt("-1", app.t("imp_none"))) + st.headers.mapIndexedNotNull { i, h -> if (h.isNotEmpty()) Opt(i.toString(), h) else null }
        @Composable fun fld(k: String) {
            val req = ExcelIO.FIELDS[st.target]!!.first { it.k == k }.req
            PickField(app, app.t("f_$k") + if (req) " *" else "", colOpts, (st.map[k] ?: -1).toString(), { st.map[k] = it.toInt(); upd() })
        }
        @Composable fun opt(k: String, label: String, pairs: List<Pair<String, String>>) {
            PickField(app, label, pairs.map { Opt(it.first, it.second) }, st.opts[k] ?: "", { st.opts[k] = it; upd() })
        }
        when (st.target) {
            "moves" -> {
                opt("accountId", app.t("imp_account"), b.list("accounts").map { it.str("id") to it.str("name") })
                fld("date"); fld("desc"); fld("desc2")
                opt("mode", app.t("imp_amountMode"), listOf("signed" to app.t("imp_signed"), "split" to app.t("imp_split")))
                if (st.opts["mode"] == "split") { fld("credit"); fld("debit") } else { fld("amount"); opt("sign", app.t("imp_positive"), listOf("credit" to app.t("credit"), "debit" to app.t("debit"))) }
            }
            "entries" -> {
                fld("date"); fld("amount"); fld("type"); fld("category"); fld("desc")
                if ((st.map["type"] ?: -1) < 0) opt("defType", app.t("imp_defType"), listOf("expense" to app.t("expense"), "income" to app.t("addIncome")))
                opt("unknown", app.t("imp_unknown"), listOf("create" to app.t("imp_unkCreate"), "map" to app.t("imp_unkMap")))
                if ((st.opts["unknown"] ?: "create") == "create") opt("unkGroup", app.t("imp_unkGroup"), Budget.GROUPS.map { it to app.t("g_$it") })
                PickField(app, app.t("imp_defCat"), catOptions(app), st.opts["defCat"] ?: "", { st.opts["defCat"] = it; upd() })
            }
            else -> {
                fld("car"); fld("datetime")
                if ((st.map["car"] ?: -1) < 0) opt("carId", app.t("imp_fixedCar"), listOf("" to "+ " + app.t("newCar") + ": " + st.fileName.ifEmpty { "Import" }) + b.list("cars").map { it.str("id") to it.str("name") })
                fld("liters"); fld("price"); fld("cost")
                opt("km", app.t("imp_kmMode"), listOf("distance" to app.t("distance"), "odo" to app.t("odoLong")))
                if (st.opts["km"] == "odo") fld("odo") else fld("distance")
                fld("note")
            }
        }
        GroupHeader(app.t("imp_preview"))
        if (res.error != null) { Text(res.error, color = C.neg); return@FormDialog }
        Chips {
            Chip(app.t("imp_willAdd") + ": " + (if (st.target == "entries") res.add.size else res.count), C.bgInc)
            Chip(app.t("imp_dup") + ": " + res.dup)
            Chip(app.t("imp_bad") + ": " + res.bad)
            if (res.rec.isNotEmpty()) Chip(app.t("imp_recurring") + ": " + res.rec.size, C.bgInc)
            if (res.rex.isNotEmpty()) Chip(app.t("imp_recExp") + ": " + res.rex.size, C.bgWants)
            if (res.cars.isNotEmpty()) Chip(app.t("imp_newCars") + ": " + res.cars.size + " (" + res.cars.joinToString(", ") { it.str("name") } + ")", C.bgWants)
        }
        if (res.newCats.isNotEmpty()) Hint(app.t("imp_newCats") + ": " + res.newCats.joinToString(", ") { it.str("name") + " (" + app.t("g_" + it.str("group")) + ", " + (res.newCatCounts[it.str("id")] ?: 0) + ")" })
        val sample = res.add.sortedByDescending { it.str("datetime").ifEmpty { it.str("date") } }.take(8)
        if (sample.isNotEmpty()) {
            Muted(app.t("imp_latest"), size = 12)
            sample.forEach { x ->
                when (st.target) {
                    "moves" -> Row { Text(f.date(x.str("date")) + "  " + x.str("desc"), Modifier.weight(1f), fontSize = 12.sp, maxLines = 1); Text(if (x.num("credit") != 0.0) "+" + f.money(x.num("credit")) else "−" + f.money(x.num("debit")), fontSize = 12.sp, color = if (x.num("credit") != 0.0) C.pos else C.neg) }
                    "entries" -> Row {
                        val cn = x.str("categoryId").let { id -> b.catById(id)?.let { b.catName(it) } ?: res.newCats.firstOrNull { it.str("id") == id }?.str("name") ?: "" }
                        Text(f.date(x.str("date")) + "  " + (if (x.str("type") == "income") app.t("addIncome") else app.t("expense")) + "  " + cn, Modifier.weight(1f), fontSize = 12.sp, maxLines = 1)
                        Text(f.money(x.num("amount")), fontSize = 12.sp)
                    }
                    else -> Row {
                        val info = res.fuelInfo[x.str("id")]
                        Text((info?.first?.str("name") ?: "") + "  " + f.dateTime(x.str("datetime")), Modifier.weight(1f), fontSize = 12.sp, maxLines = 1)
                        Text(f.nf(info?.second ?: 0.0, 0) + " km · " + f.nf(x.num("liters"), 2) + " L · " + f.money(x.num("cost")), fontSize = 12.sp)
                    }
                }
            }
        }
    }
}
