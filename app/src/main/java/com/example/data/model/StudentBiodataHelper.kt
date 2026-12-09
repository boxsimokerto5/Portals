package com.example.data.model

import com.example.data.pocketbase.PocketBaseClient
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

/**
 * Pure Kotlin helper for normalizing, validating, and formatting student biodata
 * (identity numbers, gender labels, birth dates, auto-calculated age, and R2/PocketBase photo URLs).
 */
object StudentBiodataHelper {

    private val scientificPattern = Regex("^\\d+(?:[.,]\\d+)?[eE]\\+?\\d+$")

    fun stripInvisibleNoise(raw: String): String {
        if (raw.isEmpty()) return ""
        return raw
            .replace("Ã¢Â€ÂŒ", "")
            .replace("â€Œ", "")
            .replace("Ã¯Â»Â¿", "")
            .replace("ï»¿", "")
            .replace("\uFEFF", "")
            .replace("\u200C", "")
            .replace("\u200B", "")
            .replace("\u200D", "")
            .replace("\u00A0", " ")
            .trim()
    }

    fun isCorruptedScientificNumber(raw: String): Boolean {
        val cleaned = stripInvisibleNoise(raw).replace("'", "")
        return cleaned.isNotBlank() && scientificPattern.matches(cleaned)
    }

    fun sanitizeIdentityDigits(raw: String): String {
        val cleaned = stripInvisibleNoise(raw).removePrefix("'").trim()
        if (cleaned.isBlank()) return ""
        if (isCorruptedScientificNumber(cleaned)) {
            return cleaned.uppercase(Locale.US)
        }
        val digitsOnly = cleaned.filter { it.isDigit() }
        return if (digitsOnly.isNotEmpty()) digitsOnly else cleaned
    }

    fun normalizeGender(raw: String): String {
        val cleaned = stripInvisibleNoise(raw).lowercase(Locale.US)
        return when {
            cleaned.isBlank() -> ""
            cleaned in listOf("l", "lk", "laki", "laki-laki", "laki laki", "putra", "male", "m", "pria") -> "L"
            cleaned in listOf("p", "pr", "perempuan", "putri", "female", "f", "wanita") -> "P"
            cleaned.startsWith("laki") || cleaned.contains("putra") -> "L"
            cleaned.startsWith("perem") || cleaned.contains("putri") -> "P"
            else -> raw.trim().take(20)
        }
    }

    fun formatGenderPill(gender: String): String = when (normalizeGender(gender)) {
        "L" -> "Putra (L)"
        "P" -> "Putri (P)"
        else -> gender.trim()
    }

    fun formatGenderFull(gender: String): String = when (normalizeGender(gender)) {
        "L" -> "Laki-laki (Putra)"
        "P" -> "Perempuan (Putri)"
        else -> gender.trim().ifBlank { "-" }
    }

    fun inferJenjangFromClass(className: String, explicitJenjang: String = ""): String {
        val cleanExplicit = stripInvisibleNoise(explicitJenjang)
        if (cleanExplicit.isNotBlank()) return cleanExplicit
        val upper = className.trim().uppercase(Locale.US)
        return when {
            upper.startsWith("SD") || upper.matches(Regex("^(KELAS\\s+)?[1-6]([A-Z]|\\s|-|$).*")) -> "SD"
            upper.startsWith("VII") || upper.startsWith("VIII") || upper.startsWith("IX") ||
                upper.startsWith("SMP") || upper.matches(Regex("^(KELAS\\s+)?[7-9]([A-Z]|\\s|-|$).*")) -> "SMP"
            upper.startsWith("X") || upper.startsWith("XI") || upper.startsWith("XII") ||
                upper.startsWith("SMA") || upper.startsWith("SMK") -> "SMA"
            else -> ""
        }
    }

    fun normalizeBirthDate(raw: String): String {
        val cleaned = stripInvisibleNoise(raw).removePrefix("'").trim()
        if (cleaned.isBlank()) return ""
        val parsed = parseBirthCalendar(cleaned) ?: return cleaned.take(20)
        val outFmt = SimpleDateFormat("dd-MM-yyyy", Locale.US)
        return outFmt.format(parsed.time)
    }

