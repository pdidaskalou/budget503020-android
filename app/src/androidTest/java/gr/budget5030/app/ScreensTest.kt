package gr.budget5030.app

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.printToString
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.services.storage.TestStorage
import gr.budget5030.core.Budget
import gr.budget5030.core.I18n
import gr.budget5030.core.Json
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * Περνά από όλες τις οθόνες με δοκιμαστικά δεδομένα και κρατά εικόνες.
 * Ελέγχει ότι τίποτα δεν «κρασάρει» και ότι το PIN κλειδώνει/ξεκλειδώνει.
 */
@RunWith(AndroidJUnit4::class)
class ScreensTest {
    @get:Rule val rule = createEmptyComposeRule()
    private val ctx: Context get() = InstrumentationRegistry.getInstrumentation().targetContext
    private fun t(k: String) = I18n.t("el", k)
    private var shot = 0

    @Before fun seed() {
        ctx.getSharedPreferences("budget", Context.MODE_PRIVATE).edit().clear().commit()
        val demo = InstrumentationRegistry.getInstrumentation().context.assets.open("demo.json").use { it.readBytes() }
        // Η εφαρμογή διαβάζει τα δεδομένα (σκέτα ή μέσα σε εξαγωγή) από filesDir/budget.json
        val data = Budget.fromImport(String(demo, Charsets.UTF_8))!!
        File(ctx.filesDir, "budget.json").writeText(Json.stringify(data))
        File(ctx.filesDir, "budget.prev.json").delete()
    }

    private fun snap(name: String) {
        rule.waitForIdle(); Thread.sleep(400)
        val bmp: Bitmap = InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot() ?: return
        shot++
        TestStorage().openOutputFile(String.format("%02d-%s.png", shot, name)).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
    private fun scroll(name: String, times: Int) {
        repeat(times) { i -> rule.onNodeWithTag("content").performTouchInput { swipeUp(startY = bottom * 0.85f, endY = bottom * 0.25f, durationMillis = 900) }; snap("$name-${i + 2}") }
    }
    private fun nav(k: String) { rule.onNodeWithTag("nav_$k").performClick(); rule.waitForIdle() }
    private fun more(k: String) { nav("more"); rule.onNodeWithTag("more_$k").performClick(); rule.waitForIdle() }
    private fun back() { InstrumentationRegistry.getInstrumentation().uiAutomation.performGlobalAction(android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_BACK); rule.waitForIdle(); Thread.sleep(300) }

    @Test fun walkAllScreens() {
        ActivityScenario.launch(MainActivity::class.java).use {
            snap("dashboard"); scroll("dashboard", 3)
            rule.onNodeWithTag("fab").performClick(); snap("entry-form"); back()

            nav("entries"); snap("entries"); scroll("entries", 2)
            nav("accounts"); snap("accounts"); scroll("accounts", 2)
            rule.onNodeWithTag("fab").performClick(); snap("move-form"); back()
            nav("cars"); snap("cars"); scroll("cars", 2)
            rule.onNodeWithTag("fab").performClick(); snap("fuel-form"); back()

            more("year"); snap("year"); scroll("year", 3)
            more("goals"); snap("goals")
            more("settings"); snap("settings"); scroll("settings", 6)
            more("help"); snap("help"); scroll("help", 2)
            more("donate"); snap("donate")
        }
    }

    @Test fun pinLockAndUnlock() {
        ActivityScenario.launch(MainActivity::class.java).use {
            more("settings"); snap("settings-before-pin")
            try { rule.onNodeWithText(t("lockSet")).performScrollTo().performClick() }
            catch (e: Throwable) { TestStorage().openOutputFile("tree.txt").use { it.write(rule.onRoot().printToString(maxDepth = 60).toByteArray()) }; throw e }
            rule.waitForIdle()
            rule.onNodeWithText(t("pinNew")).performTextInput("2468")
            rule.onNodeWithText(t("pinRepeat")).performTextInput("2468")
            snap("pin-set")
            rule.onNodeWithTag("dlg_submit").performClick(); rule.waitForIdle(); Thread.sleep(300)
            assertTrue(ctx.getSharedPreferences("budget", Context.MODE_PRIVATE).getString("pin", null) != null)
        }
        ActivityScenario.launch(MainActivity::class.java).use {
            snap("lock-screen")
            rule.onNodeWithText("1").performClick(); rule.onNodeWithText("1").performClick()
            rule.onNodeWithText("1").performClick(); rule.onNodeWithText("1").performClick()
            rule.onNodeWithText(t("unlock")).performClick()
            rule.waitForIdle(); snap("lock-wrong")
            for (d in listOf("2", "4", "6", "8")) rule.onNodeWithText(d).performClick()
            rule.waitForIdle(); Thread.sleep(300)
            rule.onNodeWithTag("nav_dashboard").assertExists()
            snap("unlocked")
        }
        assertTrue(ctx.getSharedPreferences("budget", Context.MODE_PRIVATE).getString("pin", null) != null)
    }
}
