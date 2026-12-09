package com.example.data.news

import android.content.Context
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import com.example.data.export.SchoolLetterheadStore
import com.example.data.model.NewsGalleryCategory
import com.example.data.model.NewsGalleryPost
import com.example.data.model.NewsPublishStatus
import com.example.data.model.SchoolTenant
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object NewsBulletinPdfHelper {

    private const val PAGE_WIDTH = 595
    private const val PAGE_HEIGHT = 842
    private const val MARGIN_H = 36f

    private fun exportsDir(context: Context): File {
        val dir = File(context.cacheDir, "exports")
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    fun generateMonthlyBulletinPdf(
        context: Context,
        school: SchoolTenant,
        editionLabel: String,
        posts: List<NewsGalleryPost>
    ): Result<File> = runCatching {
        val mergedSchool = SchoolLetterheadStore.mergeWithLocal(context, school)
        val published = posts.filter { it.status == NewsPublishStatus.PUBLISHED }
        val doc = PdfDocument()
        var pageNum = 1
        var page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNum).create())
        var canvas = page.canvas
        var y = drawKopSurat(canvas, mergedSchool, "BULETIN BERITA & GALERI SEKOLAH", "Edisi: $editionLabel • ${published.size} Publikasi")

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(6, 95, 70)
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textSize = 11.5f
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(30, 41, 59)
            textSize = 9.5f
        }
        val metaPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(100, 116, 139)
            textSize = 8.5f
        }
        val cardBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(253, 252, 251)
            style = Paint.Style.FILL
        }
        val cardBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(226, 232, 240)
            style = Paint.Style.STROKE
            strokeWidth = 1f
        }

        val itemsToPrint = published.take(18)
        if (itemsToPrint.isEmpty()) {
            canvas.drawText("Belum ada publikasi pada edisi $editionLabel.", MARGIN_H, y + 18f, bodyPaint)
        } else {
            val contentW = PAGE_WIDTH - 2 * MARGIN_H
            for (post in itemsToPrint) {
                val wrappedBody = wrapText(post.body.ifBlank { post.summary }, bodyPaint, contentW - 24f).take(4)
                val cardH = 44f + wrappedBody.size * 13f
                if (y + cardH > PAGE_HEIGHT - 56f) {
                    doc.finishPage(page)
                    pageNum++
                    page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNum).create())
                    canvas = page.canvas
                    y = 42f
                }

                val rect = RectF(MARGIN_H, y, PAGE_WIDTH - MARGIN_H, y + cardH)
                canvas.drawRoundRect(rect, 10f, 10f, cardBgPaint)
                canvas.drawRoundRect(rect, 10f, 10f, cardBorderPaint)

                val catTag = "[${post.category.shortLabel.uppercase()}] ${post.targetClass}"
                canvas.drawText(catTag, MARGIN_H + 12f, y + 16f, metaPaint)
                canvas.drawText(ellipsize(post.title, titlePaint, contentW - 24f), MARGIN_H + 12f, y + 31f, titlePaint)

                var lineY = y + 45f
                for (line in wrappedBody) {
                    canvas.drawText(line, MARGIN_H + 12f, lineY, bodyPaint)
                    lineY += 13f
                }
                y += cardH + 8f
            }
        }

        drawFooterNote(canvas, mergedSchool)
        doc.finishPage(page)

        val slug = editionLabel.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_').ifBlank { "edisi" }
        val outFile = File(exportsDir(context), "buletin_sekolah_$slug.pdf")
        FileOutputStream(outFile).use { doc.writeTo(it) }
        doc.close()
        outFile
    }

    fun generateSinglePostPosterPdf(
        context: Context,
        school: SchoolTenant,
        post: NewsGalleryPost
    ): Result<File> = runCatching {
        val mergedSchool = SchoolLetterheadStore.mergeWithLocal(context, school)
        val doc = PdfDocument()
        val page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, 1).create())
        val canvas = page.canvas

        var y = drawKopSurat(
            canvas,
            mergedSchool,
            post.category.title.uppercase(),
            "Sasaran: ${post.targetClass} • T.A. ${post.academicYear}"
        )

        val headlinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(6, 78, 59)
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textSize = 16f
        }
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(180, 83, 9)
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textSize = 10.5f
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(30, 41, 59)
            textSize = 11f
        }
        val contentW = PAGE_WIDTH - 2 * MARGIN_H

        for (line in wrapText(post.title, headlinePaint, contentW)) {
            canvas.drawText(line, MARGIN_H, y + 14f, headlinePaint)
            y += 20f
        }
        y += 4f
        if (post.summary.isNotBlank()) {
            canvas.drawText(ellipsize(post.summary, subPaint, contentW), MARGIN_H, y + 10f, subPaint)
            y += 18f
        }
        if (post.studentCreatorName.isNotBlank()) {
            canvas.drawText("Peraih / Kreator: ${post.studentCreatorName}", MARGIN_H, y + 10f, subPaint)
            y += 16f
        }
        if (post.achievementLevel.isNotBlank()) {
            canvas.drawText("Tingkat Prestasi: ${post.achievementLevel}", MARGIN_H, y + 10f, subPaint)
            y += 16f
        }
        y += 6f

        for (paraLine in wrapText(post.body, bodyPaint, contentW)) {
            if (y > PAGE_HEIGHT - 80f) break
            canvas.drawText(paraLine, MARGIN_H, y + 12f, bodyPaint)
            y += 16f
        }

        val dateFmt = SimpleDateFormat("d MMMM yyyy, HH:mm", Locale.forLanguageTag("id-ID")).format(Date(post.createdAt))
        val metaPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(100, 116, 139)
            textSize = 9f
        }
        canvas.drawText("Diterbitkan oleh: ${post.authorName.ifBlank { "Tim Sekolah" }} (${post.authorRole}) • $dateFmt", MARGIN_H, y + 22f, metaPaint)

        drawFooterNote(canvas, mergedSchool)
        doc.finishPage(page)

        val slug = post.title.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_').take(24).ifBlank { "poster" }
        val outFile = File(exportsDir(context), "poster_${slug}.pdf")
        FileOutputStream(outFile).use { doc.writeTo(it) }
        doc.close()
        outFile
    }

    private fun drawKopSurat(
        canvas: android.graphics.Canvas,
        school: SchoolTenant,
        heading: String,
        subHeading: String
    ): Float {
        val headerBg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(4, 120, 87)
        }
        canvas.drawRoundRect(RectF(MARGIN_H, 28f, PAGE_WIDTH - MARGIN_H, 92f), 12f, 12f, headerBg)

        val schoolPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textSize = 14f
        }
        val addrPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(254, 243, 199)
            textSize = 9f
        }
        val headingPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(15, 23, 42)
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textSize = 13f
        }
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(100, 116, 139)
            textSize = 9.5f
        }

        val name = school.name.ifBlank { "PORTAL SEKOLAH INDONESIA" }.uppercase()
        val addr = listOf(school.address, school.city, school.province)
            .filter { it.isNotBlank() }
            .joinToString(", ")
            .ifBlank { "Kode Multi-Tenant: ${school.schoolCode}" }

        canvas.drawText(ellipsize(name, schoolPaint, PAGE_WIDTH - 2 * MARGIN_H - 28f), MARGIN_H + 14f, 54f, schoolPaint)
        canvas.drawText(ellipsize(addr, addrPaint, PAGE_WIDTH - 2 * MARGIN_H - 28f), MARGIN_H + 14f, 72f, addrPaint)

        canvas.drawText(heading, MARGIN_H, 114f, headingPaint)
        canvas.drawText(subHeading, MARGIN_H, 129f, subPaint)

        val linePaint = Paint().apply {
            color = Color.rgb(217, 119, 6)
            strokeWidth = 2f
        }
        canvas.drawLine(MARGIN_H, 138f, PAGE_WIDTH - MARGIN_H, 138f, linePaint)
        return 154f
    }

    private fun drawFooterNote(canvas: android.graphics.Canvas, school: SchoolTenant) {
        val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(100, 116, 139)
            textSize = 8.5f
        }
        val today = SimpleDateFormat("d MMMM yyyy", Locale.forLanguageTag("id-ID")).format(Date())
        canvas.drawText(
            "Dicetak dari Portal Sekolah • ${school.name.ifBlank { "Sekolah" }} • $today",
            MARGIN_H,
            PAGE_HEIGHT - 24f,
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
        if (paint.measureText(text) <= maxWidth) return text
        var end = text.length
        while (end > 1 && paint.measureText(text.substring(0, end) + "...") > maxWidth) {
            end--
        }
        return text.substring(0, end).trimEnd() + "..."
    }
}
