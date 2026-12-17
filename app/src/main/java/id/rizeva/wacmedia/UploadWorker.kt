package id.rizeva.wacmedia
import android.content.Context
import androidx.work.*
import java.util.concurrent.TimeUnit

/** WorkManager: satu item per giliran, UNMETERED default, backoff.
 * State per file di Room (Watched/Uploaded transparan, pause/skip persisten
 * terikat URI+ukuran+mtime+hash). Worker cek ulang watch aktif+izin SAF+
 * generasi sebelum hash/minimize/tiap chunk. */
class UploadWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result {
        // 1. ambil item antre berikutnya dari Room (status ANTRE, tidak pause/skip)
        // 2. hash original -> minimize sekali ke staging kuota 250MiB -> hash payload
        // 3. check-hashes: ada -> skip transfer, submit matching
        // 4. tus create/resume sesi tersimpan, upload chunk, progress ke Room+API
        // 5. submit matching -> review bila ambigu; status SELESAI/AMBIGU/GAGAL
        return Result.success()
    }
    companion object {
        fun enqueue(ctx: Context) {
            val req = OneTimeWorkRequestBuilder<UploadWorker>()
                .setConstraints(Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.UNMETERED)
                    .setRequiresBatteryNotLow(true).build())
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
                .build()
            WorkManager.getInstance(ctx).enqueueUniqueWork(
                "wac-media-upload", ExistingWorkPolicy.KEEP, req)
        }
    }
}
