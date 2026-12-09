package com.example.data.export

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import androidx.core.content.FileProvider
import com.example.data.attendance.AttendanceLeaveStore
import com.example.data.attendance.StudentQrHelper
import com.example.data.csv.SchoolCsvHelper
import com.example.data.model.AttendanceRecapPeriod
import com.example.data.model.PrintableAccountCard
import com.example.data.model.SchoolTenant
import com.example.data.model.Student
import com.example.data.model.StudentMonthlyAttendanceSummary
import com.example.data.model.TeacherProfile
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class PdfTableColumn(
    val title: String,
    val weight: Float,
    val align: Paint.Align = Paint.Align.LEFT
)

object SchoolReportExportHelper {

    private const val PAGE_WIDTH = 595
    private const val PAGE_HEIGHT = 842
    private const val MARGIN_H = 34f
    private const val MARGIN_TOP = 30f
    private const val MARGIN_BOTTOM = 36f

    private fun exportsDir(context: Context): File {
        val dir = File(context.cacheDir, "exports")
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    private fun cleanSlug(raw: String): String =
        raw.trim().lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_').ifBlank { "laporan" }

    private fun formatRupiahPlain(amount: Long): String {
        val fmt = NumberFormat.getNumberInstance(Locale.forLanguageTag("id-ID"))
        return "Rp ${fmt.format(amount)}"
    }

    private fun todayLongId(): String =
        SimpleDateFormat("d MMMM yyyy", Locale.forLanguageTag("id-ID")).format(Date())

    fun formatYearMonthLabel(yearMonth: String): String {
        val parts = yearMonth.split("-")
        val y = parts.getOrNull(0)?.toIntOrNull() ?: return yearMonth
        val m = parts.getOrNull(1)?.toIntOrNull() ?: return yearMonth
        val cal = java.util.Calendar.getInstance().apply {
            clear()
            set(y, (m - 1).coerceIn(0, 11), 1)
        }
        return SimpleDateFormat("MMMM yyyy", Locale.forLanguageTag("id-ID")).format(cal.time)
    }

    // =========================================================================
    // 1. EXCEL CSV GENERATORS
    // =========================================================================

    fun buildMonthlyAttendanceCsv(
        school: SchoolTenant,
        yearMonth: String,
        classFilter: String,
        rows: List<StudentMonthlyAttendanceSummary>
    ): String {
        fun q(raw: String): String = "\"${raw.replace("\"", "\"\"")}\""
        val sb = StringBuilder()
        sb.append("Rekap Absensi Bulanan;${q(school.name)};Periode;${q(formatYearMonthLabel(yearMonth))};Filter Kelas;${q(classFilter.ifBlank { "Semua Kelas" })}\n")
        sb.append("No;NIS;Nama Siswa;Kelas;Hadir;Sakit;Izin;Alpha;Total Tercatat;Kehadiran (%)\n")
        rows.forEachIndexed { idx, r ->
            sb.append(
                listOf(
                    (idx + 1).toString(),
                    q(r.student.nis),
                    q(r.student.name),
                    q(r.student.className),
                    r.hadirCount.toString(),
                    r.sakitCount.toString(),
                    r.izinCount.toString(),
                    r.alphaCount.toString(),
                    r.recordedDays.toString(),
                    r.attendancePercent.toString()
                ).joinToString(";")
            ).append('\n')
        }
        val totH = rows.sumOf { it.hadirCount }
        val totS = rows.sumOf { it.sakitCount }
        val totI = rows.sumOf { it.izinCount }
        val totA = rows.sumOf { it.alphaCount }
        val totAll = totH + totS + totI + totA
        val avgPct = if (totAll > 0) ((totH * 100.0) / totAll).toInt() else 0
        sb.append(
            listOf(
                "",
                "",
                q("TOTAL (${rows.size} Siswa)"),
                "",
                totH.toString(),
                totS.toString(),
                totI.toString(),
                totA.toString(),
                totAll.toString(),
                avgPct.toString()
            ).joinToString(";")
        )
        return sb.toString()
    }

    fun buildTeacherAttendanceRecapCsv(
        schoolName: String,
        className: String,
        period: AttendanceRecapPeriod,
        periodLabel: String,
        rows: List<StudentMonthlyAttendanceSummary>
    ): String {
        fun q(raw: String): String = "\"${raw.replace("\"", "\"\"")}\""
        val sb = StringBuilder()
        sb.append("Rekap Absensi ${period.label};${q(schoolName)};Kelas;${q(className)};Periode;${q(periodLabel)}\n")
        sb.append("No;NIS;Nama Siswa;Kelas;Hadir;Sakit;Izin;Alpha;Total Hari Tercatat;Kehadiran (%)\n")
        rows.forEachIndexed { idx, r ->
            sb.append(
                listOf(
                    (idx + 1).toString(),
                    q(r.student.nis),
                    q(r.student.name),
                    q(r.student.className.ifBlank { className }),
                    r.hadirCount.toString(),
                    r.sakitCount.toString(),
                    r.izinCount.toString(),
                    r.alphaCount.toString(),
                    r.recordedDays.toString(),
                    r.attendancePercent.toString()
                ).joinToString(";")
            ).append('\n')
        }
        val totH = rows.sumOf { it.hadirCount }
        val totS = rows.sumOf { it.sakitCount }
        val totI = rows.sumOf { it.izinCount }
        val totA = rows.sumOf { it.alphaCount }
        val totAll = totH + totS + totI + totA
        val avgPct = if (totAll > 0) ((totH * 100.0) / totAll).toInt() else 0
        sb.append(
            listOf(
                "",
                "",
                q("TOTAL (${rows.size} Siswa)"),
                "",
                totH.toString(),
                totS.toString(),
                totI.toString(),
                totA.toString(),
                totAll.toString(),
                avgPct.toString()
            ).joinToString(";")
        )
        return sb.toString()
    }

    fun buildSavingsRecapCsv(
        school: SchoolTenant,
        classFilter: String,
        students: List<Student>
    ): String {
        fun q(raw: String): String = "\"${raw.replace("\"", "\"\"")}\""
        val filtered = filterActiveStudentsByClass(students, classFilter)
        val groupedByClass = filtered.groupBy { it.className.ifBlank { "Tanpa Kelas" } }
            .toSortedMap(String.CASE_INSENSITIVE_ORDER)
        val sb = StringBuilder()
        sb.append("Rekap Tabungan Siswa per Kelas;${q(school.name)};Tanggal;${q(todayLongId())};Filter Kelas;${q(classFilter.ifBlank { "Semua Kelas" })}\n")
        if (classFilter.isBlank() && groupedByClass.isNotEmpty()) {
            sb.append("\nREKAP TABUNGAN PER KELAS\n")
            sb.append("No;Kelas;Jumlah Siswa;Rata-rata Saldo (Rp);Total Saldo Kelas (Rp)\n")
            groupedByClass.entries.forEachIndexed { idx, (clsName, list) ->
                val clsSum = list.sumOf { it.savingsBalance }
                val avg = if (list.isNotEmpty()) clsSum / list.size else 0L
                sb.append(
                    listOf(
                        (idx + 1).toString(),
                        q(clsName),
                        list.size.toString(),
                        avg.toString(),
                        clsSum.toString()
                    ).joinToString(";")
                ).append('\n')
            }
            sb.append("\nRINCIAN TABUNGAN PER SISWA\n")
        }
        sb.append("No;NIS;Nama Siswa;Kelas;Nama Wali;Saldo Tabungan (Rp)\n")
        filtered.forEachIndexed { idx, st ->
            sb.append(
                listOf(
                    (idx + 1).toString(),
                    q(st.nis),
                    q(st.name),
                    q(st.className),
                    q(st.parentName),
                    st.savingsBalance.toString()
                ).joinToString(";")
            ).append('\n')
        }
        val totalBalance = filtered.sumOf { it.savingsBalance }
        sb.append(listOf("", "", q("TOTAL (${filtered.size} Siswa)"), "", "", totalBalance.toString()).joinToString(";"))
        return sb.toString()
    }

    fun buildStudentMasterCsv(
        school: SchoolTenant,
        scopeLabel: String,
        students: List<Student>,
        parentsByUserId: Map<String, TeacherProfile>
    ): String {
        fun q(raw: String): String = "\"${raw.replace("\"", "\"\"")}\""
        val ordered = students.sortedWith(compareBy<Student> { it.className.lowercase() }.thenBy { it.name.lowercase() })
        val sb = StringBuilder()
        sb.append("Daftar Induk Siswa;${q(school.name)};Kategori;${q(scopeLabel)};Tanggal;${q(todayLongId())}\n")
        sb.append("No;NIS;NISN;Nama Siswa;Jenjang;Kelas;Jenis Kelamin;NIK;No. KK;Tempat Lahir;Tanggal Lahir;Nama Ibu Kandung;Alamat Lengkap;Kecamatan;Nama Wali;Email Akun Wali;No WA Wali;Status Akun Wali;Saldo Tabungan (Rp)\n")
        ordered.forEachIndexed { idx, st ->
            val parent = parentsByUserId[st.parentUserId]
            val accStatus = if (st.parentUserId.isNotBlank()) "Aktif" else "Belum Ada Akun"
            sb.append(
                listOf(
                    (idx + 1).toString(),
                    q(st.nis),
                    q(st.nisn),
                    q(st.name),
                    q(st.jenjang.ifBlank { com.example.data.model.StudentBiodataHelper.inferJenjangFromClass(st.className) }),
                    q(st.className),
                    q(st.gender),
                    q(st.nik),
                    q(st.noKk),
                    q(st.birthPlace),
                    q(st.birthDate),
                    q(st.motherName),
                    q(st.address),
                    q(st.district),
                    q(parent?.displayName ?: st.parentName),
                    q(parent?.email.orEmpty()),
                    q(parent?.phone.orEmpty()),
                    q(accStatus),
                    st.savingsBalance.toString()
                ).joinToString(";")
            ).append('\n')
        }
        return sb.toString()
    }

    fun buildTeacherMasterCsv(
        school: SchoolTenant,
        teachers: List<TeacherProfile>
    ): String {
        fun q(raw: String): String = "\"${raw.replace("\"", "\"\"")}\""
        val ordered = teachers.sortedBy { it.displayName.lowercase() }
        val sb = StringBuilder()
        sb.append("Daftar Induk Guru & Wali Kelas;${q(school.name)};Tanggal;${q(todayLongId())}\n")
        sb.append("No;Nama Guru;Kelas Ampuan;Email / Username;No WhatsApp;Status Akun\n")
        ordered.forEachIndexed { idx, t ->
            sb.append(
                listOf(
                    (idx + 1).toString(),
                    q(t.displayName),
                    q(t.className),
                    q(SchoolCsvHelper.formatDisplayLoginHandle(t.email.orEmpty())),
                    q(t.phone),
                    q(if (t.active) "Aktif" else "Nonaktif")
                ).joinToString(";")
            ).append('\n')
        }
        return sb.toString()
    }

    fun buildAccountCardsCsv(
        school: SchoolTenant,
        cards: List<PrintableAccountCard>
    ): String {
        fun q(raw: String): String = "\"${raw.replace("\"", "\"\"")}\""
        val sb = StringBuilder()
        sb.append("Daftar Akun Portal Sekolah;${q(school.name)};Kode Sekolah;${q(school.schoolCode)}\n")
        sb.append("No;Peran;Nama Akun;Nama Siswa;NIS;Kelas;Email / Username;No WA;Kata Sandi Sementara\n")
        cards.forEachIndexed { idx, c ->
            sb.append(
                listOf(
                    (idx + 1).toString(),
                    q(c.roleLabel),
                    q(c.displayName),
                    q(c.studentName.ifBlank { "-" }),
                    q(c.nis.ifBlank { "-" }),
                    q(c.className.ifBlank { "-" }),
                    q(SchoolCsvHelper.formatDisplayLoginHandle(c.email).ifBlank { "-" }),
                    q(c.phone.ifBlank { "-" }),
                    q(c.password.ifBlank { "(Sesuai sandi terakhir / reset jika lupa)" })
                ).joinToString(";")
            ).append('\n')
        }
        return sb.toString()
    }

    fun writeCsvCacheFile(context: Context, fileName: String, rawCsv: String): Result<File> = runCatching {
        val file = File(exportsDir(context), fileName)
        val bytes = SchoolCsvHelper.buildExcelCsvBytes(rawCsv)
        FileOutputStream(file).use { out ->
            out.write(bytes)
            out.flush()
        }
        file
    }

    // =========================================================================
    // 2. OFFICIAL LETTERHEAD (KOP SEKOLAH) PDF GENERATORS
    // =========================================================================

    fun generateMonthlyAttendancePdf(
        context: Context,
        school: SchoolTenant,
        yearMonth: String,
        classFilter: String,
        rows: List<StudentMonthlyAttendanceSummary>
    ): Result<File> = runCatching {
        val cols = listOf(
            PdfTableColumn("No", 0.55f, Paint.Align.CENTER),
            PdfTableColumn("NIS", 1.2f, Paint.Align.LEFT),
            PdfTableColumn("Nama Siswa", 3.1f, Paint.Align.LEFT),
            PdfTableColumn("Kelas", 1.25f, Paint.Align.LEFT),
            PdfTableColumn("H", 0.65f, Paint.Align.CENTER),
            PdfTableColumn("S", 0.65f, Paint.Align.CENTER),
            PdfTableColumn("I", 0.65f, Paint.Align.CENTER),
            PdfTableColumn("A", 0.65f, Paint.Align.CENTER),
            PdfTableColumn("% Hadir", 0.95f, Paint.Align.RIGHT)
        )
        val tableRows = rows.mapIndexed { idx, r ->
            listOf(
                (idx + 1).toString(),
                r.student.nis,
                r.student.name,
                r.student.className,
                r.hadirCount.toString(),
                r.sakitCount.toString(),
                r.izinCount.toString(),
                r.alphaCount.toString(),
                "${r.attendancePercent}%"
            )
        }
        val totH = rows.sumOf { it.hadirCount }
        val totS = rows.sumOf { it.sakitCount }
        val totI = rows.sumOf { it.izinCount }
        val totA = rows.sumOf { it.alphaCount }
        val totRec = totH + totS + totI + totA
        val totPct = if (totRec > 0) ((totH * 100.0) / totRec).toInt() else 0
        val summaryRow = listOf(
            "", "", "TOTAL (${rows.size} Siswa)", "",
            totH.toString(), totS.toString(), totI.toString(), totA.toString(), "$totPct%"
        )

        val periodLabel = formatYearMonthLabel(yearMonth)
        val subtitle = "Periode: $periodLabel  •  Kelas: ${classFilter.ifBlank { "Semua Kelas" }}"
        val fileName = "rekap_absensi_${cleanSlug(school.schoolCode)}_${yearMonth}.pdf"
        renderTabularReportPdf(
            context = context,
            school = school,
            reportTitle = "REKAPITULASI ABSENSI BULANAN SISWA",
            reportSubtitle = subtitle,
            columns = cols,
            rows = tableRows,
            summaryRow = summaryRow,
            summaryHighlight = "Ringkasan: Total Hadir $totH • Sakit $totS • Izin $totI • Alpha $totA (Rata-rata Kehadiran $totPct%)",
            fileName = fileName
        )
    }

    fun generateSavingsRecapPdf(
        context: Context,
        school: SchoolTenant,
        classFilter: String,
        students: List<Student>
    ): Result<File> = runCatching {
        val filtered = filterActiveStudentsByClass(students, classFilter)
        val groupedByClass = filtered.groupBy { it.className.ifBlank { "Tanpa Kelas" } }
            .toSortedMap(String.CASE_INSENSITIVE_ORDER)

        val rows = mutableListOf<List<String>>()
        if (classFilter.isBlank() && groupedByClass.isNotEmpty()) {
            // Include per-class summary section lines then individual student breakdown
            groupedByClass.forEach { (clsName, list) ->
                val clsSum = list.sumOf { it.savingsBalance }
                rows.add(
                    listOf(
                        "•",
                        "-",
                        "REKAP $clsName (${list.size} Siswa)",
                        clsName,
                        "Ringkasan Kelas",
                        formatRupiahPlain(clsSum)
                    )
                )
            }
        }
        filtered.forEachIndexed { idx, st ->
            rows.add(
                listOf(
                    (idx + 1).toString(),
                    st.nis,
                    st.name,
                    st.className,
                    st.parentName.ifBlank { "-" },
                    formatRupiahPlain(st.savingsBalance)
                )
            )
        }
        val totalSavings = filtered.sumOf { it.savingsBalance }
        val cols = listOf(
            PdfTableColumn("No", 0.55f, Paint.Align.CENTER),
            PdfTableColumn("NIS", 1.15f, Paint.Align.LEFT),
            PdfTableColumn("Nama Siswa / Rekap Kelas", 2.75f, Paint.Align.LEFT),
            PdfTableColumn("Kelas", 1.15f, Paint.Align.LEFT),
            PdfTableColumn("Wali Murid", 1.85f, Paint.Align.LEFT),
            PdfTableColumn("Saldo Tabungan", 1.75f, Paint.Align.RIGHT)
        )
        val summaryRow = listOf(
            "", "", "TOTAL SALDO (${filtered.size} Siswa)", "", "", formatRupiahPlain(totalSavings)
        )
        val fileName = "rekap_tabungan_${cleanSlug(school.schoolCode)}_${cleanSlug(classFilter.ifBlank { "semua" })}.pdf"
        renderTabularReportPdf(
            context = context,
            school = school,
            reportTitle = "LAPORAN REKAPITULASI TABUNGAN SISWA",
            reportSubtitle = "Kelas: ${classFilter.ifBlank { "Semua Kelas" }}  •  Per Tanggal: ${todayLongId()}",
            columns = cols,
            rows = rows,
            summaryRow = summaryRow,
            summaryHighlight = "Total Dana Tabungan Tercatat (${filtered.size} siswa): ${formatRupiahPlain(totalSavings)}",
            fileName = fileName
        )
    }

    fun generateStudentMasterPdf(
        context: Context,
        school: SchoolTenant,
        scopeLabel: String,
        students: List<Student>,
        parentsByUserId: Map<String, TeacherProfile>
    ): Result<File> = runCatching {
        val ordered = students.sortedWith(compareBy<Student> { it.className.lowercase() }.thenBy { it.name.lowercase() })
        val cols = listOf(
            PdfTableColumn("No", 0.55f, Paint.Align.CENTER),
            PdfTableColumn("NIS", 1.15f, Paint.Align.LEFT),
            PdfTableColumn("Nama Siswa", 2.4f, Paint.Align.LEFT),
            PdfTableColumn("Kelas", 1.1f, Paint.Align.LEFT),
            PdfTableColumn("Wali Murid", 1.95f, Paint.Align.LEFT),
            PdfTableColumn("Email Akun Wali", 2.15f, Paint.Align.LEFT)
        )
        val rows = ordered.mapIndexed { idx, st ->
            val parent = parentsByUserId[st.parentUserId]
            listOf(
                (idx + 1).toString(),
                st.nis,
                st.name,
                st.className,
                parent?.displayName ?: st.parentName.ifBlank { "-" },
                parent?.email.orEmpty().ifBlank { "Belum tertaut" }
            )
        }
        val activeParentCount = ordered.count { it.parentUserId.isNotBlank() }
        val fileName = "daftar_induk_siswa_${cleanSlug(school.schoolCode)}.pdf"
        renderTabularReportPdf(
            context = context,
            school = school,
            reportTitle = "DAFTAR INDUK SISWA & WALI MURID",
            reportSubtitle = "Kategori: $scopeLabel  •  Dicetak: ${todayLongId()}",
            columns = cols,
            rows = rows,
            summaryRow = listOf("", "", "TOTAL: ${ordered.size} Siswa", "", "Akun Aktif: $activeParentCount", ""),
            summaryHighlight = "Total ${ordered.size} siswa terdaftar ($activeParentCount akun wali murid aktif).",
            fileName = fileName
        )
    }

    fun generateTeacherMasterPdf(
        context: Context,
        school: SchoolTenant,
        teachers: List<TeacherProfile>
    ): Result<File> = runCatching {
        val ordered = teachers.sortedBy { it.displayName.lowercase() }
        val cols = listOf(
            PdfTableColumn("No", 0.55f, Paint.Align.CENTER),
            PdfTableColumn("Nama Guru", 2.45f, Paint.Align.LEFT),
            PdfTableColumn("Kelas", 1.2f, Paint.Align.LEFT),
            PdfTableColumn("Email Login", 2.4f, Paint.Align.LEFT),
            PdfTableColumn("No. WhatsApp", 1.45f, Paint.Align.LEFT),
            PdfTableColumn("Status", 0.9f, Paint.Align.CENTER)
        )
        val rows = ordered.mapIndexed { idx, t ->
            listOf(
                (idx + 1).toString(),
                t.displayName,
                t.className.ifBlank { "-" },
                SchoolCsvHelper.formatDisplayLoginHandle(t.email.orEmpty()).ifBlank { "-" },
                t.phone.ifBlank { "-" },
                if (t.active) "Aktif" else "Nonaktif"
            )
        }
        val activeCount = ordered.count { it.active }
        val fileName = "daftar_induk_guru_${cleanSlug(school.schoolCode)}.pdf"
        renderTabularReportPdf(
            context = context,
            school = school,
            reportTitle = "DAFTAR INDUK GURU & WALI KELAS",
            reportSubtitle = "Dicetak: ${todayLongId()}",
            columns = cols,
            rows = rows,
            summaryRow = listOf("", "TOTAL: ${ordered.size} Guru", "", "", "Aktif: $activeCount", ""),
            summaryHighlight = "Total ${ordered.size} guru & wali kelas terdaftar ($activeCount aktif).",
            fileName = fileName
        )
    }

    fun generateAccountCardsPdf(
        context: Context,
        school: SchoolTenant,
        titleLabel: String,
        cards: List<PrintableAccountCard>
    ): Result<File> = runCatching {
        require(cards.isNotEmpty()) { "Tidak ada data akun untuk dicetak." }
        val logoBitmap = SchoolLetterheadStore.decodeLogoBitmap(school.logoBase64)
        val doc = PdfDocument()
        try {
            val cardsPerPage = 8 // 2 columns x 4 rows on A4
            val chunks = cards.chunked(cardsPerPage)
            val totalPages = chunks.size

            val gap = 14f
            val headerBannerH = 54f
            val gridTop = MARGIN_TOP + headerBannerH + 10f
            val gridBottom = PAGE_HEIGHT - MARGIN_BOTTOM - 16f
            val colWidth = (PAGE_WIDTH - MARGIN_H * 2f - gap) / 2f
            val rowHeight = (gridBottom - gridTop - gap * 3f) / 4f

            val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 1.1f
                color = Color.rgb(15, 118, 110)
            }
            val dashPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 0.7f
                color = Color.rgb(148, 163, 184)
                pathEffect = DashPathEffect(floatArrayOf(4f, 4f), 0f)
            }
            val miniHdrPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.FILL
                color = Color.rgb(6, 95, 70)
            }
            val pillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.FILL
                color = Color.rgb(254, 243, 199)
            }
            val credBoxPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.FILL
                color = Color.rgb(241, 245, 249)
            }
            val whiteBold = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                textSize = 9.5f
            }
            val whiteSub = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(209, 250, 229)
                textSize = 7.5f
            }
            val pillTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(146, 64, 14)
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                textSize = 7.5f
            }
            val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(71, 85, 105)
                textSize = 7.8f
            }
            val valueBoldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(15, 23, 42)
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                textSize = 9.2f
            }
            val monoBoldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(6, 95, 70)
                typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                textSize = 8.6f
            }
            val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(100, 116, 139)
                textSize = 8f
            }

            chunks.forEachIndexed { pageIndex, pageCards ->
                val pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageIndex + 1).create()
                val page = doc.startPage(pageInfo)
                val canvas = page.canvas

                // Top document heading with school name & cut instructions
                val topTitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.rgb(15, 23, 42)
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                    textSize = 12f
                }
                val topSubPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.rgb(71, 85, 105)
                    textSize = 8.5f
                }
                if (logoBitmap != null) {
                    drawAspectFitBitmap(canvas, logoBitmap, RectF(MARGIN_H, MARGIN_TOP, MARGIN_H + 36f, MARGIN_TOP + 36f))
                } else {
                    drawDefaultCrest(canvas, school.name, RectF(MARGIN_H, MARGIN_TOP, MARGIN_H + 36f, MARGIN_TOP + 36f))
                }
                val textStartX = MARGIN_H + 44f
                canvas.drawText(
                    ellipsizeToWidth(titleLabel.uppercase(Locale.forLanguageTag("id-ID")), topTitlePaint, PAGE_WIDTH - MARGIN_H - textStartX),
                    textStartX,
                    MARGIN_TOP + 13f,
                    topTitlePaint
                )
                val kopMeta = listOfNotNull(
                    "${school.name} (${school.schoolCode})",
                    school.npsn.takeIf { it.isNotBlank() }?.let { "NPSN $it" },
                    "Gunting sepanjang garis putus-putus"
                ).joinToString("  •  ")
                canvas.drawText(
                    ellipsizeToWidth(kopMeta, topSubPaint, PAGE_WIDTH - MARGIN_H - textStartX),
                    textStartX,
                    MARGIN_TOP + 27f,
                    topSubPaint
                )
                canvas.drawLine(MARGIN_H, MARGIN_TOP + 42f, PAGE_WIDTH - MARGIN_H, MARGIN_TOP + 42f, borderPaint)

                pageCards.forEachIndexed { idx, card ->
                    val col = idx % 2
                    val row = idx / 2
                    val left = MARGIN_H + col * (colWidth + gap)
                    val top = gridTop + row * (rowHeight + gap)
                    val right = left + colWidth
                    val bottom = top + rowHeight

                    // Outer dashed cut guide + inner card
                    canvas.drawRoundRect(RectF(left - 3f, top - 3f, right + 3f, bottom + 3f), 8f, 8f, dashPaint)
                    canvas.drawRoundRect(RectF(left, top, right, bottom), 8f, 8f, borderPaint)

                    // Mini green header bar inside card
                    val hdrH = 34f
                    canvas.save()
                    val clipPath = android.graphics.Path().apply {
                        addRoundRect(RectF(left, top, right, top + hdrH + 8f), 8f, 8f, android.graphics.Path.Direction.CW)
                    }
                    canvas.clipPath(clipPath)
                    canvas.drawRect(left, top, right, top + hdrH, miniHdrPaint)
                    canvas.restore()

                    if (logoBitmap != null) {
                        drawAspectFitBitmap(canvas, logoBitmap, RectF(left + 7f, top + 5f, left + 29f, top + 27f))
                    } else {
                        drawDefaultCrest(canvas, school.name, RectF(left + 7f, top + 5f, left + 29f, top + 27f), lightText = true)
                    }

                    val hdrTextX = left + 35f
                    val hdrAvailW = (right - 68f) - hdrTextX
                    canvas.drawText(
                        ellipsizeToWidth(school.name, whiteBold, hdrAvailW.coerceAtLeast(60f)),
                        hdrTextX,
                        top + 14.5f,
                        whiteBold
                    )
                    canvas.drawText(
                        "Kode: ${card.schoolCode.ifBlank { school.schoolCode }}",
                        hdrTextX,
                        top + 25.5f,
                        whiteSub
                    )

                    val pillRect = RectF(right - 64f, top + 8f, right - 6f, top + 23f)
                    canvas.drawRoundRect(pillRect, 7f, 7f, pillPaint)
                    canvas.drawText(
                        ellipsizeToWidth(card.roleLabel, pillTextPaint, 52f),
                        pillRect.left + 5f,
                        pillRect.top + 10.5f,
                        pillTextPaint
                    )

                    var cy = top + hdrH + 14f
                    val innerL = left + 9f
                    val innerW = colWidth - 18f

                    canvas.drawText(
                        ellipsizeToWidth(card.displayName, valueBoldPaint, innerW),
                        innerL,
                        cy,
                        valueBoldPaint
                    )
                    cy += 12f

                    val subInfo = buildString {
                        if (card.studentName.isNotBlank()) append("Siswa: ${card.studentName}")
                        if (card.className.isNotBlank()) {
                            if (isNotEmpty()) append(" • ")
                            append(card.className)
                        }
                        if (card.nis.isNotBlank()) {
                            if (isNotEmpty()) append(" • ")
                            append("NIS ${card.nis}")
                        }
                    }
                    if (subInfo.isNotBlank()) {
                        canvas.drawText(ellipsizeToWidth(subInfo, labelPaint, innerW), innerL, cy, labelPaint)
                    }
                    cy += 8f

                    val boxRect = RectF(innerL, cy, right - 9f, cy + 48f)
                    canvas.drawRoundRect(boxRect, 6f, 6f, credBoxPaint)
                    val cardLogin = SchoolCsvHelper.formatDisplayLoginHandle(card.email)
                    val cardLoginLabel = if (cardLogin.isNotBlank() && cardLogin != card.email.trim()) {
                        "Username Login:"
                    } else {
                        "Username / Email:"
                    }
                    canvas.drawText(cardLoginLabel, boxRect.left + 7f, boxRect.top + 11f, labelPaint)
                    canvas.drawText(
                        ellipsizeToWidth(cardLogin.ifBlank { "Belum diatur" }, monoBoldPaint, boxRect.width() - 14f),
                        boxRect.left + 7f,
                        boxRect.top + 21.5f,
                        monoBoldPaint
                    )
                    canvas.drawText("Kata Sandi Sementara:", boxRect.left + 7f, boxRect.top + 33f, labelPaint)
                    val pwText = card.password.ifBlank { "__________________ (isi/reset Admin)" }
                    canvas.drawText(
                        ellipsizeToWidth(pwText, monoBoldPaint, boxRect.width() - 14f),
                        boxRect.left + 7f,
                        boxRect.top + 43.5f,
                        monoBoldPaint
                    )

                    canvas.drawText(
                        "Login di aplikasi Portal Sekolah Indonesia • Ganti sandi setelah masuk",
                        innerL,
                        bottom - 8f,
                        Paint(labelPaint).apply { textSize = 6.7f }
                    )
                }

                canvas.drawText(
                    "Halaman ${pageIndex + 1} dari $totalPages  •  Dicetak pada ${todayLongId()}",
                    MARGIN_H,
                    PAGE_HEIGHT - 16f,
                    footerPaint
                )
                doc.finishPage(page)
            }

            val roleSlug = cleanSlug(cards.firstOrNull()?.roleLabel ?: "akun")
            val file = File(exportsDir(context), "kartu_akun_${roleSlug}_${cleanSlug(school.schoolCode)}.pdf")
            FileOutputStream(file).use { out -> doc.writeTo(out) }
            file
        } finally {
            doc.close()
            logoBitmap?.recycle()
        }
    }

    fun generateTeacherAttendanceRecapPdf(
        context: Context,
        school: SchoolTenant,
        className: String,
        period: AttendanceRecapPeriod,
        periodLabel: String,
        rows: List<StudentMonthlyAttendanceSummary>
    ): Result<File> = runCatching {
        val cols = listOf(
            PdfTableColumn("No", 0.55f, Paint.Align.CENTER),
            PdfTableColumn("NIS", 1.2f, Paint.Align.LEFT),
            PdfTableColumn("Nama Siswa", 3.1f, Paint.Align.LEFT),
            PdfTableColumn("H", 0.68f, Paint.Align.CENTER),
            PdfTableColumn("S", 0.68f, Paint.Align.CENTER),
            PdfTableColumn("I", 0.68f, Paint.Align.CENTER),
            PdfTableColumn("A", 0.68f, Paint.Align.CENTER),
            PdfTableColumn("Hari", 0.72f, Paint.Align.CENTER),
            PdfTableColumn("% Hadir", 0.95f, Paint.Align.RIGHT)
        )
        val tableRows = rows.mapIndexed { idx, r ->
            listOf(
                (idx + 1).toString(),
                r.student.nis,
                r.student.name,
                r.hadirCount.toString(),
                r.sakitCount.toString(),
                r.izinCount.toString(),
                r.alphaCount.toString(),
                r.recordedDays.toString(),
                "${r.attendancePercent}%"
            )
        }
        val totH = rows.sumOf { it.hadirCount }
        val totS = rows.sumOf { it.sakitCount }
        val totI = rows.sumOf { it.izinCount }
        val totA = rows.sumOf { it.alphaCount }
        val totRec = totH + totS + totI + totA
        val totPct = if (totRec > 0) ((totH * 100.0) / totRec).toInt() else 0
        val summaryRow = listOf(
            "", "", "TOTAL (${rows.size} Siswa)",
            totH.toString(), totS.toString(), totI.toString(), totA.toString(), totRec.toString(), "$totPct%"
        )
        val subtitle = "Kelas: $className  •  Rekap ${period.label}: $periodLabel"
        val fileName = "rekap_absensi_${cleanSlug(period.label)}_${cleanSlug(className)}.pdf"
        renderTabularReportPdf(
            context = context,
            school = school,
            reportTitle = "REKAPITULASI ABSENSI ${period.label.uppercase(Locale.forLanguageTag("id-ID"))}",
            reportSubtitle = subtitle,
            columns = cols,
            rows = tableRows,
            summaryRow = summaryRow,
            summaryHighlight = "Ringkasan ${period.label}: Hadir $totH • Sakit $totS • Izin $totI • Alpha $totA (Kehadiran $totPct%)",
            fileName = fileName
        )
    }

    fun generateStudentQrCardsPdf(
        context: Context,
        school: SchoolTenant,
        className: String,
        students: List<Student>
    ): Result<File> = runCatching {
        require(students.isNotEmpty()) { "Belum ada data siswa untuk dibuat kartu QR." }
        val logoBitmap = SchoolLetterheadStore.decodeLogoBitmap(school.logoBase64)
        val doc = PdfDocument()
        try {
            val cardsPerPage = 8 // 2 columns x 4 rows on A4
            val chunks = students.sortedBy { it.name.lowercase() }.chunked(cardsPerPage)
            val totalPages = chunks.size

            val gap = 14f
            val headerBannerH = 52f
            val gridTop = MARGIN_TOP + headerBannerH + 10f
            val gridBottom = PAGE_HEIGHT - MARGIN_BOTTOM - 16f
            val colWidth = (PAGE_WIDTH - MARGIN_H * 2f - gap) / 2f
            val rowHeight = (gridBottom - gridTop - gap * 3f) / 4f

            val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 1.2f
                color = Color.rgb(4, 120, 87)
            }
            val dashPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 0.7f
                color = Color.rgb(148, 163, 184)
                pathEffect = DashPathEffect(floatArrayOf(4f, 4f), 0f)
            }
            val miniHdrPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.FILL
                color = Color.rgb(4, 120, 87)
            }
            val pillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.FILL
                color = Color.rgb(254, 243, 199)
            }
            val qrBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.FILL
                color = Color.rgb(248, 250, 252)
            }
            val whiteBold = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                textSize = 9.2f
            }
            val whiteSub = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(253, 230, 138)
                textSize = 7.4f
            }
            val pillTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(146, 64, 14)
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                textSize = 7.3f
            }
            val namePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(15, 23, 42)
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                textSize = 9.6f
            }
            val metaPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(71, 85, 105)
                textSize = 7.8f
            }
            val monoPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(6, 95, 70)
                typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                textSize = 8.4f
            }
            val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(100, 116, 139)
                textSize = 8f
            }

            chunks.forEachIndexed { pageIndex, pageStudents ->
                val pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageIndex + 1).create()
                val page = doc.startPage(pageInfo)
                val canvas = page.canvas

                val topTitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.rgb(15, 23, 42)
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                    textSize = 12f
                }
                val topSubPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.rgb(71, 85, 105)
                    textSize = 8.5f
                }
                if (logoBitmap != null) {
                    drawAspectFitBitmap(canvas, logoBitmap, RectF(MARGIN_H, MARGIN_TOP, MARGIN_H + 34f, MARGIN_TOP + 34f))
                } else {
                    drawDefaultCrest(canvas, school.name, RectF(MARGIN_H, MARGIN_TOP, MARGIN_H + 34f, MARGIN_TOP + 34f))
                }
                val textStartX = MARGIN_H + 42f
                canvas.drawText(
                    ellipsizeToWidth("KARTU QR ABSENSI SISWA • ${className.uppercase()}", topTitlePaint, PAGE_WIDTH - MARGIN_H - textStartX),
                    textStartX,
                    MARGIN_TOP + 13f,
                    topTitlePaint
                )
                canvas.drawText(
                    ellipsizeToWidth("${school.name}  •  Gunting garis putus-putus & scan di menu Scan QR", topSubPaint, PAGE_WIDTH - MARGIN_H - textStartX),
                    textStartX,
                    MARGIN_TOP + 27f,
                    topSubPaint
                )
                canvas.drawLine(MARGIN_H, MARGIN_TOP + 40f, PAGE_WIDTH - MARGIN_H, MARGIN_TOP + 40f, borderPaint)

                pageStudents.forEachIndexed { idx, student ->
                    val col = idx % 2
                    val row = idx / 2
                    val left = MARGIN_H + col * (colWidth + gap)
                    val top = gridTop + row * (rowHeight + gap)
                    val right = left + colWidth
                    val bottom = top + rowHeight

                    canvas.drawRoundRect(RectF(left - 3f, top - 3f, right + 3f, bottom + 3f), 8f, 8f, dashPaint)
                    canvas.drawRoundRect(RectF(left, top, right, bottom), 8f, 8f, borderPaint)

                    val hdrH = 30f
                    canvas.save()
                    val clipPath = android.graphics.Path().apply {
                        addRoundRect(RectF(left, top, right, top + hdrH + 8f), 8f, 8f, android.graphics.Path.Direction.CW)
                    }
                    canvas.clipPath(clipPath)
                    canvas.drawRect(left, top, right, top + hdrH, miniHdrPaint)
                    canvas.restore()

                    if (logoBitmap != null) {
                        drawAspectFitBitmap(canvas, logoBitmap, RectF(left + 7f, top + 4f, left + 27f, top + 24f))
                    } else {
                        drawDefaultCrest(canvas, school.name, RectF(left + 7f, top + 4f, left + 27f, top + 24f), lightText = true)
                    }

                    val hdrTextX = left + 33f
                    val hdrAvailW = (right - 66f) - hdrTextX
                    canvas.drawText(
                        ellipsizeToWidth(school.name, whiteBold, hdrAvailW.coerceAtLeast(56f)),
                        hdrTextX,
                        top + 13f,
                        whiteBold
                    )
                    canvas.drawText(
                        "KARTU PRESENSI QR",
                        hdrTextX,
                        top + 23.5f,
                        whiteSub
                    )

                    val stClass = student.className.ifBlank { className }
                    val pillRect = RectF(right - 62f, top + 7f, right - 6f, top + 21f)
                    canvas.drawRoundRect(pillRect, 6f, 6f, pillPaint)
                    canvas.drawText(
                        ellipsizeToWidth(stClass, pillTextPaint, 48f),
                        pillRect.left + 5f,
                        pillRect.top + 9.5f,
                        pillTextPaint
                    )

                    val qrSize = (rowHeight - hdrH - 22f).coerceIn(58f, 84f)
                    val qrLeft = right - qrSize - 9f
                    val qrTop = top + hdrH + 10f
                    val qrBoxRect = RectF(qrLeft - 3f, qrTop - 3f, qrLeft + qrSize + 3f, qrTop + qrSize + 3f)
                    canvas.drawRoundRect(qrBoxRect, 6f, 6f, qrBgPaint)

                    val payload = StudentQrHelper.buildQrPayload(school.schoolCode, student)
                    val qrBitmap = StudentQrHelper.generateQrBitmap(payload, 240)
                    try {
                        canvas.drawBitmap(
                            qrBitmap,
                            Rect(0, 0, qrBitmap.width, qrBitmap.height),
                            RectF(qrLeft, qrTop, qrLeft + qrSize, qrTop + qrSize),
                            null
                        )
                    } finally {
                        qrBitmap.recycle()
                    }

                    val infoX = left + 9f
                    val infoMaxW = (qrLeft - infoX - 10f).coerceAtLeast(60f)
                    var ty = top + hdrH + 18f
                    canvas.drawText(ellipsizeToWidth(student.name, namePaint, infoMaxW), infoX, ty, namePaint)
                    ty += 14f
                    canvas.drawText("NIS: ${student.nis.ifBlank { "-" }}", infoX, ty, monoPaint)
                    ty += 13f
                    if (student.nisn.isNotBlank()) {
                        canvas.drawText(ellipsizeToWidth("NISN: ${student.nisn}", metaPaint, infoMaxW), infoX, ty, metaPaint)
                        ty += 12f
                    }
                    canvas.drawText(
                        ellipsizeToWidth("Wali: ${student.parentName.ifBlank { "-" }}", metaPaint, infoMaxW),
                        infoX,
                        ty,
                        metaPaint
                    )
                    canvas.drawText(
                        "Scan QR saat hadir di kelas",
                        infoX,
                        bottom - 8f,
                        Paint(metaPaint).apply { textSize = 6.8f }
                    )
                }

                canvas.drawText(
                    "Halaman ${pageIndex + 1} dari $totalPages  •  ${students.size} Kartu QR Siswa  •  ${todayLongId()}",
                    MARGIN_H,
                    PAGE_HEIGHT - 16f,
                    footerPaint
                )
                doc.finishPage(page)
            }

            val file = File(exportsDir(context), "kartu_qr_absensi_${cleanSlug(className)}.pdf")
            FileOutputStream(file).use { out -> doc.writeTo(out) }
            file
        } finally {
            doc.close()
            logoBitmap?.recycle()
        }
    }

    private fun renderTabularReportPdf(
        context: Context,
        school: SchoolTenant,
        reportTitle: String,
        reportSubtitle: String,
        columns: List<PdfTableColumn>,
        rows: List<List<String>>,
        summaryRow: List<String>?,
        summaryHighlight: String?,
        fileName: String
    ): File {
        val logoBitmap = SchoolLetterheadStore.decodeLogoBitmap(school.logoBase64)
        val doc = PdfDocument()
        return try {
            val contentWidth = PAGE_WIDTH - MARGIN_H * 2f
            val totalWeight = columns.sumOf { it.weight.toDouble() }.toFloat().coerceAtLeast(1f)
            val colWidths = columns.map { (it.weight / totalWeight) * contentWidth }

            val tableHeaderH = 22f
            val rowH = 19f
            val signatureH = 92f
            val footerY = PAGE_HEIGHT - 16f
            val maxContentBottom = PAGE_HEIGHT - MARGIN_BOTTOM - 10f

            val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(15, 23, 42)
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                textSize = 11.5f
                textAlign = Paint.Align.CENTER
            }
            val subTitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(71, 85, 105)
                textSize = 8.8f
                textAlign = Paint.Align.CENTER
            }
            val hdrBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.FILL
                color = Color.rgb(6, 95, 70)
            }
            val hdrTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                textSize = 8.4f
            }
            val altRowBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.FILL
                color = Color.rgb(248, 250, 252)
            }
            val sumBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.FILL
                color = Color.rgb(236, 253, 245)
            }
            val cellBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 0.6f
                color = Color.rgb(203, 213, 225)
            }
            val cellTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(15, 23, 42)
                textSize = 8.2f
            }
            val cellBoldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(6, 95, 70)
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                textSize = 8.4f
            }
            val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(100, 116, 139)
                textSize = 8f
            }

            // Build combined list of rows (data + optional summary row)
            val allRows = if (summaryRow != null) rows + listOf(summaryRow) else rows
            val hasSummaryRow = summaryRow != null

            // Split pages dynamically
            val pageList = mutableListOf<PdfDocument.Page>()
            var pageIndex = 0
            var rowCursor = 0

            fun startNewPage(): Pair<PdfDocument.Page, Float> {
                val pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageIndex + 1).create()
                val page = doc.startPage(pageInfo)
                pageList.add(page)
                val canvas = page.canvas
                var y = if (pageIndex == 0) {
                    val kopBottom = drawSchoolLetterhead(canvas, school, logoBitmap)
                    var ny = kopBottom + 16f
                    canvas.drawText(reportTitle, PAGE_WIDTH / 2f, ny, titlePaint)
                    ny += 13f
                    canvas.drawText(reportSubtitle, PAGE_WIDTH / 2f, ny, subTitlePaint)
                    ny + 12f
                } else {
                    canvas.drawText(
                        "${school.name} — $reportTitle (Lanjutan)",
                        MARGIN_H,
                        MARGIN_TOP + 12f,
                        Paint(cellBoldPaint).apply { textSize = 9.2f }
                    )
                    MARGIN_TOP + 22f
                }
                pageIndex++
                return page to y
            }

            fun drawTableHeader(canvas: Canvas, y: Float): Float {
                canvas.drawRect(MARGIN_H, y, MARGIN_H + contentWidth, y + tableHeaderH, hdrBgPaint)
                var cx = MARGIN_H
                columns.forEachIndexed { idx, col ->
                    val w = colWidths[idx]
                    val p = Paint(hdrTextPaint).apply { textAlign = col.align }
                    val tx = when (col.align) {
                        Paint.Align.LEFT -> cx + 5f
                        Paint.Align.CENTER -> cx + w / 2f
                        Paint.Align.RIGHT -> cx + w - 5f
                    }
                    canvas.drawText(ellipsizeToWidth(col.title, p, w - 8f), tx, y + 14.5f, p)
                    cx += w
                }
                canvas.drawRect(MARGIN_H, y, MARGIN_H + contentWidth, y + tableHeaderH, cellBorderPaint)
                return y + tableHeaderH
            }

            fun finishCurrentPage(page: PdfDocument.Page, pageNum: Int) {
                page.canvas.drawText(
                    "Halaman $pageNum  •  ${school.name}  •  Dicetak pada ${todayLongId()}",
                    MARGIN_H,
                    footerY,
                    footerPaint
                )
                doc.finishPage(page)
            }

            var current = startNewPage()
            var curPage = current.first
            var curY = drawTableHeader(curPage.canvas, current.second)

            while (rowCursor < allRows.size) {
                if (curY + rowH > maxContentBottom) {
                    finishCurrentPage(curPage, pageIndex)
                    current = startNewPage()
                    curPage = current.first
                    curY = drawTableHeader(curPage.canvas, current.second)
                }

                val isSumRow = hasSummaryRow && rowCursor == allRows.lastIndex
                val rowValues = allRows[rowCursor]
                val canvas = curPage.canvas

                when {
                    isSumRow -> canvas.drawRect(MARGIN_H, curY, MARGIN_H + contentWidth, curY + rowH, sumBgPaint)
                    rowCursor % 2 == 1 -> canvas.drawRect(MARGIN_H, curY, MARGIN_H + contentWidth, curY + rowH, altRowBgPaint)
                }

                var cx = MARGIN_H
                columns.forEachIndexed { cIdx, col ->
                    val w = colWidths[cIdx]
                    val raw = rowValues.getOrNull(cIdx).orEmpty()
                    val basePaint = if (isSumRow || raw.startsWith("REKAP ")) cellBoldPaint else cellTextPaint
                    val p = Paint(basePaint).apply { textAlign = col.align }
                    val tx = when (col.align) {
                        Paint.Align.LEFT -> cx + 5f
                        Paint.Align.CENTER -> cx + w / 2f
                        Paint.Align.RIGHT -> cx + w - 5f
                    }
                    canvas.drawText(ellipsizeToWidth(raw, p, w - 8f), tx, curY + 13f, p)
                    canvas.drawLine(cx, curY, cx, curY + rowH, cellBorderPaint)
                    cx += w
                }
                canvas.drawRect(MARGIN_H, curY, MARGIN_H + contentWidth, curY + rowH, cellBorderPaint)
                curY += rowH
                rowCursor++
            }

            if (allRows.isEmpty()) {
                curPage.canvas.drawText(
                    "Belum ada data tercatat pada periode/filter ini.",
                    MARGIN_H + 8f,
                    curY + 16f,
                    cellTextPaint
                )
                curY += 24f
            }

            // Summary highlight box if provided
            if (!summaryHighlight.isNullOrBlank()) {
                curY += 8f
                if (curY + 24f > maxContentBottom) {
                    finishCurrentPage(curPage, pageIndex)
                    current = startNewPage()
                    curPage = current.first
                    curY = current.second
                }
                val boxRect = RectF(MARGIN_H, curY, MARGIN_H + contentWidth, curY + 22f)
                curPage.canvas.drawRoundRect(boxRect, 6f, 6f, sumBgPaint)
                curPage.canvas.drawRoundRect(boxRect, 6f, 6f, cellBorderPaint)
                curPage.canvas.drawText(
                    ellipsizeToWidth(summaryHighlight, cellBoldPaint, contentWidth - 16f),
                    MARGIN_H + 8f,
                    curY + 14.5f,
                    cellBoldPaint
                )
                curY += 26f
            }

            // Signature block
            if (curY + signatureH > maxContentBottom) {
                finishCurrentPage(curPage, pageIndex)
                current = startNewPage()
                curPage = current.first
                curY = current.second
            }
            drawPrincipalSignatureBlock(curPage.canvas, school, curY + 12f)
            finishCurrentPage(curPage, pageIndex)

            val file = File(exportsDir(context), fileName)
            FileOutputStream(file).use { out -> doc.writeTo(out) }
            file
        } finally {
            doc.close()
            logoBitmap?.recycle()
        }
    }

    private fun drawSchoolLetterhead(
        canvas: Canvas,
        school: SchoolTenant,
        logoBitmap: Bitmap?
    ): Float {
        val logoSize = 54f
        val logoRect = RectF(MARGIN_H, MARGIN_TOP, MARGIN_H + logoSize, MARGIN_TOP + logoSize)
        if (logoBitmap != null) {
            drawAspectFitBitmap(canvas, logoBitmap, logoRect)
        } else {
            drawDefaultCrest(canvas, school.name, logoRect)
        }

        val textAreaLeft = MARGIN_H + logoSize + 10f
        val textAreaRight = PAGE_WIDTH - MARGIN_H
        val textCenterX = (textAreaLeft + textAreaRight) / 2f
        val textMaxW = textAreaRight - textAreaLeft - 6f

        val subHeaderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(6, 95, 70)
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textSize = 9.5f
            textAlign = Paint.Align.CENTER
        }
        val schoolNamePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(15, 23, 42)
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textSize = if (school.name.length > 34) 12.5f else 14.5f
            textAlign = Paint.Align.CENTER
        }
        val detailPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(51, 65, 85)
            textSize = 8.4f
            textAlign = Paint.Align.CENTER
        }

        var ty = MARGIN_TOP + 10f
        val hdrSub = school.headerSubtitle.trim().ifBlank { "PORTAL SEKOLAH INDONESIA • LAPORAN RESMI" }
        canvas.drawText(ellipsizeToWidth(hdrSub.uppercase(Locale.forLanguageTag("id-ID")), subHeaderPaint, textMaxW), textCenterX, ty, subHeaderPaint)
        ty += 16f

        canvas.drawText(
            ellipsizeToWidth(school.name.uppercase(Locale.forLanguageTag("id-ID")), schoolNamePaint, textMaxW),
            textCenterX,
            ty,
            schoolNamePaint
        )
        ty += 12f

        val line1 = buildString {
            if (school.npsn.isNotBlank()) append("NPSN: ${school.npsn}")
            if (school.schoolCode.isNotBlank()) {
                if (isNotEmpty()) append("  •  ")
                append("Kode: ${school.schoolCode}")
            }
            if (school.phone.isNotBlank()) {
                if (isNotEmpty()) append("  •  ")
                append("Telp: ${school.phone}")
            }
        }
        if (line1.isNotBlank()) {
            canvas.drawText(ellipsizeToWidth(line1, detailPaint, textMaxW), textCenterX, ty, detailPaint)
            ty += 11f
        }

        val region = listOf(school.city, school.province).filter { it.isNotBlank() }.joinToString(", ")
        val line2 = listOf(school.address.trim(), region).filter { it.isNotBlank() }.joinToString(" — ")
        if (line2.isNotBlank()) {
            canvas.drawText(ellipsizeToWidth(line2, detailPaint, textMaxW), textCenterX, ty, detailPaint)
            ty += 8f
        }

        val dividerY = maxOf(ty + 4f, MARGIN_TOP + logoSize + 6f)
        val thickLine = Paint().apply {
            color = Color.rgb(15, 23, 42)
            strokeWidth = 2.2f
        }
        val thinLine = Paint().apply {
            color = Color.rgb(15, 23, 42)
            strokeWidth = 0.8f
        }
        canvas.drawLine(MARGIN_H, dividerY, PAGE_WIDTH - MARGIN_H, dividerY, thickLine)
        canvas.drawLine(MARGIN_H, dividerY + 3f, PAGE_WIDTH - MARGIN_H, dividerY + 3f, thinLine)
        return dividerY + 6f
    }

    private fun drawPrincipalSignatureBlock(
        canvas: Canvas,
        school: SchoolTenant,
        topY: Float
    ) {
        val sigX = PAGE_WIDTH - MARGIN_H - 185f
        val normalPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(15, 23, 42)
            textSize = 9f
        }
        val boldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(15, 23, 42)
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textSize = 9.2f
        }
        val city = school.city.trim().ifBlank { "Kota / Kabupaten" }
        canvas.drawText("$city, ${todayLongId()}", sigX, topY, normalPaint)
        canvas.drawText("Kepala Sekolah,", sigX, topY + 13f, normalPaint)
        val nameY = topY + 56f
        val pName = school.principalName.trim().ifBlank { "___________________________" }
        canvas.drawText(ellipsizeToWidth(pName, boldPaint, 185f), sigX, nameY, boldPaint)
        if (school.principalNip.isNotBlank()) {
            canvas.drawText("NIP. ${school.principalNip.trim()}", sigX, nameY + 12f, normalPaint)
        }
    }

    private fun drawAspectFitBitmap(canvas: Canvas, bitmap: Bitmap, target: RectF) {
        val bw = bitmap.width.toFloat().coerceAtLeast(1f)
        val bh = bitmap.height.toFloat().coerceAtLeast(1f)
        val scale = minOf(target.width() / bw, target.height() / bh)
        val dw = bw * scale
        val dh = bh * scale
        val left = target.left + (target.width() - dw) / 2f
        val top = target.top + (target.height() - dh) / 2f
        val dest = RectF(left, top, left + dw, top + dh)
        canvas.drawBitmap(bitmap, Rect(0, 0, bitmap.width, bitmap.height), dest, Paint(Paint.FILTER_BITMAP_FLAG))
    }

    private fun drawDefaultCrest(
        canvas: Canvas,
        schoolName: String,
        target: RectF,
        lightText: Boolean = false
    ) {
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = if (lightText) Color.argb(45, 255, 255, 255) else Color.rgb(209, 250, 229)
        }
        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1.4f
            color = if (lightText) Color.WHITE else Color.rgb(6, 95, 70)
        }
        canvas.drawRoundRect(target, 10f, 10f, bgPaint)
        canvas.drawRoundRect(target, 10f, 10f, strokePaint)

        val initials = schoolName
            .split(" ")
            .filter { it.isNotBlank() }
            .take(2)
            .map { it.first().uppercaseChar() }
            .joinToString("")
            .ifBlank { "PS" }
        val txtPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (lightText) Color.WHITE else Color.rgb(6, 95, 70)
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textSize = (target.height() * 0.36f).coerceIn(8f, 18f)
            textAlign = Paint.Align.CENTER
        }
        val baseline = target.centerY() - (txtPaint.descent() + txtPaint.ascent()) / 2f
        canvas.drawText(initials, target.centerX(), baseline, txtPaint)
    }

    private fun ellipsizeToWidth(text: String, paint: Paint, maxWidth: Float): String {
        if (maxWidth <= 4f || paint.measureText(text) <= maxWidth) return text
        val suffix = "..."
        var end = text.length
        while (end > 1 && paint.measureText(text.substring(0, end) + suffix) > maxWidth) {
            end--
        }
        return text.substring(0, end).trimEnd() + suffix
    }

    private fun filterActiveStudentsByClass(students: List<Student>, classFilter: String): List<Student> {
        val active = students.filter { !it.className.trim().startsWith("Alumni", ignoreCase = true) }
        val filtered = if (classFilter.isBlank()) {
            active
        } else {
            active.filter { it.className.equals(classFilter.trim(), ignoreCase = true) }
        }
        return filtered.sortedWith(compareBy<Student> { it.className.lowercase() }.thenBy { it.name.lowercase() })
    }

    // =========================================================================
    // 3. PRINT, SAVE TO URI & SHARE VIA FILEPROVIDER
    // =========================================================================

    fun copyFileToUri(context: Context, sourceFile: File, destUri: Uri): Result<Unit> = runCatching {
        context.contentResolver.openOutputStream(destUri)?.use { out ->
            FileInputStream(sourceFile).use { input ->
                input.copyTo(out)
            }
            out.flush()
        } ?: error("Tidak dapat menyimpan file ke lokasi yang dipilih.")
    }

    fun shareExportFile(
        context: Context,
        file: File,
        mimeType: String,
        chooserTitle: String
    ): Result<Unit> = runCatching {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, file.nameWithoutExtension)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, chooserTitle))
    }

    fun printPdfFile(context: Context, pdfFile: File, jobTitle: String): Result<Unit> = runCatching {
        val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager
            ?: error("Layanan cetak Android tidak tersedia di perangkat ini.")

        val adapter = object : PrintDocumentAdapter() {
            override fun onLayout(
                oldAttributes: PrintAttributes?,
                newAttributes: PrintAttributes?,
                cancellationSignal: CancellationSignal?,
                callback: LayoutResultCallback?,
                extras: Bundle?
            ) {
                if (cancellationSignal?.isCanceled == true) {
                    callback?.onLayoutCancelled()
                    return
                }
                val info = PrintDocumentInfo.Builder(pdfFile.name)
                    .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                    .setPageCount(PrintDocumentInfo.PAGE_COUNT_UNKNOWN)
                    .build()
                callback?.onLayoutFinished(info, true)
            }

            override fun onWrite(
                pages: Array<out PageRange>?,
                destination: ParcelFileDescriptor?,
                cancellationSignal: CancellationSignal?,
                callback: WriteResultCallback?
            ) {
                try {
                    FileInputStream(pdfFile).use { input ->
                        FileOutputStream(destination?.fileDescriptor ?: error("Output cetak gagal.")).use { output ->
                            input.copyTo(output)
                        }
                    }
                    if (cancellationSignal?.isCanceled == true) {
                        callback?.onWriteCancelled()
                    } else {
                        callback?.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
                    }
                } catch (e: Exception) {
                    callback?.onWriteFailed(e.message)
                }
            }
        }
        printManager.print(jobTitle, adapter, PrintAttributes.Builder().setMediaSize(PrintAttributes.MediaSize.ISO_A4).build())
    }
}
