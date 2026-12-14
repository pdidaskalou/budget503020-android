package gr.budget5030.core

import gr.budget5030.core.JV.Obj
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

/**
 * Τα δεδομένα του χρήστη (ίδια μορφή JSON με τη web εφαρμογή 2.0.0) και όλοι οι
 * υπολογισμοί. Οι συναρτήσεις αντιστοιχούν μία προς μία σε εκείνες της web.
 */
class Budget(var d: Obj, var lang: String = "el") {

    companion object {
        val GROUPS = listOf("needs", "wants", "savings", "invest", "debt")
        val BUCKETS = listOf("needs", "wants", "save")
        val BUCKET_OF = mapOf("needs" to "needs", "wants" to "wants", "savings" to "save", "invest" to "save", "debt" to "save")
        val GROUP_ICON = mapOf("needs" to "🏠", "wants" to "🎉", "savings" to "🐷", "invest" to "📈", "debt" to "💳", "income" to "💶")
        val GOAL_TYPES = listOf("debt", "emergency", "invest", "purchase", "other")
        val GOAL_ICON = mapOf("debt" to "💳", "emergency" to "🛟", "invest" to "📈", "purchase" to "🛒", "other" to "🎯")
        val CURRENCIES = listOf("EUR", "USD", "GBP", "CHF", "BGN", "RON", "PLN", "CZK", "HUF", "SEK", "NOK", "DKK", "TRY", "CAD", "AUD", "JPY")
        val DEFAULT_CATS = listOf(
            "rent" to "needs", "utilities" to "needs", "groceries" to "needs", "clothing" to "needs", "commute" to "needs", "kids" to "needs",
            "home" to "needs", "bills" to "needs", "transport" to "needs", "health" to "needs", "taxes" to "needs",
            "travel" to "wants", "luxclothing" to "wants", "fun" to "wants", "eatout" to "wants", "luxcars" to "wants", "subs" to "wants",
            "savings" to "savings", "emergency" to "savings", "invest" to "invest", "debt" to "debt",
        )
        const val WEEKLY = 0.25
        val FREQS = listOf(WEEKLY, 1.0, 3.0, 6.0, 12.0)
        val TYPE_ICONS = listOf("🏦", "💳", "💶", "💵", "🪙", "💰", "🐷", "👛", "🚗", "⛽", "🏍️", "🏠", "🔌", "📱", "🛒", "🍽️", "✈️", "🎓", "👶", "🏥", "💼", "🏪", "🎁", "📈", "🧾", "🔒", "🌍", "⚽", "🐶", "⭐")
        val CARD_COLORS = listOf(
            "navy" to "#22305a", "blue" to "#1d5fa8", "sky" to "#0a6690", "teal" to "#0d655e", "green" to "#2a6830", "olive" to "#56601a",
            "brown" to "#7a4a1e", "orange" to "#9a4208", "red" to "#b0261e", "wine" to "#8e2450", "purple" to "#6b3fa0", "slate" to "#455a64",
        )
        val BUCKET_HEX = mapOf("needs" to "#2f6db5", "wants" to "#e09a00", "save" to "#9a6be0")
        const val INCOME_HEX = "#00a888"
        private fun builtinTypes() = listOf(
            Json.obj("id" to "bank", "name" to "", "icon" to "🏦", "behavior" to "balance", "builtin" to true),
            Json.obj("id" to "card", "name" to "", "icon" to "💳", "behavior" to "debt", "builtin" to true),
        )

        fun colorHex(k: String?): String = CARD_COLORS.firstOrNull { it.first == k }?.second ?: ""

        fun defaultData(lang: String): Obj = Json.obj(
            "schema" to 1,
            "settings" to Json.obj("lang" to lang, "currency" to "EUR", "split" to Json.obj("needs" to 50, "wants" to 30, "save" to 20), "fuelCat" to null),
            "categories" to JV.Arr(DEFAULT_CATS.map { (k, g) -> Json.obj("id" to U.uid(), "key" to k, "group" to g, "name" to "", "planned" to 0) }.toMutableList()),
            "incomeSources" to JV.Arr(), "recurringExpenses" to JV.Arr(), "transactions" to JV.Arr(), "accounts" to JV.Arr(),
            "moves" to JV.Arr(), "cars" to JV.Arr(), "fuel" to JV.Arr(), "goals" to JV.Arr(),
        )

        /** Δέχεται το αρχείο εξαγωγής ({app, exported, data}) ή σκέτα τα δεδομένα. null αν δεν είναι έγκυρο. */
        fun fromImport(text: String): Obj? {
            val v = try { Json.parse(text) } catch (e: Exception) { return null }
            val o = v as? Obj ?: return null
            val dd = if (o.obj("data") != null && o.str("app") == "budget-503020") o.obj("data")!! else o
            if (dd.arr("categories") == null) return null
            return dd
        }

        fun exportText(d: Obj, now: Instant = Instant.now()): String {
            val payload = Json.obj("app" to "budget-503020", "exported" to isoMillis(now), "data" to d)
            return Json.stringify(payload, 2)
        }

        /** new Date().toISOString(): 2026-12-14T12:00:00.000Z */
        fun isoMillis(now: Instant): String {
            val s = now.atOffset(ZoneOffset.UTC)
            return "%04d-%02d-%02dT%02d:%02d:%02d.%03dZ".format(s.year, s.monthValue, s.dayOfMonth, s.hour, s.minute, s.second, s.nano / 1_000_000)
        }
    }

