package com.example.data.model

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class PortalRole(val raw: String, val label: String) {
    SUPERADMIN("superadmin", "Superadmin Nasional"),
    SCHOOL_ADMIN("school_admin", "Admin Sekolah"),
    TEACHER("teacher", "Guru / Wali Kelas"),
    PARENT("parent", "Orang Tua / Wali Murid");

    companion object {
        fun fromRawOrNull(raw: String?): PortalRole? {
            val normalized = raw?.trim()?.lowercase()?.replace('-', '_')?.replace(' ', '_')
                ?.takeIf { it.isNotEmpty() } ?: return null
            return when (normalized) {
                "superadmin", "super_admin", "superadmin_nasional" -> SUPERADMIN
                "school_admin", "schooladmin", "admin_sekolah", "kepala_sekolah" -> SCHOOL_ADMIN
                "parent", "orang_tua", "wali", "wali_murid" -> PARENT
                "teacher", "guru", "wali_kelas" -> TEACHER
                else -> entries.firstOrNull { it.raw.equals(normalized, ignoreCase = true) }
            }
        }

        fun fromRaw(raw: String?): PortalRole = fromRawOrNull(raw) ?: TEACHER
    }
}

enum class AttendanceStatus(val label: String, val shortCode: String) {
    HADIR("Hadir", "H"),
    IZIN("Izin", "I"),
    SAKIT("Sakit", "S"),
    ALPHA("Alpha", "A"),
    BELUM("Belum Absen", "-");

    companion object {
        fun fromRaw(raw: String): AttendanceStatus =
            entries.firstOrNull { it.name == raw } ?: BELUM
    }
}

enum class SavingsTxType(val label: String) {
    DEPOSIT("Setoran"),
    WITHDRAWAL("Penarikan");

    companion object {
        fun fromRaw(raw: String): SavingsTxType =
            entries.firstOrNull { it.name == raw } ?: DEPOSIT
    }
}

enum class LiaisonCategory(val label: String) {
    UMUM("Umum"),
    TUGAS("Tugas / PR"),
    PRESTASI("Prestasi"),
    PERHATIAN("Perlu Perhatian");

    companion object {
        fun fromRaw(raw: String): LiaisonCategory =
            entries.firstOrNull { it.name == raw } ?: UMUM
    }
}

enum class ChatSenderRole(val label: String) {
    TEACHER("Guru"),
    PARENT("Orang Tua");

    companion object {
        fun fromRaw(raw: String): ChatSenderRole =
            entries.firstOrNull { it.name == raw } ?: TEACHER
    }
}

enum class CalendarNoteCategory(val label: String) {
    AGENDA("Agenda Kelas"),
    UJIAN("PTS / PAS / Ujian"),
    RAPAT("Rapat Wali Murid"),
    RAPOR("Bagi Rapor"),
    PENGINGAT("Pengingat"),
    LIBUR("Libur Khusus / Sekolah");

    companion object {
        fun fromRaw(raw: String): CalendarNoteCategory =
            entries.firstOrNull { it.name == raw } ?: AGENDA
    }
}

data class SchoolTenant(
    val id: String = "",
    val ownerId: String = "",
    val schoolCode: String = "",
    val name: String = "",
    val npsn: String = "",
    val city: String = "",
    val province: String = "",
    val headerSubtitle: String = "",
    val address: String = "",
    val phone: String = "",
    val principalName: String = "",
    val principalNip: String = "",
    val logoBase64: String = "",
    val active: Boolean = true,
    val createdAt: Long? = null,
    val updatedAt: Long? = null
)

data class TeacherProfile(
    val id: String = "",
    val userId: String = "",
    val schoolId: String = "",
    val schoolCode: String = "SDN-NUSANTARA-01",
    val role: String = PortalRole.TEACHER.raw,
    val displayName: String = "",
    val schoolName: String = "SDN Nusantara 01",
    val className: String = "Kelas 5A",
    val email: String? = null,
    val phone: String = "",
    val linkedStudentId: String = "",
    val createdBy: String = "",
    val active: Boolean = true,
    val mustChangePassword: Boolean = false,
    val createdAt: Long? = null,
    val updatedAt: Long? = null
)

