package gr.budget5030.core

import gr.budget5030.core.JV.Obj
import gr.budget5030.core.Sheets.cellDate
import gr.budget5030.core.Sheets.cellNum
import gr.budget5030.core.Sheets.cellText
import gr.budget5030.core.U.normText
import gr.budget5030.core.U.round2

/** Εξαγωγή/εισαγωγή Excel για Καταχωρίσεις, Λογαριασμούς και MyCars — ίδια λογική με τη web. */
class ExcelIO(private val b: Budget) {
    private fun t(k: String, v: Map<String, Any?> = emptyMap()) = b.t(k, v)

    // ================================================================== εξαγωγή
    /** target: entries | accounts | cars → (αρχείο, όνομα) ή null αν δεν υπάρχει τίποτα. */
    fun export(target: String): Pair<ByteArray, String>? {
        val sheets: List<OutSheet>
        val fname: String
        when (target) {
            "entries" -> {
                val rows = b.list("transactions").sortedBy { it.str("date") }.map { tr ->
                    val c = if (tr.str("type") == "expense") b.catById(tr.str("categoryId")) else null
                    listOf(tr.str("date"), if (tr.str("type") == "income") t("addIncome") else t("expense"), tr.num("amount"),
                        if (c != null) t("g_" + c.str("group")) else "", if (c != null) b.catName(c) else "", tr.str("note"))
                }
                val rec = b.list("incomeSources").map { s -> listOf(s.str("name"), s.num("amount"), b.freqLabel(s), s.str("from"), s.str("to")) }
                val rex = b.list("recurringExpenses").map { x -> listOf(x.str("name"), x.num("amount"), b.catName(b.catById(x.str("categoryId"))), b.freqLabel(x), x.str("from"), x.str("to"), b.accName(x.str("accountId"))) }
                sheets = listOf(
                    OutSheet(t("nav_entries"), listOf(Col(t("date"), 12, "date"), Col(t("type"), 10, "s"), Col(t("amount"), 12, "money"), Col(t("x_group"), 14, "s"), Col(t("category"), 28, "s"), Col(t("description"), 36, "s")), rows),
                    OutSheet(t("incomeSources"), listOf(Col(t("name"), 26, "s"), Col(t("amount"), 12, "money"), Col(t("frequency"), 14, "s"), Col(t("x_from"), 12, "date"), Col(t("x_to"), 12, "date")), rec),
                    OutSheet(t("recExpTitle"), listOf(Col(t("name"), 26, "s"), Col(t("amount"), 12, "money"), Col(t("category"), 26, "s"), Col(t("frequency"), 14, "s"), Col(t("x_from"), 12, "date"), Col(t("x_to"), 12, "date"), Col(t("payFromShort"), 20, "s")), rex),
                )
                fname = t("nav_entries")
            }
            "accounts" -> {
                sheets = b.list("accounts").map { acc ->
                    var bal = acc.num("opening")
                    val rows = mutableListOf<List<Any?>>(listOf(acc.str("openingDate"), t("opening"), null, null, bal, ""))
                    b.accountMoves(acc.str("id")).forEach { mv ->
                        bal = round2(bal + mv.num("credit") - mv.num("debit"))
                        val cat = when {
                            mv.bool("transferId") -> t("transferShort")
                            mv.str("categoryId") == "income" -> t("income")
                            mv.str("categoryId").isNotEmpty() -> b.catName(b.catById(mv.str("categoryId")))
                            else -> ""
                        }
                        rows.add(listOf(mv.str("date"), mv.str("desc"), mv.num("credit").takeIf { it != 0.0 }, mv.num("debit").takeIf { it != 0.0 }, bal, cat))
                    }
                    OutSheet(acc.str("name"), listOf(Col(t("date"), 12, "date"), Col(t("reason"), 40, "s"), Col(t("credit"), 12, "money"), Col(t("debit"), 12, "money"), Col(t("balance"), 13, "money"), Col(t("category"), 22, "s")), rows)
                }
                fname = t("nav_accounts")
            }
            else -> {
                val rows = mutableListOf<List<Any?>>()
                b.list("cars").forEach { car ->
                    b.carEntries(car.str("id")).forEach { r ->
                        rows.add(listOf(car.str("name"), r.f.str("datetime"), r.f.num("odo"), r.dist, r.f.num("liters"), r.f.num("price"), r.f.num("cost"), r.cons?.let { round2(it) }, r.f.str("note")))
                    }
                }
                sheets = listOf(OutSheet("MyCars", listOf(Col(t("car"), 18, "s"), Col(t("dateTime"), 16, "datetime"), Col(t("odoLong"), 11, "int"), Col(t("distance"), 10, "int"), Col(t("x_liters"), 9, "num"), Col(t("x_price"), 11, "num3"), Col(t("cost"), 11, "money"), Col("L/100km", 10, "num"), Col(t("note"), 30, "s")), rows))
                fname = "MyCars"
            }
        }
        if (sheets.isEmpty()) return null
        return Sheets.buildXlsx(sheets) to "$fname ${U.today()}.xlsx"
    }

