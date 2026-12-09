package com.example.ui.screens

import androidx.annotation.DrawableRes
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.School
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.SavingsTransaction
import com.example.data.model.SavingsTxType
import com.example.data.model.Student
import com.example.data.model.UiState
import com.example.ui.components.formatRupiah
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.StatusAlpha
import com.example.ui.theme.StatusAlphaBg

private sealed interface SavingsActiveSheet {
    data class Transaction(val txType: SavingsTxType, val initialStudent: Student? = null) : SavingsActiveSheet
    data object StudentBalances : SavingsActiveSheet
    data object HistoryLog : SavingsActiveSheet
}

@Composable
fun SavingsScreen(
    schoolName: String,
    className: String,
    todayLabel: String,
    studentsState: UiState<List<Student>>,
    transactionsState: UiState<List<SavingsTransaction>>,
    totalClassSavings: Long,
    onBack: () -> Unit,
    onRecordSavings: (Student, SavingsTxType, Long, String?) -> Unit,
    onDeleteSavings: (SavingsTransaction) -> Unit
) {
    val students = (studentsState as? UiState.Success)?.data.orEmpty()
    val transactions = (transactionsState as? UiState.Success)?.data.orEmpty()

    var activeSheet by remember { mutableStateOf<SavingsActiveSheet?>(null) }

    val totalDeposits = remember(transactions) {
        transactions.filter { it.txType == SavingsTxType.DEPOSIT.name }.sumOf { it.amount }
    }
    val totalWithdrawals = remember(transactions) {
        transactions.filter { it.txType == SavingsTxType.WITHDRAWAL.name }.sumOf { it.amount }
    }

    val warmCreamBg = Color(0xFFFDFCFB)
    val warmHeroStart = Color(0xFF047857)
    val warmHeroMid = Color(0xFF0F766E)
    val warmHeroEnd = Color(0xFFB45309)

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(warmCreamBg),
        contentPadding = PaddingValues(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Warm Emerald-to-Amber Curved Hero Header + Notice Card
        item {
            Box(modifier = Modifier.fillMaxWidth()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(212.dp)
                        .background(
                            Brush.linearGradient(
                                colors = listOf(
                                    warmHeroStart,
                                    warmHeroMid,
                                    warmHeroEnd
                                )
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
                    // Top action bar: Close (X), School Badge Pill, Quick Add (+)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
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
                                .testTag("savings_back_button")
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
                                    text = "${schoolName.uppercase()} • ${className.uppercase()}",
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
                                .clickable {
                                    activeSheet = SavingsActiveSheet.Transaction(SavingsTxType.DEPOSIT)
                                }
                                .testTag("savings_quick_add_button")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Filled.Add,
                                    contentDescription = "Catat Setoran Cepat",
                                    tint = Color(0xFFB45309),
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    // Hero Title Row with Cartoon Icon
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
                                    painter = painterResource(id = R.drawable.img_savings_deposit),
                                    contentDescription = "Tabungan Siswa",
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier.size(46.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Tabungan Siswa",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Saldo: ${formatRupiah(totalClassSavings)} • ${students.size} Siswa ($className)",
                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFamily),
                                color = Color(0xFFFDE68A),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    // Info / Access Notice Card
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = Color(0xFFFFFBEB)),
                        border = BorderStroke(1.dp, Color(0xFFFDE68A)),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.Top,
                            modifier = Modifier.padding(14.dp)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = Color(0xFFFEF3C7),
                                modifier = Modifier.size(34.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Filled.Lock,
                                        contentDescription = null,
                                        tint = Color(0xFFB45309),
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = Color(0xFFD97706)
                                    ) {
                                        Text(
                                            text = "TERCATAT RAPI",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = Color(0xFF047857)
                                    ) {
                                        Text(
                                            text = "AKSES WALI KELAS",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = "Catatan tabungan kelas dikelola langsung oleh Wali Kelas dan terhubung ke masing-masing buku tabungan siswa secara transparan.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFF78350F)
                                )
                            }
                        }
                    }
                }
            }
        }

        // 2. Total Saldo Summary Card with 3 Metric Boxes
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
                                text = "Total Saldo Tabungan Kelas",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = formatRupiah(totalClassSavings),
                                style = MaterialTheme.typography.headlineMedium.copy(fontFamily = JetBrainsMonoFamily),
                                fontWeight = FontWeight.ExtraBold,
                                color = Color(0xFF9A3412),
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
                                    imageVector = Icons.Filled.AccountBalanceWallet,
                                    contentDescription = null,
                                    tint = Color(0xFFB45309),
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "${students.size} Siswa",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF78350F)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        SavingsMetricBox(
                            value = formatRupiah(totalDeposits),
                            label = "Pemasukan (+)",
                            valueColor = Color(0xFF047857),
                            containerColor = Color(0xFFECFDF5),
                            modifier = Modifier.weight(1f)
                        )
                        SavingsMetricBox(
                            value = formatRupiah(totalWithdrawals),
                            label = "Pengeluaran (-)",
                            valueColor = StatusAlpha,
                            containerColor = StatusAlphaBg,
                            modifier = Modifier.weight(1f)
                        )
                        SavingsMetricBox(
                            value = "${transactions.size}",
                            label = "Transaksi",
                            valueColor = Color(0xFFB45309),
                            containerColor = Color(0xFFFEF3C7),
                            modifier = Modifier.weight(0.78f)
                        )
                    }
                }
            }
        }

        // 3. 2x2 Interactive Sub-Menu Grid Cards
        item {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    SavingsSubMenuCard(
                        title = "Titip Masuk (+)",
                        subtitle = "Catat Uang Tabungan",
                        badgeText = "Pemasukan",
                        imageRes = R.drawable.img_savings_deposit,
                        cardBg = Color(0xFFECFDF5),
                        cardBorder = Color(0xFFA7F3D0),
                        badgeBg = Color(0xFFD1FAE5),
                        badgeColor = Color(0xFF047857),
                        onClick = { activeSheet = SavingsActiveSheet.Transaction(SavingsTxType.DEPOSIT) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("savings_menu_deposit")
                    )
                    SavingsSubMenuCard(
                        title = "Pengeluaran (-)",
                        subtitle = "Ambil & Keperluan",
                        badgeText = "Ambil Uang",
                        imageRes = R.drawable.img_savings_withdraw,
                        cardBg = Color(0xFFFFF1F2),
                        cardBorder = Color(0xFFFECDD3),
                        badgeBg = Color(0xFFFFE4E6),
                        badgeColor = StatusAlpha,
                        onClick = { activeSheet = SavingsActiveSheet.Transaction(SavingsTxType.WITHDRAWAL) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("savings_menu_withdraw")
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    SavingsSubMenuCard(
                        title = "Saldo Per Siswa",
                        subtitle = "Daftar Tabungan Kelas",
                        badgeText = "${students.size} Siswa",
                        imageRes = R.drawable.img_savings_students,
                        cardBg = Color(0xFFFFFBEB),
                        cardBorder = Color(0xFFFDE68A),
                        badgeBg = Color(0xFFFEF3C7),
                        badgeColor = Color(0xFFB45309),
                        onClick = { activeSheet = SavingsActiveSheet.StudentBalances },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("savings_menu_students")
                    )
                    SavingsSubMenuCard(
                        title = "Riwayat & Log",
                        subtitle = "Mutasi, Batal & Hapus",
                        badgeText = "${transactions.size} Log",
                        imageRes = R.drawable.img_savings_history,
                        cardBg = Color(0xFFF5F3FF),
                        cardBorder = Color(0xFFDDD6FE),
                        badgeBg = Color(0xFFEDE9FE),
                        badgeColor = Color(0xFF4338CA),
                        onClick = { activeSheet = SavingsActiveSheet.HistoryLog },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("savings_menu_history")
                    )
                }
            }
        }
    }

    when (val sheet = activeSheet) {
        is SavingsActiveSheet.Transaction -> {
            SavingsTransactionBottomSheet(
                students = students,
                initialTxType = sheet.txType,
                initialStudent = sheet.initialStudent,
                todayLabel = todayLabel,
                onDismiss = { activeSheet = null },
                onConfirm = { student, txType, amount, note ->
                    onRecordSavings(student, txType, amount, note)
                    activeSheet = null
                }
            )
        }

        SavingsActiveSheet.StudentBalances -> {
            StudentBalancesBottomSheet(
                students = students,
                onDismiss = { activeSheet = null },
                onQuickAction = { student, txType ->
                    activeSheet = SavingsActiveSheet.Transaction(txType, student)
                }
            )
        }

        SavingsActiveSheet.HistoryLog -> {
            SavingsHistoryBottomSheet(
                transactions = transactions,
                onDismiss = { activeSheet = null },
                onDeleteTransaction = onDeleteSavings
            )
        }

        null -> Unit
    }
}

@Composable
private fun SavingsMetricBox(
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
private fun SavingsSubMenuCard(
    title: String,
    subtitle: String,
    badgeText: String,
    @DrawableRes imageRes: Int,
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
                modifier = Modifier.size(64.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Image(
                        painter = painterResource(id = imageRes),
                        contentDescription = title,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.size(52.dp)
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
            Spacer(modifier = Modifier.height(10.dp))
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = badgeBg
            ) {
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
