package com.example.data.news

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import com.example.R
import com.example.data.model.CalendarNote
import com.example.data.model.NewsGalleryCategory
import com.example.data.model.NewsGalleryPost
import com.example.data.model.NewsPublishStatus
import com.example.data.model.SchoolInfoBanner
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlin.math.max

object NewsGalleryStore {
    private const val PREFS_NAME = "portal_news_gallery_prefs"
    private const val MEDIA_DIR_NAME = "news_gallery_media"

    private fun schoolKey(schoolCode: String): String {
        val clean = schoolCode.trim().uppercase(Locale.US).ifBlank { "DEFAULT" }
        return "posts_$clean"
    }

    private fun initializedKey(schoolCode: String): String {
        val clean = schoolCode.trim().uppercase(Locale.US).ifBlank { "DEFAULT" }
        return "initialized_$clean"
    }

    private fun userPrefsKey(schoolCode: String, userId: String): String {
        val cleanCode = schoolCode.trim().uppercase(Locale.US).ifBlank { "DEFAULT" }
        val cleanUid = userId.trim().ifBlank { "local_user" }
        return "user_meta_${cleanCode}_$cleanUid"
    }

    fun resolveDrawableRes(tag: String): Int? = when (tag) {
        "drawable:berita" -> R.drawable.img_menu_berita_1796841774470
        "drawable:album" -> R.drawable.img_galeri_album_1796841774413
        "drawable:mading" -> R.drawable.img_mading_karya_1796841774424
        "drawable:prestasi" -> R.drawable.img_papan_prestasi_1796841774986
        "drawable:hero" -> R.drawable.img_portal_hero_1796551896350
        "drawable:kalender" -> R.drawable.img_menu_kalender
        "drawable:info" -> R.drawable.img_menu_info_kelas
        "drawable:catatan" -> R.drawable.img_menu_buat_catatan
        else -> null
    }

