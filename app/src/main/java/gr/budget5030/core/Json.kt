package gr.budget5030.core

/**
 * Μικρό, μεταβλητό δέντρο JSON (χωρίς εξωτερικές βιβλιοθήκες).
 * - Κρατά τη σειρά των κλειδιών και όλα τα άγνωστα πεδία, ώστε ένα αρχείο της
 *   web εφαρμογής να ξαναβγαίνει ίδιο.
 * - Οι αριθμοί κρατούν το αρχικό τους κείμενο όσο δεν αλλάζουν.
 */
sealed class JV {
    object Null : JV()
    data class Bool(val v: Boolean) : JV()
    class Num(val v: Double, val raw: String? = null) : JV() {
        override fun equals(other: Any?) = other is Num && other.v == v
        override fun hashCode() = v.hashCode()
        override fun toString() = raw ?: Json.fmtNum(v)
    }
    data class Str(val v: String) : JV()
    class Arr(val items: MutableList<JV> = mutableListOf()) : JV()
    class Obj(val map: LinkedHashMap<String, JV> = LinkedHashMap()) : JV() {
        operator fun get(k: String): JV? = map[k]
        operator fun set(k: String, v: JV) { map[k] = v }
        fun has(k: String) = map.containsKey(k)
        fun remove(k: String) { map.remove(k) }

        // ---- αναγνώσεις με τη «χαλαρή» λογική της JS ----
        /** Number(x) || 0 */
        fun num(k: String): Double = Json.toNum(map[k]).let { if (it.isNaN()) 0.0 else it }
        /** Number(x) (μπορεί να είναι NaN) */
        fun numOrNaN(k: String): Double = Json.toNum(map[k])
        fun numOrNull(k: String): Double? = when (val v = map[k]) { null, Null -> null; else -> Json.toNum(v).takeIf { !it.isNaN() } }
        /** Κείμενο ή "" (null/άλλο τύπο → "") */
        fun str(k: String): String = when (val v = map[k]) { is Str -> v.v; is Num -> v.toString(); is Bool -> v.v.toString(); else -> "" }
        fun strOrNull(k: String): String? = when (val v = map[k]) { is Str -> v.v; is Num -> v.toString(); else -> null }
        fun bool(k: String): Boolean = when (val v = map[k]) { is Bool -> v.v; is Str -> v.v.isNotEmpty(); is Num -> v.v != 0.0 && !v.v.isNaN(); is Obj, is Arr -> true; else -> false }
        fun obj(k: String): Obj? = map[k] as? Obj
        fun arr(k: String): Arr? = map[k] as? Arr
        fun isNull(k: String) = map[k] == null || map[k] === Null

        // ---- εγγραφές ----
        fun put(k: String, v: String?) { map[k] = if (v == null) Null else Str(v) }
        fun put(k: String, v: Double?) { map[k] = if (v == null) Null else Num(v) }
        fun put(k: String, v: Int) { map[k] = Num(v.toDouble()) }
        fun put(k: String, v: Long) { map[k] = Num(v.toDouble()) }
        fun put(k: String, v: Boolean) { map[k] = Bool(v) }
        fun putNull(k: String) { map[k] = Null }

        fun copy(): Obj = Json.deepCopy(this) as Obj
    }
}

object Json {
    fun obj(vararg pairs: Pair<String, Any?>): JV.Obj {
        val o = JV.Obj()
        for ((k, v) in pairs) o[k] = wrap(v)
        return o
    }

    fun wrap(v: Any?): JV = when (v) {
        null -> JV.Null
        is JV -> v
        is String -> JV.Str(v)
        is Boolean -> JV.Bool(v)
        is Int -> JV.Num(v.toDouble())
        is Long -> JV.Num(v.toDouble())
        is Double -> JV.Num(v)
        is Float -> JV.Num(v.toDouble())
        is List<*> -> JV.Arr(v.map { wrap(it) }.toMutableList())
        is Map<*, *> -> JV.Obj(LinkedHashMap<String, JV>().also { m -> v.forEach { (k, x) -> m[k.toString()] = wrap(x) } })
        else -> JV.Str(v.toString())
    }

    /** Number(x) της JS. */
    fun toNum(v: JV?): Double = when (v) {
        null -> Double.NaN
        is JV.Num -> v.v
        is JV.Str -> { val s = v.v.trim(); if (s.isEmpty()) 0.0 else s.toDoubleOrNull() ?: Double.NaN }
        is JV.Bool -> if (v.v) 1.0 else 0.0
        JV.Null -> 0.0
        else -> Double.NaN
    }

    /** Αριθμός όπως τον γράφει η JS (500 αντί για 500.0, χωρίς εκθετική μορφή για ακέραιους). */
    fun fmtNum(d: Double): String {
        if (d.isNaN() || d.isInfinite()) return "null"
        if (d == Math.rint(d) && Math.abs(d) < 1e21) return if (d == 0.0) "0" else java.math.BigDecimal(d).toPlainString()
        val s = d.toString()
        if (!s.contains('E')) return s
        return java.math.BigDecimal(s).stripTrailingZeros().toPlainString()
    }

    fun deepCopy(v: JV): JV = when (v) {
        is JV.Obj -> JV.Obj(LinkedHashMap<String, JV>().also { m -> v.map.forEach { (k, x) -> m[k] = deepCopy(x) } })
        is JV.Arr -> JV.Arr(v.items.map { deepCopy(it) }.toMutableList())
        else -> v
    }

    // ------------------------------------------------------------------ ανάγνωση
    class ParseError(msg: String) : Exception(msg)

    fun parse(text: String): JV {
        val p = Parser(text)
        p.ws()
        val v = p.value()
        p.ws()
        if (p.i < text.length) throw ParseError("Περιττοί χαρακτήρες στη θέση ${p.i}")
        return v
    }

