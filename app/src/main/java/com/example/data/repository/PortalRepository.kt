package com.example.data.repository

import android.util.Log
import com.example.data.attendance.AttendanceRulesStore
import com.example.data.attendance.PickupLocalStore
import com.example.data.billing.BillingFeatureHelpers
import com.example.data.billing.BillingLocalStore
import com.example.data.export.SchoolLetterheadStore
import com.example.data.export.SchoolSubjectsStore
import com.example.data.liaison.LiaisonFeatureHelpers
import com.example.data.liaison.LiaisonLocalEnhancementsStore
import com.example.data.model.AttendanceRecord
import com.example.data.model.AttendanceRulesConfig
import com.example.data.model.AttendanceStatus
import com.example.data.model.BillingCategory
import com.example.data.model.BillingInvoice
import com.example.data.model.BillingPayment
import com.example.data.model.BillingPaymentMethod
import com.example.data.model.BillingPaymentStatus
import com.example.data.model.BillingStatus
import com.example.data.model.BillingTariffPreset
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
import com.example.data.model.PickupCall
import com.example.data.model.PickupPresetType
import com.example.data.model.PickupResponse
import com.example.data.model.PickupResponseStatus
import com.example.data.model.PortalRole
import com.example.data.model.SavingsTransaction
import com.example.data.model.SavingsTxType
import com.example.data.model.SchoolBillingConfig
import com.example.data.model.SchoolInfoBanner
import com.example.data.model.SchoolSubject
import com.example.data.model.SchoolTenant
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
    private val _billingConfig = MutableStateFlow(
        SchoolBillingConfig(tariffs = BillingFeatureHelpers.DEFAULT_TARIFF_PRESETS)
    )
    private val _billingInvoices = MutableStateFlow<List<BillingInvoice>>(emptyList())
    private val _billingPayments = MutableStateFlow<List<BillingPayment>>(emptyList())
    private val _pickupCalls = MutableStateFlow<List<PickupCall>>(emptyList())
    private val _pickupResponses = MutableStateFlow<List<PickupResponse>>(emptyList())
    private val _schoolTenant = MutableStateFlow<SchoolTenant?>(null)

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

    fun observeBillingConfig(): Flow<SchoolBillingConfig> = _billingConfig

    fun observeBillingInvoices(@Suppress("UNUSED_PARAMETER") uid: String): Flow<List<BillingInvoice>> = _billingInvoices

    fun observeBillingPayments(@Suppress("UNUSED_PARAMETER") uid: String): Flow<List<BillingPayment>> = _billingPayments

    fun observePickupCalls(@Suppress("UNUSED_PARAMETER") uid: String): Flow<List<PickupCall>> = _pickupCalls

    fun observePickupResponses(@Suppress("UNUSED_PARAMETER") uid: String): Flow<List<PickupResponse>> = _pickupResponses

    fun observeSchoolTenant(): Flow<SchoolTenant?> = _schoolTenant

    // --- Initial Sync & PocketBase Realtime Loop ---

    suspend fun syncAll(uid: String, todayDateKey: String) {
        refreshProfile(uid)
        refreshSchoolTenant()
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
        refreshBillingConfig(uid)
        refreshBillingInvoices(uid)
        refreshBillingPayments(uid)
        refreshPickupCalls(uid)
        refreshPickupResponses(uid)
    }

    suspend fun startRealtimeSync(
        uid: String,
        todayDateKey: String,
        activeThreadIdProvider: () -> String?
    ) {
        val collections = listOf(
            "schools",
            "teacher_profiles",
            "school_subjects",
            "attendance_rules",
            "pickup_calls",
            "pickup_responses",
            "students",
            "grades",
            "attendance",
            "savings",
            "school_billing_configs",
            "billing_invoices",
            "billing_payments",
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
                    "schools" -> refreshSchoolTenant()
                    "teacher_profiles" -> {
                        refreshProfile(uid)
                        refreshSchoolTenant()
                    }
                    "school_subjects" -> refreshSchoolSubjects()
                    "attendance_rules" -> refreshAttendanceRules(uid)
                    "pickup_calls" -> {
                        refreshPickupCalls(uid)
                        refreshPickupResponses(uid)
                    }
                    "pickup_responses" -> refreshPickupResponses(uid)
                    "students" -> refreshStudents(uid)
                    "grades" -> refreshGrades(uid)
                    "attendance" -> {
                        refreshAttendance(uid, todayDateKey)
                        refreshAttendanceHistory(uid)
                    }
                    "savings" -> refreshSavings(uid)
                    "school_billing_configs" -> refreshBillingConfig(uid)
                    "billing_invoices" -> refreshBillingInvoices(uid)
                    "billing_payments" -> refreshBillingPayments(uid)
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

    suspend fun refreshSchoolTenant() {
        val sid = currentSchoolId()
        val scode = currentSchoolCode()
        val fallback = SchoolTenant(
            id = sid,
            schoolCode = scode.ifBlank { "SDN-NUSANTARA-01" },
            name = _profile.value?.schoolName?.ifBlank { null }
                ?: pb.session.value?.schoolName?.ifBlank { null }
                ?: "SDN Nusantara 01"
        )
        if (sid.isBlank() && scode.isBlank()) {
            _schoolTenant.value = SchoolLetterheadStore.mergeWithLocal(pb.appContext, fallback)
            return
        }
        val filter = if (sid.isNotBlank()) {
            "id='${escapeFilter(sid)}'"
        } else {
            "schoolCode='${escapeFilter(scode)}'"
        }
        runCatching {
            val res = pb.listRecords("schools", filter = filter, perPage = 1)
            res.optJSONArray("items")?.optJSONObject(0)?.toSchoolTenant()
        }.onSuccess { remote ->
            val resolved = remote ?: fallback
            _schoolTenant.value = SchoolLetterheadStore.mergeWithLocal(pb.appContext, resolved)
        }.onFailure { err ->
            Log.w(TAG, "refreshSchoolTenant fallback local: ${err.message}")
            _schoolTenant.value = SchoolLetterheadStore.mergeWithLocal(pb.appContext, _schoolTenant.value ?: fallback)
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
            .put("dismissalHour", config.dismissalHour.coerceIn(9, 17))
            .put("dismissalMinute", config.dismissalMinute.coerceIn(0, 59))
            .put("autoPickupReminderEnabled", config.autoPickupReminderEnabled)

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
            autoDailySessionEnabled = optBoolean("autoDailySessionEnabled", true),
            dismissalHour = optInt("dismissalHour", 11).coerceIn(9, 17),
            dismissalMinute = optInt("dismissalMinute", 30).coerceIn(0, 59),
            autoPickupReminderEnabled = optBoolean("autoPickupReminderEnabled", false)
        )
    }

    // =========================================================================
    // BILLING / TAGIHAN & SPP
    // =========================================================================

    suspend fun refreshBillingConfig(uid: String) {
        val sid = currentSchoolId()
        val cacheKey = sid.ifBlank { uid }
        runCatching {
            val filter = if (sid.isNotBlank()) "schoolId='${escapeFilter(sid)}'" else "userId='${escapeFilter(uid)}'"
            val res = pb.listRecords(
                collection = "school_billing_configs",
                filter = filter,
                perPage = 1
            )
            res.optJSONArray("items")?.optJSONObject(0)?.toSchoolBillingConfig()
        }.onSuccess { remote ->
            if (remote != null) {
                BillingLocalStore.saveConfig(pb.appContext, cacheKey, remote)
                _billingConfig.value = remote
            } else {
                BillingLocalStore.loadConfig(pb.appContext, cacheKey)?.let {
                    _billingConfig.value = it
                }
            }
        }.onFailure { err ->
            Log.d(TAG, "refreshBillingConfig fallback local: ${err.message}")
            BillingLocalStore.loadConfig(pb.appContext, cacheKey)?.let {
                _billingConfig.value = it
            }
        }
    }

    suspend fun refreshBillingInvoices(uid: String) {
        val sid = currentSchoolId()
        val cacheKey = sid.ifBlank { uid }
        val safeUid = escapeFilter(uid)
        runCatching {
            pb.listAllRecords(
                collection = "billing_invoices",
                filter = withSchoolScope("userId='$safeUid'"),
                sort = "-created"
            ).map { it.toBillingInvoice() }
        }.onSuccess { remoteList ->
            val localOnly = BillingLocalStore.loadInvoices(pb.appContext, cacheKey)
                .filter { it.id.startsWith("local_binv_") }
            val merged = (remoteList + localOnly).distinctBy { it.id }
            BillingLocalStore.saveInvoices(pb.appContext, cacheKey, merged)
            _billingInvoices.value = merged
        }.onFailure { err ->
            Log.d(TAG, "refreshBillingInvoices fallback local: ${err.message}")
            _billingInvoices.value = BillingLocalStore.loadInvoices(pb.appContext, cacheKey)
        }
    }

    suspend fun refreshBillingPayments(uid: String) {
        val sid = currentSchoolId()
        val cacheKey = sid.ifBlank { uid }
        val safeUid = escapeFilter(uid)
        runCatching {
            pb.listAllRecords(
                collection = "billing_payments",
                filter = withSchoolScope("teacherUserId='$safeUid' || userId='$safeUid'"),
                sort = "-created"
            ).map { it.toBillingPayment() }
        }.onSuccess { remoteList ->
            val localOnly = BillingLocalStore.loadPayments(pb.appContext, cacheKey)
                .filter { it.id.startsWith("local_bpay_") }
            val merged = (remoteList + localOnly).distinctBy { it.id }
            BillingLocalStore.savePayments(pb.appContext, cacheKey, merged)
            _billingPayments.value = merged
        }.onFailure { err ->
            Log.d(TAG, "refreshBillingPayments fallback local: ${err.message}")
            _billingPayments.value = BillingLocalStore.loadPayments(pb.appContext, cacheKey)
        }
    }

    suspend fun saveBillingConfig(
        bankName: String,
        accountNumber: String,
        accountHolder: String,
        defaultSppAmount: Long,
        tariffs: List<BillingTariffPreset>,
        reminderTemplate: String,
        qrisBytes: Pair<ByteArray, String>? = null
    ): Result<SchoolBillingConfig> = runCatching {
        val uid = requireUserId()
        val sid = requireSchoolId()
        val scode = currentSchoolCode()
        val payload = JSONObject()
            .put("userId", uid)
            .put("schoolId", sid)
            .put("schoolCode", scode)
            .put("bankName", bankName.trim().take(80))
            .put("accountNumber", accountNumber.trim().take(60))
            .put("accountHolder", accountHolder.trim().take(120))
            .put("defaultSppAmount", defaultSppAmount.coerceIn(0L, 100_000_000L))
            .put("tariffsJson", BillingFeatureHelpers.encodeTariffsJson(tariffs))
            .put("reminderTemplate", reminderTemplate.trim().take(1000))

        val remote = runCatching {
            val existingId = _billingConfig.value.id.takeIf { it.isNotBlank() && !it.startsWith("local_") }
                ?: pb.listRecords(
                    collection = "school_billing_configs",
                    filter = "schoolId='${escapeFilter(sid)}'",
                    perPage = 1
                ).optJSONArray("items")?.optJSONObject(0)?.optString("id", "")?.takeIf { it.isNotBlank() }

            var savedObj = if (existingId != null) {
                pb.updateRecord("school_billing_configs", existingId, payload)
            } else {
                pb.createRecord("school_billing_configs", payload)
            }
            val recId = savedObj.optString("id", "")
            if (recId.isNotBlank() && qrisBytes != null && qrisBytes.first.isNotEmpty()) {
                savedObj = pb.uploadRecordFile(
                    collection = "school_billing_configs",
                    id = recId,
                    fieldName = "qrisImage",
                    fileName = qrisBytes.second,
                    mimeType = "image/jpeg",
                    bytes = qrisBytes.first
                )
            }
            savedObj.toSchoolBillingConfig()
        }

        val finalConfig = remote.fold(
            onSuccess = { it },
            onFailure = { err ->
                if (err is PocketBaseException && err.statusCode == 404) {
                    _billingConfig.value.copy(
                        id = _billingConfig.value.id.ifBlank { "local_bcfg_${System.currentTimeMillis()}" },
                        userId = uid,
                        schoolId = sid,
                        schoolCode = scode,
                        bankName = bankName.trim(),
                        accountNumber = accountNumber.trim(),
                        accountHolder = accountHolder.trim(),
                        defaultSppAmount = defaultSppAmount.coerceAtLeast(0L),
                        tariffs = tariffs,
                        reminderTemplate = reminderTemplate.trim()
                    )
                } else {
                    throw err
                }
            }
        )
        BillingLocalStore.saveConfig(pb.appContext, sid.ifBlank { uid }, finalConfig)
        _billingConfig.value = finalConfig
        finalConfig
    }

    suspend fun createBillingInvoicesBatch(
        targetStudents: List<Student>,
        category: BillingCategory,
        title: String,
        periodKey: String,
        dueDateKey: String,
        amount: Long,
        discountByStudentId: Map<String, Pair<Long, String>> = emptyMap(),
        allowInstallment: Boolean = false,
        notes: String = "",
        skipExistingSamePeriodSpp: Boolean = false
    ): Result<Int> = runCatching {
        val uid = requireUserId()
        val sid = requireSchoolId()
        val scode = currentSchoolCode()
        val cleanTitle = title.trim().take(180)
        require(cleanTitle.isNotEmpty()) { "Nama tagihan wajib diisi." }
        require(amount in 0L..100_000_000L) { "Nominal tagihan tidak valid." }
        require(targetStudents.isNotEmpty()) { "Pilih minimal 1 siswa." }

        val existingInvoices = _billingInvoices.value
        val newLocalItems = mutableListOf<BillingInvoice>()
        var createdCount = 0

        for (st in targetStudents) {
            if (skipExistingSamePeriodSpp && category == BillingCategory.SPP && periodKey.isNotBlank()) {
                val alreadyExists = existingInvoices.any {
                    it.studentId == st.id &&
                        it.category == BillingCategory.SPP.name &&
                        it.periodKey.equals(periodKey.trim(), ignoreCase = true)
                }
                if (alreadyExists) continue
            }

            val discPair = discountByStudentId[st.id]
            val discAmount = (discPair?.first ?: 0L).coerceIn(0L, amount)
            val discReason = discPair?.second?.trim().orEmpty().take(120)
            val net = (amount - discAmount).coerceAtLeast(0L)
            val initStatus = if (net == 0L) BillingStatus.EXEMPT.name else BillingStatus.UNPAID.name

            val payload = JSONObject()
                .put("userId", uid)
                .put("schoolId", sid)
                .put("schoolCode", scode)
                .put("studentId", st.id)
                .put("studentName", st.name.take(100))
                .put("category", category.name)
                .put("title", cleanTitle)
                .put("periodKey", periodKey.trim().take(40))
                .put("dueDateKey", dueDateKey.trim().take(20))
                .put("amount", amount)
                .put("discountAmount", discAmount)
                .put("discountReason", discReason)
                .put("paidAmount", 0L)
                .put("allowInstallment", allowInstallment)
                .put("status", initStatus)
                .put("notes", notes.trim().take(600))

            val remoteRes = runCatching { pb.createRecord("billing_invoices", payload).toBillingInvoice() }
            remoteRes.onSuccess {
                createdCount++
            }.onFailure { err ->
                if (err is PocketBaseException && err.statusCode == 404) {
                    newLocalItems.add(
                        BillingInvoice(
                            id = "local_binv_${System.currentTimeMillis()}_$createdCount",
                            userId = uid,
                            schoolId = sid,
                            schoolCode = scode,
                            studentId = st.id,
                            studentName = st.name,
                            category = category.name,
                            title = cleanTitle,
                            periodKey = periodKey.trim(),
                            dueDateKey = dueDateKey.trim(),
                            amount = amount,
                            discountAmount = discAmount,
                            discountReason = discReason,
                            paidAmount = 0L,
                            allowInstallment = allowInstallment,
                            status = initStatus,
                            notes = notes.trim(),
                            createdAt = System.currentTimeMillis()
                        )
                    )
                    createdCount++
                } else {
                    throw err
                }
            }
        }

        if (newLocalItems.isNotEmpty()) {
            val cacheKey = sid.ifBlank { uid }
            val merged = (newLocalItems + _billingInvoices.value).distinctBy { it.id }
            BillingLocalStore.saveInvoices(pb.appContext, cacheKey, merged)
            _billingInvoices.value = merged
        } else {
            refreshBillingInvoices(uid)
        }
        createdCount
    }

    suspend fun recordTeacherBillingPayment(
        invoice: BillingInvoice,
        student: Student?,
        amount: Long,
        method: BillingPaymentMethod,
        payerName: String,
        notes: String,
        verifierName: String
    ): Result<BillingPayment> = runCatching {
        val uid = requireUserId()
        val sid = currentSchoolId().ifBlank { invoice.schoolId }
        val scode = currentSchoolCode().ifBlank { invoice.schoolCode }
        val remaining = invoice.remainingAmount
        require(remaining > 0L) { "Tagihan ini sudah lunas." }
        require(amount in 1L..remaining) {
            "Nominal bayar harus antara Rp 1 hingga sisa tagihan (${BillingFeatureHelpers.formatRupiahId(remaining)})."
        }

        if (method == BillingPaymentMethod.TABUNGAN) {
            val targetStudent = student ?: _students.value.firstOrNull { it.id == invoice.studentId }
                ?: error("Data siswa tidak ditemukan untuk pemotongan saldo tabungan.")
            require(targetStudent.savingsBalance >= amount) {
                "Saldo tabungan ${targetStudent.name} (${BillingFeatureHelpers.formatRupiahId(targetStudent.savingsBalance)}) tidak mencukupi."
            }
            recordSavingsTransaction(
                student = targetStudent,
                txType = SavingsTxType.WITHDRAWAL,
                amount = amount,
                note = "Pembayaran ${invoice.title}"
            ).getOrThrow()
        }

        val receiptNo = BillingFeatureHelpers.generateReceiptNumber(_billingPayments.value.size + 1)
        val paidAtKey = BillingFeatureHelpers.todayDateKey()
        val safeVerifier = verifierName.trim().ifBlank { "Wali Kelas" }.take(100)
        val safePayer = payerName.trim().ifBlank { student?.parentName ?: "Wali Murid" }.take(100)

        val payPayload = JSONObject()
            .put("userId", uid)
            .put("teacherUserId", uid)
            .put("schoolId", sid)
            .put("schoolCode", scode)
            .put("invoiceId", invoice.id)
            .put("studentId", invoice.studentId)
            .put("studentName", invoice.studentName.take(100))
            .put("amount", amount)
            .put("method", method.name)
            .put("status", BillingPaymentStatus.VERIFIED.name)
            .put("receiptNumber", receiptNo)
            .put("payerName", safePayer)
            .put("notes", notes.trim().take(400))
            .put("verifiedBy", safeVerifier)
            .put("paidAtKey", paidAtKey)

        val nextPaid = (invoice.paidAmount + amount).coerceAtMost(invoice.netAmount)
        val nextStatus = if (nextPaid >= invoice.netAmount) BillingStatus.PAID.name else BillingStatus.PARTIAL.name

        val createdPay = runCatching {
            val saved = pb.createRecord("billing_payments", payPayload).toBillingPayment()
            if (!invoice.id.startsWith("local_binv_")) {
                pb.updateRecord(
                    "billing_invoices",
                    invoice.id,
                    JSONObject()
                        .put("paidAmount", nextPaid)
                        .put("status", nextStatus)
                )
            }
            saved
        }.getOrElse { err ->
            if (err is PocketBaseException && err.statusCode == 404) {
                val localPay = BillingPayment(
                    id = "local_bpay_${System.currentTimeMillis()}",
                    userId = uid,
                    teacherUserId = uid,
                    schoolId = sid,
                    schoolCode = scode,
                    invoiceId = invoice.id,
                    studentId = invoice.studentId,
                    studentName = invoice.studentName,
                    amount = amount,
                    method = method.name,
                    status = BillingPaymentStatus.VERIFIED.name,
                    receiptNumber = receiptNo,
                    payerName = safePayer,
                    notes = notes.trim(),
                    verifiedBy = safeVerifier,
                    paidAtKey = paidAtKey,
                    createdAt = System.currentTimeMillis()
                )
                val cacheKey = sid.ifBlank { uid }
                val updatedPays = listOf(localPay) + _billingPayments.value
                val updatedInvs = _billingInvoices.value.map {
                    if (it.id == invoice.id) it.copy(paidAmount = nextPaid, status = nextStatus) else it
                }
                BillingLocalStore.savePayments(pb.appContext, cacheKey, updatedPays)
                BillingLocalStore.saveInvoices(pb.appContext, cacheKey, updatedInvs)
                _billingPayments.value = updatedPays
                _billingInvoices.value = updatedInvs
                return@runCatching localPay
            } else {
                throw err
            }
        }

        refreshBillingInvoices(uid)
        refreshBillingPayments(uid)
        createdPay
    }

    suspend fun verifyPendingBillingPayment(
        payment: BillingPayment,
        invoice: BillingInvoice,
        verifierName: String
    ): Result<Unit> = runCatching {
        val uid = requireUserId()
        val sid = currentSchoolId().ifBlank { invoice.schoolId }
        val safeVerifier = verifierName.trim().ifBlank { "Wali Kelas" }.take(100)
        val receiptNo = payment.receiptNumber.ifBlank {
            BillingFeatureHelpers.generateReceiptNumber(_billingPayments.value.size + 1)
        }

        if (payment.method == BillingPaymentMethod.TABUNGAN.name) {
            val student = _students.value.firstOrNull { it.id == payment.studentId }
                ?: error("Data siswa tidak ditemukan untuk potong tabungan.")
            require(student.savingsBalance >= payment.amount) {
                "Saldo tabungan ${student.name} (${BillingFeatureHelpers.formatRupiahId(student.savingsBalance)}) tidak mencukupi."
            }
            recordSavingsTransaction(
                student = student,
                txType = SavingsTxType.WITHDRAWAL,
                amount = payment.amount,
                note = "Pembayaran ${invoice.title} (${receiptNo})"
            ).getOrThrow()
        }

        val nextPaid = (invoice.paidAmount + payment.amount).coerceAtMost(invoice.netAmount)
        val nextStatus = if (nextPaid >= invoice.netAmount) BillingStatus.PAID.name else BillingStatus.PARTIAL.name

        if (!payment.id.startsWith("local_bpay_") && !invoice.id.startsWith("local_binv_")) {
            pb.updateRecord(
                "billing_payments",
                payment.id,
                JSONObject()
                    .put("status", BillingPaymentStatus.VERIFIED.name)
                    .put("receiptNumber", receiptNo)
                    .put("verifiedBy", safeVerifier)
                    .put("rejectionReason", "")
            )
            pb.updateRecord(
                "billing_invoices",
                invoice.id,
                JSONObject()
                    .put("paidAmount", nextPaid)
                    .put("status", nextStatus)
            )
            refreshBillingInvoices(uid)
            refreshBillingPayments(uid)
        } else {
            val cacheKey = sid.ifBlank { uid }
            val updatedPays = _billingPayments.value.map {
                if (it.id == payment.id) {
                    it.copy(
                        status = BillingPaymentStatus.VERIFIED.name,
                        receiptNumber = receiptNo,
                        verifiedBy = safeVerifier,
                        rejectionReason = ""
                    )
                } else it
            }
            val updatedInvs = _billingInvoices.value.map {
                if (it.id == invoice.id) it.copy(paidAmount = nextPaid, status = nextStatus) else it
            }
            BillingLocalStore.savePayments(pb.appContext, cacheKey, updatedPays)
            BillingLocalStore.saveInvoices(pb.appContext, cacheKey, updatedInvs)
            _billingPayments.value = updatedPays
            _billingInvoices.value = updatedInvs
        }
    }

    suspend fun rejectPendingBillingPayment(
        payment: BillingPayment,
        reason: String,
        verifierName: String
    ): Result<Unit> = runCatching {
        val uid = requireUserId()
        val sid = currentSchoolId().ifBlank { payment.schoolId }
        val cleanReason = reason.trim().ifBlank { "Bukti pembayaran belum sesuai / tidak terbaca." }.take(300)
        val safeVerifier = verifierName.trim().ifBlank { "Wali Kelas" }.take(100)

        if (!payment.id.startsWith("local_bpay_")) {
            pb.updateRecord(
                "billing_payments",
                payment.id,
                JSONObject()
                    .put("status", BillingPaymentStatus.REJECTED.name)
                    .put("rejectionReason", cleanReason)
                    .put("verifiedBy", safeVerifier)
            )
            refreshBillingPayments(uid)
        } else {
            val cacheKey = sid.ifBlank { uid }
            val updatedPays = _billingPayments.value.map {
                if (it.id == payment.id) {
                    it.copy(
                        status = BillingPaymentStatus.REJECTED.name,
                        rejectionReason = cleanReason,
                        verifiedBy = safeVerifier
                    )
                } else it
            }
            BillingLocalStore.savePayments(pb.appContext, cacheKey, updatedPays)
            _billingPayments.value = updatedPays
        }
    }

    suspend fun deleteBillingInvoice(invoiceId: String): Result<Unit> = runCatching {
        val uid = requireUserId()
        val sid = currentSchoolId()
        if (!invoiceId.startsWith("local_binv_")) {
            pb.deleteRecord("billing_invoices", invoiceId)
            refreshBillingInvoices(uid)
            refreshBillingPayments(uid)
        } else {
            val cacheKey = sid.ifBlank { uid }
            val updatedInvs = _billingInvoices.value.filterNot { it.id == invoiceId }
            val updatedPays = _billingPayments.value.filterNot { it.invoiceId == invoiceId }
            BillingLocalStore.saveInvoices(pb.appContext, cacheKey, updatedInvs)
            BillingLocalStore.savePayments(pb.appContext, cacheKey, updatedPays)
            _billingInvoices.value = updatedInvs
            _billingPayments.value = updatedPays
        }
    }

    private fun JSONObject.toSchoolBillingConfig(): SchoolBillingConfig {
        val id = optString("id")
        val qrisFile = optString("qrisImage").trim()
        val qrisUrl = if (id.isNotBlank() && qrisFile.isNotBlank()) {
            pb.buildFileUrl("school_billing_configs", id, qrisFile)
        } else null
        return SchoolBillingConfig(
            id = id,
            userId = optString("userId"),
            schoolId = optString("schoolId"),
            schoolCode = optString("schoolCode"),
            bankName = optString("bankName"),
            accountNumber = optString("accountNumber"),
            accountHolder = optString("accountHolder"),
            qrisImageUrl = qrisUrl,
            defaultSppAmount = optLong("defaultSppAmount", 150000L).coerceAtLeast(0L),
            tariffs = BillingFeatureHelpers.decodeTariffsJson(optString("tariffsJson")),
            reminderTemplate = optString("reminderTemplate")
        )
    }

    private fun JSONObject.toBillingInvoice(): BillingInvoice = BillingInvoice(
        id = optString("id"),
        userId = optString("userId"),
        schoolId = optString("schoolId"),
        schoolCode = optString("schoolCode"),
        studentId = optString("studentId"),
        studentName = optString("studentName"),
        category = optString("category", BillingCategory.SPP.name),
        title = optString("title"),
        periodKey = optString("periodKey"),
        dueDateKey = optString("dueDateKey"),
        amount = optLong("amount", 0L),
        discountAmount = optLong("discountAmount", 0L),
        discountReason = optString("discountReason"),
        paidAmount = optLong("paidAmount", 0L),
        allowInstallment = optBoolean("allowInstallment", false),
        status = optString("status", BillingStatus.UNPAID.name),
        notes = optString("notes"),
        createdAt = parseTimestampMillis(optString("created"))
    )

    private fun JSONObject.toBillingPayment(): BillingPayment {
        val id = optString("id")
        val proofFile = optString("proofImage").trim()
        val proofUrl = if (id.isNotBlank() && proofFile.isNotBlank()) {
            pb.buildFileUrl("billing_payments", id, proofFile)
        } else null
        return BillingPayment(
            id = id,
            userId = optString("userId"),
            teacherUserId = optString("teacherUserId"),
            schoolId = optString("schoolId"),
            schoolCode = optString("schoolCode"),
            invoiceId = optString("invoiceId"),
            studentId = optString("studentId"),
            studentName = optString("studentName"),
            amount = optLong("amount", 0L),
            method = optString("method", BillingPaymentMethod.TRANSFER.name),
            status = optString("status", BillingPaymentStatus.PENDING.name),
            receiptNumber = optString("receiptNumber"),
            payerName = optString("payerName"),
            proofImageUrl = proofUrl,
            notes = optString("notes"),
            rejectionReason = optString("rejectionReason"),
            verifiedBy = optString("verifiedBy"),
            paidAtKey = optString("paidAtKey"),
            createdAt = parseTimestampMillis(optString("created"))
        )
    }

    // =========================================================================
    // SMART PICKUP ("JEMPUT 10 MENIT LAGI")
    // =========================================================================

    suspend fun refreshPickupCalls(uid: String) {
        val sid = currentSchoolId()
        val cacheKey = sid.ifBlank { uid }
        val safeUid = escapeFilter(uid)
        val localAll = PickupLocalStore.loadCalls(pb.appContext, cacheKey)
        runCatching {
            pb.listAllRecords(
                collection = "pickup_calls",
                filter = withSchoolScope("userId='$safeUid'"),
                sort = "-created"
            ).map { it.toPickupCall() }
        }.onSuccess { remote ->
            val localOnly = localAll.filter { it.id.startsWith("local_pcall_") }
            val merged = (remote + localOnly).distinctBy { it.id }.sortedByDescending { it.createdAt ?: 0L }
            PickupLocalStore.saveCalls(pb.appContext, cacheKey, merged)
            _pickupCalls.value = merged
        }.onFailure { err ->
            Log.d(TAG, "refreshPickupCalls fallback local: ${err.message}")
            _pickupCalls.value = localAll
        }
    }

    suspend fun refreshPickupResponses(uid: String) {
        val sid = currentSchoolId()
        val cacheKey = sid.ifBlank { uid }
        val safeUid = escapeFilter(uid)
        val localAll = PickupLocalStore.loadResponses(pb.appContext, cacheKey)
        runCatching {
            pb.listAllRecords(
                collection = "pickup_responses",
                filter = withSchoolScope("teacherUserId='$safeUid' || userId='$safeUid'"),
                sort = "-created"
            ).map { it.toPickupResponse() }
        }.onSuccess { remote ->
            val localOnly = localAll.filter { it.id.startsWith("local_presp_") }
            val merged = (remote + localOnly).distinctBy { it.id }.sortedByDescending { it.createdAt ?: 0L }
            PickupLocalStore.saveResponses(pb.appContext, cacheKey, merged)
            _pickupResponses.value = merged
        }.onFailure { err ->
            Log.d(TAG, "refreshPickupResponses fallback local: ${err.message}")
            _pickupResponses.value = localAll
        }
    }

    suspend fun sendPickupCall(
        preset: PickupPresetType,
        minutesUntilPickup: Int,
        targetStudentIds: List<String>, // empty => all_class
        targetLabel: String,
        pickupLocation: String,
        note: String
    ): Result<Pair<PickupCall, Boolean>> = runCatching {
        val uid = requireUserId()
        val sid = requireSchoolId()
        val scode = currentSchoolCode()
        val prof = _profile.value
        val teacherName = prof?.displayName?.ifBlank { null } ?: "Wali Kelas"
        val className = prof?.className?.ifBlank { null } ?: "Kelas"
        val safeMinutes = minutesUntilPickup.coerceIn(0, 180)
        val now = System.currentTimeMillis()
        val targetMillis = now + safeMinutes * 60_000L
        val targetIdsStr = if (targetStudentIds.isEmpty()) "all_class" else targetStudentIds.joinToString(",").take(990)
        val safeLabel = targetLabel.trim().ifBlank {
            if (targetIdsStr == "all_class") "Seluruh $className" else "Siswa Terpilih"
        }.take(200)
        val safeLocation = pickupLocation.trim().ifBlank { "Gerbang Depan Sekolah" }.take(120)
        val safeNote = note.trim().take(500)

        val payload = JSONObject()
            .put("userId", uid)
            .put("schoolId", sid)
            .put("schoolCode", scode)
            .put("className", className)
            .put("teacherName", teacherName)
            .put("targetStudentId", targetIdsStr)
            .put("targetStudentName", safeLabel)
            .put("presetType", preset.name)
            .put("minutesUntilPickup", safeMinutes)
            .put("targetTimeMillis", targetMillis)
            .put("pickupLocation", safeLocation)
            .put("note", safeNote)
            .put("isActive", true)
            .put("closedAtMillis", 0L)

        val cacheKey = sid.ifBlank { uid }
        val remoteAttempt = runCatching {
            pb.createRecord("pickup_calls", payload).toPickupCall()
        }
        if (remoteAttempt.isSuccess) {
            val created = remoteAttempt.getOrThrow()
            val updated = (listOf(created) + _pickupCalls.value.filterNot { it.id == created.id })
                .sortedByDescending { it.createdAt ?: 0L }
            PickupLocalStore.saveCalls(pb.appContext, cacheKey, updated)
            _pickupCalls.value = updated
            created to true
        } else {
            val err = remoteAttempt.exceptionOrNull()
            if (err !is PocketBaseException || err.statusCode != 404) {
                if (err != null) throw err
            }
            val localCall = PickupCall(
                id = "local_pcall_${now}_${(1000..9999).random()}",
                userId = uid,
                schoolId = sid,
                schoolCode = scode,
                className = className,
                teacherName = teacherName,
                targetStudentId = targetIdsStr,
                targetStudentName = safeLabel,
                presetType = preset.name,
                minutesUntilPickup = safeMinutes,
                targetTimeMillis = targetMillis,
                pickupLocation = safeLocation,
                note = safeNote,
                isActive = true,
                closedAtMillis = 0L,
                createdAt = now
            )
            val updated = listOf(localCall) + _pickupCalls.value
            PickupLocalStore.saveCalls(pb.appContext, cacheKey, updated)
            _pickupCalls.value = updated
            localCall to false
        }
    }

    suspend fun closePickupCall(callId: String): Result<Unit> = runCatching {
        val uid = requireUserId()
        val sid = currentSchoolId()
        val cacheKey = sid.ifBlank { uid }
        val now = System.currentTimeMillis()
        if (!callId.startsWith("local_pcall_")) {
            pb.updateRecord(
                "pickup_calls",
                callId,
                JSONObject()
                    .put("isActive", false)
                    .put("closedAtMillis", now)
            )
            refreshPickupCalls(uid)
        } else {
            val updated = _pickupCalls.value.map {
                if (it.id == callId) it.copy(isActive = false, closedAtMillis = now) else it
            }
            PickupLocalStore.saveCalls(pb.appContext, cacheKey, updated)
            _pickupCalls.value = updated
        }
    }

    suspend fun markStudentPickedUp(
        call: PickupCall,
        student: Student,
        pickerName: String,
        teacherName: String
    ): Result<PickupResponse> = runCatching {
        val uid = requireUserId()
        val sid = currentSchoolId().ifBlank { call.schoolId }
        val scode = currentSchoolCode().ifBlank { call.schoolCode }
        val cacheKey = sid.ifBlank { uid }
        val now = System.currentTimeMillis()
        val existing = _pickupResponses.value.firstOrNull {
            it.callId == call.id && it.studentId == student.id
        }
        val cleanPicker = pickerName.trim().ifBlank {
            existing?.pickerName?.ifBlank { null } ?: student.parentName.ifBlank { "Orang Tua / Wali" }
        }.take(120)
        val cleanTeacher = teacherName.trim().ifBlank { "Wali Kelas" }.take(120)

        if (existing != null && !existing.id.startsWith("local_presp_") && !call.id.startsWith("local_pcall_")) {
            val updated = pb.updateRecord(
                "pickup_responses",
                existing.id,
                JSONObject()
                    .put("status", PickupResponseStatus.PICKED_UP.name)
                    .put("pickerName", cleanPicker)
                    .put("pickedUpAtMillis", now)
                    .put("verifiedByTeacher", cleanTeacher)
            ).toPickupResponse()
            val merged = (listOf(updated) + _pickupResponses.value.filterNot { it.id == updated.id })
                .sortedByDescending { it.createdAt ?: 0L }
            PickupLocalStore.saveResponses(pb.appContext, cacheKey, merged)
            _pickupResponses.value = merged
            updated
        } else if (existing == null && !call.id.startsWith("local_pcall_")) {
            val payload = JSONObject()
                .put("callId", call.id)
                .put("userId", uid)
                .put("teacherUserId", uid)
                .put("schoolId", sid)
                .put("schoolCode", scode)
                .put("studentId", student.id)
                .put("studentName", student.name)
                .put("parentName", student.parentName)
                .put("pickerName", cleanPicker)
                .put("status", PickupResponseStatus.PICKED_UP.name)
                .put("etaMinutes", 0)
                .put("note", "Sudah diserahkan oleh guru")
                .put("pickedUpAtMillis", now)
                .put("verifiedByTeacher", cleanTeacher)
            val createdAttempt = runCatching { pb.createRecord("pickup_responses", payload).toPickupResponse() }
            if (createdAttempt.isSuccess) {
                val created = createdAttempt.getOrThrow()
                val merged = (listOf(created) + _pickupResponses.value.filterNot { it.id == created.id })
                    .sortedByDescending { it.createdAt ?: 0L }
                PickupLocalStore.saveResponses(pb.appContext, cacheKey, merged)
                _pickupResponses.value = merged
                created
            } else {
                val err = createdAttempt.exceptionOrNull()
                if (err !is PocketBaseException || err.statusCode != 404) {
                    if (err != null) throw err
                }
                val localResp = PickupResponse(
                    id = "local_presp_${now}_${(1000..9999).random()}",
                    callId = call.id,
                    userId = uid,
                    teacherUserId = uid,
                    schoolId = sid,
                    schoolCode = scode,
                    studentId = student.id,
                    studentName = student.name,
                    parentName = student.parentName,
                    pickerName = cleanPicker,
                    status = PickupResponseStatus.PICKED_UP.name,
                    etaMinutes = 0,
                    note = "Sudah diserahkan oleh guru",
                    pickedUpAtMillis = now,
                    verifiedByTeacher = cleanTeacher,
                    createdAt = now
                )
                val merged = listOf(localResp) + _pickupResponses.value
                PickupLocalStore.saveResponses(pb.appContext, cacheKey, merged)
                _pickupResponses.value = merged
                localResp
            }
        } else {
            val nextResp = (existing ?: PickupResponse(
                id = "local_presp_${now}_${(1000..9999).random()}",
                callId = call.id,
                userId = uid,
                teacherUserId = uid,
                schoolId = sid,
                schoolCode = scode,
                studentId = student.id,
                studentName = student.name,
                parentName = student.parentName,
                createdAt = now
            )).copy(
                pickerName = cleanPicker,
                status = PickupResponseStatus.PICKED_UP.name,
                etaMinutes = 0,
                pickedUpAtMillis = now,
                verifiedByTeacher = cleanTeacher
            )
            val merged = (listOf(nextResp) + _pickupResponses.value.filterNot { it.callId == call.id && it.studentId == student.id })
                .sortedByDescending { it.createdAt ?: 0L }
            PickupLocalStore.saveResponses(pb.appContext, cacheKey, merged)
            _pickupResponses.value = merged
            nextResp
        }
    }

    private fun JSONObject.toPickupCall(): PickupCall = PickupCall(
        id = optString("id"),
        userId = optString("userId"),
        schoolId = optString("schoolId"),
        schoolCode = optString("schoolCode"),
        className = optString("className"),
        teacherName = optString("teacherName"),
        targetStudentId = optString("targetStudentId", "all_class"),
        targetStudentName = optString("targetStudentName", "Seluruh Kelas"),
        presetType = optString("presetType", PickupPresetType.TEN_MINUTES.name),
        minutesUntilPickup = optInt("minutesUntilPickup", 10),
        targetTimeMillis = optLong("targetTimeMillis", 0L),
        pickupLocation = optString("pickupLocation", "Gerbang Depan Sekolah"),
        note = optString("note"),
        isActive = optBoolean("isActive", true),
        closedAtMillis = optLong("closedAtMillis", 0L),
        createdAt = parseTimestampMillis(optString("created"))
    )

    private fun JSONObject.toPickupResponse(): PickupResponse = PickupResponse(
        id = optString("id"),
        callId = optString("callId"),
        userId = optString("userId"),
        teacherUserId = optString("teacherUserId"),
        schoolId = optString("schoolId"),
        schoolCode = optString("schoolCode"),
        studentId = optString("studentId"),
        studentName = optString("studentName"),
        parentName = optString("parentName"),
        pickerName = optString("pickerName"),
        status = optString("status", PickupResponseStatus.OTW.name),
        etaMinutes = optInt("etaMinutes", 10),
        note = optString("note"),
        pickedUpAtMillis = optLong("pickedUpAtMillis", 0L),
        verifiedByTeacher = optString("verifiedByTeacher"),
        createdAt = parseTimestampMillis(optString("created"))
    )

    private fun JSONObject.toSchoolTenant() = SchoolTenant(
        id = optString("id"),
        ownerId = optString("ownerId"),
        schoolCode = optString("schoolCode"),
        name = optString("name"),
        npsn = optString("npsn"),
        city = optString("city"),
        province = optString("province"),
        headerSubtitle = optString("headerSubtitle"),
        address = optString("address"),
        phone = optString("phone"),
        principalName = optString("principalName"),
        principalNip = optString("principalNip"),
        logoBase64 = optString("logoBase64"),
        active = optBoolean("active", true),
        createdAt = parseTimestampMillis(optString("created")),
        updatedAt = parseTimestampMillis(optString("updated"))
    )

    companion object {
        private const val TAG = "PortalRepository"
    }
}

