package com.example.data.news

import android.content.Context
import com.example.data.model.CalendarNote
import com.example.data.model.NewsGalleryCategory
import com.example.data.model.NewsGalleryPost
import com.example.data.model.NewsPublishStatus
import com.example.data.model.SchoolInfoBanner
import com.example.data.model.SchoolTenant
import com.example.data.pocketbase.PocketBaseClient
import com.example.data.pocketbase.PocketBaseClient.Companion.escapeFilter
import com.example.data.pocketbase.PocketBaseClient.Companion.parseTimestampMillis
import kotlinx.coroutines.CancellationException
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

data class NewsGallerySyncResult(
    val syncedToCloud: Boolean,
    val post: NewsGalleryPost? = null,
    val errorMessage: String? = null
)

data class NewsGalleryFetchResult(
    val posts: List<NewsGalleryPost>,
    val syncedFromCloud: Boolean,
    val errorMessage: String? = null
)

object NewsGalleryPocketBaseSync {
    const val COLLECTION_NEWS_GALLERY = "news_gallery_posts"
    private val PB_ID_REGEX = Regex("^[a-z0-9]{15}$")

    fun isCloudRecordId(id: String): Boolean = PB_ID_REGEX.matches(id.trim())

    private fun isCloudReady(pb: PocketBaseClient?): Boolean =
        pb != null && !pb.currentToken.isNullOrBlank() && !pb.currentUserId.isNullOrBlank()

    private suspend fun resolveSchoolId(pb: PocketBaseClient, school: SchoolTenant): String {
        school.id.trim().takeIf { it.isNotBlank() }?.let { return it }
        pb.session.value?.schoolId?.trim()?.takeIf { it.isNotBlank() }?.let { return it }
        val cleanCode = school.schoolCode.trim()
        if (cleanCode.isNotBlank()) {
            val res = runCatching {
                pb.listRecords(
                    collection = "schools",
                    filter = "schoolCode='${escapeFilter(cleanCode)}'",
                    perPage = 1
                )
            }.getOrNull()
            val found = res?.optJSONArray("items")?.optJSONObject(0)?.optString("id", "")?.trim().orEmpty()
            if (found.isNotBlank()) return found
        }
        return ""
    }

    suspend fun fetchPostsWithCloudSync(
        context: Context,
        pb: PocketBaseClient?,
        school: SchoolTenant,
        defaultClassName: String,
        userId: String,
        liveInfoBanners: List<SchoolInfoBanner> = emptyList(),
        liveCalendarNotes: List<CalendarNote> = emptyList()
    ): NewsGalleryFetchResult {
        val cleanCode = school.schoolCode.ifBlank { "SDN-NUSANTARA-01" }
        val cleanName = school.name.ifBlank { "SDN Nusantara 01" }

        if (!isCloudReady(pb) || pb == null) {
            return NewsGalleryFetchResult(
                posts = NewsGalleryStore.loadPosts(
                    context = context,
                    schoolCode = cleanCode,
                    schoolName = cleanName,
                    defaultClassName = defaultClassName,
                    userId = userId,
                    liveInfoBanners = liveInfoBanners,
                    liveCalendarNotes = liveCalendarNotes
                ),
                syncedFromCloud = false
            )
        }

        return try {
            val resolvedSchoolId = resolveSchoolId(pb, school)
            val filter = when {
                resolvedSchoolId.isNotBlank() -> "schoolId='${escapeFilter(resolvedSchoolId)}'"
                cleanCode.isNotBlank() -> "schoolCode='${escapeFilter(cleanCode)}'"
                else -> null
            }
            val remoteRecords = pb.listAllRecords(
                collection = COLLECTION_NEWS_GALLERY,
                filter = filter,
                sort = "-isPinned,-created"
            )
            val cloudPosts = remoteRecords.map { it.toNewsGalleryPost(pb) }
            val existingLocal = NewsGalleryStore.loadCachedRawPosts(context, cleanCode)
            val localDraftsOnly = existingLocal.filter {
                it.id.startsWith("ng_") && cloudPosts.none { cp ->
                    cp.title == it.title && cp.eventDateKey == it.eventDateKey
                }
            }

            val baseStored = if (cloudPosts.isNotEmpty()) {
                val mergedCache = (cloudPosts + localDraftsOnly)
                NewsGalleryStore.cacheCloudPosts(context, cleanCode, mergedCache)
                mergedCache
            } else {
                // Brand-new school on PocketBase: keep starter showcase or local drafts until first cloud post
                NewsGalleryStore.loadCachedOrStarterPosts(context, cleanCode, cleanName, defaultClassName)
            }

            NewsGalleryFetchResult(
                posts = NewsGalleryStore.mergeWithDynamicSources(
                    context = context,
                    schoolCode = cleanCode,
                    storedList = baseStored,
                    defaultClassName = defaultClassName,
                    userId = userId,
                    liveInfoBanners = liveInfoBanners,
                    liveCalendarNotes = liveCalendarNotes
                ),
                syncedFromCloud = true
            )
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            NewsGalleryFetchResult(
                posts = NewsGalleryStore.loadPosts(
                    context = context,
                    schoolCode = cleanCode,
                    schoolName = cleanName,
                    defaultClassName = defaultClassName,
                    userId = userId,
                    liveInfoBanners = liveInfoBanners,
                    liveCalendarNotes = liveCalendarNotes
                ),
                syncedFromCloud = false,
                errorMessage = t.message
            )
        }
    }

