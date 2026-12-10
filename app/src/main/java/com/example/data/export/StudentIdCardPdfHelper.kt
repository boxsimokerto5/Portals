package com.example.data.export

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import com.example.data.attendance.StudentQrHelper
import com.example.data.model.SchoolTenant
import com.example.data.model.Student
import com.example.data.model.StudentBiodataHelper
import com.example.data.model.StudentCardCodeMode
import com.example.data.model.StudentCardLevelTheme
import com.example.data.model.StudentCardOrientation
import com.example.data.model.StudentCardPrintConfig
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class StudentCardPalette(
    val theme: StudentCardLevelTheme,
    val headerStart: Int,
    val headerEnd: Int,
    val accentColor: Int,
    val bodyBg: Int,
    val badgeBg: Int,
    val badgeText: Int,
    val borderColor: Int,
    val footerBg: Int,
    val levelTag: String
)

object StudentIdCardPdfHelper {

    private const val PAGE_WIDTH = 595
    private const val PAGE_HEIGHT = 842
    private const val MARGIN_H = 26f
    private const val MARGIN_TOP = 24f

    fun paletteFor(theme: StudentCardLevelTheme): StudentCardPalette = when (theme) {
        StudentCardLevelTheme.TK -> StudentCardPalette(
            theme = StudentCardLevelTheme.TK,
            headerStart = Color.rgb(2, 132, 199),   // Sky Blue
            headerEnd = Color.rgb(13, 148, 136),    // Cheerful Mint
            accentColor = Color.rgb(245, 158, 11),  // Sunny Amber
            bodyBg = Color.rgb(248, 253, 255),
            badgeBg = Color.rgb(254, 243, 199),
            badgeText = Color.rgb(146, 64, 14),
            borderColor = Color.rgb(125, 211, 252),
            footerBg = Color.rgb(224, 242, 254),
            levelTag = "TK / PAUD"
        )
        StudentCardLevelTheme.SMP -> StudentCardPalette(
            theme = StudentCardLevelTheme.SMP,
            headerStart = Color.rgb(30, 58, 138),   // Royal Navy
            headerEnd = Color.rgb(37, 99, 235),     // Bright Cobalt
            accentColor = Color.rgb(56, 189, 248),  // Sky Accent
            bodyBg = Color.rgb(248, 250, 252),
            badgeBg = Color.rgb(219, 234, 254),
            badgeText = Color.rgb(30, 58, 138),
            borderColor = Color.rgb(147, 197, 253),
            footerBg = Color.rgb(239, 246, 255),
            levelTag = "SMP / MTs"
        )
        StudentCardLevelTheme.SMA -> StudentCardPalette(
            theme = StudentCardLevelTheme.SMA,
            headerStart = Color.rgb(15, 23, 42),    // Deep Charcoal Slate
            headerEnd = Color.rgb(30, 41, 59),      // Slate 800
            accentColor = Color.rgb(14, 165, 233),  // Modern Cyan
            bodyBg = Color.rgb(255, 255, 255),
            badgeBg = Color.rgb(224, 242, 254),
            badgeText = Color.rgb(3, 105, 161),
            borderColor = Color.rgb(148, 163, 184),
            footerBg = Color.rgb(241, 245, 249),
            levelTag = "SMA / SMK"
        )
        else -> StudentCardPalette(
            theme = StudentCardLevelTheme.SD,
            headerStart = Color.rgb(153, 27, 27),   // Classic Maroon SD
            headerEnd = Color.rgb(220, 38, 38),     // Crimson Red
            accentColor = Color.rgb(245, 158, 11),  // Gold Accent
            bodyBg = Color.rgb(255, 255, 255),
            badgeBg = Color.rgb(254, 226, 226),
            badgeText = Color.rgb(153, 27, 27),
            borderColor = Color.rgb(252, 165, 165),
            footerBg = Color.rgb(254, 242, 242),
            levelTag = "SD / MI"
        )
    }

