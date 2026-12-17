package id.rizeva.wacmedia
// Compose UI (skeleton): layar Dipantau + Terunggah.
// - Folder SAF: path, status izin, jumlah file, terakhir scan, pause/resume/hapus
// - File per baris: nama, grup dugaan, ukuran, status
//   (terdeteksi/hash/minimize/antre/upload %/selesai/ambigu/gagal/perlu akses)
// - Aksi: pause/resume/skip/retry/detail; filter grup/status; cari nama
// - Review ambigu: kandidat grup/pengirim/waktu/preview, Pilih/Lewati/Batalkan
// Prinsip: tidak ada upload diam-diam; file luar folder watch tidak disentuh.
enum class FileStatus { TERDETEKSI, HASH, MINIMIZE, ANTRE, UPLOAD, SELESAI, AMBIGU, GAGAL, PERLU_AKSES, PAUSE, SKIP }
data class WatchedFile(val name: String, val groupGuess: String?, val size: Long,
                       val status: FileStatus, val progressPct: Int = 0)