    suspend fun upsertPostWithCloudSync(
        context: Context,
        pb: PocketBaseClient?,
        school: SchoolTenant,
        post: NewsGalleryPost
    ): NewsGallerySyncResult {
        val cleanCode = school.schoolCode.ifBlank { post.schoolCode }.ifBlank { "SDN-NUSANTARA-01" }
        // Always save locally first so user never loses work
        NewsGalleryStore.upsertPost(context, cleanCode, post)

        if (!isCloudReady(pb) || pb == null) {
            return NewsGallerySyncResult(syncedToCloud = false, post = post)
        }

        return try {
            val resolvedSchoolId = resolveSchoolId(pb, school)
            require(resolvedSchoolId.isNotBlank()) { "ID sekolah belum tersedia untuk sinkronisasi PocketBase." }

            val drawableTags = post.photoPaths.filter { it.startsWith("drawable:") }
            val keptRemoteNames = post.photoPaths
                .filter { it.startsWith("http://", true) || it.startsWith("https://", true) }
                .mapNotNull { extractRemoteFileName(it) }
                .take(5)
            val localUploadFiles = post.photoPaths
                .filter {
                    !it.startsWith("drawable:") &&
                        !it.startsWith("http://", true) &&
                        !it.startsWith("https://", true)
                }
                .mapNotNull { path ->
                    val file = File(path)
                    if (file.exists() && file.isFile) {
                        val bytes = runCatching { file.readBytes() }.getOrNull()
                        if (bytes != null && bytes.isNotEmpty()) {
                            Triple(file.name.ifBlank { "galeri.jpg" }, "image/jpeg", bytes)
                        } else null
                    } else null
                }
                .take((5 - keptRemoteNames.size).coerceAtLeast(0))

            val payload = JSONObject()
                .put("schoolId", resolvedSchoolId)
                .put("schoolCode", cleanCode)
                .put("category", post.category.name)
                .put("title", post.title.trim().take(160))
                .put("summary", post.summary.trim().take(240))
                .put("body", post.body.trim().take(5000))
                .put("authorName", post.authorName.trim().take(100))
                .put("authorRole", post.authorRole.trim().take(50))
                .put("targetClass", post.targetClass.trim().ifBlank { "Semua Sekolah" }.take(60))
                .put("academicYear", post.academicYear.trim().take(20))
                .put("semester", post.semester.trim().take(20))
                .put("eventDateKey", post.eventDateKey.trim().take(20))
                .put("achievementLevel", post.achievementLevel.trim().take(100))
                .put("studentCreatorName", post.studentCreatorName.trim().take(120))
                .put("videoUrl", post.videoUrl.trim().take(500))
                .put("videoDurationLabel", post.videoDurationLabel.trim().take(30))
                .put("defaultDrawablesJson", JSONArray(drawableTags).toString())
                .put("isPinned", post.isPinned)
                .put("status", post.status.name)
                .put("likesCount", post.likesCount.coerceAtLeast(0))
                .put("viewsCount", post.viewsCount.coerceAtLeast(0))
                .put("fromInfoBannerId", post.fromInfoBannerId.trim().take(60))

            val existingCloudId = post.id.takeIf { isCloudRecordId(it) }
            val uid = post.userId.ifBlank { pb.currentUserId.orEmpty() }
            if (uid.isNotBlank() && existingCloudId == null) {
                payload.put("userId", uid)
            }

            var savedJson = if (existingCloudId != null) {
                payload.put("photos", JSONArray(keptRemoteNames))
                pb.updateRecord(COLLECTION_NEWS_GALLERY, existingCloudId, payload)
            } else {
                pb.createRecord(COLLECTION_NEWS_GALLERY, payload)
            }

            val recordId = savedJson.optString("id", existingCloudId.orEmpty())
            if (recordId.isNotBlank() && localUploadFiles.isNotEmpty()) {
                val fieldKey = if (existingCloudId != null && keptRemoteNames.isNotEmpty()) "photos+" else "photos"
                savedJson = pb.uploadRecordFiles(
                    collection = COLLECTION_NEWS_GALLERY,
                    id = recordId,
                    fieldName = fieldKey,
                    files = localUploadFiles
                )
            }

            val cloudPost = savedJson.toNewsGalleryPost(pb)
            if (post.id.isNotBlank() && post.id != cloudPost.id) {
                NewsGalleryStore.deletePost(context, cleanCode, post.id)
            }
            NewsGalleryStore.upsertPost(context, cleanCode, cloudPost)

            NewsGallerySyncResult(syncedToCloud = true, post = cloudPost)
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            NewsGallerySyncResult(
                syncedToCloud = false,
                post = post,
                errorMessage = t.message
            )
        }
    }