    // ------------------------------------------------------------------ πρόσβαση
    fun list(k: String): MutableList<Obj> {
        val a = d.arr(k) ?: JV.Arr().also { d[k] = it }
        @Suppress("UNCHECKED_CAST")
        return a.items.filterIsInstance<Obj>().toMutableList()
    }
    fun arr(k: String): JV.Arr = d.arr(k) ?: JV.Arr().also { d[k] = it }
    fun add(k: String, o: Obj) { arr(k).items.add(o) }
    fun removeWhere(k: String, pred: (Obj) -> Boolean) { arr(k).items.removeAll { it is Obj && pred(it) } }
    fun findById(k: String, id: String?): Obj? = if (id == null) null else arr(k).items.firstOrNull { it is Obj && it.str("id") == id } as? Obj

    val settings: Obj get() = d.obj("settings") ?: Obj().also { d["settings"] = it }
    val split: Obj get() = settings.obj("split") ?: Json.obj("needs" to 50, "wants" to 30, "save" to 20).also { settings["split"] = it }
    fun currency(): String = settings.str("currency").ifEmpty { "EUR" }
    fun fmt(): Fmt = Fmt(lang, currency())

    fun t(key: String, vars: Map<String, Any?> = emptyMap()): String = I18n.t(lang, key, vars)

    // ------------------------------------------------------------------ κανονικοποίηση
    fun normalize(): Budget {
        listOf("categories", "incomeSources", "recurringExpenses", "transactions", "accounts", "moves", "cars", "fuel", "goals").forEach { k ->
            if (d.arr(k) == null) d[k] = JV.Arr()
        }
        if (d.obj("settings") == null) d["settings"] = Obj()
        val st = settings
        if (st.str("lang").isEmpty()) st.put("lang", lang)
        if (st.str("currency").isEmpty()) st.put("currency", "EUR")
        if (st.obj("split") == null) st["split"] = Json.obj("needs" to 50, "wants" to 30, "save" to 20)
        val types = (d.arr("accountTypes")?.items ?: mutableListOf()).filter { it is Obj && it.str("id").isNotEmpty() }.toMutableList()
        builtinTypes().forEachIndexed { i, b -> if (types.none { (it as Obj).str("id") == b.str("id") }) types.add(minOf(i, types.size), b) }
        d["accountTypes"] = JV.Arr(types)
        types.forEach { x ->
            val tp = x as Obj
            val b = builtinTypes().firstOrNull { it.str("id") == tp.str("id") }
            if (b != null) { tp.put("behavior", b.str("behavior")); tp.put("builtin", true) }
            else { tp.put("builtin", false); if (tp.str("behavior") != "debt") tp.put("behavior", "balance") }
            if (tp["name"] !is JV.Str) tp.put("name", "")
            if (!tp.bool("icon")) tp.put("icon", if (tp.str("behavior") == "debt") "💳" else "🏦")
        }
        list("goals").forEach { g -> if (g.arr("history") == null) g["history"] = JV.Arr() }
        list("recurringExpenses").forEach { rx ->
            if (rx.arr("skipped") == null) rx["skipped"] = JV.Arr()
            if (rx.numOrNaN("every") !in FREQS) rx.put("every", 1)
        }
        list("incomeSources").forEach { s ->
            val from = s.str("from")
            if (from.length == 7) s.put("from", "$from-01")
            if (s.str("from").isEmpty()) s.put("from", "2000-01-01")
            val to = s.str("to")
            if (to.length == 7) s.put("to", to + "-" + U.pad(U.daysInMonth(to)))
            if (s.numOrNaN("every") !in FREQS) s.put("every", 1)
        }
        if (!d.bool("schema")) d.put("schema", 1)
        return this
    }