data class Student(
    val id: String = "",
    val userId: String = "",
    val schoolId: String = "",
    val schoolCode: String = "",
    val name: String = "",
    val nis: String = "",
    val className: String = "",
    val parentName: String = "",
    val parentUserId: String = "",
    val attendanceToday: String = AttendanceStatus.BELUM.name,
    val savingsBalance: Long = 0L,
    val createdAt: Long? = null,
    val updatedAt: Long? = null,
    val jenjang: String = "",
    val gender: String = "",
    val nik: String = "",
    val noKk: String = "",
    val nisn: String = "",
    val birthPlace: String = "",
    val birthDate: String = "",
    val motherName: String = "",
    val address: String = "",
    val district: String = "",
    val photo: String = ""
)

data class StudentBiodataInput(
    val jenjang: String = "",
    val gender: String = "",
    val nik: String = "",
    val noKk: String = "",
    val nisn: String = "",
    val birthPlace: String = "",
    val birthDate: String = "",
    val motherName: String = "",
    val address: String = "",
    val district: String = ""
)

data class GradeRecord(
    val id: String = "",
    val userId: String = "",
    val studentId: String = "",
    val studentName: String = "",
    val subject: String = "",
    val assessmentTitle: String = "",
    val score: Long = 0L,
    val maxScore: Long = 100L,
    val notes: String? = null,
    val createdAt: Long? = null,
    val updatedAt: Long? = null
)

data class AttendanceRecord(
    val id: String = "",
    val userId: String = "",
    val studentId: String = "",
    val studentName: String = "",
    val dateKey: String = "",
    val status: String = AttendanceStatus.HADIR.name,
    val note: String? = null,
    val createdAt: Long? = null,
    val updatedAt: Long? = null
)

data class SavingsTransaction(
    val id: String = "",
    val userId: String = "",
    val studentId: String = "",
    val studentName: String = "",
    val txType: String = SavingsTxType.DEPOSIT.name,
    val amount: Long = 0L,
    val note: String? = null,
    val createdAt: Long? = null,
    val updatedAt: Long? = null
)

data class LiaisonNote(
    val id: String = "",
    val userId: String = "",
    val studentId: String = "",
    val studentName: String = "",
    val category: String = LiaisonCategory.UMUM.name,
    val title: String = "",
    val content: String = "",
    val parentAck: Boolean = false,
    val createdAt: Long? = null,
    val updatedAt: Long? = null,
    val schoolId: String = "",
    val schoolCode: String = "",
    val isPinned: Boolean = false,
    val showPopup: Boolean = false,
    val dueDateKey: String = "",
    val checklistItems: List<String> = emptyList(),
    val attachment: String = "",
    val attachmentUrl: String = "",
    val replyCount: Int = 0,
    val lastReplyPreview: String = "",
    val lastReplyAuthor: String = "",
    val ackCount: Int = 0
)

data class LiaisonReply(
    val id: String = "",
    val noteId: String = "",
    val userId: String = "",
    val teacherUserId: String = "",
    val schoolId: String = "",
    val studentId: String = "",
    val studentName: String = "",
    val senderRole: String = ChatSenderRole.PARENT.name,
    val senderName: String = "",
    val message: String = "",
    val attachment: String = "",
    val attachmentUrl: String = "",
    val createdAt: Long? = null,
    val updatedAt: Long? = null
)

data class LiaisonAckRecord(
    val id: String = "",
    val noteId: String = "",
    val schoolId: String = "",
    val teacherUserId: String = "",
    val studentId: String = "",
    val studentName: String = "",
    val parentUserId: String = "",
    val parentName: String = "",
    val acknowledged: Boolean = false,
    val checkedItems: List<String> = emptyList(),
    val quickResponse: String = "",
    val createdAt: Long? = null,
    val updatedAt: Long? = null
)

