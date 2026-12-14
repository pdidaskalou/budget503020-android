package gr.budget5030.app

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.SystemClock
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import gr.budget5030.core.Budget
import gr.budget5030.core.ExcelIO
import gr.budget5030.core.JV
import gr.budget5030.core.Pin
import gr.budget5030.core.Sheets
import gr.budget5030.core.U
import kotlinx.coroutines.launch

const val DONATE_PAYPAL = "https://paypal.me/PeriklisDidaskalou"
const val DONATE_REVOLUT = "https://revolut.me/pdidaskalou"

class MainActivity : FragmentActivity() {
    private lateinit var app: AppState
    private var stoppedAt = 0L

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        app = AppState(applicationContext)
        // Κλείδωμα όταν η εφαρμογή επιστρέφει μετά από 1 λεπτό στο παρασκήνιο
        ProcessLifecycleOwner.get().lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onStop(owner: LifecycleOwner) { stoppedAt = SystemClock.elapsedRealtime() }
            override fun onStart(owner: LifecycleOwner) {
                if (app.pinHash != null && stoppedAt > 0 && SystemClock.elapsedRealtime() - stoppedAt > 60_000) app.locked = true
            }
        })
        setContent { BudgetTheme { Root(app) } }
    }

    fun bioAvailable(): Boolean =
        BiometricManager.from(this).canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_WEAK) == BiometricManager.BIOMETRIC_SUCCESS

    fun bioUnlock(onOk: () -> Unit) {
        val prompt = BiometricPrompt(this, ContextCompat.getMainExecutor(this), object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) { onOk() }
        })
        prompt.authenticate(BiometricPrompt.PromptInfo.Builder().setTitle(app.t("bioTitle")).setSubtitle(app.t("bioSub"))
            .setNegativeButtonText(app.t("pinEnter")).setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_WEAK).build())
    }

    fun openUrl(url: String) {
        try { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) } catch (e: ActivityNotFoundException) { app.show(app.t("noBrowser")) }
    }

    val versionName: String by lazy { try { packageManager.getPackageInfo(packageName, 0).versionName ?: "" } catch (e: Exception) { "" } }
}

@Composable
fun Root(app: AppState) {
    val act = androidx.compose.ui.platform.LocalContext.current as MainActivity
    if (app.locked && app.pinHash != null) { LockScreen(app, act); return }
    Main(app, act)
}