    private class Parser(val s: String) {
        var i = 0
        fun ws() { while (i < s.length && (s[i] == ' ' || s[i] == '\n' || s[i] == '\r' || s[i] == '\t' || s[i] == '﻿')) i++ }
        fun value(): JV {
            if (i >= s.length) throw ParseError("Τέλος αρχείου")
            return when (val c = s[i]) {
                '{' -> obj()
                '[' -> arr()
                '"' -> JV.Str(string())
                't' -> lit("true", JV.Bool(true))
                'f' -> lit("false", JV.Bool(false))
                'n' -> lit("null", JV.Null)
                else -> if (c == '-' || c in '0'..'9') num() else throw ParseError("Μη αναμενόμενο '$c' στη θέση $i")
            }
        }
        fun lit(w: String, v: JV): JV {
            if (!s.startsWith(w, i)) throw ParseError("Αναμενόταν $w στη θέση $i")
            i += w.length; return v
        }
        fun num(): JV {
            val st = i
            if (s[i] == '-') i++
            while (i < s.length && (s[i].isDigit() || s[i] == '.' || s[i] == 'e' || s[i] == 'E' || s[i] == '+' || s[i] == '-')) i++
            val raw = s.substring(st, i)
            val d = raw.toDoubleOrNull() ?: throw ParseError("Λάθος αριθμός '$raw'")
            return JV.Num(d, raw)
        }
        fun string(): String {
            i++ // "
            val sb = StringBuilder()
            while (true) {
                if (i >= s.length) throw ParseError("Ανολοκλήρωτο κείμενο")
                val c = s[i++]
                when (c) {
                    '"' -> return sb.toString()
                    '\\' -> {
                        val e = s[i++]
                        when (e) {
                            '"' -> sb.append('"'); '\\' -> sb.append('\\'); '/' -> sb.append('/')
                            'b' -> sb.append('\b'); 'f' -> sb.append('\u000C'); 'n' -> sb.append('\n')
                            'r' -> sb.append('\r'); 't' -> sb.append('\t')
                            'u' -> { sb.append(s.substring(i, i + 4).toInt(16).toChar()); i += 4 }
                            else -> throw ParseError("Λάθος διαφυγή \\$e")
                        }
                    }
                    else -> sb.append(c)
                }
            }
        }
        fun arr(): JV.Arr {
            i++; val a = JV.Arr(); ws()
            if (s[i] == ']') { i++; return a }
            while (true) {
                ws(); a.items.add(value()); ws()
                when (s[i++]) { ',' -> continue; ']' -> return a; else -> throw ParseError("Αναμενόταν , ή ] στη θέση ${i - 1}") }
            }
        }
        fun obj(): JV.Obj {
            i++; val o = JV.Obj(); ws()
            if (s[i] == '}') { i++; return o }
            while (true) {
                ws()
                if (s[i] != '"') throw ParseError("Αναμενόταν κλειδί στη θέση $i")
                val k = string(); ws()
                if (s[i++] != ':') throw ParseError("Αναμενόταν : στη θέση ${i - 1}")
                ws(); o.map[k] = value(); ws()
                when (s[i++]) { ',' -> continue; '}' -> return o; else -> throw ParseError("Αναμενόταν , ή } στη θέση ${i - 1}") }
            }
        }
    }

    // ------------------------------------------------------------------ εγγραφή
    /** Όπως JSON.stringify(v) (indent = 0) ή JSON.stringify(v, null, indent). */
    fun stringify(v: JV, indent: Int = 0): String {
        val sb = StringBuilder()
        write(sb, v, indent, 0)
        return sb.toString()
    }

    private fun write(sb: StringBuilder, v: JV, ind: Int, level: Int) {
        when (v) {
            JV.Null -> sb.append("null")
            is JV.Bool -> sb.append(if (v.v) "true" else "false")
            is JV.Num -> sb.append(v.toString())
            is JV.Str -> quote(sb, v.v)
            is JV.Arr -> {
                if (v.items.isEmpty()) { sb.append("[]"); return }
                sb.append('[')
                v.items.forEachIndexed { n, x ->
                    if (n > 0) sb.append(',')
                    if (ind > 0) { sb.append('\n'); repeat((level + 1) * ind) { sb.append(' ') } }
                    write(sb, x, ind, level + 1)
                }
                if (ind > 0) { sb.append('\n'); repeat(level * ind) { sb.append(' ') } }
                sb.append(']')
            }
            is JV.Obj -> {
                if (v.map.isEmpty()) { sb.append("{}"); return }
                sb.append('{')
                var n = 0
                for ((k, x) in v.map) {
                    if (n++ > 0) sb.append(',')
                    if (ind > 0) { sb.append('\n'); repeat((level + 1) * ind) { sb.append(' ') } }
                    quote(sb, k); sb.append(':'); if (ind > 0) sb.append(' ')
                    write(sb, x, ind, level + 1)
                }
                if (ind > 0) { sb.append('\n'); repeat(level * ind) { sb.append(' ') } }
                sb.append('}')
            }
        }
    }

    private fun quote(sb: StringBuilder, s: String) {
        sb.append('"')
        for (c in s) {
            when (c) {
                '"' -> sb.append("\\\""); '\\' -> sb.append("\\\\")
                '\n' -> sb.append("\\n"); '\r' -> sb.append("\\r"); '\t' -> sb.append("\\t")
                '\b' -> sb.append("\\b"); '\u000C' -> sb.append("\\f")
                else -> if (c < ' ') sb.append(String.format("\\u%04x", c.code)) else sb.append(c)
            }
        }
        sb.append('"')
    }
}