data class LiaisonTemplate(
    val id: String,
    val label: String,
    val category: LiaisonCategory,
    val defaultTitle: String,
    val defaultContent: String,
    val defaultChecklist: List<String> = emptyList(),
    val defaultShowPopup: Boolean = false,
    val targetAllClass: Boolean = true
)

data class ChatThread(
    val id: String = "",
    val userId: String = "",
    val studentId: String = "",
    val studentName: String = "",
    val parentName: String = "",
    val lastMessage: String = "",
    val unreadCount: Long = 0L,
    val createdAt: Long? = null,
    val updatedAt: Long? = null
)

data class ChatMessage(
    val id: String = "",
    val userId: String = "",
    val threadId: String = "",
    val senderRole: String = ChatSenderRole.TEACHER.name,
    val senderName: String = "",
    val text: String = "",
    val createdAt: Long? = null,
    val updatedAt: Long? = null
)

data class CalendarNote(
    val id: String = "",
    val userId: String = "",
    val schoolId: String = "",
    val dateKey: String = "",
    val category: String = CalendarNoteCategory.AGENDA.name,
    val title: String = "",
    val description: String? = null,
    val done: Boolean = false,
    val isOfficial: Boolean = false,
    val createdAt: Long? = null,
    val updatedAt: Long? = null
)

enum class BannerThemeStyle {
    EMERALD,
    SKY,
    AMBER,
    TEAL
}

/**
 * Announcement banner shown in the Beranda auto-slider.
 * Managed remotely via PocketBase info_banners collection by Superadmin & School Admin.
 */
data class SchoolInfoBanner(
    val id: String = "",
    val schoolCode: String = "",
    val badge: String = "",
    val title: String = "",
    val subtitle: String = "",
    val dateLabel: String = "",
    val themeStyle: String = BannerThemeStyle.EMERALD.name,
    val isActive: Boolean = true,
    val sortOrder: Int = 0
)

enum class RegistrationStatus(val label: String) {
    PENDING("Menunggu Persetujuan"),
    APPROVED("Disetujui"),
    REJECTED("Ditolak");

    companion object {
        fun fromRaw(raw: String?): RegistrationStatus =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: PENDING
    }
}

data class SchoolRegistration(
    val id: String = "",
    val regCode: String = "",
    val adminName: String = "",
    val adminPhone: String = "",
    val adminEmail: String = "",
    val schoolName: String = "",
    val schoolCode: String = "",
    val npsn: String = "",
    val city: String = "",
    val province: String = "",
    val status: String = RegistrationStatus.PENDING.name,
    val reviewNote: String = "",
    val approvedSchoolId: String = "",
    val approvedUserId: String = "",
    val createdAt: Long? = null,
    val updatedAt: Long? = null
)

data class ApprovedSchoolCredentials(
    val registration: SchoolRegistration,
    val loginEmail: String,
    val generatedPassword: String,
    val schoolCode: String,
    val schoolId: String
)

data class SchoolClassRoom(
    val id: String = "",
    val schoolId: String = "",
    val schoolCode: String = "",
    val className: String = "",
    val academicYear: String = "2025/2026",
    val teacherUserId: String = "",
    val teacherName: String = "",
    val active: Boolean = true,
    val createdAt: Long? = null
)

data class SchoolSubject(
    val id: String = "",
    val schoolId: String = "",
    val schoolCode: String = "",
    val name: String = "",
    val code: String = "",
    val kkm: Int = 75,
    val sortOrder: Int = 0,
    val active: Boolean = true,
    val createdAt: Long? = null,
    val updatedAt: Long? = null
)

data class GeneratedAccountCredential(
    val role: PortalRole,
    val displayName: String,
    val email: String,
    val password: String,
    val phone: String = "",
    val className: String = "",
    val studentName: String = "",
    val schoolCode: String = ""
)

