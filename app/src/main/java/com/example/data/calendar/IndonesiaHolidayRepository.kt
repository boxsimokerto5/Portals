package com.example.data.calendar

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class IndonesiaHoliday(
    val dateKey: String,
    val name: String,
    val isNationalHoliday: Boolean,
    val isCutiBersama: Boolean,
    val isCommemoration: Boolean
)

data class HolidayLoadResult(
    val holidaysByDate: Map<String, List<IndonesiaHoliday>>,
    val sourceLabel: String,
    val isOnlineSynced: Boolean
)

/**
 * Loads official Indonesian national holidays & cuti bersama from public Indonesian holiday APIs
 * with SharedPreferences per-year caching and an offline curated fallback (2025-2027).
 */
class IndonesiaHolidayRepository(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    suspend fun getHolidaysForYear(
        year: Int,
        forceRefresh: Boolean = false
    ): HolidayLoadResult = withContext(Dispatchers.IO) {
        val cachedJson = prefs.getString(keyData(year), null)
        val cachedAt = prefs.getLong(keyTime(year), 0L)
        val isCacheFresh = !cachedJson.isNullOrBlank() && (System.currentTimeMillis() - cachedAt) < CACHE_TTL_MS

        var parsedOnline: List<IndonesiaHoliday>? = null
        var sourceLabel = "Cadangan Offline"
        var syncedOnline = false

        if (!forceRefresh && isCacheFresh && cachedJson != null) {
            parsedOnline = parseApiResponse(cachedJson, year)
            if (parsedOnline.isNotEmpty()) {
                sourceLabel = "Database Indonesia (Tersimpan)"
                syncedOnline = true
            }
        }

        if (parsedOnline.isNullOrEmpty() || forceRefresh) {
            val fetchedRaw = fetchFromPublicApis(year)
            if (!fetchedRaw.isNullOrBlank()) {
                val parsed = parseApiResponse(fetchedRaw, year)
                if (parsed.isNotEmpty()) {
                    prefs.edit()
                        .putString(keyData(year), fetchedRaw)
                        .putLong(keyTime(year), System.currentTimeMillis())
                        .apply()
                    parsedOnline = parsed
                    sourceLabel = "Database Indonesia (Online)"
                    syncedOnline = true
                }
            }
        }

        if (parsedOnline.isNullOrEmpty() && !cachedJson.isNullOrBlank()) {
            val stale = parseApiResponse(cachedJson, year)
            if (stale.isNotEmpty()) {
                parsedOnline = stale
                sourceLabel = "Cache Indonesia (Offline)"
                syncedOnline = true
            }
        }

        val merged = mergeWithFallbackAndCommemorations(
            year = year,
            onlineItems = parsedOnline.orEmpty()
        )
        HolidayLoadResult(
            holidaysByDate = merged.groupBy { it.dateKey },
            sourceLabel = sourceLabel,
            isOnlineSynced = syncedOnline
        )
    }

    private fun fetchFromPublicApis(year: Int): String? {
        val endpoints = listOf(
            "https://api-harilibur.vercel.app/api?year=$year",
            "https://dayoffapi.vercel.app/api?year=$year"
        )
        for (urlStr in endpoints) {
            val body = httpGet(urlStr)
            if (!body.isNullOrBlank()) return body
        }
        return null
    }

    private fun httpGet(urlStr: String): String? {
        var conn: HttpURLConnection? = null
        return try {
            val url = URL(urlStr)
            conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 5000
                readTimeout = 5000
                setRequestProperty("Accept", "application/json")
            }
            if (conn.responseCode in 200..299) {
                conn.inputStream.bufferedReader().use { it.readText() }
            } else {
                null
            }
        } catch (_: Exception) {
            null
        } finally {
            conn?.disconnect()
        }
    }

    private fun parseApiResponse(raw: String, expectedYear: Int): List<IndonesiaHoliday> {
        val trimmed = raw.trim()
        val array: JSONArray = when {
            trimmed.startsWith("[") -> JSONArray(trimmed)
            trimmed.startsWith("{") -> {
                val obj = JSONObject(trimmed)
                obj.optJSONArray("data") ?: obj.optJSONArray("holidays") ?: return emptyList()
            }
            else -> return emptyList()
        }

        val list = mutableListOf<IndonesiaHoliday>()
        for (i in 0 until array.length()) {
            val item = array.optJSONObject(i) ?: continue
            val rawDate = item.optString("holiday_date")
                .ifBlank { item.optString("date") }
                .ifBlank { item.optString("tanggal") }
            val normalizedDate = normalizeDateKey(rawDate) ?: continue
            if (!normalizedDate.startsWith("$expectedYear-")) continue

            val rawName = item.optString("holiday_name")
                .ifBlank { item.optString("description") }
                .ifBlank { item.optString("keterangan") }
                .trim()
            if (rawName.isBlank()) continue

            val isCuti = rawName.contains("cuti bersama", ignoreCase = true) ||
                item.optBoolean("is_cuti", false)
            val isNational = if (item.has("is_national_holiday")) {
                item.optBoolean("is_national_holiday", true)
            } else {
                true
            }

            list.add(
                IndonesiaHoliday(
                    dateKey = normalizedDate,
                    name = rawName,
                    isNationalHoliday = isNational || isCuti,
                    isCutiBersama = isCuti,
                    isCommemoration = !isNational && !isCuti
                )
            )
        }
        return list.distinctBy { "${it.dateKey}_${it.name.lowercase()}" }
    }

    private fun normalizeDateKey(raw: String): String? {
        val clean = raw.trim().take(10)
        val parts = clean.split("-")
        if (parts.size != 3) return null
        val y = parts[0].toIntOrNull() ?: return null
        val m = parts[1].toIntOrNull() ?: return null
        val d = parts[2].toIntOrNull() ?: return null
        if (m !in 1..12 || d !in 1..31) return null
        return String.format("%04d-%02d-%02d", y, m, d)
    }

    private fun mergeWithFallbackAndCommemorations(
        year: Int,
        onlineItems: List<IndonesiaHoliday>
    ): List<IndonesiaHoliday> {
        val result = mutableListOf<IndonesiaHoliday>()
        if (onlineItems.isNotEmpty()) {
            result.addAll(onlineItems)
        } else {
            result.addAll(builtInNationalHolidays(year))
        }

        // Always supplement national school commemorations & SKB cuti bersama if absent
        val existingDates = result.map { it.dateKey to it.name.lowercase() }.toSet()
        for (extra in builtInCommemorationsAndCuti(year)) {
            val hasSameDayHoliday = result.any {
                it.dateKey == extra.dateKey && (it.isNationalHoliday || it.isCutiBersama)
            }
            val alreadyListed = existingDates.contains(extra.dateKey to extra.name.lowercase())
            if (!alreadyListed && (!extra.isCutiBersama || !hasSameDayHoliday)) {
                result.add(extra)
            }
        }
        return result.sortedBy { it.dateKey }
    }

    private fun builtInNationalHolidays(year: Int): List<IndonesiaHoliday> = when (year) {
        2025 -> listOf(
            holiday("2025-01-01", "Tahun Baru 2025 Masehi"),
            holiday("2025-01-27", "Isra Mikraj Nabi Muhammad SAW"),
            cuti("2025-01-28", "Cuti Bersama Tahun Baru Imlek"),
            holiday("2025-01-29", "Tahun Baru Imlek 2576 Kongzili"),
            cuti("2025-03-28", "Cuti Bersama Hari Suci Nyepi"),
            holiday("2025-03-29", "Hari Suci Nyepi Tahun Baru Saka 1947"),
            holiday("2025-03-31", "Hari Raya Idul Fitri 1446 H"),
            holiday("2025-04-01", "Hari Raya Idul Fitri 1446 H"),
            cuti("2025-04-02", "Cuti Bersama Idul Fitri 1446 H"),
            cuti("2025-04-03", "Cuti Bersama Idul Fitri 1446 H"),
            cuti("2025-04-04", "Cuti Bersama Idul Fitri 1446 H"),
            cuti("2025-04-07", "Cuti Bersama Idul Fitri 1446 H"),
            holiday("2025-04-18", "Wafat Yesus Kristus"),
            holiday("2025-04-20", "Kebangkitan Yesus Kristus (Paskah)"),
            holiday("2025-05-01", "Hari Buruh Internasional"),
            holiday("2025-05-12", "Hari Raya Waisak 2569 BE"),
            cuti("2025-05-13", "Cuti Bersama Hari Raya Waisak"),
            holiday("2025-05-29", "Kenaikan Yesus Kristus"),
            cuti("2025-05-30", "Cuti Bersama Kenaikan Yesus Kristus"),
            holiday("2025-06-01", "Hari Lahir Pancasila"),
            holiday("2025-06-06", "Hari Raya Idul Adha 1446 H"),
            cuti("2025-06-09", "Cuti Bersama Idul Adha 1446 H"),
            holiday("2025-06-27", "Tahun Baru Islam 1447 H"),
            holiday("2025-08-17", "Hari Kemerdekaan Republik Indonesia"),
            holiday("2025-09-05", "Maulid Nabi Muhammad SAW"),
            holiday("2025-12-25", "Hari Raya Natal (Kelahiran Yesus Kristus)"),
            cuti("2025-12-26", "Cuti Bersama Hari Raya Natal")
        )
        2026 -> listOf(
            holiday("2026-01-01", "Tahun Baru 2026 Masehi"),
            holiday("2026-01-16", "Isra Mikraj Nabi Muhammad SAW"),
            cuti("2026-02-16", "Cuti Bersama Tahun Baru Imlek"),
            holiday("2026-02-17", "Tahun Baru Imlek 2577 Kongzili"),
            cuti("2026-03-18", "Cuti Bersama Hari Suci Nyepi"),
            holiday("2026-03-19", "Hari Suci Nyepi Tahun Baru Saka 1948"),
            cuti("2026-03-20", "Cuti Bersama Idul Fitri 1447 H"),
            holiday("2026-03-21", "Hari Raya Idul Fitri 1447 H"),
            holiday("2026-03-22", "Hari Raya Idul Fitri 1447 H"),
            cuti("2026-03-23", "Cuti Bersama Idul Fitri 1447 H"),
            cuti("2026-03-24", "Cuti Bersama Idul Fitri 1447 H"),
            holiday("2026-04-03", "Wafat Yesus Kristus"),
            holiday("2026-04-05", "Kebangkitan Yesus Kristus (Paskah)"),
            holiday("2026-05-01", "Hari Buruh Internasional"),
            holiday("2026-05-14", "Kenaikan Yesus Kristus"),
            cuti("2026-05-15", "Cuti Bersama Kenaikan Yesus Kristus"),
            holiday("2026-05-27", "Hari Raya Idul Adha 1447 H"),
            cuti("2026-05-28", "Cuti Bersama Idul Adha 1447 H"),
            holiday("2026-05-31", "Hari Raya Waisak 2570 BE"),
            holiday("2026-06-01", "Hari Lahir Pancasila"),
            holiday("2026-06-16", "Tahun Baru Islam 1448 H"),
            holiday("2026-08-17", "Hari Kemerdekaan Republik Indonesia"),
            holiday("2026-08-25", "Maulid Nabi Muhammad SAW"),
            cuti("2026-12-24", "Cuti Bersama Hari Raya Natal"),
            holiday("2026-12-25", "Hari Raya Natal (Kelahiran Yesus Kristus)")
        )
        2027 -> listOf(
            holiday("2027-01-01", "Tahun Baru 2027 Masehi"),
            holiday("2027-01-05", "Isra Mikraj Nabi Muhammad SAW"),
            holiday("2027-02-06", "Tahun Baru Imlek 2578 Kongzili"),
            holiday("2027-03-08", "Hari Suci Nyepi Tahun Baru Saka 1949"),
            holiday("2027-03-10", "Hari Raya Idul Fitri 1448 H"),
            holiday("2027-03-11", "Hari Raya Idul Fitri 1448 H"),
            holiday("2027-03-26", "Wafat Yesus Kristus"),
            holiday("2027-05-01", "Hari Buruh Internasional"),
            holiday("2027-05-06", "Kenaikan Yesus Kristus"),
            holiday("2027-05-17", "Hari Raya Idul Adha 1448 H"),
            holiday("2027-05-20", "Hari Raya Waisak 2571 BE"),
            holiday("2027-06-01", "Hari Lahir Pancasila"),
            holiday("2027-06-06", "Tahun Baru Islam 1449 H"),
            holiday("2027-08-14", "Maulid Nabi Muhammad SAW"),
            holiday("2027-08-17", "Hari Kemerdekaan Republik Indonesia"),
            holiday("2027-12-25", "Hari Raya Natal (Kelahiran Yesus Kristus)")
        )
        else -> listOf(
            holiday("$year-01-01", "Tahun Baru $year Masehi"),
            holiday("$year-05-01", "Hari Buruh Internasional"),
            holiday("$year-06-01", "Hari Lahir Pancasila"),
            holiday("$year-08-17", "Hari Kemerdekaan Republik Indonesia"),
            holiday("$year-12-25", "Hari Raya Natal (Kelahiran Yesus Kristus)")
        )
    }

    private fun builtInCommemorationsAndCuti(year: Int): List<IndonesiaHoliday> {
        val list = mutableListOf(
            commemoration("$year-04-21", "Hari Kartini"),
            commemoration("$year-05-02", "Hari Pendidikan Nasional"),
            commemoration("$year-05-20", "Hari Kebangkitan Nasional"),
            commemoration("$year-10-01", "Hari Kesaktian Pancasila"),
            commemoration("$year-10-28", "Hari Sumpah Pemuda"),
            commemoration("$year-11-10", "Hari Pahlawan Nasional"),
            commemoration("$year-11-25", "Hari Guru Nasional"),
            commemoration("$year-12-22", "Hari Ibu Nasional")
        )
        if (year == 2026) {
            list.add(cuti("2026-12-24", "Cuti Bersama Hari Raya Natal"))
        }
        return list
    }

    private fun holiday(dateKey: String, name: String) = IndonesiaHoliday(
        dateKey = dateKey,
        name = name,
        isNationalHoliday = true,
        isCutiBersama = false,
        isCommemoration = false
    )

    private fun cuti(dateKey: String, name: String) = IndonesiaHoliday(
        dateKey = dateKey,
        name = name,
        isNationalHoliday = true,
        isCutiBersama = true,
        isCommemoration = false
    )

    private fun commemoration(dateKey: String, name: String) = IndonesiaHoliday(
        dateKey = dateKey,
        name = name,
        isNationalHoliday = false,
        isCutiBersama = false,
        isCommemoration = true
    )

    private companion object {
        const val PREFS_NAME = "indonesia_holiday_cache"
        const val CACHE_TTL_MS = 24L * 60L * 60L * 1000L // 24 jam
        fun keyData(year: Int) = "holidays_json_$year"
        fun keyTime(year: Int) = "holidays_ts_$year"
    }
}
