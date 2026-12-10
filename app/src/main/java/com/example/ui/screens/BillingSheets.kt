package com.example.ui.screens

import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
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
import com.example.data.model.BillingTariffPreset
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
internal fun CreateBillingInvoiceSheet(
    students: List<Student>,
    config: SchoolBillingConfig,
    onDismiss: () -> Unit,
    onSubmit: (
        targetStudents: List<Student>,
        category: BillingCategory,
        title: String,
        periodKey: String,
        dueDateKey: String,
        amount: Long,
        discountByStudentId: Map<String, Pair<Long, String>>,
        allowInstallment: Boolean,
        notes: String
    ) -> Unit
) {
    val presets = remember(config.tariffs) {
        config.tariffs.ifEmpty { BillingFeatureHelpers.DEFAULT_TARIFF_PRESETS }
    }
    var targetAllClass by remember { mutableStateOf(true) }
    var selectedStudentIds by remember(students) {
        mutableStateOf(students.firstOrNull()?.id?.let { setOf(it) } ?: emptySet())
    }
    var category by remember { mutableStateOf(BillingCategory.SPP) }
    var title by remember { mutableStateOf("SPP ${BillingFeatureHelpers.formatPeriodLabel(BillingFeatureHelpers.currentMonthPeriodKey())}") }
    var periodKey by remember { mutableStateOf(BillingFeatureHelpers.currentMonthPeriodKey()) }
    var dueDateKey by remember { mutableStateOf(BillingFeatureHelpers.defaultDueDateForPeriod(BillingFeatureHelpers.currentMonthPeriodKey())) }
    var amountText by remember { mutableStateOf(config.defaultSppAmount.coerceAtLeast(10000L).toString()) }
    var allowInstallment by remember { mutableStateOf(false) }
    var enableDiscount by remember { mutableStateOf(false) }
    var discountAmountText by remember { mutableStateOf("") }
    var discountReason by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }

    val parsedAmount = amountText.filter { it.isDigit() }.toLongOrNull() ?: 0L
    val parsedDiscount = if (enableDiscount) {
        (discountAmountText.filter { it.isDigit() }.toLongOrNull() ?: 0L).coerceIn(0L, parsedAmount)
    } else 0L
    val netAmount = (parsedAmount - parsedDiscount).coerceAtLeast(0L)
    val chosenStudents = if (targetAllClass) students else students.filter { it.id in selectedStudentIds }

    PortalModalBottomSheet(
        onDismiss = onDismiss,
        title = "Buat Tagihan Baru",
        subtitle = "Terbitkan tagihan untuk seluruh kelas atau siswa tertentu"
    ) {
        Text("Pilih Tarif Cepat (Preset)", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(presets, key = { it.id }) { preset ->
                FilterChip(
                    selected = title == preset.title && parsedAmount == preset.amount,
                    onClick = {
                        category = BillingCategory.fromRaw(preset.category)
                        title = if (category == BillingCategory.SPP) {
                            "SPP ${BillingFeatureHelpers.formatPeriodLabel(periodKey)}"
                        } else {
                            preset.title
                        }
                        amountText = preset.amount.toString()
                        allowInstallment = preset.allowInstallment
                    },
                    label = { Text("${preset.title} (${formatRupiah(preset.amount)})") }
                )
            }
        }

        Text("Kategori Tagihan", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(BillingCategory.entries) { cat ->
                FilterChip(
                    selected = category == cat,
                    onClick = {
                        category = cat
                        if (cat == BillingCategory.UANG_GEDUNG) allowInstallment = true
                    },
                    label = { Text(cat.label) }
                )
            }
        }

        Text("Sasaran Siswa", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = targetAllClass,
                onClick = { targetAllClass = true },
                label = { Text("Seluruh Kelas (${students.size})") },
                modifier = Modifier.testTag("billing_target_all_chip")
            )
            FilterChip(
                selected = !targetAllClass,
                onClick = { targetAllClass = false },
                label = { Text("Pilih Siswa (${selectedStudentIds.size})") },
                modifier = Modifier.testTag("billing_target_custom_chip")
            )
        }

        if (!targetAllClass) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(students, key = { "cs_${it.id}" }) { st ->
                    val isSelected = st.id in selectedStudentIds
                    FilterChip(
                        selected = isSelected,
                        onClick = {
                            selectedStudentIds = if (isSelected) selectedStudentIds - st.id else selectedStudentIds + st.id
                        },
                        leadingIcon = if (isSelected) {
                            { Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                        } else null,
                        label = { Text(st.name) }
                    )
                }
            }
        }

        OutlinedTextField(
            value = title,
            onValueChange = { title = it },
            label = { Text("Nama / Uraian Tagihan") },
            placeholder = { Text("Contoh: SPP Desember 2026 / Uang Gedung") },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("billing_title_input")
        )

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedTextField(
                value = periodKey,
                onValueChange = { periodKey = it.take(16) },
                label = { Text("Periode (YYYY-MM)") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = dueDateKey,
                onValueChange = { dueDateKey = it.take(10) },
                label = { Text("Jatuh Tempo") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
        }

        OutlinedTextField(
            value = amountText,
            onValueChange = { amountText = it.filter { ch -> ch.isDigit() }.take(10) },
            label = { Text("Nominal Tagihan (Rp)") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("billing_amount_input")
        )

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Izinkan Pembayaran Cicilan", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                Text("Cocok untuk Uang Gedung, Seragam, atau Study Tour", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Switch(checked = allowInstallment, onCheckedChange = { allowInstallment = it })
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Berikan Keringanan / Beasiswa", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                Text("Potongan otomatis mengurangi nominal tagihan", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Switch(checked = enableDiscount, onCheckedChange = { enableDiscount = it })
        }

        if (enableDiscount) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = discountAmountText,
                    onValueChange = { discountAmountText = it.filter { ch -> ch.isDigit() }.take(10) },
                    label = { Text("Potongan (Rp)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = discountReason,
                    onValueChange = { discountReason = it },
                    label = { Text("Alasan (opsional)") },
                    placeholder = { Text("Beasiswa / KIP / Yatim") },
                    singleLine = true,
                    modifier = Modifier.weight(1.2f)
                )
            }
        }

        OutlinedTextField(
            value = notes,
            onValueChange = { notes = it },
            label = { Text("Catatan Tambahan (Opsional)") },
            maxLines = 2,
            modifier = Modifier.fillMaxWidth()
        )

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
                Column {
                    Text(
                        text = "Ringkasan (${chosenStudents.size} siswa)",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color(0xFF065F46),
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = if (netAmount == 0L && parsedAmount > 0L) "Gratis / Bebas Biaya" else "Netto per siswa",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFF047857)
                    )
                }
                Text(
                    text = formatRupiah(netAmount),
                    style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFamily),
                    fontWeight = FontWeight.ExtraBold,
                    color = Color(0xFF047857)
                )
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(
                onClick = onDismiss,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
            ) { Text("Batal") }
            Button(
                onClick = {
                    val discMap = if (enableDiscount && parsedDiscount > 0L) {
                        chosenStudents.associate { it.id to (parsedDiscount to discountReason.ifBlank { "Keringanan / Beasiswa" }) }
                    } else emptyMap()
                    onSubmit(chosenStudents, category, title, periodKey, dueDateKey, parsedAmount, discMap, allowInstallment, notes)
                },
                enabled = chosenStudents.isNotEmpty() && title.isNotBlank() && parsedAmount > 0L,
                modifier = Modifier
                    .weight(1.4f)
                    .heightIn(min = 48.dp)
                    .testTag("billing_create_submit_btn")
            ) {
                Text("Terbitkan (${chosenStudents.size})")
            }
        }
    }
}

