package com.example.data.model

enum class NewsGalleryCategory(
    val title: String,
    val shortLabel: String
) {
    NEWS("Berita & Liputan", "Berita"),
    ANNOUNCEMENT("Pengumuman Resmi", "Pengumuman"),
    PHOTO_ALBUM("Album Foto", "Album Foto"),
    VIDEO_HIGHLIGHT("Galeri Video", "Video"),
    ACHIEVEMENT("Papan Prestasi", "Prestasi"),
    STUDENT_WORK("Mading & Karya", "Karya Siswa"),
    EVENT_AGENDA("Agenda Acara", "Agenda");

    companion object {
        fun fromRaw(raw: String?): NewsGalleryCategory =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: NEWS
    }
}

enum class NewsPublishStatus(val label: String) {
    PUBLISHED("Terbit"),
    PENDING_REVIEW("Menunggu Kurasi"),
    DRAFT("Draf");

    companion object {
        fun fromRaw(raw: String?): NewsPublishStatus =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: PUBLISHED
    }
}

enum class NewsAudienceRole(val label: String) {
    TEACHER("Guru"),
    SCHOOL_ADMIN("Admin Sekolah"),
    PARENT("Wali Murid")
}

enum class NewsGalleryHubMenu(
    val title: String,
    val subtitle: String
) {
    NEWS("Berita & Liputan", "Artikel kegiatan kelas & sekolah"),
    ANNOUNCEMENT("Pengumuman", "Surat edaran & info penting"),
    PHOTO_ALBUM("Album Foto", "Dokumentasi momen & kegiatan"),
    VIDEO_HIGHLIGHT("Video & Sorotan", "Rekaman acara & liputan video"),
    ACHIEVEMENT("Papan Prestasi", "Piala, medali & juara lomba"),
    STUDENT_WORK("Mading Karya", "Puisi, gambar & prakarya siswa"),
    EVENT_AGENDA("Agenda Acara", "Jadwal event & kalender sekolah"),
    BULLETIN("Buletin Bulanan", "Edisi bulanan & cetak PDF"),
    CREATE_OR_FAVORITES("Buat Postingan", "Tulis berita & unggah galeri"),
    MODERATION_OR_UNREAD("Draf & Kurasi", "Tinjau antrean & draf konten"),
    ARCHIVE("Arsip Angkatan", "Dokumentasi per tahun ajaran"),
    STATS_SHARE("Statistik & Bagikan", "Pembaca, apresiasi & poster")
}

data class NewsGalleryPost(
    val id: String = "",
    val userId: String = "",
    val schoolId: String = "",
    val schoolCode: String = "",
    val category: NewsGalleryCategory = NewsGalleryCategory.NEWS,
    val title: String = "",
    val summary: String = "",
    val body: String = "",
    val authorName: String = "",
    val authorRole: String = "",
    val targetClass: String = "Semua Sekolah",
    val academicYear: String = "2026/2027",
    val semester: String = "Ganjil",
    val eventDateKey: String = "",
    val achievementLevel: String = "",
    val studentCreatorName: String = "",
    val videoUrl: String = "",
    val videoDurationLabel: String = "",
    val photoPaths: List<String> = emptyList(),
    val isPinned: Boolean = false,
    val status: NewsPublishStatus = NewsPublishStatus.PUBLISHED,
    val likesCount: Int = 0,
    val viewsCount: Int = 0,
    val isLikedByMe: Boolean = false,
    val isBookmarkedByMe: Boolean = false,
    val isReadByMe: Boolean = false,
    val fromInfoBannerId: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)
