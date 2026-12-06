package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.SavingsTransaction
import com.example.data.model.SavingsTxType
import com.example.data.model.Student
import com.example.data.model.UiState
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.PortalModalBottomSheet
import com.example.ui.components.StudentAvatar
import com.example.ui.components.formatRupiah
import com.example.ui.components.formatTimestampShort
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.StatusAlpha
import com.example.ui.theme.StatusAlphaBg
import com.example.ui.theme.StatusHadir
import com.example.ui.theme.StatusHadirBg

@Composable
fun SavingsScreen(
    studentsState: UiState<List<Student>>,
    transactionsState: UiState<List<SavingsTransaction>>,
    totalClassSavings: Long,
    onRecordSavings: (Student, SavingsTxType, Long, String?) -> Unit
) {
    val students = (studentsState as? UiState.Success)?.data.orEmpty()
    val transactions = (transactionsState as? UiState.Success)?.data.orEmpty()

    var dialogTarget by remember { mutableStateOf<Pair<Student, SavingsTxType>?>(null) }

    val totalDeposits = remember(transactions) {
        transactions.filter { it.txType == SavingsTxType.DEPOSIT.name }.sumOf { it.amount }
    }
    val totalWithdrawals = remember(transactions) {
        transactions.filter { it.txType == SavingsTxType.WITHDRAWAL.name }.sumOf { it.amount }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Total Class Savings Banner
        item {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.linearGradient(
                                colors = listOf(
                                    MaterialTheme.colorScheme.primaryContainer,
                                    MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.85f)
                                )
                            )
                        )
                        .padding(18.dp)
                ) {
                    Column {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Total Tabungan Kelas",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Icon(
                                imageVector = Icons.Filled.Savings,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = formatRupiah(totalClassSavings),
                            style = MaterialTheme.typography.displaySmall.copy(fontFamily = JetBrainsMonoFamily),
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                            Text(
                                text = "Masuk: ${formatRupiah(totalDeposits)}",
                                style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFamily),
                                color = StatusHadir
                            )
                            Text(
                                text = "Keluar: ${formatRupiah(totalWithdrawals)}",
                                style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFamily),
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                    }
                }
            }
        }

        // 2. Per-student savings cards
        item {
            Text(
                text = "Saldo Tabungan per Siswa",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
        }

        if (students.isEmpty()) {
            item {
                EmptyStatePanel(
                    icon = Icons.Filled.AccountBalanceWallet,
                    title = "Belum Ada Buku Tabungan",
                    message = "Tambahkan siswa di Beranda untuk mulai mencatat setoran dan penarikan tabungan."
                )
            }
        } else {
            items(students, key = { "sav_${it.id}" }) { student ->
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            StudentAvatar(name = student.name)
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = student.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "Wali: ${student.parentName}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = formatRupiah(student.savingsBalance),
                                style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFamily),
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            FilledTonalButton(
                                onClick = { dialogTarget = student to SavingsTxType.DEPOSIT },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("deposit_btn_${student.id}")
                            ) {
                                Icon(Icons.Filled.ArrowDownward, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Setor")
                            }
                            OutlinedButton(
                                onClick = { dialogTarget = student to SavingsTxType.WITHDRAWAL },
                                enabled = student.savingsBalance >= 100L,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("withdraw_btn_${student.id}")
                            ) {
                                Icon(Icons.Filled.Remove, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Tarik")
                            }
                        }
                    }
                }
            }
        }

        // 3. Recent Transactions Ledger
        item {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Riwayat Mutasi Terbaru",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
        }

        if (transactions.isEmpty()) {
            item {
                Text(
                    text = "Belum ada transaksi tabungan tercatat.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            items(transactions.take(15), key = { it.id }) { tx ->
                val isDeposit = tx.txType == SavingsTxType.DEPOSIT.name
                val fg = if (isDeposit) StatusHadir else StatusAlpha
                val bg = if (isDeposit) StatusHadirBg else StatusAlphaBg

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(bg),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (isDeposit) Icons.Filled.ArrowDownward else Icons.Filled.ArrowUpward,
                                contentDescription = null,
                                tint = fg,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = tx.studentName,
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                text = (tx.note ?: if (isDeposit) "Setoran tabungan" else "Penarikan tabungan") +
                                        " • ${formatTimestampShort(tx.createdAt)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Text(
                            text = (if (isDeposit) "+ " else "- ") + formatRupiah(tx.amount),
                            style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMonoFamily),
                            color = fg,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }

    dialogTarget?.let { (student, txType) ->
        SavingsTransactionDialog(
            student = student,
            txType = txType,
            onDismiss = { dialogTarget = null },
            onConfirm = { amount, note ->
                onRecordSavings(student, txType, amount, note)
                dialogTarget = null
            }
        )
    }
}

@Composable
private fun SavingsTransactionDialog(
    student: Student,
    txType: SavingsTxType,
    onDismiss: () -> Unit,
    onConfirm: (Long, String?) -> Unit
) {
    var amountText by remember { mutableStateOf("10000") }
    var note by remember { mutableStateOf("") }
    val amount = amountText.toLongOrNull() ?: 0L
    val isValid = amount >= 100L && (txType == SavingsTxType.DEPOSIT || amount <= student.savingsBalance)

    PortalModalBottomSheet(
        onDismiss = onDismiss,
        title = "${txType.label} Tabungan",
        subtitle = "${student.name} • Saldo saat ini: ${formatRupiah(student.savingsBalance)}"
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(5000L, 10000L, 25000L, 50000L).forEach { preset ->
                FilledTonalButton(
                    onClick = { amountText = preset.toString() },
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text("${preset / 1000}rb", style = MaterialTheme.typography.labelSmall)
                }
            }
        }
        OutlinedTextField(
            value = amountText,
            onValueChange = { amountText = it.filter { ch -> ch.isDigit() }.take(9) },
            label = { Text("Nominal (Rp)") },
            singleLine = true,
            isError = !isValid,
            supportingText = {
                if (txType == SavingsTxType.WITHDRAWAL && amount > student.savingsBalance) {
                    Text("Melebihi saldo tersedia")
                } else if (amount < 100L) {
                    Text("Minimal Rp 100")
                }
            },
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = note,
            onValueChange = { note = it },
            label = { Text("Keterangan (opsional)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            OutlinedButton(
                onClick = onDismiss,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
            ) {
                Text("Batal")
            }
            Button(
                onClick = { onConfirm(amount, note.ifBlank { null }) },
                enabled = isValid,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
            ) {
                Text("Catat ${txType.label}")
            }
        }
    }
}
