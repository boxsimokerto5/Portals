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
    val autoDailySessionEnabled: Boolean = true
) {
    fun formattedCutoffTime(): String =
        String.format(java.util.Locale.US, "%02d:%02d", entryCutoffHour.coerceIn(5, 11), entryCutoffMinute.coerceIn(0, 59))
}

data class QrScanCheckInResult(
    val student: Student,
    val status: AttendanceStatus,
    val scanTimeLabel: String,
    val isLate: Boolean,
    val lateMinutes: Int,
    val note: String
)