    // ------------------------------------------------------------------ κατηγορίες
    fun cats(): List<Obj> = list("categories")
    fun catsInGroupOrder(): List<Obj> = GROUPS.flatMap { g -> cats().filter { it.str("group") == g } }
    fun catById(id: String?): Obj? = if (id.isNullOrEmpty()) null else cats().firstOrNull { it.str("id") == id }
    fun catName(c: Obj?): String = if (c == null) "—" else c.str("name").ifEmpty { t("cat." + c.str("key")) }
    fun catBucket(c: Obj?): String? = if (c == null) null else BUCKET_OF[c.str("group")]

    // ------------------------------------------------------------------ είδη λογαριασμών
    fun accountTypes(): List<Obj> = list("accountTypes").ifEmpty { builtinTypes() }
    fun accTypeOf(a: Obj?): Obj { val ts = accountTypes(); return ts.firstOrNull { it.str("id") == a?.str("kind") } ?: ts[0] }
    fun typeById(id: String?): Obj? = accountTypes().firstOrNull { it.str("id") == id }
    fun typeName(tp: Obj?): String = tp?.str("name")?.ifEmpty { null } ?: when (tp?.str("id")) { "card" -> t("card"); "bank" -> t("bank"); else -> "" }
    fun typeLabel(tp: Obj): String = (if (tp.str("icon").isNotEmpty()) tp.str("icon") + " " else "") + typeName(tp)
    fun isDebtAcc(a: Obj?): Boolean = accTypeOf(a).str("behavior") == "debt"

    // ------------------------------------------------------------------ επαναλαμβανόμενα
    private fun freqOf(s: Obj): Double = s.numOrNaN("every").let { if (it in FREQS) it else 1.0 }

    fun sourceOccurrences(s: Obj, m: String): List<String> {
        if (s.numOrNaN("every") != WEEKLY) return listOfNotNull(sourceOccurrence(s, m))
        val from = s.str("from")
        if (from.isEmpty() || m < from.take(7)) return emptyList()
        val f = LocalDate.parse(from.take(10))
        val ms = LocalDate.parse("$m-01")
        val me = ms.withDayOfMonth(ms.lengthOfMonth())
        val days = java.time.temporal.ChronoUnit.DAYS.between(f, ms)
        var x = f.plusDays(maxOf(0L, Math.ceil(days / 7.0).toLong()) * 7)
        val out = mutableListOf<String>()
        val to = s.str("to")
        while (!x.isAfter(me)) {
            val ds = x.toString()
            if (to.isNotEmpty() && ds > to) break
            out.add(ds)
            x = x.plusDays(7)
        }
        return out
    }

    fun sourceOccurrence(s: Obj, m: String): String? {
        if (s.numOrNaN("every") == WEEKLY) return sourceOccurrences(s, m).firstOrNull()
        val from = s.str("from")
        if (from.isEmpty()) return null
        val fm = from.take(7)
        if (m < fm) return null
        val every = freqOf(s).toInt()
        if (U.monthDiff(fm, m) % every != 0) return null
        val dayFrom = from.substring(8.coerceAtMost(from.length), 10.coerceAtMost(from.length)).toIntOrNull() ?: 1
        val day = minOf(if (dayFrom == 0) 1 else dayFrom, U.daysInMonth(m))
        val occ = m + "-" + U.pad(day)
        val to = s.str("to")
        if (to.isNotEmpty() && occ > to) return null
        return occ
    }

    fun freqLabel(s: Obj): String {
        val f = freqOf(s)
        return t("fq_" + Json.fmtNum(f))
    }

    // ------------------------------------------------------------------ έσοδα / έξοδα
    data class IncomeItem(val label: String, var amount: Double, val kind: String, val ref: String, val date: String, var count: Int = 1, val freq: String = "")
    data class Expense(val src: String, val ref: String, val date: String, val amount: Double, val cat: Obj?, val label: String, val expected: Boolean = false)
    data class Expected(val rx: Obj, val occ: String, val amount: Double, val cat: Obj?)