@Composable
internal fun GenerateMonthlySppSheet(
    students: List<Student>,
    existingInvoices: List<BillingInvoice>,
    config: SchoolBillingConfig,
    onDismiss: () -> Unit,
    onConfirm: (periodKey: String, dueDateKey: String, amount: Long, skipExisting: Boolean, notes: String) -> Unit
) {
    var periodKey by remember { mutableStateOf(BillingFeatureHelpers.currentMonthPeriodKey()) }
    var dueDateKey by remember { mutableStateOf(BillingFeatureHelpers.defaultDueDateForPeriod(periodKey)) }
    var amountText by remember { mutableStateOf(config.defaultSppAmount.coerceAtLeast(10000L).toString()) }
    var skipExisting by remember { mutableStateOf(true) }
    var notes by remember { mutableStateOf("Pembayaran SPP bulanan paling lambat tanggal 10.") }

    val parsedAmount = amountText.filter { it.isDigit() }.toLongOrNull() ?: 0L
    val alreadyHasCount = remember(students, existingInvoices, periodKey) {
        students.count { st ->
            existingInvoices.any {
                it.studentId == st.id &&
                    it.category == BillingCategory.SPP.name &&
                    it.periodKey.equals(periodKey.trim(), ignoreCase = true)
            }
        }
    }
    val targetCount = if (skipExisting) (students.size - alreadyHasCount).coerceAtLeast(0) else students.size

    PortalModalBottomSheet(
        onDismiss = onDismiss,
        title = "Terbitkan SPP Massal",
        subtitle = "Buat tagihan SPP seluruh kelas dalam 1 ketukan"
    ) {
        OutlinedTextField(
            value = periodKey,
            onValueChange = {
                periodKey = it.take(7)
                if (Regex("^\\d{4}-\\d{2}$").matches(periodKey)) {
                    dueDateKey = BillingFeatureHelpers.defaultDueDateForPeriod(periodKey)
                }
            },
            label = { Text("Periode Bulan (YYYY-MM)") },
            supportingText = { Text("Label: ${BillingFeatureHelpers.formatPeriodLabel(periodKey)}") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = dueDateKey,
            onValueChange = { dueDateKey = it.take(10) },
            label = { Text("Batas Jatuh Tempo (YYYY-MM-DD)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = amountText,
            onValueChange = { amountText = it.filter { ch -> ch.isDigit() }.take(10) },
            label = { Text("Tarif SPP Bulanan (Rp)") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Lewati siswa yang sudah tertagih", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                Text("$alreadyHasCount siswa sudah punya SPP periode ini", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Switch(checked = skipExisting, onCheckedChange = { skipExisting = it })
        }
        OutlinedTextField(
            value = notes,
            onValueChange = { notes = it },
            label = { Text("Catatan") },
            maxLines = 2,
            modifier = Modifier.fillMaxWidth()
        )

        Surface(
            shape = RoundedCornerShape(14.dp),
            color = Color(0xFFFFFBEB),
            border = BorderStroke(1.dp, Color(0xFFFDE68A)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.padding(12.dp)
            ) {
                Text(
                    text = "Akan diterbitkan untuk $targetCount siswa",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF92400E)
                )
                Text(
                    text = formatRupiah(parsedAmount * targetCount),
                    style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFamily),
                    fontWeight = FontWeight.ExtraBold,
                    color = Color(0xFFB45309)
                )
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(
                onClick = onDismiss,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
            ) { Text("Batal") }
            Button(
                onClick = { onConfirm(periodKey, dueDateKey, parsedAmount, skipExisting, notes) },
                enabled = parsedAmount > 0L && targetCount > 0,
                modifier = Modifier
                    .weight(1.4f)
                    .heightIn(min = 48.dp)
                    .testTag("confirm_generate_spp_btn")
            ) { Text("Terbitkan SPP ($targetCount)") }
        }
    }
}

@Composable
internal fun RecordBillingPaymentSheet(
    unpaidInvoices: List<BillingInvoice>,
    students: List<Student>,
    initialInvoice: BillingInvoice?,
    onDismiss: () -> Unit,
    onConfirm: (
        invoice: BillingInvoice,
        student: Student?,
        amount: Long,
        method: BillingPaymentMethod,
        payerName: String,
        notes: String
    ) -> Unit
) {
    var selectedInvoice by remember(initialInvoice, unpaidInvoices) {
        mutableStateOf(initialInvoice ?: unpaidInvoices.firstOrNull())
    }
    val student = remember(selectedInvoice, students) {
        students.firstOrNull { it.id == selectedInvoice?.studentId }
    }
    val remaining = selectedInvoice?.remainingAmount ?: 0L
    var method by remember { mutableStateOf(BillingPaymentMethod.TUNAI) }
    var amountText by remember(selectedInvoice?.id) { mutableStateOf(remaining.toString()) }
    var payerName by remember(student?.id) { mutableStateOf(student?.parentName ?: "Wali Murid") }
    var notes by remember { mutableStateOf("") }

    val parsedAmount = amountText.filter { it.isDigit() }.toLongOrNull() ?: 0L
    val savingsInsufficient = method == BillingPaymentMethod.TABUNGAN && (student == null || student.savingsBalance < parsedAmount)

    PortalModalBottomSheet(
        onDismiss = onDismiss,
        title = "Catat Pembayaran / Cicilan",
        subtitle = "Pembayaran langsung oleh guru atau potong saldo tabungan siswa"
    ) {
        if (unpaidInvoices.isEmpty()) {
            EmptyStatePanel(
                icon = Icons.Filled.Verified,
                title = "Semua Tagihan Sudah Lunas",
                message = "Tidak ada tunggakan aktif yang perlu dibayar saat ini."
            )
            OutlinedButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                Text("Tutup")
            }
        } else {
            if (initialInvoice == null) {
                Text("Pilih Tagihan Siswa", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(unpaidInvoices, key = { "pay_inv_${it.id}" }) { inv ->
                        FilterChip(
                            selected = selectedInvoice?.id == inv.id,
                            onClick = {
                                selectedInvoice = inv
                                amountText = inv.remainingAmount.toString()
                            },
                            label = { Text("${inv.studentName} • ${inv.title}") }
                        )
                    }
                }
            }

            selectedInvoice?.let { inv ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0xFFF8FAFC),
                    border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.padding(12.dp)) {
                        Text("${inv.studentName} • ${inv.title}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                            Text("Sisa tagihan:", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                text = formatRupiah(inv.remainingAmount),
                                style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFamily),
                                fontWeight = FontWeight.ExtraBold,
                                color = StatusAlpha
                            )
                        }
                        student?.let {
                            Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                Text("Saldo tabungan siswa:", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(
                                    text = formatRupiah(it.savingsBalance),
                                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFamily),
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF0369A1)
                                )
                            }
                        }
                    }
                }

                Text("Metode Pembayaran", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(BillingPaymentMethod.entries) { m ->
                        FilterChip(
                            selected = method == m,
                            onClick = { method = m },
                            label = { Text(m.label) }
                        )
                    }
                }

                if (savingsInsufficient) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = StatusAlphaBg,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Saldo tabungan ${student?.name ?: "siswa"} (${formatRupiah(student?.savingsBalance ?: 0L)}) tidak mencukupi untuk nominal ini.",
                            style = MaterialTheme.typography.bodySmall,
                            color = StatusAlpha,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }

                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it.filter { ch -> ch.isDigit() }.take(10) },
                    label = { Text("Nominal Pembayaran (Rp)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("record_payment_amount_input")
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = parsedAmount == inv.remainingAmount,
                        onClick = { amountText = inv.remainingAmount.toString() },
                        label = { Text("Lunas (${formatRupiah(inv.remainingAmount)})") }
                    )
                    if (inv.allowInstallment && inv.remainingAmount > 2000L) {
                        val half = inv.remainingAmount / 2L
                        FilterChip(
                            selected = parsedAmount == half,
                            onClick = { amountText = half.toString() },
                            label = { Text("Cicil 50% (${formatRupiah(half)})") }
                        )
                    }
                }

                OutlinedTextField(
                    value = payerName,
                    onValueChange = { payerName = it },
                    label = { Text("Nama Penyetor / Wali Murid") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Keterangan (Opsional)") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    ) { Text("Batal") }
                    Button(
                        onClick = { onConfirm(inv, student, parsedAmount, method, payerName, notes) },
                        enabled = parsedAmount in 1L..inv.remainingAmount && !savingsInsufficient,
                        modifier = Modifier
                            .weight(1.4f)
                            .heightIn(min = 48.dp)
                            .testTag("confirm_record_payment_btn")
                    ) {
                        Text("Simpan & Kuitansi")
                    }
                }
            }
        }
    }
}

