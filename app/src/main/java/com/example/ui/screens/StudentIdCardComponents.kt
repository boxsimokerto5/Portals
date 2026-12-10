package com.example.ui.screens

import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FlipCameraAndroid
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.attendance.StudentQrHelper
import com.example.data.export.SchoolLetterheadStore
import com.example.data.export.SchoolReportExportHelper
import com.example.data.export.StudentCardPalette
import com.example.data.export.StudentIdCardPdfHelper
import com.example.data.model.SchoolTenant
import com.example.data.model.Student
import com.example.data.model.StudentBiodataHelper
import com.example.data.model.StudentCardCodeMode
import com.example.data.model.StudentCardLevelTheme
import com.example.data.model.StudentCardOrientation
import com.example.data.model.StudentCardPrintConfig
import com.example.ui.components.PortalModalBottomSheet
import com.example.ui.components.StatusPill
import com.example.ui.theme.JetBrainsMonoFamily
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

/**
 * Interactive CR80 Student ID Card preview supporting Front/Back flip,
 * Landscape/Portrait orientation, TK/SD/SMP/SMA themes, school logo, photo, and NIK Barcode.
 */
@Composable
fun StudentIdCardVisualPreview(
    school: SchoolTenant,
    student: Student,
    config: StudentCardPrintConfig,
    showBackSide: Boolean,
    onToggleSide: () -> Unit,
    modifier: Modifier = Modifier
) {
    val resolvedTheme = remember(config.themeOverride, student.jenjang, student.className, school.name) {
        StudentCardLevelTheme.resolve(
            overrideTheme = config.themeOverride,
            studentJenjang = student.jenjang,
            studentClassName = student.className,
            schoolName = school.name
        )
    }
    val palette = remember(resolvedTheme) { StudentIdCardPdfHelper.paletteFor(resolvedTheme) }
    val logoBitmap = remember(school.logoBase64) { SchoolLetterheadStore.decodeLogoBitmap(school.logoBase64) }

    val (barcodeToken, isNik) = remember(student) { StudentQrHelper.resolveBarcodeToken(student) }
    val displayToken = remember(barcodeToken, isNik, config.maskNikDigits) {
        if (config.maskNikDigits) StudentQrHelper.maskNikForDisplay(barcodeToken, isNik) else barcodeToken
    }
    val barcodeBitmap = remember(barcodeToken) {
        StudentQrHelper.generateBarcode128Bitmap(barcodeToken, widthPx = 560, heightPx = 110)
    }
    val qrPayload = remember(school.schoolCode, student) {
        StudentQrHelper.buildQrPayload(school.schoolCode, student)
    }
    val qrBitmap = remember(qrPayload, palette.headerStart) {
        StudentQrHelper.generateQrBitmap(qrPayload, sizePx = 220, darkColor = palette.headerStart)
    }

    val isLandscape = config.orientation == StudentCardOrientation.LANDSCAPE
    val cardModifier = if (isLandscape) {
        modifier
            .fillMaxWidth()
            .widthIn(max = 420.dp)
            .aspectRatio(85.6f / 54f)
    } else {
        modifier
            .widthIn(max = 260.dp)
            .fillMaxWidth(0.74f)
            .aspectRatio(54f / 85.6f)
    }

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = Color(palette.bodyBg)),
        border = BorderStroke(1.5.dp, Color(palette.borderColor)),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
        modifier = cardModifier
            .clickable(onClick = onToggleSide)
            .testTag("student_id_card_preview")
    ) {
        AnimatedContent(targetState = showBackSide, label = "card_flip") { isBack ->
            if (!isBack) {
                if (isLandscape) {
                    LandscapeFrontCardContent(
                        school = school,
                        student = student,
                        logoBitmap = logoBitmap,
                        palette = palette,
                        config = config,
                        barcodeBitmap = barcodeBitmap,
                        qrBitmap = qrBitmap,
                        displayToken = displayToken,
                        isNik = isNik
                    )
                } else {
                    PortraitFrontCardContent(
                        school = school,
                        student = student,
                        logoBitmap = logoBitmap,
                        palette = palette,
                        config = config,
                        barcodeBitmap = barcodeBitmap,
                        qrBitmap = qrBitmap,
                        displayToken = displayToken,
                        isNik = isNik
                    )
                }
            } else {
                BackSideCardContent(
                    school = school,
                    student = student,
                    logoBitmap = logoBitmap,
                    palette = palette,
                    config = config
                )
            }
        }
    }
}