    // ================================================================== εισαγωγή
    class Field(val k: String, val req: Boolean, val re: List<Regex>)

    companion object {
        private fun r(s: String) = Regex(s, RegexOption.IGNORE_CASE)
        val FIELDS = mapOf(
            "moves" to listOf(
                Field("date", true, listOf(r("εγγραφ|posting|booking"), r("ημ|date"))),
                Field("desc", true, listOf(r("περιγραφ|αιτιολογ|description|details"))),
                Field("desc2", false, listOf(r("σχόλι|comment|παρατηρ|reference"))),
                Field("amount", false, listOf(r("^ποσ[οό]|amount"))),
                Field("credit", false, listOf(r("πίστωσ|πιστωσ|credit"))),
                Field("debit", false, listOf(r("χρέωσ|χρεωσ|debit"))),
            ),
            "entries" to listOf(
                Field("date", true, listOf(r("ημ|date"))),
                Field("amount", true, listOf(r("^ποσ[οό]|amount"))),
                Field("type", false, listOf(r("τύπος|τυπος|type"))),
                Field("category", false, listOf(r("κατηγορ|category"))),
                Field("desc", false, listOf(r("περιγραφ|description|σημείω|note"))),
            ),
            "fuel" to listOf(
                Field("car", false, listOf(r("car|αυτοκίν|αυτοκιν|όχημα"))),
                Field("datetime", true, listOf(r("date|ημερ|ημ/"))),
                Field("liters", false, listOf(r("quantity|λίτρ|litre|liter|ποσότ"))),
                Field("price", false, listOf(r("price|τιμή|τιμη"))),
                Field("cost", false, listOf(r("cost|κόστ|κοστ|total"))),
                Field("distance", false, listOf(r("distance|απόστ|αποστ"))),
                Field("odo", false, listOf(r("odo|κοντέρ|κοντερ|mileage"))),
                Field("note", false, listOf(r("note|σημείω|σχόλι"))),
            ),
        )
    }

    /** Κατάσταση ενός διαλόγου εισαγωγής (όπως το st της web). */
    class State(val target: String, val sheets: List<Sheet>, val fileName: String) {
        var sheet = 0
        var header = -1
        var headers: List<String> = emptyList()
        val map = LinkedHashMap<String, Int>()
        val opts = LinkedHashMap<String, String>()
        var saved = false
    }

    class Result(
        val error: String? = null,
        val add: MutableList<Obj> = mutableListOf(),
        var dup: Int = 0, var bad: Int = 0, var count: Int = 0,
        val newCats: MutableList<Obj> = mutableListOf(),
        val newCatCounts: MutableMap<String, Int> = mutableMapOf(),
        val rec: MutableList<Obj> = mutableListOf(),
        val rex: MutableList<Obj> = mutableListOf(),
        val cars: MutableList<Obj> = mutableListOf(),
        /** για την προεπισκόπηση καυσίμων: id ανεφοδιασμού → (αυτοκίνητο, απόσταση) */
        val fuelInfo: MutableMap<String, Pair<Obj, Double>> = mutableMapOf(),
    )