data class CsvBatchImportReport(
    val totalRows: Int,
    val successCount: Int,
    val skippedCount: Int,
    val errors: List<String>,
    val createdCredentials: List<GeneratedAccountCredential>
)

enum class ClassAttendanceProgress(val label: String) {
    COMPLETE("Sudah Diabsen"),
    PARTIAL("Sebagian Diabsen"),
    NOT_TAKEN("Belum Diabsen"),
    NO_STUDENTS("Belum Ada Siswa")
}

data class ClassDailyMonitoringSummary(
    val classId: String,
    val className: String,
    val academicYear: String,
    val teacherUserId: String,
    val teacherName: String,
    val teacherPhone: String,
    val totalStudents: Int,
    val hadirCount: Int,
    val sakitCount: Int,
    val izinCount: Int,
    val alphaCount: Int,
    val belumCount: Int,
    val totalSavings: Long,
    val averageSavings: Long,
    val progress: ClassAttendanceProgress,
    val students: List<Student>,
    val attendanceByStudentId: Map<String, AttendanceRecord>
) {
    val markedCount: Int get() = hadirCount + sakitCount + izinCount + alphaCount
    val attendanceRatePercent: Int
        get() = if (totalStudents <= 0) 0 else ((hadirCount * 100.0) / totalStudents).toInt()
}

data class SchoolMonitoringTotals(
    val dateKey: String,
    val totalClasses: Int,
    val completeClasses: Int,
    val partialClasses: Int,
    val notTakenClasses: Int,
    val totalStudents: Int,
    val totalHadir: Int,
    val totalSakit: Int,
    val totalIzin: Int,
    val totalAlpha: Int,
    val totalBelum: Int,
    val totalSavings: Long
) {
    val attendanceRatePercent: Int
        get() = if (totalStudents <= 0) 0 else ((totalHadir * 100.0) / totalStudents).toInt()
    val pendingClassesCount: Int
        get() = notTakenClasses + partialClasses
}

data class ClassPromotionReport(
    val promotedCount: Int,
    val retainedCount: Int,
    val targetLabel: String,
    val academicYear: String,
    val isGraduation: Boolean
)

data class StudentMonthlyAttendanceSummary(
    val student: Student,
    val hadirCount: Int,
    val sakitCount: Int,
    val izinCount: Int,
    val alphaCount: Int
) {
    val recordedDays: Int get() = hadirCount + sakitCount + izinCount + alphaCount
    val attendancePercent: Int
        get() = if (recordedDays <= 0) 0 else ((hadirCount * 100.0) / recordedDays).toInt()
}

data class PrintableAccountCard(
    val roleLabel: String,
    val displayName: String,
    val studentName: String = "",
    val nis: String = "",
    val className: String = "",
    val email: String = "",
    val phone: String = "",
    val password: String = "",
    val schoolCode: String = ""
)

data class SchoolDeleteReport(
    val schoolName: String,
    val schoolCode: String,
    val deletedRecordsCount: Int
)

data class ResolvedSchoolAdminInfo(
    val profile: TeacherProfile?,
    val userId: String,
    val displayName: String,
    val email: String,
    val phone: String,
    val mustChangePassword: Boolean?
)

data class StudentActivitySummary(
    val grades: List<GradeRecord> = emptyList(),
    val attendance: List<AttendanceRecord> = emptyList(),
    val savings: List<SavingsTransaction> = emptyList(),
    val liaisonNotes: List<LiaisonNote> = emptyList()
)

enum class AttendanceRecapPeriod(val label: String) {
    DAILY("Harian"),
    MONTHLY("Bulanan"),
    SEMESTER("Semester"),
    YEARLY("Tahunan")
}

enum class LeaveRequestStatus(val label: String) {
    PENDING("Menunggu"),
    APPROVED("Disetujui"),
    REJECTED("Ditolak");

