package com.example.ui.viewmodel

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.attendance.AttendanceLeaveStore
import com.example.data.attendance.AttendanceRulesStore
import com.example.data.attendance.PickupLocalStore
import com.example.data.attendance.StudentQrHelper
import com.example.data.billing.BillingFeatureHelpers
import com.example.data.export.SchoolSubjectsStore
import com.example.data.liaison.LiaisonFeatureHelpers
import com.example.data.model.AttendanceLeaveRequest
import com.example.data.model.AttendanceRecord
import com.example.data.model.AttendanceRulesConfig
import com.example.data.model.AttendanceStatus
import com.example.data.model.BannerThemeStyle
import com.example.data.model.BillingCategory
import com.example.data.model.BillingInvoice
import com.example.data.model.BillingPayment
import com.example.data.model.BillingPaymentMethod
import com.example.data.model.BillingPaymentStatus
import com.example.data.model.BillingStatus
import com.example.data.model.BillingSummary
import com.example.data.model.BillingTariffPreset
import com.example.data.model.CalendarNote
import com.example.data.model.CalendarNoteCategory
import com.example.data.model.ChatMessage
import com.example.data.model.ChatSenderRole
import com.example.data.model.ChatThread
import com.example.data.model.GradeRecord
import com.example.data.model.LeaveRequestStatus
import com.example.data.model.LiaisonAckRecord
import com.example.data.model.LiaisonCategory
import com.example.data.model.LiaisonNote
import com.example.data.model.LiaisonReply
import com.example.data.model.PickupCall
import com.example.data.model.PickupPresetType
import com.example.data.model.PickupResponse
import com.example.data.model.PickupResponseStatus
import com.example.data.model.QrScanCheckInResult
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
import com.example.data.model.UiState
import com.example.data.repository.PortalRepository
import java.util.Calendar
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

data class DashboardSummary(
    val totalStudents: Int = 0,
    val presentCount: Int = 0,
    val excusedCount: Int = 0,
    val sickCount: Int = 0,
    val alphaCount: Int = 0,
    val attendancePercent: Int = 0,
    val averageScore: Double = 0.0,
    val totalGrades: Int = 0,
    val totalSavings: Long = 0L,
    val pendingLiaisonCount: Int = 0,
    val unreadChatCount: Int = 0
)