@Composable
internal fun VerifyTransferPaymentsSheet(
    pendingPayments: List<BillingPayment>,
    invoicesById: Map<String, BillingInvoice>,
    studentsById: Map<String, Student>,
    onDismiss: () -> Unit,
    onPreviewImage: (String) -> Unit,
    onApprove: (BillingPayment, BillingInvoice) -> Unit,
    onReject: (BillingPayment, String) -> Unit
) {
    var rejectingPaymentId by remember { mutableStateOf<String?>(null) }
    var rejectReason by remember { mutableStateOf("") }

    PortalModalBottomSheet(
        onDismiss = onDismiss,
        title = "Verifikasi Bukti Pembayaran (${pendingPayments.size})",
        subtitle = "Periksa bukti transfer / QRIS atau pengajuan potong tabungan dari wali murid"
    ) {
        if (pendingPayments.isEmpty()) {
            EmptyStatePanel(
                icon = Icons.Filled.CheckCircle,
                title = "Semua Pembayaran Terverifikasi",
                message = "Belum ada antrean bukti transfer atau pengajuan potong tabungan dari orang tua."
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                pendingPayments.forEach { pay ->
                    val inv = invoicesById[pay.invoiceId]
                    val student = studentsById[pay.studentId]
                    val method = BillingPaymentMethod.fromRaw(pay.method)
                    val savingsTooLow = method == BillingPaymentMethod.TABUNGAN &&
                        (student == null || student.savingsBalance < pay.amount)

                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = Color(0xFFFFFBEB)),
                        border = BorderStroke(1.dp, Color(0xFFFDE68A)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(14.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(pay.studentName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    Text(
                                        text = inv?.title ?: "Tagihan #${pay.invoiceId.take(6)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    text = formatRupiah(pay.amount),
                                    style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFamily),
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color(0xFF047857)
                                )
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                StatusPill(method.label, Color(0xFF1D4ED8), Color(0xFFDBEAFE))
                                StatusPill(BillingFeatureHelpers.formatDateIdShort(pay.paidAtKey), Color(0xFF78350F), Color(0xFFFEF3C7))
                            }

                            if (pay.payerName.isNotBlank()) {
                                Text("Pengirim: ${pay.payerName}", style = MaterialTheme.typography.bodySmall)
                            }
                            if (pay.notes.isNotBlank()) {
                                Text("Catatan wali: ${pay.notes}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            if (method == BillingPaymentMethod.TABUNGAN) {
                                Text(
                                    text = "Saldo tabungan saat ini: ${formatRupiah(student?.savingsBalance ?: 0L)}",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = if (savingsTooLow) StatusAlpha else Color(0xFF0369A1)
                                )
                            }

                            if (!pay.proofImageUrl.isNullOrBlank()) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(160.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .clickable { onPreviewImage(pay.proofImageUrl) }
                                ) {
                                    AsyncImage(
                                        model = pay.proofImageUrl,
                                        contentDescription = "Foto bukti pembayaran ${pay.studentName}",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxWidth().height(160.dp)
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = Color.Black.copy(alpha = 0.55f),
                                        modifier = Modifier
                                            .align(Alignment.BottomEnd)
                                            .padding(8.dp)
                                    ) {
                                        Text(
                                            text = "Ketuk untuk perbesar",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color.White,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                            }

                            if (rejectingPaymentId == pay.id) {
                                OutlinedTextField(
                                    value = rejectReason,
                                    onValueChange = { rejectReason = it },
                                    label = { Text("Alasan penolakan") },
                                    placeholder = { Text("Contoh: Foto buram / nominal belum masuk rekening") },
                                    maxLines = 2,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                    OutlinedButton(
                                        onClick = { rejectingPaymentId = null; rejectReason = "" },
                                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                                    ) { Text("Batal") }
                                    Button(
                                        onClick = {
                                            onReject(pay, rejectReason)
                                            rejectingPaymentId = null
                                            rejectReason = ""
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = StatusAlpha),
                                        modifier = Modifier.weight(1.2f).heightIn(min = 48.dp)
                                    ) { Text("Kirim Penolakan") }
                                }
                            } else {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                    OutlinedButton(
                                        onClick = { rejectingPaymentId = pay.id; rejectReason = "" },
                                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                                    ) { Text("Tolak", color = StatusAlpha) }
                                    Button(
                                        onClick = { if (inv != null) onApprove(pay, inv) },
                                        enabled = inv != null && !savingsTooLow,
                                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF047857)),
                                        modifier = Modifier
                                            .weight(1.5f)
                                            .heightIn(min = 48.dp)
                                            .testTag("approve_payment_${pay.id}")
                                    ) {
                                        Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Setujui")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        OutlinedButton(
            onClick = onDismiss,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
        ) { Text("Tutup") }
    }
}

@Composable
internal fun BillingConfigSheet(
    config: SchoolBillingConfig,
    onDismiss: () -> Unit,
    onPreviewImage: (String) -> Unit,
    onShowMessage: (String) -> Unit,
    onSave: (
        bankName: String,
        accountNumber: String,
        accountHolder: String,
        defaultSppAmount: Long,
        tariffs: List<BillingTariffPreset>,
        reminderTemplate: String,
        qrisBytes: Pair<ByteArray, String>?
    ) -> Unit
) {
    val context = LocalContext.current
    var bankName by remember(config.id) { mutableStateOf(config.bankName) }
    var accountNumber by remember(config.id) { mutableStateOf(config.accountNumber) }
    var accountHolder by remember(config.id) { mutableStateOf(config.accountHolder) }
    var defaultSppText by remember(config.id) { mutableStateOf(config.defaultSppAmount.toString()) }
    var reminderTemplate by remember(config.id) { mutableStateOf(config.reminderTemplate) }
    var tariffs by remember(config.id) { mutableStateOf(config.tariffs.ifEmpty { BillingFeatureHelpers.DEFAULT_TARIFF_PRESETS }) }
    var qrisBytes by remember { mutableStateOf<Pair<ByteArray, String>?>(null) }

    var newPresetCategory by remember { mutableStateOf(BillingCategory.IURAN) }
    var newPresetTitle by remember { mutableStateOf("") }
    var newPresetAmountText by remember { mutableStateOf("") }

    val qrisPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            StudentPhotoHelper.readAndCompressStudentPhoto(context, uri, maxDimensionPx = 960, quality = 86)
                .onSuccess { pair -> qrisBytes = pair.first to "qris_${System.currentTimeMillis()}.jpg" }
                .onFailure { err -> onShowMessage(err.message ?: "Gagal membaca gambar QRIS.") }
        }
    }

    PortalModalBottomSheet(
        onDismiss = onDismiss,
        title = "Pengaturan Rekening, QRIS & Tarif",
        subtitle = "Ditampilkan otomatis pada halaman bayar Orang Tua & pesan WhatsApp"
    ) {
        OutlinedTextField(
            value = bankName,
            onValueChange = { bankName = it },
            label = { Text("Nama Bank (Contoh: Bank Jatim / BRI)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("cfg_bank_name")
        )
        OutlinedTextField(
            value = accountNumber,
            onValueChange = { accountNumber = it },
            label = { Text("Nomor Rekening Sekolah / Bendahara") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.fillMaxWidth().testTag("cfg_account_number")
        )
        OutlinedTextField(
            value = accountHolder,
            onValueChange = { accountHolder = it },
            label = { Text("Atas Nama Rekening") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("cfg_account_holder")
        )
        OutlinedTextField(
            value = defaultSppText,
            onValueChange = { defaultSppText = it.filter { ch -> ch.isDigit() }.take(10) },
            label = { Text("Tarif Default SPP Bulanan (Rp)") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        // QRIS Upload
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = Color(0xFFF8FAFC),
            border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.QrCode2, contentDescription = null, tint = Color(0xFF047857))
                        Text("Gambar QRIS Sekolah", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = { qrisPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Filled.Image, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (qrisBytes != null || !config.qrisImageUrl.isNullOrBlank()) "Ganti QRIS" else "Unggah QRIS")
                    }
                }
                val localBmp = remember(qrisBytes) {
                    qrisBytes?.first?.let { bytes -> BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap() }
                }
                if (localBmp != null) {
                    Image(
                        bitmap = localBmp,
                        contentDescription = "Pratinjau QRIS baru",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxWidth().height(150.dp).clip(RoundedCornerShape(12.dp))
                    )
                } else if (!config.qrisImageUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = config.qrisImageUrl,
                        contentDescription = "QRIS sekolah",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(150.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onPreviewImage(config.qrisImageUrl) }
                    )
                }
            }
        }

        OutlinedTextField(
            value = reminderTemplate,
            onValueChange = { reminderTemplate = it },
            label = { Text("Pembuka Pesan Pengingat WhatsApp") },
            placeholder = { Text("Contoh: Mohon segera melunasi tagihan sekolah...") },
            maxLines = 3,
            modifier = Modifier.fillMaxWidth()
        )

        HorizontalDivider()
        Text("Preset Tarif Cepat (${tariffs.size})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        tariffs.forEach { preset ->
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = Color(0xFFF8FAFC),
                border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(preset.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                        Text(
                            text = "${BillingCategory.fromRaw(preset.category).shortLabel} • ${formatRupiah(preset.amount)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = { tariffs = tariffs.filterNot { it.id == preset.id } }) {
                        Icon(Icons.Filled.DeleteOutline, contentDescription = "Hapus tarif ${preset.title}", tint = StatusAlpha)
                    }
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            OutlinedTextField(
                value = newPresetTitle,
                onValueChange = { newPresetTitle = it },
                label = { Text("Nama Tarif Baru") },
                singleLine = true,
                modifier = Modifier.weight(1.3f)
            )
            OutlinedTextField(
                value = newPresetAmountText,
                onValueChange = { newPresetAmountText = it.filter { ch -> ch.isDigit() }.take(9) },
                label = { Text("Nominal") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            IconButton(
                onClick = {
                    val amt = newPresetAmountText.toLongOrNull() ?: 0L
                    if (newPresetTitle.isNotBlank() && amt > 0L) {
                        tariffs = tariffs + BillingTariffPreset(
                            id = "preset_${System.currentTimeMillis()}",
                            category = newPresetCategory.name,
                            title = newPresetTitle.trim(),
                            amount = amt,
                            allowInstallment = newPresetCategory == BillingCategory.UANG_GEDUNG || newPresetCategory == BillingCategory.IURAN
                        )
                        newPresetTitle = ""
                        newPresetAmountText = ""
                    }
                },
                modifier = Modifier.size(48.dp)
            ) {
                Icon(Icons.Filled.Add, contentDescription = "Tambah tarif preset", tint = Color(0xFF047857))
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(onClick = onDismiss, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) {
                Text("Batal")
            }
            Button(
                onClick = {
                    val sppAmt = defaultSppText.toLongOrNull() ?: config.defaultSppAmount
                    onSave(bankName, accountNumber, accountHolder, sppAmt, tariffs, reminderTemplate, qrisBytes)
                },
                modifier = Modifier
                    .weight(1.4f)
                    .heightIn(min = 48.dp)
                    .testTag("save_billing_config_btn")
            ) {
                Text("Simpan Pengaturan")
            }
        }
    }
}

@Composable
internal fun BillingRecapAndReminderSheet(
    school: SchoolTenant,
    className: String,
    invoices: List<BillingInvoice>,
    students: List<Student>,
    config: SchoolBillingConfig,
    onSendLiaisonReminder: (Student, List<BillingInvoice>) -> Unit,
    onShowMessage: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val studentsById = remember(students) { students.associateBy { it.id } }
    var pendingSaveFile by remember { mutableStateOf<File?>(null) }

    val savePdfLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
        val src = pendingSaveFile
        if (uri != null && src != null) {
            SchoolReportExportHelper.copyFileToUri(context, src, uri)
                .onSuccess { onShowMessage("File PDF berhasil disimpan.") }
                .onFailure { onShowMessage(it.message ?: "Gagal menyimpan PDF.") }
        }
        pendingSaveFile = null
    }
    val saveCsvLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        val src = pendingSaveFile
        if (uri != null && src != null) {
            SchoolReportExportHelper.copyFileToUri(context, src, uri)
                .onSuccess { onShowMessage("File CSV Excel berhasil disimpan.") }
                .onFailure { onShowMessage(it.message ?: "Gagal menyimpan CSV.") }
        }
        pendingSaveFile = null
    }

    val unpaidByStudent = remember(invoices) {
        invoices.filter { !it.isPaidOrExempt }.groupBy { it.studentId }
    }

    PortalModalBottomSheet(
        onDismiss = onDismiss,
        title = "Rekapitulasi & Pengingat Tagihan",
        subtitle = "Ekspor PDF/Excel resmi & kirim pengingat WhatsApp / Buku Penghubung"
    ) {
        Text("Ekspor Laporan Resmi", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            Button(
                onClick = {
                    BillingPdfExportHelper.generateBillingRecapPdf(context, school, className, invoices, studentsById, onlyUnpaid = false)
                        .onSuccess { f -> SchoolReportExportHelper.shareExportFile(context, f, "application/pdf", "Bagikan Rekap Tagihan") }
                        .onFailure { onShowMessage(it.message ?: "Gagal membuat PDF.") }
                },
                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
            ) {
                Icon(Icons.Filled.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Share PDF")
            }
            OutlinedButton(
                onClick = {
                    BillingPdfExportHelper.generateBillingRecapPdf(context, school, className, invoices, studentsById, onlyUnpaid = true)
                        .onSuccess { f ->
                            pendingSaveFile = f
                            savePdfLauncher.launch(f.name)
                        }
                        .onFailure { onShowMessage(it.message ?: "Gagal membuat PDF Tunggakan.") }
                },
                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
            ) {
                Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("PDF Tunggakan")
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(
                onClick = {
                    val csv = BillingPdfExportHelper.buildBillingRecapCsv(school, className, invoices, studentsById)
                    runCatching {
                        val f = File(File(context.cacheDir, "exports").apply { mkdirs() }, "rekap_tagihan_${System.currentTimeMillis()}.csv")
                        f.writeText("\uFEFF$csv", Charsets.UTF_8)
                        f
                    }.onSuccess { f ->
                        pendingSaveFile = f
                        saveCsvLauncher.launch(f.name)
                    }.onFailure { onShowMessage(it.message ?: "Gagal membuat CSV.") }
                },
                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
            ) {
                Icon(Icons.Filled.TableChart, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Simpan Excel CSV")
            }
            OutlinedButton(
                onClick = {
                    BillingPdfExportHelper.generateBillingRecapPdf(context, school, className, invoices, studentsById, onlyUnpaid = false)
                        .onSuccess { f -> SchoolReportExportHelper.printPdfFile(context, f, "Rekap Tagihan $className") }
                        .onFailure { onShowMessage(it.message ?: "Gagal mencetak PDF.") }
                },
                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
            ) {
                Icon(Icons.Filled.Print, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Cetak PDF")
            }
        }

        HorizontalDivider()
        Text("Pengingat Siswa Belum Lunas (${unpaidByStudent.size})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        if (unpaidByStudent.isEmpty()) {
            EmptyStatePanel(
                icon = Icons.Filled.Verified,
                title = "Tidak Ada Tunggakan",
                message = "Seluruh tagihan siswa di kelas ini sudah lunas."
            )
        } else {
            unpaidByStudent.entries.forEach { (studentId, list) ->
                val student = studentsById[studentId]
                val totalRem = list.sumOf { it.remainingAmount }
                val stName = student?.name ?: list.firstOrNull()?.studentName.orEmpty()
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFFFFF1F2)),
                    border = BorderStroke(1.dp, Color(0xFFFECDD3)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(12.dp)) {
                        Row(horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(stName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text("${list.size} tagihan belum lunas", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Text(
                                text = formatRupiah(totalRem),
                                style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFamily),
                                fontWeight = FontWeight.ExtraBold,
                                color = StatusAlpha
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedButton(
                                onClick = {
                                    val msg = BillingFeatureHelpers.buildBillingWhatsAppReminder(
                                        schoolName = school.name,
                                        studentName = stName,
                                        className = student?.className ?: className,
                                        unpaidInvoices = list,
                                        config = config
                                    )
                                    BillingFeatureHelpers.openWhatsAppShare(context, "", msg)
                                        .onFailure { onShowMessage("WhatsApp tidak terpasang di perangkat ini.") }
                                },
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                            ) {
                                Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = null, modifier = Modifier.size(15.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Kirim WA")
                            }
                            if (student != null) {
                                Button(
                                    onClick = { onSendLiaisonReminder(student, list) },
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF047857)),
                                    modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.MenuBook, contentDescription = null, modifier = Modifier.size(15.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Penghubung")
                                }
                            }
                        }
                    }
                }
            }
        }
        OutlinedButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
            Text("Tutup")
        }
    }
}

@Composable
internal fun InvoicePaymentsDetailSheet(
    invoice: BillingInvoice,
    payments: List<BillingPayment>,
    student: Student?,
    school: SchoolTenant,
    config: SchoolBillingConfig,
    teacherName: String,
    onRecordPay: () -> Unit,
    onSendLiaisonReminder: () -> Unit,
    onPreviewImage: (String) -> Unit,
    onShowMessage: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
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

    PortalModalBottomSheet(
        onDismiss = onDismiss,
        title = invoice.title,
        subtitle = "${invoice.studentName} • ${BillingCategory.fromRaw(invoice.category).label}"
    ) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = Color(0xFFF8FAFC),
            border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(14.dp)) {
                Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                    Text("Nominal Tagihan", style = MaterialTheme.typography.bodySmall)
                    Text(formatRupiah(invoice.amount), fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMonoFamily))
                }
                if (invoice.discountAmount > 0L) {
                    Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text("Potongan (${invoice.discountReason.ifBlank { "Beasiswa" }})", style = MaterialTheme.typography.bodySmall, color = StatusHadir)
                        Text("-${formatRupiah(invoice.discountAmount)}", fontWeight = FontWeight.Bold, color = StatusHadir, style = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMonoFamily))
                    }
                }
                Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                    Text("Sudah Dibayar", style = MaterialTheme.typography.bodySmall)
                    Text(formatRupiah(invoice.paidAmount), fontWeight = FontWeight.Bold, color = Color(0xFF047857), style = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMonoFamily))
                }
                Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                    Text("Sisa Kekurangan", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                    Text(formatRupiah(invoice.remainingAmount), fontWeight = FontWeight.ExtraBold, color = if (invoice.remainingAmount > 0L) StatusAlpha else Color(0xFF047857), style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFamily))
                }
            }
        }

        if (!invoice.isPaidOrExempt) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Button(
                    onClick = onRecordPay,
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF047857)),
                    modifier = Modifier.weight(1.3f).heightIn(min = 48.dp)
                ) { Text("Catat Bayar / Cicil") }
                OutlinedButton(
                    onClick = onSendLiaisonReminder,
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Filled.NotificationsActive, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Ingatkan")
                }
            }
        }

        HorizontalDivider()
        Text("Riwayat Pembayaran & Kuitansi (${payments.size})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        if (payments.isEmpty()) {
            EmptyStatePanel(
                icon = Icons.Filled.ReceiptLong,
                title = "Belum Ada Pembayaran",
                message = "Pembayaran tunai, transfer, atau potong tabungan akan tercatat di sini."
            )
        } else {
            payments.forEach { pay ->
                val pStatus = BillingPaymentStatus.fromRaw(pay.status)
                val (sFg, sBg) = when (pStatus) {
                    BillingPaymentStatus.VERIFIED -> StatusHadir to StatusHadirBg
                    BillingPaymentStatus.PENDING -> StatusSakit to StatusSakitBg
                    BillingPaymentStatus.REJECTED -> StatusAlpha to StatusAlphaBg
                }
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(12.dp)) {
                        Row(horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(formatRupiah(pay.amount), style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFamily), fontWeight = FontWeight.ExtraBold)
                                Text(
                                    text = "${BillingPaymentMethod.fromRaw(pay.method).label} • ${BillingFeatureHelpers.formatDateIdShort(pay.paidAtKey)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            StatusPill(pStatus.label, sFg, sBg)
                        }
                        if (pay.receiptNumber.isNotBlank()) {
                            Text("No. Kuitansi: ${pay.receiptNumber}", style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily), color = Color(0xFF047857))
                        }
                        if (!pay.proofImageUrl.isNullOrBlank()) {
                            OutlinedButton(
                                onClick = { onPreviewImage(pay.proofImageUrl) },
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) { Text("Lihat Bukti Transfer") }
                        }
                        if (pStatus == BillingPaymentStatus.VERIFIED) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                Button(
                                    onClick = {
                                        BillingPdfExportHelper.generatePaymentReceiptPdf(context, school, student, invoice, pay, teacherName)
                                            .onSuccess { f -> SchoolReportExportHelper.shareExportFile(context, f, "application/pdf", "Bagikan Kuitansi") }
                                            .onFailure { onShowMessage(it.message ?: "Gagal membuat kuitansi.") }
                                    },
                                    modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                                ) {
                                    Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(15.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Share Kuitansi")
                                }
                                OutlinedButton(
                                    onClick = {
                                        BillingPdfExportHelper.generatePaymentReceiptPdf(context, school, student, invoice, pay, teacherName)
                                            .onSuccess { f ->
                                                pendingSaveFile = f
                                                savePdfLauncher.launch(f.name)
                                            }
                                            .onFailure { onShowMessage(it.message ?: "Gagal membuat kuitansi.") }
                                    },
                                    modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                                ) {
                                    Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(15.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Simpan PDF")
                                }
                            }
                        }
                    }
                }
            }
        }
        OutlinedButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
            Text("Tutup")
        }
    }
}