    fun savePickedImageToAppStorage(
        context: Context,
        uri: Uri,
        maxDimensionPx: Int = 1280,
        quality: Int = 85
    ): Result<String> = runCatching {
        val resolver = context.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, bounds)
        } ?: error("Gambar tidak dapat dibuka.")

        val origW = bounds.outWidth
        val origH = bounds.outHeight
        require(origW > 0 && origH > 0) { "File gambar tidak valid." }

        var sampleSize = 1
        while ((origW / sampleSize) > maxDimensionPx * 2 || (origH / sampleSize) > maxDimensionPx * 2) {
            sampleSize *= 2
        }

        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        val decoded = resolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, decodeOpts)
        } ?: error("Gagal membaca gambar.")

        val longest = max(decoded.width, decoded.height)
        val scaled = if (longest > maxDimensionPx) {
            val ratio = maxDimensionPx.toFloat() / longest.toFloat()
            val targetW = (decoded.width * ratio).toInt().coerceAtLeast(1)
            val targetH = (decoded.height * ratio).toInt().coerceAtLeast(1)
            Bitmap.createScaledBitmap(decoded, targetW, targetH, true).also {
                if (it !== decoded) decoded.recycle()
            }
        } else {
            decoded
        }

        val dir = File(context.applicationContext.filesDir, MEDIA_DIR_NAME)
        if (!dir.exists()) dir.mkdirs()
        val file = File(dir, "ng_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}.jpg")
        FileOutputStream(file).use { out ->
            scaled.compress(Bitmap.CompressFormat.JPEG, quality, out)
            out.flush()
        }
        scaled.recycle()
        file.absolutePath
    }

    private data class UserInteractionSet(
        val likedIds: Set<String> = emptySet(),
        val bookmarkedIds: Set<String> = emptySet(),
        val readIds: Set<String> = emptySet()
    )

    private fun loadUserMeta(context: Context, schoolCode: String, userId: String): UserInteractionSet {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(userPrefsKey(schoolCode, userId), null) ?: return UserInteractionSet()
        val obj = runCatching { JSONObject(raw) }.getOrNull() ?: return UserInteractionSet()
        fun readSet(key: String): Set<String> {
            val arr = obj.optJSONArray(key) ?: return emptySet()
            return buildSet {
                for (i in 0 until arr.length()) {
                    val v = arr.optString(i, "").trim()
                    if (v.isNotEmpty()) add(v)
                }
            }
        }
        return UserInteractionSet(
            likedIds = readSet("liked"),
            bookmarkedIds = readSet("bookmarked"),
            readIds = readSet("read")
        )
    }

    private fun saveUserMeta(
        context: Context,
        schoolCode: String,
        userId: String,
        meta: UserInteractionSet
    ) {
        val obj = JSONObject()
            .put("liked", JSONArray(meta.likedIds.toList()))
            .put("bookmarked", JSONArray(meta.bookmarkedIds.toList()))
            .put("read", JSONArray(meta.readIds.toList()))
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(userPrefsKey(schoolCode, userId), obj.toString())
            .apply()
    }

    fun loadPosts(
        context: Context,
        schoolCode: String,
        schoolName: String,
        defaultClassName: String,
        userId: String,
        liveInfoBanners: List<SchoolInfoBanner> = emptyList(),
        liveCalendarNotes: List<CalendarNote> = emptyList()
    ): List<NewsGalleryPost> {
        val storedList = loadCachedOrStarterPosts(context, schoolCode, schoolName, defaultClassName)
        return mergeWithDynamicSources(
            context = context,
            schoolCode = schoolCode,
            storedList = storedList,
            defaultClassName = defaultClassName,
            userId = userId,
            liveInfoBanners = liveInfoBanners,
            liveCalendarNotes = liveCalendarNotes
        )
    }

    internal fun loadCachedOrStarterPosts(
        context: Context,
        schoolCode: String,
        schoolName: String,
        defaultClassName: String
    ): List<NewsGalleryPost> {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val key = schoolKey(schoolCode)
        val initKey = initializedKey(schoolCode)
        return if (!prefs.getBoolean(initKey, false)) {
            val seeded = createStarterPosts(schoolCode, schoolName, defaultClassName)
            saveRawPosts(context, schoolCode, seeded)
            prefs.edit().putBoolean(initKey, true).apply()
            seeded
        } else {
            parsePostsArray(prefs.getString(key, null))
        }
    }

    internal fun loadCachedRawPosts(context: Context, schoolCode: String): List<NewsGalleryPost> {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return parsePostsArray(prefs.getString(schoolKey(schoolCode), null))
    }

    internal fun cacheCloudPosts(context: Context, schoolCode: String, cloudPosts: List<NewsGalleryPost>) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        saveRawPosts(context, schoolCode, cloudPosts)
        prefs.edit().putBoolean(initializedKey(schoolCode), true).apply()
    }

    internal fun mergeWithDynamicSources(
        context: Context,
        schoolCode: String,
        storedList: List<NewsGalleryPost>,
        defaultClassName: String,
        userId: String,
        liveInfoBanners: List<SchoolInfoBanner> = emptyList(),
        liveCalendarNotes: List<CalendarNote> = emptyList()
    ): List<NewsGalleryPost> {
        val userMeta = loadUserMeta(context, schoolCode, userId)

        // Merge active remote SchoolInfoBanners as official announcements (without duplicating already stored IDs)
        val storedBannerIds = storedList.mapNotNull { it.fromInfoBannerId.takeIf(String::isNotBlank) }.toSet()
        val now = System.currentTimeMillis()
        val bannerPosts = liveInfoBanners
            .filter { it.isActive && it.id.isNotBlank() && it.id !in storedBannerIds }
            .mapIndexed { idx, banner ->
                NewsGalleryPost(
                    id = "banner_${banner.id}",
                    schoolCode = banner.schoolCode.ifBlank { schoolCode },
                    category = NewsGalleryCategory.ANNOUNCEMENT,
                    title = banner.title.ifBlank { "Info Sekolah" },
                    summary = banner.badge.ifBlank { "INFO RESMI" },
                    body = banner.subtitle.ifBlank { banner.title },
                    authorName = "Admin / Superadmin Sekolah",
                    authorRole = "Admin Sekolah",
                    targetClass = "Semua Sekolah",
                    academicYear = currentAcademicYear(),
                    semester = currentSemester(),
                    eventDateKey = todayDateKey(),
                    photoPaths = listOf("drawable:info"),
                    isPinned = idx == 0,
                    status = NewsPublishStatus.PUBLISHED,
                    likesCount = 12,
                    viewsCount = 48,
                    fromInfoBannerId = banner.id,
                    createdAt = now - (idx * 60_000L),
                    updatedAt = now - (idx * 60_000L)
                )
            }

        // Merge official/upcoming CalendarNotes into EVENT_AGENDA if not already stored
        val existingAgendaKeys = storedList
            .filter { it.category == NewsGalleryCategory.EVENT_AGENDA }
            .map { "${it.eventDateKey}|${it.title.lowercase()}" }
            .toSet()
        val calendarPosts = liveCalendarNotes
            .filter { "${it.dateKey}|${it.title.lowercase()}" !in existingAgendaKeys }
            .take(8)
            .map { note ->
                NewsGalleryPost(
                    id = "cal_${note.id}",
                    schoolCode = schoolCode,
                    category = NewsGalleryCategory.EVENT_AGENDA,
                    title = note.title,
                    summary = "${note.dateKey} • ${note.category}",
                    body = note.description?.ifBlank { null }
                        ?: "Agenda sekolah terjadwal pada ${note.dateKey}. Pastikan siswa dan wali murid mempersiapkan kebutuhan kegiatan.",
                    authorName = if (note.isOfficial) "Admin Sekolah" else "Wali Kelas",
                    authorRole = if (note.isOfficial) "Admin Sekolah" else "Guru",
                    targetClass = if (note.isOfficial) "Semua Sekolah" else defaultClassName,
                    academicYear = currentAcademicYear(),
                    semester = currentSemester(),
                    eventDateKey = note.dateKey,
                    photoPaths = listOf("drawable:kalender"),
                    isPinned = note.isOfficial,
                    status = NewsPublishStatus.PUBLISHED,
                    likesCount = 6,
                    viewsCount = 24,
                    createdAt = note.createdAt ?: now,
                    updatedAt = note.updatedAt ?: now
                )
            }

        return (storedList + bannerPosts + calendarPosts)
            .map { post ->
                post.copy(
                    isLikedByMe = post.id in userMeta.likedIds,
                    isBookmarkedByMe = post.id in userMeta.bookmarkedIds,
                    isReadByMe = post.id in userMeta.readIds
                )
            }
            .sortedWith(
                compareByDescending<NewsGalleryPost> { it.isPinned && it.status == NewsPublishStatus.PUBLISHED }
                    .thenByDescending { it.createdAt }
            )
    }

    fun upsertPost(context: Context, schoolCode: String, post: NewsGalleryPost) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val current = parsePostsArray(prefs.getString(schoolKey(schoolCode), null)).toMutableList()
        val cleanPost = post.copy(
            id = post.id.ifBlank { "ng_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}" },
            schoolCode = post.schoolCode.ifBlank { schoolCode },
            updatedAt = System.currentTimeMillis()
        )
        val idx = current.indexOfFirst { it.id == cleanPost.id }
        if (idx >= 0) {
            current[idx] = cleanPost
        } else {
            current.add(0, cleanPost)
        }
        saveRawPosts(context, schoolCode, current)
        prefs.edit().putBoolean(initializedKey(schoolCode), true).apply()
    }

    fun deletePost(context: Context, schoolCode: String, postId: String) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val current = parsePostsArray(prefs.getString(schoolKey(schoolCode), null))
        val target = current.firstOrNull { it.id == postId }
        target?.photoPaths?.forEach { path ->
            if (!path.startsWith("drawable:") && !path.startsWith("http://", true) && !path.startsWith("https://", true)) {
                runCatching { File(path).delete() }
            }
        }
        val filtered = current.filterNot { it.id == postId }
        saveRawPosts(context, schoolCode, filtered)
    }

    fun toggleLike(context: Context, schoolCode: String, userId: String, postId: String): Int? {
        val meta = loadUserMeta(context, schoolCode, userId)
        val currentlyLiked = postId in meta.likedIds
        val nextLiked = if (currentlyLiked) meta.likedIds - postId else meta.likedIds + postId
        saveUserMeta(context, schoolCode, userId, meta.copy(likedIds = nextLiked))

        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val current = parsePostsArray(prefs.getString(schoolKey(schoolCode), null)).toMutableList()
        val idx = current.indexOfFirst { it.id == postId }
        if (idx >= 0) {
            val item = current[idx]
            val delta = if (currentlyLiked) -1 else 1
            val updatedCount = (item.likesCount + delta).coerceAtLeast(0)
            current[idx] = item.copy(likesCount = updatedCount)
            saveRawPosts(context, schoolCode, current)
            return updatedCount
        }
        return null
    }

    fun toggleBookmark(context: Context, schoolCode: String, userId: String, postId: String) {
        val meta = loadUserMeta(context, schoolCode, userId)
        val next = if (postId in meta.bookmarkedIds) meta.bookmarkedIds - postId else meta.bookmarkedIds + postId
        saveUserMeta(context, schoolCode, userId, meta.copy(bookmarkedIds = next))
    }

    fun markRead(context: Context, schoolCode: String, userId: String, postId: String): Int? {
        val meta = loadUserMeta(context, schoolCode, userId)
        if (postId in meta.readIds) return null
        saveUserMeta(context, schoolCode, userId, meta.copy(readIds = meta.readIds + postId))

        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val current = parsePostsArray(prefs.getString(schoolKey(schoolCode), null)).toMutableList()
        val idx = current.indexOfFirst { it.id == postId }
        if (idx >= 0) {
            val item = current[idx]
            val updatedViews = item.viewsCount + 1
            current[idx] = item.copy(viewsCount = updatedViews)
            saveRawPosts(context, schoolCode, current)
            return updatedViews
        }
        return null
    }

    fun updatePublishStatus(
        context: Context,
        schoolCode: String,
        postId: String,
        newStatus: NewsPublishStatus
    ) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val current = parsePostsArray(prefs.getString(schoolKey(schoolCode), null)).toMutableList()
        val idx = current.indexOfFirst { it.id == postId }
        if (idx >= 0) {
            current[idx] = current[idx].copy(
                status = newStatus,
                updatedAt = System.currentTimeMillis()
            )
            saveRawPosts(context, schoolCode, current)
        }
    }

    fun togglePinned(context: Context, schoolCode: String, postId: String): Boolean? {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val current = parsePostsArray(prefs.getString(schoolKey(schoolCode), null)).toMutableList()
        val idx = current.indexOfFirst { it.id == postId }
        if (idx >= 0) {
            val nextPinned = !current[idx].isPinned
            current[idx] = current[idx].copy(
                isPinned = nextPinned,
                updatedAt = System.currentTimeMillis()
            )
            saveRawPosts(context, schoolCode, current)
            return nextPinned
        }
        return null
    }

    fun currentAcademicYear(): String {
        val cal = Calendar.getInstance()
        val y = cal.get(Calendar.YEAR)
        val m = cal.get(Calendar.MONTH) + 1
        return if (m >= 7) "$y/${y + 1}" else "${y - 1}/$y"
    }

    fun currentSemester(): String {
        val m = Calendar.getInstance().get(Calendar.MONTH) + 1
        return if (m >= 7) "Ganjil" else "Genap"
    }

    fun todayDateKey(): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    private fun saveRawPosts(context: Context, schoolCode: String, posts: List<NewsGalleryPost>) {
        val arr = JSONArray()
        posts.forEach { p ->
            arr.put(
                JSONObject()
                    .put("id", p.id)
                    .put("userId", p.userId)
                    .put("schoolId", p.schoolId)
                    .put("schoolCode", p.schoolCode)
                    .put("category", p.category.name)
                    .put("title", p.title)
                    .put("summary", p.summary)
                    .put("body", p.body)
                    .put("authorName", p.authorName)
                    .put("authorRole", p.authorRole)
                    .put("targetClass", p.targetClass)
                    .put("academicYear", p.academicYear)
                    .put("semester", p.semester)
                    .put("eventDateKey", p.eventDateKey)
                    .put("achievementLevel", p.achievementLevel)
                    .put("studentCreatorName", p.studentCreatorName)
                    .put("videoUrl", p.videoUrl)
                    .put("videoDurationLabel", p.videoDurationLabel)
                    .put("photoPaths", JSONArray(p.photoPaths))
                    .put("isPinned", p.isPinned)
                    .put("status", p.status.name)
                    .put("likesCount", p.likesCount)
                    .put("viewsCount", p.viewsCount)
                    .put("fromInfoBannerId", p.fromInfoBannerId)
                    .put("createdAt", p.createdAt)
                    .put("updatedAt", p.updatedAt)
            )
        }
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(schoolKey(schoolCode), arr.toString())
            .apply()
    }

    private fun parsePostsArray(raw: String?): List<NewsGalleryPost> {
        if (raw.isNullOrBlank()) return emptyList()
        val arr = runCatching { JSONArray(raw) }.getOrNull() ?: return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val photosArr = o.optJSONArray("photoPaths")
                val photos = if (photosArr != null) {
                    buildList {
                        for (j in 0 until photosArr.length()) {
                            val p = photosArr.optString(j, "").trim()
                            if (p.isNotEmpty()) add(p)
                        }
                    }
                } else emptyList()
                add(
                    NewsGalleryPost(
                        id = o.optString("id"),
                        userId = o.optString("userId"),
                        schoolId = o.optString("schoolId"),
                        schoolCode = o.optString("schoolCode"),
                        category = NewsGalleryCategory.fromRaw(o.optString("category")),
                        title = o.optString("title"),
                        summary = o.optString("summary"),
                        body = o.optString("body"),
                        authorName = o.optString("authorName"),
                        authorRole = o.optString("authorRole"),
                        targetClass = o.optString("targetClass", "Semua Sekolah"),
                        academicYear = o.optString("academicYear", currentAcademicYear()),
                        semester = o.optString("semester", currentSemester()),
                        eventDateKey = o.optString("eventDateKey"),
                        achievementLevel = o.optString("achievementLevel"),
                        studentCreatorName = o.optString("studentCreatorName"),
                        videoUrl = o.optString("videoUrl"),
                        videoDurationLabel = o.optString("videoDurationLabel"),
                        photoPaths = photos,
                        isPinned = o.optBoolean("isPinned", false),
                        status = NewsPublishStatus.fromRaw(o.optString("status")),
                        likesCount = o.optInt("likesCount", 0),
                        viewsCount = o.optInt("viewsCount", 0),
                        fromInfoBannerId = o.optString("fromInfoBannerId"),
                        createdAt = o.optLong("createdAt", System.currentTimeMillis()),
                        updatedAt = o.optLong("updatedAt", System.currentTimeMillis())
                    )
                )
            }
        }
    }

    private fun createStarterPosts(
        schoolCode: String,
        schoolName: String,
        defaultClassName: String
    ): List<NewsGalleryPost> {
        val now = System.currentTimeMillis()
        val dayMs = 86_400_000L
        val acYear = currentAcademicYear()
        val sem = currentSemester()
        val safeSchool = schoolName.ifBlank { "Portal Sekolah" }
        val safeClass = defaultClassName.ifBlank { "Kelas 1 A" }
        val today = todayDateKey()

        val calPlus5 = Calendar.getInstance().apply { add(Calendar.DAY_OF_MONTH, 5) }
        val eventPlus5 = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(calPlus5.time)

        return listOf(
            NewsGalleryPost(
                id = "starter_announcement_1",
                schoolCode = schoolCode,
                category = NewsGalleryCategory.ANNOUNCEMENT,
                title = "Pekan Kreativitas & Pembagian Rapor Semester $sem",
                summary = "Surat Edaran Resmi • Seluruh Wali Murid",
                body = "Kepada Yth. Bapak/Ibu Wali Murid $safeSchool, pekan depan akan diselenggarakan Gelar Karya P5 serta konsultasi perkembangan belajar siswa bersama wali kelas. Kehadiran orang tua sangat diharapkan.",
                authorName = "Kepala Sekolah",
                authorRole = "Admin Sekolah",
                targetClass = "Semua Sekolah",
                academicYear = acYear,
                semester = sem,
                eventDateKey = eventPlus5,
                photoPaths = listOf("drawable:berita"),
                isPinned = true,
                status = NewsPublishStatus.PUBLISHED,
                likesCount = 28,
                viewsCount = 94,
                createdAt = now - 3_600_000L,
                updatedAt = now - 3_600_000L
            ),
            NewsGalleryPost(
                id = "starter_news_1",
                schoolCode = schoolCode,
                category = NewsGalleryCategory.NEWS,
                title = "Serunya Belajar Sains Alam Terbuka di Halaman Sekolah",
                summary = "Liputan Kegiatan $safeClass",
                body = "Siswa-siswi $safeClass mengikuti praktik pengamatan tanaman hijau dan daur ulang ramah lingkungan di taman literasi sekolah. Anak-anak tampak antusias mencatat hasil pengamatan bersama kelompoknya.",
                authorName = "Wali $safeClass",
                authorRole = "Guru",
                targetClass = safeClass,
                academicYear = acYear,
                semester = sem,
                eventDateKey = today,
                photoPaths = listOf("drawable:hero", "drawable:album"),
                isPinned = false,
                status = NewsPublishStatus.PUBLISHED,
                likesCount = 24,
                viewsCount = 67,
                createdAt = now - dayMs,
                updatedAt = now - dayMs
            ),
            NewsGalleryPost(
                id = "starter_album_1",
                schoolCode = schoolCode,
                category = NewsGalleryCategory.PHOTO_ALBUM,
                title = "Album Outing Class & Pojok Baca Ceria",
                summary = "3 Momen Foto • Kegiatan Belajar Bersama",
                body = "Dokumentasi keceriaan siswa saat kegiatan membaca bersama, permainan edukatif kelompok, dan foto bersama di halaman $safeSchool.",
                authorName = "Tim Dokumentasi Sekolah",
                authorRole = "Guru",
                targetClass = safeClass,
                academicYear = acYear,
                semester = sem,
                eventDateKey = today,
                photoPaths = listOf("drawable:album", "drawable:hero", "drawable:mading"),
                isPinned = false,
                status = NewsPublishStatus.PUBLISHED,
                likesCount = 35,
                viewsCount = 82,
                createdAt = now - 2 * dayMs,
                updatedAt = now - 2 * dayMs
            ),
            NewsGalleryPost(
                id = "starter_prestasi_1",
                schoolCode = schoolCode,
                category = NewsGalleryCategory.ACHIEVEMENT,
                title = "Juara 1 Lomba Cerdas Cermat & Literasi Tingkat Kecamatan",
                summary = "Medali Emas • $safeSchool",
                body = "Selamat kepada tim siswa kebanggaan $safeSchool yang berhasil meraih Juara 1 pada ajang Festival Literasi & Numerasi Tingkat Kecamatan. Terima kasih atas dukungan guru pembimbing dan orang tua!",
                authorName = "Kesiswaan $safeSchool",
                authorRole = "Admin Sekolah",
                targetClass = "Semua Sekolah",
                academicYear = acYear,
                semester = sem,
                eventDateKey = today,
                achievementLevel = "Tingkat Kecamatan",
                studentCreatorName = "Tim Cerdas Cermat ($safeClass)",
                photoPaths = listOf("drawable:prestasi"),
                isPinned = false,
                status = NewsPublishStatus.PUBLISHED,
                likesCount = 46,
                viewsCount = 112,
                createdAt = now - 3 * dayMs,
                updatedAt = now - 3 * dayMs
            ),
            NewsGalleryPost(
                id = "starter_mading_1",
                schoolCode = schoolCode,
                category = NewsGalleryCategory.STUDENT_WORK,
                title = "Poster Cita-Citaku & Kolase Origami Pelangi",
                summary = "Mading Digital • Karya Kreatif Siswa",
                body = "Karya seni kolase kertas warna dan gambar bertema lingkungan sehat hasil kreasi siswa $safeClass selama jam pelajaran Seni Budaya & Prakarya.",
                authorName = "Guru Seni & Wali Kelas",
                authorRole = "Guru",
                targetClass = safeClass,
                academicYear = acYear,
                semester = sem,
                eventDateKey = today,
                studentCreatorName = "Siswa Kreatif $safeClass",
                photoPaths = listOf("drawable:mading"),
                isPinned = false,
                status = NewsPublishStatus.PUBLISHED,
                likesCount = 31,
                viewsCount = 59,
                createdAt = now - 4 * dayMs,
                updatedAt = now - 4 * dayMs
            ),
            NewsGalleryPost(
                id = "starter_video_1",
                schoolCode = schoolCode,
                category = NewsGalleryCategory.VIDEO_HIGHLIGHT,
                title = "Sorotan Video: Senam Pagi Ceria & Upacara Senin",
                summary = "Video Dokumentasi • Durasi 02:45",
                body = "Rekaman kompilasi semangat pagi siswa-siswi $safeSchool mengikuti senam bersama, baris-berbaris, serta pesan motivasi pembina upacara.",
                authorName = "Tim Humas Sekolah",
                authorRole = "Admin Sekolah",
                targetClass = "Semua Sekolah",
                academicYear = acYear,
                semester = sem,
                eventDateKey = today,
                videoUrl = "https://www.youtube.com/results?search_query=kegiatan+senam+pagi+sekolah+dasar",
                videoDurationLabel = "02:45",
                photoPaths = listOf("drawable:album"),
                isPinned = false,
                status = NewsPublishStatus.PUBLISHED,
                likesCount = 19,
                viewsCount = 53,
                createdAt = now - 5 * dayMs,
                updatedAt = now - 5 * dayMs
            ),
            NewsGalleryPost(
                id = "starter_draft_1",
                schoolCode = schoolCode,
                category = NewsGalleryCategory.NEWS,
                title = "Liputan Persiapan Lomba Kebersihan Antar Kelas",
                summary = "Draf Liputan $safeClass",
                body = "Siswa-siswi mulai menata sudut baca, menghias pot tanaman, dan membuat jadwal piket kreatif menyambut penilaian kebersihan kelas minggu ini.",
                authorName = "Wali $safeClass",
                authorRole = "Guru",
                targetClass = safeClass,
                academicYear = acYear,
                semester = sem,
                eventDateKey = today,
                photoPaths = listOf("drawable:catatan"),
                isPinned = false,
                status = NewsPublishStatus.PENDING_REVIEW,
                likesCount = 0,
                viewsCount = 1,
                createdAt = now - 6 * dayMs,
                updatedAt = now - 6 * dayMs
            )
        )
    }
}