    fun guessMap(target: String, headers: List<String>): LinkedHashMap<String, Int> {
        val map = LinkedHashMap<String, Int>(); val used = HashSet<Int>()
        FIELDS[target]!!.forEach { f ->
            map[f.k] = -1
            for (re in f.re) {
                val i = headers.indices.firstOrNull { ix -> ix !in used && headers[ix].isNotEmpty() && re.containsMatchIn(headers[ix]) } ?: -1
                if (i >= 0) { map[f.k] = i; used.add(i); break }
            }
        }
        return map
    }

    fun profileSig(target: String, headers: List<String>) = target + "|" + headers.joinToString("|") { normText(it) }

    fun open(target: String, sheets: List<Sheet>, fileName: String, preferAccId: String?): State {
        val st = State(target, sheets, fileName)
        if (target == "moves") {
            val acc = b.findById("accounts", preferAccId) ?: b.list("accounts").firstOrNull()
            if (acc != null) { val i = sheets.indexOfFirst { normText(it.name) == normText(acc.str("name")) }; if (i >= 0) st.sheet = i }
            if (preferAccId != null) st.opts["accountId"] = preferAccId
        }
        setupSheet(st)
        return st
    }

    fun setupSheet(st: State) {
        val rows = st.sheets[st.sheet].rows
        st.header = Sheets.detectHeader(rows)
        st.headers = if (st.header >= 0) rows[st.header].map { cellText(it) } else emptyList()
        val prof = b.settings.obj("importProfiles")?.obj(profileSig(st.target, st.headers))
        st.saved = prof != null
        val keepAcc = st.opts["accountId"]
        st.map.clear(); st.opts.clear()
        if (prof != null) {
            prof.obj("map")?.map?.forEach { (k, v) -> st.map[k] = Json.toNum(v).toInt() }
            prof.obj("opts")?.map?.forEach { (k, v) -> st.opts[k] = when (v) { is JV.Str -> v.v; JV.Null -> ""; else -> v.toString() } }
            FIELDS[st.target]!!.forEach { f -> if (!st.map.containsKey(f.k)) st.map[f.k] = -1 }
        } else {
            st.map.putAll(guessMap(st.target, st.headers))
            if (st.target == "moves") { st.opts["mode"] = if (st.map["credit"]!! >= 0 && st.map["debit"]!! >= 0) "split" else "signed"; st.opts["sign"] = "credit" }
            if (st.target == "fuel") st.opts["km"] = if (st.map["odo"]!! >= 0) "odo" else "distance"
            if (st.target == "entries") { st.opts["defType"] = "expense"; st.opts["unknown"] = "create"; st.opts["unkGroup"] = "wants" }
        }
        if (st.target == "moves") {
            val profAcc = prof?.obj("opts")?.str("accountId")?.takeIf { b.findById("accounts", it) != null }
            st.opts["accountId"] = keepAcc ?: profAcc ?: b.list("accounts").firstOrNull()?.str("id") ?: ""
        }
        if (st.target == "entries" && b.catById(st.opts["defCat"]) == null) st.opts["defCat"] = (b.cats().firstOrNull { it.str("group") == "needs" } ?: b.cats().firstOrNull())?.str("id") ?: ""
        if (st.target == "fuel" && b.carById(st.opts["carId"]) == null) st.opts["carId"] = b.list("cars").firstOrNull()?.str("id") ?: ""
    }

    private fun dataRows(st: State): List<List<Cell?>> =
        st.sheets[st.sheet].rows.drop(st.header + 1).filter { r -> r.any { c -> c != null && (c !is Cell.S || c.v.trim().isNotEmpty()) } }

