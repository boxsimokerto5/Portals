package com.example.data.export

import android.content.Context
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import com.example.data.liaison.LiaisonFeatureHelpers
import com.example.data.model.LiaisonAckRecord
import com.example.data.model.LiaisonCategory
import com.example.data.model.LiaisonNote
import com.example.data.model.LiaisonReply
import com.example.data.model.SchoolTenant
import com.example.data.model.Student
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object LiaisonPdfExportHelper {

    private const val PAGE_WIDTH = 595
    private const val PAGE_HEIGHT = 842
    private const val MARGIN_H = 36f

    private fun exportsDir(context: Context): File {
        val dir = File(context.cacheDir, "exports")
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    fun generateLiaisonRecapPdf(
        context: Context,
        school: SchoolTenant,
        className: String,
        teacherName: String,
        notes: List<LiaisonNote>,
        repliesByNote: Map<String, List<LiaisonReply>>,
        acksByNote: Map<String, List<LiaisonAckRecord>>,
        selectedStudent: Student? = null,
        characterHighlightsOnly: Boolean = false
    ): Result<File> = runCatching {
        val mergedSchool = SchoolLetterheadStore.mergeWithLocal(context, school)
        val filtered = notes.filter { note ->
            val matchStudent = if (selectedStudent == null) {
                true
            } else {
                note.studentId == selectedStudent.id || note.studentId == "all_class"
            }
            val matchCat = if (characterHighlightsOnly) {
                note.category == LiaisonCategory.PRESTASI.name || note.category == LiaisonCategory.PERHATIAN.name
            } else {
                true
            }
            matchStudent && matchCat
        }.sortedByDescending { it.createdAt ?: 0L }

        val doc = PdfDocument()
        var pageNum = 1
        var page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNum).create())
        var canvas = page.canvas

        val reportHeading = when {
            characterHighlightsOnly && selectedStudent != null ->
                "LAPORAN CATATAN KARAKTER & SIKAP SISWA"
            characterHighlightsOnly ->
                "REKAP CATATAN PRESTASI & PENDAMPINGAN SISWA"
            selectedStudent != null ->
                "REKAP BUKU PENGHUBUNG SISWA"
            else ->
                "REKAPITULASI BUKU PENGHUBUNG KELAS"
        }
        val subHeading = buildString {
            append(if (selectedStudent != null) "${selectedStudent.name} (${selectedStudent.className})" else "Kelas: $className")
            append(" • Wali Kelas: ${teacherName.ifBlank { "Guru Kelas" }}")
            append(" • ${filtered.size} Catatan")
        }

        var y = drawHeaderBanner(canvas, mergedSchool, reportHeading, subHeading)

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(15, 23, 42)
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textSize = 11f
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(51, 65, 85)
            textSize = 9.2f
        }
        val metaPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(100, 116, 139)
            textSize = 8.2f
        }
        val accentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(4, 120, 87)
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textSize = 8.5f
        }
        val cardBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(248, 250, 252)
            style = Paint.Style.FILL
        }
        val cardBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(203, 213, 225)
            style = Paint.Style.STROKE
            strokeWidth = 0.9f
        }

        val contentW = PAGE_WIDTH - MARGIN_H * 2f
        val dateFmt = SimpleDateFormat("d MMM yyyy, HH:mm", Locale.forLanguageTag("id-ID"))

        if (filtered.isEmpty()) {
            canvas.drawText("Belum ada catatan buku penghubung sesuai filter yang dipilih.", MARGIN_H, y + 18f, bodyPaint)
        } else {
            for (note in filtered) {
                val catLabel = LiaisonCategory.fromRaw(note.category).label
                val replies = repliesByNote[note.id].orEmpty()
                val acks = acksByNote[note.id].orEmpty()
                val ackCount = maxOf(note.ackCount, acks.count { it.acknowledged })
                val statusLabel = when {
                    note.studentId == "all_class" -> "Terkonfirmasi: $ackCount wali"
                    note.parentAck || acks.any { it.acknowledged } -> "Sudah Dikonfirmasi Wali"
                    else -> "Menunggu Konfirmasi"
                }

                val bodyLines = wrapText(note.content, bodyPaint, contentW - 22f).take(5)
                val replyPreviewLines = replies.takeLast(2).flatMap { r ->
                    wrapText("• ${r.senderName}: ${r.message}", metaPaint, contentW - 26f).take(2)
                }
                val checklistLine = if (note.checklistItems.isNotEmpty()) {
                    listOf("Perlengkapan: ${note.checklistItems.joinToString(", ")}")
                } else emptyList()
                val dueLine = note.dueDateKey.takeIf { it.isNotBlank() }?.let {
                    listOf("Tenggat: ${LiaisonFeatureHelpers.formatDueDateLabel(it)}")
                } ?: emptyList()

                val extraLinesCount = checklistLine.size + dueLine.size + replyPreviewLines.size
                val cardH = 48f + (bodyLines.size * 12.5f) + (extraLinesCount * 11.5f) + if (extraLinesCount > 0) 6f else 0f

                if (y + cardH > PAGE_HEIGHT - 54f) {
                    drawFooter(canvas, mergedSchool, pageNum)
                    doc.finishPage(page)
                    pageNum++
                    page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNum).create())
                    canvas = page.canvas
                    y = 38f
                }

                val rect = RectF(MARGIN_H, y, PAGE_WIDTH - MARGIN_H, y + cardH)
                canvas.drawRoundRect(rect, 10f, 10f, cardBgPaint)
                canvas.drawRoundRect(rect, 10f, 10f, cardBorderPaint)

                val createdText = note.createdAt?.let { dateFmt.format(Date(it)) } ?: "-"
                val topMeta = "[$catLabel]  •  Untuk: ${note.studentName}  •  $createdText"
                canvas.drawText(ellipsize(topMeta, metaPaint, contentW - 140f), MARGIN_H + 11f, y + 15f, metaPaint)
                canvas.drawText(ellipsize(statusLabel, accentPaint, 130f), PAGE_WIDTH - MARGIN_H - 135f, y + 15f, accentPaint)

                canvas.drawText(ellipsize(note.title, titlePaint, contentW - 22f), MARGIN_H + 11f, y + 31f, titlePaint)

                var lineY = y + 45f
                for (line in bodyLines) {
                    canvas.drawText(line, MARGIN_H + 11f, lineY, bodyPaint)
                    lineY += 12.5f
                }
                for (line in dueLine) {
                    canvas.drawText(ellipsize(line, accentPaint, contentW - 22f), MARGIN_H + 11f, lineY + 2f, accentPaint)
                    lineY += 11.5f
                }
                for (line in checklistLine) {
                    canvas.drawText(ellipsize(line, metaPaint, contentW - 22f), MARGIN_H + 11f, lineY + 2f, metaPaint)
                    lineY += 11.5f
                }
                for (line in replyPreviewLines) {
                    canvas.drawText(ellipsize(line, metaPaint, contentW - 26f), MARGIN_H + 14f, lineY + 2f, metaPaint)
                    lineY += 11.5f
                }
                y += cardH + 8f
            }
        }

        drawFooter(canvas, mergedSchool, pageNum)
        doc.finishPage(page)

        val scopeSlug = (selectedStudent?.name ?: className).lowercase()
            .replace(Regex("[^a-z0-9]+"), "_")
            .trim('_')
            .take(24)
            .ifBlank { "kelas" }
        val modeSlug = if (characterHighlightsOnly) "karakter" else "penghubung"
        val outFile = File(exportsDir(context), "rekap_${modeSlug}_$scopeSlug.pdf")
        FileOutputStream(outFile).use { doc.writeTo(it) }
        doc.close()
        outFile
    }

    private fun drawHeaderBanner(
        canvas: android.graphics.Canvas,
        school: SchoolTenant,
        heading: String,
        subHeading: String
    ): Float {
        val headerBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(4, 120, 87) }
        canvas.drawRoundRect(RectF(MARGIN_H, 28f, PAGE_WIDTH - MARGIN_H, 86f), 12f, 12f, headerBg)

        val schoolPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textSize = 13.5f
        }
        val addrPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(254, 243, 199)
            textSize = 8.8f
        }
        val headingPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(15, 23, 42)
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textSize = 12.5f
        }
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(100, 116, 139)
            textSize = 9.2f
        }

        val name = school.name.ifBlank { "PORTAL SEKOLAH INDONESIA" }.uppercase()
        val addr = listOf(school.address, school.city, school.province)
            .filter { it.isNotBlank() }
            .joinToString(", ")
            .ifBlank { "Kode Sekolah: ${school.schoolCode.ifBlank { "PORTAL" }}" }

        canvas.drawText(ellipsize(name, schoolPaint, PAGE_WIDTH - 2 * MARGIN_H - 28f), MARGIN_H + 14f, 52f, schoolPaint)
        canvas.drawText(ellipsize(addr, addrPaint, PAGE_WIDTH - 2 * MARGIN_H - 28f), MARGIN_H + 14f, 69f, addrPaint)

        canvas.drawText(heading, MARGIN_H, 108f, headingPaint)
        canvas.drawText(ellipsize(subHeading, subPaint, PAGE_WIDTH - 2 * MARGIN_H), MARGIN_H, 123f, subPaint)

        val linePaint = Paint().apply {
            color = Color.rgb(217, 119, 6)
            strokeWidth = 2f
        }
        canvas.drawLine(MARGIN_H, 132f, PAGE_WIDTH - MARGIN_H, 132f, linePaint)
        return 146f
    }

    private fun drawFooter(canvas: android.graphics.Canvas, school: SchoolTenant, pageNum: Int) {
        val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(100, 116, 139)
            textSize = 8.2f
        }
        val today = SimpleDateFormat("d MMMM yyyy", Locale.forLanguageTag("id-ID")).format(Date())
        canvas.drawText(
            "Halaman $pageNum  •  ${school.name.ifBlank { "Portal Sekolah" }}  •  Dicetak $today",
            MARGIN_H,
            PAGE_HEIGHT - 22f,
            footerPaint
        )
    }

    private fun wrapText(text: String, paint: Paint, maxWidth: Float): List<String> {
        val result = mutableListOf<String>()
        text.split('\n').forEach { paragraph ->
            val words = paragraph.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
            if (words.isEmpty()) {
                result.add("")
            } else {
                var line = StringBuilder()
                for (w in words) {
                    val candidate = if (line.isEmpty()) w else "$line $w"
                    if (paint.measureText(candidate) <= maxWidth) {
                        line = StringBuilder(candidate)
                    } else {
                        if (line.isNotEmpty()) result.add(line.toString())
                        line = StringBuilder(w)
                    }
                }
                if (line.isNotEmpty()) result.add(line.toString())
            }
        }
        return result
    }

    private fun ellipsize(text: String, paint: Paint, maxWidth: Float): String {
        if (maxWidth <= 4f || paint.measureText(text) <= maxWidth) return text
        var end = text.length
        while (end > 1 && paint.measureText(text.substring(0, end) + "...") > maxWidth) {
            end--
        }
        return text.substring(0, end).trimEnd() + "..."
    }
}