@Composable
private fun CardHeaderBanner(
    school: SchoolTenant,
    logoBitmap: Bitmap?,
    palette: StudentCardPalette,
    compact: Boolean
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.horizontalGradient(
                        listOf(Color(palette.headerStart), Color(palette.headerEnd))
                    )
                )
                .padding(horizontal = 10.dp, vertical = if (compact) 7.dp else 8.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(if (compact) 30.dp else 32.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color.White)
                    .padding(2.dp)
            ) {
                if (logoBitmap != null) {
                    Image(
                        bitmap = logoBitmap.asImageBitmap(),
                        contentDescription = "Logo ${school.name}",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    val initials = school.name.split(" ")
                        .filter { it.isNotBlank() }
                        .take(2)
                        .joinToString("") { it.first().uppercaseChar().toString() }
                        .ifBlank { "PS" }
                    Text(
                        text = initials,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color(palette.headerStart)
                    )
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = school.name.ifBlank { "Portal Sekolah" }.uppercase(Locale.forLanguageTag("id-ID")),
                    fontSize = if (compact) 10.sp else 11.sp,
                    lineHeight = 13.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val sub = buildString {
                    append(palette.theme.cardTitle)
                    if (school.npsn.isNotBlank()) append(" • NPSN ${school.npsn}")
                }
                Text(
                    text = sub,
                    fontSize = 8.5.sp,
                    lineHeight = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White.copy(alpha = 0.9f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = Color(palette.accentColor)
            ) {
                Text(
                    text = palette.theme.code.takeIf { it != "AUTO" } ?: "SD",
                    fontSize = 8.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(3.dp)
                .background(Color(palette.accentColor))
        )
    }
}

@Composable
private fun CardStudentPhotoBox(
    student: Student,
    palette: StudentCardPalette,
    modifier: Modifier = Modifier
) {
    val photoUrl = remember(student.id, student.photo) {
        StudentBiodataHelper.buildStudentPhotoUrl(student, thumb = "240x240")
    }
    val initials = remember(student.name) {
        student.name.split(" ")
            .filter { it.isNotBlank() }
            .take(2)
            .joinToString("") { it.first().uppercaseChar().toString() }
            .ifBlank { "S" }
    }
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(Color(palette.badgeBg))
            .border(1.2.dp, Color(palette.borderColor), RoundedCornerShape(10.dp))
    ) {
        Text(
            text = initials,
            fontSize = 18.sp,
            fontWeight = FontWeight.ExtraBold,
            color = Color(palette.badgeText)
        )
        if (!photoUrl.isNullOrBlank()) {
            AsyncImage(
                model = photoUrl,
                contentDescription = "Foto ${student.name}",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

@Composable
private fun CardBarcodeFooter(
    palette: StudentCardPalette,
    config: StudentCardPrintConfig,
    barcodeBitmap: Bitmap,
    qrBitmap: Bitmap,
    displayToken: String,
    isNik: Boolean,
    student: Student
) {
    val prefix = if (isNik) "NIK" else if (student.nisn.isNotBlank()) "NISN" else "NIS"
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .fillMaxWidth()
            .background(Color(palette.footerBg))
            .padding(horizontal = 10.dp, vertical = 5.dp)
    ) {
        when (config.codeMode) {
            StudentCardCodeMode.QR_ONLY -> {
                Surface(shape = RoundedCornerShape(6.dp), color = Color.White) {
                    Image(
                        bitmap = qrBitmap.asImageBitmap(),
                        contentDescription = "QR ${student.name}",
                        modifier = Modifier
                            .size(34.dp)
                            .padding(2.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Scan QR Absensi & Jemput",
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF0F172A),
                        maxLines = 1
                    )
                    Text(
                        text = "$prefix: $displayToken",
                        fontSize = 8.5.sp,
                        fontFamily = JetBrainsMonoFamily,
                        color = Color(0xFF334155),
                        maxLines = 1
                    )
                }
            }

            StudentCardCodeMode.BARCODE_NIK -> {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Surface(
                        shape = RoundedCornerShape(4.dp),
                        color = Color.White,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(26.dp)
                    ) {
                        Image(
                            bitmap = barcodeBitmap.asImageBitmap(),
                            contentDescription = "Barcode $prefix",
                            contentScale = ContentScale.FillBounds,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 4.dp, vertical = 2.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(1.dp))
                    Text(
                        text = "$prefix: $displayToken",
                        fontSize = 8.5.sp,
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF0F172A),
                        maxLines = 1
                    )
                }
            }

            StudentCardCodeMode.DUAL_NIK_AND_QR -> {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        shape = RoundedCornerShape(4.dp),
                        color = Color.White,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(25.dp)
                    ) {
                        Image(
                            bitmap = barcodeBitmap.asImageBitmap(),
                            contentDescription = "Barcode $prefix",
                            contentScale = ContentScale.FillBounds,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 3.dp, vertical = 2.dp)
                        )
                    }
                    Text(
                        text = "$prefix: $displayToken",
                        fontSize = 8.sp,
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF0F172A),
                        maxLines = 1
                    )
                }
                Surface(shape = RoundedCornerShape(6.dp), color = Color.White) {
                    Image(
                        bitmap = qrBitmap.asImageBitmap(),
                        contentDescription = "QR ${student.name}",
                        modifier = Modifier
                            .size(34.dp)
                            .padding(2.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun LandscapeFrontCardContent(
    school: SchoolTenant,
    student: Student,
    logoBitmap: Bitmap?,
    palette: StudentCardPalette,
    config: StudentCardPrintConfig,
    barcodeBitmap: Bitmap,
    qrBitmap: Bitmap,
    displayToken: String,
    isNik: Boolean
) {
    Column(modifier = Modifier.fillMaxSize()) {
        CardHeaderBanner(school = school, logoBitmap = logoBitmap, palette = palette, compact = true)
        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 6.dp)
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                CardStudentPhotoBox(
                    student = student,
                    palette = palette,
                    modifier = Modifier
                        .width(56.dp)
                        .height(68.dp)
                )
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = Color(palette.badgeBg)
                ) {
                    Text(
                        text = student.className.ifBlank { palette.levelTag },
                        fontSize = 8.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(palette.badgeText),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }
            Column(
                verticalArrangement = Arrangement.spacedBy(2.dp),
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = student.name,
                    fontSize = 13.sp,
                    lineHeight = 15.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color(0xFF0F172A),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = buildString {
                        append("NIS: ${student.nis.ifBlank { "-" }}")
                        if (student.nisn.isNotBlank()) append(" • NISN: ${student.nisn}")
                    },
                    fontSize = 9.5.sp,
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.Bold,
                    color = Color(palette.headerStart),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val ttl = StudentBiodataHelper.formatBirthPlaceAndDate(student.birthPlace, student.birthDate)
                if (ttl != "-") {
                    Text(
                        text = "TTL: $ttl",
                        fontSize = 9.sp,
                        color = Color(0xFF475569),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (palette.theme == StudentCardLevelTheme.TK) {
                    Text(
                        text = "Wali: ${student.parentName.ifBlank { "-" }}",
                        fontSize = 9.sp,
                        color = Color(0xFF475569),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val addr = student.address.ifBlank { student.district }
                    if (addr.isNotBlank()) {
                        Text(
                            text = "Alamat: $addr",
                            fontSize = 8.5.sp,
                            color = Color(0xFF64748B),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                } else {
                    val meta = listOfNotNull(
                        StudentBiodataHelper.formatGenderPill(student.gender).takeIf { it.isNotBlank() },
                        "TA ${config.academicYear}".takeIf { config.academicYear.isNotBlank() }
                    ).joinToString(" • ")
                    if (meta.isNotBlank()) {
                        Text(
                            text = meta,
                            fontSize = 9.sp,
                            color = Color(0xFF475569),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = "Berlaku: ${config.validUntilLabel.ifBlank { "Selama Aktif" }}",
                        fontSize = 8.5.sp,
                        color = Color(0xFF64748B),
                        maxLines = 1
                    )
                }
            }
        }
        CardBarcodeFooter(
            palette = palette,
            config = config,
            barcodeBitmap = barcodeBitmap,
            qrBitmap = qrBitmap,
            displayToken = displayToken,
            isNik = isNik,
            student = student
        )
    }
}

@Composable
private fun PortraitFrontCardContent(
    school: SchoolTenant,
    student: Student,
    logoBitmap: Bitmap?,
    palette: StudentCardPalette,
    config: StudentCardPrintConfig,
    barcodeBitmap: Bitmap,
    qrBitmap: Bitmap,
    displayToken: String,
    isNik: Boolean
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.fillMaxSize()
    ) {
        CardHeaderBanner(school = school, logoBitmap = logoBitmap, palette = palette, compact = false)
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 6.dp)
        ) {
            CardStudentPhotoBox(
                student = student,
                palette = palette,
                modifier = Modifier
                    .width(74.dp)
                    .height(88.dp)
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = student.name,
                fontSize = 13.sp,
                lineHeight = 15.sp,
                fontWeight = FontWeight.ExtraBold,
                color = Color(0xFF0F172A),
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(4.dp))
            Surface(shape = RoundedCornerShape(999.dp), color = Color(palette.badgeBg)) {
                Text(
                    text = "${palette.levelTag} • ${student.className.ifBlank { "-" }}",
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(palette.badgeText),
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = buildString {
                    append("NIS ${student.nis.ifBlank { "-" }}")
                    if (student.nisn.isNotBlank()) append(" • ${student.nisn}")
                },
                fontSize = 9.5.sp,
                fontFamily = JetBrainsMonoFamily,
                fontWeight = FontWeight.Bold,
                color = Color(palette.headerStart),
                maxLines = 1
            )
            val second = if (palette.theme == StudentCardLevelTheme.TK) {
                "Wali: ${student.parentName.ifBlank { "-" }}"
            } else {
                val ttl = StudentBiodataHelper.formatBirthPlaceAndDate(student.birthPlace, student.birthDate)
                if (ttl != "-") ttl else "TA ${config.academicYear}"
            }
            Text(
                text = second,
                fontSize = 9.sp,
                color = Color(0xFF475569),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        CardBarcodeFooter(
            palette = palette,
            config = config,
            barcodeBitmap = barcodeBitmap,
            qrBitmap = qrBitmap,
            displayToken = displayToken,
            isNik = isNik,
            student = student
        )
    }
}

@Composable
private fun BackSideCardContent(
    school: SchoolTenant,
    student: Student,
    logoBitmap: Bitmap?,
    palette: StudentCardPalette,
    config: StudentCardPrintConfig
) {
    Column(modifier = Modifier.fillMaxSize()) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(palette.headerStart))
                .padding(vertical = 7.dp, horizontal = 10.dp)
        ) {
            Text(
                text = "TATA TERTIB & PENGESAHAN • ${palette.levelTag}",
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                maxLines = 1
            )
        }
        Column(
            verticalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(10.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = "KETENTUAN PENGGUNAAN KARTU:",
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(palette.headerStart)
                )
                val rules = if (palette.theme == StudentCardLevelTheme.TK) {
                    listOf(
                        "1. Harap dikenakan saat berangkat & pulang sekolah.",
                        "2. Scan barcode/QR untuk absensi & verifikasi penjemput.",
                        "3. Hubungi sekolah/wali jika anak dalam keadaan darurat."
                    )
                } else {
                    listOf(
                        "1. Kartu berlaku selama tercatat sebagai siswa aktif.",
                        "2. Digunakan untuk presensi, perpustakaan & penjemputan.",
                        "3. Dilarang memindahtangankan kartu kepada pihak lain."
                    )
                }
                rules.forEach { line ->
                    Text(text = line, fontSize = 8.5.sp, lineHeight = 11.sp, color = Color(0xFF334155))
                }
                val contact = listOfNotNull(
                    school.address.takeIf { it.isNotBlank() },
                    school.phone.takeIf { it.isNotBlank() }?.let { "Telp. $it" }
                ).joinToString(" • ").ifBlank { config.emergencyNote }
                Text(
                    text = contact,
                    fontSize = 8.sp,
                    lineHeight = 10.sp,
                    color = Color(0xFF64748B),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    if (logoBitmap != null) {
                        Image(
                            bitmap = logoBitmap.asImageBitmap(),
                            contentDescription = null,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Text(
                        text = "${student.name} (${student.nis.ifBlank { "-" }})",
                        fontSize = 8.sp,
                        color = Color(0xFF475569),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text("Mengetahui, Kepala Sekolah", fontSize = 8.sp, color = Color(0xFF475569))
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = school.principalName.ifBlank { "Kepala Sekolah" },
                        fontSize = 8.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF0F172A)
                    )
                    if (school.principalNip.isNotBlank()) {
                        Text(
                            text = "NIP. ${school.principalNip}",
                            fontSize = 7.5.sp,
                            color = Color(0xFF64748B)
                        )
                    }
                }
            }
        }
    }
}

/**
 * Digital Student ID Card sheet for Parents (live preview + Barcode NIK + Print/Save PDF).
 */
@Composable
fun ParentDigitalStudentCardSheet(
    school: SchoolTenant,
    student: Student,
    onShowMessage: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var showBackSide by remember { mutableStateOf(false) }
    var config by remember {
        mutableStateOf(
            StudentCardPrintConfig(
                orientation = StudentCardOrientation.LANDSCAPE,
                codeMode = StudentCardCodeMode.DUAL_NIK_AND_QR,
                maskNikDigits = true,
                includeBackSide = true
            )
        )
    }
    var isExporting by remember { mutableStateOf(false) }
    var pendingPdfFile by remember { mutableStateOf<File?>(null) }
    val savePdfLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        val src = pendingPdfFile
        pendingPdfFile = null
        if (uri != null && src != null) {
            scope.launch {
                val res = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openOutputStream(uri)?.use { out ->
                            src.inputStream().use { inp -> inp.copyTo(out) }
                        } ?: error("Tidak dapat menulis file PDF.")
                    }
                }
                res.onSuccess { onShowMessage("Kartu Siswa PDF berhasil disimpan.") }
                    .onFailure { onShowMessage(it.message ?: "Gagal menyimpan file PDF.") }
            }
        }
    }

    val resolvedTheme = StudentCardLevelTheme.resolve(
        overrideTheme = config.themeOverride,
        studentJenjang = student.jenjang,
        studentClassName = student.className,
        schoolName = school.name
    )

    PortalModalBottomSheet(
        onDismiss = onDismiss,
        title = "Kartu Siswa Digital",
        subtitle = "${school.name} • Jenjang ${resolvedTheme.label}"
    ) {
        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            StatusPill(
                text = if (showBackSide) "Sisi Belakang" else "Sisi Depan",
                textColor = Color(0xFF0F766E),
                backgroundColor = Color(0xFFCCFBF1)
            )
            OutlinedButton(
                onClick = { showBackSide = !showBackSide },
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("parent_card_flip_btn")
            ) {
                Icon(Icons.Filled.FlipCameraAndroid, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(if (showBackSide) "Lihat Depan" else "Putar Kartu")
            }
        }

        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxWidth()) {
            StudentIdCardVisualPreview(
                school = school,
                student = student,
                config = config,
                showBackSide = showBackSide,
                onToggleSide = { showBackSide = !showBackSide }
            )
        }

        Text(
            text = "Ketuk kartu untuk membalik. Tunjukkan Barcode NIK atau QR ini saat scan absen atau penjemputan di gerbang.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        // Orientation & Code Mode toggles
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            StudentCardOrientation.entries.forEach { ori ->
                FilterChip(
                    selected = config.orientation == ori,
                    onClick = { config = config.copy(orientation = ori) },
                    label = { Text(ori.label) }
                )
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            StudentCardCodeMode.entries.forEach { mode ->
                FilterChip(
                    selected = config.codeMode == mode,
                    onClick = { config = config.copy(codeMode = mode) },
                    label = { Text(mode.label, maxLines = 1) }
                )
            }
        }

        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = if (config.maskNikDigits) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                        contentDescription = null,
                        tint = Color(0xFF0F766E)
                    )
                    Column {
                        Text("Sensor Sebagian Digit NIK", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                        Text(
                            text = if (config.maskNikDigits) "Menampilkan format 3578••••••••0012 (lebih aman)" else "Menampilkan 16 digit NIK penuh",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Switch(
                    checked = config.maskNikDigits,
                    onCheckedChange = { config = config.copy(maskNikDigits = it) }
                )
            }
        }

        if (isExporting) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(
                onClick = {
                    scope.launch {
                        isExporting = true
                        val res = withContext(Dispatchers.IO) {
                            StudentIdCardPdfHelper.generateStudentIdCardsPdf(
                                context = context,
                                school = school,
                                scopeLabel = student.name,
                                students = listOf(student),
                                config = config
                            )
                        }
                        isExporting = false
                        res.onSuccess { file ->
                            pendingPdfFile = file
                            savePdfLauncher.launch(file.name)
                        }.onFailure { onShowMessage(it.message ?: "Gagal menyiapkan PDF kartu.") }
                    }
                },
                enabled = !isExporting,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
            ) {
                Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Simpan PDF")
            }
            Button(
                onClick = {
                    scope.launch {
                        isExporting = true
                        val res = withContext(Dispatchers.IO) {
                            StudentIdCardPdfHelper.generateStudentIdCardsPdf(
                                context = context,
                                school = school,
                                scopeLabel = student.name,
                                students = listOf(student),
                                config = config
                            )
                        }
                        isExporting = false
                        res.onSuccess { file ->
                            SchoolReportExportHelper.printPdfFile(context, file, "Kartu Siswa ${student.name}")
                                .onFailure { onShowMessage(it.message ?: "Gagal mencetak kartu.") }
                        }.onFailure { onShowMessage(it.message ?: "Gagal membuat PDF kartu.") }
                    }
                },
                enabled = !isExporting,
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0369A1)),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
            ) {
                Icon(Icons.Filled.Print, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Cetak Kartu")
            }
        }

        OutlinedButton(
            onClick = {
                scope.launch {
                    isExporting = true
                    val res = withContext(Dispatchers.IO) {
                        StudentIdCardPdfHelper.generateStudentIdCardsPdf(
                            context = context,
                            school = school,
                            scopeLabel = student.name,
                            students = listOf(student),
                            config = config
                        )
                    }
                    isExporting = false
                    res.onSuccess { file ->
                        SchoolReportExportHelper.shareExportFile(
                            context,
                            file,
                            "application/pdf",
                            "Bagikan Kartu Siswa ${student.name}"
                        )
                    }.onFailure { onShowMessage(it.message ?: "Gagal membagikan PDF kartu.") }
                }
            },
            enabled = !isExporting,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
        ) {
            Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("Bagikan PDF ke WhatsApp / Galeri")
        }

        OutlinedButton(
            onClick = onDismiss,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
        ) {
            Text("Tutup")
        }
    }
}
