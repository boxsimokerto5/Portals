package com.example.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import java.io.ByteArrayOutputStream
import kotlin.math.max

/**
 * Downscales and JPEG-compresses an image picked via Android Photo Picker
 * so uploads to PocketBase / Cloudflare R2 stay fast and well below size limits.
 */
object StudentPhotoHelper {

    fun readAndCompressStudentPhoto(
        context: Context,
        uri: Uri,
        maxDimensionPx: Int = 960,
        quality: Int = 84
    ): Result<Pair<ByteArray, String>> = runCatching {
        val resolver = context.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, bounds)
        } ?: error("Foto tidak dapat dibuka.")

        val origW = bounds.outWidth
        val origH = bounds.outHeight
        require(origW > 0 && origH > 0) { "Format file gambar tidak valid." }

        var sampleSize = 1
        while ((origW / sampleSize) > maxDimensionPx * 2 || (origH / sampleSize) > maxDimensionPx * 2) {
            sampleSize *= 2
        }

        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        val decoded = resolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, decodeOpts)
        } ?: error("Gagal memuat gambar.")

        val longest = max(decoded.width, decoded.height)
        val scaled = if (longest > maxDimensionPx) {
            val ratio = maxDimensionPx.toFloat() / longest.toFloat()
            val targetW = (decoded.width * ratio).toInt().coerceAtLeast(1)
            val targetH = (decoded.height * ratio).toInt().coerceAtLeast(1)
            Bitmap.createScaledBitmap(decoded, targetW, targetH, true).also {
                if (it !== decoded) decoded.recycle()
            }
        } else {
            decoded
        }

        val out = ByteArrayOutputStream()
        scaled.compress(Bitmap.CompressFormat.JPEG, quality, out)
        scaled.recycle()
        val bytes = out.toByteArray()
        require(bytes.isNotEmpty()) { "Hasil kompresi gambar kosong." }
        bytes to "foto_siswa_${System.currentTimeMillis()}.jpg"
    }
}