    fun parseBirthCalendar(raw: String): Calendar? {
        val cleaned = stripInvisibleNoise(raw).removePrefix("'").trim()
        if (cleaned.isBlank()) return null

        val patterns = listOf(
            "dd-MM-yyyy",
            "d-M-yyyy",
            "dd/MM/yyyy",
            "d/M/yyyy",
            "yyyy-MM-dd",
            "yyyy/MM/dd",
            "dd MMM yyyy",
            "d MMM yyyy",
            "dd MMMM yyyy",
            "d MMMM yyyy"
        )
        val locales = listOf(Locale.US, Locale.forLanguageTag("id-ID"))
        for (locale in locales) {
            for (pattern in patterns) {
                try {
                    val fmt = SimpleDateFormat(pattern, locale).apply { isLenient = false }
                    val date = fmt.parse(cleaned) ?: continue
                    val cal = Calendar.getInstance().apply { time = date }
                    val year = cal.get(Calendar.YEAR)
                    if (year in 1990..2035) return cal
                } catch (_: Exception) {
                }
            }
        }
        return null
    }

    fun calculateAgeYears(
        birthDate: String,
        referenceMillis: Long = System.currentTimeMillis()
    ): Int? {
        val birthCal = parseBirthCalendar(birthDate) ?: return null
        val refCal = Calendar.getInstance().apply { timeInMillis = referenceMillis }
        var age = refCal.get(Calendar.YEAR) - birthCal.get(Calendar.YEAR)
        val refMonth = refCal.get(Calendar.MONTH)
        val birthMonth = birthCal.get(Calendar.MONTH)
        if (refMonth < birthMonth ||
            (refMonth == birthMonth && refCal.get(Calendar.DAY_OF_MONTH) < birthCal.get(Calendar.DAY_OF_MONTH))
        ) {
            age--
        }
        return age.takeIf { it in 1..40 }
    }

    fun formatAgeLabel(birthDate: String, referenceMillis: Long = System.currentTimeMillis()): String {
        val age = calculateAgeYears(birthDate, referenceMillis) ?: return "-"
        return "$age Tahun"
    }

    fun formatBirthPlaceAndDate(birthPlace: String, birthDate: String): String {
        val cleanPlace = stripInvisibleNoise(birthPlace)
        val cleanDate = normalizeBirthDate(birthDate)
        return when {
            cleanPlace.isNotBlank() && cleanDate.isNotBlank() -> "$cleanPlace, $cleanDate"
            cleanPlace.isNotBlank() -> cleanPlace
            cleanDate.isNotBlank() -> cleanDate
            else -> "-"
        }
    }

    fun formatNisNisnLine(nis: String, nisn: String): String {
        val cleanNis = sanitizeIdentityDigits(nis)
        val cleanNisn = sanitizeIdentityDigits(nisn)
        return when {
            cleanNis.isNotBlank() && cleanNisn.isNotBlank() && cleanNis != cleanNisn ->
                "$cleanNis • $cleanNisn"
            cleanNisn.isNotBlank() -> cleanNisn
            cleanNis.isNotBlank() -> cleanNis
            else -> "-"
        }
    }

    fun formatJenjangClassLine(jenjang: String, className: String): String {
        val cleanJenjang = stripInvisibleNoise(jenjang)
        val cleanClass = stripInvisibleNoise(className)
        return when {
            cleanJenjang.isNotBlank() && cleanClass.isNotBlank() -> "$cleanJenjang • $cleanClass"
            cleanClass.isNotBlank() -> cleanClass
            cleanJenjang.isNotBlank() -> cleanJenjang
            else -> "-"
        }
    }

    fun buildStudentPhotoUrl(
        student: Student,
        baseUrl: String = PocketBaseClient.DEFAULT_BASE_URL,
        thumb: String? = null
    ): String? {
        val fileName = student.photo.trim()
        if (student.id.isBlank() || fileName.isBlank()) return null
        val cleanBase = baseUrl.trimEnd('/')
        val baseFileUrl = "$cleanBase/api/files/students/${student.id}/$fileName"
        return if (!thumb.isNullOrBlank()) "$baseFileUrl?thumb=$thumb" else baseFileUrl
    }
}