    companion object {
        fun fromRaw(raw: String?): LeaveRequestStatus =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: PENDING
    }
}

data class AttendanceLeaveRequest(
    val id: String = "",
    val studentId: String = "",
    val studentName: String = "",
    val parentName: String = "",
    val dateKey: String = "",
    val requestedStatus: AttendanceStatus = AttendanceStatus.IZIN,
    val reason: String = "",
    val attachmentNote: String = "",
    val status: LeaveRequestStatus = LeaveRequestStatus.PENDING,
    val teacherNote: String = "",
    val sourceLiaisonNoteId: String = "",
    val createdAt: Long? = null
)

data class AttendanceRulesConfig(
    val entryCutoffHour: Int = 7,
    val entryCutoffMinute: Int = 15,
    val graceMinutes: Int = 5,
    val activeWeekdays: Set<Int> = setOf(1, 2, 3, 4, 5), // ISO: 1=Senin .. 7=Minggu
    val excludeNationalHolidays: Boolean = true,
    val excludeSchoolHolidays: Boolean = true,
    val autoDailySessionEnabled: Boolean = true,
    val dismissalHour: Int = 11,
    val dismissalMinute: Int = 30,
    val autoPickupReminderEnabled: Boolean = false
) {
    fun formattedCutoffTime(): String =
        String.format(java.util.Locale.US, "%02d:%02d", entryCutoffHour.coerceIn(5, 11), entryCutoffMinute.coerceIn(0, 59))

    fun formattedDismissalTime(): String =
        String.format(java.util.Locale.US, "%02d:%02d", dismissalHour.coerceIn(9, 17), dismissalMinute.coerceIn(0, 59))

    fun formattedPickupReminderTime(): String {
        val totalMins = (dismissalHour.coerceIn(9, 17) * 60 + dismissalMinute.coerceIn(0, 59) - 10).coerceAtLeast(0)
        return String.format(java.util.Locale.US, "%02d:%02d", totalMins / 60, totalMins % 60)
    }
}

data class QrScanCheckInResult(
    val student: Student,
    val status: AttendanceStatus,
    val scanTimeLabel: String,
    val isLate: Boolean,
    val lateMinutes: Int,
    val note: String
)

enum class BillingCategory(val label: String, val shortLabel: String) {
    SPP("SPP Bulanan", "SPP"),
    UANG_GEDUNG("Uang Gedung / DPP", "Gedung"),
    IURAN("Iuran & Kegiatan", "Iuran"),
    BUKU_SERAGAM("Buku & Seragam", "Seragam"),
    UJIAN("Ujian & Asesmen", "Ujian");

    companion object {
        fun fromRaw(raw: String?): BillingCategory =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: IURAN
    }
}

enum class BillingStatus(val label: String) {
    UNPAID("Belum Lunas"),
    PARTIAL("Cicilan"),
    PENDING_VERIFY("Verifikasi"),
    PAID("Lunas"),
    EXEMPT("Bebas / Beasiswa");

    companion object {
        fun fromRaw(raw: String?): BillingStatus =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: UNPAID
    }
}

enum class BillingPaymentMethod(val label: String) {
    TUNAI("Tunai ke Guru"),
    TRANSFER("Transfer Bank"),
    QRIS("Scan QRIS"),
    TABUNGAN("Potong Tabungan");

    companion object {
        fun fromRaw(raw: String?): BillingPaymentMethod =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: TRANSFER
    }
}

enum class BillingPaymentStatus(val label: String) {
    VERIFIED("Terverifikasi"),
    PENDING("Menunggu Verifikasi"),
    REJECTED("Ditolak");

    companion object {
        fun fromRaw(raw: String?): BillingPaymentStatus =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: PENDING
    }
}

data class BillingTariffPreset(
    val id: String = "",
    val category: String = BillingCategory.SPP.name,
    val title: String = "",
    val amount: Long = 0L,
    val allowInstallment: Boolean = false
)

