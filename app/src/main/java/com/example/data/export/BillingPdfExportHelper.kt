package com.example.data.export

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import com.example.data.billing.BillingFeatureHelpers
import com.example.data.model.BillingCategory
import com.example.data.model.BillingInvoice
import com.example.data.model.BillingPayment
import com.example.data.model.BillingPaymentMethod
import com.example.data.model.BillingStatus
import com.example.data.model.SchoolTenant
import com.example.data.model.Student
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object BillingPdfExportHelper {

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
        raw.trim().lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_').ifBlank { "tagihan" }

    private fun todayLongId(): String =
        SimpleDateFormat("d MMMM yyyy", Locale.forLanguageTag("id-ID")).format(Date())

    // =========================================================================
    // 1. CSV EXCEL RECAP
    // =========================================================================

    fun buildBillingRecapCsv(
        school: SchoolTenant,
        classFilter: String,
        invoices: List<BillingInvoice>,
        studentsById: Map<String, Student>
    ): String {
        fun q(raw: String): String = "\"${raw.replace("\"", "\"\"")}\""
        val sb = StringBuilder()
        sb.append("Rekap Tagihan & SPP;${q(school.name)};Kelas;${q(classFilter.ifBlank { "Semua Kelas" })};Tanggal;${q(todayLongId())}\n")
        sb.append("No;NIS;Nama Siswa;Kelas;Kategori;Nama Tagihan;Periode;Jatuh Tempo;Nominal (Rp);Potongan (Rp);Terbayar (Rp);Sisa Tunggakan (Rp);Status\n")
        invoices.forEachIndexed { idx, inv ->
            val st = studentsById[inv.studentId]
            val cat = BillingCategory.fromRaw(inv.category).label
            val status = BillingStatus.fromRaw(inv.status).label
            sb.append(
                listOf(
                    (idx + 1).toString(),
                    q(st?.nis ?: "-"),
                    q(inv.studentName),
                    q(st?.className ?: classFilter.ifBlank { "-" }),
                    q(cat),
                    q(inv.title),
                    q(BillingFeatureHelpers.formatPeriodLabel(inv.periodKey)),
                    q(BillingFeatureHelpers.formatDateIdShort(inv.dueDateKey)),
                    inv.amount.toString(),
                    inv.discountAmount.toString(),
                    inv.paidAmount.toString(),
                    inv.remainingAmount.toString(),
                    q(status)
                ).joinToString(";")
            ).append('\n')
        }
        val totNet = invoices.sumOf { it.netAmount }
        val totPaid = invoices.sumOf { it.paidAmount }
        val totRem = invoices.sumOf { it.remainingAmount }
        sb.append(
            listOf(
                "", "", q("TOTAL (${invoices.size} Tagihan)"), "", "", "", "", "",
                invoices.sumOf { it.amount }.toString(),
                invoices.sumOf { it.discountAmount }.toString(),
                totPaid.toString(),
                totRem.toString(),
                q("Netto: ${BillingFeatureHelpers.formatRupiahId(totNet)}")
            ).joinToString(";")
        )
        return sb.toString()
    }

    // =========================================================================
    // 2. OFFICIAL PAYMENT RECEIPT PDF (KUITANSI DIGITAL RESMI)
    // =========================================================================

    fun generatePaymentReceiptPdf(
        context: Context,
        school: SchoolTenant,
        student: Student?,
        invoice: BillingInvoice,
        payment: BillingPayment,
        receiverFallback: String = "Bendahara / Wali Kelas"
    ): Result<File> = runCatching {
        val mergedSchool = SchoolLetterheadStore.mergeWithLocal(context, school)
        val logoBitmap = SchoolLetterheadStore.decodeLogoBitmap(mergedSchool.logoBase64)
        val doc = PdfDocument()
        try {
            val pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, 1).create()
            val page = doc.startPage(pageInfo)
            val canvas = page.canvas

            var y = drawLetterhead(canvas, mergedSchool, logoBitmap) + 12f
            val contentW = PAGE_WIDTH - MARGIN_H * 2f

            val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(6, 95, 70)
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                textSize = 14f
                textAlign = Paint.Align.CENTER
            }
            val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(71, 85, 105)
                textSize = 9.5f
                textAlign = Paint.Align.CENTER
            }
            canvas.drawText("KUITANSI PEMBAYARAN RESMI SEKOLAH", PAGE_WIDTH / 2f, y + 14f, titlePaint)
            y += 26f
            val rcptNo = payment.receiptNumber.ifBlank { BillingFeatureHelpers.generateReceiptNumber() }
            canvas.drawText("Nomor Kuitansi: $rcptNo", PAGE_WIDTH / 2f, y + 8f, subPaint)
            y += 20f

            // Outer Receipt Card
            val cardTop = y
            val cardBottom = y + 360f
            val cardRect = RectF(MARGIN_H, cardTop, MARGIN_H + contentW, cardBottom)
            val cardBg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.FILL
                color = Color.rgb(250, 253, 251)
            }
            val cardBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 1.4f
                color = Color.rgb(16, 185, 129)
            }
            canvas.drawRoundRect(cardRect, 12f, 12f, cardBg)
            canvas.drawRoundRect(cardRect, 12f, 12f, cardBorder)

            val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(71, 85, 105)
                textSize = 9.5f
            }
            val valuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(15, 23, 42)
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                textSize = 10f
            }
            val linePaint = Paint().apply {
                color = Color.rgb(226, 232, 240)
                strokeWidth = 0.8f
            }

            var ry = cardTop + 26f
            val colX = MARGIN_H + 16f
            val valX = MARGIN_H + 160f

            val details = listOf(
                "Nama Siswa" to (student?.name ?: invoice.studentName),
                "NIS / Kelas" to "${student?.nis?.ifBlank { "-" } ?: "-"}  •  ${student?.className?.ifBlank { "-" } ?: "-"}",
                "Wali Murid / Penyetor" to payment.payerName.ifBlank { student?.parentName ?: "-" },
                "Jenis Tagihan" to BillingCategory.fromRaw(invoice.category).label,
                "Uraian Pembayaran" to invoice.title,
                "Metode Pembayaran" to BillingPaymentMethod.fromRaw(payment.method).label,
                "Tanggal Bayar" to BillingFeatureHelpers.formatDateIdShort(payment.paidAtKey.ifBlank { BillingFeatureHelpers.todayDateKey() }),
                "Total Tagihan Netto" to BillingFeatureHelpers.formatRupiahId(invoice.netAmount),
                "Sisa Setelah Bayar" to BillingFeatureHelpers.formatRupiahId(invoice.remainingAmount)
            )

            details.forEach { (k, v) ->
                canvas.drawText(k, colX, ry, labelPaint)
                canvas.drawText(":  ${ellipsize(v, valuePaint, contentW - 180f)}", valX, ry, valuePaint)
                canvas.drawLine(colX, ry + 7f, MARGIN_H + contentW - 16f, ry + 7f, linePaint)
                ry += 23f
            }

            // Nominal Highlight Box
            ry += 8f
            val amountBox = RectF(colX, ry, MARGIN_H + contentW - 16f, ry + 54f)
            val amountBg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.FILL
                color = Color.rgb(209, 250, 229)
            }
            canvas.drawRoundRect(amountBox, 10f, 10f, amountBg)

            val nomLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(6, 95, 70)
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                textSize = 9.5f
            }
            val nomValPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(4, 120, 87)
                typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                textSize = 18f
            }
            canvas.drawText("JUMLAH DIBAYARKAN:", colX + 14f, ry + 19f, nomLabelPaint)
            canvas.drawText(BillingFeatureHelpers.formatRupiahId(payment.amount), colX + 14f, ry + 42f, nomValPaint)

            // Status Stamp (LUNAS / ANGSURAN)
            val isLunas = invoice.remainingAmount <= 0L
            val stampText = if (isLunas) "LUNAS" else "ANGSURAN"
            val stampColor = if (isLunas) Color.rgb(4, 120, 87) else Color.rgb(180, 83, 9)
            val stampRect = RectF(MARGIN_H + contentW - 135f, ry + 11f, MARGIN_H + contentW - 28f, ry + 43f)
            val stampStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 2f
                color = stampColor
            }
            val stampTxtPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = stampColor
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                textSize = 12f
                textAlign = Paint.Align.CENTER
            }
            canvas.drawRoundRect(stampRect, 8f, 8f, stampStroke)
            canvas.drawText(stampText, stampRect.centerX(), stampRect.centerY() + 4.5f, stampTxtPaint)

            if (payment.notes.isNotBlank()) {
                canvas.drawText(
                    "Catatan: ${ellipsize(payment.notes, labelPaint, contentW - 32f)}",
                    colX,
                    cardBottom - 14f,
                    labelPaint
                )
            }

            // Signature Section
            val sigTopY = cardBottom + 28f
            val sigX = PAGE_WIDTH - MARGIN_H - 195f
            val normalSig = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(15, 23, 42)
                textSize = 9.5f
            }
            val boldSig = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(15, 23, 42)
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                textSize = 10f
            }
            val city = mergedSchool.city.trim().ifBlank { "Kota / Kabupaten" }
            canvas.drawText("$city, ${todayLongId()}", sigX, sigTopY, normalSig)
            canvas.drawText("Penerima / Verifikator,", sigX, sigTopY + 14f, normalSig)
            val verifierName = payment.verifiedBy.ifBlank { receiverFallback }
            canvas.drawText(ellipsize(verifierName, boldSig, 190f), sigX, sigTopY + 62f, boldSig)
            canvas.drawText("Kuitansi digital sah dihasilkan oleh Portal Sekolah", MARGIN_H, PAGE_HEIGHT - MARGIN_BOTTOM, labelPaint)

            doc.finishPage(page)
            val fileName = "kuitansi_${cleanSlug(rcptNo)}_${cleanSlug(student?.name ?: invoice.studentName)}.pdf"
            val file = File(exportsDir(context), fileName)
            FileOutputStream(file).use { out -> doc.writeTo(out) }
            file
        } finally {
            doc.close()
            logoBitmap?.recycle()
        }
    }

    // =========================================================================
    // 3. CLASS BILLING RECAP & ARREARS PDF
    // =========================================================================

    fun generateBillingRecapPdf(
        context: Context,
        school: SchoolTenant,
        classFilter: String,
        invoices: List<BillingInvoice>,
        studentsById: Map<String, Student>,
        onlyUnpaid: Boolean = false
    ): Result<File> = runCatching {
        val mergedSchool = SchoolLetterheadStore.mergeWithLocal(context, school)
        val logoBitmap = SchoolLetterheadStore.decodeLogoBitmap(mergedSchool.logoBase64)
        val filtered = if (onlyUnpaid) invoices.filter { !it.isPaidOrExempt } else invoices
        val doc = PdfDocument()
        try {
            val contentWidth = PAGE_WIDTH - MARGIN_H * 2f
            val cols = listOf(
                PdfTableColumn("No", 0.5f, Paint.Align.CENTER),
                PdfTableColumn("Nama Siswa", 2.2f, Paint.Align.LEFT),
                PdfTableColumn("Tagihan", 2.3f, Paint.Align.LEFT),
                PdfTableColumn("Netto", 1.25f, Paint.Align.RIGHT),
                PdfTableColumn("Terbayar", 1.25f, Paint.Align.RIGHT),
                PdfTableColumn("Sisa", 1.25f, Paint.Align.RIGHT),
                PdfTableColumn("Status", 1.15f, Paint.Align.CENTER)
            )
            val totalWeight = cols.sumOf { it.weight.toDouble() }.toFloat()
            val colWidths = cols.map { (it.weight / totalWeight) * contentWidth }

            val rows = filtered.mapIndexed { idx, inv ->
                val cls = studentsById[inv.studentId]?.className?.takeIf { it.isNotBlank() }?.let { " ($it)" }.orEmpty()
                listOf(
                    (idx + 1).toString(),
                    "${inv.studentName}$cls",
                    inv.title,
                    BillingFeatureHelpers.formatRupiahId(inv.netAmount),
                    BillingFeatureHelpers.formatRupiahId(inv.paidAmount),
                    BillingFeatureHelpers.formatRupiahId(inv.remainingAmount),
                    BillingStatus.fromRaw(inv.status).label
                )
            }

            val totNet = filtered.sumOf { it.netAmount }
            val totPaid = filtered.sumOf { it.paidAmount }
            val totRem = filtered.sumOf { it.remainingAmount }
            val allRows = rows + listOf(
                listOf(
                    "", "TOTAL (${filtered.size} Tagihan)", "",
                    BillingFeatureHelpers.formatRupiahId(totNet),
                    BillingFeatureHelpers.formatRupiahId(totPaid),
                    BillingFeatureHelpers.formatRupiahId(totRem),
                    ""
                )
            )

            val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(15, 23, 42)
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                textSize = 12f
                textAlign = Paint.Align.CENTER
            }
            val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(71, 85, 105)
                textSize = 9f
                textAlign = Paint.Align.CENTER
            }
            val hdrBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL; color = Color.rgb(6, 95, 70) }
            val hdrTxtPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD); textSize = 8f
            }
            val altBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL; color = Color.rgb(248, 250, 252) }
            val sumBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL; color = Color.rgb(236, 253, 245) }
            val borderPaint = Paint().apply { style = Paint.Style.STROKE; strokeWidth = 0.6f; color = Color.rgb(203, 213, 225) }
            val cellPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(15, 23, 42); textSize = 7.8f }
            val cellBoldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(6, 95, 70); typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD); textSize = 7.8f
            }
            val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(100, 116, 139); textSize = 8f }

            val rowH = 19f
            val hdrH = 22f
            val maxBottom = PAGE_HEIGHT - MARGIN_BOTTOM - 22f
            var pageNo = 0
            var cursor = 0

            fun newPage(): Pair<PdfDocument.Page, Float> {
                pageNo++
                val page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNo).create())
                var y = drawLetterhead(page.canvas, mergedSchool, logoBitmap) + 10f
                val reportTitle = if (onlyUnpaid) "DAFTAR TUNGGAKAN TAGIHAN & SPP SISWA" else "REKAPITULASI TAGIHAN & PEMBAYARAN SISWA"
                page.canvas.drawText(reportTitle, PAGE_WIDTH / 2f, y + 10f, titlePaint)
                y += 22f
                page.canvas.drawText("Kelas: ${classFilter.ifBlank { "Semua Kelas" }}  •  Tanggal: ${todayLongId()}", PAGE_WIDTH / 2f, y, subPaint)
                y += 12f
                return page to y
            }

            fun drawHeader(canvas: Canvas, topY: Float): Float {
                canvas.drawRect(MARGIN_H, topY, MARGIN_H + contentWidth, topY + hdrH, hdrBgPaint)
                var cx = MARGIN_H
                cols.forEachIndexed { idx, col ->
                    val w = colWidths[idx]
                    val p = Paint(hdrTxtPaint).apply { textAlign = col.align }
                    val tx = when (col.align) {
                        Paint.Align.LEFT -> cx + 4f
                        Paint.Align.CENTER -> cx + w / 2f
                        Paint.Align.RIGHT -> cx + w - 4f
                    }
                    canvas.drawText(ellipsize(col.title, p, w - 6f), tx, topY + 14f, p)
                    cx += w
                }
                return topY + hdrH
            }

            var current = newPage()
            var curPage = current.first
            var curY = drawHeader(curPage.canvas, current.second)

            while (cursor < allRows.size) {
                if (curY + rowH > maxBottom) {
                    curPage.canvas.drawText("Halaman $pageNo", MARGIN_H, PAGE_HEIGHT - 16f, footerPaint)
                    doc.finishPage(curPage)
                    current = newPage()
                    curPage = current.first
                    curY = drawHeader(curPage.canvas, current.second)
                }
                val isSum = cursor == allRows.lastIndex
                val row = allRows[cursor]
                when {
                    isSum -> curPage.canvas.drawRect(MARGIN_H, curY, MARGIN_H + contentWidth, curY + rowH, sumBgPaint)
                    cursor % 2 == 1 -> curPage.canvas.drawRect(MARGIN_H, curY, MARGIN_H + contentWidth, curY + rowH, altBgPaint)
                }
                var cx = MARGIN_H
                cols.forEachIndexed { idx, col ->
                    val w = colWidths[idx]
                    val base = if (isSum) cellBoldPaint else cellPaint
                    val p = Paint(base).apply { textAlign = col.align }
                    val tx = when (col.align) {
                        Paint.Align.LEFT -> cx + 4f
                        Paint.Align.CENTER -> cx + w / 2f
                        Paint.Align.RIGHT -> cx + w - 4f
                    }
                    curPage.canvas.drawText(ellipsize(row.getOrElse(idx) { "" }, p, w - 6f), tx, curY + 12.5f, p)
                    curPage.canvas.drawLine(cx, curY, cx, curY + rowH, borderPaint)
                    cx += w
                }
                curPage.canvas.drawRect(MARGIN_H, curY, MARGIN_H + contentWidth, curY + rowH, borderPaint)
                curY += rowH
                cursor++
            }

            curPage.canvas.drawText(
                "Total Terkumpul: ${BillingFeatureHelpers.formatRupiahId(totPaid)}  •  Sisa Tunggakan: ${BillingFeatureHelpers.formatRupiahId(totRem)}",
                MARGIN_H,
                PAGE_HEIGHT - 16f,
                footerPaint
            )
            doc.finishPage(curPage)

            val fileName = "${if (onlyUnpaid) "tunggakan" else "rekap_tagihan"}_${cleanSlug(mergedSchool.schoolCode)}_${cleanSlug(classFilter.ifBlank { "semua" })}.pdf"
            val file = File(exportsDir(context), fileName)
            FileOutputStream(file).use { out -> doc.writeTo(out) }
            file
        } finally {
            doc.close()
            logoBitmap?.recycle()
        }
    }

    private fun drawLetterhead(canvas: Canvas, school: SchoolTenant, logoBitmap: Bitmap?): Float {
        val logoSize = 52f
        val logoRect = RectF(MARGIN_H, MARGIN_TOP, MARGIN_H + logoSize, MARGIN_TOP + logoSize)
        if (logoBitmap != null) {
            val bw = logoBitmap.width.toFloat().coerceAtLeast(1f)
            val bh = logoBitmap.height.toFloat().coerceAtLeast(1f)
            val scale = minOf(logoRect.width() / bw, logoRect.height() / bh)
            val dw = bw * scale
            val dh = bh * scale
            val left = logoRect.left + (logoRect.width() - dw) / 2f
            val top = logoRect.top + (logoRect.height() - dh) / 2f
            canvas.drawBitmap(logoBitmap, Rect(0, 0, logoBitmap.width, logoBitmap.height), RectF(left, top, left + dw, top + dh), Paint(Paint.FILTER_BITMAP_FLAG))
        } else {
            val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL; color = Color.rgb(209, 250, 229) }
            val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 1.4f; color = Color.rgb(6, 95, 70) }
            canvas.drawRoundRect(logoRect, 10f, 10f, bg)
            canvas.drawRoundRect(logoRect, 10f, 10f, stroke)
        }

        val leftX = MARGIN_H + logoSize + 10f
        val centerX = (leftX + PAGE_WIDTH - MARGIN_H) / 2f
        val maxW = (PAGE_WIDTH - MARGIN_H) - leftX - 6f

        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(6, 95, 70); typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD); textSize = 9.2f; textAlign = Paint.Align.CENTER
        }
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(15, 23, 42); typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD); textSize = 14f; textAlign = Paint.Align.CENTER
        }
        val detailPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(51, 65, 85); textSize = 8.4f; textAlign = Paint.Align.CENTER
        }
        var ty = MARGIN_TOP + 11f
        val hdr = school.headerSubtitle.trim().ifBlank { "PORTAL SEKOLAH INDONESIA • ADMINISTRASI KEUANGAN" }
        canvas.drawText(ellipsize(hdr.uppercase(Locale.forLanguageTag("id-ID")), subPaint, maxW), centerX, ty, subPaint)
        ty += 15f
        canvas.drawText(ellipsize(school.name.uppercase(Locale.forLanguageTag("id-ID")), titlePaint, maxW), centerX, ty, titlePaint)
        ty += 12f
        val addr = listOf(school.address.trim(), school.city.trim()).filter { it.isNotBlank() }.joinToString(" — ")
        if (addr.isNotBlank()) {
            canvas.drawText(ellipsize(addr, detailPaint, maxW), centerX, ty, detailPaint)
            ty += 10f
        }
        val dividerY = maxOf(ty + 4f, MARGIN_TOP + logoSize + 6f)
        canvas.drawLine(MARGIN_H, dividerY, PAGE_WIDTH - MARGIN_H, dividerY, Paint().apply { color = Color.rgb(15, 23, 42); strokeWidth = 2f })
        canvas.drawLine(MARGIN_H, dividerY + 3f, PAGE_WIDTH - MARGIN_H, dividerY + 3f, Paint().apply { color = Color.rgb(15, 23, 42); strokeWidth = 0.8f })
        return dividerY + 6f
    }

    private fun ellipsize(text: String, paint: Paint, maxWidth: Float): String {
        if (maxWidth <= 4f || paint.measureText(text) <= maxWidth) return text
        val suffix = "..."
        var end = text.length
        while (end > 1 && paint.measureText(text.substring(0, end) + suffix) > maxWidth) {
            end--
        }
        return text.substring(0, end).trimEnd() + suffix
    }
}