    fun monthIncome(m: String): Pair<List<IncomeItem>, Double> {
        val items = mutableListOf<IncomeItem>()
        list("incomeSources").forEach { s ->
            val occ = sourceOccurrences(s, m)
            if (occ.isNotEmpty()) items.add(IncomeItem(s.str("name"), U.round2(occ.size * s.num("amount")), "recurring", s.str("id"), occ[0], occ.size, freqLabel(s)))
        }
        list("transactions").forEach { tr ->
            val date = tr.str("date")
            if (tr.str("type") == "income" && date.isNotEmpty() && date.take(7) == m)
                items.add(IncomeItem(tr.str("note").ifEmpty { t("income") }, tr.num("amount"), "entry", tr.str("id"), date))
        }
        list("moves").forEach { mv ->
            val date = mv.str("date")
            if (mv.str("categoryId") == "income" && !mv.bool("transferId") && date.isNotEmpty() && date.take(7) == m)
                items.add(IncomeItem(mv.str("desc").ifEmpty { t("income") }, U.round2(mv.num("credit") - mv.num("debit")), "move", mv.str("id"), date))
        }
        return items to U.round2(items.sumOf { it.amount })
    }

    fun recurConfirmed(rx: Obj, occ: String): Boolean {
        val id = rx.str("id")
        return list("transactions").any { it.str("recurId") == id && it.str("recurOcc") == occ } ||
            list("moves").any { it.str("recurId") == id && it.str("recurOcc") == occ }
    }

    fun skipped(rx: Obj): List<String> = rx.arr("skipped")?.items?.mapNotNull { (it as? JV.Str)?.v } ?: emptyList()

    fun expectedFor(m: String): List<Expected> {
        val out = mutableListOf<Expected>()
        list("recurringExpenses").forEach { rx ->
            sourceOccurrences(rx, m).forEach { occ ->
                if (occ in skipped(rx) || recurConfirmed(rx, occ)) return@forEach
                out.add(Expected(rx, occ, rx.num("amount"), catById(rx.str("categoryId"))))
            }
        }
        return out
    }

    fun accName(id: String?): String = findById("accounts", id)?.str("name") ?: ""
    fun carById(id: String?): Obj? = findById("cars", id)

    fun monthExpenses(m: String): List<Expense> {
        val out = mutableListOf<Expense>()
        expectedFor(m).forEach { e -> out.add(Expense("expected", e.rx.str("id"), e.occ, e.amount, e.cat, e.rx.str("name"), true)) }
        list("transactions").forEach { tr ->
            val date = tr.str("date")
            if (tr.str("type") == "expense" && date.isNotEmpty() && date.take(7) == m)
                out.add(Expense("entry", tr.str("id"), date, tr.num("amount"), catById(tr.str("categoryId")), tr.str("note")))
        }
        list("moves").forEach { mv ->
            val date = mv.str("date"); val cid = mv.str("categoryId")
            if (!mv.bool("transferId") && cid.isNotEmpty() && cid != "income" && date.isNotEmpty() && date.take(7) == m)
                out.add(Expense("move", mv.str("id"), date, U.round2(mv.num("debit") - mv.num("credit")), catById(cid), mv.str("desc")))
        }
        list("fuel").forEach { f ->
            val dt = f.str("datetime")
            if (f.str("categoryId").isNotEmpty() && dt.isNotEmpty() && dt.take(7) == m) {
                val car = carById(f.str("carId"))
                out.add(Expense("fuel", f.str("id"), dt.take(10), f.num("cost"), catById(f.str("categoryId")), t("refuel") + (if (car != null) " · " + car.str("name") else "")))
            }
        }
        return out
    }

    class Summary(
        var income: Double = 0.0,
        val incomeItems: MutableList<IncomeItem> = mutableListOf(),
        val expenses: MutableList<Expense> = mutableListOf(),
        val byBucket: MutableMap<String, Double> = mutableMapOf("needs" to 0.0, "wants" to 0.0, "save" to 0.0),
        val byCat: LinkedHashMap<String, Double> = LinkedHashMap(),
        var out: Double = 0.0,
        var left: Double = 0.0,
    )

