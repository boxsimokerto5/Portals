package com.example.data.calendar

data class JavaneseDateInfo(
    val day: Int,
    val monthIndex: Int, // 0..11
    val monthName: String,
    val year: Int,
    val pasaran: String
) {
    val shortSubLabel: String get() = "$day $pasaran"
}

/**
 * Computes traditional Javanese Calendar (Kurup Asapon) date and 5-day Pasaran cycle
 * for any Gregorian date, matching standard Indonesian Javanese calendars.
 */
object JavaneseCalendarHelper {

    private val pasaranNames = listOf("Legi", "Pahing", "Pon", "Wage", "Kliwon")

    private val javaneseMonthNames = listOf(
        "Suro",
        "Sapar",
        "Mulud",
        "Bakda Mulud",
        "Jumadilawal",
        "Jumadilakir",
        "Rejeb",
        "Ruwah",
        "Pasa",
        "Sawal",
        "Dulkangidah",
        "Besar"
    )

    // Anchor 1: 2026-12-07 = Pon (index 2)
    private val anchorPasaranEpochDay: Long = gregorianToEpochDay(2026, 12, 7)
    private const val ANCHOR_PASARAN_INDEX = 2

    // Anchor 2: 1 Suro 1867 AJ = 1936-03-24 (start of Kurup Asapon)
    private val anchorAsaponEpochDay: Long = gregorianToEpochDay(1936, 3, 24)
    private const val ANCHOR_JAVA_YEAR = 1867

    fun getJavaneseDate(year: Int, month1Based: Int, day: Int): JavaneseDateInfo {
        val targetEpoch = gregorianToEpochDay(year, month1Based, day)
        val deltaPasaran = (targetEpoch - anchorPasaranEpochDay) % 5L
        val pasaranIndex = ((ANCHOR_PASARAN_INDEX + deltaPasaran).toInt() % 5 + 5) % 5
        val pasaran = pasaranNames[pasaranIndex]

        val (jYear, jMonthIdx, jDay) = computeKurupAsapon(targetEpoch)
        return JavaneseDateInfo(
            day = jDay,
            monthIndex = jMonthIdx,
            monthName = javaneseMonthNames[jMonthIdx],
            year = jYear,
            pasaran = pasaran
        )
    }

    fun getMonthSpanLabel(year: Int, month1Based: Int, daysInMonth: Int): String {
        val first = getJavaneseDate(year, month1Based, 1)
        val last = getJavaneseDate(year, month1Based, daysInMonth)
        return if (first.monthIndex == last.monthIndex && first.year == last.year) {
            "${first.monthName} ${first.year} Jawa"
        } else if (first.year == last.year) {
            "${first.monthName} - ${last.monthName} ${last.year}"
        } else {
            "${first.monthName} ${first.year} - ${last.monthName} ${last.year}"
        }
    }

    private fun computeKurupAsapon(targetEpoch: Long): Triple<Int, Int, Int> {
        var remainingDays = targetEpoch - anchorAsaponEpochDay
        var javaYear = ANCHOR_JAVA_YEAR

        if (remainingDays >= 0) {
            while (true) {
                val len = javaYearLength(javaYear)
                if (remainingDays < len) break
                remainingDays -= len
                javaYear++
            }
        } else {
            while (remainingDays < 0) {
                javaYear--
                remainingDays += javaYearLength(javaYear)
            }
        }

        val isLeap = isJavaLeapYear(javaYear)
        var monthIdx = 0
        while (monthIdx < 11) {
            val mLen = javaMonthLength(monthIdx, isLeap)
            if (remainingDays < mLen) break
            remainingDays -= mLen
            monthIdx++
        }

        val javaDay = remainingDays.toInt() + 1
        return Triple(javaYear, monthIdx, javaDay)
    }

    private fun isJavaLeapYear(javaYear: Int): Boolean {
        val winduIdx = ((javaYear - ANCHOR_JAVA_YEAR) % 8 + 8) % 8
        // Ehe (1), Dal (4), Jimakir (7) are 355-day years in Kurup Asapon
        return winduIdx == 1 || winduIdx == 4 || winduIdx == 7
    }

    private fun javaYearLength(javaYear: Int): Int =
        if (isJavaLeapYear(javaYear)) 355 else 354

    private fun javaMonthLength(monthIdx: Int, isLeapYear: Boolean): Int {
        if (monthIdx == 11) { // Besar
            return if (isLeapYear) 30 else 29
        }
        return if (monthIdx % 2 == 0) 30 else 29
    }

    /**
     * Howard Hinnant civil-from-days integer epoch day calculation (UTC days since 1970-01-01).
     * Completely immune to device timezone and daylight saving shifts.
     */
    private fun gregorianToEpochDay(year: Int, month1Based: Int, day: Int): Long {
        val y = year.toLong() - if (month1Based <= 2) 1L else 0L
        val era = (if (y >= 0) y else y - 399L) / 400L
        val yoe = y - era * 400L
        val m = month1Based.toLong()
        val doy = (153L * (m + if (m > 2) -3L else 9L) + 2L) / 5L + day.toLong() - 1L
        val doe = yoe * 365L + yoe / 4L - yoe / 100L + doy
        return era * 146097L + doe - 719468L
    }
}