    fun generateStudentIdCardsPdf(
        context: Context,
        school: SchoolTenant,
        scopeLabel: String,
        students: List<Student>,
        config: StudentCardPrintConfig
    ): Result<File> = runCatching {
        require(students.isNotEmpty()) { "Pilih minimal 1 siswa untuk mencetak kartu." }

        val logoBitmap = SchoolLetterheadStore.decodeLogoBitmap(school.logoBase64)
        val photoCache = mutableMapOf<String, Bitmap?>()
        val doc = PdfDocument()

        val isLandscape = config.orientation == StudentCardOrientation.LANDSCAPE
        val cols = if (isLandscape) 2 else 3
        val rows = if (isLandscape) 4 else 3
        val perPage = cols * rows
        val gap = if (isLandscape) 12f else 10f
        val gridTop = MARGIN_TOP + 46f
        val gridBottom = PAGE_HEIGHT - 28f
        val availW = PAGE_WIDTH - (MARGIN_H * 2f)
        val availH = gridBottom - gridTop

        // CR80 proportion: 85.6 x 54 mm (~1.585)
        val rawColW = (availW - gap * (cols - 1)) / cols
        val rawRowH = (availH - gap * (rows - 1)) / rows
        val cardW: Float
        val cardH: Float
        if (isLandscape) {
            val targetRatio = 85.6f / 54f
            if (rawColW / rawRowH > targetRatio) {
                cardH = rawRowH
                cardW = (cardH * targetRatio).coerceAtMost(rawColW)
            } else {
                cardW = rawColW
                cardH = (cardW / targetRatio).coerceAtMost(rawRowH)
            }
        } else {
            val targetRatio = 54f / 85.6f
            if (rawColW / rawRowH > targetRatio) {
                cardH = rawRowH
                cardW = (cardH * targetRatio).coerceAtMost(rawColW)
            } else {
                cardW = rawColW
                cardH = (cardW / targetRatio).coerceAtMost(rawRowH)
            }
        }
        val gridStartX = MARGIN_H + ((availW - (cols * cardW + (cols - 1) * gap)) / 2f).coerceAtLeast(0f)

        val chunks = students.chunked(perPage)
        var pageNum = 0

        try {
            students.forEach { st ->
                if (!photoCache.containsKey(st.id)) {
                    photoCache[st.id] = fetchStudentPhotoBitmap(st)
                }
            }

            chunks.forEachIndexed { chunkIdx, pageStudents ->
                // 1. Front Page
                pageNum++
                val frontPage = doc.startPage(
                    PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNum).create()
                )
                drawSheetHeader(
                    canvas = frontPage.canvas,
                    school = school,
                    logoBitmap = logoBitmap,
                    title = "KARTU IDENTITAS SISWA • ${scopeLabel.uppercase(Locale.forLanguageTag("id-ID"))}",
                    subtitle = "${school.name} • Sisi Depan • Gunting mengikuti garis putus-putus"
                )
                pageStudents.forEachIndexed { idx, student ->
                    val col = idx % cols
                    val row = idx / cols
                    val left = gridStartX + col * (cardW + gap)
                    val top = gridTop + row * (cardH + gap)
                    val rect = RectF(left, top, left + cardW, top + cardH)
                    val resolvedTheme = StudentCardLevelTheme.resolve(
                        overrideTheme = config.themeOverride,
                        studentJenjang = student.jenjang,
                        studentClassName = student.className,
                        schoolName = school.name
                    )
                    drawFrontCard(
                        canvas = frontPage.canvas,
                        rect = rect,
                        school = school,
                        student = student,
                        logoBitmap = logoBitmap,
                        photoBitmap = photoCache[student.id],
                        palette = paletteFor(resolvedTheme),
                        config = config
                    )
                }
                drawSheetFooter(
                    canvas = frontPage.canvas,
                    text = "Lembar ${chunkIdx + 1}/${chunks.size} (Depan) • ${students.size} Kartu Siswa • ${todayLongId()}"
                )
                doc.finishPage(frontPage)

                // 2. Optional Back Page (horizontally mirrored for clean duplex printing)
                if (config.includeBackSide) {
                    pageNum++
                    val backPage = doc.startPage(
                        PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNum).create()
                    )
                    drawSheetHeader(
                        canvas = backPage.canvas,
                        school = school,
                        logoBitmap = logoBitmap,
                        title = "KARTU IDENTITAS SISWA (SISI BELAKANG) • ${scopeLabel.uppercase(Locale.forLanguageTag("id-ID"))}",
                        subtitle = "${school.name} • Cetak bolak-balik (duplex) sejajar dengan halaman depan"
                    )
                    pageStudents.forEachIndexed { idx, student ->
                        val frontCol = idx % cols
                        val mirroredCol = (cols - 1) - frontCol
                        val row = idx / cols
                        val left = gridStartX + mirroredCol * (cardW + gap)
                        val top = gridTop + row * (cardH + gap)
                        val rect = RectF(left, top, left + cardW, top + cardH)
                        val resolvedTheme = StudentCardLevelTheme.resolve(
                            overrideTheme = config.themeOverride,
                            studentJenjang = student.jenjang,
                            studentClassName = student.className,
                            schoolName = school.name
                        )
                        drawBackCard(
                            canvas = backPage.canvas,
                            rect = rect,
                            school = school,
                            student = student,
                            logoBitmap = logoBitmap,
                            palette = paletteFor(resolvedTheme),
                            config = config
                        )
                    }
                    drawSheetFooter(
                        canvas = backPage.canvas,
                        text = "Lembar ${chunkIdx + 1}/${chunks.size} (Belakang) • ${students.size} Kartu Siswa • ${todayLongId()}"
                    )
                    doc.finishPage(backPage)
                }
            }

