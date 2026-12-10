package com.example.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.FactCheck
import androidx.compose.material.icons.filled.Payment
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.billing.BillingFeatureHelpers
import com.example.data.model.BillingCategory
import com.example.data.model.BillingInvoice
import com.example.data.model.BillingPayment
import com.example.data.model.BillingPaymentMethod
import com.example.data.model.BillingPaymentStatus
import com.example.data.model.BillingStatus
import com.example.data.model.BillingSummary
import com.example.data.model.BillingTariffPreset
import com.example.data.model.SchoolBillingConfig
import com.example.data.model.SchoolTenant
import com.example.data.model.Student
import com.example.data.model.UiState
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.StatusPill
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

private sealed interface BillingActiveSheet {
    data object CreateInvoice : BillingActiveSheet
    data object GenerateMonthlySpp : BillingActiveSheet
    data class RecordPayment(val initialInvoice: BillingInvoice? = null) : BillingActiveSheet
    data object VerifyTransfers : BillingActiveSheet
    data object Config : BillingActiveSheet
    data object RecapAndReminder : BillingActiveSheet
    data class InvoiceDetail(val invoiceId: String) : BillingActiveSheet
}

@Composable
fun BillingScreen(
    school: SchoolTenant,
    className: String,
    teacherName: String,
    studentsState: UiState<List<Student>>,
    invoicesState: UiState<List<BillingInvoice>>,
    payments: List<BillingPayment>,
    config: SchoolBillingConfig,
    summary: BillingSummary,
    onBack: () -> Unit,
    onCreateInvoices: (
        targetStudents: List<Student>,
        category: BillingCategory,
        title: String,
        periodKey: String,
        dueDateKey: String,
        amount: Long,
        discountByStudentId: Map<String, Pair<Long, String>>,
        allowInstallment: Boolean,
        notes: String,
        skipExistingSamePeriodSpp: Boolean
    ) -> Unit,
    onRecordPayment: (
        invoice: BillingInvoice,
        student: Student?,
        amount: Long,
        method: BillingPaymentMethod,
        payerName: String,
        notes: String
    ) -> Unit,
    onVerifyPayment: (BillingPayment, BillingInvoice) -> Unit,
    onRejectPayment: (BillingPayment, String) -> Unit,
    onDeleteInvoice: (String) -> Unit,
    onSaveConfig: (
        bankName: String,
        accountNumber: String,
        accountHolder: String,
        defaultSppAmount: Long,
        tariffs: List<BillingTariffPreset>,
        reminderTemplate: String,
        qrisBytes: Pair<ByteArray, String>?
    ) -> Unit,
    onSendLiaisonReminder: (Student, String, String) -> Unit,
    onShowMessage: (String) -> Unit
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val students = (studentsState as? UiState.Success)?.data.orEmpty()
    val invoices = (invoicesState as? UiState.Success)?.data.orEmpty()
    val studentsById = remember(students) { students.associateBy { it.id } }
    val invoicesById = remember(invoices) { invoices.associateBy { it.id } }
    val paymentsByInvoice = remember(payments) { payments.groupBy { it.invoiceId } }
    val pendingPayments = remember(payments) {
        payments.filter { it.status == BillingPaymentStatus.PENDING.name }
    }

    var activeSheet by remember { mutableStateOf<BillingActiveSheet?>(null) }
    var searchQuery by remember { mutableStateOf("") }
    var statusFilter by remember { mutableStateOf("ALL") }
    var categoryFilter by remember { mutableStateOf("ALL") }
    var previewImageUrl by remember { mutableStateOf<String?>(null) }
    var invoiceToDelete by remember { mutableStateOf<BillingInvoice?>(null) }

    val filteredInvoices = remember(invoices, paymentsByInvoice, searchQuery, statusFilter, categoryFilter) {
        val q = searchQuery.trim()
        invoices.filter { inv ->
            val effStatus = BillingFeatureHelpers.effectiveInvoiceStatus(inv, paymentsByInvoice[inv.id].orEmpty())
            val matchesSearch = q.isEmpty() ||
                inv.studentName.contains(q, ignoreCase = true) ||
                inv.title.contains(q, ignoreCase = true)
            val matchesStatus = when (statusFilter) {
                "ALL" -> true
                "UNPAID_ALL" -> effStatus == BillingStatus.UNPAID || effStatus == BillingStatus.PARTIAL || effStatus == BillingStatus.PENDING_VERIFY
                else -> effStatus.name == statusFilter
            }
            val matchesCategory = categoryFilter == "ALL" || inv.category == categoryFilter
            matchesSearch && matchesStatus && matchesCategory
        }
    }

    val currentPeriodLabel = remember {
        BillingFeatureHelpers.formatPeriodLabel(BillingFeatureHelpers.currentMonthPeriodKey())
    }

    val warmCreamBg = Color(0xFFFDFCFB)
    val warmHeroStart = Color(0xFF047857)
    val warmHeroMid = Color(0xFF0F766E)
    val warmHeroEnd = Color(0xFFB45309)

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(warmCreamBg),
        contentPadding = PaddingValues(bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Curved Emerald-to-Amber Hero Header matching SavingsScreen & Teacher Home
        item {
            Box(modifier = Modifier.fillMaxWidth()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(194.dp)
                        .background(
                            Brush.linearGradient(
                                colors = listOf(warmHeroStart, warmHeroMid, warmHeroEnd)
                            )
                        )
                ) {
                    Surface(
                        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                        color = warmCreamBg,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .height(26.dp)
                    ) {}
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = Color.White,
                            shadowElevation = 3.dp,
                            modifier = Modifier
                                .size(44.dp)
                                .minimumInteractiveComponentSize()
                                .clip(CircleShape)
                                .clickable(onClick = onBack)
                                .testTag("billing_back_button")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = "Kembali ke Beranda",
                                    tint = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = Color.Black.copy(alpha = 0.34f),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
                            modifier = Modifier.weight(1f)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.School,
                                    contentDescription = null,
                                    tint = Color(0xFFFDE68A),
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "${school.name.uppercase()} • ${className.uppercase()}",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Surface(
                            shape = CircleShape,
                            color = Color.White,
                            shadowElevation = 3.dp,
                            modifier = Modifier
                                .size(44.dp)
                                .minimumInteractiveComponentSize()
                                .clip(CircleShape)
                                .clickable { activeSheet = BillingActiveSheet.Config }
                                .testTag("billing_config_button")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Filled.Settings,
                                    contentDescription = "Pengaturan Rekening & QRIS",
                                    tint = Color(0xFF047857),
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }

                        Surface(
                            shape = CircleShape,
                            color = Color.White,
                            shadowElevation = 3.dp,
                            modifier = Modifier
                                .size(44.dp)
                                .minimumInteractiveComponentSize()
                                .clip(CircleShape)
                                .clickable { activeSheet = BillingActiveSheet.CreateInvoice }
                                .testTag("billing_quick_add_button")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Filled.Add,
                                    contentDescription = "Buat Tagihan Baru",
                                    tint = Color(0xFFB45309),
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = Color(0xFFFFFBEB),
                            border = BorderStroke(2.dp, Color(0xFFFDE68A)),
                            shadowElevation = 4.dp,
                            modifier = Modifier.size(56.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Image(
                                    painter = painterResource(id = R.drawable.img_menu_tagihan_1796871319208),
                                    contentDescription = "Tagihan & SPP",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(50.dp)
                                        .clip(CircleShape)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Tagihan & SPP",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Terkumpul ${formatRupiah(summary.totalCollected)} • ${students.size} Siswa",
                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFamily),
                                color = Color(0xFFFDE68A),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        // 2. 3-Metric Summary Card
        item {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                border = BorderStroke(1.dp, Color(0xFFE6ECE8)),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Ringkasan Administrasi Kelas",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = formatRupiah(summary.totalCollected),
                                style = MaterialTheme.typography.headlineSmall.copy(fontFamily = JetBrainsMonoFamily),
                                fontWeight = FontWeight.ExtraBold,
                                color = Color(0xFF047857),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color(0xFFFEF3C7)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.ReceiptLong,
                                    contentDescription = null,
                                    tint = Color(0xFFB45309),
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "${summary.paidInvoicesCount} Lunas",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF78350F)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        BillingMetricBox(
                            value = formatRupiah(summary.totalCollected),
                            label = "Terkumpul",
                            valueColor = Color(0xFF047857),
                            containerColor = Color(0xFFECFDF5),
                            modifier = Modifier.weight(1f)
                        )
                        BillingMetricBox(
                            value = formatRupiah(summary.totalUnpaidRemaining),
                            label = "Tunggakan",
                            valueColor = StatusAlpha,
                            containerColor = StatusAlphaBg,
                            modifier = Modifier.weight(1f)
                        )
                        BillingMetricBox(
                            value = "${summary.pendingVerifyCount}",
                            label = "Verifikasi",
                            valueColor = Color(0xFFB45309),
                            containerColor = Color(0xFFFEF3C7),
                            modifier = Modifier.weight(0.75f)
                        )
                    }
                }
            }
        }

        // 3. 2x2 Pastel Quick-Action Grid (matching SavingsScreen)
        item {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    BillingSubMenuCard(
                        title = "Buat Tagihan (+)",
                        subtitle = "SPP, Gedung & Iuran",
                        badgeText = "Terbitkan",
                        icon = Icons.Filled.Add,
                        cardBg = Color(0xFFECFDF5),
                        cardBorder = Color(0xFFA7F3D0),
                        badgeBg = Color(0xFFD1FAE5),
                        badgeColor = Color(0xFF047857),
                        onClick = { activeSheet = BillingActiveSheet.CreateInvoice },
                        modifier = Modifier.weight(1f).testTag("billing_menu_create")
                    )
                    BillingSubMenuCard(
                        title = "Catat Bayar / Cicil",
                        subtitle = "Tunai & Potong Tabungan",
                        badgeText = "${summary.unpaidInvoicesCount} Aktif",
                        icon = Icons.Filled.Payment,
                        cardBg = Color(0xFFF0F9FF),
                        cardBorder = Color(0xFFBAE6FD),
                        badgeBg = Color(0xFFE0F2FE),
                        badgeColor = Color(0xFF0369A1),
                        onClick = { activeSheet = BillingActiveSheet.RecordPayment(null) },
                        modifier = Modifier.weight(1f).testTag("billing_menu_pay")
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    BillingSubMenuCard(
                        title = "Verifikasi Transfer",
                        subtitle = "Cek Bukti & QRIS Wali",
                        badgeText = if (pendingPayments.isNotEmpty()) "${pendingPayments.size} Menunggu" else "Kosong",
                        icon = Icons.Filled.FactCheck,
                        cardBg = Color(0xFFFFFBEB),
                        cardBorder = Color(0xFFFDE68A),
                        badgeBg = if (pendingPayments.isNotEmpty()) Color(0xFFFDE68A) else Color(0xFFFEF3C7),
                        badgeColor = Color(0xFFB45309),
                        onClick = { activeSheet = BillingActiveSheet.VerifyTransfers },
                        modifier = Modifier.weight(1f).testTag("billing_menu_verify")
                    )
                    BillingSubMenuCard(
                        title = "Rekap & Kirim WA",
                        subtitle = "PDF, CSV & Pengingat",
                        badgeText = "Ekspor",
                        icon = Icons.Filled.Assessment,
                        cardBg = Color(0xFFF5F3FF),
                        cardBorder = Color(0xFFDDD6FE),
                        badgeBg = Color(0xFFEDE9FE),
                        badgeColor = Color(0xFF4338CA),
                        onClick = { activeSheet = BillingActiveSheet.RecapAndReminder },
                        modifier = Modifier.weight(1f).testTag("billing_menu_recap")
                    )
                }

                // 1-Tap Terbitkan SPP Bulanan Banner
                Button(
                    onClick = { activeSheet = BillingActiveSheet.GenerateMonthlySpp },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF047857)),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 50.dp)
                        .testTag("billing_generate_monthly_spp_btn")
                ) {
                    Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Terbitkan SPP Bulan Ini ($currentPeriodLabel)")
                }
            }
        }

        // 4. Search & Filters
        item {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
            ) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Cari nama siswa atau nama tagihan...") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Filled.Close, contentDescription = "Bersihkan pencarian")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth().testTag("billing_search_input")
                )

                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val statusItems = listOf(
                        "ALL" to "Semua (${invoices.size})",
                        "UNPAID_ALL" to "Belum Lunas (${summary.unpaidInvoicesCount})",
                        BillingStatus.PENDING_VERIFY.name to "Verifikasi (${summary.pendingVerifyCount})",
                        BillingStatus.PARTIAL.name to "Cicilan",
                        BillingStatus.PAID.name to "Lunas (${summary.paidInvoicesCount})"
                    )
                    items(statusItems, key = { it.first }) { (key, label) ->
                        FilterChip(
                            selected = statusFilter == key,
                            onClick = { statusFilter = key },
                            label = { Text(label) }
                        )
                    }
                }

                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(
                            selected = categoryFilter == "ALL",
                            onClick = { categoryFilter = "ALL" },
                            label = { Text("Semua Kategori") }
                        )
                    }
                    items(BillingCategory.entries, key = { it.name }) { cat ->
                        FilterChip(
                            selected = categoryFilter == cat.name,
                            onClick = { categoryFilter = cat.name },
                            label = { Text(cat.shortLabel) }
                        )
                    }
                }
            }
        }

        // 5. Invoice List
        if (filteredInvoices.isEmpty()) {
            item {
                EmptyStatePanel(
                    icon = Icons.Filled.AccountBalanceWallet,
                    title = "Belum Ada Data Tagihan",
                    message = "Gunakan tombol Buat Tagihan atau Terbitkan SPP Bulan Ini untuk menambahkan tagihan kelas.",
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }
        } else {
            items(filteredInvoices, key = { "inv_${it.id}" }) { inv ->
                val student = studentsById[inv.studentId]
                val invPayments = paymentsByInvoice[inv.id].orEmpty()
                val effStatus = BillingFeatureHelpers.effectiveInvoiceStatus(inv, invPayments)
                val cat = BillingCategory.fromRaw(inv.category)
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
                    onClick = { activeSheet = BillingActiveSheet.InvoiceDetail(inv.id) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .testTag("billing_invoice_card_${inv.id}")
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(14.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.weight(1f)) {
                                StatusPill(cat.shortLabel, StatusIzin, StatusIzinBg)
                                StatusPill(effStatus.label, sFg, sBg)
                            }
                            IconButton(
                                onClick = { invoiceToDelete = inv },
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.DeleteOutline,
                                    contentDescription = "Hapus tagihan ${inv.studentName}",
                                    tint = Color(0xFF94A3B8),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(inv.studentName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text(inv.title, style = MaterialTheme.typography.bodyMedium, color = Color(0xFF334155))
                                if (inv.dueDateKey.isNotBlank()) {
                                    Text(
                                        text = "Jatuh tempo: ${BillingFeatureHelpers.formatDateIdShort(inv.dueDateKey)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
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
                                    text = if (inv.isPaidOrExempt) "Total Lunas" else "Sisa tagihan",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        if (inv.discountAmount > 0L) {
                            Text(
                                text = "Beasiswa / Keringanan: -${formatRupiah(inv.discountAmount)} (${inv.discountReason.ifBlank { "Potongan" }})",
                                style = MaterialTheme.typography.labelSmall,
                                color = StatusHadir,
                                fontWeight = FontWeight.SemiBold
                            )
                        }

                        if (inv.paidAmount > 0L && !inv.isPaidOrExempt) {
                            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                    Text("Terbayar: ${formatRupiah(inv.paidAmount)}", style = MaterialTheme.typography.labelSmall, color = Color(0xFF047857))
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

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            if (!inv.isPaidOrExempt) {
                                Button(
                                    onClick = { activeSheet = BillingActiveSheet.RecordPayment(inv) },
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF047857)),
                                    modifier = Modifier.weight(1.2f).heightIn(min = 48.dp)
                                ) {
                                    Text("Catat Bayar")
                                }
                                OutlinedButton(
                                    onClick = {
                                        val msg = BillingFeatureHelpers.buildBillingWhatsAppReminder(
                                            schoolName = school.name,
                                            studentName = inv.studentName,
                                            className = student?.className ?: className,
                                            unpaidInvoices = listOf(inv),
                                            config = config
                                        )
                                        BillingFeatureHelpers.openWhatsAppShare(context, "", msg)
                                            .onFailure { onShowMessage("WhatsApp tidak tersedia di perangkat.") }
                                    },
                                    modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = null, modifier = Modifier.size(15.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("WA Wali")
                                }
                            } else {
                                OutlinedButton(
                                    onClick = { activeSheet = BillingActiveSheet.InvoiceDetail(inv.id) },
                                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                                ) {
                                    Icon(Icons.Filled.ReceiptLong, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Lihat Detail & Kuitansi PDF")
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    when (val sheet = activeSheet) {
        BillingActiveSheet.CreateInvoice -> {
            CreateBillingInvoiceSheet(
                students = students,
                config = config,
                onDismiss = { activeSheet = null },
                onSubmit = { target, cat, title, period, due, amt, discMap, allowInst, notes ->
                    onCreateInvoices(target, cat, title, period, due, amt, discMap, allowInst, notes, false)
                    activeSheet = null
                }
            )
        }

        BillingActiveSheet.GenerateMonthlySpp -> {
            GenerateMonthlySppSheet(
                students = students,
                existingInvoices = invoices,
                config = config,
                onDismiss = { activeSheet = null },
                onConfirm = { period, due, amt, skipExisting, notes ->
                    val title = "SPP ${BillingFeatureHelpers.formatPeriodLabel(period)}"
                    onCreateInvoices(
                        students,
                        BillingCategory.SPP,
                        title,
                        period,
                        due,
                        amt,
                        emptyMap(),
                        false,
                        notes,
                        skipExisting
                    )
                    activeSheet = null
                }
            )
        }

        is BillingActiveSheet.RecordPayment -> {
            val unpaidList = remember(invoices) { invoices.filter { !it.isPaidOrExempt } }
            RecordBillingPaymentSheet(
                unpaidInvoices = unpaidList,
                students = students,
                initialInvoice = sheet.initialInvoice,
                onDismiss = { activeSheet = null },
                onConfirm = { inv, st, amt, method, payer, notes ->
                    onRecordPayment(inv, st, amt, method, payer, notes)
                    activeSheet = null
                }
            )
        }

        BillingActiveSheet.VerifyTransfers -> {
            VerifyTransferPaymentsSheet(
                pendingPayments = pendingPayments,
                invoicesById = invoicesById,
                studentsById = studentsById,
                onDismiss = { activeSheet = null },
                onPreviewImage = { url -> previewImageUrl = url },
                onApprove = onVerifyPayment,
                onReject = onRejectPayment
            )
        }

        BillingActiveSheet.Config -> {
            BillingConfigSheet(
                config = config,
                onDismiss = { activeSheet = null },
                onPreviewImage = { url -> previewImageUrl = url },
                onShowMessage = onShowMessage,
                onSave = { bank, acc, holder, sppAmt, tariffs, tmpl, qris ->
                    onSaveConfig(bank, acc, holder, sppAmt, tariffs, tmpl, qris)
                    activeSheet = null
                }
            )
        }

        BillingActiveSheet.RecapAndReminder -> {
            BillingRecapAndReminderSheet(
                school = school,
                className = className,
                invoices = invoices,
                students = students,
                config = config,
                onSendLiaisonReminder = { st, list ->
                    val firstInv = list.firstOrNull()
                    if (firstInv != null) {
                        val (title, body) = BillingFeatureHelpers.buildLiaisonReminderContent(firstInv, config)
                        onSendLiaisonReminder(st, title, body)
                    }
                },
                onShowMessage = onShowMessage,
                onDismiss = { activeSheet = null }
            )
        }

        is BillingActiveSheet.InvoiceDetail -> {
            val freshInv = invoicesById[sheet.invoiceId]
            if (freshInv != null) {
                val st = studentsById[freshInv.studentId]
                val invPayments = paymentsByInvoice[freshInv.id].orEmpty()
                InvoicePaymentsDetailSheet(
                    invoice = freshInv,
                    payments = invPayments,
                    student = st,
                    school = school,
                    config = config,
                    teacherName = teacherName,
                    onRecordPay = { activeSheet = BillingActiveSheet.RecordPayment(freshInv) },
                    onSendLiaisonReminder = {
                        if (st != null) {
                            val (t, b) = BillingFeatureHelpers.buildLiaisonReminderContent(freshInv, config)
                            onSendLiaisonReminder(st, t, b)
                        } else {
                            onShowMessage("Data siswa tidak ditemukan.")
                        }
                    },
                    onPreviewImage = { url -> previewImageUrl = url },
                    onShowMessage = onShowMessage,
                    onDismiss = { activeSheet = null }
                )
            } else {
                activeSheet = null
            }
        }

        null -> Unit
    }

    if (!previewImageUrl.isNullOrBlank()) {
        LiaisonImagePreviewDialog(
            imageUrl = previewImageUrl!!,
            onDismiss = { previewImageUrl = null }
        )
    }

    invoiceToDelete?.let { inv ->
        AlertDialog(
            onDismissRequest = { invoiceToDelete = null },
            title = { Text("Hapus Tagihan?") },
            text = { Text("Tagihan \"${inv.title}\" milik ${inv.studentName} akan dihapus dari daftar.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteInvoice(inv.id)
                        invoiceToDelete = null
                    }
                ) { Text("Hapus", color = StatusAlpha, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { invoiceToDelete = null }) { Text("Batal") }
            }
        )
    }
}

@Composable
private fun BillingMetricBox(
    value: String,
    label: String,
    valueColor: Color,
    containerColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = containerColor,
        modifier = modifier
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 10.dp)
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFamily),
                fontWeight = FontWeight.ExtraBold,
                color = valueColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = valueColor.copy(alpha = 0.9f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun BillingSubMenuCard(
    title: String,
    subtitle: String,
    badgeText: String,
    icon: ImageVector,
    cardBg: Color,
    cardBorder: Color,
    badgeBg: Color,
    badgeColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = cardBg),
        border = BorderStroke(1.2.dp, cardBorder),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 14.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = Color.White,
                shadowElevation = 2.dp,
                modifier = Modifier.size(54.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = title,
                        tint = badgeColor,
                        modifier = Modifier.size(28.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(8.dp))
            Surface(shape = RoundedCornerShape(8.dp), color = badgeBg) {
                Text(
                    text = badgeText,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = badgeColor,
                    maxLines = 1,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }
    }
}
