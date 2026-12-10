package com.example.ui.screens

import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Payment
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.billing.BillingFeatureHelpers
import com.example.data.export.BillingPdfExportHelper
import com.example.data.export.SchoolReportExportHelper
import com.example.data.model.BillingCategory
import com.example.data.model.BillingInvoice
import com.example.data.model.BillingPayment
import com.example.data.model.BillingPaymentMethod
import com.example.data.model.BillingPaymentStatus
import com.example.data.model.BillingStatus
import com.example.data.model.SchoolBillingConfig
import com.example.data.model.SchoolTenant
import com.example.data.model.Student
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.PortalModalBottomSheet
import com.example.ui.components.StatusPill
import com.example.ui.components.StudentPhotoHelper
import com.example.ui.components.formatRupiah
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.StatusAlpha
import com.example.ui.theme.StatusAlphaBg
import com.example.ui.theme.StatusHadir
import com.example.ui.theme.StatusHadirBg
import com.example.ui.theme.StatusIzin
import com.example.ui.theme.StatusIzinBg
import com.example.ui.theme.StatusSakit
import com.example.ui.theme.StatusSakitBg
import java.io.File

@Composable
internal fun ParentBillingTabContent(
    student: Student,
    school: SchoolTenant,
    billingConfig: SchoolBillingConfig,
    invoices: List<BillingInvoice>,
    payments: List<BillingPayment>,
    onPayInvoice: (BillingInvoice) -> Unit,
    onPreviewImage: (String) -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val paymentsByInvoice = remember(payments) { payments.groupBy { it.invoiceId } }
    val summary = remember(invoices, payments) {
        BillingFeatureHelpers.computeBillingSummary(invoices, payments)
    }

    var filter by remember { mutableStateOf("ALL") }
    var showBankInfo by remember { mutableStateOf(false) }
    var receiptSheetPair by remember { mutableStateOf<Pair<BillingInvoice, BillingPayment>?>(null) }
    var pendingSaveFile by remember { mutableStateOf<File?>(null) }

    val savePdfLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
        val src = pendingSaveFile
        if (uri != null && src != null) {
            SchoolReportExportHelper.copyFileToUri(context, src, uri)
                .onSuccess { onShowMessage("Kuitansi PDF berhasil disimpan.") }
                .onFailure { onShowMessage(it.message ?: "Gagal menyimpan kuitansi PDF.") }
        }
        pendingSaveFile = null
    }

    val filtered = remember(invoices, paymentsByInvoice, filter) {
        invoices.filter { inv ->
            val st = BillingFeatureHelpers.effectiveInvoiceStatus(inv, paymentsByInvoice[inv.id].orEmpty())
            when (filter) {
                "ALL" -> true
                "UNPAID" -> st == BillingStatus.UNPAID || st == BillingStatus.PARTIAL
                "PENDING" -> st == BillingStatus.PENDING_VERIFY
                "PAID" -> st == BillingStatus.PAID || st == BillingStatus.EXEMPT
                else -> true
            }
        }
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
    ) {
        // Summary Hero Card
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            border = BorderStroke(1.dp, Color(0xFFE6ECE8)),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(16.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Total Tagihan Belum Lunas", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            text = formatRupiah(summary.totalUnpaidRemaining),
                            style = MaterialTheme.typography.headlineSmall.copy(fontFamily = JetBrainsMonoFamily),
                            fontWeight = FontWeight.ExtraBold,
                            color = if (summary.totalUnpaidRemaining > 0L) StatusAlpha else Color(0xFF047857)
                        )
                    }
                    StatusPill(
                        text = if (summary.unpaidInvoicesCount > 0) "${summary.unpaidInvoicesCount} Tagihan" else "Semua Lunas",
                        textColor = if (summary.unpaidInvoicesCount > 0) StatusAlpha else Color(0xFF047857),
                        backgroundColor = if (summary.unpaidInvoicesCount > 0) StatusAlphaBg else Color(0xFFD1FAE5)
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    ParentMiniMetric(
                        value = formatRupiah(summary.totalCollected),
                        label = "Sudah Terbayar",
                        fg = Color(0xFF047857),
                        bg = Color(0xFFECFDF5),
                        modifier = Modifier.weight(1f)
                    )
                    ParentMiniMetric(
                        value = "${summary.pendingVerifyCount} Bukti",
                        label = "Menunggu Cek",
                        fg = Color(0xFFB45309),
                        bg = Color(0xFFFEF3C7),
                        modifier = Modifier.weight(0.85f)
                    )
                }
            }
        }

        // Collapsible School Bank & QRIS Info
        if (billingConfig.bankName.isNotBlank() || billingConfig.accountNumber.isNotBlank() || !billingConfig.qrisImageUrl.isNullOrBlank()) {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFFFFFBEB)),
                border = BorderStroke(1.dp, Color(0xFFFDE68A)),
                onClick = { showBankInfo = !showBankInfo },
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(14.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Filled.AccountBalance, contentDescription = null, tint = Color(0xFFB45309))
                            Text("Rekening & QRIS Resmi Sekolah", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = Color(0xFF78350F))
                        }
                        Icon(
                            imageVector = if (showBankInfo) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                            contentDescription = "Buka info rekening",
                            tint = Color(0xFF78350F)
                        )
                    }
                    if (showBankInfo) {
                        if (billingConfig.accountNumber.isNotBlank()) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(billingConfig.bankName.ifBlank { "Transfer Bank" }, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                    Text(
                                        text = billingConfig.accountNumber,
                                        style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFamily),
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color(0xFF0F172A)
                                    )
                                    if (billingConfig.accountHolder.isNotBlank()) {
                                        Text("a.n. ${billingConfig.accountHolder}", style = MaterialTheme.typography.bodySmall, color = Color(0xFF475569))
                                    }
                                }
                                OutlinedButton(
                                    onClick = {
                                        clipboard.setText(AnnotatedString(billingConfig.accountNumber))
                                        onShowMessage("Nomor rekening disalin ke clipboard.")
                                    },
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Salin")
                                }
                            }
                        }
                        if (!billingConfig.qrisImageUrl.isNullOrBlank()) {
                            AsyncImage(
                                model = billingConfig.qrisImageUrl,
                                contentDescription = "QRIS Pembayaran Sekolah",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(170.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { onPreviewImage(billingConfig.qrisImageUrl) }
                            )
                            Text("Ketuk gambar QRIS untuk memperbesar & simpan.", style = MaterialTheme.typography.labelSmall, color = Color(0xFF92400E))
                        }
                    }
                }
            }
        }

        // Filter Chips
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val itemsList = listOf(
                "ALL" to "Semua (${invoices.size})",
                "UNPAID" to "Belum Lunas",
                "PENDING" to "Verifikasi (${summary.pendingVerifyCount})",
                "PAID" to "Lunas (${summary.paidInvoicesCount})"
            )
            items(itemsList, key = { it.first }) { (key, label) ->
                FilterChip(
                    selected = filter == key,
                    onClick = { filter = key },
                    label = { Text(label) }
                )
            }
        }

        if (filtered.isEmpty()) {
            EmptyStatePanel(
                icon = Icons.Filled.ReceiptLong,
                title = "Belum Ada Tagihan",
                message = "Tagihan SPP, Uang Gedung, atau Iuran sekolah untuk ${student.name} akan muncul di sini."
            )
        } else {
            filtered.forEach { inv ->
                val invPayments = paymentsByInvoice[inv.id].orEmpty()
                val effStatus = BillingFeatureHelpers.effectiveInvoiceStatus(inv, invPayments)
                val cat = BillingCategory.fromRaw(inv.category)
                val latestRejected = invPayments.firstOrNull { it.status == BillingPaymentStatus.REJECTED.name }
                val latestVerified = invPayments.firstOrNull { it.status == BillingPaymentStatus.VERIFIED.name }

                val (sFg, sBg) = when (effStatus) {
                    BillingStatus.PAID -> StatusHadir to StatusHadirBg
                    BillingStatus.EXEMPT -> StatusIzin to StatusIzinBg
                    BillingStatus.PENDING_VERIFY -> Color(0xFFB45309) to Color(0xFFFEF3C7)
                    BillingStatus.PARTIAL -> StatusSakit to StatusSakitBg
                    BillingStatus.UNPAID -> StatusAlpha to StatusAlphaBg
                }
                val progress = if (inv.netAmount > 0L) (inv.paidAmount.toFloat() / inv.netAmount.toFloat()).coerceIn(0f, 1f) else 1f

                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    border = BorderStroke(1.dp, Color(0xFFE6ECE8)),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("parent_bill_card_${inv.id}")
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(14.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                StatusPill(cat.shortLabel, StatusIzin, StatusIzinBg)
                                StatusPill(effStatus.label, sFg, sBg)
                            }
                            if (inv.dueDateKey.isNotBlank() && !inv.isPaidOrExempt) {
                                Text(
                                    text = "Tempo: ${BillingFeatureHelpers.formatDateIdShort(inv.dueDateKey)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(inv.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                if (inv.periodKey.isNotBlank()) {
                                    Text("Periode ${BillingFeatureHelpers.formatPeriodLabel(inv.periodKey)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = formatRupiah(if (inv.isPaidOrExempt) inv.netAmount else inv.remainingAmount),
                                    style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFamily),
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (inv.isPaidOrExempt) Color(0xFF047857) else StatusAlpha
                                )
                                Text(
                                    text = if (inv.isPaidOrExempt) "Lunas" else "Sisa tagihan",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        if (inv.discountAmount > 0L) {
                            Text(
                                text = "Keringanan / Beasiswa: -${formatRupiah(inv.discountAmount)} (${inv.discountReason.ifBlank { "Potongan" }})",
                                style = MaterialTheme.typography.labelSmall,
                                color = StatusHadir,
                                fontWeight = FontWeight.SemiBold
                            )
                        }

                        if (inv.paidAmount > 0L && !inv.isPaidOrExempt) {
                            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                    Text("Sudah diangsur: ${formatRupiah(inv.paidAmount)}", style = MaterialTheme.typography.labelSmall, color = Color(0xFF047857))
                                    Text("${(progress * 100).toInt()}%", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                                }
                                LinearProgressIndicator(
                                    progress = { progress },
                                    color = Color(0xFF047857),
                                    trackColor = Color(0xFFE2E8F0),
                                    modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(50))
                                )
                            }
                        }

                        if (effStatus == BillingStatus.PENDING_VERIFY) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = Color(0xFFFFFBEB),
                                border = BorderStroke(1.dp, Color(0xFFFDE68A)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "Bukti pembayaran sudah terkirim & sedang menunggu verifikasi guru/bendahara.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFF92400E),
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                        } else if (latestRejected != null && !inv.isPaidOrExempt) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = StatusAlphaBg,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.padding(10.dp)
                                ) {
                                    Icon(Icons.Filled.ErrorOutline, contentDescription = null, tint = StatusAlpha, modifier = Modifier.size(18.dp))
                                    Text(
                                        text = "Bukti sebelumnya ditolak: ${latestRejected.rejectionReason.ifBlank { "Mohon unggah ulang bukti yang jelas." }}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = StatusAlpha
                                    )
                                }
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            if (!inv.isPaidOrExempt && effStatus != BillingStatus.PENDING_VERIFY) {
                                Button(
                                    onClick = { onPayInvoice(inv) },
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF047857)),
                                    modifier = Modifier
                                        .weight(1.3f)
                                        .heightIn(min = 48.dp)
                                        .testTag("parent_pay_invoice_${inv.id}")
                                ) {
                                    Icon(Icons.Filled.Payment, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Bayar Tagihan")
                                }
                            }
                            if (latestVerified != null) {
                                OutlinedButton(
                                    onClick = { receiptSheetPair = inv to latestVerified },
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("parent_receipt_${inv.id}")
                                ) {
                                    Icon(Icons.Filled.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Kuitansi PDF")
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    receiptSheetPair?.let { (inv, pay) ->
        PortalModalBottomSheet(
            onDismiss = { receiptSheetPair = null },
            title = "Kuitansi Pembayaran Resmi",
            subtitle = "${inv.title} • ${pay.receiptNumber.ifBlank { "Terverifikasi" }}"
        ) {
            Text(
                text = "Kuitansi digital resmi ber-Kop Sekolah untuk pembayaran sebesar ${formatRupiah(pay.amount)}.",
                style = MaterialTheme.typography.bodyMedium
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Button(
                    onClick = {
                        BillingPdfExportHelper.generatePaymentReceiptPdf(context, school, student, inv, pay)
                            .onSuccess { f -> SchoolReportExportHelper.shareExportFile(context, f, "application/pdf", "Bagikan Kuitansi") }
                            .onFailure { onShowMessage(it.message ?: "Gagal membuat PDF kuitansi.") }
                    },
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Bagikan")
                }
                OutlinedButton(
                    onClick = {
                        BillingPdfExportHelper.generatePaymentReceiptPdf(context, school, student, inv, pay)
                            .onSuccess { f ->
                                pendingSaveFile = f
                                savePdfLauncher.launch(f.name)
                            }
                            .onFailure { onShowMessage(it.message ?: "Gagal menyimpan PDF.") }
                    },
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Simpan PDF")
                }
            }
            OutlinedButton(
                onClick = {
                    BillingPdfExportHelper.generatePaymentReceiptPdf(context, school, student, inv, pay)
                        .onSuccess { f -> SchoolReportExportHelper.printPdfFile(context, f, "Kuitansi ${inv.title}") }
                        .onFailure { onShowMessage(it.message ?: "Gagal mencetak kuitansi.") }
                },
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
            ) {
                Icon(Icons.Filled.Print, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Cetak Kuitansi")
            }
            OutlinedButton(onClick = { receiptSheetPair = null }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                Text("Tutup")
            }
        }
    }
}

@Composable
internal fun ParentPayBillSheet(
    invoice: BillingInvoice,
    student: Student,
    config: SchoolBillingConfig,
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onPreviewImage: (String) -> Unit,
    onShowMessage: (String) -> Unit,
    onSubmit: (amount: Long, method: BillingPaymentMethod, notes: String, proofBytes: Pair<ByteArray, String>?) -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val remaining = invoice.remainingAmount

    var amountText by remember(invoice.id) { mutableStateOf(remaining.toString()) }
    var method by remember { mutableStateOf(BillingPaymentMethod.TRANSFER) }
    var notes by remember { mutableStateOf("") }
    var proofBytes by remember { mutableStateOf<Pair<ByteArray, String>?>(null) }

    val availableMethods = remember(student.savingsBalance) {
        buildList {
            add(BillingPaymentMethod.TRANSFER)
            add(BillingPaymentMethod.QRIS)
            if (student.savingsBalance > 0L) add(BillingPaymentMethod.TABUNGAN)
        }
    }

    val proofPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            StudentPhotoHelper.readAndCompressStudentPhoto(context, uri, maxDimensionPx = 1080, quality = 84)
                .onSuccess { pair -> proofBytes = pair.first to "bukti_${System.currentTimeMillis()}.jpg" }
                .onFailure { err -> onShowMessage(err.message ?: "Gagal membaca foto bukti bayar.") }
        }
    }

    val parsedAmount = amountText.filter { it.isDigit() }.toLongOrNull() ?: 0L
    val needProof = method == BillingPaymentMethod.TRANSFER || method == BillingPaymentMethod.QRIS
    val savingsTooLow = method == BillingPaymentMethod.TABUNGAN && student.savingsBalance < parsedAmount
    val canSubmit = !isSubmitting &&
        parsedAmount in 1L..remaining &&
        (!needProof || proofBytes != null) &&
        !savingsTooLow

    PortalModalBottomSheet(
        onDismiss = onDismiss,
        title = "Pembayaran Tagihan",
        subtitle = "${invoice.title} • ${student.name}"
    ) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = Color(0xFFECFDF5),
            border = BorderStroke(1.dp, Color(0xFFA7F3D0)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.padding(12.dp)
            ) {
                Text("Sisa yang harus dibayar:", style = MaterialTheme.typography.bodySmall, color = Color(0xFF065F46), fontWeight = FontWeight.SemiBold)
                Text(
                    text = formatRupiah(remaining),
                    style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFamily),
                    fontWeight = FontWeight.ExtraBold,
                    color = Color(0xFF047857)
                )
            }
        }

        OutlinedTextField(
            value = amountText,
            onValueChange = { if (invoice.allowInstallment) amountText = it.filter { ch -> ch.isDigit() }.take(10) },
            readOnly = !invoice.allowInstallment,
            label = { Text(if (invoice.allowInstallment) "Nominal Bayar / Cicilan (Rp)" else "Nominal Bayar Lunas (Rp)") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        if (invoice.allowInstallment && remaining > 2000L) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = parsedAmount == remaining,
                    onClick = { amountText = remaining.toString() },
                    label = { Text("Bayar Lunas") }
                )
                val half = remaining / 2L
                FilterChip(
                    selected = parsedAmount == half,
                    onClick = { amountText = half.toString() },
                    label = { Text("Cicil 50% (${formatRupiah(half)})") }
                )
            }
        }

        Text("Pilih Metode Pembayaran", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(availableMethods, key = { it.name }) { m ->
                FilterChip(
                    selected = method == m,
                    onClick = { method = m },
                    label = { Text(m.label) }
                )
            }
        }

        if (method == BillingPaymentMethod.TRANSFER) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = Color(0xFFFFFBEB),
                border = BorderStroke(1.dp, Color(0xFFFDE68A)),
                modifier = Modifier.fillMaxWidth()
            ) {
                if (config.accountNumber.isNotBlank()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.padding(12.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(config.bankName.ifBlank { "Rekening Sekolah" }, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = Color(0xFF78350F))
                            Text(config.accountNumber, style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFamily), fontWeight = FontWeight.ExtraBold)
                            if (config.accountHolder.isNotBlank()) {
                                Text("a.n. ${config.accountHolder}", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                        OutlinedButton(
                            onClick = {
                                clipboard.setText(AnnotatedString(config.accountNumber))
                                onShowMessage("Nomor rekening disalin.")
                            },
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Salin")
                        }
                    }
                } else {
                    Text(
                        text = "Nomor rekening sekolah belum diisi oleh guru/bendahara. Anda tetap dapat mengunggah bukti transfer.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFF92400E),
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }
        } else if (method == BillingPaymentMethod.QRIS) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = Color(0xFFFFFBEB),
                border = BorderStroke(1.dp, Color(0xFFFDE68A)),
                modifier = Modifier.fillMaxWidth()
            ) {
                if (!config.qrisImageUrl.isNullOrBlank()) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Filled.QrCode2, contentDescription = null, tint = Color(0xFFB45309))
                            Text("Scan QRIS Sekolah (Ketuk untuk zoom)", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = Color(0xFF78350F))
                        }
                        AsyncImage(
                            model = config.qrisImageUrl,
                            contentDescription = "QRIS Sekolah",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(160.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onPreviewImage(config.qrisImageUrl) }
                        )
                    }
                } else {
                    Text(
                        text = "QRIS sekolah belum diunggah oleh guru. Silakan gunakan Transfer Bank atau potong tabungan.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFF92400E),
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }
        } else if (method == BillingPaymentMethod.TABUNGAN) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = if (savingsTooLow) StatusAlphaBg else Color(0xFFE0F2FE),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(12.dp)
                ) {
                    Icon(Icons.Filled.AccountBalanceWallet, contentDescription = null, tint = if (savingsTooLow) StatusAlpha else Color(0xFF0369A1))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Saldo Tabungan Anak: ${formatRupiah(student.savingsBalance)}",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = if (savingsTooLow) StatusAlpha else Color(0xFF0369A1)
                        )
                        Text(
                            text = if (savingsTooLow) {
                                "Saldo tidak mencukupi untuk nominal bayar ini."
                            } else {
                                "Pengajuan potong tabungan akan diproses & dipotong otomatis setelah disetujui guru."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = if (savingsTooLow) StatusAlpha else Color(0xFF0C4A6E)
                        )
                    }
                }
            }
        }

        if (needProof) {
            OutlinedButton(
                onClick = { proofPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("parent_pick_proof_btn")
            ) {
                Icon(Icons.Filled.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(if (proofBytes != null) "Ganti Foto Bukti Pembayaran" else "Pilih Foto Bukti Transfer / QRIS")
            }

            val bmp = remember(proofBytes) {
                proofBytes?.first?.let { b -> BitmapFactory.decodeByteArray(b, 0, b.size)?.asImageBitmap() }
            }
            if (bmp != null) {
                Image(
                    bitmap = bmp,
                    contentDescription = "Pratinjau bukti transfer",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(150.dp)
                        .clip(RoundedCornerShape(14.dp))
                )
            }
        }

        OutlinedTextField(
            value = notes,
            onValueChange = { notes = it },
            label = { Text("Catatan untuk Guru / Bendahara (Opsional)") },
            maxLines = 2,
            modifier = Modifier.fillMaxWidth()
        )

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(
                onClick = onDismiss,
                enabled = !isSubmitting,
                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
            ) { Text("Batal") }
            Button(
                onClick = { onSubmit(parsedAmount, method, notes, proofBytes) },
                enabled = canSubmit,
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF047857)),
                modifier = Modifier
                    .weight(1.4f)
                    .heightIn(min = 48.dp)
                    .testTag("parent_submit_payment_btn")
            ) {
                Text(if (isSubmitting) "Mengirim..." else "Kirim Pembayaran")
            }
        }
    }
}

@Composable
private fun ParentMiniMetric(
    value: String,
    label: String,
    fg: Color,
    bg: Color,
    modifier: Modifier = Modifier
) {
    Surface(shape = RoundedCornerShape(14.dp), color = bg, modifier = modifier) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFamily),
                fontWeight = FontWeight.ExtraBold,
                color = fg,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(label, style = MaterialTheme.typography.labelSmall, color = fg.copy(alpha = 0.85f))
        }
    }
}
