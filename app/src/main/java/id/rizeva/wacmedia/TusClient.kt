package id.rizeva.wacmedia
import java.io.File
import java.io.RandomAccessFile
import java.net.HttpURLConnection
import java.net.URL

/** tus resumable client: HEAD offset -> PATCH 4MiB chunks.
 * Retry transparan OFF: setiap retry cek generasi pause/skip dulu (plan §18). */
class TusClient(private val baseUrl: String, private val token: String) {
    fun create(size: Long, sha256: String, chatJid: String): String {
        val c = conn("$baseUrl/api/tus", "POST")
        c.setRequestProperty("Upload-Length", size.toString())
        c.setRequestProperty("Upload-Metadata", "sha256 $sha256,chat $chatJid")
        check(c.responseCode in 200..299) { "tus create ${c.responseCode}" }
        return c.getHeaderField("Location") ?: error("no Location")
    }
    fun offset(sessionUrl: String): Long {
        val c = conn(sessionUrl, "HEAD")
        check(c.responseCode in 200..299) { "tus head ${c.responseCode}" }
        return c.getHeaderField("Upload-Offset")?.toLong() ?: 0L
    }
    /** Upload/resume; generationOk dicek sebelum tiap chunk. Return true selesai. */
    fun upload(sessionUrl: String, file: File, generationOk: () -> Boolean,
               onProgress: (Long) -> Unit): Boolean {
        var off = offset(sessionUrl)
        RandomAccessFile(file, "r").use { raf ->
            val buf = ByteArray(4 * 1024 * 1024)
            while (off < file.length()) {
                if (!generationOk()) return false // pause/skip: tidak ada PATCH baru
                raf.seek(off)
                val n = raf.read(buf)
                if (n <= 0) break
                val c = conn(sessionUrl, "PATCH")
                c.setRequestProperty("Upload-Offset", off.toString())
                c.setRequestProperty("Content-Type", "application/offset+octet-stream")
                c.doOutput = true
                c.outputStream.use { it.write(buf, 0, n) }
                if (c.responseCode == 409) { off = offset(sessionUrl); continue }
                check(c.responseCode in 200..299) { "tus patch ${c.responseCode}" }
                off = c.getHeaderField("Upload-Offset")?.toLong() ?: (off + n)
                onProgress(off)
            }
        }
        return off >= file.length()
    }
    private fun conn(u: String, m: String): HttpURLConnection =
        (URL(u).openConnection() as HttpURLConnection).apply {
            requestMethod = m
            setRequestProperty("Authorization", "Bearer $token")
            setRequestProperty("Tus-Resumable", "1.0.0")
            connectTimeout = 30_000; readTimeout = 120_000
            instanceFollowRedirects = false
        }
}