            val slug = scopeLabel.lowercase(Locale.US)
                .replace(Regex("[^a-z0-9]+"), "_")
                .trim('_')
                .ifBlank { "kelas" }
            val outDir = File(context.cacheDir, "portal_exports").apply { mkdirs() }
            val outFile = File(outDir, "kartu_siswa_${slug}_${config.orientation.name.lowercase(Locale.US)}.pdf")
            FileOutputStream(outFile).use { out -> doc.writeTo(out) }
            outFile
        } finally {
            doc.close()
            logoBitmap?.recycle()
            photoCache.values.forEach { it?.recycle() }
        }
    }

    private fun drawSheetHeader(
        canvas: Canvas,
        school: SchoolTenant,
        logoBitmap: Bitmap?,
        title: String,
        subtitle: String
    ) {
        val logoBox = RectF(MARGIN_H, MARGIN_TOP, MARGIN_H + 32f, MARGIN_TOP + 32f)
        if (logoBitmap != null) {
            drawAspectFitBitmap(canvas, logoBitmap, logoBox)
        } else {
            drawDefaultCrest(canvas, school.name, logoBox, Color.rgb(6, 78, 59), Color.rgb(209, 250, 229))
        }
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(15, 23, 42)
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textSize = 11.2f
        }
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(71, 85, 105)
            textSize = 8.2f
        }
        val textX = MARGIN_H + 40f
        val maxW = PAGE_WIDTH - MARGIN_H - textX
        canvas.drawText(ellipsize(title, titlePaint, maxW), textX, MARGIN_TOP + 12f, titlePaint)
        canvas.drawText(ellipsize(subtitle, subPaint, maxW), textX, MARGIN_TOP + 25f, subPaint)

        val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(203, 213, 225)
            strokeWidth = 1f
        }
        canvas.drawLine(MARGIN_H, MARGIN_TOP + 38f, PAGE_WIDTH - MARGIN_H, MARGIN_TOP + 38f, linePaint)
    }

    private fun drawSheetFooter(canvas: Canvas, text: String) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(100, 116, 139)
            textSize = 7.8f
        }
        canvas.drawText(text, MARGIN_H, PAGE_HEIGHT - 12f, p)
    }

    private fun drawFrontCard(
        canvas: Canvas,
        rect: RectF,
        school: SchoolTenant,
        student: Student,
        logoBitmap: Bitmap?,
        photoBitmap: Bitmap?,
        palette: StudentCardPalette,
        config: StudentCardPrintConfig
    ) {
        drawCardShell(canvas, rect, palette)

        val isLandscape = config.orientation == StudentCardOrientation.LANDSCAPE
        val hdrH = if (isLandscape) 33f else 38f

        // Header gradient banner clipped to top rounded corners
        canvas.save()
        val hdrClip = Path().apply {
            addRoundRect(RectF(rect.left, rect.top, rect.right, rect.top + hdrH + 10f), 8f, 8f, Path.Direction.CW)
        }
        canvas.clipPath(hdrClip)
        val hdrPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                rect.left, rect.top, rect.right, rect.top + hdrH,
                palette.headerStart, palette.headerEnd, Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(rect.left, rect.top, rect.right, rect.top + hdrH, hdrPaint)
        // Accent bottom strip on header
        val stripPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = palette.accentColor }
        canvas.drawRect(rect.left, rect.top + hdrH - 2.4f, rect.right, rect.top + hdrH, stripPaint)
        canvas.restore()

        // School logo inside crisp white circle/rounded square
        val logoSize = if (isLandscape) 22f else 24f
        val logoLeft = rect.left + 7f
        val logoTop = rect.top + (hdrH - 2.4f - logoSize) / 2f
        val logoFrame = RectF(logoLeft, logoTop, logoLeft + logoSize, logoTop + logoSize)
        canvas.drawRoundRect(
            logoFrame, 5f, 5f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
        )
        val innerLogo = RectF(logoFrame.left + 1.8f, logoFrame.top + 1.8f, logoFrame.right - 1.8f, logoFrame.bottom - 1.8f)
        if (logoBitmap != null) {
            drawAspectFitBitmap(canvas, logoBitmap, innerLogo)
        } else {
            drawDefaultCrest(canvas, school.name, innerLogo, palette.headerStart, palette.badgeBg)
        }

        // School Name & Card Title
        val hdrTextX = logoFrame.right + 6f
        val hdrMaxW = (rect.right - 7f) - hdrTextX
        val schoolPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textSize = if (isLandscape) 7.4f else 6.8f
        }
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(235, 255, 255, 255)
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textSize = if (isLandscape) 5.8f else 5.4f
        }
        val schoolLabel = school.name.ifBlank { "Portal Sekolah" }.uppercase(Locale.forLanguageTag("id-ID"))
        val subLine = buildString {
            append(palette.theme.cardTitle)
            if (school.npsn.isNotBlank()) append(" • NPSN ${school.npsn}")
        }
        canvas.drawText(ellipsize(schoolLabel, schoolPaint, hdrMaxW), hdrTextX, rect.top + 13.5f, schoolPaint)
        canvas.drawText(ellipsize(subLine, titlePaint, hdrMaxW), hdrTextX, rect.top + 23.5f, titlePaint)

        if (isLandscape) {
            drawFrontLandscapeBody(canvas, rect, hdrH, student, photoBitmap, school, palette, config)
        } else {
            drawFrontPortraitBody(canvas, rect, hdrH, student, photoBitmap, school, palette, config)
        }
    }

    private fun drawFrontLandscapeBody(
        canvas: Canvas,
        rect: RectF,
        hdrH: Float,
        student: Student,
        photoBitmap: Bitmap?,
        school: SchoolTenant,
        palette: StudentCardPalette,
        config: StudentCardPrintConfig
    ) {
        val bodyTop = rect.top + hdrH + 5f
        val footerH = 34f
        val footerTop = rect.bottom - footerH

        // Footer strip for Barcode / QR
        canvas.save()
        val fClip = Path().apply {
            addRoundRect(RectF(rect.left, footerTop - 8f, rect.right, rect.bottom), 8f, 8f, Path.Direction.CW)
        }
        canvas.clipPath(fClip)
        canvas.drawRect(rect.left, footerTop, rect.right, rect.bottom, Paint().apply { color = palette.footerBg })
        canvas.restore()

        // Photo Box (left side)
        val photoW = 41f
        val photoH = 51f
        val photoLeft = rect.left + 8f
        val photoTop = bodyTop + 1f
        val photoRect = RectF(photoLeft, photoTop, photoLeft + photoW, photoTop + photoH)
        drawStudentPhotoFrame(canvas, photoRect, student, photoBitmap, palette)

        // Class Pill below photo
        val classLabel = student.className.ifBlank { palette.levelTag }
        val classPill = RectF(photoLeft, photoRect.bottom + 4f, photoLeft + photoW, photoRect.bottom + 15.5f)
        canvas.drawRoundRect(classPill, 4f, 4f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = palette.badgeBg })
        val pillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.badgeText
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textSize = 5.6f
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(
            ellipsize(classLabel, pillPaint, classPill.width() - 4f),
            classPill.centerX(),
            classPill.top + 8f,
            pillPaint
        )

        // Student Biodata (right of photo)
        val infoX = photoRect.right + 8f
        val infoMaxW = (rect.right - 8f) - infoX
        val namePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(15, 23, 42)
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textSize = 8.4f
        }
        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(71, 85, 105)
            textSize = 6.2f
        }
        val monoPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.headerStart
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            textSize = 6.5f
        }

        var ty = bodyTop + 10f
        canvas.drawText(ellipsize(student.name, namePaint, infoMaxW), infoX, ty, namePaint)
        ty += 10.5f

        val nisText = buildString {
            append("NIS: ${student.nis.ifBlank { "-" }}")
            if (student.nisn.isNotBlank()) append(" • NISN: ${student.nisn}")
        }
        canvas.drawText(ellipsize(nisText, monoPaint, infoMaxW), infoX, ty, monoPaint)
        ty += 9.5f

        val ttl = StudentBiodataHelper.formatBirthPlaceAndDate(student.birthPlace, student.birthDate)
        if (ttl != "-") {
            canvas.drawText(ellipsize("TTL: $ttl", labelPaint, infoMaxW), infoX, ty, labelPaint)
            ty += 8.8f
        }

        if (palette.theme == StudentCardLevelTheme.TK) {
            val waliText = "Wali: ${student.parentName.ifBlank { "-" }}"
            canvas.drawText(ellipsize(waliText, labelPaint, infoMaxW), infoX, ty, labelPaint)
            ty += 8.8f
            val addrShort = student.address.ifBlank { student.district }
            if (addrShort.isNotBlank()) {
                canvas.drawText(ellipsize("Alamat: $addrShort", labelPaint, infoMaxW), infoX, ty, labelPaint)
            }
        } else {
            val gender = StudentBiodataHelper.formatGenderPill(student.gender).takeIf { it.isNotBlank() }
            val tahunLabel = listOfNotNull(
                gender,
                "TA ${config.academicYear}".takeIf { config.academicYear.isNotBlank() }
            ).joinToString(" • ")
            canvas.drawText(ellipsize(tahunLabel, labelPaint, infoMaxW), infoX, ty, labelPaint)
            ty += 8.8f
            val validLine = "Berlaku: ${config.validUntilLabel.ifBlank { "Selama Aktif" }}"
            canvas.drawText(ellipsize(validLine, labelPaint, infoMaxW), infoX, ty, labelPaint)
        }

        // Barcode / QR in Footer Zone
        drawCodeStrip(
            canvas = canvas,
            zone = RectF(rect.left + 7f, footerTop + 3f, rect.right - 7f, rect.bottom - 3f),
            school = school,
            student = student,
            palette = palette,
            config = config,
            isLandscape = true
        )
    }

    private fun drawFrontPortraitBody(
        canvas: Canvas,
        rect: RectF,
        hdrH: Float,
        student: Student,
        photoBitmap: Bitmap?,
        school: SchoolTenant,
        palette: StudentCardPalette,
        config: StudentCardPrintConfig
    ) {
        val bodyTop = rect.top + hdrH + 6f
        val footerH = 44f
        val footerTop = rect.bottom - footerH

        canvas.save()
        val fClip = Path().apply {
            addRoundRect(RectF(rect.left, footerTop - 8f, rect.right, rect.bottom), 8f, 8f, Path.Direction.CW)
        }
        canvas.clipPath(fClip)
        canvas.drawRect(rect.left, footerTop, rect.right, rect.bottom, Paint().apply { color = palette.footerBg })
        canvas.restore()

        // Centered Photo
        val photoW = 46f
        val photoH = 56f
        val photoLeft = rect.centerX() - photoW / 2f
        val photoRect = RectF(photoLeft, bodyTop, photoLeft + photoW, bodyTop + photoH)
        drawStudentPhotoFrame(canvas, photoRect, student, photoBitmap, palette)

        // Centered Student Name + Class Pill + Meta
        val maxW = rect.width() - 14f
        val namePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(15, 23, 42)
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textSize = 8.2f
            textAlign = Paint.Align.CENTER
        }
        val monoPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.headerStart
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            textSize = 6.2f
            textAlign = Paint.Align.CENTER
        }
        val metaPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(71, 85, 105)
            textSize = 6.0f
            textAlign = Paint.Align.CENTER
        }

        var ty = photoRect.bottom + 12f
        canvas.drawText(ellipsize(student.name, namePaint, maxW), rect.centerX(), ty, namePaint)
        ty += 4f

        val pillW = (maxW * 0.72f).coerceAtLeast(56f)
        val pillRect = RectF(rect.centerX() - pillW / 2f, ty, rect.centerX() + pillW / 2f, ty + 11.5f)
        canvas.drawRoundRect(pillRect, 5f, 5f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = palette.badgeBg })
        val pillText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.badgeText
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textSize = 5.6f
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(
            ellipsize("${palette.levelTag} • ${student.className.ifBlank { "-" }}", pillText, pillW - 6f),
            rect.centerX(),
            pillRect.top + 8f,
            pillText
        )
        ty = pillRect.bottom + 10f

        val idLine = buildString {
            append("NIS ${student.nis.ifBlank { "-" }}")
            if (student.nisn.isNotBlank()) append(" / ${student.nisn}")
        }
        canvas.drawText(ellipsize(idLine, monoPaint, maxW), rect.centerX(), ty, monoPaint)
        ty += 9f

        val secondLine = if (palette.theme == StudentCardLevelTheme.TK) {
            "Wali: ${student.parentName.ifBlank { "-" }}"
        } else {
            val ttl = StudentBiodataHelper.formatBirthPlaceAndDate(student.birthPlace, student.birthDate)
            if (ttl != "-") ttl else "TA ${config.academicYear}"
        }
        canvas.drawText(ellipsize(secondLine, metaPaint, maxW), rect.centerX(), ty, metaPaint)

        drawCodeStrip(
            canvas = canvas,
            zone = RectF(rect.left + 7f, footerTop + 3f, rect.right - 7f, rect.bottom - 3f),
            school = school,
            student = student,
            palette = palette,
            config = config,
            isLandscape = false
        )
    }

    private fun drawCodeStrip(
        canvas: Canvas,
        zone: RectF,
        school: SchoolTenant,
        student: Student,
        palette: StudentCardPalette,
        config: StudentCardPrintConfig,
        isLandscape: Boolean
    ) {
        val (barcodeToken, isNik) = StudentQrHelper.resolveBarcodeToken(student)
        val displayToken = if (config.maskNikDigits) {
            StudentQrHelper.maskNikForDisplay(barcodeToken, isNik)
        } else {
            barcodeToken
        }
        val tokenPrefix = if (isNik) "NIK" else if (student.nisn.isNotBlank()) "NISN" else "NIS"
        val captionPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(30, 41, 59)
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            textSize = if (isLandscape) 5.6f else 5.2f
            textAlign = Paint.Align.CENTER
        }

        when (config.codeMode) {
            StudentCardCodeMode.QR_ONLY -> {
                val qrSize = zone.height().coerceAtMost(28f)
                val qrRect = RectF(zone.left + 2f, zone.top, zone.left + 2f + qrSize, zone.top + qrSize)
                val qrBmp = StudentQrHelper.generateQrBitmap(
                    StudentQrHelper.buildQrPayload(school.schoolCode, student),
                    sizePx = 180,
                    darkColor = palette.headerStart
                )
                try {
                    canvas.drawBitmap(qrBmp, null, qrRect, null)
                } finally {
                    qrBmp.recycle()
                }
                val infoPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.rgb(15, 23, 42)
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                    textSize = 6.0f
                }
                val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.rgb(71, 85, 105)
                    textSize = 5.4f
                }
                val tx = qrRect.right + 7f
                val maxW = (zone.right - tx).coerceAtLeast(30f)
                canvas.drawText(ellipsize("Scan QR Absensi & Jemput", infoPaint, maxW), tx, zone.top + 10f, infoPaint)
                canvas.drawText(ellipsize("$tokenPrefix: $displayToken", subPaint, maxW), tx, zone.top + 20f, subPaint)
            }

            StudentCardCodeMode.BARCODE_NIK -> {
                val barH = (zone.height() - 8.5f).coerceAtLeast(14f)
                val barRect = RectF(zone.left, zone.top, zone.right, zone.top + barH)
                val barBmp = StudentQrHelper.generateBarcode128Bitmap(barcodeToken, widthPx = 560, heightPx = 110)
                try {
                    canvas.drawRoundRect(
                        RectF(barRect.left - 1f, barRect.top - 1f, barRect.right + 1f, barRect.bottom + 1f),
                        3f, 3f,
                        Paint().apply { color = Color.WHITE }
                    )
                    canvas.drawBitmap(barBmp, null, barRect, null)
                } finally {
                    barBmp.recycle()
                }
                canvas.drawText(
                    ellipsize("$tokenPrefix: $displayToken", captionPaint, zone.width()),
                    zone.centerX(),
                    zone.bottom - 1f,
                    captionPaint
                )
            }

            StudentCardCodeMode.DUAL_NIK_AND_QR -> {
                val qrSize = zone.height().coerceAtMost(if (isLandscape) 27f else 28f)
                val qrRect = RectF(zone.right - qrSize, zone.centerY() - qrSize / 2f, zone.right, zone.centerY() + qrSize / 2f)
                val barRight = qrRect.left - 5f
                val barH = (zone.height() - 8.5f).coerceAtLeast(14f)
                val barRect = RectF(zone.left, zone.top, barRight, zone.top + barH)

                val barBmp = StudentQrHelper.generateBarcode128Bitmap(barcodeToken, widthPx = 480, heightPx = 100)
                val qrBmp = StudentQrHelper.generateQrBitmap(
                    StudentQrHelper.buildQrPayload(school.schoolCode, student),
                    sizePx = 180,
                    darkColor = palette.headerStart
                )
                try {
                    canvas.drawRoundRect(barRect, 2.5f, 2.5f, Paint().apply { color = Color.WHITE })
                    canvas.drawBitmap(barBmp, null, barRect, null)
                    canvas.drawRoundRect(qrRect, 2.5f, 2.5f, Paint().apply { color = Color.WHITE })
                    canvas.drawBitmap(qrBmp, null, qrRect, null)
                } finally {
                    barBmp.recycle()
                    qrBmp.recycle()
                }
                canvas.drawText(
                    ellipsize("$tokenPrefix: $displayToken", captionPaint, barRect.width()),
                    barRect.centerX(),
                    zone.bottom - 1f,
                    captionPaint
                )
            }
        }
    }

    private fun drawBackCard(
        canvas: Canvas,
        rect: RectF,
        school: SchoolTenant,
        student: Student,
        logoBitmap: Bitmap?,
        palette: StudentCardPalette,
        config: StudentCardPrintConfig
    ) {
        drawCardShell(canvas, rect, palette)

        val isLandscape = config.orientation == StudentCardOrientation.LANDSCAPE
        val hdrH = 22f

        // Thin top band
        canvas.save()
        val hdrClip = Path().apply {
            addRoundRect(RectF(rect.left, rect.top, rect.right, rect.top + hdrH + 8f), 8f, 8f, Path.Direction.CW)
        }
        canvas.clipPath(hdrClip)
        canvas.drawRect(rect.left, rect.top, rect.right, rect.top + hdrH, Paint().apply { color = palette.headerStart })
        canvas.restore()

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textSize = 6.6f
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(
            ellipsize("TATA TERTIB & PENGESAHAN • ${palette.levelTag}", titlePaint, rect.width() - 16f),
            rect.centerX(),
            rect.top + 13.5f,
            titlePaint
        )

        val ruleTitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.headerStart
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textSize = 6.2f
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(51, 65, 85)
            textSize = if (isLandscape) 5.5f else 5.2f
        }
        val signPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(15, 23, 42)
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textSize = 5.8f
        }

        val x = rect.left + 9f
        val maxW = rect.width() - 18f
        var ty = rect.top + hdrH + 11f

        canvas.drawText("KETENTUAN PENGGUNAAN KARTU:", x, ty, ruleTitlePaint)
        ty += 8.5f

        val rules = if (palette.theme == StudentCardLevelTheme.TK) {
            listOf(
                "1. Harap dikenakan saat berangkat & pulang sekolah.",
                "2. Scan barcode/QR untuk absensi & verifikasi penjemput.",
                "3. Wali murid wajib dihubungi bila anak dalam kondisi darurat."
            )
        } else {
            listOf(
                "1. Kartu berlaku selama tercatat sebagai siswa aktif.",
                "2. Digunakan untuk scan presensi, perpustakaan & penjemputan.",
                "3. Dilarang memindahtangankan kartu kepada pihak lain."
            )
        }
        rules.forEach { line ->
            canvas.drawText(ellipsize(line, bodyPaint, maxW), x, ty, bodyPaint)
            ty += 8.2f
        }

        ty += 2f
        val schoolContact = listOfNotNull(
            school.address.takeIf { it.isNotBlank() },
            school.phone.takeIf { it.isNotBlank() }?.let { "Telp. $it" }
        ).joinToString(" • ").ifBlank { config.emergencyNote }
        canvas.drawText(ellipsize(schoolContact, bodyPaint, maxW), x, ty, bodyPaint)

        // Bottom signature + school crest watermark
        val signBaseY = rect.bottom - 10f
        if (logoBitmap != null) {
            drawAspectFitBitmap(canvas, logoBitmap, RectF(x, signBaseY - 22f, x + 20f, signBaseY - 2f))
        }
        val signX = rect.right - 9f
        val rightBodyPaint = Paint(bodyPaint).apply { textAlign = Paint.Align.RIGHT }
        val rightSignPaint = Paint(signPaint).apply { textAlign = Paint.Align.RIGHT }
        canvas.drawText("Mengetahui, Kepala Sekolah", signX, signBaseY - 24f, rightBodyPaint)
        val principal = school.principalName.ifBlank { "Kepala Sekolah" }
        canvas.drawText(ellipsize(principal, rightSignPaint, maxW * 0.6f), signX, signBaseY - 6f, rightSignPaint)
        if (school.principalNip.isNotBlank()) {
            canvas.drawText(
                ellipsize("NIP. ${school.principalNip}", rightBodyPaint, maxW * 0.6f),
                signX,
                rect.bottom - 3.5f,
                rightBodyPaint
            )
        }

        // Student mini ref at bottom left
        canvas.drawText(
            ellipsize("${student.name} (${student.nis.ifBlank { "-" }})", bodyPaint, maxW * 0.45f),
            x + (if (logoBitmap != null) 24f else 0f),
            rect.bottom - 4f,
            bodyPaint
        )
    }

    private fun drawCardShell(canvas: Canvas, rect: RectF, palette: StudentCardPalette) {
        val dashPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = Color.rgb(148, 163, 184)
            strokeWidth = 0.7f
            pathEffect = DashPathEffect(floatArrayOf(4f, 3f), 0f)
        }
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = palette.bodyBg
        }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = palette.borderColor
            strokeWidth = 1.1f
        }
        canvas.drawRoundRect(RectF(rect.left - 2.5f, rect.top - 2.5f, rect.right + 2.5f, rect.bottom + 2.5f), 8f, 8f, dashPaint)
        canvas.drawRoundRect(rect, 8f, 8f, bgPaint)
        canvas.drawRoundRect(rect, 8f, 8f, borderPaint)
    }

    private fun drawStudentPhotoFrame(
        canvas: Canvas,
        photoRect: RectF,
        student: Student,
        photoBitmap: Bitmap?,
        palette: StudentCardPalette
    ) {
        canvas.drawRoundRect(
            photoRect,
            5f,
            5f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = palette.badgeBg }
        )
        if (photoBitmap != null) {
            canvas.save()
            val clip = Path().apply { addRoundRect(photoRect, 5f, 5f, Path.Direction.CW) }
            canvas.clipPath(clip)
            drawCenterCropBitmap(canvas, photoBitmap, photoRect)
            canvas.restore()
        } else {
            val initials = student.name.split(" ")
                .filter { it.isNotBlank() }
                .take(2)
                .joinToString("") { it.first().uppercaseChar().toString() }
                .ifBlank { "S" }
            val initPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = palette.badgeText
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                textSize = 13f
                textAlign = Paint.Align.CENTER
            }
            canvas.drawText(initials, photoRect.centerX(), photoRect.centerY() + 4.5f, initPaint)
        }
        canvas.drawRoundRect(
            photoRect,
            5f,
            5f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                color = palette.borderColor
                strokeWidth = 1f
            }
        )
    }

    private fun fetchStudentPhotoBitmap(student: Student): Bitmap? {
        val urlString = StudentBiodataHelper.buildStudentPhotoUrl(student, thumb = "240x240") ?: return null
        return runCatching {
            val conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
                connectTimeout = 3500
                readTimeout = 4500
                instanceFollowRedirects = true
            }
            try {
                if (conn.responseCode in 200..299) {
                    conn.inputStream.use { stream -> BitmapFactory.decodeStream(stream) }
                } else null
            } finally {
                conn.disconnect()
            }
        }.getOrNull()
    }

    private fun drawAspectFitBitmap(canvas: Canvas, bitmap: Bitmap, target: RectF) {
        if (bitmap.width <= 0 || bitmap.height <= 0) return
        val scale = minOf(target.width() / bitmap.width.toFloat(), target.height() / bitmap.height.toFloat())
        val drawW = bitmap.width * scale
        val drawH = bitmap.height * scale
        val left = target.centerX() - drawW / 2f
        val top = target.centerY() - drawH / 2f
        canvas.drawBitmap(bitmap, Rect(0, 0, bitmap.width, bitmap.height), RectF(left, top, left + drawW, top + drawH), null)
    }

    private fun drawCenterCropBitmap(canvas: Canvas, bitmap: Bitmap, target: RectF) {
        if (bitmap.width <= 0 || bitmap.height <= 0) return
        val srcRatio = bitmap.width.toFloat() / bitmap.height.toFloat()
        val dstRatio = target.width() / target.height()
        val srcRect = if (srcRatio > dstRatio) {
            val newW = (bitmap.height * dstRatio).toInt().coerceAtLeast(1)
            val xOff = ((bitmap.width - newW) / 2).coerceAtLeast(0)
            Rect(xOff, 0, xOff + newW, bitmap.height)
        } else {
            val newH = (bitmap.width / dstRatio).toInt().coerceAtLeast(1)
            val yOff = ((bitmap.height - newH) / 2).coerceAtLeast(0)
            Rect(0, yOff, bitmap.width, yOff + newH)
        }
        canvas.drawBitmap(bitmap, srcRect, target, null)
    }

    private fun drawDefaultCrest(
        canvas: Canvas,
        schoolName: String,
        target: RectF,
        fgColor: Int,
        bgColor: Int
    ) {
        val initials = schoolName.split(" ")
            .filter { it.isNotBlank() }
            .take(2)
            .joinToString("") { it.first().uppercaseChar().toString() }
            .ifBlank { "PS" }
        canvas.drawRoundRect(target, 5f, 5f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = bgColor })
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = fgColor
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textSize = (target.height() * 0.44f).coerceIn(7f, 14f)
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(initials, target.centerX(), target.centerY() + (p.textSize * 0.35f), p)
    }

    private fun ellipsize(text: String, paint: Paint, maxWidth: Float): String {
        if (maxWidth <= 4f || paint.measureText(text) <= maxWidth) return text
        var end = text.length
        while (end > 1 && paint.measureText(text.substring(0, end) + "…") > maxWidth) {
            end--
        }
        return if (end <= 1) text.take(1) else text.substring(0, end) + "…"
    }

    private fun todayLongId(): String =
        SimpleDateFormat("dd MMM yyyy", Locale.forLanguageTag("id-ID")).format(Date())
}
