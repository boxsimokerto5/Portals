package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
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

@Keep
@IgnoreExtraProperties
data class TeacherProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val schoolName: String = "SDN Nusantara 01",
    val className: String = "Kelas 5A",
    val email: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Student(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val nis: String = "",
    val className: String = "",
    val parentName: String = "",
    val attendanceToday: String = AttendanceStatus.BELUM.name,
    val savingsBalance: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class GradeRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val studentId: String = "",
    val studentName: String = "",
    val subject: String = "",
    val assessmentTitle: String = "",
    val score: Long = 0L,
    val maxScore: Long = 100L,
    val notes: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AttendanceRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val studentId: String = "",
    val studentName: String = "",
    val dateKey: String = "",
    val status: String = AttendanceStatus.HADIR.name,
    val note: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SavingsTransaction(
    @DocumentId val id: String = "",
    val userId: String = "",
    val studentId: String = "",
    val studentName: String = "",
    val txType: String = SavingsTxType.DEPOSIT.name,
    val amount: Long = 0L,
    val note: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class LiaisonNote(
    @DocumentId val id: String = "",
    val userId: String = "",
    val studentId: String = "",
    val studentName: String = "",
    val category: String = LiaisonCategory.UMUM.name,
    val title: String = "",
    val content: String = "",
    val parentAck: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ChatThread(
    @DocumentId val id: String = "",
    val userId: String = "",
    val studentId: String = "",
    val studentName: String = "",
    val parentName: String = "",
    val lastMessage: String = "",
    val unreadCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ChatMessage(
    @DocumentId val id: String = "",
    val userId: String = "",
    val threadId: String = "",
    val senderRole: String = ChatSenderRole.TEACHER.name,
    val senderName: String = "",
    val text: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CalendarNote(
    @DocumentId val id: String = "",
    val userId: String = "",
    val dateKey: String = "",
    val category: String = CalendarNoteCategory.AGENDA.name,
    val title: String = "",
    val description: String? = null,
    val done: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

enum class BannerThemeStyle {
    EMERALD,
    SKY,
    AMBER,
    TEAL
}

/**
 * Announcement banner shown in the Beranda auto-slider.
 * Structured for future Superadmin remote configuration via Firestore.
 */
@Keep
@IgnoreExtraProperties
data class SchoolInfoBanner(
    @DocumentId val id: String = "",
    val badge: String = "",
    val title: String = "",
    val subtitle: String = "",
    val dateLabel: String = "",
    val themeStyle: String = BannerThemeStyle.EMERALD.name,
    val isActive: Boolean = true,
    val sortOrder: Int = 0
)