    private fun multiset(keys: List<String>): HashMap<String, Int> { val m = HashMap<String, Int>(); keys.forEach { m[it] = (m[it] ?: 0) + 1 }; return m }

    fun build(st: State): Result {
        if (st.header < 0) return Result(error = t("imp_noHeader"))
        val map = st.map; val o = st.opts
        if (FIELDS[st.target]!!.any { it.req && (map[it.k] ?: -1) < 0 }) return Result(error = t("imp_need"))
        val rows = dataRows(st)
        fun get(r: List<Cell?>, k: String): Cell? { val i = map[k] ?: -1; return if (i >= 0) r.getOrNull(i) else null }
        val res = Result()
        when (st.target) {
            "moves" -> {
                if (if (o["mode"] == "split") !((map["credit"] ?: -1) >= 0 || (map["debit"] ?: -1) >= 0) else (map["amount"] ?: -1) < 0) return Result(error = t("imp_need"))
                val accId = o["accountId"] ?: ""
                val exist = multiset(b.list("moves").filter { it.str("accountId") == accId }.map { it.str("date") + "|" + Json.fmtNum(round2(it.num("credit") - it.num("debit"))) + "|" + normText(it.str("desc")) })
                rows.forEach { r ->
                    val dt = cellDate(get(r, "date")) ?: run { res.bad++; return@forEach }
                    var credit = 0.0; var debit = 0.0
                    if (o["mode"] == "split") {
                        credit = Math.abs(cellNum(get(r, "credit")).let { if (it.isNaN()) 0.0 else it })
                        debit = Math.abs(cellNum(get(r, "debit")).let { if (it.isNaN()) 0.0 else it })
                    } else {
                        val a = cellNum(get(r, "amount"))
                        if (a.isNaN()) { res.bad++; return@forEach }
                        val v = Math.abs(a)
                        if ((a > 0) == (o["sign"] != "debit")) credit = v else debit = v
                    }
                    credit = round2(credit); debit = round2(debit)
                    if (credit == 0.0 && debit == 0.0) { res.bad++; return@forEach }
                    var desc = cellText(get(r, "desc"))
                    val d2 = cellText(get(r, "desc2"))
                    if (d2.isNotEmpty()) desc = if (desc.isNotEmpty()) "$desc · $d2" else d2
                    desc = desc.take(200)
                    val key = dt.take(10) + "|" + Json.fmtNum(round2(credit - debit)) + "|" + normText(desc)
                    if ((exist[key] ?: 0) > 0) { exist[key] = exist[key]!! - 1; res.dup++; return@forEach }
                    res.add.add(Json.obj("date" to dt.take(10), "desc" to desc, "credit" to credit, "debit" to debit))
                }
                res.count = res.add.size
            }
            "entries" -> {
                val exist = multiset(b.list("transactions").map { it.str("date") + "|" + it.str("type") + "|" + Json.fmtNum(round2(it.num("amount"))) + "|" + normText(it.str("note")) })
                val byName = HashMap<String, String>()
                b.cats().forEach { c ->
                    byName[normText(b.catName(c))] = c.str("id")
                    val k = c.str("key")
                    if (k.isNotEmpty()) { byName[normText(I18n.t("el", "cat.$k"))] = c.str("id"); byName[normText(I18n.t("en", "cat.$k"))] = c.str("id") }
                }
                val newCats = LinkedHashMap<String, Obj>()
                rows.forEach { r ->
                    val dt = cellDate(get(r, "date"))
                    var a = cellNum(get(r, "amount"))
                    if (dt == null || a.isNaN() || a == 0.0) { res.bad++; return@forEach }
                    val type = if ((map["type"] ?: -1) >= 0) (if (Regex("έσοδ|εσοδ|income", RegexOption.IGNORE_CASE).containsMatchIn(cellText(get(r, "type")))) "income" else "expense")
                    else if (a < 0) "expense" else (o["defType"]?.ifEmpty { null } ?: "expense")
                    a = round2(Math.abs(a))
                    var categoryId: String? = null
                    if (type == "expense") {
                        val cname = cellText(get(r, "category"))
                        categoryId = if (cname.isNotEmpty()) byName[normText(cname)] else null
                        if (categoryId == null && cname.isNotEmpty() && (o["unknown"] ?: "create").ifEmpty { "create" } == "create") {
                            val kk = normText(cname)
                            val nc = newCats.getOrPut(kk) {
                                Json.obj("id" to U.uid(), "key" to null, "group" to (o["unkGroup"].takeIf { it in Budget.GROUPS } ?: "wants"), "name" to cname, "planned" to 0)
                            }
                            res.newCatCounts[nc.str("id")] = (res.newCatCounts[nc.str("id")] ?: 0) + 1
                            categoryId = nc.str("id")
                        }
                        if (categoryId == null) categoryId = o["defCat"]?.ifEmpty { null }
                    }
                    if (type == "expense" && categoryId == null) { res.bad++; return@forEach }
                    val note = cellText(get(r, "desc")).take(200)
                    val key = dt.take(10) + "|" + type + "|" + Json.fmtNum(a) + "|" + normText(note)
                    if ((exist[key] ?: 0) > 0) { exist[key] = exist[key]!! - 1; res.dup++; return@forEach }
                    res.add.add(Json.obj("type" to type, "date" to dt.take(10), "amount" to a, "categoryId" to categoryId, "note" to note))
                }
                val usedIds = res.add.map { it.str("categoryId") }.toSet()
                res.newCats.addAll(newCats.values.filter { it.str("id") in usedIds })
                // επαναλαμβανόμενα από άλλα φύλλα (αρχείο εξαγωγής της εφαρμογής)
                fun freqOf(ft: String): Double { var every = 1.0; Budget.FREQS.forEach { n -> val k = "fq_" + Json.fmtNum(n); if (normText(ft) == normText(I18n.t("el", k)) || normText(ft) == normText(I18n.t("en", k))) every = n }; return every }
                st.sheets.forEachIndexed { si, sh ->
                    if (si == st.sheet) return@forEachIndexed
                    val hi = Sheets.detectHeader(sh.rows)
                    if (hi < 0) return@forEachIndexed
                    val hd = sh.rows[hi].map { cellText(it) }
                    val fi = hd.indexOfFirst { Regex("συχνότ|συχνοτ|frequency", RegexOption.IGNORE_CASE).containsMatchIn(it) }
                    if (fi < 0) return@forEachIndexed
                    fun ix(re: String) = hd.indexOfFirst { Regex(re, RegexOption.IGNORE_CASE).containsMatchIn(it) }
                    val ci = ix("κατηγορ|category")
                    val ni = ix("^(όνομα|ονομα|name)$"); val ai = ix("^(ποσό|ποσο|amount)$"); val fr = ix("^(από|απο|from)$"); val to = ix("^(έως|εως|until|to)$")
                    fun at(r: List<Cell?>, i: Int) = if (i >= 0) r.getOrNull(i) else null
                    if (ci >= 0) {
                        val ac = ix("λογαριασμ|account|πληρωμ")
                        val ex = multiset(b.list("recurringExpenses").map { normText(it.str("name")) + "|" + Json.fmtNum(round2(it.num("amount"))) + "|" + it.str("from") })
                        sh.rows.drop(hi + 1).forEach { r ->
                            val name = cellText(at(r, ni)); val amount = round2(cellNum(at(r, ai)).let { if (it.isNaN()) 0.0 else it }); val from = (cellDate(at(r, fr)) ?: "").take(10)
                            if (name.isEmpty() || amount <= 0 || from.isEmpty()) return@forEach
                            val key = normText(name) + "|" + Json.fmtNum(amount) + "|" + from
                            if ((ex[key] ?: 0) > 0) { ex[key] = ex[key]!! - 1; return@forEach }
                            val categoryId = byName[normText(cellText(at(r, ci)))] ?: o["defCat"] ?: ""
                            val an = normText(if (ac >= 0) cellText(at(r, ac)) else "")
                            val acc = if (an.isNotEmpty()) b.list("accounts").firstOrNull { normText(it.str("name")) == an } else null
                            res.rex.add(Json.obj("name" to name, "amount" to amount, "categoryId" to categoryId, "every" to freqOf(cellText(at(r, fi))), "from" to from,
                                "to" to (if (to >= 0) (cellDate(at(r, to)) ?: "").take(10) else ""), "accountId" to (acc?.str("id") ?: "")))
                        }
                        return@forEachIndexed
                    }
                    val ex = multiset(b.list("incomeSources").map { normText(it.str("name")) + "|" + Json.fmtNum(round2(it.num("amount"))) + "|" + it.str("from") })
                    sh.rows.drop(hi + 1).forEach { r ->
                        val name = cellText(at(r, ni)); val amount = round2(cellNum(at(r, ai)).let { if (it.isNaN()) 0.0 else it }); val from = (cellDate(at(r, fr)) ?: "").take(10)
                        if (name.isEmpty() || amount <= 0 || from.isEmpty()) return@forEach
                        val key = normText(name) + "|" + Json.fmtNum(amount) + "|" + from
                        if ((ex[key] ?: 0) > 0) { ex[key] = ex[key]!! - 1; return@forEach }
                        res.rec.add(Json.obj("name" to name, "amount" to amount, "every" to freqOf(cellText(at(r, fi))), "from" to from, "to" to (if (to >= 0) (cellDate(at(r, to)) ?: "").take(10) else "")))
                    }
                }
                res.count = res.add.size + res.rec.size + res.rex.size
            }
            else -> {
                if ((map[if (o["km"] == "odo") "odo" else "distance"] ?: -1) < 0) return Result(error = t("imp_need"))
                class Row(val dt: String, val l: Double, val p: Double, val c: Double, val km: Double, val note: String)
                val groups = LinkedHashMap<String, Pair<String?, MutableList<Row>>>()
                rows.forEach { r ->
                    val dt = cellDate(get(r, "datetime")) ?: run { res.bad++; return@forEach }
                    var carName: String? = null
                    val key: String
                    if ((map["car"] ?: -1) >= 0) { carName = cellText(get(r, "car")); if (carName.isEmpty()) { res.bad++; return@forEach }; key = "n:" + normText(carName) }
                    else key = "id:" + (o["carId"] ?: "")
                    var l = cellNum(get(r, "liters")); var p = cellNum(get(r, "price")); var c = cellNum(get(r, "cost"))
                    fun pos(x: Double) = !x.isNaN() && x > 0
                    if (!pos(l) && pos(p) && pos(c)) l = c / p
                    if (!pos(c) && pos(p) && pos(l)) c = p * l
                    if (!pos(p) && pos(l) && pos(c)) p = c / l
                    val km = cellNum(get(r, if (o["km"] == "odo") "odo" else "distance"))
                    if (!pos(l) || !pos(c) || !pos(km)) { res.bad++; return@forEach }
                    groups.getOrPut(key) { carName to mutableListOf() }.second.add(Row(dt, round2(l), U.round3(p), round2(c), km, cellText(get(r, "note")).take(200)))
                }
                groups.forEach { (key, g) ->
                    var car = if (key.startsWith("n:")) b.list("cars").firstOrNull { "n:" + normText(it.str("name")) == key } else b.carById(o["carId"])
                    val isNew = car == null
                    if (car == null) car = Json.obj("id" to U.uid(), "name" to (g.first ?: st.fileName.ifEmpty { "Import" }.replace(Regex("\\.[^.]+$"), "")), "startOdo" to 0)
                    var startOdo = car.num("startOdo")
                    data class P(val dt: String, val odo: Double, val l: Double)
                    val pool = if (isNew) mutableListOf() else b.list("fuel").filter { it.str("carId") == car.str("id") }.map { P(it.str("datetime"), it.num("odo"), it.num("liters")) }.toMutableList()
                    val exist = multiset(pool.map { it.dt.take(16) + "|" + Json.fmtNum(round2(it.l)) })
                    val sorted = g.second.sortedBy { it.dt }
                    var added = 0
                    sorted.forEachIndexed { i, r ->
                        val k = r.dt.take(16) + "|" + Json.fmtNum(r.l)
                        if ((exist[k] ?: 0) > 0) { exist[k] = exist[k]!! - 1; res.dup++; return@forEachIndexed }
                        val odo: Double
                        if (o["km"] == "odo") odo = Math.round(r.km).toDouble()
                        else if (isNew && i == 0 && (r.l / r.km) * 100 < 1) { startOdo = Math.round(r.km).toDouble(); odo = startOdo }
                        else {
                            var prev = startOdo; var best = ""
                            pool.forEach { x -> if (x.dt <= r.dt && x.dt >= best) { best = x.dt; prev = x.odo } }
                            odo = Math.round(prev + r.km).toDouble()
                        }
                        var prevOdo = startOdo; var bestDt = ""
                        pool.forEach { x -> if (x.dt <= r.dt && x.dt >= bestDt) { bestDt = x.dt; prevOdo = x.odo } }
                        pool.add(P(r.dt, odo, r.l))
                        added++
                        val f = Json.obj("id" to U.uid(), "carId" to car.str("id"), "datetime" to r.dt.take(16), "odo" to odo, "liters" to r.l, "price" to r.p, "cost" to r.c, "note" to r.note, "categoryId" to null)
                        res.add.add(f)
                        res.fuelInfo[f.str("id")] = car to (odo - prevOdo)
                    }
                    if (isNew) { car.put("startOdo", startOdo); if (added > 0) res.cars.add(car) }
                }
                res.count = res.add.size
            }
        }
        return res
    }