    fun monthSummary(m: String): Summary {
        val (items, total) = monthIncome(m)
        val exp = monthExpenses(m)
        val s = Summary(income = total)
        s.incomeItems.addAll(items); s.expenses.addAll(exp)
        exp.forEach { e ->
            val b = catBucket(e.cat)
            if (b != null) s.byBucket[b] = s.byBucket[b]!! + e.amount
            val k = e.cat?.str("id") ?: "_"
            s.byCat[k] = (s.byCat[k] ?: 0.0) + e.amount
        }
        BUCKETS.forEach { b -> s.byBucket[b] = U.round2(s.byBucket[b]!!) }
        s.out = U.round2(s.byBucket["needs"]!! + s.byBucket["wants"]!! + s.byBucket["save"]!!)
        s.left = U.round2(s.income - s.out)
        return s
    }

    fun periodSummary(months: List<String>): Summary {
        val agg = Summary()
        val rec = HashMap<String, IncomeItem>()
        months.forEach { m ->
            val sm = monthSummary(m)
            agg.income += sm.income
            sm.incomeItems.forEach { it0 ->
                if (it0.kind == "recurring" && months.size > 1) {
                    val r = rec.getOrPut(it0.ref) { it0.copy(amount = 0.0, count = 0).also { agg.incomeItems.add(it) } }
                    r.amount += it0.amount; r.count++
                } else agg.incomeItems.add(it0)
            }
            agg.expenses.addAll(sm.expenses)
            BUCKETS.forEach { b -> agg.byBucket[b] = agg.byBucket[b]!! + sm.byBucket[b]!! }
            sm.byCat.forEach { (k, v) -> agg.byCat[k] = (agg.byCat[k] ?: 0.0) + v }
        }
        agg.income = U.round2(agg.income)
        BUCKETS.forEach { b -> agg.byBucket[b] = U.round2(agg.byBucket[b]!!) }
        agg.incomeItems.forEach { it.amount = U.round2(it.amount) }
        agg.out = U.round2(agg.byBucket["needs"]!! + agg.byBucket["wants"]!! + agg.byBucket["save"]!!)
        agg.left = U.round2(agg.income - agg.out)
        return agg
    }

    fun splitOf(b: String): Double = split.num(b)

    fun periodMonths(month: String, isYear: Boolean): List<String> =
        if (!isYear) listOf(month) else (1..12).map { month.take(4) + "-" + U.pad(it) }

    // ------------------------------------------------------------------ λογαριασμοί
    fun accountMoves(accId: String): List<Obj> =
        list("moves").filter { it.str("accountId") == accId }.sortedWith(compareBy<Obj> { it.str("date") }.thenBy { it.num("created") })

    fun accountBalance(acc: Obj): Double {
        var bal = acc.num("opening")
        val id = acc.str("id")
        list("moves").forEach { mv -> if (mv.str("accountId") == id) bal += mv.num("credit") - mv.num("debit") }
        return U.round2(bal)
    }

    // ------------------------------------------------------------------ αυτοκίνητα
    data class CarRow(val f: Obj, val dist: Double, val cons: Double?)
    data class CarStats(val odo: Double, val avgAll: Double?, val avg: Double?, val liters: Double, val dist: Double, val cost: Double, val count: Int)

    fun carEntries(carId: String): List<CarRow> {
        val car = carById(carId)
        val l = list("fuel").filter { it.str("carId") == carId }.sortedWith(compareBy<Obj> { it.str("datetime") }.thenBy { it.num("odo") })
        var prev = car?.num("startOdo") ?: 0.0
        return l.map { f ->
            val dist = f.num("odo") - prev
            val cons = if (dist > 0) (f.num("liters") / dist) * 100 else null
            prev = f.num("odo")
            CarRow(f, dist, cons)
        }
    }