class TeacherPortalViewModel(
    private val repository: PortalRepository?,
    private val currentUserId: String?,
    private val initialDisplayName: String,
    private val initialEmail: String?,
    private val appContext: Context? = repository?.pb?.appContext
) : ViewModel() {

    private val isCloudMode: Boolean = repository != null && !currentUserId.isNullOrBlank()

    val todayDateKey: String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
    val todayDisplayLabel: String = SimpleDateFormat("EEEE, d MMM yyyy", Locale.forLanguageTag("id-ID")).format(Date())

    private val _feedbackMessage = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val feedbackMessage: SharedFlow<String> = _feedbackMessage.asSharedFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _isPhotoUploading = MutableStateFlow(false)
    val isPhotoUploading: StateFlow<Boolean> = _isPhotoUploading.asStateFlow()

    private val _activeThreadId = MutableStateFlow<String?>(null)

    // --- Local Interactive State (used before PocketBase sign-in) ---
    private val localProfile = MutableStateFlow(createInitialLocalProfile())
    private val localStudents = MutableStateFlow(createInitialLocalStudents())
    private val localGrades = MutableStateFlow(createInitialLocalGrades())
    private val localAttendance = MutableStateFlow(createInitialLocalAttendance())
    private val localAttendanceHistory = MutableStateFlow(createInitialLocalAttendanceHistory())
    private val localLeaveRequests = MutableStateFlow(createInitialLocalLeaveRequests())
    private val _attendanceRules = MutableStateFlow(
        if (appContext != null) {
            AttendanceRulesStore.load(
                appContext,
                repository?.pb?.session?.value?.schoolCode ?: "SDN-NUSANTARA-01",
                currentUserId.orEmpty().ifBlank { "local_teacher" }
            )
        } else {
            AttendanceRulesConfig()
        }
    )
    val attendanceRules: StateFlow<AttendanceRulesConfig> = _attendanceRules.asStateFlow()
    private val localSavings = MutableStateFlow(createInitialLocalSavings())
    private val localLiaisonNotes = MutableStateFlow(createInitialLocalLiaisonNotes())
    private val localLiaisonReplies = MutableStateFlow(createInitialLocalLiaisonReplies())
    private val localLiaisonAcks = MutableStateFlow(createInitialLocalLiaisonAcks())
    private val localCalendarNotes = MutableStateFlow(createInitialLocalCalendarNotes())
    private val localChatThreads = MutableStateFlow(createInitialLocalChatThreads())
    private val localMessagesByThread = MutableStateFlow(createInitialLocalMessages())
    private val localBillingConfig = MutableStateFlow(createInitialLocalBillingConfig())
    private val localBillingInvoices = MutableStateFlow(createInitialLocalBillingInvoices())
    private val localBillingPayments = MutableStateFlow(createInitialLocalBillingPayments())
    private val localPickupCalls = MutableStateFlow<List<PickupCall>>(
        appContext?.let { PickupLocalStore.loadCalls(it, "local_preview") }.orEmpty()
    )
    private val localPickupResponses = MutableStateFlow<List<PickupResponse>>(
        appContext?.let { PickupLocalStore.loadResponses(it, "local_preview") }.orEmpty()
    )
    private val _defaultBanners = MutableStateFlow(createDefaultSchoolBanners())
    private val defaultSchoolSubjects = SchoolSubjectsStore.fallbackDefaultSubjects()

    val infoBanners: StateFlow<List<SchoolInfoBanner>> =
        if (repository != null) {
            combine(repository.observeInfoBanners(), _defaultBanners) { remote, defaults ->
                if (remote.isNotEmpty()) remote else defaults
            }.stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = createDefaultSchoolBanners()
            )
        } else {
            _defaultBanners.asStateFlow()
        }

    val schoolSubjects: StateFlow<List<SchoolSubject>> =
        if (isCloudMode && repository != null && currentUserId != null) {
            repository.observeSchoolSubjects(currentUserId)
                .map { list ->
                    if (list.isNotEmpty()) list else defaultSchoolSubjects
                }
                .stateIn(
                    scope = viewModelScope,
                    started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                    initialValue = defaultSchoolSubjects
                )
        } else {
            MutableStateFlow(defaultSchoolSubjects).asStateFlow()
        }

    init {
        if (repository != null) {
            viewModelScope.launch {
                repository.refreshInfoBanners()
            }
        }
        if (isCloudMode && repository != null && currentUserId != null) {
            viewModelScope.launch {
                repository.observeAttendanceRules().collect { remote ->
                    if (remote != null) {
                        _attendanceRules.value = remote
                    }
                }
            }
            viewModelScope.launch {
                repository.ensureTeacherProfile(
                    displayName = initialDisplayName,
                    email = initialEmail
                ).onFailure { err ->
                    Log.w(TAG, "ensureTeacherProfile warning: ${err.message}")
                }
                runCatching {
                    repository.syncAll(currentUserId, todayDateKey)
                }.onFailure { err ->
                    _feedbackMessage.tryEmit(err.message ?: "Gagal menyinkronkan data dari PocketBase.")
                }
                repository.startRealtimeSync(
                    uid = currentUserId,
                    todayDateKey = todayDateKey,
                    activeThreadIdProvider = { _activeThreadId.value }
                )
            }
        }
    }

    private fun <T> Flow<T>.toUiState(errorLabel: String): StateFlow<UiState<T>> =
        this.map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                if (error is CancellationException) throw error
                Log.w(TAG, errorLabel, error)
                emit(UiState.Error(error.localizedMessage ?: errorLabel))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    val teacherProfile: StateFlow<UiState<TeacherProfile?>> =
        if (isCloudMode && repository != null && currentUserId != null) {
            repository.observeTeacherProfile(currentUserId).toUiState("Gagal memuat profil guru")
        } else {
            localProfile.map<TeacherProfile, UiState<TeacherProfile?>> { UiState.Success(it) }
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Success(localProfile.value))
        }

    val schoolTenant: StateFlow<SchoolTenant?> =
        if (isCloudMode && repository != null) {
            repository.observeSchoolTenant()
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), null)
        } else {
            MutableStateFlow<SchoolTenant?>(null).asStateFlow()
        }

    val students: StateFlow<UiState<List<Student>>> =
        if (isCloudMode && repository != null && currentUserId != null) {
            repository.observeStudents(currentUserId).toUiState("Gagal memuat daftar siswa")
        } else {
            localStudents.map { UiState.Success(it.sortedBy { s -> s.name }) }
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Success(localStudents.value))
        }

    val grades: StateFlow<UiState<List<GradeRecord>>> =
        if (isCloudMode && repository != null && currentUserId != null) {
            repository.observeGrades(currentUserId).toUiState("Gagal memuat data nilai")
        } else {
            localGrades.map { UiState.Success(it) }
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Success(localGrades.value))
        }

    val attendanceToday: StateFlow<UiState<List<AttendanceRecord>>> =
        if (isCloudMode && repository != null && currentUserId != null) {
            repository.observeAttendance(currentUserId, todayDateKey).toUiState("Gagal memuat absensi hari ini")
        } else {
            localAttendance.map { UiState.Success(it) }
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Success(localAttendance.value))
        }

    val attendanceHistory: StateFlow<UiState<List<AttendanceRecord>>> =
        if (isCloudMode && repository != null && currentUserId != null) {
            repository.observeAttendanceHistory(currentUserId).toUiState("Gagal memuat riwayat absensi")
        } else {
            localAttendanceHistory.map { UiState.Success(it) }
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Success(localAttendanceHistory.value))
        }

    val savingsTransactions: StateFlow<UiState<List<SavingsTransaction>>> =
        if (isCloudMode && repository != null && currentUserId != null) {
            repository.observeSavingsTransactions(currentUserId).toUiState("Gagal memuat mutasi tabungan")
        } else {
            localSavings.map { UiState.Success(it) }
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Success(localSavings.value))
        }

    val billingConfig: StateFlow<SchoolBillingConfig> =
        if (isCloudMode && repository != null) {
            repository.observeBillingConfig()
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), localBillingConfig.value)
        } else {
            localBillingConfig.asStateFlow()
        }

    val billingInvoices: StateFlow<UiState<List<BillingInvoice>>> =
        if (isCloudMode && repository != null && currentUserId != null) {
            repository.observeBillingInvoices(currentUserId).toUiState("Gagal memuat daftar tagihan")
        } else {
            localBillingInvoices.map { UiState.Success(it) }
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Success(localBillingInvoices.value))
        }

    val billingPayments: StateFlow<List<BillingPayment>> =
        if (isCloudMode && repository != null && currentUserId != null) {
            repository.observeBillingPayments(currentUserId)
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), emptyList())
        } else {
            localBillingPayments.asStateFlow()
        }

    val billingSummary: StateFlow<BillingSummary> = combine(
        billingInvoices,
        billingPayments
    ) { invState, payList ->
        val invList = (invState as? UiState.Success)?.data.orEmpty()
        BillingFeatureHelpers.computeBillingSummary(invList, payList)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), BillingSummary())

    val pickupCalls: StateFlow<List<PickupCall>> =
        if (isCloudMode && repository != null && currentUserId != null) {
            repository.observePickupCalls(currentUserId)
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), emptyList())
        } else {
            localPickupCalls.asStateFlow()
        }

    val pickupResponses: StateFlow<List<PickupResponse>> =
        if (isCloudMode && repository != null && currentUserId != null) {
            repository.observePickupResponses(currentUserId)
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), emptyList())
        } else {
            localPickupResponses.asStateFlow()
        }

    val liaisonNotes: StateFlow<UiState<List<LiaisonNote>>> =
        if (isCloudMode && repository != null && currentUserId != null) {
            repository.observeLiaisonNotes(currentUserId).toUiState("Gagal memuat buku penghubung")
        } else {
            localLiaisonNotes.map { UiState.Success(it) }
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Success(localLiaisonNotes.value))
        }

    val liaisonRepliesByNote: StateFlow<Map<String, List<LiaisonReply>>> =
        if (isCloudMode && repository != null && currentUserId != null) {
            repository.observeLiaisonReplies(currentUserId)
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), emptyMap())
        } else {
            localLiaisonReplies.asStateFlow()
        }

    val liaisonAcksByNote: StateFlow<Map<String, List<LiaisonAckRecord>>> =
        if (isCloudMode && repository != null && currentUserId != null) {
            repository.observeLiaisonAcks(currentUserId)
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), emptyMap())
        } else {
            localLiaisonAcks.asStateFlow()
        }

    val leaveRequests: StateFlow<List<AttendanceLeaveRequest>> = combine(
        liaisonNotes,
        localLeaveRequests
    ) { lnState, storedList ->
        val notes = (lnState as? UiState.Success)?.data.orEmpty()
        val fromNotes = notes.mapNotNull { AttendanceLeaveStore.decodeFromLiaisonNote(it) }
        if (isCloudMode) {
            val noteIds = fromNotes.map { it.sourceLiaisonNoteId }.toSet()
            val extraLocal = storedList.filter { it.sourceLiaisonNoteId.isBlank() || it.sourceLiaisonNoteId !in noteIds }
            (fromNotes + extraLocal).sortedByDescending { it.createdAt ?: 0L }
        } else {
            storedList.sortedByDescending { it.createdAt ?: 0L }
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = localLeaveRequests.value
    )

    val calendarNotes: StateFlow<UiState<List<CalendarNote>>> =
        if (isCloudMode && repository != null && currentUserId != null) {
            repository.observeCalendarNotes(currentUserId).toUiState("Gagal memuat catatan kalender")
        } else {
            localCalendarNotes.map { UiState.Success(it) }
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Success(localCalendarNotes.value))
        }

    val chatThreads: StateFlow<UiState<List<ChatThread>>> =
        if (isCloudMode && repository != null && currentUserId != null) {
            repository.observeChatThreads(currentUserId).toUiState("Gagal memuat percakapan akademik")
        } else {
            localChatThreads.map { UiState.Success(it) }
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Success(localChatThreads.value))
        }

    @OptIn(ExperimentalCoroutinesApi::class)
    val activeMessages: StateFlow<UiState<List<ChatMessage>>> =
        if (isCloudMode && repository != null && currentUserId != null) {
            _activeThreadId.flatMapLatest { threadId ->
                if (threadId.isNullOrBlank()) {
                    flowOf(UiState.Success(emptyList()))
                } else {
                    repository.observeChatMessages(currentUserId, threadId)
                        .map<List<ChatMessage>, UiState<List<ChatMessage>>> { UiState.Success(it) }
                        .catch { error ->
                            if (error is CancellationException) throw error
                            Log.w(TAG, "Gagal memuat pesan chat", error)
                            emit(UiState.Error(error.localizedMessage ?: "Gagal memuat pesan"))
                        }
                }
            }.stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )
        } else {
            combine(_activeThreadId, localMessagesByThread) { threadId, map ->
                val list = if (threadId.isNullOrBlank()) emptyList() else map[threadId].orEmpty()
                UiState.Success(list)
            }.stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Success(emptyList())
            )
        }

    val dashboardSummary: StateFlow<DashboardSummary> = combine(
        students,
        grades,
        liaisonNotes,
        chatThreads
    ) { stState, grState, lnState, chState ->
        val studentList = (stState as? UiState.Success)?.data.orEmpty()
        val gradeList = (grState as? UiState.Success)?.data.orEmpty()
        val noteList = (lnState as? UiState.Success)?.data.orEmpty()
        val threadList = (chState as? UiState.Success)?.data.orEmpty()

        val totalStudents = studentList.size
        val present = studentList.count { it.attendanceToday == AttendanceStatus.HADIR.name }
        val excused = studentList.count { it.attendanceToday == AttendanceStatus.IZIN.name }
        val sick = studentList.count { it.attendanceToday == AttendanceStatus.SAKIT.name }
        val alpha = studentList.count { it.attendanceToday == AttendanceStatus.ALPHA.name }
        val pct = if (totalStudents > 0) ((present * 100f) / totalStudents).toInt() else 0
        val avgScore = if (gradeList.isNotEmpty()) gradeList.map { it.score.toDouble() }.average() else 0.0
        val totalSavings = studentList.sumOf { it.savingsBalance }
        val pendingLiaison = noteList.count { !it.parentAck }
        val unreadChats = threadList.sumOf { it.unreadCount.toInt() }

        DashboardSummary(
            totalStudents = totalStudents,
            presentCount = present,
            excusedCount = excused,
            sickCount = sick,
            alphaCount = alpha,
            attendancePercent = pct,
            averageScore = avgScore,
            totalGrades = gradeList.size,
            totalSavings = totalSavings,
            pendingLiaisonCount = pendingLiaison,
            unreadChatCount = unreadChats
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = DashboardSummary()
    )

    fun refreshNow() {
        if (isCloudMode && repository != null && currentUserId != null) {
            viewModelScope.launch {
                _isBusy.value = true
                runCatching { repository.syncAll(currentUserId, todayDateKey) }
                    .onSuccess { _feedbackMessage.tryEmit("Data tersinkron dengan PocketBase.") }
                    .onFailure { _feedbackMessage.tryEmit(it.message ?: "Gagal menyinkronkan data.") }
                _isBusy.value = false
            }
        }
    }

    fun setActiveThread(threadId: String?) {
        _activeThreadId.value = threadId
        if (!threadId.isNullOrBlank()) {
            if (isCloudMode && repository != null) {
                viewModelScope.launch { repository.markThreadRead(threadId) }
            } else {
                localChatThreads.update { list ->
                    list.map { if (it.id == threadId) it.copy(unreadCount = 0L) else it }
                }
            }
        }
    }

    fun updateClassInfo(displayName: String, schoolName: String, className: String) {
        if (isCloudMode && repository != null) {
            viewModelScope.launch {
                _isBusy.value = true
                repository.updateClassInfo(displayName, schoolName, className)
                    .onSuccess { _feedbackMessage.tryEmit("Profil kelas berhasil diperbarui.") }
                    .onFailure { _feedbackMessage.tryEmit(it.message ?: "Gagal memperbarui profil kelas.") }
                _isBusy.value = false
            }
        } else {
            val cleanName = displayName.trim().ifBlank { return }
            val cleanSchool = schoolName.trim().ifBlank { return }
            val cleanClass = className.trim().ifBlank { return }
            localProfile.update {
                it.copy(
                    displayName = cleanName,
                    schoolName = cleanSchool,
                    className = cleanClass,
                    updatedAt = System.currentTimeMillis()
                )
            }
            _feedbackMessage.tryEmit("Profil kelas diperbarui.")
        }
    }

    fun populateStarterClass() {
        val profile = (teacherProfile.value as? UiState.Success)?.data
        val teacherName = profile?.displayName ?: initialDisplayName
        val className = profile?.className ?: "Kelas 5A"
        if (isCloudMode && repository != null) {
            viewModelScope.launch {
                _isBusy.value = true
                repository.populateStarterClass(teacherName, className, todayDateKey)
                    .onSuccess { _feedbackMessage.tryEmit("Data contoh kelas berhasil dimuat ke PocketBase.") }
                    .onFailure { _feedbackMessage.tryEmit(it.message ?: "Gagal memuat data awal.") }
                _isBusy.value = false
            }
        }
    }

    fun addStudent(
        name: String,
        nis: String,
        parentName: String,
        initialSavings: Long,
        biodata: StudentBiodataInput = StudentBiodataInput()
    ) {
        val className = (teacherProfile.value as? UiState.Success)?.data?.className ?: "Kelas 5A"
        if (isCloudMode && repository != null) {
            viewModelScope.launch {
                _isBusy.value = true
                repository.addStudent(name, nis, className, parentName, initialSavings, biodata)
                    .onSuccess { _feedbackMessage.tryEmit("Siswa $name berhasil ditambahkan.") }
                    .onFailure { _feedbackMessage.tryEmit(it.message ?: "Gagal menambahkan siswa.") }
                _isBusy.value = false
            }
        } else {
            val id = "st_${UUID.randomUUID().toString().take(8)}"
            val now = System.currentTimeMillis()
            val newStudent = Student(
                id = id,
                userId = "local_teacher",
                name = name.trim(),
                nis = nis.trim(),
                className = className,
                parentName = parentName.trim(),
                attendanceToday = AttendanceStatus.BELUM.name,
                savingsBalance = initialSavings.coerceAtLeast(0L),
                jenjang = StudentBiodataHelper.inferJenjangFromClass(className, biodata.jenjang),
                gender = StudentBiodataHelper.normalizeGender(biodata.gender),
                nik = StudentBiodataHelper.sanitizeIdentityDigits(biodata.nik),
                noKk = StudentBiodataHelper.sanitizeIdentityDigits(biodata.noKk),
                nisn = StudentBiodataHelper.sanitizeIdentityDigits(biodata.nisn),
                birthPlace = StudentBiodataHelper.stripInvisibleNoise(biodata.birthPlace),
                birthDate = StudentBiodataHelper.normalizeBirthDate(biodata.birthDate),
                motherName = StudentBiodataHelper.stripInvisibleNoise(biodata.motherName),
                address = StudentBiodataHelper.stripInvisibleNoise(biodata.address),
                district = StudentBiodataHelper.stripInvisibleNoise(biodata.district),
                createdAt = now,
                updatedAt = now
            )
            localStudents.update { it + newStudent }
            val threadId = "thread_$id"
            localChatThreads.update {
                listOf(
                    ChatThread(
                        id = threadId,
                        userId = "local_teacher",
                        studentId = id,
                        studentName = newStudent.name,
                        parentName = newStudent.parentName,
                        lastMessage = "Ruang komunikasi akademik dibuka.",
                        unreadCount = 0L,
                        createdAt = now,
                        updatedAt = now
                    )
                ) + it
            }
            _feedbackMessage.tryEmit("Siswa ${newStudent.name} berhasil ditambahkan.")
        }
    }

    fun updateStudent(
        student: Student,
        name: String,
        nis: String,
        className: String,
        parentName: String,
        biodata: StudentBiodataInput,
        onDone: () -> Unit = {}
    ) {
        if (isCloudMode && repository != null) {
            viewModelScope.launch {
                _isBusy.value = true
                repository.updateStudentProfile(student, name, nis, className, parentName, biodata)
                    .onSuccess {
                        _feedbackMessage.tryEmit("Biodata siswa $name diperbarui.")
                        onDone()
                    }
                    .onFailure { _feedbackMessage.tryEmit(it.message ?: "Gagal memperbarui biodata siswa.") }
                _isBusy.value = false
            }
        } else {
            val now = System.currentTimeMillis()
            localStudents.update { list ->
                list.map {
                    if (it.id == student.id) {
                        it.copy(
                            name = name.trim(),
                            nis = nis.trim(),
                            className = className.trim(),
                            parentName = parentName.trim(),
                            jenjang = StudentBiodataHelper.inferJenjangFromClass(className, biodata.jenjang),
                            gender = StudentBiodataHelper.normalizeGender(biodata.gender),
                            nik = StudentBiodataHelper.sanitizeIdentityDigits(biodata.nik),
                            noKk = StudentBiodataHelper.sanitizeIdentityDigits(biodata.noKk),
                            nisn = StudentBiodataHelper.sanitizeIdentityDigits(biodata.nisn),
                            birthPlace = StudentBiodataHelper.stripInvisibleNoise(biodata.birthPlace),
                            birthDate = StudentBiodataHelper.normalizeBirthDate(biodata.birthDate),
                            motherName = StudentBiodataHelper.stripInvisibleNoise(biodata.motherName),
                            address = StudentBiodataHelper.stripInvisibleNoise(biodata.address),
                            district = StudentBiodataHelper.stripInvisibleNoise(biodata.district),
                            updatedAt = now
                        )
                    } else it
                }
            }
            _feedbackMessage.tryEmit("Biodata siswa ${name.trim()} diperbarui.")
            onDone()
        }
    }

    fun uploadStudentPhoto(studentId: String, fileName: String, bytes: ByteArray) {
        if (!isCloudMode || repository == null) {
            _feedbackMessage.tryEmit("Unggah foto profil siswa memerlukan koneksi cloud PocketBase.")
            return
        }
        viewModelScope.launch {
            _isPhotoUploading.value = true
            repository.uploadStudentPhoto(studentId, fileName, "image/jpeg", bytes)
                .onSuccess { updated ->
                    _feedbackMessage.tryEmit("Foto profil ${updated.name} berhasil disimpan.")
                }
                .onFailure { err ->
                    _feedbackMessage.tryEmit(err.message ?: "Gagal mengunggah foto siswa.")
                }
            _isPhotoUploading.value = false
        }
    }

    fun markAttendance(student: Student, status: AttendanceStatus, note: String? = null) {
        markAttendanceForDate(student, todayDateKey, status, note)
    }

    fun markAttendanceForDate(
        student: Student,
        dateKey: String,
        status: AttendanceStatus,
        note: String? = null
    ) {
        val isToday = dateKey == todayDateKey
        if (isCloudMode && repository != null) {
            viewModelScope.launch {
                repository.markAttendance(student, dateKey, status, note, isTodayDate = isToday)
                    .onSuccess { _feedbackMessage.tryEmit("${student.name} ($dateKey): ${status.label}") }
                    .onFailure { _feedbackMessage.tryEmit(it.message ?: "Gagal menyimpan kehadiran.") }
            }
        } else {
            val now = System.currentTimeMillis()
            if (isToday) {
                localStudents.update { list ->
                    list.map { if (it.id == student.id) it.copy(attendanceToday = status.name, updatedAt = now) else it }
                }
            }
            val attId = "${dateKey}_${student.id}"
            val newRec = AttendanceRecord(
                id = attId,
                userId = "local_teacher",
                studentId = student.id,
                studentName = student.name,
                dateKey = dateKey,
                status = status.name,
                note = note,
                createdAt = now,
                updatedAt = now
            )
            if (isToday) {
                localAttendance.update { list -> list.filterNot { it.id == attId } + newRec }
            }
            localAttendanceHistory.update { list ->
                (listOf(newRec) + list.filterNot { it.id == attId }).sortedByDescending { it.dateKey }
            }
            _feedbackMessage.tryEmit("${student.name}: ${status.label}")
        }
    }

    fun markAllPresent() {
        val currentStudents = (students.value as? UiState.Success)?.data.orEmpty()
        if (currentStudents.isEmpty()) return
        if (isCloudMode && repository != null) {
            viewModelScope.launch {
                _isBusy.value = true
                repository.markAllStudentsPresent(currentStudents, todayDateKey)
                    .onSuccess { _feedbackMessage.tryEmit("Seluruh siswa ditandai Hadir hari ini.") }
                    .onFailure { _feedbackMessage.tryEmit(it.message ?: "Gagal memperbarui absensi massal.") }
                _isBusy.value = false
            }
        } else {
            val now = System.currentTimeMillis()
            localStudents.update { list ->
                list.map { it.copy(attendanceToday = AttendanceStatus.HADIR.name, updatedAt = now) }
            }
            val newTodayList = currentStudents.map { st ->
                AttendanceRecord(
                    id = "${todayDateKey}_${st.id}",
                    userId = "local_teacher",
                    studentId = st.id,
                    studentName = st.name,
                    dateKey = todayDateKey,
                    status = AttendanceStatus.HADIR.name,
                    note = null,
                    createdAt = now,
                    updatedAt = now
                )
            }
            localAttendance.value = newTodayList
            localAttendanceHistory.update { list ->
                val nonToday = list.filterNot { it.dateKey == todayDateKey }
                (newTodayList + nonToday).sortedByDescending { it.dateKey }
            }
            _feedbackMessage.tryEmit("Seluruh siswa ditandai Hadir hari ini.")
        }
    }

    fun recordQrCheckIn(rawQrOrNis: String): Result<QrScanCheckInResult> {
        val currentStudents = (students.value as? UiState.Success)?.data.orEmpty()
        val matched = StudentQrHelper.findStudentByQrOrNis(rawQrOrNis, currentStudents)
            ?: return Result.failure(IllegalArgumentException("Kode QR atau NIS \"$rawQrOrNis\" tidak cocok dengan siswa di kelas ini."))

        val nowCal = Calendar.getInstance()
        val timeLabel = SimpleDateFormat("HH:mm", Locale.US).format(nowCal.time)
        val rules = _attendanceRules.value
        val (isLate, lateMinutes) = AttendanceRulesStore.evaluateLateMinutes(rules, nowCal)
        val note = if (isLate) {
            "Scan QR $timeLabel • Terlambat $lateMinutes mnt"
        } else {
            "Scan QR $timeLabel • Tepat waktu"
        }
        markAttendanceForDate(matched, todayDateKey, AttendanceStatus.HADIR, note)
        return Result.success(
            QrScanCheckInResult(
                student = matched,
                status = AttendanceStatus.HADIR,
                scanTimeLabel = timeLabel,
                isLate = isLate,
                lateMinutes = lateMinutes,
                note = note
            )
        )
    }

    fun updateAttendanceRules(config: AttendanceRulesConfig) {
        _attendanceRules.value = config
        val ctx = appContext
        val profile = (teacherProfile.value as? UiState.Success)?.data
        val sc = profile?.schoolCode ?: repository?.pb?.session?.value?.schoolCode ?: "SDN-NUSANTARA-01"
        val uid = currentUserId.orEmpty().ifBlank { "local_teacher" }
        if (ctx != null) {
            AttendanceRulesStore.save(ctx, sc, uid, config)
        }
        if (isCloudMode && repository != null && currentUserId != null) {
            viewModelScope.launch {
                repository.saveAttendanceRules(currentUserId, sc, config)
                    .onSuccess {
                        _feedbackMessage.tryEmit("Aturan jam masuk & hari efektif tersimpan ke PocketBase.")
                    }
                    .onFailure {
                        _feedbackMessage.tryEmit("Aturan disimpan lokal (PocketBase belum sinkron).")
                    }
            }
        } else {
            _feedbackMessage.tryEmit("Aturan jam masuk & hari efektif disimpan.")
        }
    }

    fun sendPickupCall(
        preset: PickupPresetType,
        minutesUntilPickup: Int,
        targetStudentIds: List<String>,
        targetLabel: String,
        pickupLocation: String,
        note: String
    ) {
        val safeMinutes = minutesUntilPickup.coerceIn(0, 180)
        val profile = (teacherProfile.value as? UiState.Success)?.data
        val teacherName = profile?.displayName?.ifBlank { null } ?: initialDisplayName
        val className = profile?.className?.ifBlank { null } ?: "Kelas"
        if (isCloudMode && repository != null) {
            viewModelScope.launch {
                _isBusy.value = true
                repository.sendPickupCall(
                    preset = preset,
                    minutesUntilPickup = safeMinutes,
                    targetStudentIds = targetStudentIds,
                    targetLabel = targetLabel,
                    pickupLocation = pickupLocation,
                    note = note
                ).onSuccess { (_, cloudSaved) ->
                    val label = if (safeMinutes == 0) "Pulang Sekarang" else "Jemput $safeMinutes Menit Lagi"
                    _feedbackMessage.tryEmit(
                        if (cloudSaved) "Panggilan \"$label\" terkirim ke perangkat Orang Tua."
                        else "Panggilan \"$label\" aktif di mode lokal (PocketBase belum sinkron)."
                    )
                }.onFailure { err ->
                    _feedbackMessage.tryEmit(err.message ?: "Gagal mengirim panggilan jemput.")
                }
                _isBusy.value = false
            }
        } else {
            val now = System.currentTimeMillis()
            val targetIdsStr = if (targetStudentIds.isEmpty()) "all_class" else targetStudentIds.joinToString(",")
            val safeLabel = targetLabel.ifBlank { if (targetIdsStr == "all_class") "Seluruh $className" else "Siswa Terpilih" }
            val newCall = PickupCall(
                id = "local_pcall_${UUID.randomUUID().toString().take(8)}",
                userId = "local_teacher",
                schoolId = "local_school",
                schoolCode = "SDN-NUSANTARA-01",
                className = className,
                teacherName = teacherName,
                targetStudentId = targetIdsStr,
                targetStudentName = safeLabel,
                presetType = preset.name,
                minutesUntilPickup = safeMinutes,
                targetTimeMillis = now + safeMinutes * 60_000L,
                pickupLocation = pickupLocation.trim().ifBlank { "Gerbang Depan Sekolah" },
                note = note.trim(),
                isActive = true,
                createdAt = now
            )
            localPickupCalls.update { list ->
                val updated = listOf(newCall) + list
                appContext?.let { ctx -> PickupLocalStore.saveCalls(ctx, "local_preview", updated) }
                updated
            }
            _feedbackMessage.tryEmit("Panggilan jemput \"$safeLabel\" (${preset.shortBadge}) aktif.")
        }
    }

    fun closePickupCall(callId: String) {
        if (isCloudMode && repository != null) {
            viewModelScope.launch {
                _isBusy.value = true
                repository.closePickupCall(callId)
                    .onSuccess { _feedbackMessage.tryEmit("Sesi panggilan jemput ditutup.") }
                    .onFailure { _feedbackMessage.tryEmit(it.message ?: "Gagal menutup sesi jemput.") }
                _isBusy.value = false
            }
        } else {
            val now = System.currentTimeMillis()
            localPickupCalls.update { list ->
                val updated = list.map { if (it.id == callId) it.copy(isActive = false, closedAtMillis = now) else it }
                appContext?.let { ctx -> PickupLocalStore.saveCalls(ctx, "local_preview", updated) }
                updated
            }
            _feedbackMessage.tryEmit("Sesi panggilan jemput ditutup.")
        }
    }

    fun markStudentPickedUp(
        call: PickupCall,
        student: Student,
        pickerName: String
    ) {
        val profile = (teacherProfile.value as? UiState.Success)?.data
        val teacherName = profile?.displayName?.ifBlank { null } ?: initialDisplayName
        if (isCloudMode && repository != null) {
            viewModelScope.launch {
                _isBusy.value = true
                repository.markStudentPickedUp(call, student, pickerName, teacherName)
                    .onSuccess { resp ->
                        _feedbackMessage.tryEmit("${student.name} ditandai sudah dijemput (${resp.pickerName}).")
                    }
                    .onFailure { err ->
                        _feedbackMessage.tryEmit(err.message ?: "Gagal mencatat serah terima anak.")
                    }
                _isBusy.value = false
            }
        } else {
            val now = System.currentTimeMillis()
            val cleanPicker = pickerName.trim().ifBlank { student.parentName.ifBlank { "Orang Tua / Wali" } }
            val resp = PickupResponse(
                id = "local_presp_${UUID.randomUUID().toString().take(8)}",
                callId = call.id,
                userId = "local_teacher",
                teacherUserId = "local_teacher",
                schoolId = "local_school",
                schoolCode = "SDN-NUSANTARA-01",
                studentId = student.id,
                studentName = student.name,
                parentName = student.parentName,
                pickerName = cleanPicker,
                status = PickupResponseStatus.PICKED_UP.name,
                etaMinutes = 0,
                note = "Sudah diserahkan oleh guru",
                pickedUpAtMillis = now,
                verifiedByTeacher = teacherName,
                createdAt = now
            )
            localPickupResponses.update { list ->
                val updated = (listOf(resp) + list.filterNot { it.callId == call.id && it.studentId == student.id })
                    .sortedByDescending { it.createdAt ?: 0L }
                appContext?.let { ctx -> PickupLocalStore.saveResponses(ctx, "local_preview", updated) }
                updated
            }
            _feedbackMessage.tryEmit("${student.name} ditandai sudah dijemput ($cleanPicker).")
        }
    }

    fun approveLeaveRequest(req: AttendanceLeaveRequest) {
        val currentStudents = (students.value as? UiState.Success)?.data.orEmpty()
        val student = currentStudents.firstOrNull { it.id == req.studentId }
        val targetDate = req.dateKey.ifBlank { todayDateKey }
        if (student != null) {
            val attNote = "Surat Izin Wali: ${req.reason.take(120)}"
            markAttendanceForDate(student, targetDate, req.requestedStatus, attNote)
        }
        if (isCloudMode && repository != null && req.sourceLiaisonNoteId.isNotBlank()) {
            val newTitle = AttendanceLeaveStore.encodeLiaisonTitle(
                statusType = req.requestedStatus,
                dateKey = targetDate,
                studentName = req.studentName,
                reqStatus = LeaveRequestStatus.APPROVED
            )
            viewModelScope.launch {
                repository.updateLeaveLiaisonStatus(req.sourceLiaisonNoteId, newTitle, approved = true)
            }
        }
        localLeaveRequests.update { list ->
            val updated = list.map {
                if (it.id == req.id) it.copy(status = LeaveRequestStatus.APPROVED, teacherNote = "Disetujui & masuk absensi") else it
            }
            persistLocalLeaveList(updated)
            updated
        }
        _feedbackMessage.tryEmit("Izin ${req.studentName} disetujui & tercatat di absensi.")
    }

    fun rejectLeaveRequest(req: AttendanceLeaveRequest, teacherNote: String) {
        val noteText = teacherNote.trim().ifBlank { "Ditolak oleh Wali Kelas" }
        if (isCloudMode && repository != null && req.sourceLiaisonNoteId.isNotBlank()) {
            val newTitle = AttendanceLeaveStore.encodeLiaisonTitle(
                statusType = req.requestedStatus,
                dateKey = req.dateKey.ifBlank { todayDateKey },
                studentName = req.studentName,
                reqStatus = LeaveRequestStatus.REJECTED
            )
            viewModelScope.launch {
                repository.updateLeaveLiaisonStatus(req.sourceLiaisonNoteId, newTitle, approved = true)
            }
        }
        localLeaveRequests.update { list ->
            val updated = list.map {
                if (it.id == req.id) it.copy(status = LeaveRequestStatus.REJECTED, teacherNote = noteText) else it
            }
            persistLocalLeaveList(updated)
            updated
        }
        _feedbackMessage.tryEmit("Permohonan izin ${req.studentName} ditandai Ditolak.")
    }

    fun submitManualLeaveRequest(
        student: Student,
        statusType: AttendanceStatus,
        dateKey: String,
        reason: String
    ) {
        val cleanType = if (statusType == AttendanceStatus.SAKIT) AttendanceStatus.SAKIT else AttendanceStatus.IZIN
        val cleanReason = reason.trim().ifBlank { "Keterangan dari wali murid" }
        val targetDate = dateKey.ifBlank { todayDateKey }
        val req = AttendanceLeaveRequest(
            id = "lv_${UUID.randomUUID().toString().take(8)}",
            studentId = student.id,
            studentName = student.name,
            parentName = student.parentName.ifBlank { "Wali Murid" },
            dateKey = targetDate,
            requestedStatus = cleanType,
            reason = cleanReason,
            status = LeaveRequestStatus.APPROVED,
            teacherNote = "Dicatat oleh Guru",
            createdAt = System.currentTimeMillis()
        )
        localLeaveRequests.update { list ->
            val updated = listOf(req) + list
            persistLocalLeaveList(updated)
            updated
        }
        markAttendanceForDate(student, targetDate, cleanType, "Surat Izin: $cleanReason")
        if (isCloudMode && repository != null) {
            val encodedTitle = AttendanceLeaveStore.encodeLiaisonTitle(
                statusType = cleanType,
                dateKey = targetDate,
                studentName = student.name,
                reqStatus = LeaveRequestStatus.APPROVED
            )
            viewModelScope.launch {
                repository.addLiaisonNote(student.id, student.name, LiaisonCategory.PERHATIAN, encodedTitle, cleanReason)
            }
        }
    }

    private fun persistLocalLeaveList(list: List<AttendanceLeaveRequest>) {
        val ctx = appContext ?: return
        val sc = repository?.pb?.session?.value?.schoolCode ?: "SDN-NUSANTARA-01"
        val uid = currentUserId.orEmpty().ifBlank { "local_teacher" }
        AttendanceLeaveStore.saveLocal(ctx, sc, uid, list)
    }

    fun addGrade(student: Student, subject: String, assessmentTitle: String, score: Long, notes: String?) {
        if (isCloudMode && repository != null) {
            viewModelScope.launch {
                _isBusy.value = true
                repository.addGrade(student, subject, assessmentTitle, score, 100L, notes)
                    .onSuccess { _feedbackMessage.tryEmit("Nilai $subject untuk ${student.name} tersimpan.") }
                    .onFailure { _feedbackMessage.tryEmit(it.message ?: "Gagal menyimpan nilai.") }
                _isBusy.value = false
            }
        } else {
            val now = System.currentTimeMillis()
            val newGrade = GradeRecord(
                id = "gr_${UUID.randomUUID().toString().take(8)}",
                userId = "local_teacher",
                studentId = student.id,
                studentName = student.name,
                subject = subject.trim(),
                assessmentTitle = assessmentTitle.trim(),
                score = score.coerceIn(0L, 100L),
                maxScore = 100L,
                notes = notes,
                createdAt = now,
                updatedAt = now
            )
            localGrades.update { listOf(newGrade) + it }
            _feedbackMessage.tryEmit("Nilai $subject untuk ${student.name} tersimpan.")
        }
    }

    fun deleteGrade(gradeId: String) {
        if (isCloudMode && repository != null) {
            viewModelScope.launch {
                repository.deleteGrade(gradeId)
                    .onSuccess { _feedbackMessage.tryEmit("Catatan nilai dihapus.") }
                    .onFailure { _feedbackMessage.tryEmit(it.message ?: "Gagal menghapus nilai.") }
            }
        } else {
            localGrades.update { list -> list.filterNot { it.id == gradeId } }
            _feedbackMessage.tryEmit("Catatan nilai dihapus.")
        }
    }

    fun recordSavings(student: Student, txType: SavingsTxType, amount: Long, note: String?) {
        if (isCloudMode && repository != null) {
            viewModelScope.launch {
                _isBusy.value = true
                repository.recordSavingsTransaction(student, txType, amount, note)
                    .onSuccess { _feedbackMessage.tryEmit("${txType.label} untuk ${student.name} berhasil dicatat.") }
                    .onFailure { _feedbackMessage.tryEmit(it.message ?: "Gagal mencatat transaksi tabungan.") }
                _isBusy.value = false
            }
        } else {
            val delta = if (txType == SavingsTxType.DEPOSIT) amount else -amount
            if (student.savingsBalance + delta < 0L) {
                _feedbackMessage.tryEmit("Saldo tabungan tidak mencukupi.")
                return
            }
            val now = System.currentTimeMillis()
            localStudents.update { list ->
                list.map {
                    if (it.id == student.id) it.copy(savingsBalance = it.savingsBalance + delta, updatedAt = now)
                    else it
                }
            }
            val newTx = SavingsTransaction(
                id = "tx_${UUID.randomUUID().toString().take(8)}",
                userId = "local_teacher",
                studentId = student.id,
                studentName = student.name,
                txType = txType.name,
                amount = amount,
                note = note,
                createdAt = now,
                updatedAt = now
            )
            localSavings.update { listOf(newTx) + it }
            _feedbackMessage.tryEmit("${txType.label} untuk ${student.name} berhasil dicatat.")
        }
    }

    fun deleteSavingsTransaction(tx: SavingsTransaction) {
        val currentStudents = (students.value as? UiState.Success)?.data.orEmpty()
        val student = currentStudents.firstOrNull { it.id == tx.studentId }
        val revertDelta = if (tx.txType == SavingsTxType.DEPOSIT.name) -tx.amount else tx.amount

        if (student != null && student.savingsBalance + revertDelta < 0L) {
            _feedbackMessage.tryEmit("Saldo ${student.name} tidak mencukupi untuk membatalkan setoran ini.")
            return
        }

        if (isCloudMode && repository != null) {
            viewModelScope.launch {
                _isBusy.value = true
                repository.deleteSavingsTransaction(tx, student?.savingsBalance ?: 0L)
                    .onSuccess { _feedbackMessage.tryEmit("Mutasi tabungan ${tx.studentName} dibatalkan.") }
                    .onFailure { _feedbackMessage.tryEmit(it.message ?: "Gagal membatalkan mutasi tabungan.") }
                _isBusy.value = false
            }
        } else {
            val now = System.currentTimeMillis()
            if (student != null) {
                localStudents.update { list ->
                    list.map {
                        if (it.id == student.id) it.copy(savingsBalance = it.savingsBalance + revertDelta, updatedAt = now)
                        else it
                    }
                }
            }
            localSavings.update { list -> list.filterNot { it.id == tx.id } }
            _feedbackMessage.tryEmit("Mutasi tabungan ${tx.studentName} dibatalkan.")
        }
    }

    // --- Billing / Tagihan & SPP Actions ---

    fun saveBillingConfig(
        bankName: String,
        accountNumber: String,
        accountHolder: String,
        defaultSppAmount: Long,
        tariffs: List<BillingTariffPreset>,
        reminderTemplate: String,
        qrisBytes: Pair<ByteArray, String>? = null
    ) {
        if (isCloudMode && repository != null) {
            viewModelScope.launch {
                _isBusy.value = true
                repository.saveBillingConfig(
                    bankName = bankName,
                    accountNumber = accountNumber,
                    accountHolder = accountHolder,
                    defaultSppAmount = defaultSppAmount,
                    tariffs = tariffs,
                    reminderTemplate = reminderTemplate,
                    qrisBytes = qrisBytes
                ).onSuccess {
                    _feedbackMessage.tryEmit("Pengaturan rekening & tarif tagihan disimpan.")
                }.onFailure {
                    _feedbackMessage.tryEmit(it.message ?: "Gagal menyimpan pengaturan pembayaran.")
                }
                _isBusy.value = false
            }
        } else {
            localBillingConfig.update {
                it.copy(
                    bankName = bankName.trim(),
                    accountNumber = accountNumber.trim(),
                    accountHolder = accountHolder.trim(),
                    defaultSppAmount = defaultSppAmount.coerceAtLeast(0L),
                    tariffs = tariffs,
                    reminderTemplate = reminderTemplate.trim()
                )
            }
            _feedbackMessage.tryEmit("Pengaturan pembayaran disimpan.")
        }
    }

    fun createBillingInvoices(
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
    ) {
        if (targetStudents.isEmpty()) {
            _feedbackMessage.tryEmit("Pilih minimal 1 siswa terlebih dahulu.")
            return
        }
        if (isCloudMode && repository != null) {
            viewModelScope.launch {
                _isBusy.value = true
                repository.createBillingInvoicesBatch(
                    targetStudents = targetStudents,
                    category = category,
                    title = title,
                    periodKey = periodKey,
                    dueDateKey = dueDateKey,
                    amount = amount,
                    discountByStudentId = discountByStudentId,
                    allowInstallment = allowInstallment,
                    notes = notes,
                    skipExistingSamePeriodSpp = skipExistingSamePeriodSpp
                ).onSuccess { count ->
                    _feedbackMessage.tryEmit(
                        if (count > 0) "$count tagihan ${category.shortLabel} berhasil diterbitkan."
                        else "Semua siswa terpilih sudah memiliki tagihan SPP untuk periode ini."
                    )
                }.onFailure {
                    _feedbackMessage.tryEmit(it.message ?: "Gagal menerbitkan tagihan.")
                }
                _isBusy.value = false
            }
        } else {
            val now = System.currentTimeMillis()
            val current = localBillingInvoices.value
            val created = mutableListOf<BillingInvoice>()
            for (st in targetStudents) {
                if (skipExistingSamePeriodSpp && category == BillingCategory.SPP && periodKey.isNotBlank()) {
                    val exists = current.any {
                        it.studentId == st.id &&
                            it.category == BillingCategory.SPP.name &&
                            it.periodKey.equals(periodKey.trim(), ignoreCase = true)
                    }
                    if (exists) continue
                }
                val disc = discountByStudentId[st.id]
                val discAmount = (disc?.first ?: 0L).coerceIn(0L, amount)
                val discReason = disc?.second?.trim().orEmpty()
                val net = (amount - discAmount).coerceAtLeast(0L)
                created.add(
                    BillingInvoice(
                        id = "binv_${UUID.randomUUID().toString().take(8)}",
                        userId = "local_teacher",
                        studentId = st.id,
                        studentName = st.name,
                        category = category.name,
                        title = title.trim(),
                        periodKey = periodKey.trim(),
                        dueDateKey = dueDateKey.trim(),
                        amount = amount,
                        discountAmount = discAmount,
                        discountReason = discReason,
                        paidAmount = 0L,
                        allowInstallment = allowInstallment,
                        status = if (net == 0L) BillingStatus.EXEMPT.name else BillingStatus.UNPAID.name,
                        notes = notes.trim(),
                        createdAt = now
                    )
                )
            }
            if (created.isNotEmpty()) {
                localBillingInvoices.update { created + it }
                _feedbackMessage.tryEmit("${created.size} tagihan ${category.shortLabel} berhasil diterbitkan.")
            } else {
                _feedbackMessage.tryEmit("Semua siswa terpilih sudah memiliki SPP periode ini.")
            }
        }
    }

    fun recordBillingPayment(
        invoice: BillingInvoice,
        student: Student?,
        amount: Long,
        method: BillingPaymentMethod,
        payerName: String,
        notes: String
    ) {
        val profile = (teacherProfile.value as? UiState.Success)?.data
        val verifier = profile?.displayName ?: initialDisplayName
        if (isCloudMode && repository != null) {
            viewModelScope.launch {
                _isBusy.value = true
                repository.recordTeacherBillingPayment(
                    invoice = invoice,
                    student = student,
                    amount = amount,
                    method = method,
                    payerName = payerName,
                    notes = notes,
                    verifierName = verifier
                ).onSuccess {
                    _feedbackMessage.tryEmit("Pembayaran ${invoice.studentName} berhasil dicatat & kuitansi siap.")
                }.onFailure {
                    _feedbackMessage.tryEmit(it.message ?: "Gagal mencatat pembayaran.")
                }
                _isBusy.value = false
            }
        } else {
            val remaining = invoice.remainingAmount
            if (amount !in 1L..remaining) {
                _feedbackMessage.tryEmit("Nominal harus antara Rp 1 hingga ${BillingFeatureHelpers.formatRupiahId(remaining)}.")
                return
            }
            if (method == BillingPaymentMethod.TABUNGAN) {
                if (student == null || student.savingsBalance < amount) {
                    _feedbackMessage.tryEmit("Saldo tabungan siswa tidak mencukupi.")
                    return
                }
                recordSavings(student, SavingsTxType.WITHDRAWAL, amount, "Bayar: ${invoice.title}")
            }
            val now = System.currentTimeMillis()
            val receipt = BillingFeatureHelpers.generateReceiptNumber(localBillingPayments.value.size + 1)
            val payment = BillingPayment(
                id = "bpay_${UUID.randomUUID().toString().take(8)}",
                userId = "local_teacher",
                teacherUserId = "local_teacher",
                invoiceId = invoice.id,
                studentId = invoice.studentId,
                studentName = invoice.studentName,
                amount = amount,
                method = method.name,
                status = BillingPaymentStatus.VERIFIED.name,
                receiptNumber = receipt,
                payerName = payerName.trim().ifBlank { student?.parentName ?: "Wali Murid" },
                notes = notes.trim(),
                verifiedBy = verifier,
                paidAtKey = todayDateKey,
                createdAt = now
            )
            val nextPaid = (invoice.paidAmount + amount).coerceAtMost(invoice.netAmount)
            val nextStatus = if (nextPaid >= invoice.netAmount) BillingStatus.PAID.name else BillingStatus.PARTIAL.name
            localBillingPayments.update { listOf(payment) + it }
            localBillingInvoices.update { list ->
                list.map { if (it.id == invoice.id) it.copy(paidAmount = nextPaid, status = nextStatus) else it }
            }
            _feedbackMessage.tryEmit("Pembayaran ${invoice.studentName} ($receipt) berhasil dicatat.")
        }
    }

    fun verifyBillingPayment(payment: BillingPayment, invoice: BillingInvoice) {
        val profile = (teacherProfile.value as? UiState.Success)?.data
        val verifier = profile?.displayName ?: initialDisplayName
        if (isCloudMode && repository != null) {
            viewModelScope.launch {
                _isBusy.value = true
                repository.verifyPendingBillingPayment(payment, invoice, verifier)
                    .onSuccess { _feedbackMessage.tryEmit("Pembayaran ${payment.studentName} telah diverifikasi.") }
                    .onFailure { _feedbackMessage.tryEmit(it.message ?: "Gagal memverifikasi pembayaran.") }
                _isBusy.value = false
            }
        } else {
            val receipt = payment.receiptNumber.ifBlank {
                BillingFeatureHelpers.generateReceiptNumber(localBillingPayments.value.size + 1)
            }
            if (payment.method == BillingPaymentMethod.TABUNGAN.name) {
                val student = localStudents.value.firstOrNull { it.id == payment.studentId }
                if (student == null || student.savingsBalance < payment.amount) {
                    _feedbackMessage.tryEmit("Saldo tabungan ${payment.studentName} tidak mencukupi.")
                    return
                }
                recordSavings(student, SavingsTxType.WITHDRAWAL, payment.amount, "Bayar: ${invoice.title}")
            }
            val nextPaid = (invoice.paidAmount + payment.amount).coerceAtMost(invoice.netAmount)
            val nextStatus = if (nextPaid >= invoice.netAmount) BillingStatus.PAID.name else BillingStatus.PARTIAL.name
            localBillingPayments.update { list ->
                list.map {
                    if (it.id == payment.id) {
                        it.copy(
                            status = BillingPaymentStatus.VERIFIED.name,
                            receiptNumber = receipt,
                            verifiedBy = verifier
                        )
                    } else it
                }
            }
            localBillingInvoices.update { list ->
                list.map { if (it.id == invoice.id) it.copy(paidAmount = nextPaid, status = nextStatus) else it }
            }
            _feedbackMessage.tryEmit("Pembayaran ${payment.studentName} diverifikasi ($receipt).")
        }
    }

    fun rejectBillingPayment(payment: BillingPayment, reason: String) {
        val profile = (teacherProfile.value as? UiState.Success)?.data
        val verifier = profile?.displayName ?: initialDisplayName
        if (isCloudMode && repository != null) {
            viewModelScope.launch {
                _isBusy.value = true
                repository.rejectPendingBillingPayment(payment, reason, verifier)
                    .onSuccess { _feedbackMessage.tryEmit("Bukti pembayaran ditolak dengan catatan.") }
                    .onFailure { _feedbackMessage.tryEmit(it.message ?: "Gagal menolak pembayaran.") }
                _isBusy.value = false
            }
        } else {
            localBillingPayments.update { list ->
                list.map {
                    if (it.id == payment.id) {
                        it.copy(
                            status = BillingPaymentStatus.REJECTED.name,
                            rejectionReason = reason.trim().ifBlank { "Bukti belum valid." },
                            verifiedBy = verifier
                        )
                    } else it
                }
            }
            _feedbackMessage.tryEmit("Pembayaran ditolak.")
        }
    }

    fun deleteBillingInvoice(invoiceId: String) {
        if (isCloudMode && repository != null) {
            viewModelScope.launch {
                _isBusy.value = true
                repository.deleteBillingInvoice(invoiceId)
                    .onSuccess { _feedbackMessage.tryEmit("Tagihan dihapus.") }
                    .onFailure { _feedbackMessage.tryEmit(it.message ?: "Gagal menghapus tagihan.") }
                _isBusy.value = false
            }
        } else {
            localBillingInvoices.update { list -> list.filterNot { it.id == invoiceId } }
            localBillingPayments.update { list -> list.filterNot { it.invoiceId == invoiceId } }
            _feedbackMessage.tryEmit("Tagihan dihapus.")
        }
    }

    fun addLiaisonNote(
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
    ) {
        if (isCloudMode && repository != null) {
            viewModelScope.launch {
                _isBusy.value = true
                repository.addLiaisonNote(
                    studentId = studentId,
                    studentName = studentName,
                    category = category,
                    title = title,
                    content = content,
                    isPinned = isPinned,
                    showPopup = showPopup,
                    dueDateKey = dueDateKey,
                    checklistItems = checklistItems,
                    attachmentBytes = attachmentBytes
                )
                    .onSuccess { _feedbackMessage.tryEmit("Catatan buku penghubung dikirim.") }
                    .onFailure { _feedbackMessage.tryEmit(it.message ?: "Gagal mengirim catatan.") }
                _isBusy.value = false
            }
        } else {
            val now = System.currentTimeMillis()
            val note = LiaisonNote(
                id = "ln_${UUID.randomUUID().toString().take(8)}",
                userId = "local_teacher",
                studentId = studentId,
                studentName = studentName,
                category = category.name,
                title = title.trim(),
                content = content.trim(),
                parentAck = false,
                createdAt = now,
                updatedAt = now,
                isPinned = isPinned,
                showPopup = showPopup,
                dueDateKey = dueDateKey.trim(),
                checklistItems = checklistItems
            )
            localLiaisonNotes.update { listOf(note) + it }
            _feedbackMessage.tryEmit("Catatan buku penghubung dikirim.")
        }
    }

    fun toggleLiaisonAck(note: LiaisonNote) {
        if (isCloudMode && repository != null) {
            viewModelScope.launch {
                repository.toggleLiaisonAck(note.id, note.parentAck)
                    .onFailure { _feedbackMessage.tryEmit(it.message ?: "Gagal mengubah status konfirmasi.") }
            }
        } else {
            localLiaisonNotes.update { list ->
                list.map { if (it.id == note.id) it.copy(parentAck = !it.parentAck, updatedAt = System.currentTimeMillis()) else it }
            }
        }
    }

    fun toggleLiaisonPin(note: LiaisonNote) {
        if (isCloudMode && repository != null) {
            viewModelScope.launch {
                repository.toggleLiaisonPin(note.id, note.isPinned)
                    .onSuccess {
                        _feedbackMessage.tryEmit(if (!note.isPinned) "Catatan disematkan di atas." else "Sematkan dilepas.")
                    }
                    .onFailure { _feedbackMessage.tryEmit(it.message ?: "Gagal memperbarui pin catatan.") }
            }
        } else {
            localLiaisonNotes.update { list ->
                list.map { if (it.id == note.id) it.copy(isPinned = !it.isPinned, updatedAt = System.currentTimeMillis()) else it }
            }
        }
    }

    fun toggleLiaisonPopup(note: LiaisonNote) {
        if (isCloudMode && repository != null) {
            viewModelScope.launch {
                repository.toggleLiaisonPopup(note.id, note.showPopup)
                    .onSuccess {
                        _feedbackMessage.tryEmit(
                            if (!note.showPopup) "Pop-up pengingat wali diaktifkan." else "Pop-up pengingat wali dimatikan."
                        )
                    }
                    .onFailure { _feedbackMessage.tryEmit(it.message ?: "Gagal memperbarui opsi pop-up.") }
            }
        } else {
            localLiaisonNotes.update { list ->
                list.map { if (it.id == note.id) it.copy(showPopup = !it.showPopup, updatedAt = System.currentTimeMillis()) else it }
            }
        }
    }

    fun sendTeacherLiaisonReply(
        note: LiaisonNote,
        message: String,
        attachmentBytes: Pair<ByteArray, String>? = null
    ) {
        val profile = (teacherProfile.value as? UiState.Success)?.data
        val teacherName = profile?.displayName ?: initialDisplayName
        if (isCloudMode && repository != null) {
            viewModelScope.launch {
                _isBusy.value = true
                repository.sendTeacherLiaisonReply(note, teacherName, message, attachmentBytes)
                    .onSuccess { _feedbackMessage.tryEmit("Balasan terkirim ke orang tua.") }
                    .onFailure { _feedbackMessage.tryEmit(it.message ?: "Gagal mengirim balasan.") }
                _isBusy.value = false
            }
        } else {
            val trimmed = message.trim()
            if (trimmed.isEmpty() && attachmentBytes == null) return
            val now = System.currentTimeMillis()
            val replyText = trimmed.ifBlank { "(Lampiran foto)" }
            val reply = LiaisonReply(
                id = "lrep_${UUID.randomUUID().toString().take(8)}",
                noteId = note.id,
                userId = "local_teacher",
                teacherUserId = "local_teacher",
                studentId = note.studentId,
                studentName = note.studentName,
                senderRole = ChatSenderRole.TEACHER.name,
                senderName = teacherName,
                message = replyText,
                createdAt = now,
                updatedAt = now
            )
            localLiaisonReplies.update { map ->
                map + (note.id to (map[note.id].orEmpty() + reply))
            }
            localLiaisonNotes.update { list ->
                list.map {
                    if (it.id == note.id) {
                        it.copy(
                            replyCount = it.replyCount + 1,
                            lastReplyPreview = replyText.take(200),
                            lastReplyAuthor = teacherName,
                            updatedAt = now
                        )
                    } else it
                }
            }
            _feedbackMessage.tryEmit("Balasan terkirim.")
        }
    }

    fun deleteLiaisonNote(noteId: String) {
        if (isCloudMode && repository != null) {
            viewModelScope.launch {
                repository.deleteLiaisonNote(noteId)
                    .onSuccess { _feedbackMessage.tryEmit("Catatan penghubung dihapus.") }
                    .onFailure { _feedbackMessage.tryEmit(it.message ?: "Gagal menghapus catatan.") }
            }
        } else {
            localLiaisonNotes.update { list -> list.filterNot { it.id == noteId } }
            _feedbackMessage.tryEmit("Catatan penghubung dihapus.")
        }
    }

    fun addCalendarNote(
        dateKey: String,
        category: CalendarNoteCategory,
        title: String,
        description: String?
    ) {
        if (isCloudMode && repository != null) {
            viewModelScope.launch {
                _isBusy.value = true
                repository.addCalendarNote(dateKey, category, title, description)
                    .onSuccess { _feedbackMessage.tryEmit("Catatan kalender disimpan.") }
                    .onFailure { _feedbackMessage.tryEmit(it.message ?: "Gagal menyimpan catatan kalender.") }
                _isBusy.value = false
            }
        } else {
            val now = System.currentTimeMillis()
            val cleanDesc = description?.trim()?.take(400)?.takeIf { it.isNotEmpty() }
            val note = CalendarNote(
                id = "cal_${UUID.randomUUID().toString().take(8)}",
                userId = "local_teacher",
                dateKey = dateKey,
                category = category.name,
                title = title.trim().take(100),
                description = cleanDesc,
                done = false,
                createdAt = now,
                updatedAt = now
            )
            localCalendarNotes.update { list -> (list + note).sortedBy { it.dateKey } }
            _feedbackMessage.tryEmit("Catatan kalender disimpan.")
        }
    }

    fun toggleCalendarNoteDone(note: CalendarNote) {
        if (note.isOfficial || (isCloudMode && currentUserId != null && note.userId != currentUserId)) {
            _feedbackMessage.tryEmit("Jadwal resmi sekolah hanya dapat diubah oleh Admin Sekolah.")
            return
        }
        if (isCloudMode && repository != null) {
            viewModelScope.launch {
                repository.toggleCalendarNoteDone(note.id, note.done)
                    .onFailure { _feedbackMessage.tryEmit(it.message ?: "Gagal memperbarui status catatan.") }
            }
        } else {
            localCalendarNotes.update { list ->
                list.map { if (it.id == note.id) it.copy(done = !it.done, updatedAt = System.currentTimeMillis()) else it }
            }
        }
    }

    fun deleteCalendarNote(noteId: String) {
        val target = (calendarNotes.value as? UiState.Success)?.data?.firstOrNull { it.id == noteId }
        if (target != null && (target.isOfficial || (isCloudMode && currentUserId != null && target.userId != currentUserId))) {
            _feedbackMessage.tryEmit("Jadwal resmi sekolah hanya dapat dihapus oleh Admin Sekolah.")
            return
        }
        if (isCloudMode && repository != null) {
            viewModelScope.launch {
                repository.deleteCalendarNote(noteId)
                    .onSuccess { _feedbackMessage.tryEmit("Catatan kalender dihapus.") }
                    .onFailure { _feedbackMessage.tryEmit(it.message ?: "Gagal menghapus catatan kalender.") }
            }
        } else {
            localCalendarNotes.update { list -> list.filterNot { it.id == noteId } }
            _feedbackMessage.tryEmit("Catatan kalender dihapus.")
        }
    }

    fun openChatForStudent(student: Student, onThreadReady: (String) -> Unit) {
        if (isCloudMode && repository != null) {
            viewModelScope.launch {
                repository.ensureChatThreadForStudent(student)
                    .onSuccess { threadId -> onThreadReady(threadId) }
                    .onFailure { _feedbackMessage.tryEmit(it.message ?: "Gagal membuka ruang chat.") }
            }
        } else {
            val threadId = "thread_${student.id}"
            val exists = localChatThreads.value.any { it.id == threadId }
            if (!exists) {
                val now = System.currentTimeMillis()
                localChatThreads.update {
                    listOf(
                        ChatThread(
                            id = threadId,
                            userId = "local_teacher",
                            studentId = student.id,
                            studentName = student.name,
                            parentName = student.parentName,
                            lastMessage = "Mulai percakapan akademik.",
                            unreadCount = 0L,
                            createdAt = now,
                            updatedAt = now
                        )
                    ) + it
                }
            }
            onThreadReady(threadId)
        }
    }

    fun sendChatMessage(threadId: String, senderRole: ChatSenderRole, text: String) {
        val profile = (teacherProfile.value as? UiState.Success)?.data
        val thread = (chatThreads.value as? UiState.Success)?.data?.firstOrNull { it.id == threadId }
        val senderName = if (senderRole == ChatSenderRole.TEACHER) {
            profile?.displayName ?: initialDisplayName
        } else {
            thread?.parentName ?: "Wali Murid"
        }
        if (isCloudMode && repository != null) {
            viewModelScope.launch {
                repository.sendChatMessage(threadId, senderRole, senderName, text)
                    .onFailure { _feedbackMessage.tryEmit(it.message ?: "Gagal mengirim pesan.") }
            }
        } else {
            val trimmed = text.trim()
            if (trimmed.isEmpty()) return
            val now = System.currentTimeMillis()
            val newMsg = ChatMessage(
                id = "msg_${UUID.randomUUID().toString().take(8)}",
                userId = "local_teacher",
                threadId = threadId,
                senderRole = senderRole.name,
                senderName = senderName,
                text = trimmed,
                createdAt = now,
                updatedAt = now
            )
            localMessagesByThread.update { map ->
                val current = map[threadId].orEmpty()
                map + (threadId to (current + newMsg))
            }
            localChatThreads.update { list ->
                val updated = list.map {
                    if (it.id == threadId) {
                        it.copy(
                            lastMessage = trimmed,
                            unreadCount = if (senderRole == ChatSenderRole.PARENT) it.unreadCount + 1L else 0L,
                            updatedAt = now
                        )
                    } else it
                }
                updated.sortedByDescending { it.updatedAt ?: 0L }
            }
        }
    }

    private fun createInitialLocalProfile(): TeacherProfile {
        val now = System.currentTimeMillis()
        return TeacherProfile(
            id = "local_teacher",
            userId = "local_teacher",
            schoolCode = "SDN-NUSANTARA-01",
            role = "teacher",
            displayName = "Ibu Ratna Wijaya, S.Pd.",
            schoolName = "SDN Nusantara 01",
            className = "Kelas 5A",
            createdAt = now,
            updatedAt = now
        )
    }

    private fun createInitialLocalStudents(): List<Student> {
        val now = System.currentTimeMillis()
        return listOf(
            Student("st_alya", "local_teacher", "", "SDN-NUSANTARA-01", "Alya Putri Rahmawati", "2026001", "Kelas 5A", "Ibu Dewi Rahma", "", AttendanceStatus.HADIR.name, 325000L, now, now),
            Student("st_budi", "local_teacher", "", "SDN-NUSANTARA-01", "Budi Santoso", "2026002", "Kelas 5A", "Ibu Sari Wulandari", "", AttendanceStatus.HADIR.name, 185000L, now, now),
            Student("st_citra", "local_teacher", "", "SDN-NUSANTARA-01", "Citra Lestari", "2026003", "Kelas 5A", "Bapak Hendra Wijaya", "", AttendanceStatus.IZIN.name, 410000L, now, now),
            Student("st_dimas", "local_teacher", "", "SDN-NUSANTARA-01", "Dimas Pratama", "2026004", "Kelas 5A", "Ibu Rina Kusuma", "", AttendanceStatus.HADIR.name, 140000L, now, now),
            Student("st_farah", "local_teacher", "", "SDN-NUSANTARA-01", "Farah Nabila Azzahra", "2026005", "Kelas 5A", "Bapak Agus Salim", "", AttendanceStatus.SAKIT.name, 275000L, now, now)
        )
    }

    private fun createInitialLocalGrades(): List<GradeRecord> {
        val now = System.currentTimeMillis()
        return listOf(
            GradeRecord("gr_1", "local_teacher", "st_alya", "Alya Putri Rahmawati", "Matematika", "UH 1 Pecahan", 92L, 100L, "Sangat teliti mengerjakan soal cerita.", now, now),
            GradeRecord("gr_2", "local_teacher", "st_budi", "Budi Santoso", "IPA", "Praktikum Fotosintesis", 88L, 100L, "Aktif berdiskusi dalam kelompok.", now, now),
            GradeRecord("gr_3", "local_teacher", "st_citra", "Citra Lestari", "B. Indonesia", "Menulis Cerita Pendek", 95L, 100L, "Tata bahasa dan imajinasi sangat baik.", now, now),
            GradeRecord("gr_4", "local_teacher", "st_dimas", "Dimas Pratama", "Matematika", "UH 1 Pecahan", 72L, 100L, "Perlu latihan tambahan penyederhanaan pecahan.", now, now),
            GradeRecord("gr_5", "local_teacher", "st_farah", "Farah Nabila Azzahra", "Pancasila", "Proyek Gotong Royong", 90L, 100L, null, now, now)
        )
    }

    private fun createInitialLocalAttendance(): List<AttendanceRecord> {
        val now = System.currentTimeMillis()
        return listOf(
            AttendanceRecord("${todayDateKey}_st_alya", "local_teacher", "st_alya", "Alya Putri Rahmawati", todayDateKey, AttendanceStatus.HADIR.name, "Scan QR 06:58 • Tepat waktu", now, now),
            AttendanceRecord("${todayDateKey}_st_budi", "local_teacher", "st_budi", "Budi Santoso", todayDateKey, AttendanceStatus.HADIR.name, "Scan QR 07:24 • Terlambat 4 mnt", now, now),
            AttendanceRecord("${todayDateKey}_st_citra", "local_teacher", "st_citra", "Citra Lestari", todayDateKey, AttendanceStatus.IZIN.name, "Acara keluarga", now, now),
            AttendanceRecord("${todayDateKey}_st_dimas", "local_teacher", "st_dimas", "Dimas Pratama", todayDateKey, AttendanceStatus.HADIR.name, "Scan QR 07:05 • Tepat waktu", now, now),
            AttendanceRecord("${todayDateKey}_st_farah", "local_teacher", "st_farah", "Farah Nabila Azzahra", todayDateKey, AttendanceStatus.SAKIT.name, "Demam ringan", now, now)
        )
    }

    private fun createInitialLocalAttendanceHistory(): List<AttendanceRecord> {
        val now = System.currentTimeMillis()
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        fun pastKey(daysAgo: Int): String {
            val c = Calendar.getInstance()
            c.add(Calendar.DAY_OF_MONTH, -daysAgo)
            return fmt.format(c.time)
        }
        val d1 = pastKey(1)
        val d2 = pastKey(2)
        val d3 = pastKey(3)
        return createInitialLocalAttendance() + listOf(
            AttendanceRecord("${d1}_st_alya", "local_teacher", "st_alya", "Alya Putri Rahmawati", d1, AttendanceStatus.HADIR.name, "Tepat waktu", now, now),
            AttendanceRecord("${d1}_st_budi", "local_teacher", "st_budi", "Budi Santoso", d1, AttendanceStatus.ALPHA.name, "Tanpa keterangan", now, now),
            AttendanceRecord("${d1}_st_citra", "local_teacher", "st_citra", "Citra Lestari", d1, AttendanceStatus.HADIR.name, "Tepat waktu", now, now),
            AttendanceRecord("${d1}_st_dimas", "local_teacher", "st_dimas", "Dimas Pratama", d1, AttendanceStatus.HADIR.name, "Scan QR 07:28 • Terlambat 8 mnt", now, now),
            AttendanceRecord("${d1}_st_farah", "local_teacher", "st_farah", "Farah Nabila Azzahra", d1, AttendanceStatus.HADIR.name, "Tepat waktu", now, now),
            AttendanceRecord("${d2}_st_alya", "local_teacher", "st_alya", "Alya Putri Rahmawati", d2, AttendanceStatus.HADIR.name, null, now, now),
            AttendanceRecord("${d2}_st_budi", "local_teacher", "st_budi", "Budi Santoso", d2, AttendanceStatus.HADIR.name, null, now, now),
            AttendanceRecord("${d2}_st_citra", "local_teacher", "st_citra", "Citra Lestari", d2, AttendanceStatus.HADIR.name, null, now, now),
            AttendanceRecord("${d2}_st_dimas", "local_teacher", "st_dimas", "Dimas Pratama", d2, AttendanceStatus.ALPHA.name, "Tidak masuk tanpa kabar", now, now),
            AttendanceRecord("${d2}_st_farah", "local_teacher", "st_farah", "Farah Nabila Azzahra", d2, AttendanceStatus.HADIR.name, null, now, now),
            AttendanceRecord("${d3}_st_alya", "local_teacher", "st_alya", "Alya Putri Rahmawati", d3, AttendanceStatus.HADIR.name, null, now, now),
            AttendanceRecord("${d3}_st_budi", "local_teacher", "st_budi", "Budi Santoso", d3, AttendanceStatus.HADIR.name, null, now, now)
        )
    }

    private fun createInitialLocalLeaveRequests(): List<AttendanceLeaveRequest> {
        val ctx = appContext
        if (ctx != null) {
            val saved = AttendanceLeaveStore.loadLocal(
                ctx,
                repository?.pb?.session?.value?.schoolCode ?: "SDN-NUSANTARA-01",
                currentUserId.orEmpty().ifBlank { "local_teacher" }
            )
            if (saved.isNotEmpty()) return saved
        }
        val now = System.currentTimeMillis()
        return listOf(
            AttendanceLeaveRequest(
                id = "lv_starter_1",
                studentId = "st_citra",
                studentName = "Citra Lestari",
                parentName = "Bapak Hendra Wijaya",
                dateKey = todayDateKey,
                requestedStatus = AttendanceStatus.IZIN,
                reason = "Mengikuti acara keluarga di luar kota, mohon izin tidak masuk hari ini.",
                status = LeaveRequestStatus.PENDING,
                createdAt = now - 1800_000L
            ),
            AttendanceLeaveRequest(
                id = "lv_starter_2",
                studentId = "st_farah",
                studentName = "Farah Nabila Azzahra",
                parentName = "Bapak Agus Salim",
                dateKey = todayDateKey,
                requestedStatus = AttendanceStatus.SAKIT,
                reason = "Demam ringan sejak tadi malam, sedang beristirahat di rumah.",
                status = LeaveRequestStatus.APPROVED,
                teacherNote = "Semoga lekas sembuh",
                createdAt = now - 5400_000L
            )
        )
    }

    private fun createInitialLocalSavings(): List<SavingsTransaction> {
        val now = System.currentTimeMillis()
        return listOf(
            SavingsTransaction("tx_1", "local_teacher", "st_alya", "Alya Putri Rahmawati", SavingsTxType.DEPOSIT.name, 50000L, "Tabungan mingguan", now, now),
            SavingsTransaction("tx_2", "local_teacher", "st_citra", "Citra Lestari", SavingsTxType.DEPOSIT.name, 25000L, "Setoran rutin Jumat", now, now),
            SavingsTransaction("tx_3", "local_teacher", "st_dimas", "Dimas Pratama", SavingsTxType.WITHDRAWAL.name, 15000L, "Keperluan alat tulis", now, now),
            SavingsTransaction("tx_4", "local_teacher", "st_budi", "Budi Santoso", SavingsTxType.DEPOSIT.name, 20000L, "Setoran harian", now, now)
        )
    }

    private fun createInitialLocalLiaisonNotes(): List<LiaisonNote> {
        val now = System.currentTimeMillis()
        val tomorrowKey = LiaisonFeatureHelpers.dateKeyDaysFromToday(1)
        return listOf(
            LiaisonNote(
                id = "ln_1",
                userId = "local_teacher",
                studentId = "all_class",
                studentName = "Semua Siswa (Kelas 5A)",
                category = LiaisonCategory.TUGAS.name,
                title = "PR Matematika Halaman 42",
                content = "Mohon pendampingan orang tua untuk latihan soal pecahan nomor 1-5, dikumpulkan besok pagi.",
                parentAck = true,
                createdAt = now,
                updatedAt = now,
                isPinned = true,
                showPopup = true,
                dueDateKey = tomorrowKey,
                checklistItems = listOf("Buku Tugas Matematika", "Penggaris & Pensil"),
                replyCount = 1,
                lastReplyPreview = "Siap Bu, nanti sore saya dampingi Alya belajar.",
                lastReplyAuthor = "Ibu Dewi Rahma",
                ackCount = 3
            ),
            LiaisonNote(
                id = "ln_2",
                userId = "local_teacher",
                studentId = "st_dimas",
                studentName = "Dimas Pratama",
                category = LiaisonCategory.PERHATIAN.name,
                title = "Pendampingan Materi Pecahan",
                content = "Dimas sangat aktif bertanya di kelas, namun perlu latihan tambahan di rumah pada penyederhanaan pecahan.",
                parentAck = false,
                createdAt = now - 3600_000L,
                updatedAt = now - 3600_000L,
                showPopup = true,
                dueDateKey = LiaisonFeatureHelpers.dateKeyDaysFromToday(2)
            ),
            LiaisonNote(
                id = "ln_3",
                userId = "local_teacher",
                studentId = "st_alya",
                studentName = "Alya Putri Rahmawati",
                category = LiaisonCategory.PRESTASI.name,
                title = "Juara 1 Lomba Membaca Puisi",
                content = "Selamat! Alya mewakili kelas 5A dan meraih nilai tertinggi pada lomba literasi sekolah.",
                parentAck = true,
                createdAt = now - 7200_000L,
                updatedAt = now - 7200_000L,
                ackCount = 1
            )
        )
    }

    private fun createInitialLocalLiaisonReplies(): Map<String, List<LiaisonReply>> {
        val now = System.currentTimeMillis()
        return mapOf(
            "ln_1" to listOf(
                LiaisonReply(
                    id = "lrep_1",
                    noteId = "ln_1",
                    userId = "parent_alya",
                    teacherUserId = "local_teacher",
                    studentId = "st_alya",
                    studentName = "Alya Putri Rahmawati",
                    senderRole = ChatSenderRole.PARENT.name,
                    senderName = "Ibu Dewi Rahma (Wali Alya)",
                    message = "Siap Bu, nanti sore saya dampingi Alya belajar.",
                    createdAt = now - 1800_000L,
                    updatedAt = now - 1800_000L
                )
            )
        )
    }

    private fun createInitialLocalLiaisonAcks(): Map<String, List<LiaisonAckRecord>> {
        val now = System.currentTimeMillis()
        return mapOf(
            "ln_1" to listOf(
                LiaisonAckRecord(
                    id = "lack_1",
                    noteId = "ln_1",
                    teacherUserId = "local_teacher",
                    studentId = "st_alya",
                    studentName = "Alya Putri Rahmawati",
                    parentName = "Ibu Dewi Rahma",
                    acknowledged = true,
                    checkedItems = listOf("Buku Tugas Matematika", "Penggaris & Pensil"),
                    quickResponse = "Siap, Terima Kasih",
                    createdAt = now - 1800_000L
                ),
                LiaisonAckRecord(
                    id = "lack_2",
                    noteId = "ln_1",
                    teacherUserId = "local_teacher",
                    studentId = "st_budi",
                    studentName = "Budi Santoso",
                    parentName = "Ibu Sari Wulandari",
                    acknowledged = true,
                    checkedItems = listOf("Buku Tugas Matematika"),
                    quickResponse = "Sudah Dikerjakan",
                    createdAt = now - 1200_000L
                ),
                LiaisonAckRecord(
                    id = "lack_3",
                    noteId = "ln_1",
                    teacherUserId = "local_teacher",
                    studentId = "st_citra",
                    studentName = "Citra Lestari",
                    parentName = "Bapak Hendra Wijaya",
                    acknowledged = true,
                    quickResponse = "Siap, Terima Kasih",
                    createdAt = now - 900_000L
                )
            ),
            "ln_3" to listOf(
                LiaisonAckRecord(
                    id = "lack_4",
                    noteId = "ln_3",
                    teacherUserId = "local_teacher",
                    studentId = "st_alya",
                    studentName = "Alya Putri Rahmawati",
                    parentName = "Ibu Dewi Rahma",
                    acknowledged = true,
                    quickResponse = "Alhamdulillah, terima kasih bimbingannya Bu",
                    createdAt = now - 600_000L
                )
            )
        )
    }

    private fun createInitialLocalCalendarNotes(): List<CalendarNote> {
        val now = System.currentTimeMillis()
        return listOf(
            CalendarNote(
                id = "cal_today",
                userId = "local_teacher",
                dateKey = todayDateKey,
                category = CalendarNoteCategory.AGENDA.name,
                title = "Evaluasi Belajar Mingguan Kelas 5A",
                description = "Cek buku penghubung dan progres latihan pecahan sebelum pulang.",
                done = false,
                createdAt = now,
                updatedAt = now
            ),
            CalendarNote(
                id = "cal_pas",
                userId = "local_teacher",
                dateKey = "2026-12-12",
                category = CalendarNoteCategory.AGENDA.name,
                title = "Pertemuan Wali Murid Kelas 5A",
                description = "Koordinasi hasil belajar semester ganjil pukul 09.00 di ruang kelas.",
                done = false,
                createdAt = now,
                updatedAt = now
            ),
            CalendarNote(
                id = "cal_rapor",
                userId = "local_teacher",
                dateKey = "2026-12-18",
                category = CalendarNoteCategory.UJIAN.name,
                title = "Batas Pengisian Nilai Rapor Ganjil",
                description = "Pastikan seluruh nilai ulangan dan catatan sikap siswa sudah masuk.",
                done = false,
                createdAt = now,
                updatedAt = now
            ),
            CalendarNote(
                id = "cal_natal",
                userId = "local_teacher",
                dateKey = "2026-12-25",
                category = CalendarNoteCategory.LIBUR.name,
                title = "Hari Raya Natal",
                description = "Hari libur nasional sekolah.",
                done = false,
                createdAt = now,
                updatedAt = now
            )
        )
    }

    private fun createInitialLocalChatThreads(): List<ChatThread> {
        val now = System.currentTimeMillis()
        return listOf(
            ChatThread("thread_st_dimas", "local_teacher", "st_dimas", "Dimas Pratama", "Ibu Rina Kusuma", "Apakah Dimas perlu latihan tambahan pecahan Bu?", 1L, now, now),
            ChatThread("thread_st_citra", "local_teacher", "st_citra", "Citra Lestari", "Bapak Hendra Wijaya", "Mohon izin Citra ada agenda keluarga hari ini.", 1L, now, now),
            ChatThread("thread_st_alya", "local_teacher", "st_alya", "Alya Putri Rahmawati", "Ibu Dewi Rahma", "Terima kasih banyak atas bimbingannya Bu Ratna.", 0L, now, now),
            ChatThread("thread_st_budi", "local_teacher", "st_budi", "Budi Santoso", "Ibu Sari Wulandari", "Baik Bu, nanti sore saya dampingi PR Budi.", 0L, now, now)
        )
    }

    private fun createInitialLocalMessages(): Map<String, List<ChatMessage>> {
        val now = System.currentTimeMillis()
        return mapOf(
            "thread_st_dimas" to listOf(
                ChatMessage("m1", "local_teacher", "thread_st_dimas", ChatSenderRole.TEACHER.name, "Ibu Ratna Wijaya, S.Pd.", "Selamat pagi Ibu Rina, berikut hasil UH 1 Matematika Dimas (nilai 72). Dimas semangat sekali belajarnya.", now, now),
                ChatMessage("m2", "local_teacher", "thread_st_dimas", ChatSenderRole.PARENT.name, "Ibu Rina Kusuma", "Apakah Dimas perlu latihan tambahan pecahan Bu?", now, now)
            ),
            "thread_st_citra" to listOf(
                ChatMessage("m3", "local_teacher", "thread_st_citra", ChatSenderRole.PARENT.name, "Bapak Hendra Wijaya", "Mohon izin Citra ada agenda keluarga hari ini.", now, now)
            ),
            "thread_st_alya" to listOf(
                ChatMessage("m4", "local_teacher", "thread_st_alya", ChatSenderRole.TEACHER.name, "Ibu Ratna Wijaya, S.Pd.", "Selamat Ibu Dewi, Alya hari ini tampil sangat percaya diri di lomba puisi.", now, now),
                ChatMessage("m5", "local_teacher", "thread_st_alya", ChatSenderRole.PARENT.name, "Ibu Dewi Rahma", "Terima kasih banyak atas bimbingannya Bu Ratna.", now, now)
            ),
            "thread_st_budi" to listOf(
                ChatMessage("m6", "local_teacher", "thread_st_budi", ChatSenderRole.TEACHER.name, "Ibu Ratna Wijaya, S.Pd.", "Selamat siang Ibu Sari, mohon cek tugas Matematika di Buku Penghubung ya Bu.", now, now),
                ChatMessage("m7", "local_teacher", "thread_st_budi", ChatSenderRole.PARENT.name, "Ibu Sari Wulandari", "Baik Bu, nanti sore saya dampingi PR Budi.", now, now)
            )
        )
    }

    private fun createDefaultSchoolBanners(): List<SchoolInfoBanner> = listOf(
        SchoolInfoBanner(
            id = "banner_1",
            badge = "PENGUMUMAN SEKOLAH",
            title = "Penilaian Akhir Semester Ganjil",
            subtitle = "Batas pengisian nilai rapor & catatan perkembangan siswa hingga 18 Desember 2026.",
            dateLabel = "Info Akademik",
            themeStyle = BannerThemeStyle.EMERALD.name,
            isActive = true,
            sortOrder = 1
        ),
        SchoolInfoBanner(
            id = "banner_2",
            badge = "AGENDA KELAS",
            title = "Pertemuan Wali Murid Kelas 5A",
            subtitle = "Koordinasi evaluasi belajar & buku penghubung bersama orang tua hari Sabtu pukul 09.00.",
            dateLabel = "Sabtu Ini • 09.00",
            themeStyle = BannerThemeStyle.SKY.name,
            isActive = true,
            sortOrder = 2
        ),
        SchoolInfoBanner(
            id = "banner_3",
            badge = "PROGRAM SEKOLAH",
            title = "Gerakan Menabung Pelajar Ceria",
            subtitle = "Catat setoran dan mutasi tabungan siswa setiap hari secara transparan untuk wali murid.",
            dateLabel = "Tabungan Siswa",
            themeStyle = BannerThemeStyle.AMBER.name,
            isActive = true,
            sortOrder = 3
        ),
        SchoolInfoBanner(
            id = "banner_4",
            badge = "INFO SUPERADMIN",
            title = "Portal Guru & Wali Terintegrasi",
            subtitle = "Terhubung ke PocketBase Multi-Tenant Sekolah Indonesia secara real-time.",
            dateLabel = "PocketBase Ready",
            themeStyle = BannerThemeStyle.TEAL.name,
            isActive = true,
            sortOrder = 4
        )
    )

    private fun createInitialLocalBillingConfig(): SchoolBillingConfig = SchoolBillingConfig(
        id = "local_bcfg",
        userId = "local_teacher",
        schoolId = "local_school",
        schoolCode = "SDN-NUSANTARA-01",
        bankName = "Bank BRI",
        accountNumber = "0051-01-002345-30-9",
        accountHolder = "Bendahara Komite SDN Nusantara 01",
        defaultSppAmount = 150000L,
        tariffs = BillingFeatureHelpers.DEFAULT_TARIFF_PRESETS,
        reminderTemplate = "Mohon kesediaan Bapak/Ibu melunasi administrasi sekolah tepat waktu sebelum tanggal jatuh tempo."
    )

    private fun createInitialLocalBillingInvoices(): List<BillingInvoice> {
        val now = System.currentTimeMillis()
        val period = BillingFeatureHelpers.currentMonthPeriodKey()
        val periodLabel = BillingFeatureHelpers.formatPeriodLabel(period)
        val due = BillingFeatureHelpers.defaultDueDateForPeriod(period)
        return listOf(
            BillingInvoice(
                id = "binv_spp_alya",
                userId = "local_teacher",
                studentId = "st_alya",
                studentName = "Alya Putri Rahmawati",
                category = BillingCategory.SPP.name,
                title = "SPP Bulan $periodLabel",
                periodKey = period,
                dueDateKey = due,
                amount = 150000L,
                paidAmount = 150000L,
                allowInstallment = false,
                status = BillingStatus.PAID.name,
                createdAt = now - 86_400_000L * 3
            ),
            BillingInvoice(
                id = "binv_spp_budi",
                userId = "local_teacher",
                studentId = "st_budi",
                studentName = "Budi Santoso",
                category = BillingCategory.SPP.name,
                title = "SPP Bulan $periodLabel",
                periodKey = period,
                dueDateKey = due,
                amount = 150000L,
                paidAmount = 0L,
                allowInstallment = false,
                status = BillingStatus.UNPAID.name,
                notes = "Menunggu verifikasi bukti transfer wali.",
                createdAt = now - 86_400_000L * 3
            ),
            BillingInvoice(
                id = "binv_gedung_dimas",
                userId = "local_teacher",
                studentId = "st_dimas",
                studentName = "Dimas Pratama",
                category = BillingCategory.UANG_GEDUNG.name,
                title = "Uang Gedung / DPP Tahun Ajaran",
                periodKey = "2026",
                dueDateKey = due,
                amount = 750000L,
                paidAmount = 350000L,
                allowInstallment = true,
                status = BillingStatus.PARTIAL.name,
                notes = "Dapat dicicil hingga akhir semester.",
                createdAt = now - 86_400_000L * 7
            ),
            BillingInvoice(
                id = "binv_lks_citra",
                userId = "local_teacher",
                studentId = "st_citra",
                studentName = "Citra Lestari",
                category = BillingCategory.BUKU_SERAGAM.name,
                title = "Paket LKS & Buku Semester",
                periodKey = period,
                dueDateKey = due,
                amount = 185000L,
                discountAmount = 50000L,
                discountReason = "Keringanan Prestasi",
                paidAmount = 0L,
                allowInstallment = false,
                status = BillingStatus.UNPAID.name,
                createdAt = now - 86_400_000L * 2
            )
        )
    }

    private fun createInitialLocalBillingPayments(): List<BillingPayment> {
        val now = System.currentTimeMillis()
        val today = todayDateKey
        return listOf(
            BillingPayment(
                id = "bpay_alya_1",
                userId = "local_teacher",
                teacherUserId = "local_teacher",
                invoiceId = "binv_spp_alya",
                studentId = "st_alya",
                studentName = "Alya Putri Rahmawati",
                amount = 150000L,
                method = BillingPaymentMethod.TRANSFER.name,
                status = BillingPaymentStatus.VERIFIED.name,
                receiptNumber = "KWT/202612/0001",
                payerName = "Ibu Dewi Rahma",
                verifiedBy = "Ibu Ratna Wijaya, S.Pd.",
                paidAtKey = today,
                createdAt = now - 86_400_000L * 2
            ),
            BillingPayment(
                id = "bpay_dimas_1",
                userId = "local_teacher",
                teacherUserId = "local_teacher",
                invoiceId = "binv_gedung_dimas",
                studentId = "st_dimas",
                studentName = "Dimas Pratama",
                amount = 350000L,
                method = BillingPaymentMethod.TUNAI.name,
                status = BillingPaymentStatus.VERIFIED.name,
                receiptNumber = "KWT/202612/0002",
                payerName = "Ibu Rina Kusuma",
                notes = "Angsuran ke-1 Uang Gedung",
                verifiedBy = "Ibu Ratna Wijaya, S.Pd.",
                paidAtKey = today,
                createdAt = now - 86_400_000L * 5
            ),
            BillingPayment(
                id = "bpay_budi_pending",
                userId = "parent_budi",
                teacherUserId = "local_teacher",
                invoiceId = "binv_spp_budi",
                studentId = "st_budi",
                studentName = "Budi Santoso",
                amount = 150000L,
                method = BillingPaymentMethod.TRANSFER.name,
                status = BillingPaymentStatus.PENDING.name,
                payerName = "Ibu Sari Wulandari",
                notes = "Transfer BRI an. Sari Wulandari",
                paidAtKey = today,
                createdAt = now - 3600_000L
            )
        )
    }

    private companion object {
        const val TAG = "TeacherPortalVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
