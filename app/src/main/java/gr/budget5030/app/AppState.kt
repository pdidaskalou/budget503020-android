package gr.budget5030.app

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import gr.budget5030.core.Budget
import gr.budget5030.core.Fmt
import gr.budget5030.core.I18n
import gr.budget5030.core.JV
import gr.budget5030.core.Json
import gr.budget5030.core.U
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
import java.util.Locale

/** Αποθήκευση στο εσωτερικό της εφαρμογής: budget.json (+ budget.prev.json ως προηγούμενο). */
class Store(private val dir: File) {
    private val file get() = File(dir, "budget.json")
    private val prev get() = File(dir, "budget.prev.json")

    fun load(): JV.Obj? {
        for (f in listOf(file, prev)) {
            if (!f.exists()) continue
            try { return Json.parse(f.readText()) as? JV.Obj } catch (e: Exception) { /* δοκίμασε το προηγούμενο */ }
        }
        return null
    }

    @Synchronized
    fun save(text: String) {
        val tmp = File(dir, "budget.json.tmp")
        tmp.writeText(text)
        if (file.exists()) { prev.delete(); file.renameTo(prev) }
        if (!tmp.renameTo(file)) { file.writeText(text); tmp.delete() }
    }
}

/** Όλη η κατάσταση της εφαρμογής (αντίστοιχο του S της web). */
class AppState(context: Context) {
    private val store = Store(context.filesDir)
    private val prefs = context.getSharedPreferences("budget", Context.MODE_PRIVATE)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var saveJob: Job? = null

    /** Μετρητής αλλαγών: όποια οθόνη τον διαβάζει ξανασχεδιάζεται σε κάθε αλλαγή. */
    var rev by mutableIntStateOf(0)
        private set

    private val budget: Budget

    init {
        val sysLang = if (Locale.getDefault().language == "el") "el" else "en"
        val loaded = store.load()
        val data = loaded ?: Budget.defaultData(sysLang)
        budget = Budget(data, data.obj("settings")?.str("lang")?.ifEmpty { null } ?: sysLang).normalize()
        budget.lang = budget.settings.str("lang").ifEmpty { sysLang }
        if (loaded == null) store.save(Json.stringify(budget.d))
    }

    /** Τα δεδομένα· η ανάγνωση εγγράφει την οθόνη για ανανέωση. */
    val b: Budget get() { rev; return budget }
    val lang: String get() = b.lang
    val fmt: Fmt get() = b.fmt()
    fun t(key: String, vars: Map<String, Any?> = emptyMap()) = I18n.t(lang, key, vars)

    // ---- προβολή (όπως S.view, S.month κ.λπ.)
    var view by mutableStateOf("dashboard")
    var month by mutableStateOf(U.thisMonth())
    var periodYear by mutableStateOf(false)
    var year by mutableStateOf(U.thisMonth().take(4).toInt())
    var entryFilter by mutableStateOf("all")
    var qEntries by mutableStateOf("")
    var qAccounts by mutableStateOf("")
    var searchEntries by mutableStateOf(false)
    var searchAccounts by mutableStateOf(false)
    var accId by mutableStateOf<String?>(null)
    var carId by mutableStateOf<String?>(null)
    var carPeriod by mutableStateOf("all")
    var blurNums by mutableStateOf(prefs.getBoolean("blur", false))
    var saving by mutableStateOf(false)
    var toast by mutableStateOf<String?>(null)

    /** Ανοιχτό παράθυρο (φόρμα/επιβεβαίωση). */
    var dialog by mutableStateOf<(@androidx.compose.runtime.Composable () -> Unit)?>(null)
    fun open(d: @androidx.compose.runtime.Composable () -> Unit) { dialog = d }
    fun close() { dialog = null }

    fun toggleBlur() { blurNums = !blurNums; prefs.edit().putBoolean("blur", blurNums).apply() }

    fun periodMonths(): List<String> = budget.periodMonths(month, periodYear)
    fun inPeriod(d: String?): Boolean = !d.isNullOrEmpty() && (if (periodYear) d.take(4) == month.take(4) else d.take(7) == month)
    fun periodLabel(): String = if (periodYear) month.take(4) else monthLabel(month)
    fun monthLabel(m: String): String = monthName(m.substring(5, 7).toInt(), false) + " " + m.take(4)
    fun monthName(i: Int, short: Boolean): String {
        val el = if (short) listOf("Ιαν", "Φεβ", "Μαρ", "Απρ", "Μάι", "Ιουν", "Ιουλ", "Αυγ", "Σεπ", "Οκτ", "Νοε", "Δεκ")
        else listOf("Ιανουάριος", "Φεβρουάριος", "Μάρτιος", "Απρίλιος", "Μάιος", "Ιούνιος", "Ιούλιος", "Αύγουστος", "Σεπτέμβριος", "Οκτώβριος", "Νοέμβριος", "Δεκέμβριος")
        val en = if (short) listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")
        else listOf("January", "February", "March", "April", "May", "June", "July", "August", "September", "October", "November", "December")
        return (if (lang == "el") el else en)[i - 1]
    }

    /** Μετά από κάθε αλλαγή: ανανέωση οθόνης και αποθήκευση (με μικρή καθυστέρηση). */
    fun commit() {
        rev++
        saving = true
        saveJob?.cancel()
        saveJob = scope.launch {
            delay(250)
            val text = Json.stringify(budget.d)
            try {
                kotlinx.coroutines.withContext(Dispatchers.IO) { store.save(text) }
            } catch (e: Exception) {
                toast = t("saveFailed")
            }
            saving = false
        }
    }

    /** Αλλαγή χωρίς άμεση ανανέωση (π.χ. όνομα κατηγορίας όσο πληκτρολογείς). */
    fun queueSave() { rev++; commit() }

    fun setLang(l: String) { budget.lang = l; budget.settings.put("lang", l); commit() }

    /** Αντικατάσταση όλων των δεδομένων (Εισαγωγή JSON). */
    fun replaceData(d: JV.Obj) {
        budget.d = d
        budget.normalize()
        budget.lang = budget.settings.str("lang").ifEmpty { budget.lang }
        accId = null; carId = null
        commit()
    }

    fun exportJsonText(): String = Budget.exportText(budget.d)

    fun show(msg: String) { toast = msg }

    // ---- PIN
    val pinHash: String? get() = prefs.getString("pin", null)
    var bioEnabled: Boolean
        get() = prefs.getBoolean("bio", false)
        set(v) { prefs.edit().putBoolean("bio", v).apply(); rev++ }
    fun setPin(hash: String?) { prefs.edit().apply { if (hash == null) remove("pin").remove("bio") else putString("pin", hash) }.apply(); rev++ }
    var pinFails: Int
        get() = prefs.getInt("pinFails", 0)
        set(v) { prefs.edit().putInt("pinFails", v).putLong("pinFailAt", System.currentTimeMillis()).apply() }
    val pinFailAt: Long get() = prefs.getLong("pinFailAt", 0)
    var locked by mutableStateOf(prefs.getString("pin", null) != null)
}