    fun carStats(carId: String, filter: ((Obj) -> Boolean)? = null): CarStats {
        val car = carById(carId)
        val all = carEntries(carId)
        val rows = if (filter != null) all.filter { filter(it.f) } else all
        var liters = 0.0; var dist = 0.0; var cost = 0.0
        rows.forEach { r -> if (r.dist > 0) { liters += r.f.num("liters"); dist += r.dist }; cost += r.f.num("cost") }
        val allLit = all.sumOf { if (it.dist > 0) it.f.num("liters") else 0.0 }
        val allDist = all.sumOf { if (it.dist > 0) it.dist else 0.0 }
        return CarStats(
            odo = if (all.isNotEmpty()) all.last().f.num("odo") else (car?.num("startOdo") ?: 0.0),
            avgAll = if (allDist > 0) allLit / allDist * 100 else null,
            avg = if (dist > 0) liters / dist * 100 else null,
            liters = U.round2(rows.sumOf { it.f.num("liters") }), dist = dist, cost = U.round2(cost), count = rows.size,
        )
    }

    fun odoNeighbors(carId: String, datetime: String, excludeId: String?): Pair<Double, Double?> {
        val car = carById(carId)
        val l = list("fuel").filter { it.str("carId") == carId && it.str("id") != excludeId }.sortedBy { it.str("datetime") }
        var prev = car?.num("startOdo") ?: 0.0
        var next: Double? = null
        for (f in l) {
            if (f.str("datetime") <= datetime) prev = f.num("odo") else { next = f.num("odo"); break }
        }
        return prev to next
    }

    fun defaultCarId(): String {
        val dc = settings.str("defaultCar")
        if (dc.isNotEmpty() && carById(dc) != null) return dc
        var best: String? = null; var dt = ""
        list("fuel").forEach { f -> if (f.str("datetime") > dt && carById(f.str("carId")) != null) { dt = f.str("datetime"); best = f.str("carId") } }
        return best ?: "all"
    }

    /** Φίλτρο περιόδου MyCars: 'all', 'last12' ή έτος. */
    fun carPeriodFilter(p: String): ((Obj) -> Boolean)? {
        if (p == "all") return null
        if (p == "last12") {
            val from = LocalDate.parse(U.today()).minusYears(1).toString()
            return { f -> f.str("datetime").take(10) > from }
        }
        return { f -> f.str("datetime").take(4) == p }
    }

    // ------------------------------------------------------------------ στόχοι
    fun avgMonthlyOutflow(): Double {
        val vals = mutableListOf<Double>()
        var i = 0
        while (i < 12 && vals.size < 6) {
            val s = monthSummary(U.monthAdd(U.thisMonth(), -i))
            val v = s.byBucket["needs"]!! + s.byBucket["wants"]!!
            if (v > 0) vals.add(v)
            i++
        }
        return if (vals.isEmpty()) 0.0 else U.round2(vals.sum() / vals.size)
    }

    // ================================================================== αλλαγές
    // (αντιστοιχούν στις φόρμες της web· η κλήση αποθήκευσης γίνεται από την εφαρμογή)

    fun deleteAccount(id: String) {
        val own = list("moves").filter { it.str("accountId") == id }
        val tids = own.filter { it.bool("transferId") }.map { it.str("transferId") }.toSet()
        removeWhere("moves") { it.str("accountId") == id || (it.bool("transferId") && it.str("transferId") in tids) }
        removeWhere("accounts") { it.str("id") == id }
        list("recurringExpenses").forEach { rx -> if (rx.str("accountId") == id) rx.put("accountId", "") }
    }

    fun deleteAccountCounts(id: String): Pair<Int, Int> {
        val own = list("moves").filter { it.str("accountId") == id }
        val tids = own.filter { it.bool("transferId") }.map { it.str("transferId") }.toSet()
        val other = list("moves").count { it.str("accountId") != id && it.bool("transferId") && it.str("transferId") in tids }
        return own.size to other
    }

    fun deleteCar(id: String) {
        removeWhere("fuel") { it.str("carId") == id }
        removeWhere("cars") { it.str("id") == id }
        if (settings.str("defaultCar") == id) settings.putNull("defaultCar")
    }

    /** null αν διαγράφηκε, αλλιώς το πλήθος των χρήσεων που το εμποδίζουν. */
    fun deleteCategory(id: String): Int {
        val n = list("transactions").count { it.str("categoryId") == id } + list("moves").count { it.str("categoryId") == id } + list("fuel").count { it.str("categoryId") == id }
        if (n > 0) return n
        removeWhere("categories") { it.str("id") == id }
        if (settings.str("fuelCat") == id) settings.putNull("fuelCat")
        return 0
    }