data class SchoolBillingConfig(
    val id: String = "",
    val userId: String = "",
    val schoolId: String = "",
    val schoolCode: String = "",
    val bankName: String = "",
    val accountNumber: String = "",
    val accountHolder: String = "",
    val qrisImageUrl: String? = null,
    val defaultSppAmount: Long = 150000L,
    val tariffs: List<BillingTariffPreset> = emptyList(),
    val reminderTemplate: String = ""
)

data class BillingInvoice(
    val id: String = "",
    val userId: String = "",
    val schoolId: String = "",
    val schoolCode: String = "",
    val studentId: String = "",
    val studentName: String = "",
    val category: String = BillingCategory.SPP.name,
    val title: String = "",
    val periodKey: String = "",
    val dueDateKey: String = "",
    val amount: Long = 0L,
    val discountAmount: Long = 0L,
    val discountReason: String = "",
    val paidAmount: Long = 0L,
    val allowInstallment: Boolean = false,
    val status: String = BillingStatus.UNPAID.name,
    val notes: String = "",
    val createdAt: Long? = null
) {
    val netAmount: Long get() = (amount - discountAmount).coerceAtLeast(0L)
    val remainingAmount: Long
        get() = if (status == BillingStatus.EXEMPT.name) 0L else (netAmount - paidAmount).coerceAtLeast(0L)
    val isPaidOrExempt: Boolean
        get() = status == BillingStatus.PAID.name || status == BillingStatus.EXEMPT.name || remainingAmount <= 0L
}

data class BillingPayment(
    val id: String = "",
    val userId: String = "",
    val teacherUserId: String = "",
    val schoolId: String = "",
    val schoolCode: String = "",
    val invoiceId: String = "",
    val studentId: String = "",
    val studentName: String = "",
    val amount: Long = 0L,
    val method: String = BillingPaymentMethod.TUNAI.name,
    val status: String = BillingPaymentStatus.VERIFIED.name,
    val receiptNumber: String = "",
    val payerName: String = "",
    val proofImageUrl: String? = null,
    val notes: String = "",
    val rejectionReason: String = "",
    val verifiedBy: String = "",
    val paidAtKey: String = "",
    val createdAt: Long? = null
)

data class BillingSummary(
    val totalCollected: Long = 0L,
    val totalUnpaidRemaining: Long = 0L,
    val pendingVerifyCount: Int = 0,
    val paidInvoicesCount: Int = 0,
    val unpaidInvoicesCount: Int = 0
)

enum class PickupPresetType(val label: String, val defaultMinutes: Int, val shortBadge: String) {
    TEN_MINUTES("Jemput 10 Menit Lagi", 10, "10 Menit"),
    NOW("Pulang Sekarang", 0, "Sekarang"),
    FIFTEEN_MINUTES("Jemput 15 Menit Lagi", 15, "15 Menit"),
    EARLY_DISMISSAL("Pulang Cepat (Hujan/Rapat)", 10, "Pulang Cepat");

    companion object {
        fun fromRaw(raw: String?): PickupPresetType =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: TEN_MINUTES
    }
}

enum class PickupResponseStatus(val label: String) {
    OTW("Sedang OTW"),
    ARRIVED_GATE("Sudah di Gerbang"),
    DELAYED("Agak Terlambat"),
    PICKED_UP("Sudah Dijemput");

    companion object {
        fun fromRaw(raw: String?): PickupResponseStatus =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: OTW
    }
}

