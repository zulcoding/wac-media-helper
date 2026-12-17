package id.rizeva.wacmedia

import android.app.Activity
import android.content.SharedPreferences
import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

// Debug prototype UI: configure wac base URL + helper token (stored only on
// device), view Watched/Uploaded status. No token or server is baked in.
class MainActivity : Activity() {
    private lateinit var prefs: SharedPreferences
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        try { buildUi() } catch (e: Throwable) { setContentView(TextView(this).apply { text = "WAC Media Helper\nError: " + e.message; textSize = 18f; setPadding(48,48,48,48) }) }
    }
    private fun buildUi() {
        prefs = getSharedPreferences("wac-media", MODE_PRIVATE)
        val pad = (16 * resources.displayMetrics.density).toInt()
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; setPadding(pad, pad, pad, pad)
        }
        fun label(t: String) = TextView(this).apply { text = t; textSize = 16f }
        val title = label("WAC Media Helper (debug)").apply { textSize = 22f }
        val url = EditText(this).apply {
            hint = "Base URL wac, contoh https://wac.example.com"
            setText(prefs.getString("base_url", ""))
        }
        val token = EditText(this).apply {
            hint = "Helper token (dari wac, disimpan di HP saja)"
            setText(prefs.getString("token", ""))
        }
        val status = label("Dipantau / Terunggah: belum ada folder dipilih.\n" +
            "Tidak ada upload diam-diam: setiap file tampil statusnya di sini.")
        val save = Button(this).apply {
            text = "Simpan konfigurasi"
            setOnClickListener {
                prefs.edit().putString("base_url", url.text.toString().trim())
                    .putString("token", token.text.toString().trim()).apply()
                Toast.makeText(this@MainActivity, "Tersimpan di HP", Toast.LENGTH_SHORT).show()
            }
        }
        root.addView(title); root.addView(label("Server")); root.addView(url)
        root.addView(label("Token")); root.addView(token); root.addView(save)
        root.addView(status)
        setContentView(ScrollView(this).apply { addView(root) })
    }
}
