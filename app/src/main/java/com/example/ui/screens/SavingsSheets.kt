package com.example.ui.screens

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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.RemoveCircle
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.SavingsTransaction
import com.example.data.model.SavingsTxType
import com.example.data.model.Student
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SavingsTransactionBottomSheet(
    students: List<Student>,
    initialTxType: SavingsTxType,
    initialStudent: Student?,
    todayLabel: String,
    onDismiss: () -> Unit,
    onConfirm: (Student, SavingsTxType, Long, String?) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var txType by remember(initialTxType) { mutableStateOf(initialTxType) }
    var searchQuery by remember { mutableStateOf("") }
    var selectedStudent by remember(students, initialStudent) {
        mutableStateOf(
            initialStudent ?: if (initialTxType == SavingsTxType.WITHDRAWAL) {
                students.firstOrNull { it.savingsBalance >= 100L } ?: students.firstOrNull()
            } else {
                students.firstOrNull()
            }
        )
    }
    var amountText by remember { mutableStateOf("") }
    var purposeNote by remember { mutableStateOf("") }
    var extraNote by remember { mutableStateOf("") }

    val filteredStudents = remember(students, searchQuery) {
        val q = searchQuery.trim()
        if (q.isEmpty()) students
        else students.filter {
            it.name.contains(q, ignoreCase = true) ||
                it.className.contains(q, ignoreCase = true) ||
                it.parentName.contains(q, ignoreCase = true)
        }
    }

    val amount = amountText.toLongOrNull() ?: 0L
    val currentBalance = selectedStudent?.savingsBalance ?: 0L
    val isDeposit = txType == SavingsTxType.DEPOSIT
    val isValid = selectedStudent != null &&
        amount >= 100L &&
        (isDeposit || amount <= currentBalance)

    val quickAmounts = remember { listOf(5000L, 10000L, 20000L, 50000L, 100000L) }
    val quickPurposes = remember(txType) {
        if (txType == SavingsTxType.DEPOSIT) {
            listOf("Titip Uang Saku", "Kiriman Orang Tua", "Hadiah / Sisa Jajan", "Tabungan Rutin")
        } else {
            listOf("Alat Tulis Sekolah", "Jajan & Konsumsi", "Iuran Kegiatan", "Ambil Uang Saku")
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = MaterialTheme.colorScheme.surface,
        scrimColor = Color.Black.copy(alpha = 0.4f),
        dragHandle = null
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .navigationBarsPadding()
        ) {
            // Gradient Top Header matching Gojek/Portal aesthetic with integrated drag handle & close button
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                Color(0xFF8B5E2A),
                                Color(0xFF0F6B3A),
                                Color(0xFF00880F)
                            )
                        )
                    )
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(
                        modifier = Modifier
                            .width(42.dp)
                            .height(4.dp)
                            .clip(RoundedCornerShape(50))
                            .background(Color.White.copy(alpha = 0.55f))
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = Color(0xFFFEF3C7),
                            border = BorderStroke(1.5.dp, Color.White.copy(alpha = 0.85f)),
                            modifier = Modifier.size(44.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Image(
                                    painter = painterResource(
                                        id = if (isDeposit) R.drawable.img_savings_deposit else R.drawable.img_savings_withdraw
                                    ),
                                    contentDescription = null,
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier.size(36.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Catat Transaksi Tabungan",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Lock,
                                    contentDescription = null,
                                    tint = Color(0xFFFDE68A),
                                    modifier = Modifier.size(12.dp)
                                )
                                Text(
                                    text = "Tercatat Rapi • Khusus Wali Kelas",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White.copy(alpha = 0.9f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Surface(
                            shape = CircleShape,
                            color = Color.White.copy(alpha = 0.2f),
                            modifier = Modifier
                                .size(36.dp)
                                .minimumInteractiveComponentSize()
                                .clip(CircleShape)
                                .clickable(onClick = onDismiss)
                                .testTag("close_savings_tx_sheet")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = "Tutup",
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Scrollable Form Body
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 14.dp)
            ) {
                // Segmented Type Selector (Titip Masuk + / Pengeluaran -)
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0xFFFFFBEB),
                    border = BorderStroke(1.dp, Color(0xFFFDE68A)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(4.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (isDeposit) Color(0xFF065F46) else Color.Transparent,
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { txType = SavingsTxType.DEPOSIT }
                                .testTag("tab_tx_deposit")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                                modifier = Modifier.padding(vertical = 10.dp, horizontal = 8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.AddCircle,
                                    contentDescription = null,
                                    tint = if (isDeposit) Color.White else Color(0xFF065F46),
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Titip Masuk (+)",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isDeposit) Color.White else Color(0xFF065F46),
                                    maxLines = 1
                                )
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (!isDeposit) StatusAlpha else Color.Transparent,
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { txType = SavingsTxType.WITHDRAWAL }
                                .testTag("tab_tx_withdraw")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                                modifier = Modifier.padding(vertical = 10.dp, horizontal = 8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.RemoveCircle,
                                    contentDescription = null,
                                    tint = if (!isDeposit) Color.White else Color(0xFF78350F),
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Pengeluaran (-)",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = if (!isDeposit) Color.White else Color(0xFF78350F),
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }

                // Section header + Date badge pill
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Siswa Kelas",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF78350F)
                    )
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = Color(0xFFFFFBEB),
                        border = BorderStroke(1.dp, Color(0xFFFCD34D))
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.CalendarToday,
                                contentDescription = null,
                                tint = Color(0xFFB45309),
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = todayLabel,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = Color(0xFF78350F)
                            )
                        }
                    }
                }

                // Search students field
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Cari nama siswa atau wali...") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Filled.Close, contentDescription = "Hapus pencarian")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                // Student vertical picker cards (clean warm cream cards)
                if (filteredStudents.isEmpty()) {
                    EmptyStatePanel(
                        icon = Icons.Filled.AccountBalanceWallet,
                        title = "Siswa Tidak Ditemukan",
                        message = "Tambahkan siswa di Beranda atau ubah kata kunci pencarian."
                    )
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 156.dp)
                    ) {
                        items(filteredStudents, key = { "pick_${it.id}" }) { student ->
                            val isSelected = selectedStudent?.id == student.id
                            val canPick = isDeposit || student.savingsBalance >= 100L
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = when {
                                    isSelected -> Color(0xFFECFDF5)
                                    !canPick -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                                    else -> Color(0xFFFFFBEB)
                                },
                                border = BorderStroke(
                                    width = if (isSelected) 1.5.dp else 1.dp,
                                    color = if (isSelected) MaterialTheme.colorScheme.primary else Color(0xFFFDE68A)
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable(enabled = canPick) { selectedStudent = student }
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 10.dp)
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = student.name.uppercase(),
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = if (canPick) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${student.className} • ${student.parentName}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = formatRupiah(student.savingsBalance),
                                        style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMonoFamily),
                                        fontWeight = FontWeight.Bold,
                                        color = if (isSelected) MaterialTheme.colorScheme.primary else Color(0xFF065F46)
                                    )
                                }
                            }
                        }
                    }
                }

                // Nominal input + quick amount chips
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it.filter { ch -> ch.isDigit() }.take(9) },
                    label = { Text("Nominal Uang (Rp)") },
                    singleLine = true,
                    isError = amountText.isNotEmpty() && !isValid,
                    supportingText = if (amountText.isNotEmpty() && !isDeposit && amount > currentBalance) {
                        { Text("Melebihi saldo ${selectedStudent?.name ?: ""} (${formatRupiah(currentBalance)})") }
                    } else if (amountText.isNotEmpty() && amount < 100L) {
                        { Text("Minimal Rp 100") }
                    } else null,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(quickAmounts) { preset ->
                        val isPresetSelected = amount == preset
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (isPresetSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                            border = BorderStroke(
                                1.dp,
                                if (isPresetSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                            ),
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { amountText = preset.toString() }
                        ) {
                            Text(
                                text = formatRupiah(preset),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = if (isPresetSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            )
                        }
                    }
                }

                // Keterangan / Keperluan + quick purpose chips
                OutlinedTextField(
                    value = purposeNote,
                    onValueChange = { purposeNote = it.take(120) },
                    label = { Text("Keterangan / Keperluan") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(quickPurposes) { preset ->
                        val isSelected = purposeNote == preset
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                            border = BorderStroke(
                                1.dp,
                                if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                            ),
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { purposeNote = preset }
                        ) {
                            Text(
                                text = preset,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Medium,
                                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            )
                        }
                    }
                }

                // Catatan Tambahan (Opsional)
                OutlinedTextField(
                    value = extraNote,
                    onValueChange = { extraNote = it.take(100) },
                    label = { Text("Catatan Tambahan (Opsional)") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            // Fixed Bottom Action Bar: Batal & Simpan Titipan (+) / Pengeluaran (-)
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(top = 6.dp, bottom = 16.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(0.75f)
                        .heightIn(min = 48.dp)
                ) {
                    Text("Batal", fontWeight = FontWeight.SemiBold)
                }
                Button(
                    onClick = {
                        selectedStudent?.let { st ->
                            val combinedNote = listOf(purposeNote.trim(), extraNote.trim())
                                .filter { it.isNotEmpty() }
                                .joinToString(" • ")
                                .take(200)
                                .ifBlank { null }
                            onConfirm(st, txType, amount, combinedNote)
                        }
                    },
                    enabled = isValid,
                    shape = RoundedCornerShape(14.dp),
                    colors = if (!isDeposit) {
                        ButtonDefaults.buttonColors(containerColor = StatusAlpha, contentColor = Color.White)
                    } else {
                        ButtonDefaults.buttonColors()
                    },
                    modifier = Modifier
                        .weight(1.25f)
                        .heightIn(min = 48.dp)
                        .testTag("confirm_savings_tx_button")
                ) {
                    Text(
                        text = if (isDeposit) "Simpan Titipan (+)" else "Simpan Pengeluaran (-)",
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
fun StudentBalancesBottomSheet(
    students: List<Student>,
    onDismiss: () -> Unit,
    onQuickAction: (Student, SavingsTxType) -> Unit
) {
    var query by remember { mutableStateOf("") }
    val filtered = remember(students, query) {
        val q = query.trim()
        if (q.isEmpty()) students
        else students.filter {
            it.name.contains(q, ignoreCase = true) ||
                it.parentName.contains(q, ignoreCase = true)
        }
    }

    PortalModalBottomSheet(
        onDismiss = onDismiss,
        title = "Saldo Per Siswa",
        subtitle = "Total ${students.size} siswa • Ketuk Setor atau Tarik untuk transaksi cepat"
    ) {
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text("Cari nama siswa atau wali...") },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(onClick = { query = "" }) {
                        Icon(Icons.Filled.Close, contentDescription = "Hapus pencarian")
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        )

        if (filtered.isEmpty()) {
            EmptyStatePanel(
                icon = Icons.Filled.AccountBalanceWallet,
                title = "Siswa Tidak Ditemukan",
                message = "Belum ada data tabungan siswa yang cocok dengan pencarian Anda."
            )
        } else {
            filtered.forEach { student ->
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            StudentAvatar(name = student.name)
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = student.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "Wali: ${student.parentName}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Text(
                                text = formatRupiah(student.savingsBalance),
                                style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFamily),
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
                                onClick = { onQuickAction(student, SavingsTxType.DEPOSIT) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("deposit_btn_${student.id}")
                            ) {
                                Icon(Icons.Filled.ArrowDownward, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Setor")
                            }
                            OutlinedButton(
                                onClick = { onQuickAction(student, SavingsTxType.WITHDRAWAL) },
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
    }
}

private enum class SavingsHistoryFilter(val label: String) {
    ALL("Semua"),
    DEPOSIT("Pemasukan (+)"),
    WITHDRAWAL("Pengeluaran (-)")
}

@Composable
fun SavingsHistoryBottomSheet(
    transactions: List<SavingsTransaction>,
    onDismiss: () -> Unit,
    onDeleteTransaction: (SavingsTransaction) -> Unit
) {
    var activeFilter by remember { mutableStateOf(SavingsHistoryFilter.ALL) }
    var pendingDeleteTx by remember { mutableStateOf<SavingsTransaction?>(null) }

    val filteredTx = remember(transactions, activeFilter) {
        when (activeFilter) {
            SavingsHistoryFilter.ALL -> transactions
            SavingsHistoryFilter.DEPOSIT -> transactions.filter { it.txType == SavingsTxType.DEPOSIT.name }
            SavingsHistoryFilter.WITHDRAWAL -> transactions.filter { it.txType == SavingsTxType.WITHDRAWAL.name }
        }
    }

    PortalModalBottomSheet(
        onDismiss = onDismiss,
        title = "Riwayat & Log Mutasi",
        subtitle = "${transactions.size} transaksi tercatat • Ketuk ikon hapus untuk membatalkan mutasi"
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            SavingsHistoryFilter.entries.forEach { filter ->
                FilterChip(
                    selected = activeFilter == filter,
                    onClick = { activeFilter = filter },
                    label = { Text(filter.label, maxLines = 1) }
                )
            }
        }

        pendingDeleteTx?.let { tx ->
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = StatusAlphaBg,
                border = BorderStroke(1.dp, StatusAlpha.copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(14.dp)
                ) {
                    Text(
                        text = "Batalkan & Hapus Mutasi Ini?",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = StatusAlpha
                    )
                    Text(
                        text = "${tx.studentName} (${if (tx.txType == SavingsTxType.DEPOSIT.name) "+" else "-"} ${formatRupiah(tx.amount)}). Saldo siswa akan disesuaikan kembali secara otomatis.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        OutlinedButton(
                            onClick = { pendingDeleteTx = null },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 44.dp)
                        ) {
                            Text("Tidak")
                        }
                        Button(
                            onClick = {
                                onDeleteTransaction(tx)
                                pendingDeleteTx = null
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = StatusAlpha, contentColor = Color.White),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 44.dp)
                                .testTag("confirm_delete_tx_${tx.id}")
                        ) {
                            Text("Ya, Batalkan")
                        }
                    }
                }
            }
        }

        if (filteredTx.isEmpty()) {
            EmptyStatePanel(
                icon = Icons.Filled.AccountBalanceWallet,
                title = "Belum Ada Log Mutasi",
                message = "Catatan pemasukan dan pengeluaran tabungan akan muncul di sini."
            )
        } else {
            filteredTx.forEach { tx ->
                val isDeposit = tx.txType == SavingsTxType.DEPOSIT.name
                val fg = if (isDeposit) StatusHadir else StatusAlpha
                val bg = if (isDeposit) StatusHadirBg else StatusAlphaBg

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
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
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = tx.studentName,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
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
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = (if (isDeposit) "+ " else "- ") + formatRupiah(tx.amount),
                            style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMonoFamily),
                            color = fg,
                            fontWeight = FontWeight.Bold
                        )
                        IconButton(
                            onClick = { pendingDeleteTx = tx },
                            modifier = Modifier.testTag("delete_tx_${tx.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.DeleteOutline,
                                contentDescription = "Batalkan mutasi",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}