// ================================================================== κύρια οθόνη
@Composable
fun Main(app: AppState, act: MainActivity) {
    val ctx = act
    val snack = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    LaunchedEffect(app.toast) { app.toast?.let { msg -> app.toast = null; scope.launch { snack.showSnackbar(msg) } } }

    // ---- αρχεία (Storage Access Framework: ο χρήστης διαλέγει πού)
    var pendingBytes by remember { mutableStateOf<ByteArray?>(null) }
    var pendingImport by remember { mutableStateOf<JV.Obj?>(null) }
    var xlsTarget by remember { mutableStateOf("entries") }
    val saveJson = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) try { ctx.contentResolver.openOutputStream(uri, "wt")!!.use { it.write(app.exportJsonText().toByteArray()) }; app.show(app.t("exportedTo", mapOf("name" to (uri.lastPathSegment ?: "")))) } catch (e: Exception) { app.show(app.t("saveFailed")) }
    }
    val openJson = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val text = try { ctx.contentResolver.openInputStream(uri)!!.use { it.readBytes() }.toString(Charsets.UTF_8) } catch (e: Exception) { null }
            val d = text?.let { Budget.fromImport(it) }
            if (d == null) app.show(app.t("importBad")) else pendingImport = d
        }
    }
    val saveXlsx = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")) { uri ->
        val bytes = pendingBytes
        if (uri != null && bytes != null) try { ctx.contentResolver.openOutputStream(uri, "wt")!!.use { it.write(bytes) }; app.show(app.t("exportedTo", mapOf("name" to (uri.lastPathSegment ?: "")))) } catch (e: Exception) { app.show(app.t("saveFailed")) }
        pendingBytes = null
    }
    val openXlsx = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            try {
                val bytes = ctx.contentResolver.openInputStream(uri)!!.use { it.readBytes() }
                val name = uri.lastPathSegment?.substringAfterLast('/') ?: "Import"
                val sheets = Sheets.read(bytes)
                if (sheets.isEmpty()) app.show(app.t("imp_badFile")) else {
                    val io = ExcelIO(app.b)
                    val st = io.open(xlsTarget, sheets, name, app.accId)
                    app.open { ImportDialog(app, io, st) }
                }
            } catch (e: Exception) { app.show(app.t("imp_badFile")) }
        }
    }
    fun exportX(target: String) {
        val r = ExcelIO(app.b).export(target)
        if (r == null) { app.show(app.t("noAccounts")); return }
        pendingBytes = r.first; saveXlsx.launch(r.second)
    }
    fun importX(target: String) {
        if (target == "moves" && app.b.list("accounts").isEmpty()) { app.show(app.t("imp_noAcc")); return }
        xlsTarget = target
        openXlsx.launch(arrayOf("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", "text/csv", "text/comma-separated-values", "text/plain", "application/octet-stream", "*/*"))
    }

    var moreOpen by remember { mutableStateOf(false) }
    BackHandler(enabled = app.dialog != null || app.view != "dashboard") {
        if (app.dialog != null) app.close() else app.view = "dashboard"
    }
    val scroll = rememberScrollState()
    LaunchedEffect(app.view) { scroll.scrollTo(0) }

    Scaffold(
        containerColor = C.bg,
        snackbarHost = { SnackbarHost(snack) },
        bottomBar = {
            NavigationBar(containerColor = Color.White) {
                val items = listOf("dashboard" to "📊", "entries" to "🧾", "accounts" to "🏦", "cars" to "⛽")
                items.forEach { (k, ic) ->
                    NavigationBarItem(selected = app.view == k, onClick = { app.view = k }, modifier = Modifier.testTag("nav_$k"), icon = { Text(ic, fontSize = 20.sp) },
                        label = { val l = app.t("nav_$k"); Text(l, fontSize = if (l.length > 11) 9.sp else 10.sp, maxLines = 1, softWrap = false, letterSpacing = if (l.length > 11) (-0.3).sp else 0.sp) },
                        colors = NavigationBarItemDefaults.colors(indicatorColor = C.lavSoft, selectedTextColor = C.navy))
                }
                NavigationBarItem(selected = app.view !in items.map { it.first }, onClick = { moreOpen = true }, modifier = Modifier.testTag("nav_more"), icon = { Text("☰", fontSize = 20.sp) },
                    label = { Text(app.t("menu"), fontSize = 10.sp, maxLines = 1, softWrap = false) }, colors = NavigationBarItemDefaults.colors(indicatorColor = C.lavSoft))
            }
        },
        floatingActionButton = {
            val b = app.b
            val action: (() -> Unit)? = when (app.view) {
                "dashboard", "entries" -> ({ app.open { EntryForm(app, null) } })
                "accounts" -> ({ if (b.list("accounts").isEmpty()) app.open { AccountForm(app, null) } else app.open { MoveForm(app, null) } })
                "cars" -> ({ if (b.list("cars").isEmpty()) app.open { CarForm(app, null) } else app.open { FuelForm(app, null) } })
                "goals" -> ({ app.open { GoalForm(app, null) } })
                else -> null
            }
            if (action != null) FloatingActionButton(onClick = action, modifier = Modifier.testTag("fab"), containerColor = C.navy, contentColor = Color.White, shape = RoundedCornerShape(18.dp)) { Text("+", fontSize = 28.sp) }
        },
    ) { pad ->
        Column(Modifier.fillMaxSize().padding(pad).testTag("content").verticalScroll(scroll).padding(horizontal = 12.dp).padding(bottom = 90.dp)) {
            when (app.view) {
                "dashboard" -> DashboardScreen(app)
                "entries" -> EntriesScreen(app, { exportX("entries") }, { importX("entries") })
                "accounts" -> AccountsScreen(app, { exportX("accounts") }, { importX("moves") })
                "cars" -> CarsScreen(app, { exportX("cars") }, { importX("fuel") })
                "year" -> YearScreen(app)
                "goals" -> GoalsScreen(app)
                "settings" -> SettingsScreen(app, { saveJson.launch("budget-" + U.today() + ".json") }, { openJson.launch(arrayOf("application/json", "text/plain", "application/octet-stream", "*/*")) }, act.bioAvailable())
                "help" -> HelpScreen(app)
                "donate" -> DonateScreen(app, act)
            }
            Footer(app, act)
        }
    }

    if (moreOpen) MoreMenu(app, { moreOpen = false })
    app.dialog?.invoke()
    pendingImport?.let { d ->
        ConfirmDialog(app, app.t("importConfirm"), onYes = { app.replaceData(d); pendingImport = null; app.show(app.t("importOk")) }, onNo = { pendingImport = null })
    }
}

