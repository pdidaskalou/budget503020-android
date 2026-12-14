package gr.budget5030.core

import org.junit.Assert.assertTrue
import org.junit.Test

class CoreTest {
    @Test
    fun allCoreChecks() {
        val out = CoreChecks.runAll { name -> javaClass.classLoader!!.getResource(name)!!.readText() }
        val failures = out.filter { !it.startsWith("TOTAL") }
        println(out.last())
        assertTrue("Αποτυχίες:\n" + failures.joinToString("\n"), failures.isEmpty())
    }
}
