package com.example.data.repository

import android.util.Log
import com.example.data.attendance.AttendanceRulesStore
import com.example.data.export.SchoolSubjectsStore
import com.example.data.liaison.LiaisonFeatureHelpers
import com.example.data.liaison.LiaisonLocalEnhancementsStore
import com.example.data.model.AttendanceRecord
import com.example.data.model.AttendanceRulesConfig
import com.example.data.model.AttendanceStatus
import com.example.data.model.CalendarNote
import com.example.data.model.CalendarNoteCategory
import com.example.data.model.ChatMessage
import com.example.data.model.ChatSenderRole
import com.example.data.model.ChatThread
import com.example.data.model.GradeRecord
import com.example.data.model.LiaisonAckRecord
import com.example.data.model.LiaisonCategory
import com.example.data.model.LiaisonNote
import com.example.data.model.LiaisonReply
import com.example.data.model.PortalRole
import com.example.data.model.SavingsTransaction
import com.example.data.model.SavingsTxType
import com.example.data.model.SchoolInfoBanner
import com.example.data.model.SchoolSubject
import com.example.data.model.Student
import com.example.data.model.StudentBiodataHelper
import com.example.data.model.StudentBiodataInput
import com.example.data.model.TeacherProfile
import com.example.data.pocketbase.PocketBaseClient
import com.example.data.pocketbase.PocketBaseClient.Companion.escapeFilter
import com.example.data.pocketbase.PocketBaseClient.Companion.parseTimestampMillis
import com.example.data.pocketbase.PocketBaseException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

