package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.data.attendance.StudentQrHelper
import com.example.data.model.AttendanceRulesConfig
import com.example.data.model.QrScanCheckInResult
import com.example.data.model.Student
import com.example.ui.components.PortalModalBottomSheet
import com.example.ui.components.StatusPill
import com.example.ui.theme.JetBrainsMonoFamily
import com.google.zxing.BinaryBitmap
import com.google.zxing.MultiFormatReader
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.common.HybridBinarizer
import java.util.concurrent.Executors

@Composable
fun AttendanceQrScannerSheet(
    schoolCode: String,
    students: List<Student>,
    rules: AttendanceRulesConfig,
    onDismiss: () -> Unit,
    onCheckInQrOrNis: (String) -> Result<QrScanCheckInResult>
) {
    val context = LocalContext.current
    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var cameraEnabled by remember { mutableStateOf(hasCameraPermission) }
    var permissionDeniedOnce by remember { mutableStateOf(false) }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
        cameraEnabled = granted
        if (!granted) permissionDeniedOnce = true
    }

    var manualInput by remember { mutableStateOf("") }
    var lastResult by remember { mutableStateOf<QrScanCheckInResult?>(null) }
    var lastError by remember { mutableStateOf<String?>(null) }
    var lastScannedToken by remember { mutableStateOf("") }
    var lastScannedAt by remember { mutableLongStateOf(0L) }
    var scannedTodayCount by remember { mutableStateOf(0) }

    fun processToken(token: String) {
        val res = onCheckInQrOrNis(token)
        res.onSuccess { checkIn ->
            lastResult = checkIn
            lastError = null
            scannedTodayCount++
        }.onFailure { err ->
            lastError = err.message ?: "Kode QR tidak dikenali."
        }
    }

    PortalModalBottomSheet(
        onDismiss = onDismiss,
        title = "Scan Kartu Siswa (Barcode NIK / QR)",
        subtitle = "Batas masuk ${rules.formattedCutoffTime()} (toleransi ${rules.graceMinutes} mnt)"
    ) {
        if (hasCameraPermission && cameraEnabled) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(220.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(Color(0xFF0F172A))
            ) {
                QrCameraPreviewBox(
                    onQrDetected = { raw ->
                        val now = System.currentTimeMillis()
                        if (raw != lastScannedToken || now - lastScannedAt > 2500L) {
                            lastScannedToken = raw
                            lastScannedAt = now
                            processToken(raw)
                        }
                    }
                )
                // Viewfinder framing overlay
                Box(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(144.dp)
                        .border(2.5.dp, Color(0xFF34D399), RoundedCornerShape(18.dp))
                )
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = Color.Black.copy(alpha = 0.55f),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(10.dp)
                ) {
                    Text(
                        text = "Arahkan kamera ke Barcode NIK / Kartu QR",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                    )
                }
            }
        } else {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFFF0FDFA)),
                border = BorderStroke(1.dp, Color(0xFF99F6E4)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(16.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = Color(0xFFCCFBF1),
                        modifier = Modifier.size(48.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Filled.QrCodeScanner,
                                contentDescription = null,
                                tint = Color(0xFF0F766E),
                                modifier = Modifier.size(26.dp)
                            )
                        }
                    }
                    Text(
                        text = if (permissionDeniedOnce) {
                            "Izin kamera belum diberikan. Anda tetap dapat mencatat kehadiran via input NIS atau pilih cepat siswa di bawah."
                        } else {
                            "Aktifkan kamera untuk memindai Kartu QR absensi siswa secara otomatis."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFF115E59)
                    )
                    Button(
                        onClick = {
                            if (hasCameraPermission) {
                                cameraEnabled = true
                            } else {
                                cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0F766E)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("qr_enable_camera_btn")
                    ) {
                        Icon(Icons.Filled.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Buka Kamera Scan QR")
                    }
                }
            }
        }

        // Latest Scan Result Feedback Card
        lastResult?.let { res ->
            val containerBg = if (res.isLate) Color(0xFFFFFBEB) else Color(0xFFECFDF5)
            val borderCol = if (res.isLate) Color(0xFFFDE68A) else Color(0xFFA7F3D0)
            val accentCol = if (res.isLate) Color(0xFFB45309) else Color(0xFF047857)
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = containerBg),
                border = BorderStroke(1.dp, borderCol),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("qr_scan_result_card")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(12.dp)
                ) {
                    Icon(
                        imageVector = if (res.isLate) Icons.Filled.Schedule else Icons.Filled.CheckCircle,
                        contentDescription = null,
                        tint = accentCol,
                        modifier = Modifier.size(26.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = res.student.name,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF0F172A),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = res.note,
                            style = MaterialTheme.typography.bodySmall,
                            color = accentCol
                        )
                    }
                    StatusPill(
                        text = if (res.isLate) "Terlambat" else "Tepat Waktu",
                        textColor = accentCol,
                        backgroundColor = Color.White
                    )
                }
            }
        }

        lastError?.let { err ->
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = Color(0xFFFFF1F2),
                border = BorderStroke(1.dp, Color(0xFFFECDD3)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = err,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFFBE123C),
                    modifier = Modifier.padding(12.dp)
                )
            }
        }

        // Manual NIS / QR Token Fallback
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            OutlinedTextField(
                value = manualInput,
                onValueChange = { manualInput = it },
                label = { Text("Input NIK / NIS / Kode QR Manual") },
                placeholder = { Text("Contoh: 3578... atau 2026001") },
                singleLine = true,
                modifier = Modifier
                    .weight(1f)
                    .testTag("qr_manual_input")
            )
            Button(
                onClick = {
                    val token = manualInput.trim()
                    if (token.isNotEmpty()) {
                        processToken(token)
                        manualInput = ""
                    }
                },
                enabled = manualInput.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF047857)),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("qr_manual_submit_btn")
            ) {
                Text("Check-In")
            }
        }

        if (students.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Simulasi / Scan Cepat Siswa (${students.size} siswa${if (scannedTodayCount > 0) " • $scannedTodayCount baru dipindai" else ""})",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                ) {
                    students.take(8).forEach { st ->
                        val qrToken = remember(schoolCode, st) {
                            StudentQrHelper.buildQrPayload(schoolCode, st)
                        }
                        AssistChip(
                            onClick = { processToken(qrToken) },
                            label = {
                                Text(
                                    text = "${st.name.substringBefore(" ")} (${st.nis})",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily)
                                )
                            }
                        )
                    }
                }
            }
        }

        OutlinedButton(
            onClick = onDismiss,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
        ) {
            Text("Selesai & Tutup")
        }
    }
}

