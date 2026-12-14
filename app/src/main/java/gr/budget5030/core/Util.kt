package gr.budget5030.core

import java.math.RoundingMode
import java.security.SecureRandom
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.text.Normalizer
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth
import java.util.Currency
import java.util.Locale

/** Βοηθητικά: ημερομηνίες (κείμενα 'YYYY-MM-DD' όπως στη web), αριθμοί, μορφοποίηση. */
object U {
    private val rnd = SecureRandom()

    /** 16 δεκαεξαδικοί χαρακτήρες, όπως το uid() της web. */
    fun uid(): String {
        val b = ByteArray(8); rnd.nextBytes(b)
        return b.joinToString("") { "%02x".format(it.toInt() and 0xff) }
    }

    fun pad(n: Int): String = n.toString().padStart(2, '0')

    /** Για τα τεστ: σταθερή «σημερινή» ημερομηνία. */
    var clock: () -> LocalDateTime = { LocalDateTime.now() }

    fun today(): String = clock().toLocalDate().toString()
    fun nowLocal(): String { val d = clock(); return d.toLocalDate().toString() + "T" + pad(d.hour) + ":" + pad(d.minute) }
    fun thisMonth(): String = today().substring(0, 7)

    fun monthAdd(m: String, k: Int): String = YearMonth.parse(m).plusMonths(k.toLong()).toString()
    fun monthDiff(a: String, b: String): Int {
        val ya = a.substring(0, 4).toInt(); val ma = a.substring(5, 7).toInt()
        val yb = b.substring(0, 4).toInt(); val mb = b.substring(5, 7).toInt()
        return (yb - ya) * 12 + (mb - ma)
    }
    fun daysInMonth(m: String): Int = YearMonth.parse(m.substring(0, 7)).lengthOfMonth()

    fun round2(n: Double): Double = if (n.isNaN()) 0.0 else Math.round(n * 100).toDouble() / 100
    fun round3(n: Double): Double = Math.round(n * 1000).toDouble() / 1000

    /** Ανάγνωση αριθμού που γράφτηκε με κόμμα ή τελεία (parseNum της web). NaN αν δεν είναι αριθμός. */
    fun parseNum(v: String?): Double {
        if (v == null) return Double.NaN
        var s = v.trim().replace(Regex("\\s"), "")
        if (s.isEmpty()) return Double.NaN
        if (s.contains(',') && s.contains('.')) s = s.replace(".", "").replaceFirst(',', '.')
        else if (s.contains(',')) s = s.replaceFirst(',', '.')
        else if (s.count { it == '.' } > 1) s = s.replace(".", "")
        if (!Regex("^[-+]?(\\d+\\.?\\d*|\\.\\d+)([eE][-+]?\\d+)?$").matches(s)) return Double.NaN
        return s.toDoubleOrNull() ?: Double.NaN
    }

    fun parseInt0(v: String?): Int? {
        val s = (v ?: "").replace(Regex("[^\\d]"), "")
        return if (s.isEmpty()) null else s.toLongOrNull()?.coerceAtMost(Int.MAX_VALUE.toLong())?.toInt()
    }

    /** Αναζήτηση χωρίς τόνους και κεφαλαία. */
    fun fold(s: String?): String =
        Normalizer.normalize(s ?: "", Normalizer.Form.NFD).replace(Regex("\\p{Mn}+"), "").lowercase(Locale.ROOT)

    fun searchMatch(q: String, parts: List<String?>): Boolean {
        val hay = fold(parts.filter { !it.isNullOrEmpty() }.joinToString(" | "))
        return fold(q).split(Regex("\\s+")).filter { it.isNotEmpty() }.all { hay.contains(it) }
    }

    fun normText(s: String?): String = (s ?: "").lowercase(Locale.ROOT).replace(Regex("\\s+"), " ").trim()

    fun isDate(s: String?): Boolean = try { LocalDate.parse(s); true } catch (e: Exception) { false }
}

/** Μορφοποίηση ανά γλώσσα και νόμισμα, όπως το Intl της web (el-GR / en-GB). */
class Fmt(val lang: String, val currency: String) {
    val locale: Locale = Locale.forLanguageTag(if (lang == "el") "el-GR" else "en-GB")
    private val sym = DecimalFormatSymbols.getInstance(locale)

    fun nf(n: Double, dec: Int): String {
        val df = DecimalFormat(if (dec > 0) "#,##0." + "0".repeat(dec) else "#,##0", sym)
        df.roundingMode = RoundingMode.HALF_UP
        val v = if (n.isNaN()) 0.0 else n
        val s = df.format(v)
        return if (s.startsWith("-") && s.substring(1).all { it == '0' || it == sym.decimalSeparator || it == sym.groupingSeparator }) s.substring(1) else s
    }

    fun curSymbol(): String = try { Currency.getInstance(currency).getSymbol(locale) } catch (e: Exception) { currency }

    fun money(n: Double): String {
        val v = if (n.isNaN()) 0.0 else n
        val num = nf(Math.abs(v), 2)
        val neg = v < 0 && num.any { it in '1'..'9' }
        val s = curSymbol()
        return if (lang == "el") (if (neg) "-" else "") + num + " " + s
        else (if (neg) "-" else "") + s + num
    }

    fun amt2(n: Double): String = nf(U.round2(n), 2)
    fun pct(n: Double): String = nf(n, 0) + "%"

    fun date(d: String?): String {
        if (d.isNullOrEmpty() || d.length < 10) return d ?: ""
        return d.substring(8, 10) + "/" + d.substring(5, 7) + "/" + d.substring(0, 4)
    }
    fun dateTime(dt: String?): String = date(dt) + (if (dt != null && dt.length > 10) " " + dt.substring(11, minOf(16, dt.length)) else "")

    /** Τιμή για πεδίο φόρμας (inNum της web): κόμμα στα ελληνικά, χωρίς περιττά μηδενικά. */
    fun inNum(n: Double?, dec: Int? = null): String {
        if (n == null || n.isNaN() || n.isInfinite()) return ""
        var s = if (dec != null) String.format(Locale.ROOT, "%.${dec}f", n).replace(Regex("\\.?0+$"), "").ifEmpty { "0" }
        else Json.fmtNum(U.round2(n))
        if (s == "-0") s = "0"
        return if (lang == "el") s.replace('.', ',') else s
    }
}
