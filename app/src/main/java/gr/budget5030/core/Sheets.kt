package gr.budget5030.core

import org.w3c.dom.Element
import org.w3c.dom.Node
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.nio.charset.CharacterCodingException
import java.nio.charset.Charset
import java.nio.charset.CodingErrorAction
import java.time.LocalDateTime
import java.time.ZoneOffset
import java.util.zip.CRC32
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import javax.xml.parsers.DocumentBuilderFactory

/** Τιμή κελιού: κείμενο, αριθμός ή ημερομηνία ('YYYY-MM-DDTHH:MM'). */
sealed class Cell {
    data class S(val v: String) : Cell()
    data class N(val v: Double) : Cell()
    data class D(val iso: String) : Cell()
}

class Sheet(val name: String, val rows: List<List<Cell?>>)

/** Στήλη για εξαγωγή. type: s, money, num, num3, int, date, datetime */
class Col(val h: String, val w: Int, val type: String)
class OutSheet(val name: String, val cols: List<Col>, val rows: List<List<Any?>>)

/** Excel (.xlsx) και CSV: εξαγωγή και εισαγωγή, όπως στη web εφαρμογή, χωρίς εξωτερικές βιβλιοθήκες. */
object Sheets {
    // ------------------------------------------------------------------ εγγραφή
    private fun xmlEsc(s: String) = s.replace(Regex("[\\u0000-\\u0008\\u000B\\u000C\\u000E-\\u001F]"), "")
        .replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")

    fun colName(i0: Int): String { var i = i0 + 1; var s = ""; while (i > 0) { val m = (i - 1) % 26; s = ('A' + m) + s; i = (i - 1) / 26 }; return s }
    fun colIndex(ref: String): Int { var n = 0; for (ch in ref) { if (ch !in 'A'..'Z') break; n = n * 26 + (ch - 'A' + 1) }; return n - 1 }

    /** 'YYYY-MM-DD' ή 'YYYY-MM-DDTHH:MM' → αριθμός ημερομηνίας Excel */
    fun dateSerial(str: String?): Double? {
        val m = Regex("^(\\d{4})-(\\d{2})-(\\d{2})(?:T(\\d{2}):(\\d{2}))?").find(str ?: "") ?: return null
        val g = m.groupValues
        val dt = try { LocalDateTime.of(g[1].toInt(), g[2].toInt(), g[3].toInt(), g[4].ifEmpty { "0" }.toInt(), g[5].ifEmpty { "0" }.toInt()) } catch (e: Exception) { return null }
        return dt.toEpochSecond(ZoneOffset.UTC) / 86400.0 + 25569
    }

    fun serialToIso(n: Double): String {
        val ms = Math.round(((n - 25569) * 86400000) / 60000) * 60000
        val d = LocalDateTime.ofEpochSecond(Math.floorDiv(ms, 1000L), 0, ZoneOffset.UTC)
        return d.toLocalDate().toString() + "T" + U.pad(d.hour) + ":" + U.pad(d.minute)
    }

