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
    UJIAN("Ulangan / Ujian"),
    PENGINGAT("Pengingat"),
    LIBUR("Hari Libur");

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
    val updatedAt: Long? = null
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
    val updatedAt: Long? = null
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
    val dateKey: String = "",
    val category: String = CalendarNoteCategory.AGENDA.name,
    val title: String = "",
    val description: String? = null,
    val done: Boolean = false,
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