class PortalRepository(
    val pb: PocketBaseClient
) {
    private val _profile = MutableStateFlow<TeacherProfile?>(null)
    private val _students = MutableStateFlow<List<Student>>(emptyList())
    private val _grades = MutableStateFlow<List<GradeRecord>>(emptyList())
    private val _attendance = MutableStateFlow<List<AttendanceRecord>>(emptyList())
    private val _attendanceHistory = MutableStateFlow<List<AttendanceRecord>>(emptyList())
    private val _savings = MutableStateFlow<List<SavingsTransaction>>(emptyList())
    private val _liaisonNotes = MutableStateFlow<List<LiaisonNote>>(emptyList())
    private val _liaisonRepliesByNote = MutableStateFlow<Map<String, List<LiaisonReply>>>(emptyMap())
    private val _liaisonAcksByNote = MutableStateFlow<Map<String, List<LiaisonAckRecord>>>(emptyMap())
    private val _calendarNotes = MutableStateFlow<List<CalendarNote>>(emptyList())
    private val _chatThreads = MutableStateFlow<List<ChatThread>>(emptyList())
    private val _messagesByThread = MutableStateFlow<Map<String, List<ChatMessage>>>(emptyMap())
    private val _infoBanners = MutableStateFlow<List<SchoolInfoBanner>>(emptyList())
    private val _schoolSubjects = MutableStateFlow<List<SchoolSubject>>(emptyList())
    private val _attendanceRules = MutableStateFlow<AttendanceRulesConfig?>(null)

    private fun requireUserId(): String {
        return pb.currentUserId?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("Silakan masuk ke akun PocketBase sekolah terlebih dahulu.")
    }

    private fun currentSchoolId(): String =
        _profile.value?.schoolId?.takeIf { it.isNotBlank() }
            ?: pb.session.value?.schoolId.orEmpty()

    private fun currentSchoolCode(): String =
        _profile.value?.schoolCode?.takeIf { it.isNotBlank() }
            ?: pb.session.value?.schoolCode.orEmpty()

    private suspend fun requireSchoolId(): String {
        val existing = currentSchoolId()
        if (existing.isNotBlank()) return existing

        val uid = requireUserId()
        runCatching { refreshProfile(uid) }
        val afterRefresh = currentSchoolId()
        if (afterRefresh.isNotBlank()) return afterRefresh

        val session = pb.session.value
        val schoolName = _profile.value?.schoolName?.ifBlank { null }
            ?: session?.schoolName?.ifBlank { null }
            ?: "SDN Nusantara 01"
        val schoolCode = currentSchoolCode().ifBlank {
            PocketBaseClient.normalizeSchoolCode(schoolName)
        }
        val ensuredId = pb.ensureSchoolRecord(uid, schoolCode, schoolName)
        if (ensuredId.isNotBlank()) {
            _profile.value?.takeIf { it.id.isNotBlank() }?.let { prof ->
                runCatching {
                    val updated = pb.updateRecord(
                        "teacher_profiles",
                        prof.id,
                        JSONObject()
                            .put("schoolId", ensuredId)
                            .put("schoolCode", schoolCode)
                    ).toTeacherProfile()
                    _profile.value = updated
                }
            }
            pb.updateSessionSchool(ensuredId, schoolCode)
            return ensuredId
        }
        throw IllegalStateException("ID Sekolah (schoolId) belum tersedia. Silakan muat ulang profil atau sinkronkan database.")
    }

    // --- Real-time Observation Flows ---

    fun observeTeacherProfile(@Suppress("UNUSED_PARAMETER") uid: String): Flow<TeacherProfile?> = _profile

    fun observeStudents(@Suppress("UNUSED_PARAMETER") uid: String): Flow<List<Student>> = _students

    fun observeGrades(@Suppress("UNUSED_PARAMETER") uid: String): Flow<List<GradeRecord>> = _grades

    fun observeAttendance(@Suppress("UNUSED_PARAMETER") uid: String, @Suppress("UNUSED_PARAMETER") dateKey: String): Flow<List<AttendanceRecord>> =
        _attendance

    fun observeAttendanceHistory(@Suppress("UNUSED_PARAMETER") uid: String): Flow<List<AttendanceRecord>> =
        _attendanceHistory

    fun observeSavingsTransactions(@Suppress("UNUSED_PARAMETER") uid: String): Flow<List<SavingsTransaction>> = _savings

    fun observeLiaisonNotes(@Suppress("UNUSED_PARAMETER") uid: String): Flow<List<LiaisonNote>> = _liaisonNotes

    fun observeLiaisonReplies(@Suppress("UNUSED_PARAMETER") uid: String): Flow<Map<String, List<LiaisonReply>>> =
        _liaisonRepliesByNote

    fun observeLiaisonAcks(@Suppress("UNUSED_PARAMETER") uid: String): Flow<Map<String, List<LiaisonAckRecord>>> =
        _liaisonAcksByNote

    fun observeCalendarNotes(@Suppress("UNUSED_PARAMETER") uid: String): Flow<List<CalendarNote>> = _calendarNotes

    fun observeChatThreads(@Suppress("UNUSED_PARAMETER") uid: String): Flow<List<ChatThread>> = _chatThreads

    fun observeChatMessages(@Suppress("UNUSED_PARAMETER") uid: String, threadId: String): Flow<List<ChatMessage>> =
        _messagesByThread.map { it[threadId].orEmpty() }

    fun observeInfoBanners(): Flow<List<SchoolInfoBanner>> = _infoBanners

    fun observeSchoolSubjects(@Suppress("UNUSED_PARAMETER") uid: String): Flow<List<SchoolSubject>> = _schoolSubjects

    fun observeAttendanceRules(): Flow<AttendanceRulesConfig?> = _attendanceRules

    // --- Initial Sync & PocketBase Realtime Loop ---

    suspend fun syncAll(uid: String, todayDateKey: String) {
        refreshProfile(uid)
        refreshSchoolSubjects()
        refreshAttendanceRules(uid)
        refreshStudents(uid)
        refreshGrades(uid)
        refreshAttendance(uid, todayDateKey)
        refreshAttendanceHistory(uid)
        refreshSavings(uid)
        refreshLiaisonNotes(uid)
        refreshLiaisonReplies(uid)
        refreshLiaisonAcks(uid)
        refreshCalendarNotes(uid)
        refreshChatThreads(uid)
        refreshInfoBanners()
    }

    suspend fun startRealtimeSync(
        uid: String,
        todayDateKey: String,
        activeThreadIdProvider: () -> String?
    ) {
        val collections = listOf(
            "teacher_profiles",
            "school_subjects",
            "attendance_rules",
            "students",
            "grades",
            "attendance",
            "savings",
            "liaison_notes",
            "liaison_replies",
            "liaison_acks",
            "calendar_notes",
            "chat_threads",
            "chat_messages",
            "info_banners"
        )
        pb.runRealtimeLoop(collections) { collection ->
            try {
                when (collection) {
                    "teacher_profiles" -> refreshProfile(uid)
                    "school_subjects" -> refreshSchoolSubjects()
                    "attendance_rules" -> refreshAttendanceRules(uid)
                    "students" -> refreshStudents(uid)
                    "grades" -> refreshGrades(uid)
                    "attendance" -> {
                        refreshAttendance(uid, todayDateKey)
                        refreshAttendanceHistory(uid)
                    }
                    "savings" -> refreshSavings(uid)
                    "liaison_notes" -> refreshLiaisonNotes(uid)
                    "liaison_replies" -> refreshLiaisonReplies(uid)
                    "liaison_acks" -> refreshLiaisonAcks(uid)
                    "calendar_notes" -> refreshCalendarNotes(uid)
                    "chat_threads" -> refreshChatThreads(uid)
                    "chat_messages" -> {
                        activeThreadIdProvider()?.takeIf { it.isNotBlank() }?.let { tid ->
                            refreshChatMessages(tid)
                        }
                        refreshChatThreads(uid)
                    }
                    "info_banners" -> refreshInfoBanners()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Realtime refresh failed for $collection: ${e.message}")
            }
        }
    }

    suspend fun refreshSchoolSubjects() {
        val sid = currentSchoolId()
        val scode = currentSchoolCode()
        if (sid.isBlank() && scode.isBlank()) {
            val local = SchoolSubjectsStore.loadLocal(pb.appContext, "", "")
            if (local.isNotEmpty()) _schoolSubjects.value = local
            return
        }
        val filter = if (sid.isNotBlank()) {
            "schoolId='${escapeFilter(sid)}'"
        } else {
            "schoolCode='${escapeFilter(scode)}'"
        }
        runCatching {
            pb.listAllRecords(
                collection = "school_subjects",
                filter = filter,
                sort = "sortOrder,name"
            ).map { it.toSchoolSubject() }
        }.onSuccess { list ->
            val sorted = list.sortedWith(compareBy<SchoolSubject> { it.sortOrder }.thenBy { it.name.lowercase() })
            SchoolSubjectsStore.saveLocal(pb.appContext, sid, scode, sorted)
            _schoolSubjects.value = sorted
        }.onFailure { err ->
            if (err !is PocketBaseException || err.statusCode != 404) {
                Log.w(TAG, "refreshSchoolSubjects fallback local: ${err.message}")
            }
            _schoolSubjects.value = SchoolSubjectsStore.loadLocal(pb.appContext, sid, scode)
        }
    }

    suspend fun refreshInfoBanners() {
        runCatching {
            val activeCode = currentSchoolCode().trim()
            val hasAuth = !pb.currentToken.isNullOrBlank()
            val filter = if (hasAuth && activeCode.isNotBlank()) {
                "isActive=true && (schoolCode='${escapeFilter(activeCode)}' || schoolCode='')"
            } else {
                "isActive=true && schoolCode=''"
            }
            val items = pb.listAllRecords(
                collection = "info_banners",
                filter = filter,
                sort = "sortOrder",
                includeAuth = hasAuth
            )
            val list = items.mapIndexedNotNull { i, obj ->
                val targetCode = obj.optString("schoolCode", "").trim()
                if (targetCode.isNotEmpty() && activeCode.isNotEmpty() && !targetCode.equals(activeCode, ignoreCase = true)) {
                    return@mapIndexedNotNull null
                }
                SchoolInfoBanner(
                    id = obj.optString("id"),
                    schoolCode = targetCode,
                    badge = obj.optString("badge", "INFO SEKOLAH"),
                    title = obj.optString("title", ""),
                    subtitle = obj.optString("subtitle", ""),
                    dateLabel = obj.optString("dateLabel", ""),
                    themeStyle = obj.optString("themeStyle", "EMERALD"),
                    isActive = obj.optBoolean("isActive", true),
                    sortOrder = obj.optInt("sortOrder", i)
                )
            }
            _infoBanners.value = list
        }
    }

    private suspend fun refreshProfile(uid: String) {
        val safeUid = escapeFilter(uid)
        val res = pb.listRecords(
            collection = "teacher_profiles",
            filter = "userId='$safeUid'",
            perPage = 1
        )
        val obj = res.optJSONArray("items")?.optJSONObject(0)
        _profile.value = obj?.toTeacherProfile()
        _profile.value?.let {
            if (it.schoolId.isNotBlank() || it.schoolCode.isNotBlank()) {
                pb.updateSessionSchool(it.schoolId, it.schoolCode)
            }
        }
    }

    private fun withSchoolScope(baseFilter: String): String {
        val sid = currentSchoolId()
        return if (sid.isNotBlank()) {
            "($baseFilter) && (schoolId='${escapeFilter(sid)}' || schoolId='')"
        } else {
            baseFilter
        }
    }

    private suspend fun refreshStudents(uid: String) {
        val safeUid = escapeFilter(uid)
        val items = pb.listAllRecords(
            collection = "students",
            filter = withSchoolScope("userId='$safeUid' || parentUserId='$safeUid'"),
            sort = "name"
        )
        _students.value = items.map { it.toStudent() }
    }

    private suspend fun refreshGrades(uid: String) {
        val safeUid = escapeFilter(uid)
        val items = pb.listAllRecords(
            collection = "grades",
            filter = withSchoolScope("userId='$safeUid'"),
            sort = "-created"
        )
        _grades.value = items.map { it.toGradeRecord() }
    }

    private suspend fun refreshAttendance(uid: String, dateKey: String) {
        val safeUid = escapeFilter(uid)
        val safeDate = escapeFilter(dateKey)
        val items = pb.listAllRecords(
            collection = "attendance",
            filter = withSchoolScope("userId='$safeUid' && dateKey='$safeDate'")
        )
        _attendance.value = items.map { it.toAttendanceRecord() }
    }

    suspend fun refreshAttendanceHistory(uid: String) {
        val safeUid = escapeFilter(uid)
        val items = pb.listAllRecords(
            collection = "attendance",
            filter = withSchoolScope("userId='$safeUid'"),
            sort = "-dateKey,-updated"
        )
        _attendanceHistory.value = items.map { it.toAttendanceRecord() }
    }

    private suspend fun refreshSavings(uid: String) {
        val safeUid = escapeFilter(uid)
        val items = pb.listAllRecords(
            collection = "savings",
            filter = withSchoolScope("userId='$safeUid'"),
            sort = "-created"
        )
        _savings.value = items.map { it.toSavingsTransaction() }
    }

    private suspend fun refreshLiaisonNotes(uid: String) {
        val safeUid = escapeFilter(uid)
        val items = pb.listAllRecords(
            collection = "liaison_notes",
            filter = withSchoolScope("userId='$safeUid'"),
            sort = "-created"
        )
        _liaisonNotes.value = items.map { it.toLiaisonNote() }
    }

    suspend fun refreshLiaisonReplies(uid: String) {
        val safeUid = escapeFilter(uid)
        runCatching {
            val items = pb.listAllRecords(
                collection = "liaison_replies",
                filter = withSchoolScope("teacherUserId='$safeUid' || userId='$safeUid'"),
                sort = "created"
            )
            items.map { it.toLiaisonReply() }.groupBy { it.noteId }
        }.onSuccess { remoteMap ->
            val localMap = LiaisonLocalEnhancementsStore.loadReplies(pb.appContext, uid)
            val merged = (remoteMap.keys + localMap.keys).associateWith { nid ->
                val combined = (remoteMap[nid].orEmpty() + localMap[nid].orEmpty())
                    .distinctBy { it.id }
                    .sortedBy { it.createdAt ?: 0L }
                combined
            }
            _liaisonRepliesByNote.value = merged
        }.onFailure { err ->
            Log.d(TAG, "refreshLiaisonReplies fallback local: ${err.message}")
            _liaisonRepliesByNote.value = LiaisonLocalEnhancementsStore.loadReplies(pb.appContext, uid)
        }
    }

    suspend fun refreshLiaisonAcks(uid: String) {
        val safeUid = escapeFilter(uid)
        runCatching {
            val items = pb.listAllRecords(
                collection = "liaison_acks",
                filter = withSchoolScope("teacherUserId='$safeUid'")
            )
            items.map { it.toLiaisonAckRecord() }.groupBy { it.noteId }
        }.onSuccess { remoteMap ->
            val localMap = LiaisonLocalEnhancementsStore.loadAcks(pb.appContext, uid)
            val merged = (remoteMap.keys + localMap.keys).associateWith { nid ->
                val byStudent = LinkedHashMap<String, LiaisonAckRecord>()
                localMap[nid].orEmpty().forEach { byStudent[it.studentId] = it }
                remoteMap[nid].orEmpty().forEach { byStudent[it.studentId] = it }
                byStudent.values.toList()
            }
            _liaisonAcksByNote.value = merged
        }.onFailure { err ->
            Log.d(TAG, "refreshLiaisonAcks fallback local: ${err.message}")
            _liaisonAcksByNote.value = LiaisonLocalEnhancementsStore.loadAcks(pb.appContext, uid)
        }
    }

    private suspend fun refreshCalendarNotes(uid: String) {
        val safeUid = escapeFilter(uid)
        val sid = currentSchoolId()
        val filter = if (sid.isNotBlank()) {
            "schoolId='${escapeFilter(sid)}' || (userId='$safeUid' && schoolId='')"
        } else {
            "userId='$safeUid'"
        }
        val items = pb.listAllRecords(
            collection = "calendar_notes",
            filter = filter,
            sort = "dateKey"
        )
        _calendarNotes.value = items.map { it.toCalendarNote() }
            .sortedWith(compareBy<CalendarNote> { it.dateKey }.thenByDescending { it.isOfficial })
    }

    private suspend fun refreshChatThreads(uid: String) {
        val safeUid = escapeFilter(uid)
        val items = pb.listAllRecords(
            collection = "chat_threads",
            filter = withSchoolScope("userId='$safeUid'"),
            sort = "-updated"
        )
        _chatThreads.value = items.map { it.toChatThread() }
    }

    suspend fun refreshChatMessages(threadId: String) {
        val safeThread = escapeFilter(threadId)
        val items = pb.listAllRecords(
            collection = "chat_messages",
            filter = "threadId='$safeThread'",
            sort = "created"
        )
        val messages = items.map { it.toChatMessage() }
        _messagesByThread.value = _messagesByThread.value + (threadId to messages)
    }

    // --- Profile Management ---

    suspend fun ensureTeacherProfile(
        displayName: String,
        email: String?,
        schoolName: String = "SDN Nusantara 01",
        className: String = "Kelas 5A"
    ): Result<Unit> = runCatching {
        val session = pb.session.value
        val sessionRole = PortalRole.fromRawOrNull(session?.role)
        val effectiveEmail = (session?.email?.takeIf { it.isNotBlank() } ?: email.orEmpty()).trim()
        if (effectiveEmail.equals(PocketBaseClient.SUPERADMIN_EMAIL_ALIAS, ignoreCase = true) ||
            sessionRole == PortalRole.SUPERADMIN ||
            sessionRole == PortalRole.SCHOOL_ADMIN ||
            sessionRole == PortalRole.PARENT
        ) {
            return@runCatching
        }

        val uid = requireUserId()
        refreshProfile(uid)
        if (_profile.value == null) {
            val safeName = displayName.trim().ifBlank { "Guru Pengajar" }.take(100)
            val safeSchool = session?.schoolName?.ifBlank { null } ?: schoolName.trim().ifBlank { "SDN Nusantara 01" }.take(120)
            val safeClass = session?.className?.ifBlank { null } ?: className.trim().ifBlank { "Kelas 5A" }.take(50)
            val safeEmail = email?.trim()?.take(120).orEmpty()
            val schoolCode = session?.schoolCode?.ifBlank { null }
                ?: PocketBaseClient.normalizeSchoolCode(safeSchool)
            val schoolId = session?.schoolId?.ifBlank { null }
                ?: pb.ensureSchoolRecord(uid, schoolCode, safeSchool)

            val payload = JSONObject()
                .put("userId", uid)
                .put("schoolCode", schoolCode)
                .put("role", session?.role?.ifBlank { null } ?: PortalRole.TEACHER.raw)
                .put("displayName", safeName)
                .put("schoolName", safeSchool)
                .put("className", safeClass)
                .put("active", true)
            if (schoolId.isNotBlank()) payload.put("schoolId", schoolId)
            if (safeEmail.isNotBlank()) payload.put("email", safeEmail)

            val created = pb.createRecord("teacher_profiles", payload)
            _profile.value = created.toTeacherProfile()
            pb.updateSessionSchool(schoolId, schoolCode)
        }
    }

    suspend fun updateClassInfo(displayName: String, schoolName: String, className: String): Result<Unit> = runCatching {
        val uid = requireUserId()
        val cleanName = displayName.trim().take(100)
        val cleanSchool = schoolName.trim().take(120)
        val cleanClass = className.trim().take(50)
        require(cleanName.isNotEmpty() && cleanSchool.isNotEmpty() && cleanClass.isNotEmpty()) {
            "Nama guru, sekolah, dan kelas wajib diisi."
        }
        val existing = _profile.value
        if (existing != null && existing.id.isNotBlank()) {
            val updated = pb.updateRecord(
                "teacher_profiles",
                existing.id,
                JSONObject()
                    .put("displayName", cleanName)
                    .put("schoolName", cleanSchool)
                    .put("className", cleanClass)
            )
            _profile.value = updated.toTeacherProfile()
            if (existing.schoolId.isNotBlank()) {
                runCatching {
                    pb.updateRecord("schools", existing.schoolId, JSONObject().put("name", cleanSchool))
                }
            }
        } else {
            ensureTeacherProfile(cleanName, pb.session.value?.email, cleanSchool, cleanClass).getOrThrow()
        }
    }

    // --- Student CRUD ---

    suspend fun addStudent(
        name: String,
        nis: String,
        className: String,
        parentName: String,
        initialSavings: Long = 0L,
        biodata: StudentBiodataInput = StudentBiodataInput()
    ): Result<Unit> = runCatching {
        val uid = requireUserId()
        val cleanName = name.trim().take(100)
        val cleanNis = nis.trim().take(30)
        val cleanClass = className.trim().take(50)
        val cleanParent = parentName.trim().take(100)
        require(cleanName.isNotEmpty() && cleanNis.isNotEmpty() && cleanClass.isNotEmpty() && cleanParent.isNotEmpty()) {
            "Semua data siswa dan orang tua wajib diisi."
        }
        require(initialSavings in 0L..1_000_000_000L) {
            "Saldo awal tidak valid."
        }

        val schoolId = requireSchoolId()
        val schoolCode = currentSchoolCode()
        val studentPayload = JSONObject()
            .put("userId", uid)
            .put("schoolId", schoolId)
            .put("schoolCode", schoolCode)
            .put("name", cleanName)
            .put("nis", cleanNis)
            .put("className", cleanClass)
            .put("parentName", cleanParent)
            .put("attendanceToday", AttendanceStatus.BELUM.name)
            .put("savingsBalance", initialSavings)
            .put("jenjang", StudentBiodataHelper.inferJenjangFromClass(cleanClass, biodata.jenjang).take(30))
            .put("gender", StudentBiodataHelper.normalizeGender(biodata.gender).take(20))
            .put("nik", StudentBiodataHelper.sanitizeIdentityDigits(biodata.nik).take(30))
            .put("noKk", StudentBiodataHelper.sanitizeIdentityDigits(biodata.noKk).take(30))
            .put("nisn", StudentBiodataHelper.sanitizeIdentityDigits(biodata.nisn).take(30))
            .put("birthPlace", StudentBiodataHelper.stripInvisibleNoise(biodata.birthPlace).take(80))
            .put("birthDate", StudentBiodataHelper.normalizeBirthDate(biodata.birthDate).take(30))
            .put("motherName", StudentBiodataHelper.stripInvisibleNoise(biodata.motherName).take(100))
            .put("address", StudentBiodataHelper.stripInvisibleNoise(biodata.address).take(300))
            .put("district", StudentBiodataHelper.stripInvisibleNoise(biodata.district).take(80))

        val createdStudent = pb.createRecord("students", studentPayload).toStudent()

        val threadPayload = JSONObject()
            .put("userId", uid)
            .put("schoolId", schoolId)
            .put("studentId", createdStudent.id)
            .put("studentName", cleanName)
            .put("parentName", cleanParent)
            .put("lastMessage", "Ruang komunikasi akademik dibuka.")
            .put("unreadCount", 0)
        runCatching { pb.createRecord("chat_threads", threadPayload) }

        refreshStudents(uid)
        refreshChatThreads(uid)
    }

    suspend fun updateStudentProfile(
        student: Student,
        name: String,
        nis: String,
        className: String,
        parentName: String,
        biodata: StudentBiodataInput
    ): Result<Student> = runCatching {
        val uid = requireUserId()
        val cleanName = name.trim().take(100)
        val cleanNis = nis.trim().take(30)
        val cleanClass = className.trim().take(50)
        val cleanParent = parentName.trim().take(100)
        require(cleanName.isNotEmpty() && cleanNis.isNotEmpty() && cleanClass.isNotEmpty() && cleanParent.isNotEmpty()) {
            "Nama siswa, NIS, kelas, dan nama orang tua wajib diisi."
        }
        val body = JSONObject()
            .put("name", cleanName)
            .put("nis", cleanNis)
            .put("className", cleanClass)
            .put("parentName", cleanParent)
            .put("jenjang", StudentBiodataHelper.inferJenjangFromClass(cleanClass, biodata.jenjang).take(30))
            .put("gender", StudentBiodataHelper.normalizeGender(biodata.gender).take(20))
            .put("nik", StudentBiodataHelper.sanitizeIdentityDigits(biodata.nik).take(30))
            .put("noKk", StudentBiodataHelper.sanitizeIdentityDigits(biodata.noKk).take(30))
            .put("nisn", StudentBiodataHelper.sanitizeIdentityDigits(biodata.nisn).take(30))
            .put("birthPlace", StudentBiodataHelper.stripInvisibleNoise(biodata.birthPlace).take(80))
            .put("birthDate", StudentBiodataHelper.normalizeBirthDate(biodata.birthDate).take(30))
            .put("motherName", StudentBiodataHelper.stripInvisibleNoise(biodata.motherName).take(100))
            .put("address", StudentBiodataHelper.stripInvisibleNoise(biodata.address).take(300))
            .put("district", StudentBiodataHelper.stripInvisibleNoise(biodata.district).take(80))

        val updated = pb.updateRecord("students", student.id, body).toStudent()
        refreshStudents(uid)
        updated
    }

    suspend fun uploadStudentPhoto(
        studentId: String,
        fileName: String,
        mimeType: String,
        bytes: ByteArray
    ): Result<Student> = runCatching {
        val uid = requireUserId()
        require(studentId.isNotBlank() && bytes.isNotEmpty()) { "Data foto siswa tidak valid." }
        val updated = pb.uploadRecordFile(
            collection = "students",
            id = studentId,
            fieldName = "photo",
            fileName = fileName,
            mimeType = mimeType,
            bytes = bytes
        ).toStudent()
        refreshStudents(uid)
        updated
    }

    // --- Attendance ---

    suspend fun markAttendance(
        student: Student,
        dateKey: String,
        status: AttendanceStatus,
        note: String? = null,
        isTodayDate: Boolean = true
    ): Result<Unit> = runCatching {
        val uid = requireUserId()
        require(status != AttendanceStatus.BELUM) { "Pilih status kehadiran yang valid." }
        require(Regex("^[0-9]{4}-[0-9]{2}-[0-9]{2}$").matches(dateKey)) { "Format tanggal tidak valid." }

        val cleanNote = note?.trim()?.take(300)?.takeIf { it.isNotEmpty() }
        val existingRes = pb.listRecords(
            collection = "attendance",
            filter = "userId='${escapeFilter(uid)}' && dateKey='${escapeFilter(dateKey)}' && studentId='${escapeFilter(student.id)}'",
            perPage = 1
        )
        val existingObj = existingRes.optJSONArray("items")?.optJSONObject(0)
        if (existingObj != null) {
            val updateBody = JSONObject().put("status", status.name)
            if (cleanNote != null) updateBody.put("note", cleanNote)
            pb.updateRecord("attendance", existingObj.getString("id"), updateBody)
        } else {
            val schoolId = requireSchoolId()
            val createBody = JSONObject()
                .put("userId", uid)
                .put("schoolId", schoolId)
                .put("studentId", student.id)
                .put("studentName", student.name.take(100))
                .put("dateKey", dateKey)
                .put("status", status.name)
            if (cleanNote != null) createBody.put("note", cleanNote)
            pb.createRecord("attendance", createBody)
        }

        if (isTodayDate) {
            pb.updateRecord("students", student.id, JSONObject().put("attendanceToday", status.name))
            refreshStudents(uid)
            refreshAttendance(uid, dateKey)
        }
        refreshAttendanceHistory(uid)
    }

    suspend fun markAllStudentsPresent(students: List<Student>, dateKey: String): Result<Unit> = runCatching {
        val uid = requireUserId()
        if (students.isEmpty()) return@runCatching
        val schoolId = requireSchoolId()
        val existingItems = pb.listAllRecords(
            collection = "attendance",
            filter = "userId='${escapeFilter(uid)}' && dateKey='${escapeFilter(dateKey)}'"
        )
        val existingByStudent = mutableMapOf<String, String>()
        for (obj in existingItems) {
            existingByStudent[obj.optString("studentId")] = obj.optString("id")
        }
        for (student in students) {
            val attId = existingByStudent[student.id]
            if (!attId.isNullOrBlank()) {
                pb.updateRecord("attendance", attId, JSONObject().put("status", AttendanceStatus.HADIR.name))
            } else {
                val createBody = JSONObject()
                    .put("userId", uid)
                    .put("schoolId", schoolId)
                    .put("studentId", student.id)
                    .put("studentName", student.name.take(100))
                    .put("dateKey", dateKey)
                    .put("status", AttendanceStatus.HADIR.name)
                pb.createRecord("attendance", createBody)
            }
            pb.updateRecord("students", student.id, JSONObject().put("attendanceToday", AttendanceStatus.HADIR.name))
        }
        refreshStudents(uid)
        refreshAttendance(uid, dateKey)
        refreshAttendanceHistory(uid)
    }

    // --- Grades ---

    suspend fun addGrade(
        student: Student,
        subject: String,
        assessmentTitle: String,
        score: Long,
        maxScore: Long = 100L,
        notes: String? = null
    ): Result<Unit> = runCatching {
        val uid = requireUserId()
        val cleanSubject = subject.trim().take(80)
        val cleanTitle = assessmentTitle.trim().take(100)
        require(cleanSubject.isNotEmpty() && cleanTitle.isNotEmpty()) {
            "Mata pelajaran dan judul penilaian wajib diisi."
        }
        require(score in 0L..100L && maxScore in 1L..100L) {
            "Nilai harus berada pada rentang 0 sampai 100."
        }
        val schoolId = requireSchoolId()
        val cleanNotes = notes?.trim()?.take(400)?.takeIf { it.isNotEmpty() }
        val payload = JSONObject()
            .put("userId", uid)
            .put("schoolId", schoolId)
            .put("studentId", student.id)
            .put("studentName", student.name.take(100))
            .put("subject", cleanSubject)
            .put("assessmentTitle", cleanTitle)
            .put("score", score)
            .put("maxScore", maxScore)
        if (cleanNotes != null) payload.put("notes", cleanNotes)

        pb.createRecord("grades", payload)
        refreshGrades(uid)
    }

    suspend fun deleteGrade(gradeId: String): Result<Unit> = runCatching {
        val uid = requireUserId()
        pb.deleteRecord("grades", gradeId)
        refreshGrades(uid)
    }

    // --- Savings ---

    suspend fun recordSavingsTransaction(
        student: Student,
        txType: SavingsTxType,
        amount: Long,
        note: String? = null
    ): Result<Unit> = runCatching {
        val uid = requireUserId()
        require(amount in 100L..100_000_000L) { "Nominal minimal Rp 100." }
        val delta = if (txType == SavingsTxType.DEPOSIT) amount else -amount
        val projected = student.savingsBalance + delta
        require(projected >= 0L) { "Saldo tabungan tidak mencukupi untuk penarikan ini." }

        val schoolId = requireSchoolId()
        val cleanNote = note?.trim()?.take(300)?.takeIf { it.isNotEmpty() }
        val payload = JSONObject()
            .put("userId", uid)
            .put("schoolId", schoolId)
            .put("studentId", student.id)
            .put("studentName", student.name.take(100))
            .put("txType", txType.name)
            .put("amount", amount)
        if (cleanNote != null) payload.put("note", cleanNote)

        val createdTx = pb.createRecord("savings", payload)
        try {
            pb.updateRecord("students", student.id, JSONObject().put("savingsBalance", projected))
        } catch (e: Exception) {
            runCatching { pb.deleteRecord("savings", createdTx.getString("id")) }
            throw e
        }
        refreshStudents(uid)
        refreshSavings(uid)
    }

    suspend fun deleteSavingsTransaction(
        tx: SavingsTransaction,
        currentStudentBalance: Long
    ): Result<Unit> = runCatching {
        val uid = requireUserId()
        val revertDelta = if (tx.txType == SavingsTxType.DEPOSIT.name) -tx.amount else tx.amount
        val latestStudent = _students.value.firstOrNull { it.id == tx.studentId }
        val baseBalance = latestStudent?.savingsBalance ?: currentStudentBalance
        val nextBalance = baseBalance + revertDelta
        require(nextBalance >= 0L) {
            "Saldo tabungan tidak mencukupi untuk membatalkan transaksi ini."
        }

        pb.deleteRecord("savings", tx.id)
        if (latestStudent != null) {
            pb.updateRecord("students", tx.studentId, JSONObject().put("savingsBalance", nextBalance))
        }
        refreshStudents(uid)
        refreshSavings(uid)
    }

    // --- Liaison Book (Buku Penghubung) ---

    suspend fun addLiaisonNote(
        studentId: String,
        studentName: String,
        category: LiaisonCategory,
        title: String,
        content: String,
        isPinned: Boolean = false,
        showPopup: Boolean = false,
        dueDateKey: String = "",
        checklistItems: List<String> = emptyList(),
        attachmentBytes: Pair<ByteArray, String>? = null
    ): Result<Unit> = runCatching {
        val uid = requireUserId()
        val cleanTitle = title.trim().take(120)
        val cleanContent = content.trim().take(1200)
        require(cleanTitle.isNotEmpty() && cleanContent.isNotEmpty()) {
            "Judul dan isi buku penghubung wajib diisi."
        }
        val schoolId = requireSchoolId()
        val schoolCode = currentSchoolCode()
        val checklistJson = LiaisonFeatureHelpers.encodeStringListJson(checklistItems)
        val payload = JSONObject()
            .put("userId", uid)
            .put("schoolId", schoolId)
            .put("schoolCode", schoolCode)
            .put("studentId", studentId)
            .put("studentName", studentName.take(100))
            .put("category", category.name)
            .put("title", cleanTitle)
            .put("content", cleanContent)
            .put("parentAck", false)
            .put("isPinned", isPinned)
            .put("showPopup", showPopup)
            .put("dueDateKey", dueDateKey.trim().take(20))
            .put("checklistJson", checklistJson)
            .put("replyCount", 0)
            .put("ackCount", 0)

        val created = pb.createRecord("liaison_notes", payload)
        val createdId = created.optString("id", "")
        if (createdId.isNotBlank() && attachmentBytes != null && attachmentBytes.first.isNotEmpty()) {
            runCatching {
                pb.uploadRecordFile(
                    collection = "liaison_notes",
                    id = createdId,
                    fieldName = "attachment",
                    fileName = attachmentBytes.second,
                    mimeType = "image/jpeg",
                    bytes = attachmentBytes.first
                )
            }
        }
        refreshLiaisonNotes(uid)
    }

    suspend fun toggleLiaisonAck(noteId: String, currentAck: Boolean): Result<Unit> = runCatching {
        val uid = requireUserId()
        pb.updateRecord("liaison_notes", noteId, JSONObject().put("parentAck", !currentAck))
        refreshLiaisonNotes(uid)
    }

    suspend fun toggleLiaisonPin(noteId: String, currentPinned: Boolean): Result<Unit> = runCatching {
        val uid = requireUserId()
        pb.updateRecord("liaison_notes", noteId, JSONObject().put("isPinned", !currentPinned))
        refreshLiaisonNotes(uid)
    }

    suspend fun toggleLiaisonPopup(noteId: String, currentPopup: Boolean): Result<Unit> = runCatching {
        val uid = requireUserId()
        pb.updateRecord("liaison_notes", noteId, JSONObject().put("showPopup", !currentPopup))
        refreshLiaisonNotes(uid)
    }

    suspend fun sendTeacherLiaisonReply(
        note: LiaisonNote,
        teacherName: String,
        message: String,
        attachmentBytes: Pair<ByteArray, String>? = null
    ): Result<Unit> = runCatching {
        val uid = requireUserId()
        val cleanMsg = message.trim().take(1200).ifBlank {
            if (attachmentBytes != null) "(Lampiran foto)" else ""
        }
        require(cleanMsg.isNotEmpty()) { "Isi balasan tidak boleh kosong." }
        val schoolId = currentSchoolId().ifBlank { note.schoolId }
        val safeAuthor = teacherName.trim().ifBlank { "Wali Kelas" }.take(100)

        val payload = JSONObject()
            .put("noteId", note.id)
            .put("userId", uid)
            .put("teacherUserId", note.userId.ifBlank { uid })
            .put("schoolId", schoolId)
            .put("studentId", note.studentId)
            .put("studentName", note.studentName.take(100))
            .put("senderRole", ChatSenderRole.TEACHER.name)
            .put("senderName", safeAuthor)
            .put("message", cleanMsg)

        val remoteCreate = runCatching {
            val created = pb.createRecord("liaison_replies", payload)
            val createdId = created.optString("id", "")
            if (createdId.isNotBlank() && attachmentBytes != null && attachmentBytes.first.isNotEmpty()) {
                val uploaded = pb.uploadRecordFile(
                    collection = "liaison_replies",
                    id = createdId,
                    fieldName = "attachment",
                    fileName = attachmentBytes.second,
                    mimeType = "image/jpeg",
                    bytes = attachmentBytes.first
                )
                uploaded.toLiaisonReply()
            } else {
                created.toLiaisonReply()
            }
        }

        remoteCreate.onFailure { err ->
            if (err is PocketBaseException && err.statusCode == 404) {
                val localReply = LiaisonReply(
                    id = "rep_${System.currentTimeMillis()}",
                    noteId = note.id,
                    userId = uid,
                    teacherUserId = note.userId.ifBlank { uid },
                    schoolId = schoolId,
                    studentId = note.studentId,
                    studentName = note.studentName,
                    senderRole = ChatSenderRole.TEACHER.name,
                    senderName = safeAuthor,
                    message = cleanMsg,
                    createdAt = System.currentTimeMillis(),
                    updatedAt = System.currentTimeMillis()
                )
                _liaisonRepliesByNote.value = LiaisonLocalEnhancementsStore.saveReply(pb.appContext, uid, localReply)
            } else {
                throw err
            }
        }

        val currentCount = _liaisonRepliesByNote.value[note.id]?.size ?: note.replyCount
        val nextCount = maxOf(currentCount + if (remoteCreate.isSuccess) 1 else 0, note.replyCount + 1)
        runCatching {
            pb.updateRecord(
                "liaison_notes",
                note.id,
                JSONObject()
                    .put("replyCount", nextCount)
                    .put("lastReplyPreview", cleanMsg.take(200))
                    .put("lastReplyAuthor", safeAuthor)
            )
        }
        refreshLiaisonNotes(uid)
        refreshLiaisonReplies(uid)
    }

    suspend fun updateLeaveLiaisonStatus(
        noteId: String,
        newTitle: String,
        approved: Boolean
    ): Result<Unit> = runCatching {
        val uid = requireUserId()
        pb.updateRecord(
            "liaison_notes",
            noteId,
            JSONObject()
                .put("title", newTitle.take(120))
                .put("parentAck", approved)
        )
        refreshLiaisonNotes(uid)
    }

    suspend fun deleteLiaisonNote(noteId: String): Result<Unit> = runCatching {
        val uid = requireUserId()
        pb.deleteRecord("liaison_notes", noteId)
        refreshLiaisonNotes(uid)
    }

    // --- School Calendar Notes ---

    suspend fun addCalendarNote(
        dateKey: String,
        category: CalendarNoteCategory,
        title: String,
        description: String?
    ): Result<Unit> = runCatching {
        val uid = requireUserId()
        require(Regex("^[0-9]{4}-[0-9]{2}-[0-9]{2}$").matches(dateKey)) {
            "Format tanggal tidak valid."
        }
        val cleanTitle = title.trim().take(120)
        require(cleanTitle.isNotEmpty()) { "Judul catatan kalender wajib diisi." }
        val cleanDesc = description?.trim()?.take(500)?.takeIf { it.isNotEmpty() }

        val schoolId = requireSchoolId()
        val payload = JSONObject()
            .put("userId", uid)
            .put("schoolId", schoolId)
            .put("dateKey", dateKey)
            .put("category", category.name)
            .put("title", cleanTitle)
            .put("done", false)
            .put("isOfficial", false)
        if (cleanDesc != null) payload.put("description", cleanDesc)

        pb.createRecord("calendar_notes", payload)
        refreshCalendarNotes(uid)
    }

    suspend fun toggleCalendarNoteDone(noteId: String, currentDone: Boolean): Result<Unit> = runCatching {
        val uid = requireUserId()
        pb.updateRecord("calendar_notes", noteId, JSONObject().put("done", !currentDone))
        refreshCalendarNotes(uid)
    }

    suspend fun deleteCalendarNote(noteId: String): Result<Unit> = runCatching {
        val uid = requireUserId()
        pb.deleteRecord("calendar_notes", noteId)
        refreshCalendarNotes(uid)
    }

    // --- Real-Time Academic Chat ---

    suspend fun ensureChatThreadForStudent(student: Student): Result<String> = runCatching {
        val uid = requireUserId()
        val existingRes = pb.listRecords(
            collection = "chat_threads",
            filter = "userId='${escapeFilter(uid)}' && studentId='${escapeFilter(student.id)}'",
            perPage = 1
        )
        val existingObj = existingRes.optJSONArray("items")?.optJSONObject(0)
        val threadId = if (existingObj != null) {
            existingObj.getString("id")
        } else {
            val schoolId = requireSchoolId()
            val payload = JSONObject()
                .put("userId", uid)
                .put("schoolId", schoolId)
                .put("studentId", student.id)
                .put("studentName", student.name.take(100))
                .put("parentName", student.parentName.take(100))
                .put("lastMessage", "Mulai percakapan akademik.")
                .put("unreadCount", 0)
            pb.createRecord("chat_threads", payload).getString("id")
        }
        refreshChatThreads(uid)
        refreshChatMessages(threadId)
        threadId
    }

    suspend fun markThreadRead(threadId: String): Result<Unit> = runCatching {
        val uid = requireUserId()
        pb.updateRecord("chat_threads", threadId, JSONObject().put("unreadCount", 0))
        refreshChatThreads(uid)
        refreshChatMessages(threadId)
    }

    suspend fun sendChatMessage(
        threadId: String,
        senderRole: ChatSenderRole,
        senderName: String,
        text: String
    ): Result<Unit> = runCatching {
        val uid = requireUserId()
        val cleanText = text.trim().take(1200)
        require(cleanText.isNotEmpty()) { "Pesan tidak boleh kosong." }
        val schoolId = requireSchoolId()

        val payload = JSONObject()
            .put("userId", uid)
            .put("schoolId", schoolId)
            .put("threadId", threadId)
            .put("senderRole", senderRole.name)
            .put("senderName", senderName.trim().ifBlank { "Guru" }.take(100))
            .put("text", cleanText)

        pb.createRecord("chat_messages", payload)

        val currentUnread = _chatThreads.value.firstOrNull { it.id == threadId }?.unreadCount ?: 0L
        val nextUnread = if (senderRole == ChatSenderRole.PARENT) currentUnread + 1L else 0L
        pb.updateRecord(
            "chat_threads",
            threadId,
            JSONObject()
                .put("lastMessage", cleanText.take(500))
                .put("unreadCount", nextUnread)
        )
        refreshChatMessages(threadId)
        refreshChatThreads(uid)
    }

    // --- Initial Class Setup Helper (Populates realistic starter class into PocketBase) ---

    suspend fun populateStarterClass(teacherName: String, className: String, todayDateKey: String): Result<Unit> = runCatching {
        val uid = requireUserId()
        val existing = pb.listRecords(
            collection = "students",
            filter = "userId='${escapeFilter(uid)}'",
            perPage = 1
        ).optJSONArray("items")
        if (existing != null && existing.length() > 0) return@runCatching

        data class Starter(
            val name: String,
            val nis: String,
            val parent: String,
            val status: AttendanceStatus,
            val savings: Long,
            val subject: String,
            val assessment: String,
            val score: Long,
            val lastChat: String
        )

        val starters = listOf(
            Starter("Alya Putri Rahmawati", "2026001", "Ibu Dewi Rahma", AttendanceStatus.HADIR, 325000L, "Matematika", "UH 1 Pecahan", 92L, "Terima kasih informasinya Bu Guru."),
            Starter("Budi Santoso", "2026002", "Ibu Sari Wulandari", AttendanceStatus.HADIR, 185000L, "IPA", "Praktikum Fotosintesis", 88L, "Baik Bu, nanti sore saya cek PR Budi."),
            Starter("Citra Lestari", "2026003", "Bapak Hendra Wijaya", AttendanceStatus.IZIN, 410000L, "B. Indonesia", "Menulis Cerita Pendek", 95L, "Mohon izin Citra ada agenda keluarga hari ini."),
            Starter("Dimas Pratama", "2026004", "Ibu Rina Kusuma", AttendanceStatus.HADIR, 140000L, "Matematika", "UH 1 Pecahan", 72L, "Apakah Dimas perlu latihan tambahan pecahan Bu?"),
            Starter("Farah Nabila Azzahra", "2026005", "Bapak Agus Salim", AttendanceStatus.SAKIT, 275000L, "Pancasila", "Proyek Gotong Royong", 90L, "Farah masih demam ringan, mohon doanya Bu.")
        )

        val safeTeacher = teacherName.trim().ifBlank { "Guru Pengajar" }.take(100)
        val safeClass = className.trim().ifBlank { "Kelas 5A" }.take(50)
        val schoolId = requireSchoolId()
        val schoolCode = currentSchoolCode()
        var dimasStudentId = ""

        for (s in starters) {
            val stPayload = JSONObject()
                .put("userId", uid)
                .put("schoolId", schoolId)
                .put("schoolCode", schoolCode)
                .put("name", s.name)
                .put("nis", s.nis)
                .put("className", safeClass)
                .put("parentName", s.parent)
                .put("attendanceToday", s.status.name)
                .put("savingsBalance", s.savings)
            val createdSt = pb.createRecord("students", stPayload)
            val stId = createdSt.getString("id")
            if (s.nis == "2026004") dimasStudentId = stId

            val attPayload = JSONObject()
                .put("userId", uid)
                .put("schoolId", schoolId)
                .put("studentId", stId)
                .put("studentName", s.name)
                .put("dateKey", todayDateKey)
                .put("status", s.status.name)
            pb.createRecord("attendance", attPayload)

            val gradePayload = JSONObject()
                .put("userId", uid)
                .put("schoolId", schoolId)
                .put("studentId", stId)
                .put("studentName", s.name)
                .put("subject", s.subject)
                .put("assessmentTitle", s.assessment)
                .put("score", s.score)
                .put("maxScore", 100L)
            pb.createRecord("grades", gradePayload)

            val savPayload = JSONObject()
                .put("userId", uid)
                .put("schoolId", schoolId)
                .put("studentId", stId)
                .put("studentName", s.name)
                .put("txType", SavingsTxType.DEPOSIT.name)
                .put("amount", 25000L)
                .put("note", "Setoran tabungan mingguan")
            pb.createRecord("savings", savPayload)

            val thrPayload = JSONObject()
                .put("userId", uid)
                .put("schoolId", schoolId)
                .put("studentId", stId)
                .put("studentName", s.name)
                .put("parentName", s.parent)
                .put("lastMessage", s.lastChat)
                .put("unreadCount", if (s.nis == "2026004" || s.nis == "2026003") 1L else 0L)
            val createdThr = pb.createRecord("chat_threads", thrPayload)
            val threadId = createdThr.getString("id")

            val msgPayload = JSONObject()
                .put("userId", uid)
                .put("schoolId", schoolId)
                .put("threadId", threadId)
                .put("senderRole", ChatSenderRole.TEACHER.name)
                .put("senderName", safeTeacher)
                .put("text", "Selamat pagi ${s.parent}, berikut pembaruan aktivitas belajar ${s.name} hari ini.")
            pb.createRecord("chat_messages", msgPayload)
        }

        val note1 = JSONObject()
            .put("userId", uid)
            .put("schoolId", schoolId)
            .put("studentId", "all_class")
            .put("studentName", "Semua Siswa ($safeClass)")
            .put("category", LiaisonCategory.TUGAS.name)
            .put("title", "PR Matematika Halaman 42")
            .put("content", "Mohon pendampingan orang tua untuk latihan soal pecahan nomor 1-5, dikumpulkan besok pagi.")
            .put("parentAck", true)
        pb.createRecord("liaison_notes", note1)

        if (dimasStudentId.isNotBlank()) {
            val note2 = JSONObject()
                .put("userId", uid)
                .put("schoolId", schoolId)
                .put("studentId", dimasStudentId)
                .put("studentName", "Dimas Pratama")
                .put("category", LiaisonCategory.PERHATIAN.name)
                .put("title", "Pendampingan Materi Pecahan")
                .put("content", "Dimas sangat aktif bertanya di kelas, namun perlu latihan tambahan pada penyederhanaan pecahan.")
                .put("parentAck", false)
            pb.createRecord("liaison_notes", note2)
        }

        val calNote = JSONObject()
            .put("userId", uid)
            .put("schoolId", schoolId)
            .put("dateKey", todayDateKey)
            .put("category", CalendarNoteCategory.AGENDA.name)
            .put("title", "Evaluasi Belajar Mingguan $safeClass")
            .put("description", "Cek buku penghubung dan progres latihan siswa sebelum pulang.")
            .put("done", false)
        pb.createRecord("calendar_notes", calNote)

        syncAll(uid, todayDateKey)
    }

    // --- JSON Mapping Helpers ---

    private fun JSONObject.toTeacherProfile(): TeacherProfile = TeacherProfile(
        id = optString("id"),
        userId = optString("userId"),
        schoolId = optString("schoolId"),
        schoolCode = optString("schoolCode", "SDN-NUSANTARA-01"),
        role = optString("role", "teacher"),
        displayName = optString("displayName"),
        schoolName = optString("schoolName", "SDN Nusantara 01"),
        className = optString("className", "Kelas 5A"),
        email = optString("email").takeIf { it.isNotBlank() },
        linkedStudentId = optString("linkedStudentId"),
        createdBy = optString("createdBy"),
        active = optBoolean("active", true),
        mustChangePassword = optBoolean("mustChangePassword", false),
        createdAt = parseTimestampMillis(optString("created")),
        updatedAt = parseTimestampMillis(optString("updated"))
    )

    private fun JSONObject.toStudent(): Student = Student(
        id = optString("id"),
        userId = optString("userId"),
        schoolId = optString("schoolId"),
        schoolCode = optString("schoolCode"),
        name = optString("name"),
        nis = optString("nis"),
        className = optString("className"),
        parentName = optString("parentName"),
        parentUserId = optString("parentUserId"),
        attendanceToday = optString("attendanceToday", AttendanceStatus.BELUM.name),
        savingsBalance = optLong("savingsBalance", 0L),
        jenjang = optString("jenjang"),
        gender = optString("gender"),
        nik = optString("nik"),
        noKk = optString("noKk"),
        nisn = optString("nisn"),
        birthPlace = optString("birthPlace"),
        birthDate = optString("birthDate"),
        motherName = optString("motherName"),
        address = optString("address"),
        district = optString("district"),
        photo = optString("photo"),
        createdAt = parseTimestampMillis(optString("created")),
        updatedAt = parseTimestampMillis(optString("updated"))
    )

    private fun JSONObject.toGradeRecord(): GradeRecord = GradeRecord(
        id = optString("id"),
        userId = optString("userId"),
        studentId = optString("studentId"),
        studentName = optString("studentName"),
        subject = optString("subject"),
        assessmentTitle = optString("assessmentTitle"),
        score = optLong("score", 0L),
        maxScore = optLong("maxScore", 100L),
        notes = optString("notes").takeIf { it.isNotBlank() },
        createdAt = parseTimestampMillis(optString("created")),
        updatedAt = parseTimestampMillis(optString("updated"))
    )

    private fun JSONObject.toAttendanceRecord(): AttendanceRecord = AttendanceRecord(
        id = optString("id"),
        userId = optString("userId"),
        studentId = optString("studentId"),
        studentName = optString("studentName"),
        dateKey = optString("dateKey"),
        status = optString("status", AttendanceStatus.HADIR.name),
        note = optString("note").takeIf { it.isNotBlank() },
        createdAt = parseTimestampMillis(optString("created")),
        updatedAt = parseTimestampMillis(optString("updated"))
    )

    private fun JSONObject.toSavingsTransaction(): SavingsTransaction = SavingsTransaction(
        id = optString("id"),
        userId = optString("userId"),
        studentId = optString("studentId"),
        studentName = optString("studentName"),
        txType = optString("txType", SavingsTxType.DEPOSIT.name),
        amount = optLong("amount", 0L),
        note = optString("note").takeIf { it.isNotBlank() },
        createdAt = parseTimestampMillis(optString("created")),
        updatedAt = parseTimestampMillis(optString("updated"))
    )

    private fun JSONObject.toLiaisonNote(): LiaisonNote {
        val id = optString("id")
        val att = optString("attachment").trim()
        val attUrl = if (id.isNotBlank() && att.isNotBlank()) {
            pb.buildFileUrl("liaison_notes", id, att)
        } else ""
        return LiaisonNote(
            id = id,
            userId = optString("userId"),
            studentId = optString("studentId"),
            studentName = optString("studentName"),
            category = optString("category", LiaisonCategory.UMUM.name),
            title = optString("title"),
            content = optString("content"),
            parentAck = optBoolean("parentAck", false),
            createdAt = parseTimestampMillis(optString("created")),
            updatedAt = parseTimestampMillis(optString("updated")),
            schoolId = optString("schoolId"),
            schoolCode = optString("schoolCode"),
            isPinned = optBoolean("isPinned", false),
            showPopup = optBoolean("showPopup", false),
            dueDateKey = optString("dueDateKey"),
            checklistItems = LiaisonFeatureHelpers.decodeStringListJson(optString("checklistJson")),
            attachment = att,
            attachmentUrl = attUrl,
            replyCount = optInt("replyCount", 0),
            lastReplyPreview = optString("lastReplyPreview"),
            lastReplyAuthor = optString("lastReplyAuthor"),
            ackCount = optInt("ackCount", 0)
        )
    }

    private fun JSONObject.toLiaisonReply(): LiaisonReply {
        val id = optString("id")
        val att = optString("attachment").trim()
        val attUrl = if (id.isNotBlank() && att.isNotBlank()) {
            pb.buildFileUrl("liaison_replies", id, att)
        } else ""
        return LiaisonReply(
            id = id,
            noteId = optString("noteId"),
            userId = optString("userId"),
            teacherUserId = optString("teacherUserId"),
            schoolId = optString("schoolId"),
            studentId = optString("studentId"),
            studentName = optString("studentName"),
            senderRole = optString("senderRole", ChatSenderRole.PARENT.name),
            senderName = optString("senderName"),
            message = optString("message"),
            attachment = att,
            attachmentUrl = attUrl,
            createdAt = parseTimestampMillis(optString("created")),
            updatedAt = parseTimestampMillis(optString("updated"))
        )
    }

    private fun JSONObject.toLiaisonAckRecord(): LiaisonAckRecord = LiaisonAckRecord(
        id = optString("id"),
        noteId = optString("noteId"),
        schoolId = optString("schoolId"),
        teacherUserId = optString("teacherUserId"),
        studentId = optString("studentId"),
        studentName = optString("studentName"),
        parentUserId = optString("parentUserId"),
        parentName = optString("parentName"),
        acknowledged = optBoolean("acknowledged", false),
        checkedItems = LiaisonFeatureHelpers.decodeStringListJson(optString("checkedItemsJson")),
        quickResponse = optString("quickResponse"),
        createdAt = parseTimestampMillis(optString("created")),
        updatedAt = parseTimestampMillis(optString("updated"))
    )

    private fun JSONObject.toCalendarNote(): CalendarNote = CalendarNote(
        id = optString("id"),
        userId = optString("userId"),
        schoolId = optString("schoolId"),
        dateKey = optString("dateKey"),
        category = optString("category", CalendarNoteCategory.AGENDA.name),
        title = optString("title"),
        description = optString("description").takeIf { it.isNotBlank() },
        done = optBoolean("done", false),
        isOfficial = optBoolean("isOfficial", false),
        createdAt = parseTimestampMillis(optString("created")),
        updatedAt = parseTimestampMillis(optString("updated"))
    )

    private fun JSONObject.toChatThread(): ChatThread = ChatThread(
        id = optString("id"),
        userId = optString("userId"),
        studentId = optString("studentId"),
        studentName = optString("studentName"),
        parentName = optString("parentName"),
        lastMessage = optString("lastMessage"),
        unreadCount = optLong("unreadCount", 0L),
        createdAt = parseTimestampMillis(optString("created")),
        updatedAt = parseTimestampMillis(optString("updated"))
    )

    private fun JSONObject.toChatMessage(): ChatMessage = ChatMessage(
        id = optString("id"),
        userId = optString("userId"),
        threadId = optString("threadId"),
        senderRole = optString("senderRole", ChatSenderRole.TEACHER.name),
        senderName = optString("senderName"),
        text = optString("text"),
        createdAt = parseTimestampMillis(optString("created")),
        updatedAt = parseTimestampMillis(optString("updated"))
    )

    private fun JSONObject.toSchoolSubject(): SchoolSubject = SchoolSubject(
        id = optString("id"),
        schoolId = optString("schoolId"),
        schoolCode = optString("schoolCode"),
        name = optString("name"),
        code = optString("code"),
        kkm = optInt("kkm", 75).coerceIn(0, 100),
        sortOrder = optInt("sortOrder", 0),
        active = optBoolean("active", true),
        createdAt = parseTimestampMillis(optString("created")),
        updatedAt = parseTimestampMillis(optString("updated"))
    )

    suspend fun refreshAttendanceRules(uid: String) {
        val sid = currentSchoolId()
        val scode = currentSchoolCode()
        runCatching {
            val res = pb.listRecords(
                collection = "attendance_rules",
                filter = if (sid.isNotBlank()) {
                    "schoolId='${escapeFilter(sid)}' && userId='${escapeFilter(uid)}'"
                } else {
                    "userId='${escapeFilter(uid)}'"
                },
                perPage = 1
            )
            var item = res.optJSONArray("items")?.optJSONObject(0)
            if (item == null && sid.isNotBlank()) {
                val schoolDefaultRes = pb.listRecords(
                    collection = "attendance_rules",
                    filter = "schoolId='${escapeFilter(sid)}'",
                    perPage = 1
                )
                item = schoolDefaultRes.optJSONArray("items")?.optJSONObject(0)
            }
            item?.toAttendanceRulesConfig()
        }.onSuccess { parsed ->
            if (parsed != null) {
                AttendanceRulesStore.save(pb.appContext, scode, uid, parsed)
                _attendanceRules.value = parsed
            }
        }.onFailure { err ->
            Log.d(TAG, "refreshAttendanceRules skipped: ${err.message}")
        }
    }

    suspend fun saveAttendanceRules(
        uid: String,
        schoolCode: String,
        config: AttendanceRulesConfig
    ): Result<Boolean> = runCatching {
        val cleanCode = schoolCode.ifBlank { currentSchoolCode() }.ifBlank { "SDN-NUSANTARA-01" }
        AttendanceRulesStore.save(pb.appContext, cleanCode, uid, config)
        _attendanceRules.value = config

        val sid = requireSchoolId()
        val weekdaysCsv = config.activeWeekdays.sorted().joinToString(",")
        val payload = JSONObject()
            .put("userId", uid)
            .put("schoolId", sid)
            .put("schoolCode", cleanCode)
            .put("entryCutoffHour", config.entryCutoffHour.coerceIn(4, 12))
            .put("entryCutoffMinute", config.entryCutoffMinute.coerceIn(0, 59))
            .put("graceMinutes", config.graceMinutes.coerceIn(0, 120))
            .put("activeWeekdaysCsv", weekdaysCsv)
            .put("excludeNationalHolidays", config.excludeNationalHolidays)
            .put("excludeSchoolHolidays", config.excludeSchoolHolidays)
            .put("autoDailySessionEnabled", config.autoDailySessionEnabled)

        val existing = pb.listRecords(
            collection = "attendance_rules",
            filter = "schoolId='${escapeFilter(sid)}' && userId='${escapeFilter(uid)}'",
            perPage = 1
        )
        val existingId = existing.optJSONArray("items")?.optJSONObject(0)?.optString("id", "").orEmpty()
        if (existingId.isNotBlank()) {
            pb.updateRecord("attendance_rules", existingId, payload)
        } else {
            pb.createRecord("attendance_rules", payload)
        }
        true
    }

    private fun JSONObject.toAttendanceRulesConfig(): AttendanceRulesConfig {
        val rawCsv = optString("activeWeekdaysCsv", "1,2,3,4,5")
        val weekdays = rawCsv.split(',')
            .mapNotNull { it.trim().toIntOrNull() }
            .filter { it in 1..7 }
            .toSet()
            .ifEmpty { setOf(1, 2, 3, 4, 5) }
        return AttendanceRulesConfig(
            entryCutoffHour = optInt("entryCutoffHour", 7).coerceIn(5, 11),
            entryCutoffMinute = optInt("entryCutoffMinute", 15).coerceIn(0, 59),
            graceMinutes = optInt("graceMinutes", 5).coerceIn(0, 60),
            activeWeekdays = weekdays,
            excludeNationalHolidays = optBoolean("excludeNationalHolidays", true),
            excludeSchoolHolidays = optBoolean("excludeSchoolHolidays", true),
            autoDailySessionEnabled = optBoolean("autoDailySessionEnabled", true)
        )
    }

    companion object {
        private const val TAG = "PortalRepository"
    }
}