    suspend fun deletePostWithCloudSync(
        context: Context,
        pb: PocketBaseClient?,
        schoolCode: String,
        postId: String
    ): NewsGallerySyncResult {
        NewsGalleryStore.deletePost(context, schoolCode, postId)
        if (!isCloudReady(pb) || pb == null || !isCloudRecordId(postId)) {
            return NewsGallerySyncResult(syncedToCloud = false)
        }
        return try {
            pb.deleteRecord(COLLECTION_NEWS_GALLERY, postId)
            NewsGallerySyncResult(syncedToCloud = true)
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            NewsGallerySyncResult(syncedToCloud = false, errorMessage = t.message)
        }
    }

    suspend fun updatePublishStatusWithCloudSync(
        context: Context,
        pb: PocketBaseClient?,
        schoolCode: String,
        postId: String,
        newStatus: NewsPublishStatus
    ): NewsGallerySyncResult {
        NewsGalleryStore.updatePublishStatus(context, schoolCode, postId, newStatus)
        if (!isCloudReady(pb) || pb == null || !isCloudRecordId(postId)) {
            return NewsGallerySyncResult(syncedToCloud = false)
        }
        return try {
            pb.updateRecord(
                COLLECTION_NEWS_GALLERY,
                postId,
                JSONObject().put("status", newStatus.name)
            )
            NewsGallerySyncResult(syncedToCloud = true)
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            NewsGallerySyncResult(syncedToCloud = false, errorMessage = t.message)
        }
    }

    suspend fun togglePinnedWithCloudSync(
        context: Context,
        pb: PocketBaseClient?,
        schoolCode: String,
        postId: String
    ): NewsGallerySyncResult {
        val nextPinned = NewsGalleryStore.togglePinned(context, schoolCode, postId) ?: return NewsGallerySyncResult(false)
        if (!isCloudReady(pb) || pb == null || !isCloudRecordId(postId)) {
            return NewsGallerySyncResult(syncedToCloud = false)
        }
        return try {
            pb.updateRecord(
                COLLECTION_NEWS_GALLERY,
                postId,
                JSONObject().put("isPinned", nextPinned)
            )
            NewsGallerySyncResult(syncedToCloud = true)
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            NewsGallerySyncResult(syncedToCloud = false, errorMessage = t.message)
        }
    }

