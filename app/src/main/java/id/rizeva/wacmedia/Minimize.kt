package id.rizeva.wacmedia
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import java.io.File
import java.io.FileOutputStream

/** Profil plan §3: foto 1600px WebP q78, screenshot 2200px q88, poster video 960px.
 * Decode sampling, strip EXIF (re-encode), orientasi dikoreksi pemanggil. */
object Minimize {
    fun image(src: File, dst: File, screenshot: Boolean): File {
        val maxSide = if (screenshot) 2200 else 1600
        val quality = if (screenshot) 88 else 78
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(src.path, bounds)
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= maxSide) sample *= 2
        val bmp = BitmapFactory.decodeFile(src.path,
            BitmapFactory.Options().apply { inSampleSize = sample })
            ?: error("decode gagal")
        val scale = minOf(1f, maxSide.toFloat() / maxOf(bmp.width, bmp.height))
        val out = if (scale < 1f) Bitmap.createScaledBitmap(
            bmp, (bmp.width * scale).toInt(), (bmp.height * scale).toInt(), true) else bmp
        FileOutputStream(dst).use { out.compress(Bitmap.CompressFormat.WEBP, quality, it) }
        return dst
    }
}
