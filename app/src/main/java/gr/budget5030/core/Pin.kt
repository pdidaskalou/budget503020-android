package gr.budget5030.core

import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/** PIN: αποθηκεύεται μόνο ως PBKDF2 hash με αλάτι. Καθυστέρηση μετά από λάθος προσπάθειες. */
object Pin {
    private const val ITER = 120_000

    fun valid(pin: String) = pin.length in 4..8 && pin.all { it in '0'..'9' }

    /** "pbkdf2$<iter>$<salt hex>$<hash hex>" */
    fun hash(pin: String, salt: ByteArray = ByteArray(16).also { SecureRandom().nextBytes(it) }, iter: Int = ITER): String {
        val spec = PBEKeySpec(pin.toCharArray(), salt, iter, 256)
        val h = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        return "pbkdf2$" + iter + "$" + hex(salt) + "$" + hex(h)
    }

    fun verify(pin: String, stored: String?): Boolean {
        if (stored.isNullOrEmpty()) return false
        val p = stored.split('$')
        if (p.size != 4 || p[0] != "pbkdf2") return false
        val again = hash(pin, unhex(p[2]), p[1].toIntOrNull() ?: return false)
        return MessageDigest.isEqual(again.toByteArray(), stored.toByteArray())
    }

    /** Δευτερόλεπτα αναμονής μετά από n συνεχόμενες λάθος προσπάθειες (0 για τις 5 πρώτες). */
    fun lockoutSeconds(fails: Int): Int = when {
        fails < 5 -> 0
        else -> minOf(300, 30 * (1 shl minOf(4, (fails - 5) / 5)))
    }

    private fun hex(b: ByteArray) = b.joinToString("") { "%02x".format(it.toInt() and 0xff) }
    private fun unhex(s: String) = ByteArray(s.length / 2) { s.substring(it * 2, it * 2 + 2).toInt(16).toByte() }
}