    fun buildXlsx(sheets: List<OutSheet>): ByteArray {
        val sty = mapOf("s" to 0, "head" to 1, "date" to 2, "datetime" to 3, "money" to 4, "num3" to 5, "int" to 6, "num" to 7)
        val used = HashSet<String>()
        val names = sheets.map { sh ->
            val base = sh.name.replace(Regex("[\\[\\]:*?/\\\\]"), " ").trim().take(31).ifEmpty { "Sheet" }
            var n = base; var k = 2
            while (n.lowercase() in used) { val suf = " (" + k++ + ")"; n = base.take(31 - suf.length) + suf }
            used.add(n.lowercase()); n
        }
        val files = LinkedHashMap<String, String>()
        files["[Content_Types].xml"] = "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>\n<Types xmlns=\"http://schemas.openxmlformats.org/package/2006/content-types\"><Default Extension=\"rels\" ContentType=\"application/vnd.openxmlformats-package.relationships+xml\"/><Default Extension=\"xml\" ContentType=\"application/xml\"/><Override PartName=\"/xl/workbook.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml\"/><Override PartName=\"/xl/styles.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml\"/>" +
            sheets.indices.joinToString("") { "<Override PartName=\"/xl/worksheets/sheet${it + 1}.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml\"/>" } + "</Types>"
        files["_rels/.rels"] = "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>\n<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\"><Relationship Id=\"rId1\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument\" Target=\"xl/workbook.xml\"/></Relationships>"
        files["xl/workbook.xml"] = "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>\n<workbook xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\" xmlns:r=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships\"><sheets>" +
            names.mapIndexed { i, n -> "<sheet name=\"${xmlEsc(n)}\" sheetId=\"${i + 1}\" r:id=\"rId${i + 1}\"/>" }.joinToString("") + "</sheets></workbook>"
        files["xl/_rels/workbook.xml.rels"] = "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>\n<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">" +
            sheets.indices.joinToString("") { "<Relationship Id=\"rId${it + 1}\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet\" Target=\"worksheets/sheet${it + 1}.xml\"/>" } +
            "<Relationship Id=\"rId${sheets.size + 1}\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles\" Target=\"styles.xml\"/></Relationships>"
        files["xl/styles.xml"] = "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>\n<styleSheet xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\">" +
            "<numFmts count=\"3\"><numFmt numFmtId=\"164\" formatCode=\"dd/mm/yyyy\"/><numFmt numFmtId=\"165\" formatCode=\"dd/mm/yyyy hh:mm\"/><numFmt numFmtId=\"166\" formatCode=\"0.000\"/></numFmts>" +
            "<fonts count=\"2\"><font><sz val=\"11\"/><name val=\"Calibri\"/></font><font><b/><sz val=\"11\"/><color rgb=\"FFFFFFFF\"/><name val=\"Calibri\"/></font></fonts>" +
            "<fills count=\"3\"><fill><patternFill patternType=\"none\"/></fill><fill><patternFill patternType=\"gray125\"/></fill><fill><patternFill patternType=\"solid\"><fgColor rgb=\"FF22305A\"/><bgColor indexed=\"64\"/></patternFill></fill></fills>" +
            "<borders count=\"1\"><border><left/><right/><top/><bottom/><diagonal/></border></borders>" +
            "<cellStyleXfs count=\"1\"><xf numFmtId=\"0\" fontId=\"0\" fillId=\"0\" borderId=\"0\"/></cellStyleXfs>" +
            "<cellXfs count=\"8\"><xf numFmtId=\"0\" fontId=\"0\" fillId=\"0\" borderId=\"0\" xfId=\"0\"/>" +
            "<xf numFmtId=\"0\" fontId=\"1\" fillId=\"2\" borderId=\"0\" xfId=\"0\" applyFont=\"1\" applyFill=\"1\"/>" +
            "<xf numFmtId=\"164\" fontId=\"0\" fillId=\"0\" borderId=\"0\" xfId=\"0\" applyNumberFormat=\"1\"/>" +
            "<xf numFmtId=\"165\" fontId=\"0\" fillId=\"0\" borderId=\"0\" xfId=\"0\" applyNumberFormat=\"1\"/>" +
            "<xf numFmtId=\"4\" fontId=\"0\" fillId=\"0\" borderId=\"0\" xfId=\"0\" applyNumberFormat=\"1\"/>" +
            "<xf numFmtId=\"166\" fontId=\"0\" fillId=\"0\" borderId=\"0\" xfId=\"0\" applyNumberFormat=\"1\"/>" +
            "<xf numFmtId=\"1\" fontId=\"0\" fillId=\"0\" borderId=\"0\" xfId=\"0\" applyNumberFormat=\"1\"/>" +
            "<xf numFmtId=\"2\" fontId=\"0\" fillId=\"0\" borderId=\"0\" xfId=\"0\" applyNumberFormat=\"1\"/></cellXfs>" +
            "<cellStyles count=\"1\"><cellStyle name=\"Normal\" xfId=\"0\" builtinId=\"0\"/></cellStyles></styleSheet>"
        sheets.forEachIndexed { si, sh ->
            fun cell(ref: String, v: Any?, type: String, head: Boolean = false): String {
                if (v == null || v == "" || (v is Double && (v.isNaN() || v.isInfinite()))) return ""
                if (head || type == "s" || (v is String && type != "date" && type != "datetime")) {
                    return "<c r=\"$ref\" t=\"inlineStr\"${if (head) " s=\"1\"" else ""}><is><t xml:space=\"preserve\">${xmlEsc(v.toString())}</t></is></c>"
                }
                val num: Double = if (type == "date" || type == "datetime") dateSerial(v.toString()) ?: return "" else (v as? Number)?.toDouble() ?: return ""
                return "<c r=\"$ref\" s=\"${sty[type] ?: 0}\"><v>${Json.fmtNum(num)}</v></c>"
            }
            val sb = StringBuilder("<row r=\"1\">")
            sh.cols.forEachIndexed { ci, c -> sb.append(cell(colName(ci) + "1", c.h, "s", true)) }
            sb.append("</row>")
            sh.rows.forEachIndexed { ri, r ->
                sb.append("<row r=\"${ri + 2}\">")
                sh.cols.forEachIndexed { ci, c -> sb.append(cell(colName(ci) + (ri + 2), r.getOrNull(ci), c.type)) }
                sb.append("</row>")
            }
            val cols = "<cols>" + sh.cols.mapIndexed { ci, c -> "<col min=\"${ci + 1}\" max=\"${ci + 1}\" width=\"${c.w}\" customWidth=\"1\"/>" }.joinToString("") + "</cols>"
            files["xl/worksheets/sheet${si + 1}.xml"] = "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>\n<worksheet xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\">" +
                "<sheetViews><sheetView workbookViewId=\"0\"><pane ySplit=\"1\" topLeftCell=\"A2\" activePane=\"bottomLeft\" state=\"frozen\"/></sheetView></sheetViews>" +
                cols + "<sheetData>" + sb + "</sheetData></worksheet>"
        }
        val bos = ByteArrayOutputStream()
        ZipOutputStream(bos).use { z ->
            for ((name, text) in files) {
                val data = text.toByteArray(Charsets.UTF_8)
                val e = ZipEntry(name)
                e.method = ZipEntry.STORED
                e.size = data.size.toLong(); e.compressedSize = data.size.toLong()
                e.crc = CRC32().also { it.update(data) }.value
                z.putNextEntry(e); z.write(data); z.closeEntry()
            }
        }
        return bos.toByteArray()
    }

    // ------------------------------------------------------------------ ανάγνωση
    fun read(bytes: ByteArray): List<Sheet> =
        if (bytes.size > 1 && bytes[0] == 0x50.toByte() && bytes[1] == 0x4B.toByte()) readXlsx(bytes) else readCsv(decodeText(bytes))

    private fun unzip(bytes: ByteArray): Map<String, ByteArray> {
        val out = HashMap<String, ByteArray>()
        ZipInputStream(ByteArrayInputStream(bytes)).use { z ->
            while (true) {
                val e = z.nextEntry ?: break
                if (!e.isDirectory) out[e.name] = z.readBytes()
            }
        }
        return out
    }

    private fun isDateFmt(id: Int, code: String?): Boolean {
        if (id in 14..22 || id in 27..36 || id in 45..47 || id in 50..58) return true
        if (code == null) return false
        val c = code.replace(Regex("\"[^\"]*\""), "").replace(Regex("\\[[^\\]]*\\]"), "").lowercase()
        return Regex("[dmyh]").containsMatchIn(c) && c != "general"
    }

    fun decodeX(s: String): String = Regex("_x([0-9A-Fa-f]{4})_").replace(s) { it.groupValues[1].toInt(16).toChar().toString() }

    private fun parseXml(b: ByteArray): org.w3c.dom.Document {
        val f = DocumentBuilderFactory.newInstance()
        f.isNamespaceAware = true
        try { f.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true) } catch (e: Exception) { /* όχι σε όλες τις υλοποιήσεις */ }
        try { f.isExpandEntityReferences = false } catch (e: Exception) { }
        return f.newDocumentBuilder().parse(ByteArrayInputStream(b))
    }

    private fun Node.elems(local: String): List<Element> {
        val out = mutableListOf<Element>()
        fun walk(n: Node) {
            val ch = n.childNodes
            for (i in 0 until ch.length) {
                val c = ch.item(i)
                if (c is Element) { if ((c.localName ?: c.nodeName.substringAfter(':')) == local) out.add(c); walk(c) }
            }
        }
        walk(this)
        return out
    }
    private fun Node.children(local: String): List<Element> {
        val out = mutableListOf<Element>()
        val ch = childNodes
        for (i in 0 until ch.length) { val c = ch.item(i); if (c is Element && (c.localName ?: c.nodeName.substringAfter(':')) == local) out.add(c) }
        return out
    }

    fun readXlsx(bytes: ByteArray): List<Sheet> {
        val z = unzip(bytes)
        fun file(name: String): ByteArray? = z[name] ?: z.entries.firstOrNull { it.key.equals(name, ignoreCase = true) }?.value
        val shared = file("xl/sharedStrings.xml")?.let { parseXml(it).documentElement.elems("si").map { si -> decodeX(si.elems("t").joinToString("") { it.textContent }) } } ?: emptyList()
        val dateXf = HashSet<Int>()
        file("xl/styles.xml")?.let {
            val d = parseXml(it).documentElement
            val fmts = HashMap<Int, String>()
            d.elems("numFmt").forEach { nf -> fmts[nf.getAttribute("numFmtId").toIntOrNull() ?: -1] = nf.getAttribute("formatCode") }
            d.elems("cellXfs").firstOrNull()?.children("xf")?.forEachIndexed { i, xf -> val id = xf.getAttribute("numFmtId").toIntOrNull() ?: 0; if (isDateFmt(id, fmts[id])) dateXf.add(i) }
        }
        val wb = parseXml(file("xl/workbook.xml") ?: throw IllegalArgumentException("xlsx")).documentElement
        val relMap = HashMap<String, String>()
        file("xl/_rels/workbook.xml.rels")?.let { parseXml(it).documentElement.elems("Relationship").forEach { r -> relMap[r.getAttribute("Id")] = r.getAttribute("Target") } }
        val sheets = mutableListOf<Sheet>()
        for (s in wb.elems("sheet")) {
            val rid = s.getAttributeNS("http://schemas.openxmlformats.org/officeDocument/2006/relationships", "id").ifEmpty { s.getAttribute("r:id") }
            var target = relMap[rid] ?: ""
            target = if (target.startsWith("/")) target.substring(1) else "xl/" + target.removePrefix("./")
            val xml = file(target) ?: continue
            val rows = ArrayList<MutableList<Cell?>>()
            parseXml(xml).documentElement.elems("row").forEach { r ->
                val ri = (r.getAttribute("r").toIntOrNull() ?: (rows.size + 1)) - 1
                val arr = ArrayList<Cell?>()
                var ci = 0
                r.children("c").forEach { c ->
                    val ref = c.getAttribute("r")
                    if (ref.isNotEmpty()) ci = colIndex(ref)
                    val tt = c.getAttribute("t")
                    val v = c.children("v").firstOrNull()?.textContent
                    val value: Cell? = when (tt) {
                        "s" -> Cell.S(shared.getOrNull(v?.toIntOrNull() ?: -1) ?: "")
                        "inlineStr" -> Cell.S(decodeX(c.elems("t").joinToString("") { it.textContent }))
                        "str" -> Cell.S(if (v == null) "" else decodeX(v))
                        "b" -> Cell.S(if (v == "1") "TRUE" else "FALSE")
                        "e" -> null
                        else -> if (!v.isNullOrEmpty()) {
                            val num = v.toDoubleOrNull()
                            if (num == null) Cell.S(v) else if ((c.getAttribute("s").toIntOrNull() ?: 0) in dateXf) Cell.D(serialToIso(num)) else Cell.N(num)
                        } else null
                    }
                    while (arr.size <= ci) arr.add(null)
                    arr[ci] = value
                    ci++
                }
                while (rows.size <= ri) rows.add(ArrayList())
                rows[ri] = arr
            }
            sheets.add(Sheet(s.getAttribute("name"), rows))
        }
        return sheets
    }

    fun decodeText(b: ByteArray): String {
        try {
            val dec = Charsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT).onUnmappableCharacter(CodingErrorAction.REPORT)
            return dec.decode(java.nio.ByteBuffer.wrap(b)).toString().removePrefix("﻿")
        } catch (e: CharacterCodingException) { /* όχι UTF-8 */ }
        return try { String(b, Charset.forName("windows-1253")) } catch (e: Exception) { String(b, Charsets.ISO_8859_1) }
    }

    fun readCsv(text: String): List<Sheet> {
        val lines = text.split(Regex("\r?\n")).take(60)
        var best = ';'; var score = -1
        for (d in listOf(';', ',', '\t')) {
            val counts = lines.map { l -> l.count { it == d } }
            val sc = counts.count { it > 0 } * maxOf(0, counts.maxOrNull() ?: 0)
            if (sc > score) { score = sc; best = d }
        }
        val rows = mutableListOf<MutableList<String>>()
        var row = mutableListOf<String>()
        val field = StringBuilder()
        var q = false
        var i = 0
        while (i < text.length) {
            val ch = text[i]
            if (q) {
                if (ch == '"') { if (i + 1 < text.length && text[i + 1] == '"') { field.append('"'); i++ } else q = false } else field.append(ch)
            } else if (ch == '"') q = true
            else if (ch == best) { row.add(field.toString()); field.setLength(0) }
            else if (ch == '\n') { row.add(field.toString().removeSuffix("\r")); rows.add(row); row = mutableListOf(); field.setLength(0) }
            else field.append(ch)
            i++
        }
        if (field.isNotEmpty() || row.isNotEmpty()) { row.add(field.toString().removeSuffix("\r")); rows.add(row) }
        return listOf(Sheet("CSV", rows.map { r -> r.map { c -> if (c.trim().isEmpty()) null else Cell.S(c.trim()) } }))
    }

    // ------------------------------------------------------------------ μετατροπή τιμών
    fun cellText(c: Cell?, fmt: Fmt? = null): String = when (c) {
        null -> ""
        is Cell.D -> fmt?.dateTime(c.iso) ?: c.iso
        is Cell.N -> Json.fmtNum(c.v)
        is Cell.S -> decodeX(c.v).replace("\r", " ").replace(Regex("\\s+"), " ").trim()
    }

    fun cellNum(c: Cell?): Double = when (c) {
        null -> Double.NaN
        is Cell.N -> c.v
        is Cell.D -> Double.NaN
        is Cell.S -> {
            val s = c.v.replace(" ", "").replace(Regex("€|EUR", RegexOption.IGNORE_CASE), "").replace(Regex("\\s"), "")
            if (!Regex("^[-+]?[\\d.,]+$").matches(s)) Double.NaN else U.parseNum(s)
        }
    }

    fun cellDate(c: Cell?): String? {
        fun valid(y: Int, mo: Int, d: Int, h: Int = 0, mi: Int = 0): String? {
            if (mo < 1 || mo > 12 || d < 1 || d > 31 || y < 1900 || y > 2200) return null
            return "$y-${U.pad(mo)}-${U.pad(d)}T${U.pad(h)}:${U.pad(mi)}"
        }
        return when (c) {
            null -> null
            is Cell.D -> c.iso
            is Cell.N -> {
                val v = c.v
                if (v == Math.rint(v) && v >= 19000101 && v <= 22001231) { val s = v.toLong().toString(); valid(s.take(4).toInt(), s.substring(4, 6).toInt(), s.substring(6, 8).toInt()) }
                else if (v > 20000 && v < 80000) serialToIso(v) else null
            }
            is Cell.S -> {
                val s = c.v.trim()
                Regex("^(\\d{4})(\\d{2})(\\d{2})$").find(s)?.let { val g = it.groupValues; return valid(g[1].toInt(), g[2].toInt(), g[3].toInt()) }
                Regex("^(\\d{4})-(\\d{1,2})-(\\d{1,2})(?:[ T](\\d{1,2}):(\\d{2}))?").find(s)?.let { val g = it.groupValues; return valid(g[1].toInt(), g[2].toInt(), g[3].toInt(), g[4].ifEmpty { "0" }.toInt(), g[5].ifEmpty { "0" }.toInt()) }
                Regex("^(\\d{1,2})[/.\\-](\\d{1,2})[/.\\-](\\d{2,4})(?:[ T,]+(\\d{1,2}):(\\d{2}))?").find(s)?.let {
                    val g = it.groupValues; var y = g[3].toInt(); if (y < 100) y += 2000
                    return valid(y, g[2].toInt(), g[1].toInt(), g[4].ifEmpty { "0" }.toInt(), g[5].ifEmpty { "0" }.toInt())
                }
                null
            }
        }
    }

    private fun looksLikeValue(c: Cell?): Boolean = when (c) {
        null -> false
        is Cell.S -> !cellNum(c).isNaN() || cellDate(c) != null
        else -> true
    }

    /** Γραμμή επικεφαλίδων: όλα κείμενο, όσο περισσότερα γίνεται, με δεδομένα από κάτω (ή μόνη της). */
    fun detectHeader(rows: List<List<Cell?>>): Int {
        var best = -1; var bc = 0; var alone = -1; var ac = 0
        for (i in 0 until minOf(rows.size, 40)) {
            val ne = rows[i].filter { it != null && cellText(it).isNotEmpty() }
            if (ne.size < 2 || ne.any { looksLikeValue(it) }) continue
            val next = rows.subList(i + 1, minOf(rows.size, i + 6)).filter { r -> r.count { it != null } >= 2 }
            if (next.isEmpty()) { if (ne.size > ac) { ac = ne.size; alone = i }; continue }
            if (ne.size > bc) { bc = ne.size; best = i }
        }
        return if (best >= 0) best else alone
    }
}
