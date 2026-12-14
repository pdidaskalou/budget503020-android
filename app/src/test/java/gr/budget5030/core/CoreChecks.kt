package gr.budget5030.core

import java.time.LocalDateTime

/**
 * Έλεγχοι του πυρήνα με τα ίδια παραδείγματα που ελέγχθηκαν στη web εφαρμογή.
 * Τρέχουν με JUnit (CoreTest) στο GitHub και με main() τοπικά.
 */
object CoreChecks {
    private val fails = mutableListOf<String>()
    private var n = 0

    private fun check(name: String, ok: Boolean, info: Any? = "") {
        n++
        if (!ok) fails.add("$name  [$info]")
    }

    private fun near(a: Double?, b: Double) = a != null && Math.abs(a - b) < 1e-9

    private fun fresh(): Budget {
        U.clock = { LocalDateTime.of(2026, 12, 14, 12, 0) }
        return Budget(Budget.defaultData("el"), "el").normalize()
    }

    fun runAll(resource: (String) -> String): List<String> {
        fails.clear(); n = 0

        // ---------------------------------------------------------------- λογαριασμοί
        run {
            val b = fresh()
            val acc = Json.obj("id" to "a1", "name" to "Χρεωστική", "kind" to "bank", "opening" to 500, "openingDate" to "2026-12-01", "limit" to null, "color" to "")
            b.add("accounts", acc)
            b.add("moves", Json.obj("id" to "m1", "accountId" to "a1", "date" to "2026-12-02", "desc" to "Σούπερ", "credit" to 0, "debit" to 100, "categoryId" to null, "transferId" to null, "created" to 1))
            check("Υπόλοιπο 500 − 100 = 400", near(b.accountBalance(acc), 400.0), b.accountBalance(acc))
            b.d.arr("accountTypes")!!.items.add(Json.obj("id" to "tx", "name" to "Κάρτα Χ", "icon" to "💳", "behavior" to "debt", "builtin" to false))
            val card = Json.obj("id" to "a2", "name" to "Visa", "kind" to "tx", "opening" to -200, "limit" to 1000)
            b.add("accounts", card)
            val bal = b.accountBalance(card)
            check("Οφειλή 200 με όριο 1.000 → Διαθέσιμο 800", b.isDebtAcc(card) && near(maxOf(0.0, -bal), 200.0) && near(card.num("limit") + bal, 800.0), bal)
            check("Είδος που χρησιμοποιείται δεν διαγράφεται", b.deleteAccType("tx") != null && b.typeById("tx") != null)
            check("Αρχικό είδος δεν διαγράφεται", b.deleteAccType("bank") != null)
            b.saveTransfer(null, "a1", "a2", 50.0, "2026-12-03", "Μεταφορά")
            check("Μεταφορά: 400 − 50 = 350, οφειλή 200 − 50 = 150", near(b.accountBalance(acc), 350.0) && near(-b.accountBalance(card), 150.0))
            check("Μεταφορά δεν μετρά στον προϋπολογισμό", near(b.monthSummary("2026-12").out, 0.0))
            b.deleteAccount("a2")
            check("Διαγραφή λογαριασμού σβήνει και τις δύο πλευρές της μεταφοράς", b.list("moves").none { it.bool("transferId") } && near(b.accountBalance(acc), 400.0))
            b.add("accounts", Json.obj("id" to "a3", "name" to "B")); b.add("accounts", Json.obj("id" to "a4", "name" to "C"))
            b.applyOrder("accounts", listOf("a4", "a1", "a3"))
            check("Σειρά λογαριασμών", b.list("accounts").joinToString(",") { it.str("id") } == "a4,a1,a3")
        }

        // ---------------------------------------------------------------- επαναλαμβανόμενα
        run {
            val b = fresh()
            b.add("incomeSources", Json.obj("id" to "s1", "name" to "Μεροκάματο", "amount" to 100, "from" to "2026-12-01", "to" to "", "every" to 0.25))
            val (items, total) = b.monthIncome("2026-12")
            check("Εβδομαδιαίο 100 από 01/12/2026 → 500 τον Δεκέμβριο", near(total, 500.0) && items[0].count == 5, total)
            check("Εβδομαδιαίο: ημερομηνίες 1,8,15,22,29", b.sourceOccurrences(b.list("incomeSources")[0], "2026-12") == listOf("2026-12-01", "2026-12-08", "2026-12-15", "2026-12-22", "2026-12-29"))
            check("Εβδομαδιαίο: Ιανουάριος 5,12,19,26", b.sourceOccurrences(b.list("incomeSources")[0], "2027-01") == listOf("2027-01-05", "2027-01-12", "2027-01-19", "2027-01-26"))
            check("Ετικέτα συχνότητας", b.freqLabel(b.list("incomeSources")[0]) == "Εβδομαδιαίο")

            val food = b.cats().first { it.str("key") == "groceries" }.str("id")
            b.add("recurringExpenses", Json.obj("id" to "r1", "name" to "Λαϊκή", "amount" to 30, "categoryId" to food, "every" to 0.25, "from" to "2026-12-05", "to" to "", "accountId" to "", "skipped" to JV.Arr()))
            check("Εβδομαδιαίο έξοδο από 05/12 → 4 αναμενόμενα", b.expectedFor("2026-12").size == 4)
            val rx = b.list("recurringExpenses")[0]
            b.confirmExpected(rx, "2026-12-05", 30.0, "2026-12-05", "", "Λαϊκή")
            check("Επιβεβαίωση → 3 αναμενόμενα", b.expectedFor("2026-12").size == 3)
            b.skipOccurrence(rx, "2026-12-12")
            check("Παράλειψη → 2 αναμενόμενα", b.expectedFor("2026-12").size == 2)
            check("Τρόφιμα 90 (30 επιβεβαιωμένο + 2×30 αναμενόμενα)", near(b.monthSummary("2026-12").byCat[food], 90.0), b.monthSummary("2026-12").byCat[food])

            val rent = b.cats().first { it.str("key") == "rent" }.str("id")
            b.add("recurringExpenses", Json.obj("id" to "r2", "name" to "Ενοίκιο", "amount" to 500, "categoryId" to rent, "every" to 1, "from" to "2026-01-05", "to" to "2026-11-30", "accountId" to "", "skipped" to JV.Arr()))
            check("Μηνιαίο ενοίκιο 500 μετρά στις ανάγκες", near(b.monthSummary("2026-06").byBucket["needs"], 500.0))
            check("«Έως» σταματά το ενοίκιο", b.expectedFor("2026-12").none { it.rx.str("id") == "r2" })
            b.add("incomeSources", Json.obj("id" to "s2", "name" to "Ετήσιο", "amount" to 1000, "from" to "2026-03-31", "to" to "", "every" to 12))
            check("Ετήσιο μόνο στον μήνα του", near(b.monthIncome("2027-03").second, 1000.0 + 0.0 + b.monthIncome("2027-03").first.filter { it.ref == "s1" }.sumOf { it.amount }) && b.monthIncome("2027-04").first.none { it.ref == "s2" })
            b.add("incomeSources", Json.obj("id" to "s3", "name" to "Μισθός", "amount" to 1000, "from" to "2026-01-31", "to" to "", "every" to 1))
            check("31 του μήνα → τελευταία ημέρα του Φεβρουαρίου", b.sourceOccurrence(b.list("incomeSources")[2], "2027-02") == "2027-02-28")
        }

        // ---------------------------------------------------------------- 50/30/20 και περίοδοι
        run {
            val b = fresh()
            b.add("incomeSources", Json.obj("id" to "s1", "name" to "Μισθός", "amount" to 2000, "from" to "2026-01-01", "to" to "", "every" to 1))
            val rent = b.cats().first { it.str("key") == "rent" }.str("id")
            val fun_ = b.cats().first { it.str("key") == "fun" }.str("id")
            b.add("transactions", Json.obj("id" to "t1", "type" to "expense", "date" to "2026-12-03", "amount" to 800, "categoryId" to rent, "note" to ""))
            b.add("transactions", Json.obj("id" to "t2", "type" to "expense", "date" to "2026-12-04", "amount" to 87.4, "categoryId" to fun_, "note" to ""))
            val s = b.periodSummary(listOf("2026-12"))
            check("Έσοδα 2000, έξοδα 887,40, αδιάθετα 1112,60", near(s.income, 2000.0) && near(s.out, 887.4) && near(s.left, 1112.6), "${s.income} ${s.out} ${s.left}")
            check("Ανάγκες 800, Επιθυμίες 87,40", near(s.byBucket["needs"], 800.0) && near(s.byBucket["wants"], 87.4))
            val y = b.periodSummary(b.periodMonths("2026-12", true))
            check("Έτος: 12 μισθοί = 24.000, μία γραμμή με 12 φορές", near(y.income, 24000.0) && y.incomeItems.size == 1 && y.incomeItems[0].count == 12)
            b.moveCategory(rent, 1)
            check("Μετακίνηση κατηγορίας ▼ μέσα στην ομάδα", b.catsInGroupOrder()[1].str("id") == rent)
            check("Διαγραφή κατηγορίας σε χρήση εμποδίζεται", b.deleteCategory(rent) == 1)
        }

        // ---------------------------------------------------------------- MyCars
        run {
            val b = fresh()
            b.add("cars", Json.obj("id" to "c", "name" to "TALENTO", "startOdo" to 1000))
            b.add("fuel", Json.obj("id" to "f1", "carId" to "c", "datetime" to "2026-11-01T10:00", "odo" to 1500, "liters" to 50, "price" to 1.8, "cost" to 90))
            b.add("fuel", Json.obj("id" to "f2", "carId" to "c", "datetime" to "2026-12-01T10:00", "odo" to 2000, "liters" to 45, "price" to 1.8, "cost" to 81))
            val st = b.carStats("c")
            check("Κατανάλωση 95 L / 1000 km = 9,5 L/100km", near(st.avg, 9.5) && near(st.odo, 2000.0), st)
            check("Ανεφοδιασμός: 10 και 9 L/100km", b.carEntries("c").map { it.cons } == listOf(10.0, 9.0))
            check("Γείτονες κοντέρ", b.odoNeighbors("c", "2026-11-15T00:00", null) == (1500.0 to 2000.0))
            b.shiftCarOdo("c", 100.0)
            check("Αλλαγή αρχικού κοντέρ μετακινεί όλα", b.list("fuel").map { it.num("odo") } == listOf(1600.0, 2100.0))
            check("Προεπιλεγμένο αυτοκίνητο = με τον πιο πρόσφατο ανεφοδιασμό", b.defaultCarId() == "c")
        }

        // ---------------------------------------------------------------- αριθμοί και μορφή
        run {
            check("parseNum 1.234,56", near(U.parseNum("1.234,56"), 1234.56))
            check("parseNum 87,4", near(U.parseNum("87,4"), 87.4))
            check("parseNum 1.234.567", near(U.parseNum("1.234.567"), 1234567.0))
            check("parseNum abc = NaN", U.parseNum("abc").isNaN())
            val f = Fmt("el", "EUR")
            check("money el", f.money(1234.5) == "1.234,50 €", f.money(1234.5))
            check("money el αρνητικό", f.money(-12.0) == "-12,00 €", f.money(-12.0))
            check("money en", Fmt("en", "EUR").money(1234.5) == "€1,234.50", Fmt("en", "EUR").money(1234.5))
            check("inNum el", f.inNum(87.4) == "87,4" && f.inNum(1.789, 3) == "1,789" && f.inNum(50.0, 2) == "50")
            check("round2 0.1+0.2", near(U.round2(0.1 + 0.2), 0.3))
            check("Αναζήτηση χωρίς τόνους", U.searchMatch("καφε εξω", listOf("Καφές «έξω»", "12,00")))
        }

        // ---------------------------------------------------------------- JSON
        run {
            val text = resource("web-export.json")
            val v = Json.parse(text)
            check("JSON της web ξαναβγαίνει ίδιο (byte προς byte)", Json.stringify(v, 2) == text)
            val d = Budget.fromImport(text)
            check("Εισαγωγή JSON της web", d != null && d.arr("categories")!!.items.size == 2)
            val b = Budget(d!!, "el").normalize()
            val again = Json.stringify(Json.obj("app" to "budget-503020", "exported" to "2026-12-14T12:00:00.000Z", "data" to b.d), 2)
            check("Μετά την κανονικοποίηση μένει ίδιο", again == text)
            check("Άγνωστα πεδία μένουν", b.d.obj("futureField")?.obj("empty") != null)
            check("Υπόλοιπο Alpha από αρχείο web: 1234,56 − 63,21", near(b.accountBalance(b.findById("accounts", "a1")!!), 1171.35))
            b.findById("transactions", "t1")!!.put("amount", 90.0)
            check("Αλλαγμένος αριθμός γράφεται σαν JS", Json.stringify(b.findById("transactions", "t1")!!).contains("\"amount\":90,"))
            check("Μεγάλος ακέραιος χωρίς εκθέτη", Json.fmtNum(1.733000000123E12) == "1733000000123")
            val exp = Budget.exportText(b.d, java.time.Instant.parse("2026-12-14T12:00:00Z"))
            check("Εξαγωγή JSON στην ίδια μορφή με τη web", exp.startsWith("{\n  \"app\": \"budget-503020\",\n  \"exported\": \"2026-12-14T12:00:00.000Z\",\n  \"data\": {"))
            check("Λάθος αρχείο απορρίπτεται", Budget.fromImport("{\"x\":1}") == null && Budget.fromImport("όχι json") == null)
        }

        // ---------------------------------------------------------------- Excel / CSV
        run {
            val b = fresh()
            b.add("accounts", Json.obj("id" to "a1", "name" to "Alpha", "kind" to "bank", "opening" to 100, "openingDate" to "2026-12-01"))
            b.add("moves", Json.obj("id" to "m1", "accountId" to "a1", "date" to "2026-12-02", "desc" to "ΔΕΗ & νερό", "credit" to 0, "debit" to 63.21, "created" to 1))
            val (bytes, name) = ExcelIO(b).export("accounts")!!
            check("Όνομα αρχείου", name.startsWith("Λογαριασμοί") && name.endsWith(".xlsx"), name)
            val sheets = Sheets.read(bytes)
            val rows = sheets[0].rows
            check("xlsx: φύλλο ανά λογαριασμό", sheets.size == 1 && sheets[0].name == "Alpha")
            check("xlsx: ημερομηνία, κείμενο, ποσό", Sheets.cellDate(rows[2][0]) == "2026-12-02T00:00" && Sheets.cellText(rows[2][1]) == "ΔΕΗ & νερό" && near(Sheets.cellNum(rows[2][3]), 63.21), rows[2])
            check("xlsx: υπόλοιπο 36,79", near(Sheets.cellNum(rows[2][4]), 36.79))

            // εισαγωγή κινήσεων από το ίδιο αρχείο σε άλλον λογαριασμό: 1 νέα, μετά 0 (διπλή)
            b.add("accounts", Json.obj("id" to "a2", "name" to "Πειραιώς", "kind" to "bank", "opening" to 0))
            val io = ExcelIO(b)
            val st = io.open("moves", sheets, name, "a2")
            st.opts["accountId"] = "a2"
            st.map["amount"] = -1; st.opts["mode"] = "split"
            val r1 = io.build(st)
            check("Εισαγωγή κινήσεων: 1 νέα (η γραμμή «Αρχικό» δεν έχει ποσό)", r1.error == null && r1.count == 1 && r1.bad == 1, "${r1.error} ${r1.count} ${r1.bad}")
            io.apply(st, r1)
            val r2 = io.build(io.open("moves", sheets, name, "a2").also { it.opts["accountId"] = "a2" })
            check("Δεύτερη εισαγωγή: 0 νέες, 1 διπλή (αντιστοίχιση θυμάται)", r2.count == 0 && r2.dup == 1, "${r2.count} ${r2.dup} ${r2.error}")

            // CSV σε windows-1253 με ; και ποσά με κόμμα
            val csv = "Ημ/νία;Περιγραφή;Ποσό\n05/12/2026;Σούπερ μάρκετ;-23,40\n06/12/2026;Μισθός;1.200,00\n".toByteArray(charset("windows-1253"))
            val cs = Sheets.read(csv)
            check("CSV windows-1253", Sheets.cellText(cs[0].rows[1][1]) == "Σούπερ μάρκετ" && near(Sheets.cellNum(cs[0].rows[2][2]), 1200.0))
            val st3 = io.open("moves", cs, "x.csv", "a2")
            val r3 = io.build(st3)
            check("CSV: αυτόματη αντιστοίχιση και 2 κινήσεις", r3.error == null && r3.count == 2 && near(r3.add[0].num("debit"), 23.4), "${r3.error} ${r3.count}")

            // καταχωρίσεις: άγνωστη κατηγορία → νέα
            val ecsv = "Ημερομηνία;Ποσό;Κατηγορία;Περιγραφή\n20261201;12,5;ΜΕΤΡΗΤΑ;Καφές\n20261202;8;Τρόφιμα;Ψωμί\n".toByteArray()
            val st4 = io.open("entries", Sheets.read(ecsv), "m.csv", null)
            val r4 = io.build(st4)
            check("Ημερομηνία ΕΕΕΕΜΜΗΗ + νέα κατηγορία", r4.error == null && r4.add.size == 2 && r4.newCats.size == 1 && r4.newCats[0].str("name") == "ΜΕΤΡΗΤΑ", "${r4.error} ${r4.add.size} ${r4.newCats.size}")
            check("Γνωστή κατηγορία «Τρόφιμα»", r4.add[1].str("categoryId") == b.cats().first { it.str("key") == "groceries" }.str("id"))

            // καύσιμα: απόσταση
            val fcsv = "Car;Date;Quantity;Price;Distance\nTALENTO;2026-11-01 10:00;50;1,8;500\nTALENTO;2026-12-01 10:00;45;1,8;500\n".toByteArray()
            val st5 = io.open("fuel", Sheets.read(fcsv), "f.csv", null)
            val r5 = io.build(st5)
            check("Καύσιμα: νέο αυτοκίνητο, 2 ανεφοδιασμοί", r5.error == null && r5.cars.size == 1 && r5.add.size == 2 && near(r5.add[1].num("odo"), 1000.0), "${r5.error} ${r5.cars.size} ${r5.add.map { it.num("odo") }}")
            io.apply(st5, r5)
            check("Καύσιμα: 9 L/100km στον 2ο", near(b.carEntries(b.list("cars")[0].str("id"))[1].cons, 9.0))
        }

        // ---------------------------------------------------------------- PIN
        run {
            val h = Pin.hash("1234")
            check("PIN σωστό", Pin.verify("1234", h))
            check("PIN λάθος", !Pin.verify("1235", h))
            check("PIN μόνο ψηφία 4–8", Pin.valid("1234") && !Pin.valid("12a4") && !Pin.valid("123") && !Pin.valid("123456789"))
            check("Αναμονή μετά από 5 λάθη", Pin.lockoutSeconds(4) == 0 && Pin.lockoutSeconds(5) == 30)
        }

        // ---------------------------------------------------------------- μεταφράσεις
        run {
            check("Μεταφράσεις el/en", I18n.t("el", "nav_dashboard") == "Πίνακας" && I18n.t("en", "fq_0.25") == "Weekly" && I18n.t("el", "lockTitle") == "Κλείδωμα με PIN")
            check("Μεταβλητές σε μεταφράσεις", I18n.t("el", "found", mapOf("n" to 3)).contains("3"))
        }
        return fails.toList() + "TOTAL ${n - fails.size}/$n"
    }

    @JvmStatic
    fun main(args: Array<String>) {
        val dir = args.firstOrNull() ?: "app/src/test/resources"
        val out = runAll { java.io.File(dir, it).readText() }
        out.forEach { println(it) }
    }
}
