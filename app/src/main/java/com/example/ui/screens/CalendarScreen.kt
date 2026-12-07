package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material.icons.filled.KeyboardDoubleArrowLeft
import androidx.compose.material.icons.filled.KeyboardDoubleArrowRight
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.CalendarNote
import com.example.data.model.CalendarNoteCategory
import com.example.data.model.UiState
import com.example.ui.theme.JetBrainsMonoFamily
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

private data class CalendarDayCell(
    val dateKey: String,
    val dayNumber: Int,
    val dayOfWeek: Int, // Calendar.SUNDAY .. Calendar.SATURDAY
    val isCurrentMonth: Boolean,
    val monthYearPair: Pair<Int, Int> // (year, zeroBasedMonth)
)

@Composable
fun CalendarScreen(
    schoolName: String,
    className: String,
    todayDateKey: String,
    calendarNotesState: UiState<List<CalendarNote>>,
    isBusy: Boolean,
    onBack: () -> Unit,
    onAddCalendarNote: (dateKey: String, category: CalendarNoteCategory, title: String, description: String?) -> Unit,
    onToggleCalendarNoteDone: (CalendarNote) -> Unit,
    onDeleteCalendarNote: (String) -> Unit
) {
    val allNotes = (calendarNotesState as? UiState.Success)?.data.orEmpty()
    val notesByDate = remember(allNotes) { allNotes.groupBy { it.dateKey } }

    val initialCal = remember(todayDateKey) { parseDateKey(todayDateKey) }
    var displayedYear by remember { mutableIntStateOf(initialCal.get(Calendar.YEAR)) }
    var displayedMonth by remember { mutableIntStateOf(initialCal.get(Calendar.MONTH)) }
    var selectedDateKey by remember { mutableStateOf(todayDateKey) }

    var showDateNoteSheet by remember { mutableStateOf(false) }
    var showAgendaOverviewSheet by remember { mutableStateOf(false) }
    var showImportantDatesSheet by remember { mutableStateOf(false) }

    val idLocale = remember { Locale.forLanguageTag("id-ID") }
    val heroDateFormatted = remember(todayDateKey) {
        val cal = parseDateKey(todayDateKey)
        SimpleDateFormat("EEEE, d MMMM yyyy", idLocale).format(cal.time).uppercase(idLocale)
    }

    val monthTitleUppercase = remember(displayedYear, displayedMonth) {
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, displayedYear)
            set(Calendar.MONTH, displayedMonth)
            set(Calendar.DAY_OF_MONTH, 1)
        }
        SimpleDateFormat("MMMM yyyy", idLocale).format(cal.time).uppercase(idLocale)
    }

    val monthPrefix = remember(displayedYear, displayedMonth) {
        String.format(Locale.US, "%04d-%02d-", displayedYear, displayedMonth + 1)
    }
    val monthNotes = remember(allNotes, monthPrefix) {
        allNotes.filter { it.dateKey.startsWith(monthPrefix) }.sortedBy { it.dateKey }
    }

    val dayCells = remember(displayedYear, displayedMonth) {
        buildMonthGrid(displayedYear, displayedMonth)
    }

    fun stepMonth(deltaMonths: Int) {
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, displayedYear)
            set(Calendar.MONTH, displayedMonth)
            set(Calendar.DAY_OF_MONTH, 1)
            add(Calendar.MONTH, deltaMonths)
        }
        displayedYear = cal.get(Calendar.YEAR)
        displayedMonth = cal.get(Calendar.MONTH)
    }

    fun jumpToToday() {
        val cal = parseDateKey(todayDateKey)
        displayedYear = cal.get(Calendar.YEAR)
        displayedMonth = cal.get(Calendar.MONTH)
        selectedDateKey = todayDateKey
    }

    fun formatFullDateId(key: String): String {
        val cal = parseDateKey(key)
        return SimpleDateFormat("EEEE, d MMMM yyyy", idLocale).format(cal.time)
    }

    fun formatShortDateId(key: String): String {
        val cal = parseDateKey(key)
        return SimpleDateFormat("d MMM yyyy", idLocale).format(cal.time)
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFFF6FBF8)),
        contentPadding = PaddingValues(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Light-Themed School Campus Illustrated Header (matching reference layout)
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(276.dp)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_calendar_header_bg),
                    contentDescription = "Ilustrasi Sekolah Tema Terang",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )

                // Soft sunny light-mode scrim for crisp dark typography readability
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                0.0f to Color.White.copy(alpha = 0.28f),
                                0.42f to Color.White.copy(alpha = 0.54f),
                                0.80f to Color(0xFFF6FBF8).copy(alpha = 0.88f),
                                1.0f to Color(0xFFF6FBF8)
                            )
                        )
                )

                Column(
                    verticalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                ) {
                    // Top Control Row: "Hari Ini" pill + Back & Quick Add buttons
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = Color.White.copy(alpha = 0.94f),
                            border = BorderStroke(1.dp, Color(0xFFD1FAE5)),
                            shadowElevation = 2.dp,
                            modifier = Modifier
                                .heightIn(min = 42.dp)
                                .clip(CircleShape)
                                .clickable { jumpToToday() }
                                .testTag("calendar_today_button")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.CalendarMonth,
                                    contentDescription = null,
                                    tint = Color(0xFF047857),
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Hari Ini",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF0F291E)
                                )
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Surface(
                                shape = CircleShape,
                                color = Color.White.copy(alpha = 0.94f),
                                border = BorderStroke(1.dp, Color(0xFFD1FAE5)),
                                shadowElevation = 2.dp,
                                modifier = Modifier
                                    .size(44.dp)
                                    .minimumInteractiveComponentSize()
                                    .clip(CircleShape)
                                    .clickable { showDateNoteSheet = true }
                                    .testTag("calendar_quick_add_button")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Filled.Add,
                                        contentDescription = "Tambah catatan kalender",
                                        tint = Color(0xFF047857),
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }

                            Surface(
                                shape = CircleShape,
                                color = Color.White.copy(alpha = 0.94f),
                                border = BorderStroke(1.dp, Color(0xFFD1FAE5)),
                                shadowElevation = 2.dp,
                                modifier = Modifier
                                    .size(44.dp)
                                    .minimumInteractiveComponentSize()
                                    .clip(CircleShape)
                                    .clickable(onClick = onBack)
                                    .testTag("calendar_back_button")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                        contentDescription = "Kembali ke Beranda",
                                        tint = Color(0xFF0F291E),
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }

                    // Center Hero Date Display
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "KALENDER AKADEMIK & AGENDA",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.4.sp,
                            color = Color(0xFF047857)
                        )
                        Text(
                            text = heroDateFormatted,
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color(0xFF0F291E),
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = Color(0xFFDCFCE7).copy(alpha = 0.92f),
                            border = BorderStroke(1.dp, Color(0xFF86EFAC))
                        ) {
                            Text(
                                text = "$schoolName • $className",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = Color(0xFF065F46),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                            )
                        }
                    }

                    // Bottom Action Pills Row (adapting reference's two feature pills)
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = Color(0xFF14532D),
                            shadowElevation = 2.dp,
                            modifier = Modifier
                                .weight(1.15f)
                                .heightIn(min = 46.dp)
                                .clip(RoundedCornerShape(50))
                                .clickable { showAgendaOverviewSheet = true }
                                .testTag("calendar_agenda_pill")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.EventAvailable,
                                    contentDescription = null,
                                    tint = Color(0xFFFDE047),
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Agenda Bulan (${monthNotes.size})",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(50),
                            color = Color.White.copy(alpha = 0.95f),
                            border = BorderStroke(1.dp, Color(0xFFFDE68A)),
                            shadowElevation = 2.dp,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 46.dp)
                                .clip(RoundedCornerShape(50))
                                .clickable { showImportantDatesSheet = true }
                                .testTag("calendar_important_dates_pill")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Star,
                                    contentDescription = null,
                                    tint = Color(0xFFD97706),
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Hari Penting",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF1E293B),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }

        // 2. Month & Year Navigator Pill Card
        item {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = { stepMonth(-12) },
                            modifier = Modifier.testTag("calendar_prev_year")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.KeyboardDoubleArrowLeft,
                                contentDescription = "Tahun sebelumnya",
                                tint = Color(0xFF475569)
                            )
                        }
                        IconButton(
                            onClick = { stepMonth(-1) },
                            modifier = Modifier.testTag("calendar_prev_month")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                                contentDescription = "Bulan sebelumnya",
                                tint = Color(0xFF0F172A)
                            )
                        }
                    }

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = monthTitleUppercase,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color(0xFF0F172A),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${monthNotes.size} catatan agenda • Ketuk tanggal",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFF059669),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = { stepMonth(1) },
                            modifier = Modifier.testTag("calendar_next_month")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                contentDescription = "Bulan berikutnya",
                                tint = Color(0xFF0F172A)
                            )
                        }
                        IconButton(
                            onClick = { stepMonth(12) },
                            modifier = Modifier.testTag("calendar_next_year")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.KeyboardDoubleArrowRight,
                                contentDescription = "Tahun berikutnya",
                                tint = Color(0xFF475569)
                            )
                        }
                    }
                }
            }
        }

        // 3. Colorful Day-of-Week Header Pills (MIN, SEN, SEL, RAB, KAM, JUM, SAB)
        item {
            val dayHeaders = listOf(
                "MIN" to Color(0xFFB91C1C),
                "SEN" to Color(0xFF334155),
                "SEL" to Color(0xFF334155),
                "RAB" to Color(0xFF334155),
                "KAM" to Color(0xFF334155),
                "JUM" to Color(0xFF15803D),
                "SAB" to Color(0xFF1D4ED8)
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
            ) {
                dayHeaders.forEach { (label, bgColor) ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = bgColor,
                        modifier = Modifier
                            .weight(1f)
                            .height(34.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }

        // 4. Full Month Calendar Grid Card (Tap Any Date -> Open Add Note Pop-Up)
        item {
            val weeks = remember(dayCells) { dayCells.chunked(7) }
            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(10.dp)
                ) {
                    weeks.forEach { week ->
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            week.forEach { cell ->
                                val cellNotes = notesByDate[cell.dateKey].orEmpty()
                                val isToday = cell.dateKey == todayDateKey
                                val isSelected = cell.dateKey == selectedDateKey
                                val hasHoliday = cellNotes.any { it.category == CalendarNoteCategory.LIBUR.name }

                                val dayColor = when {
                                    !cell.isCurrentMonth -> Color(0xFFCBD5E1)
                                    hasHoliday || cell.dayOfWeek == Calendar.SUNDAY -> Color(0xFFDC2626)
                                    cell.dayOfWeek == Calendar.FRIDAY -> Color(0xFF15803D)
                                    cell.dayOfWeek == Calendar.SATURDAY -> Color(0xFF2563EB)
                                    else -> Color(0xFF1E293B)
                                }

                                val cellBg = when {
                                    isToday -> Color(0xFFECFDF5)
                                    isSelected -> Color(0xFFF0F9FF)
                                    cellNotes.isNotEmpty() && cell.isCurrentMonth -> {
                                        calendarCategoryPalette(
                                            CalendarNoteCategory.fromRaw(cellNotes.first().category)
                                        ).cardBg
                                    }
                                    else -> Color.Transparent
                                }

                                val cellBorderModifier = when {
                                    isToday -> Modifier.border(
                                        width = 2.dp,
                                        color = Color(0xFF065F46),
                                        shape = RoundedCornerShape(14.dp)
                                    )
                                    isSelected -> Modifier.border(
                                        width = 1.5.dp,
                                        color = Color(0xFF0284C7),
                                        shape = RoundedCornerShape(14.dp)
                                    )
                                    else -> Modifier
                                }

                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(58.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(cellBg)
                                        .then(cellBorderModifier)
                                        .clickable {
                                            selectedDateKey = cell.dateKey
                                            if (!cell.isCurrentMonth) {
                                                displayedYear = cell.monthYearPair.first
                                                displayedMonth = cell.monthYearPair.second
                                            }
                                            showDateNoteSheet = true
                                        }
                                        .testTag("calendar_day_${cell.dateKey}")
                                ) {
                                    Text(
                                        text = "${cell.dayNumber}",
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            fontFamily = JetBrainsMonoFamily
                                        ),
                                        fontWeight = if (isToday || cellNotes.isNotEmpty()) FontWeight.ExtraBold else FontWeight.SemiBold,
                                        color = dayColor
                                    )
                                    Spacer(modifier = Modifier.height(3.dp))
                                    if (cellNotes.isNotEmpty()) {
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            cellNotes.take(3).forEach { n ->
                                                val dotColor = calendarCategoryPalette(
                                                    CalendarNoteCategory.fromRaw(n.category)
                                                ).accent
                                                Box(
                                                    modifier = Modifier
                                                        .size(6.dp)
                                                        .clip(CircleShape)
                                                        .background(
                                                            if (cell.isCurrentMonth) dotColor
                                                            else dotColor.copy(alpha = 0.4f)
                                                        )
                                                )
                                            }
                                        }
                                    } else {
                                        Spacer(modifier = Modifier.height(6.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 5. Agenda & Catatan List for Selected Month
        item {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Catatan $monthTitleUppercase",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF0F172A)
                        )
                        Text(
                            text = "Ketuk tanggal pada kalender untuk menulis catatan baru",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFF64748B)
                        )
                    }
                    OutlinedButton(
                        onClick = { showDateNoteSheet = true },
                        modifier = Modifier
                            .heightIn(min = 42.dp)
                            .testTag("calendar_add_below_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Add,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Catatan")
                    }
                }

                if (monthNotes.isEmpty()) {
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                        border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Belum ada catatan pada bulan ini. Ketuk salah satu tanggal di kalender untuk menambahkan agenda atau pengingat kelas.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFF64748B),
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        monthNotes.forEach { note ->
                            CalendarNoteCompactCard(
                                note = note,
                                dateSubtitle = formatShortDateId(note.dateKey),
                                onToggleDone = { onToggleCalendarNoteDone(note) },
                                onDelete = { onDeleteCalendarNote(note.id) }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showDateNoteSheet) {
        CalendarDateNoteSheet(
            dateKey = selectedDateKey,
            formattedDate = formatFullDateId(selectedDateKey),
            existingNotes = notesByDate[selectedDateKey].orEmpty(),
            isBusy = isBusy,
            onDismiss = { showDateNoteSheet = false },
            onAddNote = { cat, title, desc ->
                onAddCalendarNote(selectedDateKey, cat, title, desc)
            },
            onToggleDone = onToggleCalendarNoteDone,
            onDeleteNote = onDeleteCalendarNote
        )
    }

    if (showAgendaOverviewSheet) {
        CalendarAgendaOverviewSheet(
            monthTitle = monthTitleUppercase,
            monthNotes = monthNotes,
            formatDateShort = ::formatShortDateId,
            onDismiss = { showAgendaOverviewSheet = false },
            onToggleDone = onToggleCalendarNoteDone,
            onDeleteNote = onDeleteCalendarNote,
            onSelectDate = { key ->
                selectedDateKey = key
                showAgendaOverviewSheet = false
                showDateNoteSheet = true
            }
        )
    }

    if (showImportantDatesSheet) {
        CalendarImportantDatesSheet(
            onDismiss = { showImportantDatesSheet = false },
            onQuickAddDate = { important ->
                val cal = parseDateKey(important.dateKey)
                displayedYear = cal.get(Calendar.YEAR)
                displayedMonth = cal.get(Calendar.MONTH)
                selectedDateKey = important.dateKey
                showImportantDatesSheet = false
                showDateNoteSheet = true
            }
        )
    }
}

private fun parseDateKey(dateKey: String): Calendar {
    val parts = dateKey.split("-")
    val cal = Calendar.getInstance()
    if (parts.size == 3) {
        val y = parts[0].toIntOrNull()
        val m = parts[1].toIntOrNull()
        val d = parts[2].toIntOrNull()
        if (y != null && m != null && d != null) {
            cal.set(y, (m - 1).coerceIn(0, 11), d.coerceIn(1, 31), 0, 0, 0)
            cal.set(Calendar.MILLISECOND, 0)
            return cal
        }
    }
    cal.set(Calendar.HOUR_OF_DAY, 0)
    cal.set(Calendar.MINUTE, 0)
    cal.set(Calendar.SECOND, 0)
    cal.set(Calendar.MILLISECOND, 0)
    return cal
}

private fun buildMonthGrid(year: Int, zeroBasedMonth: Int): List<CalendarDayCell> {
    val firstDayCal = Calendar.getInstance().apply {
        set(year, zeroBasedMonth, 1, 0, 0, 0)
        set(Calendar.MILLISECOND, 0)
    }
    val leadingOffset = firstDayCal.get(Calendar.DAY_OF_WEEK) - Calendar.SUNDAY // 0..6
    val daysInMonth = firstDayCal.getActualMaximum(Calendar.DAY_OF_MONTH)
    val totalCells = if (leadingOffset + daysInMonth > 35) 42 else 35

    val cursor = (firstDayCal.clone() as Calendar).apply {
        add(Calendar.DAY_OF_MONTH, -leadingOffset)
    }

    val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    val cells = ArrayList<CalendarDayCell>(totalCells)
    repeat(totalCells) {
        val cellYear = cursor.get(Calendar.YEAR)
        val cellMonth = cursor.get(Calendar.MONTH)
        val cellDay = cursor.get(Calendar.DAY_OF_MONTH)
        val dow = cursor.get(Calendar.DAY_OF_WEEK)
        cells.add(
            CalendarDayCell(
                dateKey = fmt.format(cursor.time),
                dayNumber = cellDay,
                dayOfWeek = dow,
                isCurrentMonth = (cellYear == year && cellMonth == zeroBasedMonth),
                monthYearPair = cellYear to cellMonth
            )
        )
        cursor.add(Calendar.DAY_OF_MONTH, 1)
    }
    return cells
}