@Composable
fun MoreMenu(app: AppState, onClose: () -> Unit) {
    Dialog(onDismissRequest = onClose) {
        Column(Modifier.widthIn(max = 420.dp).fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(Color.White).padding(10.dp)) {
            listOf("year" to "📅", "goals" to "🎯", "settings" to "⚙️", "help" to "❓", "donate" to "💙").forEach { (k, ic) ->
                Row(Modifier.fillMaxWidth().testTag("more_$k").clip(RoundedCornerShape(14.dp)).clickable { app.view = k; onClose() }.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(ic, fontSize = 20.sp); HSpace(12)
                    Text(if (k == "donate") app.t("donateTitle") else app.t("nav_$k"), fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

/** Κάτω μέρος κάθε σελίδας: φράση δωρεάς και έκδοση (όπως στη web). */
@Composable
fun Footer(app: AppState, act: MainActivity) {
    Column(Modifier.fillMaxWidth().padding(top = 28.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Divider()
        VSpace(12)
        Text(buildAnnotatedString {
            append(app.t("donateLine") + " ")
            withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = C.navy)) { append(app.t("donateLink") + " 💙") }
            append(".")
        }, fontSize = 13.sp, color = C.ink2, textAlign = TextAlign.Center, modifier = Modifier.clickable { app.view = "donate" }.padding(horizontal = 8.dp))
        VSpace(6)
        Muted(app.t("versionLbl") + " " + act.versionName, size = 11)
    }
}

@Composable
fun DonateScreen(app: AppState, act: MainActivity) {
    CardBox {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("💙", fontSize = 40.sp)
            Text(app.t("donateTitle"), fontSize = 22.sp, fontWeight = FontWeight.Bold, color = C.navy)
            Text(app.t("donateIntro"), textAlign = TextAlign.Center, fontSize = 15.sp)
            DonateBtn("P", app.t("donatePaypal"), Color(0xFF003087)) { act.openUrl(DONATE_PAYPAL) }
            DonateBtn("R", app.t("donateRevolut"), Color(0xFF191C1F)) { act.openUrl(DONATE_REVOLUT) }
            Muted(app.t("donateHow"), align = TextAlign.Center, size = 12)
            Text(app.t("donateThanks"), fontWeight = FontWeight.Bold, color = C.navy)
            SmallBtn(app.t("back"), onClick = { app.view = "dashboard" })
        }
    }
}

@Composable
private fun DonateBtn(logo: String, label: String, bg: Color, onClick: () -> Unit) {
    Row(Modifier.widthIn(min = 240.dp).clip(RoundedCornerShape(50)).background(bg).clickable(onClick = onClick).padding(horizontal = 20.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
        Box(Modifier.size(26.dp).clip(CircleShape).background(Color.White), contentAlignment = Alignment.Center) { Text(logo, color = bg, fontWeight = FontWeight.Black) }
        HSpace(10); Text(label, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
    }
}

@Composable
fun HelpScreen(app: AppState) {
    TopBar(app, app.t("nav_help"))
    CardBox {
        (if (app.lang == "en") HelpData.en else HelpData.el).forEach { (t, x) ->
            val txt = buildAnnotatedString {
                if (t == "li") append("•  ")
                x.split("**").forEachIndexed { i, part -> if (i % 2 == 1) withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(part) } else append(part) }
            }
            when (t) {
                "h3" -> Text(txt, fontSize = 19.sp, fontWeight = FontWeight.Bold, color = C.navy, modifier = Modifier.padding(top = 4.dp, bottom = 4.dp))
                "h4" -> Text(txt, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = C.green, modifier = Modifier.padding(top = 14.dp, bottom = 2.dp))
                "li" -> Text(txt, fontSize = 14.sp, modifier = Modifier.padding(start = 8.dp, top = 3.dp))
                else -> Text(txt, fontSize = 14.sp, modifier = Modifier.padding(top = 4.dp))
            }
        }
    }
}

// ================================================================== κλείδωμα
@Composable
fun LockScreen(app: AppState, act: MainActivity) {
    var pin by remember { mutableStateOf("") }
    var err by remember { mutableStateOf("") }
    val bio = app.bioEnabled && act.bioAvailable()
    LaunchedEffect(Unit) { if (bio) act.bioUnlock { app.locked = false } }
    fun tryPin(p: String) {
        val wait = Pin.lockoutSeconds(app.pinFails) - ((System.currentTimeMillis() - app.pinFailAt) / 1000).toInt()
        if (wait > 0) { err = app.t("pinWait", mapOf("s" to wait)); pin = ""; return }
        if (Pin.verify(p, app.pinHash)) { app.pinFails = 0; app.locked = false }
        else { app.pinFails = app.pinFails + 1; err = app.t("pinWrong"); pin = "" }
    }
    Column(Modifier.fillMaxSize().background(C.navy).padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Text("🔒", fontSize = 40.sp)
        Text(app.t("appName"), color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold)
        Text(app.t("pinEnter"), color = Color.White.copy(alpha = .85f), modifier = Modifier.padding(top = 6.dp, bottom = 16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            repeat(maxOf(4, pin.length)) { i -> Box(Modifier.size(14.dp).clip(CircleShape).background(if (i < pin.length) Color.White else Color.White.copy(alpha = .3f))) }
        }
        Text(err, color = Color(0xFFFFD2D2), modifier = Modifier.padding(top = 10.dp), textAlign = TextAlign.Center)
        VSpace(12)
        val keys = listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", if (bio) "👆" else "", "0", "⌫")
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            keys.chunked(3).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                    row.forEach { k ->
                        Box(Modifier.size(70.dp).clip(CircleShape).background(if (k.isEmpty()) Color.Transparent else Color.White.copy(alpha = .12f))
                            .clickable(enabled = k.isNotEmpty()) {
                                when (k) {
                                    "⌫" -> pin = pin.dropLast(1)
                                    "👆" -> act.bioUnlock { app.locked = false }
                                    else -> if (pin.length < 8) { pin += k; err = ""; if (pin.length >= 4 && Pin.verify(pin, app.pinHash)) tryPin(pin) }
                                }
                            }, contentAlignment = Alignment.Center) { Text(k, color = Color.White, fontSize = 26.sp) }
                    }
                }
            }
        }
        VSpace(14)
        Box(Modifier.clip(RoundedCornerShape(50)).background(Color.White).clickable { if (pin.length >= 4) tryPin(pin) else err = app.t("pinShort") }.padding(horizontal = 28.dp, vertical = 10.dp)) {
            Text(app.t("unlock"), color = C.navy, fontWeight = FontWeight.Bold)
        }
    }
}
