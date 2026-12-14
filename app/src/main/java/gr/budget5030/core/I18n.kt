package gr.budget5030.core

/** Μεταφράσεις: όλες της web εφαρμογής + όσες χρειάζεται μόνο η εφαρμογή Android. */
object I18n {
    private val extraEl = hashMapOf(
        "appSubLocal" to "Κανόνας 50/30/20 · δεδομένα μόνο στη συσκευή",
        "lockTitle" to "Κλείδωμα με PIN",
        "lockHint" to "Όταν είναι ενεργό, η εφαρμογή ζητά PIN κάθε φορά που ανοίγει ή επιστρέφεις σε αυτήν μετά από 1 λεπτό.",
        "lockOn" to "Ενεργό", "lockOff" to "Ανενεργό",
        "lockSet" to "Ορισμός PIN", "lockChange" to "Αλλαγή PIN", "lockRemove" to "Κατάργηση PIN",
        "pinNew" to "Νέο PIN (4–8 ψηφία)", "pinRepeat" to "Επανάληψη PIN", "pinEnter" to "Πληκτρολόγησε το PIN",
        "pinCurrent" to "Τωρινό PIN", "pinWrong" to "Λάθος PIN.", "pinMismatch" to "Τα PIN δεν ταιριάζουν.",
        "pinShort" to "Το PIN πρέπει να έχει 4 έως 8 ψηφία.", "pinSaved" to "Το PIN αποθηκεύτηκε.", "pinRemoved" to "Το PIN καταργήθηκε.",
        "pinWait" to "Πολλές λάθος προσπάθειες. Δοκίμασε ξανά σε {s} δευτερόλεπτα.",
        "bioUse" to "Ξεκλείδωμα και με δακτυλικό αποτύπωμα", "bioTitle" to "Ξεκλείδωμα", "bioSub" to "Χρησιμοποίησε το δακτυλικό σου αποτύπωμα",
        "bioButton" to "Δακτυλικό αποτύπωμα", "bioUnavailable" to "Η συσκευή δεν έχει ενεργό δακτυλικό αποτύπωμα.",
        "unlock" to "Ξεκλείδωμα", "pinForgotHint" to "Αν ξεχάσεις το PIN, τα δεδομένα δεν ανακτώνται. Κράτα αντίγραφο με «Εξαγωγή JSON».",
        "localData" to "Τα δεδομένα αποθηκεύονται μόνο σε αυτή τη συσκευή. Για μεταφορά ή αντίγραφο ασφαλείας χρησιμοποίησε την «Εξαγωγή JSON».",
        "exportedTo" to "Αποθηκεύτηκε: {name}", "saveFailed" to "Η αποθήκευση απέτυχε.", "fileReadFailed" to "Δεν ήταν δυνατή η ανάγνωση του αρχείου.",
        "openDonate" to "Δωρεά", "noBrowser" to "Δεν βρέθηκε πρόγραμμα περιήγησης.",
        "pick" to "Επιλογή", "today" to "Σήμερα", "ok" to "OK", "clear" to "Καθαρισμός", "none" to "—", "yes" to "Ναι", "no" to "Όχι",
        "menu" to "Μενού", "aboutApp" to "Σχετικά", "close" to "Κλείσιμο", "period" to "Περίοδος", "time" to "Ώρα",
    )
    private val extraEn = hashMapOf(
        "appSubLocal" to "50/30/20 rule · data only on this device",
        "lockTitle" to "PIN lock",
        "lockHint" to "When on, the app asks for the PIN every time it opens or when you come back after 1 minute.",
        "lockOn" to "On", "lockOff" to "Off",
        "lockSet" to "Set PIN", "lockChange" to "Change PIN", "lockRemove" to "Remove PIN",
        "pinNew" to "New PIN (4–8 digits)", "pinRepeat" to "Repeat PIN", "pinEnter" to "Enter your PIN",
        "pinCurrent" to "Current PIN", "pinWrong" to "Wrong PIN.", "pinMismatch" to "The PINs do not match.",
        "pinShort" to "The PIN must have 4 to 8 digits.", "pinSaved" to "PIN saved.", "pinRemoved" to "PIN removed.",
        "pinWait" to "Too many wrong attempts. Try again in {s} seconds.",
        "bioUse" to "Also unlock with fingerprint", "bioTitle" to "Unlock", "bioSub" to "Use your fingerprint",
        "bioButton" to "Fingerprint", "bioUnavailable" to "This device has no fingerprint set up.",
        "unlock" to "Unlock", "pinForgotHint" to "If you forget the PIN, the data cannot be recovered. Keep a copy with “Export JSON”.",
        "localData" to "Data is stored only on this device. To move it or keep a backup, use “Export JSON”.",
        "exportedTo" to "Saved: {name}", "saveFailed" to "Saving failed.", "fileReadFailed" to "Could not read the file.",
        "openDonate" to "Donate", "noBrowser" to "No web browser found.",
        "pick" to "Select", "today" to "Today", "ok" to "OK", "clear" to "Clear", "none" to "—", "yes" to "Yes", "no" to "No",
        "menu" to "Menu", "aboutApp" to "About", "close" to "Close", "period" to "Period", "time" to "Time",
    )

    fun has(key: String): Boolean = I18nData.el.containsKey(key) || extraEl.containsKey(key)

    fun t(lang: String, key: String, vars: Map<String, Any?> = emptyMap()): String {
        val primary = if (lang == "en") I18nData.en else I18nData.el
        val extra = if (lang == "en") extraEn else extraEl
        var s = primary[key] ?: extra[key] ?: I18nData.el[key] ?: extraEl[key] ?: key
        for ((k, v) in vars) s = s.replace("{$k}", v?.toString() ?: "")
        return s
    }
}