    suspend fun toggleLikeWithCloudSync(
        context: Context,
        pb: PocketBaseClient?,
        schoolCode: String,
        userId: String,
        post: NewsGalleryPost
    ) {
        val nextLikes = NewsGalleryStore.toggleLike(context, schoolCode, userId, post.id)
            ?: if (post.isLikedByMe) (post.likesCount - 1).coerceAtLeast(0) else post.likesCount + 1
        if (isCloudReady(pb) && pb != null && isCloudRecordId(post.id)) {
            runCatching {
                pb.updateRecord(
                    COLLECTION_NEWS_GALLERY,
                    post.id,
                    JSONObject().put("likesCount", nextLikes)
                )
            }
        }
    }

    suspend fun markReadWithCloudSync(
        context: Context,
        pb: PocketBaseClient?,
        schoolCode: String,
        userId: String,
        post: NewsGalleryPost
    ) {
        val nextViews = NewsGalleryStore.markRead(context, schoolCode, userId, post.id) ?: return
        if (isCloudReady(pb) && pb != null && isCloudRecordId(post.id)) {
            runCatching {
                pb.updateRecord(
                    COLLECTION_NEWS_GALLERY,
                    post.id,
                    JSONObject().put("viewsCount", nextViews)
                )
            }
        }
    }

    private fun extractRemoteFileName(url: String): String? {
        val clean = url.substringBefore('?').substringAfterLast('/').trim()
        return clean.takeIf { it.isNotEmpty() }
    }

    private fun JSONObject.toNewsGalleryPost(pb: PocketBaseClient): NewsGalleryPost {
        val recId = optString("id")
        val uploadedUrls = mutableListOf<String>()
        val photosArr = optJSONArray("photos")
        if (photosArr != null) {
            for (i in 0 until photosArr.length()) {
                val fname = photosArr.optString(i, "").trim()
                if (fname.isNotEmpty() && recId.isNotEmpty()) {
                    uploadedUrls.add(pb.buildFileUrl(COLLECTION_NEWS_GALLERY, recId, fname))
                }
            }
        } else {
            val single = optString("photos", "").trim()
            if (single.isNotEmpty() && recId.isNotEmpty()) {
                uploadedUrls.add(pb.buildFileUrl(COLLECTION_NEWS_GALLERY, recId, single))
            }
        }

        val drawablesRaw = optString("defaultDrawablesJson", "")
        val drawableTags = if (drawablesRaw.isNotBlank()) {
            val arr = runCatching { JSONArray(drawablesRaw) }.getOrNull()
            if (arr != null) {
                buildList {
                    for (i in 0 until arr.length()) {
                        val tag = arr.optString(i, "").trim()
                        if (tag.startsWith("drawable:")) add(tag)
                    }
                }
            } else emptyList()
        } else emptyList()

        val combinedPhotos = if (uploadedUrls.isNotEmpty()) {
            uploadedUrls
        } else {
            drawableTags
        }

        val createdMs = parseTimestampMillis(optString("created"))
        val updatedMs = parseTimestampMillis(optString("updated"))

        return NewsGalleryPost(
            id = recId,
            userId = optString("userId"),
            schoolId = optString("schoolId"),
            schoolCode = optString("schoolCode"),
            category = NewsGalleryCategory.fromRaw(optString("category")),
            title = optString("title"),
            summary = optString("summary"),
            body = optString("body"),
            authorName = optString("authorName"),
            authorRole = optString("authorRole"),
            targetClass = optString("targetClass", "Semua Sekolah"),
            academicYear = optString("academicYear", NewsGalleryStore.currentAcademicYear()),
            semester = optString("semester", NewsGalleryStore.currentSemester()),
            eventDateKey = optString("eventDateKey"),
            achievementLevel = optString("achievementLevel"),
            studentCreatorName = optString("studentCreatorName"),
            videoUrl = optString("videoUrl"),
            videoDurationLabel = optString("videoDurationLabel"),
            photoPaths = combinedPhotos,
            isPinned = optBoolean("isPinned", false),
            status = NewsPublishStatus.fromRaw(optString("status", NewsPublishStatus.PUBLISHED.name)),
            likesCount = optInt("likesCount", 0),
            viewsCount = optInt("viewsCount", 0),
            fromInfoBannerId = optString("fromInfoBannerId"),
            createdAt = createdMs,
            updatedAt = updatedMs
        )
    }
}