data class PickupCall(
    val id: String = "",
    val userId: String = "",
    val schoolId: String = "",
    val schoolCode: String = "",
    val className: String = "",
    val teacherName: String = "",
    val targetStudentId: String = "all_class",
    val targetStudentName: String = "Seluruh Kelas",
    val presetType: String = PickupPresetType.TEN_MINUTES.name,
    val minutesUntilPickup: Int = 10,
    val targetTimeMillis: Long = 0L,
    val pickupLocation: String = "Gerbang Depan Sekolah",
    val note: String = "",
    val isActive: Boolean = true,
    val closedAtMillis: Long = 0L,
    val createdAt: Long? = null
) {
    fun matchesStudent(studentId: String): Boolean {
        val raw = targetStudentId.trim()
        if (raw.isBlank() || raw.equals("all_class", ignoreCase = true)) return true
        return raw.split(',').any { it.trim() == studentId }
    }
}

data class PickupResponse(
    val id: String = "",
    val callId: String = "",
    val userId: String = "",
    val teacherUserId: String = "",
    val schoolId: String = "",
    val schoolCode: String = "",
    val studentId: String = "",
    val studentName: String = "",
    val parentName: String = "",
    val pickerName: String = "",
    val status: String = PickupResponseStatus.OTW.name,
    val etaMinutes: Int = 10,
    val note: String = "",
    val pickedUpAtMillis: Long = 0L,
    val verifiedByTeacher: String = "",
    val createdAt: Long? = null
)

enum class StudentCardOrientation(val label: String) {
    LANDSCAPE("Landscape (Dompet)"),
    PORTRAIT("Portrait (Lanyard)")
}

enum class StudentCardCodeMode(val label: String) {
    BARCODE_NIK("Barcode NIK"),
    DUAL_NIK_AND_QR("Barcode NIK + QR"),
    QR_ONLY("QR Absensi")
}

enum class StudentCardLevelTheme(
    val code: String,
    val label: String,
    val cardTitle: String
) {
    AUTO("AUTO", "Otomatis (Sesuai Jenjang)", "KARTU PELAJAR"),
    TK("TK", "TK / PAUD", "KARTU IDENTITAS ANAK TK"),
    SD("SD", "SD / MI", "KARTU PELAJAR SD"),
    SMP("SMP", "SMP / MTs", "KARTU PELAJAR SMP"),
    SMA("SMA", "SMA / SMK / MA", "KARTU PELAJAR SMA");

    companion object {
        fun resolve(
            overrideTheme: StudentCardLevelTheme,
            studentJenjang: String,
            studentClassName: String,
            schoolName: String
        ): StudentCardLevelTheme {
            if (overrideTheme != AUTO) return overrideTheme
            val merged = listOf(studentJenjang, studentClassName, schoolName)
                .joinToString(" ")
                .trim()
                .uppercase()
            return when {
                merged.contains("TK ") || merged.startsWith("TK") || merged.contains("PAUD") ||
                    merged.contains("KB ") || merged.contains("RA ") || merged.contains("kelompok bermain") ||
                    merged.contains("TKA") || merged.contains("TKB") -> TK
                merged.contains("SMA") || merged.contains("SMK") || merged.contains("MAN ") ||
                    merged.startsWith("MA ") || Regex("\\b(X|XI|XII)\\b").containsMatchIn(merged) -> SMA
                merged.contains("SMP") || merged.contains("MTS") ||
                    Regex("\\b(VII|VIII|IX)\\b").containsMatchIn(merged) ||
                    Regex("(?:^|\\s)(7|8|9)[A-Z]?\\b").containsMatchIn(studentClassName.uppercase()) -> SMP
                else -> SD
            }
        }
    }
}

data class StudentCardPrintConfig(
    val orientation: StudentCardOrientation = StudentCardOrientation.LANDSCAPE,
    val codeMode: StudentCardCodeMode = StudentCardCodeMode.DUAL_NIK_AND_QR,
    val themeOverride: StudentCardLevelTheme = StudentCardLevelTheme.AUTO,
    val maskNikDigits: Boolean = true,
    val includeBackSide: Boolean = true,
    val academicYear: String = "2026/2027",
    val validUntilLabel: String = "Selama Aktif",
    val emergencyNote: String = "Jika menemukan kartu ini, mohon kembalikan ke sekolah."
)