    /** Εφαρμογή στα δεδομένα + αποθήκευση της αντιστοίχισης για την επόμενη φορά. */
    fun apply(st: State, r: Result, now: Long = System.currentTimeMillis()) {
        when (st.target) {
            "moves" -> r.add.forEachIndexed { i, x ->
                b.add("moves", Json.obj("id" to U.uid(), "accountId" to st.opts["accountId"], "date" to x.str("date"), "desc" to x.str("desc"), "credit" to x.num("credit"), "debit" to x.num("debit"), "categoryId" to null, "transferId" to null, "created" to now + i))
            }
            "entries" -> {
                r.newCats.forEach { b.add("categories", it) }
                r.add.forEach { x -> b.add("transactions", Json.obj("id" to U.uid(), "type" to x.str("type"), "date" to x.str("date"), "amount" to x.num("amount"), "categoryId" to x["categoryId"], "note" to x.str("note"))) }
                r.rec.forEach { x -> b.add("incomeSources", Json.obj("id" to U.uid(), "name" to x.str("name"), "amount" to x.num("amount"), "every" to x["every"], "from" to x.str("from"), "to" to x.str("to"))) }
                r.rex.forEach { x -> b.add("recurringExpenses", Json.obj("id" to U.uid(), "name" to x.str("name"), "amount" to x.num("amount"), "categoryId" to x.str("categoryId"), "every" to x["every"], "from" to x.str("from"), "to" to x.str("to"), "accountId" to x.str("accountId"), "skipped" to JV.Arr())) }
            }
            else -> {
                r.cars.forEach { b.add("cars", it) }
                r.add.forEach { b.add("fuel", it) }
            }
        }
        val profiles = b.settings.obj("importProfiles") ?: JV.Obj().also { b.settings["importProfiles"] = it }
        profiles[profileSig(st.target, st.headers)] = Json.obj(
            "map" to JV.Obj(LinkedHashMap(st.map.mapValues { JV.Num(it.value.toDouble()) })),
            "opts" to JV.Obj(LinkedHashMap(st.opts.mapValues { JV.Str(it.value) as JV })),
        )
    }
}
