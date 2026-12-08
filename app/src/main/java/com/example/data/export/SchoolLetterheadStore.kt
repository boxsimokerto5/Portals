package com.example.data.export

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import com.example.data.model.SchoolTenant
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Local persistent mirror for custom Kop Surat & Logo Sekolah so customizations apply
 * immediately across all PDF exports even before a PocketBase schema sync.
 */
object SchoolLetterheadStore {
    private const val PREFS_NAME = "portal_school_letterhead_prefs"

    fun saveLocal(context: Context, school: SchoolTenant, syncedToCloud: Boolean = false) {
        if (school.id.isBlank()) return
        val json = JSONObject()
            .put("headerSubtitle", school.headerSubtitle)
            .put("address", school.address)
            .put("phone", school.phone)
            .put("principalName", school.principalName)
            .put("principalNip", school.principalNip)
            .put("logoBase64", school.logoBase64)
            .put("logoCleared", school.logoBase64.isBlank())
            .put("pendingCloudSync", !syncedToCloud)
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString("kop_${school.id}", json.toString())
            .apply()
    }

    fun markCloudSynced(context: Context, schoolId: String) {
        if (schoolId.isBlank()) return
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString("kop_$schoolId", null) ?: return
        val json = runCatching { JSONObject(raw) }.getOrNull() ?: return
        json.put("pendingCloudSync", false)
        prefs.edit().putString("kop_$schoolId", json.toString()).apply()
    }

    fun mergeWithLocal(context: Context, remote: SchoolTenant): SchoolTenant {
        if (remote.id.isBlank()) return remote
        val raw = context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString("kop_${remote.id}", null)
            ?.takeIf { it.isNotBlank() }
            ?: return remote
        val json = runCatching { JSONObject(raw) }.getOrNull() ?: return remote
        val pendingCloudSync = json.optBoolean("pendingCloudSync", false)
        val logoCleared = json.optBoolean("logoCleared", false)

        return if (pendingCloudSync) {
            remote.copy(
                headerSubtitle = json.optString("headerSubtitle", remote.headerSubtitle),
                address = json.optString("address", remote.address),
                phone = json.optString("phone", remote.phone),
                principalName = json.optString("principalName", remote.principalName),
                principalNip = json.optString("principalNip", remote.principalNip),
                logoBase64 = if (logoCleared) "" else json.optString("logoBase64").ifBlank { remote.logoBase64 }
            )
        } else {
            remote.copy(
                headerSubtitle = remote.headerSubtitle.ifBlank { json.optString("headerSubtitle") },
                address = remote.address.ifBlank { json.optString("address") },
                phone = remote.phone.ifBlank { json.optString("phone") },
                principalName = remote.principalName.ifBlank { json.optString("principalName") },
                principalNip = remote.principalNip.ifBlank { json.optString("principalNip") },
                logoBase64 = if (logoCleared && remote.logoBase64.isBlank()) {
                    ""
                } else {
                    remote.logoBase64.ifBlank { json.optString("logoBase64") }
                }
            )
        }
    }

    fun clearLocalLogo(context: Context, schoolId: String) {
        if (schoolId.isBlank()) return
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString("kop_$schoolId", null) ?: return
        val json = runCatching { JSONObject(raw) }.getOrNull() ?: return
        json.put("logoBase64", "")
        json.put("logoCleared", true)
        json.put("pendingCloudSync", true)
        prefs.edit().putString("kop_$schoolId", json.toString()).apply()
    }

    fun decodeLogoBitmap(logoBase64: String): Bitmap? {
        if (logoBase64.isBlank()) return null
        return runCatching {
            val clean = logoBase64.substringAfter("base64,", logoBase64)
            val bytes = Base64.decode(clean, Base64.DEFAULT)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        }.getOrNull()
    }

    fun encodeLogoFromUri(context: Context, uri: Uri): Result<String> = runCatching {
        val rawBitmap = context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream)
        } ?: error("Gambar logo tidak dapat dibaca.")

        val maxSide = 220
        val largest = max(rawBitmap.width, rawBitmap.height).coerceAtLeast(1)
        val scale = if (largest > maxSide) maxSide.toFloat() / largest.toFloat() else 1f
        val targetW = (rawBitmap.width * scale).roundToInt().coerceAtLeast(32)
        val targetH = (rawBitmap.height * scale).roundToInt().coerceAtLeast(32)
        val scaled = if (scale < 1f) {
            Bitmap.createScaledBitmap(rawBitmap, targetW, targetH, true)
        } else {
            rawBitmap
        }
        val out = ByteArrayOutputStream()
        scaled.compress(Bitmap.CompressFormat.PNG, 92, out)
        if (scaled != rawBitmap) scaled.recycle()
        rawBitmap.recycle()

        val bytes = out.toByteArray()
        require(bytes.size <= 85_000) { "Ukuran logo terlalu besar. Pilih gambar logo yang lebih ringkas." }
        Base64.encodeToString(bytes, Base64.NO_WRAP)
    }
}