@Composable
private fun QrCameraPreviewBox(
    onQrDetected: (String) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val previewView = remember { PreviewView(context) }
    val analysisExecutor = remember { Executors.newSingleThreadExecutor() }

    DisposableEffect(lifecycleOwner) {
        val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
        val mainExecutor = ContextCompat.getMainExecutor(context)

        cameraProviderFuture.addListener({
            val provider = runCatching { cameraProviderFuture.get() }.getOrNull() ?: return@addListener
            val preview = Preview.Builder().build().also {
                it.surfaceProvider = previewView.surfaceProvider
            }
            val analyzer = ImageAnalysis.Builder()
                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                .build()
                .also { imageAnalysis ->
                    val reader = MultiFormatReader()
                    imageAnalysis.setAnalyzer(analysisExecutor) { imageProxy ->
                        decodeQrFromImageProxy(reader, imageProxy)?.let { decoded ->
                            mainExecutor.execute { onQrDetected(decoded) }
                        }
                    }
                }
            runCatching {
                provider.unbindAll()
                provider.bindToLifecycle(
                    lifecycleOwner,
                    CameraSelector.DEFAULT_BACK_CAMERA,
                    preview,
                    analyzer
                )
            }
        }, mainExecutor)

        onDispose {
            runCatching {
                ProcessCameraProvider.getInstance(context).get().unbindAll()
            }
            analysisExecutor.shutdown()
        }
    }

    AndroidView(
        factory = { previewView },
        modifier = Modifier.fillMaxSize()
    )
}

private fun decodeQrFromImageProxy(reader: MultiFormatReader, imageProxy: ImageProxy): String? {
    return try {
        val plane = imageProxy.planes.firstOrNull() ?: return null
        val buffer = plane.buffer
        val data = ByteArray(buffer.remaining())
        buffer.get(data)
        val width = imageProxy.width
        val height = imageProxy.height
        if (width <= 0 || height <= 0) return null

        val source = PlanarYUVLuminanceSource(
            data,
            width,
            height,
            0,
            0,
            width,
            height,
            false
        )
        val bitmap = BinaryBitmap(HybridBinarizer(source))
        reader.decodeWithState(bitmap).text
    } catch (_: Exception) {
        null
    } finally {
        reader.reset()
        imageProxy.close()
    }
}
