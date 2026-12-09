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
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.calendar.HolidayLoadResult
import com.example.data.calendar.IndonesiaHolidayRepository
import com.example.data.calendar.JavaneseCalendarHelper
import com.example.data.calendar.JavaneseDateInfo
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
    val monthYearPair: Pair<Int, Int>, // (year, zeroBasedMonth)
    val javaneseInfo: JavaneseDateInfo
)

@Composable
fun CalendarScreen(
    schoolName: String,
    className: String,
    todayDateKey: String,
    calendarNotesState: UiState<List<CalendarNote>>,
    isBusy: Boolean,
    currentUserId: String = "",
    onBack: () -> Unit,
    onAddCalendarNote: (dateKey: String, category: CalendarNoteCategory, title: String, description: String?) -> Unit,
    onToggleCalendarNoteDone: (CalendarNote) -> Unit,
    onDeleteCalendarNote: (String) -> Unit
) {
    val context = LocalContext.current
    val holidayRepository = remember(context) { IndonesiaHolidayRepository(context) }

    val allNotes = (calendarNotesState as? UiState.Success)?.data.orEmpty()
    val notesByDate = remember(allNotes) { allNotes.groupBy { it.dateKey } }

    val initialCal = remember(todayDateKey) { parseDateKey(todayDateKey) }
    var displayedYear by remember { mutableIntStateOf(initialCal.get(Calendar.YEAR)) }
    var displayedMonth by remember { mutableIntStateOf(initialCal.get(Calendar.MONTH)) }
    var selectedDateKey by remember { mutableStateOf(todayDateKey) }

    var showDateNoteSheet by remember { mutableStateOf(false) }
    var showAgendaOverviewSheet by remember { mutableStateOf(false) }
    var showImportantDatesSheet by remember { mutableStateOf(false) }

    var holidayResult by remember { mutableStateOf<HolidayLoadResult?>(null) }
    var isHolidayLoading by remember { mutableStateOf(false) }
    var holidayRefreshTick by remember { mutableIntStateOf(0) }
    var forceHolidayRefresh by remember { mutableStateOf(false) }

    LaunchedEffect(displayedYear, holidayRefreshTick) {
        isHolidayLoading = true
        val force = forceHolidayRefresh
        forceHolidayRefresh = false
        holidayResult = holidayRepository.getHolidaysForYear(
            year = displayedYear,
            forceRefresh = force
        )
        isHolidayLoading = false
    }

    val holidaysByDate = holidayResult?.holidaysByDate.orEmpty()
    val holidaySourceLabel = holidayResult?.sourceLabel ?: "Memuat database Indonesia..."

    val idLocale = remember { Locale.forLanguageTag("id-ID") }
    val heroDateFormatted = remember(todayDateKey) {
        val cal = parseDateKey(todayDateKey)
        SimpleDateFormat("EEEE, d MMMM yyyy", idLocale).format(cal.time).uppercase(idLocale)
    }

    val todayJavanese = remember(todayDateKey) {
        getJavaneseForDateKey(todayDateKey)
    }

    val monthTitleUppercase = remember(displayedYear, displayedMonth) {
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, displayedYear)
            set(Calendar.MONTH, displayedMonth)
            set(Calendar.DAY_OF_MONTH, 1)
        }
        SimpleDateFormat("MMMM yyyy", idLocale).format(cal.time).uppercase(idLocale)
    }

    val monthJavaSpan = remember(displayedYear, displayedMonth) {
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, displayedYear)
            set(Calendar.MONTH, displayedMonth)
            set(Calendar.DAY_OF_MONTH, 1)
        }
        val daysInMonth = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
        JavaneseCalendarHelper.getMonthSpanLabel(displayedYear, displayedMonth + 1, daysInMonth)
    }

    val monthPrefix = remember(displayedYear, displayedMonth) {
        String.format(Locale.US, "%04d-%02d-", displayedYear, displayedMonth + 1)
    }
    val monthNotes = remember(allNotes, monthPrefix) {
        allNotes.filter { it.dateKey.startsWith(monthPrefix) }.sortedBy { it.dateKey }
    }
    val monthHolidays = remember(holidaysByDate, monthPrefix) {
        holidaysByDate.entries
            .filter { it.key.startsWith(monthPrefix) }
            .flatMap { it.value }
            .sortedBy { it.dateKey }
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
        contentPadding = PaddingValues(bottom = 18.dp),
        verticalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        // 1. Light-Themed School Campus Illustrated Header (compact so holidays & notes remain visible below)
        item {
            Box(modifier = Modifier.fillMaxWidth()) {
                Image(
                    painter = painterResource(id = R.drawable.img_calendar_header_bg),
                    contentDescription = "Ilustrasi Sekolah Tema Terang",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.matchParentSize()
                )

                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(
                            Brush.verticalGradient(
                                0.0f to Color.White.copy(alpha = 0.34f),
                                0.45f to Color.White.copy(alpha = 0.58f),
                                0.84f to Color(0xFFF6FBF8).copy(alpha = 0.90f),
                                1.0f to Color(0xFFF6FBF8)
                            )
                        )
                )

                Column(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 14.dp, vertical = 6.dp)
                ) {
                    // Top Control Row: "Hari Ini" pill + Quick Add & Back buttons
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = Color.White.copy(alpha = 0.95f),
                            border = BorderStroke(1.dp, Color(0xFFD1FAE5)),
                            shadowElevation = 2.dp,
                            modifier = Modifier
                                .heightIn(min = 38.dp)
                                .clip(CircleShape)
                                .clickable { jumpToToday() }
                                .testTag("calendar_today_button")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.CalendarMonth,
                                    contentDescription = null,
                                    tint = Color(0xFF047857),
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Hari Ini",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF0F291E)
                                )
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Surface(
                                shape = CircleShape,
                                color = Color.White.copy(alpha = 0.95f),
                                border = BorderStroke(1.dp, Color(0xFFD1FAE5)),
                                shadowElevation = 2.dp,
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .clickable { showDateNoteSheet = true }
                                    .testTag("calendar_quick_add_button")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Filled.Add,
                                        contentDescription = "Tambah catatan kalender",
                                        tint = Color(0xFF047857),
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }

                            Surface(
                                shape = CircleShape,
                                color = Color.White.copy(alpha = 0.95f),
                                border = BorderStroke(1.dp, Color(0xFFD1FAE5)),
                                shadowElevation = 2.dp,
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .clickable(onClick = onBack)
                                    .testTag("calendar_back_button")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                        contentDescription = "Kembali ke Beranda",
                                        tint = Color(0xFF0F291E),
                                        modifier = Modifier.size(19.dp)
                                    )
                                }
                            }
                        }
                    }

                    // Center Hero Date & Javanese Weton Display
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "KALENDER AKADEMIK & JAWA",
                            fontSize = 10.sp,
                            lineHeight = 13.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.1.sp,
                            color = Color(0xFF047857)
                        )
                        Text(
                            text = heroDateFormatted,
                            fontSize = 18.sp,
                            lineHeight = 22.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color(0xFF0F291E),
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = Color(0xFFDCFCE7).copy(alpha = 0.94f),
                            border = BorderStroke(1.dp, Color(0xFF86EFAC))
                        ) {
                            Text(
                                text = "${todayJavanese.day} ${todayJavanese.monthName} ${todayJavanese.year} • ${todayJavanese.pasaran} | $className",
                                fontSize = 11.5.sp,
                                lineHeight = 15.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color(0xFF065F46),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 2.dp)
                            )
                        }
                        Text(
                            text = schoolName,
                            fontSize = 11.sp,
                            lineHeight = 14.sp,
                            fontWeight = FontWeight.Medium,
                            color = Color(0xFF1E3A2F),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    // Bottom Action Pills Row
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = Color(0xFF14532D),
                            shadowElevation = 2.dp,
                            modifier = Modifier
                                .weight(1.1f)
                                .heightIn(min = 38.dp)
                                .clip(RoundedCornerShape(50))
                                .clickable { showAgendaOverviewSheet = true }
                                .testTag("calendar_agenda_pill")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.EventAvailable,
                                    contentDescription = null,
                                    tint = Color(0xFFFDE047),
                                    modifier = Modifier.size(15.dp)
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
                            color = Color.White.copy(alpha = 0.96f),
                            border = BorderStroke(1.dp, Color(0xFFFDE68A)),
                            shadowElevation = 2.dp,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 38.dp)
                                .clip(RoundedCornerShape(50))
                                .clickable { showImportantDatesSheet = true }
                                .testTag("calendar_important_dates_pill")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Star,
                                    contentDescription = null,
                                    tint = Color(0xFFD97706),
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Libur $displayedYear",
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

        // 2. Month & Year Navigator Pill Card (compact bar)
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 2.dp)
                ) {
                    CompactNavIconButton(
                        icon = Icons.Filled.KeyboardDoubleArrowLeft,
                        contentDescription = "Tahun sebelumnya",
                        tint = Color(0xFF475569),
                        testTag = "calendar_prev_year",
                        onClick = { stepMonth(-12) }
                    )
                    CompactNavIconButton(
                        icon = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                        contentDescription = "Bulan sebelumnya",
                        tint = Color(0xFF0F172A),
                        testTag = "calendar_prev_month",
                        onClick = { stepMonth(-1) }
                    )

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 4.dp)
                    ) {
                        Text(
                            text = monthTitleUppercase,
                            fontSize = 14.5.sp,
                            lineHeight = 18.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color(0xFF0F172A),
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = monthJavaSpan,
                            fontSize = 11.sp,
                            lineHeight = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color(0xFF047857),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center
                        )
                    }

                    CompactNavIconButton(
                        icon = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = "Bulan berikutnya",
                        tint = Color(0xFF0F172A),
                        testTag = "calendar_next_month",
                        onClick = { stepMonth(1) }
                    )
                    CompactNavIconButton(
                        icon = Icons.Filled.KeyboardDoubleArrowRight,
                        contentDescription = "Tahun berikutnya",
                        tint = Color(0xFF475569),
                        testTag = "calendar_next_year",
                        onClick = { stepMonth(12) }
                    )
                }
            }
        }

        // 3. Unified Calendar Card (Day-of-Week Strip + Month Grid for tighter vertical flow)
        item {
            val weeks = remember(dayCells) { dayCells.chunked(7) }
            val dayHeaders = listOf(
                "MIN" to Color(0xFFB91C1C),
                "SEN" to Color(0xFF334155),
                "SEL" to Color(0xFF334155),
                "RAB" to Color(0xFF334155),
                "KAM" to Color(0xFF334155),
                "JUM" to Color(0xFF15803D),
                "SAB" to Color(0xFF1D4ED8)
            )
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp)
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 7.dp, vertical = 7.dp)
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 2.dp)
                    ) {
                        dayHeaders.forEach { (label, bgColor) ->
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = bgColor,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(26.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = label,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }

                    weeks.forEach { week ->
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            week.forEach { cell ->
                                val cellNotes = notesByDate[cell.dateKey].orEmpty()
                                val cellHolidays = holidaysByDate[cell.dateKey].orEmpty()
                                val isToday = cell.dateKey == todayDateKey
                                val isSelected = cell.dateKey == selectedDateKey

                                val hasNationalOrCuti = cellHolidays.any {
                                    it.isNationalHoliday || it.isCutiBersama
                                } || cellNotes.any {
                                    it.category == CalendarNoteCategory.LIBUR.name
                                }
                                val hasCommemoration = !hasNationalOrCuti &&
                                    cellHolidays.any { it.isCommemoration }

                                val activeDayColor = when {
                                    hasNationalOrCuti || cell.dayOfWeek == Calendar.SUNDAY -> Color(0xFFDC2626)
                                    hasCommemoration -> Color(0xFFC026D3)
                                    cell.dayOfWeek == Calendar.FRIDAY -> Color(0xFF15803D)
                                    cell.dayOfWeek == Calendar.SATURDAY -> Color(0xFF2563EB)
                                    else -> Color(0xFF1E293B)
                                }

                                val dayNumberColor = if (cell.isCurrentMonth) {
                                    activeDayColor
                                } else {
                                    activeDayColor.copy(alpha = 0.30f)
                                }

                                val subLabelColor = when {
                                    !cell.isCurrentMonth -> Color(0xFF94A3B8).copy(alpha = 0.55f)
                                    hasNationalOrCuti || cell.dayOfWeek == Calendar.SUNDAY -> Color(0xFFDC2626)
                                    hasCommemoration -> Color(0xFFC026D3)
                                    cell.dayOfWeek == Calendar.FRIDAY -> Color(0xFF15803D)
                                    cell.dayOfWeek == Calendar.SATURDAY -> Color(0xFF2563EB)
                                    else -> Color(0xFF64748B)
                                }

                                val cellBg = when {
                                    isToday -> Color(0xFFECFDF5)
                                    isSelected -> Color(0xFFF0F9FF)
                                    cellNotes.isNotEmpty() && cell.isCurrentMonth -> {
                                        calendarCategoryPalette(
                                            CalendarNoteCategory.fromRaw(cellNotes.first().category)
                                        ).cardBg
                                    }
                                    hasNationalOrCuti && cell.isCurrentMonth -> Color(0xFFFFF1F2)
                                    hasCommemoration && cell.isCurrentMonth -> Color(0xFFFDF4FF)
                                    else -> Color.Transparent
                                }

                                val cellBorderModifier = when {
                                    isToday -> Modifier.border(
                                        width = 2.dp,
                                        color = Color(0xFF065F46),
                                        shape = RoundedCornerShape(12.dp)
                                    )
                                    isSelected -> Modifier.border(
                                        width = 1.5.dp,
                                        color = Color(0xFF0284C7),
                                        shape = RoundedCornerShape(12.dp)
                                    )
                                    else -> Modifier
                                }

                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .clip(RoundedCornerShape(10.dp))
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
                                        .padding(horizontal = 1.dp, vertical = 2.dp)
                                        .testTag("calendar_day_${cell.dateKey}")
                                ) {
                                    Text(
                                        text = "${cell.dayNumber}",
                                        fontSize = 14.sp,
                                        fontFamily = JetBrainsMonoFamily,
                                        fontWeight = if (isToday || hasNationalOrCuti || hasCommemoration || cellNotes.isNotEmpty()) {
                                            FontWeight.ExtraBold
                                        } else {
                                            FontWeight.SemiBold
                                        },
                                        color = dayNumberColor,
                                        lineHeight = 16.sp
                                    )

                                    Text(
                                        text = cell.javaneseInfo.shortSubLabel,
                                        fontSize = 8.5.sp,
                                        fontWeight = if (hasNationalOrCuti || hasCommemoration) FontWeight.Bold else FontWeight.Medium,
                                        color = subLabelColor,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Clip,
                                        lineHeight = 10.sp
                                    )

                                    Spacer(modifier = Modifier.height(2.dp))

                                    if (cellNotes.isNotEmpty()) {
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            cellNotes.take(3).forEach { n ->
                                                val dotColor = calendarCategoryPalette(
                                                    CalendarNoteCategory.fromRaw(n.category)
                                                ).accent
                                                Box(
                                                    modifier = Modifier
                                                        .size(4.5.dp)
                                                        .clip(CircleShape)
                                                        .background(
                                                            if (cell.isCurrentMonth) dotColor
                                                            else dotColor.copy(alpha = 0.4f)
                                                        )
                                                )
                                            }
                                        }
                                    } else if ((hasNationalOrCuti || hasCommemoration) && cell.isCurrentMonth) {
                                        Box(
                                            modifier = Modifier
                                                .size(4.5.dp)
                                                .clip(CircleShape)
                                                .background(
                                                    if (hasNationalOrCuti) Color(0xFFDC2626) else Color(0xFFC026D3)
                                                )
                                        )
                                    } else {
                                        Spacer(modifier = Modifier.height(4.5.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 4. Info Hari & Libur Nasional Card (Synced from Indonesian Holiday Database)
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp)
                    .testTag("calendar_info_hari_card")
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = "Info Hari & Libur Nasional",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF0F172A)
                            )
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = Color(0xFFECFDF5),
                                border = BorderStroke(1.dp, Color(0xFFA7F3D0))
                            ) {
                                Text(
                                    text = holidaySourceLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color(0xFF047857),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 1.dp)
                                )
                            }
                        }

                        Surface(
                            shape = CircleShape,
                            color = Color(0xFFF1F5F9),
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .clickable(enabled = !isHolidayLoading) {
                                    forceHolidayRefresh = true
                                    holidayRefreshTick++
                                }
                                .testTag("calendar_refresh_holidays")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                if (isHolidayLoading) {
                                    CircularProgressIndicator(
                                        strokeWidth = 2.dp,
                                        color = Color(0xFF047857),
                                        modifier = Modifier.size(16.dp)
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Filled.Refresh,
                                        contentDescription = "Perbarui database libur Indonesia",
                                        tint = Color(0xFF047857),
                                        modifier = Modifier.size(17.dp)
                                    )
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = Color(0xFFF1F5F9))

                    if (monthHolidays.isEmpty()) {
                        Text(
                            text = "Tidak ada hari libur nasional, cuti bersama, atau hari peringatan tercatat pada $monthTitleUppercase.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFF64748B)
                        )
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            monthHolidays.forEach { holiday ->
                                val dayPart = holiday.dateKey.takeLast(2).toIntOrNull()?.toString() ?: holiday.dateKey
                                val isHolidayOrCuti = holiday.isNationalHoliday || holiday.isCutiBersama
                                val accentColor = if (isHolidayOrCuti) Color(0xFFDC2626) else Color(0xFFC026D3)
                                val pillBg = if (isHolidayOrCuti) Color(0xFFFFE4E6) else Color(0xFFFAE8FF)
                                val tagLabel = when {
                                    holiday.isCutiBersama -> "Cuti Bersama"
                                    holiday.isNationalHoliday -> "Libur Nasional"
                                    else -> "Hari Peringatan"
                                }

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable {
                                            selectedDateKey = holiday.dateKey
                                            showDateNoteSheet = true
                                        }
                                        .padding(vertical = 2.dp, horizontal = 2.dp)
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = pillBg,
                                        modifier = Modifier.size(width = 32.dp, height = 30.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(
                                                text = dayPart,
                                                fontFamily = JetBrainsMonoFamily,
                                                fontWeight = FontWeight.ExtraBold,
                                                fontSize = 13.sp,
                                                color = accentColor
                                            )
                                        }
                                    }

                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = holiday.name,
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = Color(0xFF0F172A)
                                        )
                                        Text(
                                            text = tagLabel,
                                            fontSize = 11.sp,
                                            lineHeight = 14.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = accentColor
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 5. Teacher's Agenda & Catatan List for Selected Month
        item {
            Column(
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp)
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
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier
                            .heightIn(min = 36.dp)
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
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                        border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Belum ada catatan pada bulan ini. Ketuk salah satu tanggal di kalender untuk menambahkan agenda atau pengingat kelas.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFF64748B),
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        monthNotes.forEach { note ->
                            val isOfficialEvent = note.isOfficial ||
                                (currentUserId.isNotBlank() && note.userId != currentUserId)
                            CalendarNoteCompactCard(
                                note = note,
                                dateSubtitle = formatShortDateId(note.dateKey),
                                isOfficialEvent = isOfficialEvent,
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
            javaneseInfo = getJavaneseForDateKey(selectedDateKey),
            holidays = holidaysByDate[selectedDateKey].orEmpty(),
            existingNotes = notesByDate[selectedDateKey].orEmpty(),
            isBusy = isBusy,
            currentUserId = currentUserId,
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
            currentUserId = currentUserId,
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
            year = displayedYear,
            holidaysByDate = holidaysByDate,
            sourceLabel = holidaySourceLabel,
            formatDateShort = ::formatShortDateId,
            onDismiss = { showImportantDatesSheet = false },
            onSelectDateKey = { dateKey ->
                val cal = parseDateKey(dateKey)
                displayedYear = cal.get(Calendar.YEAR)
                displayedMonth = cal.get(Calendar.MONTH)
                selectedDateKey = dateKey
                showImportantDatesSheet = false
                showDateNoteSheet = true
            }
        )
    }
}

@Composable
private fun CompactNavIconButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    tint: Color,
    testTag: String,
    onClick: () -> Unit
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(width = 34.dp, height = 40.dp)
            .clip(CircleShape)
            .clickable(
                role = Role.Button,
                onClickLabel = contentDescription,
                onClick = onClick
            )
            .testTag(testTag)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(21.dp)
        )
    }
}

private fun getJavaneseForDateKey(dateKey: String): JavaneseDateInfo {
    val parts = dateKey.split("-")
    val y = parts.getOrNull(0)?.toIntOrNull() ?: 2026
    val m = parts.getOrNull(1)?.toIntOrNull() ?: 12
    val d = parts.getOrNull(2)?.toIntOrNull() ?: 7
    return JavaneseCalendarHelper.getJavaneseDate(y, m, d)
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
                monthYearPair = cellYear to cellMonth,
                javaneseInfo = JavaneseCalendarHelper.getJavaneseDate(cellYear, cellMonth + 1, cellDay)
            )
        )
        cursor.add(Calendar.DAY_OF_MONTH, 1)
    }
    return cells
}