    fun moveCategory(id: String, dir: Int) {
        val items = arr("categories").items
        val c = catById(id) ?: return
        val same = items.indices.filter { (items[it] as? Obj)?.str("group") == c.str("group") }
        val i = items.indexOf(c)
        val pos = same.indexOf(i)
        val target = same.getOrNull(pos + dir) ?: return
        val tmp = items[i]; items[i] = items[target]; items[target] = tmp
    }

    fun addCategory(group: String) {
        val n = cats().count { it.str("group") == group } + 1
        add("categories", Json.obj("id" to U.uid(), "key" to null, "group" to group, "name" to t("g_$group") + " " + n, "planned" to 0))
    }

    fun renameCategory(c: Obj, v0: String) {
        val v = v0.trim()
        val key = c.str("key")
        c.put("name", if (key.isNotEmpty() && v == t("cat.$key")) "" else v)
        if (c.str("name").isEmpty() && key.isEmpty()) c.put("name", t("g_" + c.str("group")))
    }

    /** Σειρά λογαριασμών ή αυτοκινήτων σύμφωνα με τα ids. */
    fun applyOrder(key: String, ids: List<String>): Boolean {
        val cur = arr(key).items
        val byId = cur.filterIsInstance<Obj>().associateBy { it.str("id") }
        val moved = ids.mapNotNull { byId[it] }
        var k = 0
        val next = cur.map { if (it is Obj && it.str("id") in ids) moved[k++] else it }
        if (next.indices.all { next[it] === cur[it] }) return false
        cur.clear(); cur.addAll(next)
        return true
    }

    fun deleteAccType(id: String): String? {
        val tp = typeById(id) ?: return null
        if (tp.bool("builtin")) return t("builtinNoDelete")
        val n = list("accounts").count { it.str("kind") == id }
        if (n > 0) return t("typeInUse", mapOf("name" to typeName(tp), "n" to n))
        removeWhere("accountTypes") { it.str("id") == id }
        return null
    }

    fun skipOccurrence(rx: Obj, occ: String) {
        val a = rx.arr("skipped") ?: JV.Arr().also { rx["skipped"] = it }
        if (a.items.none { (it as? JV.Str)?.v == occ }) a.items.add(JV.Str(occ))
    }

    /** Επιβεβαίωση αναμενόμενου εξόδου → καταχώριση ή χρέωση λογαριασμού. */
    fun confirmExpected(rx: Obj, occ: String, amount: Double, date: String, accountId: String, note: String, now: Long = System.currentTimeMillis()) {
        if (accountId.isNotEmpty()) {
            add("moves", Json.obj("id" to U.uid(), "accountId" to accountId, "date" to date, "desc" to note, "credit" to 0, "debit" to amount,
                "categoryId" to rx.str("categoryId"), "transferId" to null, "created" to now, "recurId" to rx.str("id"), "recurOcc" to occ))
        } else {
            add("transactions", Json.obj("id" to U.uid(), "type" to "expense", "date" to date, "amount" to amount, "categoryId" to rx.str("categoryId"),
                "note" to note, "recurId" to rx.str("id"), "recurOcc" to occ))
        }
    }

    fun saveTransfer(existingTid: String?, from: String, to: String, amount: Double, date: String, desc: String, now: Long = System.currentTimeMillis()) {
        val tid = existingTid ?: U.uid()
        removeWhere("moves") { it.str("transferId") == tid }
        add("moves", Json.obj("id" to U.uid(), "accountId" to from, "date" to date, "desc" to desc, "credit" to 0, "debit" to amount, "categoryId" to null, "transferId" to tid, "created" to now))
        add("moves", Json.obj("id" to U.uid(), "accountId" to to, "date" to date, "desc" to desc, "credit" to amount, "debit" to 0, "categoryId" to null, "transferId" to tid, "created" to now))
    }

    /** Αλλαγή αρχικού κοντέρ: μετακινεί μαζί όλους τους ανεφοδιασμούς του αυτοκινήτου. */
    fun shiftCarOdo(carId: String, delta: Double) {
        if (delta == 0.0) return
        list("fuel").forEach { f -> if (f.str("carId") == carId) f.put("odo", f.num("odo") + delta) }
    }

    fun goalAdd(g: Obj, amount: Double, date: String) {
        g.put("saved", U.round2(g.num("saved") + amount))
        val h = g.arr("history") ?: JV.Arr().also { g["history"] = it }
        h.items.add(Json.obj("date" to date, "amount" to amount))
    }
}
