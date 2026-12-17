package id.rizeva.wacmedia
import java.io.File
import java.io.InputStream
import java.security.MessageDigest

object HashFirst {
    fun sha256(file: File): String = file.inputStream().use { sha256(it) }
    fun sha256(input: InputStream): String {
        val d = MessageDigest.getInstance("SHA-256")
        val buf = ByteArray(64 * 1024)
        while (true) { val n = input.read(buf); if (n < 0) break; d.update(buf, 0, n) }
        return d.digest().joinToString("") { "%02x".format(it) }
    }
    // check-hashes batch POST /api/media/check-hashes {hashes:[...]} -> existing set;
    // hash ada = skip transfer, linking tetap submit. Implementasi HTTP di ApiClient.
}
