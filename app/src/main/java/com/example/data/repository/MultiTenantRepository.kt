package com.example.data.repository

import com.example.data.attendance.AttendanceLeaveStore
import com.example.data.attendance.AttendanceRulesStore
import com.example.data.attendance.PickupLocalStore
import com.example.data.billing.BillingFeatureHelpers
import com.example.data.billing.BillingLocalStore
import com.example.data.csv.StudentCsvRow
import com.example.data.csv.TeacherCsvRow
import com.example.data.export.SchoolSubjectsStore
import com.example.data.liaison.LiaisonFeatureHelpers
import com.example.data.liaison.LiaisonLocalEnhancementsStore
import com.example.data.model.ApprovedSchoolCredentials
import com.example.data.model.AttendanceRecord
import com.example.data.model.AttendanceRulesConfig
import com.example.data.model.AttendanceStatus
import com.example.data.model.BillingCategory
import com.example.data.model.BillingInvoice
import com.example.data.model.BillingPayment
import com.example.data.model.BillingPaymentMethod
import com.example.data.model.BillingPaymentStatus
import com.example.data.model.BillingStatus
import com.example.data.model.CalendarNote
import com.example.data.model.CalendarNoteCategory
import com.example.data.model.ChatMessage
import com.example.data.model.ChatSenderRole
import com.example.data.model.ChatThread
import com.example.data.model.ClassAttendanceProgress
import com.example.data.model.ClassDailyMonitoringSummary
import com.example.data.model.ClassPromotionReport
import com.example.data.model.CsvBatchImportReport
import com.example.data.model.GeneratedAccountCredential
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
import com.example.data.model.RegistrationStatus
import com.example.data.model.ResolvedSchoolAdminInfo
import com.example.data.model.SavingsTransaction
import com.example.data.model.SavingsTxType
import com.example.data.model.SchoolBillingConfig
import com.example.data.model.SchoolClassRoom
import com.example.data.model.SchoolDeleteReport
import com.example.data.model.SchoolInfoBanner
import com.example.data.model.SchoolMonitoringTotals
import com.example.data.model.SchoolRegistration
import com.example.data.model.SchoolSubject
import com.example.data.model.SchoolTenant
import com.example.data.model.Student
import com.example.data.model.StudentActivitySummary
import com.example.data.model.StudentBiodataHelper
import com.example.data.model.StudentBiodataInput
import com.example.data.model.StudentMonthlyAttendanceSummary
import com.example.data.model.TeacherProfile
import com.example.data.pocketbase.PocketBaseClient
import com.example.data.pocketbase.PocketBaseClient.Companion.escapeFilter
import com.example.data.pocketbase.PocketBaseClient.Companion.parseTimestampMillis
import com.example.data.pocketbase.PocketBaseException
import com.example.update.RemoteAppVersionPolicy
import org.json.JSONArray
import org.json.JSONObject
import java.security.SecureRandom
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Multi-tenant PocketBase operations for Superadmin, School Admin, and Parent roles.
 */
class MultiTenantRepository(
    val pb: PocketBaseClient
) {
    // =========================================================================
    // SUPERADMIN OPERATIONS
    // =========================================================================

    suspend fun fetchAllSchools(): Result<List<SchoolTenant>> = runCatching {
        pb.listAllRecords("schools", sort = "-created").map { it.toSchoolTenant() }
    }

    suspend fun fetchAllProfiles(): Result<List<TeacherProfile>> = runCatching {
        pb.listAllRecords("teacher_profiles", sort = "-created").map { it.toAccountProfile() }
    }

    suspend fun fetchAllStudentsCount(): Int = runCatching {
        val res = pb.listRecords("students", perPage = 1)
        res.optInt("totalItems", 0)
    }.getOrDefault(0)

    suspend fun toggleSchoolActive(schoolId: String, active: Boolean): Result<Unit> = runCatching {
        require(schoolId.isNotBlank()) { "ID sekolah tidak valid." }
        pb.updateRecord("schools", schoolId, JSONObject().put("active", active))
    }

    suspend fun fetchAppVersionPolicy(): Result<RemoteAppVersionPolicy?> = runCatching {
        val res = try {
            pb.listRecords(
                collection = "app_config",
                filter = "configKey='${escapeFilter(RemoteAppVersionPolicy.DEFAULT_CONFIG_KEY)}'",
                perPage = 1,
                includeAuth = false
            )
        } catch (e: PocketBaseException) {
            if (e.statusCode == 404) return@runCatching null
            throw e
        }
        val obj = res.optJSONArray("items")?.optJSONObject(0) ?: return@runCatching null
        RemoteAppVersionPolicy.fromJson(obj, ::parseTimestampMillis)
    }

    suspend fun saveAppVersionPolicy(
        existingId: String?,
        minVersionCode: Int,
        latestVersionCode: Int,
        latestVersionName: String,
        releaseNotes: String,
        playStoreUrl: String,
        updateEnabled: Boolean
    ): Result<RemoteAppVersionPolicy> = runCatching {
        require(minVersionCode >= 1) { "Min VersionCode minimal 1." }
        require(latestVersionCode >= minVersionCode) { "Latest VersionCode harus >= Min VersionCode." }

        val payload = JSONObject()
            .put("configKey", RemoteAppVersionPolicy.DEFAULT_CONFIG_KEY)
            .put("minVersionCode", minVersionCode)
            .put("latestVersionCode", latestVersionCode)
            .put("latestVersionName", latestVersionName.trim())
            .put("releaseNotes", releaseNotes.trim())
            .put("playStoreUrl", playStoreUrl.trim())
            .put("updateEnabled", updateEnabled)

        val resolvedId = existingId?.takeIf { it.isNotBlank() } ?: runCatching {
            val res = pb.listRecords(
                collection = "app_config",
                filter = "configKey='${escapeFilter(RemoteAppVersionPolicy.DEFAULT_CONFIG_KEY)}'",
                perPage = 1
            )
            res.optJSONArray("items")?.optJSONObject(0)?.optString("id", "").orEmpty()
        }.getOrDefault("")

        val saved = try {
            if (resolvedId.isNotBlank()) {
                pb.updateRecord("app_config", resolvedId, payload)
            } else {
                pb.createRecord("app_config", payload)
            }
        } catch (e: PocketBaseException) {
            if (e.statusCode == 404) {
                throw IllegalStateException("Tabel 'app_config' belum disinkronkan. Jalankan Sinkronisasi Database di tab Codebase terlebih dahulu.")
            }
            throw e
        }
        RemoteAppVersionPolicy.fromJson(saved, ::parseTimestampMillis)
    }

    suspend fun resetSchoolAdminPasswordBySuperadmin(
        school: SchoolTenant,
        adminProfile: TeacherProfile?,
        customPassword: String? = null,
        emailFallback: String = "",
        phoneFallback: String = "",
        displayNameFallback: String = ""
    ): Result<GeneratedAccountCredential> = runCatching {
        val targetUserId = adminProfile?.userId?.trim()?.takeIf { it.isNotBlank() }
            ?: school.ownerId.trim()
        require(targetUserId.isNotBlank()) {
            "Akun login Admin Sekolah untuk ${school.name} tidak ditemukan."
        }

        val validatedCustom = validateCustomResetPasswordOrNull(customPassword.orEmpty())
        val nextPassword = validatedCustom ?: generateSystemPassword(10)

        try {
            pb.updateRecord(
                "users",
                targetUserId,
                JSONObject()
                    .put("password", nextPassword)
                    .put("passwordConfirm", nextPassword)
            )
        } catch (e: PocketBaseException) {
            if (e.statusCode == 400 || e.statusCode == 403) {
                throw IllegalStateException(
                    "Izin reset sandi Superadmin belum aktif (${e.statusCode}). Buka tab Codebase lalu jalankan Sinkronisasi Database satu kali terlebih dahulu."
                )
            }
            throw e
        }

        if (adminProfile != null && adminProfile.id.isNotBlank()) {
            runCatching {
                pb.updateRecord(
                    "teacher_profiles",
                    adminProfile.id,
                    JSONObject()
                        .put("mustChangePassword", true)
                        .put("active", true)
                )
            }
        } else {
            runCatching {
                val profRes = pb.listRecords(
                    collection = "teacher_profiles",
                    filter = "userId='${escapeFilter(targetUserId)}'",
                    perPage = 1
                )
                val profId = profRes.optJSONArray("items")?.optJSONObject(0)?.optString("id", "").orEmpty()
                if (profId.isNotBlank()) {
                    pb.updateRecord(
                        "teacher_profiles",
                        profId,
                        JSONObject()
                            .put("mustChangePassword", true)
                            .put("active", true)
                    )
                }
            }
        }

        val resolvedName = adminProfile?.displayName?.takeIf { it.isNotBlank() }
            ?: displayNameFallback.takeIf { it.isNotBlank() }
            ?: "Admin ${school.name}"
        val resolvedEmail = adminProfile?.email?.takeIf { it.isNotBlank() }
            ?: emailFallback.trim()
        val resolvedPhone = adminProfile?.phone?.takeIf { it.isNotBlank() }
            ?: phoneFallback.trim()

        GeneratedAccountCredential(
            role = PortalRole.SCHOOL_ADMIN,
            displayName = resolvedName,
            email = resolvedEmail,
            password = nextPassword,
            phone = resolvedPhone,
            className = "Admin Sekolah",
            schoolCode = school.schoolCode
        )
    }

    suspend fun deleteSchoolCompletely(school: SchoolTenant): Result<SchoolDeleteReport> = runCatching {
        require(school.id.isNotBlank()) { "ID sekolah tidak valid." }
        val safeSchoolId = escapeFilter(school.id)
        var deletedCount = 0

        suspend fun deleteCollectionRecords(collection: String) {
            val records = try {
                pb.listAllRecords(
                    collection = collection,
                    filter = "schoolId='$safeSchoolId'"
                )
            } catch (e: PocketBaseException) {
                when (e.statusCode) {
                    404 -> emptyList()
                    400, 403 -> throw IllegalStateException(
                        "Izin hapus Superadmin pada tabel '$collection' belum aktif (HTTP ${e.statusCode}). Buka tab Codebase lalu jalankan Sinkronisasi Database satu kali terlebih dahulu."
                    )
                    else -> throw e
                }
            }
            for (rec in records) {
                val recId = rec.optString("id", "")
                if (recId.isBlank()) continue
                try {
                    pb.deleteRecord(collection, recId)
                    deletedCount++
                } catch (e: PocketBaseException) {
                    if (e.statusCode == 404) continue
                    if (e.statusCode == 400 || e.statusCode == 403) {
                        throw IllegalStateException(
                            "Izin hapus Superadmin pada tabel '$collection' belum aktif (HTTP ${e.statusCode}). Buka tab Codebase lalu jalankan Sinkronisasi Database satu kali terlebih dahulu."
                        )
                    }
                    throw e
                }
            }
        }

        // 1. Delete child records in dependency order before deleting students/profiles/school
        val orderedChildCollections = listOf(
            "chat_messages",
            "chat_threads",
            "liaison_notes",
            "attendance",
            "grades",
            "savings",
            "calendar_notes",
            "school_subjects",
            "school_classes",
            "info_banners",
            "students"
        )
        for (col in orderedChildCollections) {
            deleteCollectionRecords(col)
        }

        // 2. Collect associated userIds, scramble passwords best-effort so deleted school accounts cannot login
        val schoolProfiles = try {
            pb.listAllRecords(
                collection = "teacher_profiles",
                filter = "schoolId='$safeSchoolId'"
            )
        } catch (e: PocketBaseException) {
            if (e.statusCode == 404) emptyList() else throw e
        }

        val userIdsToLock = buildSet {
            if (school.ownerId.isNotBlank()) add(school.ownerId)
            schoolProfiles.forEach { prof ->
                val uid = prof.optString("userId", "").trim()
                if (uid.isNotBlank()) add(uid)
            }
        }
        userIdsToLock.forEach { uid ->
            runCatching {
                val lockPassword = generateSystemPassword(18)
                pb.updateRecord(
                    "users",
                    uid,
                    JSONObject()
                        .put("password", lockPassword)
                        .put("passwordConfirm", lockPassword)
                )
            }
        }

        // 3. Delete teacher_profiles belonging to this school
        for (prof in schoolProfiles) {
            val pid = prof.optString("id", "")
            if (pid.isNotBlank()) {
                pb.deleteRecord("teacher_profiles", pid)
                deletedCount++
            }
        }

        // 4. Mark any approved registration audit records best-effort
        runCatching {
            val regs = pb.listAllRecords(
                collection = "school_registrations",
                filter = "approvedSchoolId='$safeSchoolId'"
            )
            regs.forEach { reg ->
                val rid = reg.optString("id", "")
                if (rid.isNotBlank()) {
                    pb.updateRecord(
                        "school_registrations",
                        rid,
                        JSONObject()
                            .put("approvedSchoolId", "")
                            .put("reviewNote", "Sekolah dihapus permanen oleh Superadmin")
                    )
                }
            }
        }

        // 5. Delete the school tenant record itself
        pb.deleteRecord("schools", school.id)
        deletedCount++

        SchoolDeleteReport(
            schoolName = school.name,
            schoolCode = school.schoolCode,
            deletedRecordsCount = deletedCount
        )
    }

    suspend fun fetchAllInfoBanners(schoolCodeFilter: String? = null): Result<List<SchoolInfoBanner>> = runCatching {
        val filter = schoolCodeFilter?.takeIf { it.isNotBlank() }?.let {
            "schoolCode='${escapeFilter(it)}' || schoolCode=''"
        }
        pb.listAllRecords(
            collection = "info_banners",
            filter = filter,
            sort = "sortOrder"
        ).map { it.toBanner() }
    }

    suspend fun createInfoBanner(
        schoolCode: String,
        badge: String,
        title: String,
        subtitle: String,
        dateLabel: String,
        themeStyle: String,
        sortOrder: Int = 10,
        schoolId: String = ""
    ): Result<Unit> = runCatching {
        val cleanTitle = title.trim().take(100)
        val cleanBadge = badge.trim().ifBlank { "PENGUMUMAN" }.take(40)
        val cleanCode = schoolCode.trim()
        require(cleanTitle.isNotEmpty()) { "Judul pengumuman wajib diisi." }

        val resolvedSchoolId = schoolId.trim().ifBlank {
            if (cleanCode.isNotEmpty()) {
                runCatching {
                    val res = pb.listRecords(
                        collection = "schools",
                        filter = "schoolCode='${escapeFilter(cleanCode)}'",
                        perPage = 1
                    )
                    res.optJSONArray("items")?.optJSONObject(0)?.optString("id", "").orEmpty()
                }.getOrDefault("")
            } else {
                ""
            }
        }
        if (cleanCode.isNotEmpty()) {
            require(resolvedSchoolId.isNotBlank()) { "Sekolah dengan kode $cleanCode tidak ditemukan." }
        }

        val body = JSONObject()
            .put("schoolCode", cleanCode)
            .put("badge", cleanBadge)
            .put("title", cleanTitle)
            .put("subtitle", subtitle.trim().take(300))
            .put("dateLabel", dateLabel.trim().ifBlank { "Info Resmi" }.take(40))
            .put("themeStyle", themeStyle.ifBlank { "EMERALD" })
            .put("isActive", true)
            .put("sortOrder", sortOrder.coerceIn(0, 999))
        if (resolvedSchoolId.isNotBlank()) {
            body.put("schoolId", resolvedSchoolId)
        }
        pb.createRecord("info_banners", body)
    }

    suspend fun toggleBannerActive(bannerId: String, isActive: Boolean): Result<Unit> = runCatching {
        pb.updateRecord("info_banners", bannerId, JSONObject().put("isActive", isActive))
    }

    suspend fun deleteInfoBanner(bannerId: String): Result<Unit> = runCatching {
        pb.deleteRecord("info_banners", bannerId)
    }

    // =========================================================================
    // SCHOOL REGISTRATION PROPOSALS & SUPERADMIN APPROVAL
    // =========================================================================

    suspend fun submitSchoolRegistration(
        adminName: String,
        adminPhone: String,
        adminEmail: String,
        schoolName: String,
        schoolCode: String,
        npsn: String,
        city: String,
        province: String
    ): Result<SchoolRegistration> = runCatching {
        val cleanAdmin = adminName.trim().take(100)
        val cleanPhone = adminPhone.trim().filter { it.isDigit() || it == '+' }.take(30)
        val cleanEmail = adminEmail.trim().take(120)
        val cleanSchool = schoolName.trim().take(120)
        val normalizedCode = PocketBaseClient.normalizeSchoolCode(schoolCode.ifBlank { cleanSchool })

        require(cleanAdmin.length >= 2) { "Nama lengkap admin/kepala sekolah wajib diisi." }
        require(cleanPhone.count { it.isDigit() } >= 8) { "Nomor WhatsApp aktif minimal 8 digit." }
        require(cleanEmail.contains("@") && cleanEmail.contains(".")) { "Masukkan alamat email yang valid." }
        require(cleanSchool.length >= 3) { "Nama sekolah minimal 3 karakter." }

        val datePart = SimpleDateFormat("yyMMdd", Locale.US).format(Date())
        val suffix = generateRandomCodeSuffix(4)
        val regCode = "REG-$datePart-$suffix"

        val body = JSONObject()
            .put("regCode", regCode)
            .put("adminName", cleanAdmin)
            .put("adminPhone", cleanPhone)
            .put("adminEmail", cleanEmail)
            .put("schoolName", cleanSchool)
            .put("schoolCode", normalizedCode)
            .put("npsn", npsn.trim().take(20))
            .put("city", city.trim().take(80))
            .put("province", province.trim().take(80))
            .put("status", RegistrationStatus.PENDING.name)
            .put("reviewNote", "")

        pb.createRecord("school_registrations", body, includeAuth = false).toSchoolRegistration()
    }

    suspend fun fetchSchoolRegistrations(): Result<List<SchoolRegistration>> = runCatching {
        pb.listAllRecords("school_registrations", sort = "-created").map { it.toSchoolRegistration() }
    }

    suspend fun approveSchoolRegistration(
        superadminUserId: String,
        reg: SchoolRegistration
    ): Result<ApprovedSchoolCredentials> = runCatching {
        val normalizedCode = PocketBaseClient.normalizeSchoolCode(reg.schoolCode.ifBlank { reg.schoolName })
        val existingSchool = pb.listRecords(
            collection = "schools",
            filter = "schoolCode='${escapeFilter(normalizedCode)}'",
            perPage = 1
        )
        require((existingSchool.optJSONArray("items")?.length() ?: 0) == 0) {
            "Kode sekolah $normalizedCode sudah terdaftar di sistem."
        }

        val generatedPassword = generateSystemPassword(10)
        val newUserId = pb.createManagedUserAccount(
            email = reg.adminEmail,
            password = generatedPassword,
            displayName = reg.adminName,
            portalRole = PortalRole.SCHOOL_ADMIN
        )

        val schoolBody = JSONObject()
            .put("ownerId", newUserId)
            .put("schoolCode", normalizedCode)
            .put("name", reg.schoolName.trim().take(120))
            .put("npsn", reg.npsn.trim().take(20))
            .put("city", reg.city.trim().take(80))
            .put("province", reg.province.trim().take(80))
            .put("active", true)
        val createdSchool = pb.createRecord("schools", schoolBody)
        val schoolId = createdSchool.getString("id")

        val profileBody = JSONObject()
            .put("userId", newUserId)
            .put("schoolId", schoolId)
            .put("schoolCode", normalizedCode)
            .put("role", PortalRole.SCHOOL_ADMIN.raw)
            .put("displayName", reg.adminName.trim().take(100))
            .put("schoolName", reg.schoolName.trim().take(120))
            .put("className", "Admin Sekolah")
            .put("email", reg.adminEmail.trim())
            .put("createdBy", superadminUserId)
            .put("active", true)
            .put("mustChangePassword", true)
        pb.createRecord("teacher_profiles", profileBody)

        val updatedReg = pb.updateRecord(
            "school_registrations",
            reg.id,
            JSONObject()
                .put("status", RegistrationStatus.APPROVED.name)
                .put("reviewNote", "Disetujui Superadmin")
                .put("approvedSchoolId", schoolId)
                .put("approvedUserId", newUserId)
        ).toSchoolRegistration()

        ApprovedSchoolCredentials(
            registration = updatedReg,
            loginEmail = reg.adminEmail.trim(),
            generatedPassword = generatedPassword,
            schoolCode = normalizedCode,
            schoolId = schoolId
        )
    }

    suspend fun rejectSchoolRegistration(
        regId: String,
        reason: String
    ): Result<Unit> = runCatching {
        val cleanReason = reason.trim().ifBlank { "Ditolak oleh Superadmin" }.take(300)
        pb.updateRecord(
            "school_registrations",
            regId,
            JSONObject()
                .put("status", RegistrationStatus.REJECTED.name)
                .put("reviewNote", cleanReason)
        )
    }

    private fun generateRandomCodeSuffix(length: Int): String {
        val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        val rnd = SecureRandom()
        return buildString(length) {
            repeat(length) { append(chars[rnd.nextInt(chars.length)]) }
        }
    }

    private fun generateSystemPassword(length: Int): String {
        val upper = "ABCDEFGHJKLMNPQRSTUVWXYZ"
        val lower = "abcdefghijkmnopqrstuvwxyz"
        val digits = "23456789"
        val symbols = "@#$"
        val all = upper + lower + digits + symbols
        val rnd = SecureRandom()
        val chars = mutableListOf(
            upper[rnd.nextInt(upper.length)],
            lower[rnd.nextInt(lower.length)],
            digits[rnd.nextInt(digits.length)],
            symbols[rnd.nextInt(symbols.length)]
        )
        while (chars.size < length) {
            chars.add(all[rnd.nextInt(all.length)])
        }
        for (i in chars.indices.reversed()) {
            val j = rnd.nextInt(i + 1)
            val tmp = chars[i]
            chars[i] = chars[j]
            chars[j] = tmp
        }
        return chars.joinToString("")
    }

    // =========================================================================
    // SCHOOL ADMIN OPERATIONS
    // =========================================================================

    suspend fun fetchSchoolByContext(schoolId: String, ownerId: String): Result<SchoolTenant?> = runCatching {
        val filter = if (schoolId.isNotBlank()) {
            "id='${escapeFilter(schoolId)}'"
        } else {
            "ownerId='${escapeFilter(ownerId)}'"
        }
        val res = pb.listRecords("schools", filter = filter, perPage = 1)
        res.optJSONArray("items")?.optJSONObject(0)?.toSchoolTenant()
    }

    suspend fun updateSchoolDetails(
        schoolId: String,
        name: String,
        npsn: String,
        city: String,
        province: String,
        headerSubtitle: String = "",
        address: String = "",
        phone: String = "",
        principalName: String = "",
        principalNip: String = "",
        logoBase64: String = ""
    ): Result<Unit> = runCatching {
        val cleanName = name.trim().take(120)
        require(cleanName.length >= 3) { "Nama sekolah minimal 3 karakter." }
        val payload = JSONObject()
            .put("name", cleanName)
            .put("npsn", npsn.trim().take(20))
            .put("city", city.trim().take(80))
            .put("province", province.trim().take(80))
            .put("headerSubtitle", headerSubtitle.trim().take(120))
            .put("address", address.trim().take(240))
            .put("phone", phone.trim().take(40))
            .put("principalName", principalName.trim().take(120))
            .put("principalNip", principalNip.trim().take(40))
            .put("logoBase64", logoBase64.take(120_000))
        pb.updateRecord("schools", schoolId, payload)
    }

    suspend fun fetchSchoolProfiles(schoolId: String): Result<List<TeacherProfile>> = runCatching {
        if (schoolId.isBlank()) return@runCatching emptyList()
        pb.listAllRecords(
            collection = "teacher_profiles",
            filter = "schoolId='${escapeFilter(schoolId)}'",
            sort = "-created"
        ).map { it.toAccountProfile() }
    }

    suspend fun fetchSchoolStudents(schoolId: String): Result<List<Student>> = runCatching {
        if (schoolId.isBlank()) return@runCatching emptyList()
        pb.listAllRecords(
            collection = "students",
            filter = "schoolId='${escapeFilter(schoolId)}'",
            sort = "name"
        ).map { it.toStudent() }
    }

    suspend fun fetchSchoolClasses(schoolId: String): Result<List<SchoolClassRoom>> = runCatching {
        if (schoolId.isBlank()) return@runCatching emptyList()
        pb.listAllRecords(
            collection = "school_classes",
            filter = "schoolId='${escapeFilter(schoolId)}'",
            sort = "className"
        ).map { it.toSchoolClassRoom() }
    }

    suspend fun fetchSchoolAttendanceByDate(
        schoolId: String,
        dateKey: String
    ): Result<List<AttendanceRecord>> = runCatching {
        if (schoolId.isBlank() || dateKey.isBlank()) return@runCatching emptyList()
        pb.listAllRecords(
            collection = "attendance",
            filter = "schoolId='${escapeFilter(schoolId)}' && dateKey='${escapeFilter(dateKey)}'",
            sort = "studentName"
        ).map { it.toAttendanceRecord() }
    }

    suspend fun fetchSchoolAttendanceByMonth(
        schoolId: String,
        yearMonth: String
    ): Result<List<AttendanceRecord>> = runCatching {
        val cleanYm = yearMonth.trim()
        if (schoolId.isBlank() || !Regex("^[0-9]{4}-[0-9]{2}$").matches(cleanYm)) {
            return@runCatching emptyList()
        }
        val startKey = "$cleanYm-01"
        val endKey = "$cleanYm-31"
        pb.listAllRecords(
            collection = "attendance",
            filter = "schoolId='${escapeFilter(schoolId)}' && dateKey >= '${escapeFilter(startKey)}' && dateKey <= '${escapeFilter(endKey)}'",
            sort = "dateKey"
        ).map { it.toAttendanceRecord() }
    }

    fun buildMonthlyAttendanceReport(
        students: List<Student>,
        attendanceRecords: List<AttendanceRecord>,
        classNameFilter: String = ""
    ): List<StudentMonthlyAttendanceSummary> {
        val activeStudents = students.filter {
            !it.className.trim().startsWith("Alumni", ignoreCase = true)
        }
        val targetStudents = if (classNameFilter.isBlank()) {
            activeStudents
        } else {
            activeStudents.filter { it.className.equals(classNameFilter.trim(), ignoreCase = true) }
        }
        val byStudent = attendanceRecords.groupBy { it.studentId }
        return targetStudents
            .sortedWith(compareBy<Student> { it.className.lowercase() }.thenBy { it.name.lowercase() })
            .map { st ->
                val recs = byStudent[st.id].orEmpty()
                // Deduplicate same dateKey in case of multiple updates
                val deduped = recs.associateBy { it.dateKey }.values
                var h = 0
                var s = 0
                var i = 0
                var a = 0
                deduped.forEach { rec ->
                    when (AttendanceStatus.fromRaw(rec.status)) {
                        AttendanceStatus.HADIR -> h++
                        AttendanceStatus.SAKIT -> s++
                        AttendanceStatus.IZIN -> i++
                        AttendanceStatus.ALPHA -> a++
                        AttendanceStatus.BELUM -> Unit
                    }
                }
                StudentMonthlyAttendanceSummary(
                    student = st,
                    hadirCount = h,
                    sakitCount = s,
                    izinCount = i,
                    alphaCount = a
                )
            }
    }

    fun buildCrossClassMonitoringSummary(
        dateKey: String,
        classes: List<SchoolClassRoom>,
        teachers: List<TeacherProfile>,
        students: List<Student>,
        attendanceRecords: List<AttendanceRecord>
    ): Pair<SchoolMonitoringTotals, List<ClassDailyMonitoringSummary>> {
        val activeStudents = students.filter {
            !it.className.trim().startsWith("Alumni", ignoreCase = true)
        }
        val activeRegisteredClasses = classes.filter {
            !it.className.trim().startsWith("Alumni", ignoreCase = true)
        }
        val attendanceMap = attendanceRecords.associateBy { it.studentId }
        val teachersById = teachers.associateBy { it.userId }
        val studentsByClassKey = activeStudents.groupBy { it.className.trim().lowercase() }

        val registeredKeys = activeRegisteredClasses.map { it.className.trim().lowercase() }.toSet()
        val extraClassEntries = activeStudents
            .map { it.className.trim() }
            .filter { it.isNotEmpty() && !registeredKeys.contains(it.lowercase()) }
            .distinctBy { it.lowercase() }
            .map { rawClass ->
                val classStudents = studentsByClassKey[rawClass.lowercase()].orEmpty()
                val inferredTeacher = classStudents
                    .mapNotNull { teachersById[it.userId] }
                    .firstOrNull()
                    ?: teachers.firstOrNull { it.className.equals(rawClass, ignoreCase = true) }
                SchoolClassRoom(
                    id = "unregistered_${rawClass.lowercase()}",
                    className = rawClass,
                    academicYear = "",
                    teacherUserId = inferredTeacher?.userId.orEmpty(),
                    teacherName = inferredTeacher?.displayName.orEmpty(),
                    active = true
                )
            }

        val allClasses = (activeRegisteredClasses + extraClassEntries).sortedBy { it.className.lowercase() }
        val summaries = allClasses.map { cls ->
            val classKey = cls.className.trim().lowercase()
            val classStudents = studentsByClassKey[classKey].orEmpty()
                .sortedBy { it.name.lowercase() }
            val resolvedTeacher = teachersById[cls.teacherUserId]
                ?: teachers.firstOrNull { it.className.equals(cls.className, ignoreCase = true) }
            val teacherName = cls.teacherName.ifBlank { resolvedTeacher?.displayName.orEmpty() }
            val teacherPhone = resolvedTeacher?.phone.orEmpty()

            var hadir = 0
            var sakit = 0
            var izin = 0
            var alpha = 0
            var belum = 0
            val classAttMap = mutableMapOf<String, AttendanceRecord>()

            classStudents.forEach { st ->
                val rec = attendanceMap[st.id]
                if (rec != null) {
                    classAttMap[st.id] = rec
                    when (AttendanceStatus.fromRaw(rec.status)) {
                        AttendanceStatus.HADIR -> hadir++
                        AttendanceStatus.SAKIT -> sakit++
                        AttendanceStatus.IZIN -> izin++
                        AttendanceStatus.ALPHA -> alpha++
                        AttendanceStatus.BELUM -> belum++
                    }
                } else {
                    belum++
                }
            }

            val totalStudents = classStudents.size
            val marked = hadir + sakit + izin + alpha
            val progress = when {
                totalStudents == 0 -> ClassAttendanceProgress.NO_STUDENTS
                marked == 0 -> ClassAttendanceProgress.NOT_TAKEN
                marked < totalStudents -> ClassAttendanceProgress.PARTIAL
                else -> ClassAttendanceProgress.COMPLETE
            }
            val totalSavings = classStudents.sumOf { it.savingsBalance }
            val avgSavings = if (totalStudents > 0) totalSavings / totalStudents else 0L

            ClassDailyMonitoringSummary(
                classId = cls.id,
                className = cls.className,
                academicYear = cls.academicYear,
                teacherUserId = cls.teacherUserId.ifBlank { resolvedTeacher?.userId.orEmpty() },
                teacherName = teacherName,
                teacherPhone = teacherPhone,
                totalStudents = totalStudents,
                hadirCount = hadir,
                sakitCount = sakit,
                izinCount = izin,
                alphaCount = alpha,
                belumCount = belum,
                totalSavings = totalSavings,
                averageSavings = avgSavings,
                progress = progress,
                students = classStudents,
                attendanceByStudentId = classAttMap
            )
        }

        val totals = SchoolMonitoringTotals(
            dateKey = dateKey,
            totalClasses = summaries.count { it.totalStudents > 0 },
            completeClasses = summaries.count { it.progress == ClassAttendanceProgress.COMPLETE },
            partialClasses = summaries.count { it.progress == ClassAttendanceProgress.PARTIAL },
            notTakenClasses = summaries.count { it.progress == ClassAttendanceProgress.NOT_TAKEN },
            totalStudents = summaries.sumOf { it.totalStudents },
            totalHadir = summaries.sumOf { it.hadirCount },
            totalSakit = summaries.sumOf { it.sakitCount },
            totalIzin = summaries.sumOf { it.izinCount },
            totalAlpha = summaries.sumOf { it.alphaCount },
            totalBelum = summaries.sumOf { it.belumCount },
            totalSavings = summaries.sumOf { it.totalSavings }
        )

        return totals to summaries
    }

    suspend fun upsertSchoolClass(
        school: SchoolTenant,
        className: String,
        academicYear: String,
        teacher: TeacherProfile?,
        existingClassId: String? = null
    ): Result<SchoolClassRoom> = runCatching {
        val cleanClass = className.trim().take(50)
        val cleanYear = academicYear.trim().ifBlank { "2025/2026" }.take(30)
        require(cleanClass.isNotEmpty()) { "Nama kelas wajib diisi." }

        val payload = JSONObject()
            .put("schoolId", school.id)
            .put("schoolCode", school.schoolCode)
            .put("className", cleanClass)
            .put("academicYear", cleanYear)
            .put("teacherUserId", teacher?.userId.orEmpty())
            .put("teacherName", teacher?.displayName.orEmpty().take(100))
            .put("active", true)

        val saved = if (!existingClassId.isNullOrBlank()) {
            pb.updateRecord("school_classes", existingClassId, payload).toSchoolClassRoom()
        } else {
            val existingRes = runCatching {
                pb.listRecords(
                    collection = "school_classes",
                    filter = "schoolId='${escapeFilter(school.id)}' && className='${escapeFilter(cleanClass)}'",
                    perPage = 1
                )
            }.getOrNull()
            val existingObj = existingRes?.optJSONArray("items")?.optJSONObject(0)
            if (existingObj != null) {
                pb.updateRecord("school_classes", existingObj.getString("id"), payload).toSchoolClassRoom()
            } else {
                pb.createRecord("school_classes", payload).toSchoolClassRoom()
            }
        }

        if (teacher != null && teacher.id.isNotBlank()) {
            runCatching {
                pb.updateRecord(
                    "teacher_profiles",
                    teacher.id,
                    JSONObject().put("className", cleanClass)
                )
            }
            // Re-assign existing students of this class to the newly assigned homeroom teacher
            runCatching {
                val classStudents = pb.listAllRecords(
                    collection = "students",
                    filter = "schoolId='${escapeFilter(school.id)}' && className='${escapeFilter(cleanClass)}'"
                ).map { it.toStudent() }
                classStudents.forEach { st ->
                    if (st.userId != teacher.userId) {
                        pb.updateRecord("students", st.id, JSONObject().put("userId", teacher.userId))
                    }
                }
            }
        }

        saved
    }

    suspend fun assignStudentsToClass(
        classRoom: SchoolClassRoom,
        studentIds: List<String>
    ): Result<Int> = runCatching {
        var updated = 0
        studentIds.distinct().forEach { sid ->
            val body = JSONObject().put("className", classRoom.className)
            if (classRoom.teacherUserId.isNotBlank()) {
                body.put("userId", classRoom.teacherUserId)
            }
            pb.updateRecord("students", sid, body)
            updated++
        }
        updated
    }

    suspend fun deleteSchoolClass(classId: String): Result<Unit> = runCatching {
        pb.deleteRecord("school_classes", classId)
    }

    suspend fun promoteOrGraduateClassStudents(
        school: SchoolTenant,
        sourceClass: SchoolClassRoom?,
        sourceClassName: String,
        selectedStudentIds: Set<String>,
        allClassStudents: List<Student>,
        isGraduation: Boolean,
        targetClassName: String,
        newAcademicYear: String,
        existingClasses: List<SchoolClassRoom>,
        existingTeachers: List<TeacherProfile>,
        fallbackAdminUid: String,
        updateClassAcademicYear: Boolean = true
    ): Result<ClassPromotionReport> = runCatching {
        val cleanTarget = targetClassName.trim().take(50)
        val cleanYear = newAcademicYear.trim().take(30)
        require(cleanTarget.isNotEmpty()) {
            if (isGraduation) "Label kelulusan/alumni wajib diisi." else "Nama kelas tujuan wajib diisi."
        }
        require(allClassStudents.isNotEmpty()) { "Tidak ada siswa di kelas $sourceClassName." }
        if (!isGraduation) {
            require(!cleanTarget.equals(sourceClassName.trim(), ignoreCase = true)) {
                "Kelas tujuan harus berbeda dari kelas asal ($sourceClassName)."
            }
        }

        val targetTeacherUid: String = if (isGraduation) {
            fallbackAdminUid
        } else {
            val matchedTargetClass = existingClasses.firstOrNull {
                it.className.equals(cleanTarget, ignoreCase = true)
            }
            val matchedTeacher = existingTeachers.firstOrNull {
                it.userId == matchedTargetClass?.teacherUserId ||
                    it.className.equals(cleanTarget, ignoreCase = true)
            }
            if (matchedTargetClass == null) {
                runCatching {
                    pb.createRecord(
                        "school_classes",
                        JSONObject()
                            .put("schoolId", school.id)
                            .put("schoolCode", school.schoolCode)
                            .put("className", cleanTarget)
                            .put("academicYear", cleanYear.ifBlank { "2026/2027" })
                            .put("teacherUserId", matchedTeacher?.userId.orEmpty())
                            .put("teacherName", matchedTeacher?.displayName.orEmpty().take(100))
                            .put("active", true)
                    )
                }
            } else if (updateClassAcademicYear && cleanYear.isNotBlank()) {
                runCatching {
                    pb.updateRecord(
                        "school_classes",
                        matchedTargetClass.id,
                        JSONObject().put("academicYear", cleanYear)
                    )
                }
            }
            matchedTargetClass?.teacherUserId?.ifBlank { null }
                ?: matchedTeacher?.userId
                ?: fallbackAdminUid
        }

        var promotedCount = 0
        var retainedCount = 0

        allClassStudents.forEach { st ->
            if (selectedStudentIds.contains(st.id)) {
                val body = JSONObject()
                    .put("className", cleanTarget)
                    .put("attendanceToday", AttendanceStatus.BELUM.name)
                if (targetTeacherUid.isNotBlank()) {
                    body.put("userId", targetTeacherUid)
                }
                pb.updateRecord("students", st.id, body)

                if (targetTeacherUid.isNotBlank() && targetTeacherUid != st.userId) {
                    runCatching {
                        val threads = pb.listAllRecords(
                            collection = "chat_threads",
                            filter = "schoolId='${escapeFilter(school.id)}' && studentId='${escapeFilter(st.id)}'"
                        )
                        threads.forEach { th ->
                            pb.updateRecord(
                                "chat_threads",
                                th.getString("id"),
                                JSONObject().put("userId", targetTeacherUid)
                            )
                        }
                    }
                }
                promotedCount++
            } else {
                retainedCount++
            }
        }

        if (updateClassAcademicYear &&
            cleanYear.isNotBlank() &&
            !isGraduation &&
            sourceClass != null &&
            !sourceClass.id.startsWith("unregistered_")
        ) {
            runCatching {
                pb.updateRecord(
                    "school_classes",
                    sourceClass.id,
                    JSONObject().put("academicYear", cleanYear)
                )
            }
        }

        ClassPromotionReport(
            promotedCount = promotedCount,
            retainedCount = retainedCount,
            targetLabel = cleanTarget,
            academicYear = cleanYear,
            isGraduation = isGraduation
        )
    }

    suspend fun rolloverSchoolAcademicYear(
        classIds: List<String>,
        newAcademicYear: String
    ): Result<Int> = runCatching {
        val cleanYear = newAcademicYear.trim().take(30)
        require(cleanYear.isNotEmpty()) { "Tahun ajaran baru wajib diisi." }
        var updated = 0
        classIds.distinct()
            .filter { it.isNotBlank() && !it.startsWith("unregistered_") }
            .forEach { cid ->
                pb.updateRecord("school_classes", cid, JSONObject().put("academicYear", cleanYear))
                updated++
            }
        updated
    }

    suspend fun createTeacherBySchoolAdmin(
        adminUid: String,
        school: SchoolTenant,
        displayName: String,
        email: String,
        password: String,
        className: String
    ): Result<Unit> = runCatching {
        createTeacherAutoAccount(
            adminUid = adminUid,
            school = school,
            displayName = displayName,
            email = email,
            phone = "",
            className = className,
            customPassword = password
        ).getOrThrow()
    }

    suspend fun createTeacherAutoAccount(
        adminUid: String,
        school: SchoolTenant,
        displayName: String,
        email: String,
        phone: String,
        className: String,
        customPassword: String? = null
    ): Result<GeneratedAccountCredential> = runCatching {
        val cleanName = displayName.trim().take(100)
        val cleanClass = className.trim().ifBlank { "Kelas Umum" }.take(50)
        val cleanPhone = phone.trim().filter { it.isDigit() || it == '+' }.take(30)
        require(cleanName.isNotEmpty()) { "Nama lengkap guru wajib diisi." }

        val resolvedPassword = customPassword?.takeIf { it.isNotBlank() }?.also {
            require(it.length >= 8) { "Kata sandi minimal 8 karakter." }
        } ?: generateReadableTeacherPassword()

        val normalizedManualEmail = normalizeTeacherEmailInput(email)
        val candidateEmails = if (normalizedManualEmail.isNotBlank()) {
            listOf(normalizedManualEmail)
        } else {
            val schoolExistingEmails = runCatching {
                pb.listAllRecords(
                    collection = "teacher_profiles",
                    filter = "schoolId='${escapeFilter(school.id)}'"
                ).mapNotNull { obj -> obj.optString("email", "").trim().takeIf { it.isNotBlank() } }.toSet()
            }.getOrDefault(emptySet())
            buildTeacherCandidateEmails(
                displayName = cleanName,
                existingEmails = schoolExistingEmails
            )
        }

        var resolvedEmail = ""
        var newUserId = ""
        var lastDuplicateError: PocketBaseException? = null
        for (candidate in candidateEmails) {
            try {
                newUserId = pb.createManagedUserAccount(
                    email = candidate,
                    password = resolvedPassword,
                    displayName = cleanName,
                    portalRole = PortalRole.TEACHER
                )
                resolvedEmail = candidate
                break
            } catch (e: PocketBaseException) {
                if (normalizedManualEmail.isBlank() && isDuplicateEmailError(e)) {
                    lastDuplicateError = e
                    continue
                }
                throw e
            }
        }
        if (newUserId.isBlank() || resolvedEmail.isBlank()) {
            throw lastDuplicateError ?: IllegalStateException(
                "Username otomatis untuk $cleanName penuh. Silakan isi email atau username unik secara manual."
            )
        }

        val profileBody = JSONObject()
            .put("userId", newUserId)
            .put("schoolId", school.id)
            .put("schoolCode", school.schoolCode)
            .put("role", PortalRole.TEACHER.raw)
            .put("displayName", cleanName)
            .put("schoolName", school.name)
            .put("className", cleanClass)
            .put("email", resolvedEmail)
            .put("phone", cleanPhone)
            .put("createdBy", adminUid)
            .put("active", true)
            .put("mustChangePassword", true)
        pb.createRecord("teacher_profiles", profileBody)

        // Ensure class exists in school_classes and link teacher if empty
        runCatching {
            val existingRes = pb.listRecords(
                collection = "school_classes",
                filter = "schoolId='${escapeFilter(school.id)}' && className='${escapeFilter(cleanClass)}'",
                perPage = 1
            )
            val existingObj = existingRes.optJSONArray("items")?.optJSONObject(0)
            if (existingObj == null) {
                pb.createRecord(
                    "school_classes",
                    JSONObject()
                        .put("schoolId", school.id)
                        .put("schoolCode", school.schoolCode)
                        .put("className", cleanClass)
                        .put("academicYear", "2025/2026")
                        .put("teacherUserId", newUserId)
                        .put("teacherName", cleanName)
                        .put("active", true)
                )
            } else if (existingObj.optString("teacherUserId").isBlank()) {
                pb.updateRecord(
                    "school_classes",
                    existingObj.getString("id"),
                    JSONObject()
                        .put("teacherUserId", newUserId)
                        .put("teacherName", cleanName)
                )
            }
        }

        GeneratedAccountCredential(
            role = PortalRole.TEACHER,
            displayName = cleanName,
            email = resolvedEmail,
            password = resolvedPassword,
            phone = cleanPhone,
            className = cleanClass,
            schoolCode = school.schoolCode
        )
    }

    suspend fun createStudentBySchoolAdmin(
        school: SchoolTenant,
        teacherUserId: String,
        studentName: String,
        nis: String,
        className: String,
        parentName: String,
        initialSavings: Long = 0L,
        biodata: StudentBiodataInput = StudentBiodataInput()
    ): Result<Student> = runCatching {
        val cleanName = studentName.trim().take(100)
        val cleanNis = nis.trim().take(30)
        val cleanClass = className.trim().take(50)
        val cleanParent = parentName.trim().take(100)
        require(cleanName.isNotEmpty() && cleanNis.isNotEmpty() && cleanClass.isNotEmpty() && cleanParent.isNotEmpty()) {
            "Nama siswa, NIS, kelas, dan nama orang tua wajib diisi."
        }
        val body = JSONObject()
            .put("userId", teacherUserId)
            .put("schoolId", school.id)
            .put("schoolCode", school.schoolCode)
            .put("name", cleanName)
            .put("nis", cleanNis)
            .put("className", cleanClass)
            .put("parentName", cleanParent)
            .put("attendanceToday", AttendanceStatus.BELUM.name)
            .put("savingsBalance", initialSavings.coerceAtLeast(0L))
            .putBiodata(biodata, cleanClass)

        val created = pb.createRecord("students", body).toStudent()

        // Ensure school_classes entry exists for this class
        runCatching {
            val existingRes = pb.listRecords(
                collection = "school_classes",
                filter = "schoolId='${escapeFilter(school.id)}' && className='${escapeFilter(cleanClass)}'",
                perPage = 1
            )
            if ((existingRes.optJSONArray("items")?.length() ?: 0) == 0) {
                pb.createRecord(
                    "school_classes",
                    JSONObject()
                        .put("schoolId", school.id)
                        .put("schoolCode", school.schoolCode)
                        .put("className", cleanClass)
                        .put("academicYear", "2025/2026")
                        .put("active", true)
                )
            }
        }

        // Ensure chat thread for teacher & parent
        runCatching {
            pb.createRecord(
                "chat_threads",
                JSONObject()
                    .put("userId", teacherUserId)
                    .put("schoolId", school.id)
                    .put("studentId", created.id)
                    .put("studentName", cleanName)
                    .put("parentName", cleanParent)
                    .put("lastMessage", "Ruang komunikasi guru & wali murid dibuka.")
                    .put("unreadCount", 0)
            )
        }
        created
    }

    suspend fun createParentAutoAccountAndLinkStudent(
        adminUid: String,
        school: SchoolTenant,
        parentName: String,
        email: String,
        phone: String,
        targetStudent: Student,
        customPassword: String? = null
    ): Result<GeneratedAccountCredential> = runCatching {
        val cleanParent = parentName.trim().take(100)
        val cleanPhone = phone.trim().filter { it.isDigit() || it == '+' }.take(30)
        require(cleanParent.isNotEmpty()) { "Nama orang tua / wali wajib diisi." }

        val resolvedEmail = email.trim().take(120).ifBlank {
            generateAutoEmail(
                prefix = "wali",
                nameHint = targetStudent.nis.ifBlank { cleanParent },
                schoolCode = school.schoolCode
            )
        }
        val resolvedPassword = customPassword?.takeIf { it.isNotBlank() }?.also {
            require(it.length >= 8) { "Kata sandi minimal 8 karakter." }
        } ?: generateSystemPassword(10)

        val parentUserId = pb.createManagedUserAccount(
            email = resolvedEmail,
            password = resolvedPassword,
            displayName = cleanParent,
            portalRole = PortalRole.PARENT
        )

        val profileBody = JSONObject()
            .put("userId", parentUserId)
            .put("schoolId", school.id)
            .put("schoolCode", school.schoolCode)
            .put("role", PortalRole.PARENT.raw)
            .put("displayName", cleanParent)
            .put("schoolName", school.name)
            .put("className", targetStudent.className.ifBlank { "Wali Murid" })
            .put("email", resolvedEmail)
            .put("phone", cleanPhone)
            .put("linkedStudentId", targetStudent.id)
            .put("createdBy", adminUid)
            .put("active", true)
            .put("mustChangePassword", true)
        pb.createRecord("teacher_profiles", profileBody)

        pb.updateRecord(
            "students",
            targetStudent.id,
            JSONObject()
                .put("parentUserId", parentUserId)
                .put("parentName", cleanParent)
        )

        GeneratedAccountCredential(
            role = PortalRole.PARENT,
            displayName = cleanParent,
            email = resolvedEmail,
            password = resolvedPassword,
            phone = cleanPhone,
            className = targetStudent.className,
            studentName = targetStudent.name,
            schoolCode = school.schoolCode
        )
    }

    suspend fun createParentAccountAndLinkStudent(
        adminUid: String,
        school: SchoolTenant,
        parentName: String,
        email: String,
        password: String,
        targetStudent: Student
    ): Result<Unit> = runCatching {
        createParentAutoAccountAndLinkStudent(
            adminUid = adminUid,
            school = school,
            parentName = parentName,
            email = email,
            phone = "",
            targetStudent = targetStudent,
            customPassword = password
        ).getOrThrow()
    }

    suspend fun importTeachersCsv(
        adminUid: String,
        school: SchoolTenant,
        rows: List<TeacherCsvRow>
    ): Result<CsvBatchImportReport> = runCatching {
        require(rows.isNotEmpty()) { "Data CSV guru kosong." }
        val credentials = mutableListOf<GeneratedAccountCredential>()
        val errors = mutableListOf<String>()
        var successCount = 0

        for (row in rows) {
            val res = createTeacherAutoAccount(
                adminUid = adminUid,
                school = school,
                displayName = row.displayName,
                email = row.email,
                phone = row.phone,
                className = row.className
            )
            res.onSuccess { cred ->
                successCount++
                credentials.add(cred)
            }.onFailure { err ->
                errors.add("Baris ${row.rowNumber} (${row.displayName}): ${err.message ?: "Gagal"}")
            }
        }

        CsvBatchImportReport(
            totalRows = rows.size,
            successCount = successCount,
            skippedCount = rows.size - successCount,
            errors = errors,
            createdCredentials = credentials
        )
    }

    suspend fun importStudentsAndParentsCsv(
        adminUid: String,
        school: SchoolTenant,
        rows: List<StudentCsvRow>,
        existingTeachers: List<TeacherProfile>,
        existingClasses: List<SchoolClassRoom>,
        autoCreateParents: Boolean
    ): Result<CsvBatchImportReport> = runCatching {
        require(rows.isNotEmpty()) { "Data CSV siswa kosong." }
        val credentials = mutableListOf<GeneratedAccountCredential>()
        val errors = mutableListOf<String>()
        var successCount = 0

        for (row in rows) {
            val classTeacherId = existingClasses
                .firstOrNull { it.className.equals(row.className, ignoreCase = true) && it.teacherUserId.isNotBlank() }
                ?.teacherUserId
                ?: existingTeachers.firstOrNull { it.className.equals(row.className, ignoreCase = true) }?.userId
                ?: existingTeachers.firstOrNull()?.userId
                ?: adminUid

            val studentRes = createStudentBySchoolAdmin(
                school = school,
                teacherUserId = classTeacherId,
                studentName = row.studentName,
                nis = row.nis,
                className = row.className,
                parentName = row.parentName,
                initialSavings = row.initialSavings,
                biodata = StudentBiodataInput(
                    jenjang = row.jenjang,
                    gender = row.gender,
                    nik = row.nik,
                    noKk = row.noKk,
                    nisn = row.nisn,
                    birthPlace = row.birthPlace,
                    birthDate = row.birthDate,
                    motherName = row.motherName,
                    address = row.address,
                    district = row.district
                )
            )

            studentRes.onSuccess { student ->
                successCount++
                if (autoCreateParents) {
                    createParentAutoAccountAndLinkStudent(
                        adminUid = adminUid,
                        school = school,
                        parentName = row.parentName,
                        email = row.parentEmail,
                        phone = row.parentPhone,
                        targetStudent = student
                    ).onSuccess { cred ->
                        credentials.add(cred)
                    }.onFailure { pErr ->
                        errors.add("Baris ${row.rowNumber} akun wali (${row.studentName}): ${pErr.message ?: "Gagal"}")
                    }
                }
            }.onFailure { err ->
                errors.add("Baris ${row.rowNumber} (${row.studentName}): ${err.message ?: "Gagal"}")
            }
        }

        CsvBatchImportReport(
            totalRows = rows.size,
            successCount = successCount,
            skippedCount = rows.size - successCount,
            errors = errors,
            createdCredentials = credentials
        )
    }

    private fun generateAutoEmail(prefix: String, nameHint: String, schoolCode: String): String {
        val slug = nameHint.lowercase()
            .replace(Regex("[^a-z0-9]+"), ".")
            .trim('.')
            .take(18)
            .ifBlank { prefix }
        val domainSlug = schoolCode.lowercase()
            .replace(Regex("[^a-z0-9-]+"), "")
            .trim('-')
            .take(24)
            .ifBlank { "portalsekolah" }
        val suffix = generateRandomCodeSuffix(4).lowercase()
        return "$prefix.$slug.$suffix@$domainSlug.sch.id"
    }

    suspend fun linkExistingParentToStudent(
        studentId: String,
        parentProfile: TeacherProfile
    ): Result<Unit> = runCatching {
        pb.updateRecord(
            "students",
            studentId,
            JSONObject()
                .put("parentUserId", parentProfile.userId)
                .put("parentName", parentProfile.displayName)
        )
    }

    suspend fun toggleManagedProfileActive(profileId: String, active: Boolean): Result<Unit> = runCatching {
        pb.updateRecord("teacher_profiles", profileId, JSONObject().put("active", active))
    }

    suspend fun resetManagedUserPassword(
        school: SchoolTenant,
        targetProfile: TeacherProfile,
        customPassword: String? = null
    ): Result<GeneratedAccountCredential> = runCatching {
        require(targetProfile.userId.isNotBlank()) { "Akun pengguna tidak memiliki ID login yang valid." }
        val role = PortalRole.fromRaw(targetProfile.role)
        val tempPassword = customPassword?.trim()?.takeIf { it.isNotEmpty() }?.also {
            require(it.length >= 8) { "Kata sandi sementara minimal 8 karakter." }
        } ?: if (role == PortalRole.TEACHER) {
            generateReadableTeacherPassword()
        } else {
            generateSystemPassword(10)
        }

        try {
            pb.updateRecord(
                "users",
                targetProfile.userId,
                JSONObject()
                    .put("password", tempPassword)
                    .put("passwordConfirm", tempPassword)
            )
        } catch (e: PocketBaseException) {
            if (e.statusCode == 400 || e.statusCode == 403) {
                throw IllegalStateException(
                    "Izin reset sandi server belum aktif (${e.statusCode}). Jalankan Sinkronisasi Database PocketBase dengan akun Superuser satu kali terlebih dahulu, atau gunakan Kirim Email Reset Sandi."
                )
            }
            throw e
        }

        pb.updateRecord(
            "teacher_profiles",
            targetProfile.id,
            JSONObject()
                .put("mustChangePassword", true)
                .put("active", true)
        )

        GeneratedAccountCredential(
            role = role,
            displayName = targetProfile.displayName,
            email = targetProfile.email.orEmpty(),
            password = tempPassword,
            phone = targetProfile.phone,
            className = targetProfile.className,
            schoolCode = school.schoolCode
        )
    }

    suspend fun sendManagedUserPasswordResetEmail(email: String): Result<Unit> =
        pb.requestPasswordReset(email)

    suspend fun updateTeacherProfile(
        school: SchoolTenant,
        teacher: TeacherProfile,
        displayName: String,
        className: String,
        phone: String,
        email: String
    ): Result<Unit> = runCatching {
        val cleanName = displayName.trim().take(100)
        val cleanClass = className.trim().ifBlank { teacher.className.ifBlank { "Kelas Umum" } }.take(50)
        val cleanPhone = phone.trim().filter { it.isDigit() || it == '+' }.take(30)
        val cleanEmail = normalizeTeacherEmailInput(email).take(120)
        require(cleanName.isNotEmpty()) { "Nama lengkap guru wajib diisi." }
        if (cleanEmail.isNotBlank()) {
            require(cleanEmail.contains("@") && cleanEmail.contains(".")) { "Format email tidak valid." }
        }

        val profileBody = JSONObject()
            .put("displayName", cleanName)
            .put("className", cleanClass)
            .put("phone", cleanPhone)
        if (cleanEmail.isNotBlank()) {
            profileBody.put("email", cleanEmail)
        }
        pb.updateRecord("teacher_profiles", teacher.id, profileBody)

        if (teacher.userId.isNotBlank()) {
            runCatching {
                val teacherClasses = pb.listAllRecords(
                    collection = "school_classes",
                    filter = "schoolId='${escapeFilter(school.id)}' && teacherUserId='${escapeFilter(teacher.userId)}'"
                )
                teacherClasses.forEach { cls ->
                    pb.updateRecord(
                        "school_classes",
                        cls.getString("id"),
                        JSONObject().put("teacherName", cleanName)
                    )
                }
            }
            runCatching {
                val userBody = JSONObject().put("name", cleanName)
                if (cleanEmail.isNotBlank() && !cleanEmail.equals(teacher.email.orEmpty(), ignoreCase = true)) {
                    userBody.put("email", cleanEmail)
                }
                pb.updateRecord("users", teacher.userId, userBody)
            }
        }
    }

    suspend fun deleteTeacherProfile(
        school: SchoolTenant,
        teacher: TeacherProfile,
        fallbackAdminUid: String
    ): Result<Unit> = runCatching {
        if (teacher.userId.isNotBlank()) {
            // Reassign students owned by this teacher to School Admin so students are never orphaned
            if (fallbackAdminUid.isNotBlank() && teacher.userId != fallbackAdminUid) {
                val ownedStudents = pb.listAllRecords(
                    collection = "students",
                    filter = "schoolId='${escapeFilter(school.id)}' && userId='${escapeFilter(teacher.userId)}'"
                )
                ownedStudents.forEach { st ->
                    pb.updateRecord(
                        "students",
                        st.getString("id"),
                        JSONObject().put("userId", fallbackAdminUid)
                    )
                }
            }

            // Clear homeroom assignment on classes for this teacher
            runCatching {
                val teacherClasses = pb.listAllRecords(
                    collection = "school_classes",
                    filter = "schoolId='${escapeFilter(school.id)}' && teacherUserId='${escapeFilter(teacher.userId)}'"
                )
                teacherClasses.forEach { cls ->
                    pb.updateRecord(
                        "school_classes",
                        cls.getString("id"),
                        JSONObject()
                            .put("teacherUserId", "")
                            .put("teacherName", "")
                    )
                }
            }

            // Best-effort scramble login password BEFORE deleting teacher_profiles (while manageRule still matches).
            // Never delete users record directly because students.userId has cascadeDelete=true.
            runCatching {
                val lockPassword = generateSystemPassword(16)
                pb.updateRecord(
                    "users",
                    teacher.userId,
                    JSONObject()
                        .put("password", lockPassword)
                        .put("passwordConfirm", lockPassword)
                )
            }
        }

        pb.deleteRecord("teacher_profiles", teacher.id)
    }

    suspend fun updateStudentRecord(
        school: SchoolTenant,
        student: Student,
        name: String,
        nis: String,
        className: String,
        parentName: String,
        classes: List<SchoolClassRoom>,
        fallbackAdminUid: String,
        biodata: StudentBiodataInput? = null
    ): Result<Unit> = runCatching {
        val cleanName = name.trim().take(100)
        val cleanNis = nis.trim().take(30)
        val cleanClass = className.trim().take(50)
        val cleanParent = parentName.trim().take(100)
        require(cleanName.isNotEmpty() && cleanNis.isNotEmpty() && cleanClass.isNotEmpty() && cleanParent.isNotEmpty()) {
            "Nama siswa, NIS, kelas, dan nama orang tua wajib diisi."
        }

        val resolvedTeacherUid = if (!cleanClass.equals(student.className, ignoreCase = true)) {
            classes.firstOrNull {
                it.className.equals(cleanClass, ignoreCase = true) && it.teacherUserId.isNotBlank()
            }?.teacherUserId ?: student.userId.ifBlank { fallbackAdminUid }
        } else {
            student.userId.ifBlank { fallbackAdminUid }
        }

        val body = JSONObject()
            .put("name", cleanName)
            .put("nis", cleanNis)
            .put("className", cleanClass)
            .put("parentName", cleanParent)
        if (resolvedTeacherUid.isNotBlank()) {
            body.put("userId", resolvedTeacherUid)
        }
        if (biodata != null) {
            body.putBiodata(biodata, cleanClass)
        }
        pb.updateRecord("students", student.id, body)

        runCatching {
            val threads = pb.listAllRecords(
                collection = "chat_threads",
                filter = "schoolId='${escapeFilter(school.id)}' && studentId='${escapeFilter(student.id)}'"
            )
            threads.forEach { thread ->
                val threadUpdate = JSONObject()
                    .put("studentName", cleanName)
                    .put("parentName", cleanParent)
                if (resolvedTeacherUid.isNotBlank()) {
                    threadUpdate.put("userId", resolvedTeacherUid)
                }
                pb.updateRecord("chat_threads", thread.getString("id"), threadUpdate)
            }
        }
    }

    suspend fun uploadStudentPhoto(
        studentId: String,
        fileName: String,
        mimeType: String,
        bytes: ByteArray
    ): Result<Student> = runCatching {
        require(studentId.isNotBlank()) { "ID siswa tidak valid." }
        require(bytes.isNotEmpty()) { "File foto kosong." }
        pb.uploadRecordFile(
            collection = "students",
            id = studentId,
            fieldName = "photo",
            fileName = fileName,
            mimeType = mimeType,
            bytes = bytes
        ).toStudent()
    }

    suspend fun fetchStudentActivitySummary(
        studentId: String
    ): Result<StudentActivitySummary> = runCatching {
        if (studentId.isBlank()) return@runCatching StudentActivitySummary()
        val grades = fetchChildGrades(studentId).getOrDefault(emptyList())
        val attendance = fetchChildAttendance(studentId).getOrDefault(emptyList())
        val savings = fetchChildSavings(studentId).getOrDefault(emptyList())
        val notes = fetchParentLiaisonNotes(studentId = studentId, schoolId = "", teacherUserId = "").getOrDefault(emptyList())
        StudentActivitySummary(
            grades = grades,
            attendance = attendance,
            savings = savings,
            liaisonNotes = notes
        )
    }

    private fun JSONObject.putBiodata(biodata: StudentBiodataInput, className: String): JSONObject {
        val jenjang = StudentBiodataHelper.inferJenjangFromClass(className, biodata.jenjang).take(30)
        val gender = StudentBiodataHelper.normalizeGender(biodata.gender).take(20)
        val nik = StudentBiodataHelper.sanitizeIdentityDigits(biodata.nik).take(30)
        val noKk = StudentBiodataHelper.sanitizeIdentityDigits(biodata.noKk).take(30)
        val nisn = StudentBiodataHelper.sanitizeIdentityDigits(biodata.nisn).take(30)
        val birthPlace = StudentBiodataHelper.stripInvisibleNoise(biodata.birthPlace).take(80)
        val birthDate = StudentBiodataHelper.normalizeBirthDate(biodata.birthDate).take(30)
        val motherName = StudentBiodataHelper.stripInvisibleNoise(biodata.motherName).take(100)
        val address = StudentBiodataHelper.stripInvisibleNoise(biodata.address).take(300)
        val district = StudentBiodataHelper.stripInvisibleNoise(biodata.district).take(80)
        return this
            .put("jenjang", jenjang)
            .put("gender", gender)
            .put("nik", nik)
            .put("noKk", noKk)
            .put("nisn", nisn)
            .put("birthPlace", birthPlace)
            .put("birthDate", birthDate)
            .put("motherName", motherName)
            .put("address", address)
            .put("district", district)
    }

    suspend fun deleteStudentRecord(student: Student): Result<Unit> = runCatching {
        runCatching {
            val notes = pb.listAllRecords(
                collection = "liaison_notes",
                filter = "studentId='${escapeFilter(student.id)}'"
            )
            notes.forEach { note ->
                pb.deleteRecord("liaison_notes", note.getString("id"))
            }
        }
        runCatching {
            if (student.parentUserId.isNotBlank()) {
                val parentProfiles = pb.listAllRecords(
                    collection = "teacher_profiles",
                    filter = "userId='${escapeFilter(student.parentUserId)}' && linkedStudentId='${escapeFilter(student.id)}'"
                )
                parentProfiles.forEach { prof ->
                    pb.updateRecord("teacher_profiles", prof.getString("id"), JSONObject().put("linkedStudentId", ""))
                }
            }
        }
        pb.deleteRecord("students", student.id)
    }

    suspend fun updateParentProfile(
        school: SchoolTenant,
        parent: TeacherProfile,
        displayName: String,
        phone: String,
        email: String
    ): Result<Unit> = runCatching {
        val cleanName = displayName.trim().take(100)
        val cleanPhone = phone.trim().filter { it.isDigit() || it == '+' }.take(30)
        val cleanEmail = email.trim().take(120)
        require(cleanName.isNotEmpty()) { "Nama wali murid wajib diisi." }
        if (cleanEmail.isNotBlank()) {
            require(cleanEmail.contains("@") && cleanEmail.contains(".")) { "Format email tidak valid." }
        }

        val profileBody = JSONObject()
            .put("displayName", cleanName)
            .put("phone", cleanPhone)
        if (cleanEmail.isNotBlank()) {
            profileBody.put("email", cleanEmail)
        }
        pb.updateRecord("teacher_profiles", parent.id, profileBody)

        if (parent.userId.isNotBlank()) {
            runCatching {
                val linkedStudents = pb.listAllRecords(
                    collection = "students",
                    filter = "schoolId='${escapeFilter(school.id)}' && parentUserId='${escapeFilter(parent.userId)}'"
                )
                linkedStudents.forEach { st ->
                    val sid = st.getString("id")
                    pb.updateRecord("students", sid, JSONObject().put("parentName", cleanName))
                    val threads = pb.listAllRecords(
                        collection = "chat_threads",
                        filter = "schoolId='${escapeFilter(school.id)}' && studentId='${escapeFilter(sid)}'"
                    )
                    threads.forEach { th ->
                        pb.updateRecord("chat_threads", th.getString("id"), JSONObject().put("parentName", cleanName))
                    }
                }
            }
            runCatching {
                val userBody = JSONObject().put("name", cleanName)
                if (cleanEmail.isNotBlank() && !cleanEmail.equals(parent.email.orEmpty(), ignoreCase = true)) {
                    userBody.put("email", cleanEmail)
                }
                pb.updateRecord("users", parent.userId, userBody)
            }
        }
    }

    suspend fun deleteParentAccount(
        school: SchoolTenant,
        parent: TeacherProfile
    ): Result<Unit> = runCatching {
        if (parent.userId.isNotBlank()) {
            val linkedStudents = pb.listAllRecords(
                collection = "students",
                filter = "schoolId='${escapeFilter(school.id)}' && parentUserId='${escapeFilter(parent.userId)}'"
            )
            linkedStudents.forEach { st ->
                pb.updateRecord(
                    "students",
                    st.getString("id"),
                    JSONObject().put("parentUserId", "")
                )
            }
            // Best-effort scramble login password BEFORE deleting teacher_profiles
            runCatching {
                val lockPassword = generateSystemPassword(16)
                pb.updateRecord(
                    "users",
                    parent.userId,
                    JSONObject()
                        .put("password", lockPassword)
                        .put("passwordConfirm", lockPassword)
                )
            }
        }
        pb.deleteRecord("teacher_profiles", parent.id)
    }

    // =========================================================================
    // PARENT / WALI MURID OPERATIONS
    // =========================================================================

    suspend fun fetchParentChildren(parentUid: String): Result<List<Student>> = runCatching {
        if (parentUid.isBlank()) return@runCatching emptyList()
        pb.listAllRecords(
            collection = "students",
            filter = "parentUserId='${escapeFilter(parentUid)}'",
            sort = "name"
        ).map { it.toStudent() }
    }

    suspend fun fetchChildAttendance(studentId: String): Result<List<AttendanceRecord>> = runCatching {
        if (studentId.isBlank()) return@runCatching emptyList()
        pb.listAllRecords(
            collection = "attendance",
            filter = "studentId='${escapeFilter(studentId)}'",
            sort = "-dateKey"
        ).map { it.toAttendanceRecord() }
    }

    suspend fun fetchChildGrades(studentId: String): Result<List<GradeRecord>> = runCatching {
        if (studentId.isBlank()) return@runCatching emptyList()
        pb.listAllRecords(
            collection = "grades",
            filter = "studentId='${escapeFilter(studentId)}'",
            sort = "-created"
        ).map { it.toGradeRecord() }
    }

    suspend fun fetchChildSavings(studentId: String): Result<List<SavingsTransaction>> = runCatching {
        if (studentId.isBlank()) return@runCatching emptyList()
        pb.listAllRecords(
            collection = "savings",
            filter = "studentId='${escapeFilter(studentId)}'",
            sort = "-created"
        ).map { it.toSavingsTransaction() }
    }

    suspend fun fetchParentLiaisonNotes(
        studentId: String,
        schoolId: String,
        teacherUserId: String = ""
    ): Result<List<LiaisonNote>> = runCatching {
        if (studentId.isBlank()) return@runCatching emptyList()
        val safeSid = escapeFilter(studentId)
        val filter = when {
            schoolId.isNotBlank() && teacherUserId.isNotBlank() ->
                "schoolId='${escapeFilter(schoolId)}' && userId='${escapeFilter(teacherUserId)}' && (studentId='$safeSid' || studentId='all_class')"
            teacherUserId.isNotBlank() ->
                "userId='${escapeFilter(teacherUserId)}' && (studentId='$safeSid' || studentId='all_class')"
            schoolId.isNotBlank() ->
                "schoolId='${escapeFilter(schoolId)}' && studentId='$safeSid'"
            else ->
                "studentId='$safeSid'"
        }
        pb.listAllRecords(
            collection = "liaison_notes",
            filter = filter,
            sort = "-created"
        ).map { it.toLiaisonNote() }
    }

    suspend fun acknowledgeLiaisonNote(noteId: String): Result<Unit> = runCatching {
        pb.updateRecord("liaison_notes", noteId, JSONObject().put("parentAck", true))
    }

    suspend fun fetchParentLiaisonReplies(
        noteIds: List<String>,
        studentId: String,
        schoolId: String,
        teacherUserId: String
    ): Result<Map<String, List<LiaisonReply>>> = runCatching {
        val localMap = LiaisonLocalEnhancementsStore.loadReplies(pb.appContext, "parent_$studentId")
        val remoteRes = runCatching {
            val filter = when {
                schoolId.isNotBlank() -> "schoolId='${escapeFilter(schoolId)}'"
                teacherUserId.isNotBlank() -> "teacherUserId='${escapeFilter(teacherUserId)}'"
                else -> "studentId='${escapeFilter(studentId)}' || studentId='all_class'"
            }
            pb.listAllRecords(
                collection = "liaison_replies",
                filter = filter,
                sort = "created"
            ).map { it.toLiaisonReply() }
                .filter { r ->
                    noteIds.isEmpty() || r.noteId in noteIds
                }
                .filter { r ->
                    r.studentId == studentId || r.studentId == "all_class" || r.senderRole == ChatSenderRole.TEACHER.name
                }
                .groupBy { it.noteId }
        }
        remoteRes.fold(
            onSuccess = { remoteMap ->
                (remoteMap.keys + localMap.keys).associateWith { nid ->
                    (remoteMap[nid].orEmpty() + localMap[nid].orEmpty())
                        .distinctBy { it.id }
                        .sortedBy { it.createdAt ?: 0L }
                }
            },
            onFailure = { localMap }
        )
    }

    suspend fun fetchParentLiaisonAcks(
        studentId: String
    ): Result<Map<String, LiaisonAckRecord>> = runCatching {
        val localByNote = LiaisonLocalEnhancementsStore.loadAcks(pb.appContext, "parent_$studentId")
            .mapValues { (_, list) -> list.firstOrNull { it.studentId == studentId } }
            .filterValues { it != null }
            .mapValues { it.value!! }
        val remoteRes = runCatching {
            pb.listAllRecords(
                collection = "liaison_acks",
                filter = "studentId='${escapeFilter(studentId)}'"
            ).map { it.toLiaisonAckRecord() }
                .associateBy { it.noteId }
        }
        remoteRes.fold(
            onSuccess = { remoteMap ->
                localByNote + remoteMap
            },
            onFailure = { localByNote }
        )
    }

    suspend fun upsertParentLiaisonAck(
        note: LiaisonNote,
        student: Student,
        parentUserId: String,
        parentName: String,
        acknowledged: Boolean,
        checkedItems: List<String>,
        quickResponse: String = ""
    ): Result<LiaisonAckRecord> = runCatching {
        val cleanParent = parentName.trim().ifBlank { student.parentName.ifBlank { "Orang Tua" } }.take(100)
        val cleanQuick = quickResponse.trim().take(200)
        val checklistJson = LiaisonFeatureHelpers.encodeStringListJson(checkedItems)
        val payload = JSONObject()
            .put("noteId", note.id)
            .put("schoolId", student.schoolId.ifBlank { note.schoolId })
            .put("teacherUserId", note.userId.ifBlank { student.userId })
            .put("studentId", student.id)
            .put("studentName", student.name.take(100))
            .put("parentUserId", parentUserId)
            .put("parentName", cleanParent)
            .put("acknowledged", acknowledged)
            .put("checkedItemsJson", checklistJson)
            .put("quickResponse", cleanQuick)

        val remoteSaved = runCatching {
            val existingRes = pb.listRecords(
                collection = "liaison_acks",
                filter = "noteId='${escapeFilter(note.id)}' && studentId='${escapeFilter(student.id)}'",
                perPage = 1
            )
            val existingObj = existingRes.optJSONArray("items")?.optJSONObject(0)
            if (existingObj != null) {
                pb.updateRecord("liaison_acks", existingObj.getString("id"), payload).toLiaisonAckRecord()
            } else {
                pb.createRecord("liaison_acks", payload).toLiaisonAckRecord()
            }
        }

        val savedRecord = remoteSaved.getOrElse { err ->
            if (err is PocketBaseException && err.statusCode != 404 && err.statusCode != 400) {
                throw err
            }
            LiaisonAckRecord(
                id = "local_ack_${note.id}_${student.id}",
                noteId = note.id,
                schoolId = student.schoolId.ifBlank { note.schoolId },
                teacherUserId = note.userId.ifBlank { student.userId },
                studentId = student.id,
                studentName = student.name,
                parentUserId = parentUserId,
                parentName = cleanParent,
                acknowledged = acknowledged,
                checkedItems = checkedItems,
                quickResponse = cleanQuick,
                createdAt = System.currentTimeMillis(),
                updatedAt = System.currentTimeMillis()
            )
        }

        LiaisonLocalEnhancementsStore.upsertAck(pb.appContext, "parent_${student.id}", savedRecord)

        if (acknowledged) {
            val totalAcks = runCatching {
                pb.listAllRecords(
                    collection = "liaison_acks",
                    filter = "noteId='${escapeFilter(note.id)}' && acknowledged=true"
                ).size
            }.getOrDefault(maxOf(note.ackCount, 1))
            runCatching {
                pb.updateRecord(
                    "liaison_notes",
                    note.id,
                    JSONObject()
                        .put("parentAck", true)
                        .put("ackCount", maxOf(totalAcks, 1))
                )
            }
        }
        savedRecord
    }

    suspend fun sendParentLiaisonReply(
        note: LiaisonNote,
        student: Student,
        parentUserId: String,
        parentName: String,
        message: String,
        checkedItems: List<String> = emptyList(),
        attachmentBytes: Pair<ByteArray, String>? = null
    ): Result<LiaisonReply> = runCatching {
        val cleanParent = parentName.trim().ifBlank { student.parentName.ifBlank { "Orang Tua" } }.take(100)
        val cleanMsg = message.trim().take(1200).ifBlank {
            if (attachmentBytes != null) "(Lampiran foto dari wali)" else ""
        }
        require(cleanMsg.isNotEmpty()) { "Tulis balasan atau lampirkan foto terlebih dahulu." }
        val effectiveSchoolId = student.schoolId.ifBlank { note.schoolId }
        val payload = JSONObject()
            .put("noteId", note.id)
            .put("userId", parentUserId)
            .put("teacherUserId", note.userId.ifBlank { student.userId })
            .put("schoolId", effectiveSchoolId)
            .put("studentId", student.id)
            .put("studentName", student.name.take(100))
            .put("senderRole", ChatSenderRole.PARENT.name)
            .put("senderName", "$cleanParent (Wali ${student.name.substringBefore(' ')})".take(100))
            .put("message", cleanMsg)

        val remoteReply = runCatching {
            val created = pb.createRecord("liaison_replies", payload)
            val createdId = created.optString("id", "")
            if (createdId.isNotBlank() && attachmentBytes != null && attachmentBytes.first.isNotEmpty()) {
                pb.uploadRecordFile(
                    collection = "liaison_replies",
                    id = createdId,
                    fieldName = "attachment",
                    fileName = attachmentBytes.second,
                    mimeType = "image/jpeg",
                    bytes = attachmentBytes.first
                ).toLiaisonReply()
            } else {
                created.toLiaisonReply()
            }
        }

        val savedReply = remoteReply.getOrElse { err ->
            if (err is PocketBaseException && err.statusCode != 404 && err.statusCode != 400) {
                throw err
            }
            LiaisonReply(
                id = "local_rep_${System.currentTimeMillis()}",
                noteId = note.id,
                userId = parentUserId,
                teacherUserId = note.userId.ifBlank { student.userId },
                schoolId = effectiveSchoolId,
                studentId = student.id,
                studentName = student.name,
                senderRole = ChatSenderRole.PARENT.name,
                senderName = "$cleanParent (Wali ${student.name.substringBefore(' ')})",
                message = cleanMsg,
                createdAt = System.currentTimeMillis(),
                updatedAt = System.currentTimeMillis()
            )
        }
        LiaisonLocalEnhancementsStore.saveReply(pb.appContext, "parent_${student.id}", savedReply)

        // Also mark acknowledged + update note summary
        runCatching {
            upsertParentLiaisonAck(
                note = note,
                student = student,
                parentUserId = parentUserId,
                parentName = cleanParent,
                acknowledged = true,
                checkedItems = checkedItems,
                quickResponse = cleanMsg.take(120)
            )
        }
        runCatching {
            pb.updateRecord(
                "liaison_notes",
                note.id,
                JSONObject()
                    .put("parentAck", true)
                    .put("replyCount", note.replyCount + 1)
                    .put("lastReplyPreview", cleanMsg.take(200))
                    .put("lastReplyAuthor", savedReply.senderName)
            )
        }
        savedReply
    }

    suspend fun submitParentLeaveRequest(
        student: Student,
        statusType: AttendanceStatus,
        dateKey: String,
        reason: String,
        parentName: String
    ): Result<Boolean> = runCatching {
        val cleanReason = reason.trim().take(600)
        require(cleanReason.length >= 4) { "Alasan izin/sakit minimal 4 karakter." }
        val encodedTitle = com.example.data.attendance.AttendanceLeaveStore.encodeLiaisonTitle(
            statusType = statusType,
            dateKey = dateKey,
            studentName = student.name
        )
        val payload = JSONObject()
            .put("userId", student.userId)
            .put("schoolId", student.schoolId)
            .put("studentId", student.id)
            .put("studentName", student.name.take(100))
            .put("category", LiaisonCategory.PERHATIAN.name)
            .put("title", encodedTitle.take(120))
            .put("content", cleanReason)
            .put("parentAck", false)

        val liaisonRes = runCatching {
            pb.createRecord("liaison_notes", payload)
        }
        if (liaisonRes.isSuccess) {
            true
        } else {
            val thread = ensureParentChatThread(student).getOrThrow()
            val label = if (statusType == AttendanceStatus.SAKIT) "SAKIT" else "IZIN"
            sendParentChatMessage(
                thread = thread,
                schoolId = student.schoolId,
                parentName = parentName,
                text = "[SURAT_IZIN|$label|$dateKey] Permohonan $label untuk ${student.name}: $cleanReason"
            ).getOrThrow()
            false
        }
    }

    suspend fun fetchParentCalendarNotes(
        schoolId: String,
        teacherUserId: String = ""
    ): Result<List<CalendarNote>> = runCatching {
        if (schoolId.isBlank() && teacherUserId.isBlank()) return@runCatching emptyList()
        val filter = when {
            schoolId.isNotBlank() && teacherUserId.isNotBlank() ->
                "schoolId='${escapeFilter(schoolId)}' || (schoolId='' && userId='${escapeFilter(teacherUserId)}')"
            schoolId.isNotBlank() ->
                "schoolId='${escapeFilter(schoolId)}'"
            else ->
                "userId='${escapeFilter(teacherUserId)}'"
        }
        pb.listAllRecords(
            collection = "calendar_notes",
            filter = filter,
            sort = "dateKey"
        ).map { it.toCalendarNote() }
            .sortedWith(compareBy<CalendarNote> { it.dateKey }.thenByDescending { it.isOfficial })
    }

    suspend fun fetchSchoolOfficialCalendarNotes(
        schoolId: String,
        adminUid: String
    ): Result<List<CalendarNote>> = runCatching {
        if (schoolId.isBlank()) return@runCatching emptyList()
        val filter = if (adminUid.isNotBlank()) {
            "schoolId='${escapeFilter(schoolId)}' && (isOfficial=true || userId='${escapeFilter(adminUid)}')"
        } else {
            "schoolId='${escapeFilter(schoolId)}' && isOfficial=true"
        }
        pb.listAllRecords(
            collection = "calendar_notes",
            filter = filter,
            sort = "dateKey"
        ).map { it.toCalendarNote() }
            .sortedBy { it.dateKey }
    }

    suspend fun createOfficialCalendarNote(
        adminUid: String,
        school: SchoolTenant,
        dateKey: String,
        category: CalendarNoteCategory,
        title: String,
        description: String?
    ): Result<CalendarNote> = runCatching {
        require(school.id.isNotBlank()) { "Data sekolah belum siap." }
        require(Regex("^[0-9]{4}-[0-9]{2}-[0-9]{2}$").matches(dateKey)) {
            "Format tanggal harus YYYY-MM-DD."
        }
        val cleanTitle = title.trim().take(120)
        require(cleanTitle.isNotEmpty()) { "Judul agenda kalender wajib diisi." }
        val cleanDesc = description?.trim()?.take(500)?.takeIf { it.isNotEmpty() }

        val effectiveOwner = adminUid.trim().ifBlank { school.ownerId }
        require(effectiveOwner.isNotBlank()) { "Akun Admin tidak terdeteksi." }

        val payload = JSONObject()
            .put("userId", effectiveOwner)
            .put("schoolId", school.id)
            .put("dateKey", dateKey)
            .put("category", category.name)
            .put("title", cleanTitle)
            .put("done", false)
            .put("isOfficial", true)
        if (cleanDesc != null) payload.put("description", cleanDesc)

        pb.createRecord("calendar_notes", payload).toCalendarNote()
    }

    suspend fun deleteOfficialCalendarNote(noteId: String): Result<Unit> = runCatching {
        require(noteId.isNotBlank()) { "ID agenda tidak valid." }
        pb.deleteRecord("calendar_notes", noteId)
    }

    suspend fun ensureParentChatThread(student: Student): Result<ChatThread> = runCatching {
        val res = pb.listRecords(
            collection = "chat_threads",
            filter = "studentId='${escapeFilter(student.id)}'",
            perPage = 1
        )
        val existing = res.optJSONArray("items")?.optJSONObject(0)
        if (existing != null) {
            existing.toChatThread()
        } else {
            val payload = JSONObject()
                .put("userId", student.userId)
                .put("studentId", student.id)
                .put("studentName", student.name.take(100))
                .put("parentName", student.parentName.take(100))
                .put("lastMessage", "Percakapan wali murid dimulai.")
                .put("unreadCount", 0)
            if (student.schoolId.isNotBlank()) payload.put("schoolId", student.schoolId)
            pb.createRecord("chat_threads", payload).toChatThread()
        }
    }

    suspend fun fetchThreadMessages(threadId: String): Result<List<ChatMessage>> = runCatching {
        if (threadId.isBlank()) return@runCatching emptyList()
        pb.listAllRecords(
            collection = "chat_messages",
            filter = "threadId='${escapeFilter(threadId)}'",
            sort = "created"
        ).map { it.toChatMessage() }
    }

    suspend fun sendParentChatMessage(
        thread: ChatThread,
        schoolId: String,
        parentName: String,
        text: String
    ): Result<Unit> = runCatching {
        val cleanText = text.trim().take(1200)
        require(cleanText.isNotEmpty()) { "Pesan tidak boleh kosong." }
        val effectiveSchoolId = schoolId.trim().ifBlank { pb.session.value?.schoolId.orEmpty() }

        val msgBody = JSONObject()
            .put("userId", thread.userId)
            .put("threadId", thread.id)
            .put("senderRole", ChatSenderRole.PARENT.name)
            .put("senderName", parentName.ifBlank { "Orang Tua" }.take(100))
            .put("text", cleanText)
        if (effectiveSchoolId.isNotBlank()) msgBody.put("schoolId", effectiveSchoolId)

        pb.createRecord("chat_messages", msgBody)
        pb.updateRecord(
            "chat_threads",
            thread.id,
            JSONObject()
                .put("lastMessage", cleanText.take(500))
                .put("unreadCount", thread.unreadCount + 1L)
        )
    }

    // =========================================================================
    // JSON MAPPERS
    // =========================================================================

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

    private fun JSONObject.toAccountProfile() = TeacherProfile(
        id = optString("id"),
        userId = optString("userId"),
        schoolId = optString("schoolId"),
        schoolCode = optString("schoolCode"),
        role = optString("role", PortalRole.TEACHER.raw),
        displayName = optString("displayName"),
        schoolName = optString("schoolName"),
        className = optString("className"),
        email = optString("email").takeIf { it.isNotBlank() },
        phone = optString("phone"),
        linkedStudentId = optString("linkedStudentId"),
        createdBy = optString("createdBy"),
        active = optBoolean("active", true),
        mustChangePassword = optBoolean("mustChangePassword", false),
        createdAt = parseTimestampMillis(optString("created")),
        updatedAt = parseTimestampMillis(optString("updated"))
    )

    private fun JSONObject.toStudent() = Student(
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

    private fun JSONObject.toGradeRecord() = GradeRecord(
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

    private fun JSONObject.toAttendanceRecord() = AttendanceRecord(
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

    private fun JSONObject.toSavingsTransaction() = SavingsTransaction(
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

    private fun JSONObject.toLiaisonAckRecord() = LiaisonAckRecord(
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

    private fun JSONObject.toCalendarNote() = CalendarNote(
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

    private fun JSONObject.toChatThread() = ChatThread(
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

    private fun JSONObject.toChatMessage() = ChatMessage(
        id = optString("id"),
        userId = optString("userId"),
        threadId = optString("threadId"),
        senderRole = optString("senderRole", ChatSenderRole.TEACHER.name),
        senderName = optString("senderName"),
        text = optString("text"),
        createdAt = parseTimestampMillis(optString("created")),
        updatedAt = parseTimestampMillis(optString("updated"))
    )

    private fun JSONObject.toBanner() = SchoolInfoBanner(
        id = optString("id"),
        schoolCode = optString("schoolCode"),
        badge = optString("badge", "INFO"),
        title = optString("title"),
        subtitle = optString("subtitle"),
        dateLabel = optString("dateLabel"),
        themeStyle = optString("themeStyle", "EMERALD"),
        isActive = optBoolean("isActive", true),
        sortOrder = optInt("sortOrder", 0)
    )

    private fun JSONObject.toSchoolRegistration() = SchoolRegistration(
        id = optString("id"),
        regCode = optString("regCode"),
        adminName = optString("adminName"),
        adminPhone = optString("adminPhone"),
        adminEmail = optString("adminEmail"),
        schoolName = optString("schoolName"),
        schoolCode = optString("schoolCode"),
        npsn = optString("npsn"),
        city = optString("city"),
        province = optString("province"),
        status = optString("status", RegistrationStatus.PENDING.name),
        reviewNote = optString("reviewNote"),
        approvedSchoolId = optString("approvedSchoolId"),
        approvedUserId = optString("approvedUserId"),
        createdAt = parseTimestampMillis(optString("created")),
        updatedAt = parseTimestampMillis(optString("updated"))
    )

    // =========================================================================
    // MASTER MATA PELAJARAN & KKM SEKOLAH
    // =========================================================================

    suspend fun fetchSchoolSubjects(
        schoolId: String,
        schoolCode: String = ""
    ): Result<List<SchoolSubject>> = runCatching {
        if (schoolId.isBlank() && schoolCode.isBlank()) return@runCatching emptyList()
        val remoteRes = runCatching {
            val filter = if (schoolId.isNotBlank()) {
                "schoolId='${escapeFilter(schoolId)}'"
            } else {
                "schoolCode='${escapeFilter(schoolCode)}'"
            }
            pb.listAllRecords(
                collection = "school_subjects",
                filter = filter,
                sort = "sortOrder,name"
            ).map { it.toSchoolSubject() }
        }
        remoteRes.fold(
            onSuccess = { list ->
                val sorted = list.sortedWith(compareBy<SchoolSubject> { it.sortOrder }.thenBy { it.name.lowercase() })
                SchoolSubjectsStore.saveLocal(pb.appContext, schoolId, schoolCode, sorted)
                sorted
            },
            onFailure = { err ->
                val local = SchoolSubjectsStore.loadLocal(pb.appContext, schoolId, schoolCode)
                if (err is PocketBaseException && err.statusCode == 404) {
                    local
                } else if (local.isNotEmpty()) {
                    local
                } else {
                    throw err
                }
            }
        )
    }

    suspend fun upsertSchoolSubject(
        school: SchoolTenant,
        name: String,
        code: String,
        kkm: Int,
        active: Boolean = true,
        existingId: String? = null,
        sortOrder: Int? = null
    ): Result<Pair<SchoolSubject, Boolean>> = runCatching {
        val cleanName = name.trim().replace(Regex("\\s+"), " ").take(80)
        val cleanCode = code.trim().uppercase(Locale.US).replace(Regex("[^A-Z0-9_-]+"), "").take(16)
        require(cleanName.length >= 2) { "Nama mata pelajaran minimal 2 karakter." }
        require(kkm in 0..100) { "Nilai KKM harus antara 0 sampai 100." }

        val currentList = SchoolSubjectsStore.loadLocal(pb.appContext, school.id, school.schoolCode)
        val duplicate = currentList.firstOrNull {
            it.name.equals(cleanName, ignoreCase = true) && it.id != existingId
        }
        require(duplicate == null) { "Mata pelajaran \"$cleanName\" sudah terdaftar di sekolah ini." }

        val resolvedSort = sortOrder
            ?: currentList.firstOrNull { it.id == existingId }?.sortOrder
            ?: ((currentList.maxOfOrNull { it.sortOrder } ?: 0) + 1).coerceAtMost(999)

        val payload = JSONObject()
            .put("schoolId", school.id)
            .put("schoolCode", school.schoolCode)
            .put("name", cleanName)
            .put("code", cleanCode)
            .put("kkm", kkm.coerceIn(0, 100))
            .put("sortOrder", resolvedSort)
            .put("active", active)

        val isLocalOnlyId = !existingId.isNullOrBlank() && existingId.startsWith("local_subj_")
        val remoteAttempt = if (school.id.isNotBlank() && !isLocalOnlyId) {
            runCatching {
                if (!existingId.isNullOrBlank()) {
                    pb.updateRecord("school_subjects", existingId, payload).toSchoolSubject()
                } else {
                    val existingRemote = runCatching {
                        pb.listRecords(
                            collection = "school_subjects",
                            filter = "schoolId='${escapeFilter(school.id)}' && name='${escapeFilter(cleanName)}'",
                            perPage = 1
                        ).optJSONArray("items")?.optJSONObject(0)
                    }.getOrNull()
                    if (existingRemote != null) {
                        pb.updateRecord("school_subjects", existingRemote.getString("id"), payload).toSchoolSubject()
                    } else {
                        pb.createRecord("school_subjects", payload).toSchoolSubject()
                    }
                }
            }
        } else {
            Result.failure(PocketBaseException(404, "Local mode"))
        }

        val savedSubject: SchoolSubject
        val savedToCloud: Boolean
        if (remoteAttempt.isSuccess) {
            savedSubject = remoteAttempt.getOrThrow()
            savedToCloud = true
        } else {
            val err = remoteAttempt.exceptionOrNull()
            if (err !is PocketBaseException || err.statusCode != 404) {
                if (err != null) throw err
            }
            val now = System.currentTimeMillis()
            val localId = existingId?.takeIf { it.isNotBlank() }
                ?: "local_subj_${now}_${generateRandomCodeSuffix(4).lowercase()}"
            savedSubject = SchoolSubject(
                id = localId,
                schoolId = school.id,
                schoolCode = school.schoolCode,
                name = cleanName,
                code = cleanCode,
                kkm = kkm.coerceIn(0, 100),
                sortOrder = resolvedSort,
                active = active,
                createdAt = now,
                updatedAt = now
            )
            savedToCloud = false
        }

        val updatedList = (currentList.filterNot { it.id == savedSubject.id || it.name.equals(cleanName, ignoreCase = true) } + savedSubject)
            .sortedWith(compareBy<SchoolSubject> { it.sortOrder }.thenBy { it.name.lowercase() })
        SchoolSubjectsStore.saveLocal(pb.appContext, school.id, school.schoolCode, updatedList)
        savedSubject to savedToCloud
    }

    suspend fun toggleSchoolSubjectActive(
        school: SchoolTenant,
        subject: SchoolSubject,
        active: Boolean
    ): Result<Boolean> = runCatching {
        var savedToCloud = false
        if (!subject.id.startsWith("local_subj_") && school.id.isNotBlank()) {
            runCatching {
                pb.updateRecord("school_subjects", subject.id, JSONObject().put("active", active))
            }.onSuccess {
                savedToCloud = true
            }.onFailure { err ->
                if (err !is PocketBaseException || err.statusCode != 404) throw err
            }
        }
        val currentList = SchoolSubjectsStore.loadLocal(pb.appContext, school.id, school.schoolCode)
        val updated = currentList.map {
            if (it.id == subject.id) it.copy(active = active, updatedAt = System.currentTimeMillis()) else it
        }
        SchoolSubjectsStore.saveLocal(pb.appContext, school.id, school.schoolCode, updated)
        savedToCloud
    }

    suspend fun deleteSchoolSubject(
        school: SchoolTenant,
        subjectId: String
    ): Result<Boolean> = runCatching {
        var deletedCloud = false
        if (!subjectId.startsWith("local_subj_") && subjectId.isNotBlank()) {
            runCatching {
                pb.deleteRecord("school_subjects", subjectId)
            }.onSuccess {
                deletedCloud = true
            }.onFailure { err ->
                if (err !is PocketBaseException || err.statusCode != 404) throw err
            }
        }
        val currentList = SchoolSubjectsStore.loadLocal(pb.appContext, school.id, school.schoolCode)
        val updated = currentList.filterNot { it.id == subjectId }
        SchoolSubjectsStore.saveLocal(pb.appContext, school.id, school.schoolCode, updated)
        deletedCloud
    }

    suspend fun applyDefaultSchoolSubjectsPreset(
        school: SchoolTenant,
        existingSubjects: List<SchoolSubject>
    ): Result<Pair<Int, Boolean>> = runCatching {
        val existingNames = existingSubjects.map { it.name.trim().lowercase() }.toMutableSet()
        var added = 0
        var allCloud = true
        for (preset in SchoolSubjectsStore.defaultPresets) {
            if (existingNames.contains(preset.name.lowercase())) continue
            val (_, isCloud) = upsertSchoolSubject(
                school = school,
                name = preset.name,
                code = preset.code,
                kkm = preset.kkm,
                active = true,
                existingId = null,
                sortOrder = preset.sortOrder
            ).getOrThrow()
            existingNames.add(preset.name.lowercase())
            if (!isCloud) allCloud = false
            added++
        }
        added to allCloud
    }

    suspend fun bulkUpdateSchoolKkm(
        school: SchoolTenant,
        existingSubjects: List<SchoolSubject>,
        newKkm: Int
    ): Result<Pair<Int, Boolean>> = runCatching {
        require(newKkm in 0..100) { "Nilai KKM harus antara 0 sampai 100." }
        var updatedCount = 0
        var allCloud = true
        for (subj in existingSubjects) {
            val (_, isCloud) = upsertSchoolSubject(
                school = school,
                name = subj.name,
                code = subj.code,
                kkm = newKkm,
                active = subj.active,
                existingId = subj.id,
                sortOrder = subj.sortOrder
            ).getOrThrow()
            if (!isCloud) allCloud = false
            updatedCount++
        }
        updatedCount to allCloud
    }

    private fun JSONObject.toSchoolClassRoom() = SchoolClassRoom(
        id = optString("id"),
        schoolId = optString("schoolId"),
        schoolCode = optString("schoolCode"),
        className = optString("className"),
        academicYear = optString("academicYear", "2025/2026"),
        teacherUserId = optString("teacherUserId"),
        teacherName = optString("teacherName"),
        active = optBoolean("active", true),
        createdAt = parseTimestampMillis(optString("created"))
    )

    private fun JSONObject.toSchoolSubject() = SchoolSubject(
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

    // =========================================================================
    // PARENT BILLING / TAGIHAN & SPP WALI MURID
    // =========================================================================

    suspend fun fetchParentBillingConfig(
        schoolId: String,
        teacherUserId: String = ""
    ): Result<SchoolBillingConfig> = runCatching {
        val local = BillingLocalStore.loadConfig(pb.appContext, schoolId.ifBlank { teacherUserId })
            ?: SchoolBillingConfig(tariffs = BillingFeatureHelpers.DEFAULT_TARIFF_PRESETS)
        val remoteRes = runCatching {
            val filter = when {
                schoolId.isNotBlank() -> "schoolId='${escapeFilter(schoolId)}'"
                teacherUserId.isNotBlank() -> "userId='${escapeFilter(teacherUserId)}'"
                else -> return@runCatching local
            }
            val item = pb.listRecords(
                collection = "school_billing_configs",
                filter = filter,
                perPage = 1
            ).optJSONArray("items")?.optJSONObject(0)
            item?.toSchoolBillingConfig()
        }
        remoteRes.fold(
            onSuccess = { remote ->
                if (remote != null) {
                    BillingLocalStore.saveConfig(pb.appContext, schoolId.ifBlank { teacherUserId }, remote)
                    remote
                } else local
            },
            onFailure = { local }
        )
    }

    suspend fun fetchParentBillingInvoices(
        studentId: String,
        schoolId: String
    ): Result<List<BillingInvoice>> = runCatching {
        if (studentId.isBlank()) return@runCatching emptyList()
        val localAll = BillingLocalStore.loadInvoices(pb.appContext, schoolId.ifBlank { studentId })
            .filter { it.studentId == studentId }
        val remoteRes = runCatching {
            pb.listAllRecords(
                collection = "billing_invoices",
                filter = "studentId='${escapeFilter(studentId)}'",
                sort = "-created"
            ).map { it.toBillingInvoice() }
        }
        remoteRes.fold(
            onSuccess = { remote ->
                val localOnly = localAll.filter { it.id.startsWith("local_binv_") }
                (remote + localOnly).distinctBy { it.id }
            },
            onFailure = { localAll }
        )
    }

    suspend fun fetchParentBillingPayments(
        studentId: String,
        schoolId: String
    ): Result<List<BillingPayment>> = runCatching {
        if (studentId.isBlank()) return@runCatching emptyList()
        val localAll = BillingLocalStore.loadPayments(pb.appContext, schoolId.ifBlank { studentId })
            .filter { it.studentId == studentId }
        val remoteRes = runCatching {
            pb.listAllRecords(
                collection = "billing_payments",
                filter = "studentId='${escapeFilter(studentId)}'",
                sort = "-created"
            ).map { it.toBillingPayment() }
        }
        remoteRes.fold(
            onSuccess = { remote ->
                val localOnly = localAll.filter { it.id.startsWith("local_bpay_") }
                (remote + localOnly).distinctBy { it.id }
            },
            onFailure = { localAll }
        )
    }

    suspend fun submitParentBillingPayment(
        invoice: BillingInvoice,
        student: Student,
        parentUid: String,
        parentName: String,
        amount: Long,
        method: BillingPaymentMethod,
        notes: String,
        proofBytes: Pair<ByteArray, String>? = null
    ): Result<BillingPayment> = runCatching {
        val remaining = invoice.remainingAmount
        require(remaining > 0L) { "Tagihan ini sudah lunas." }
        require(amount in 1L..remaining) {
            "Nominal bayar harus antara Rp 1 hingga sisa tagihan (${BillingFeatureHelpers.formatRupiahId(remaining)})."
        }
        if (method == BillingPaymentMethod.TABUNGAN) {
            require(student.savingsBalance >= amount) {
                "Saldo tabungan ${student.name} (${BillingFeatureHelpers.formatRupiahId(student.savingsBalance)}) tidak mencukupi."
            }
        }
        if (method == BillingPaymentMethod.TRANSFER || method == BillingPaymentMethod.QRIS) {
            require(proofBytes != null && proofBytes.first.isNotEmpty()) {
                "Mohon unggah foto bukti transfer / QRIS terlebih dahulu."
            }
        }

        val paidAtKey = BillingFeatureHelpers.todayDateKey()
        val safePayer = parentName.trim().ifBlank { student.parentName.ifBlank { "Wali Murid" } }.take(100)
        val sid = student.schoolId.ifBlank { invoice.schoolId }
        val scode = student.schoolCode.ifBlank { invoice.schoolCode }

        val payload = JSONObject()
            .put("userId", parentUid)
            .put("teacherUserId", student.userId.ifBlank { invoice.userId })
            .put("schoolId", sid)
            .put("schoolCode", scode)
            .put("invoiceId", invoice.id)
            .put("studentId", student.id)
            .put("studentName", student.name.take(100))
            .put("amount", amount)
            .put("method", method.name)
            .put("status", BillingPaymentStatus.PENDING.name)
            .put("payerName", safePayer)
            .put("notes", notes.trim().take(400))
            .put("paidAtKey", paidAtKey)

        val remoteAttempt = runCatching {
            var created = pb.createRecord("billing_payments", payload)
            val createdId = created.optString("id", "")
            if (createdId.isNotBlank() && proofBytes != null && proofBytes.first.isNotEmpty()) {
                created = pb.uploadRecordFile(
                    collection = "billing_payments",
                    id = createdId,
                    fieldName = "proofImage",
                    fileName = proofBytes.second,
                    mimeType = "image/jpeg",
                    bytes = proofBytes.first
                )
            }
            created.toBillingPayment()
        }

        remoteAttempt.fold(
            onSuccess = { it },
            onFailure = { err ->
                if (err is PocketBaseException && err.statusCode == 404) {
                    val localPay = BillingPayment(
                        id = "local_bpay_${System.currentTimeMillis()}",
                        userId = parentUid,
                        teacherUserId = student.userId.ifBlank { invoice.userId },
                        schoolId = sid,
                        schoolCode = scode,
                        invoiceId = invoice.id,
                        studentId = student.id,
                        studentName = student.name,
                        amount = amount,
                        method = method.name,
                        status = BillingPaymentStatus.PENDING.name,
                        payerName = safePayer,
                        notes = notes.trim(),
                        paidAtKey = paidAtKey,
                        createdAt = System.currentTimeMillis()
                    )
                    val key = sid.ifBlank { student.id }
                    val nextList = listOf(localPay) + BillingLocalStore.loadPayments(pb.appContext, key)
                    BillingLocalStore.savePayments(pb.appContext, key, nextList)
                    localPay
                } else {
                    throw err
                }
            }
        )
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

    private fun JSONObject.toBillingInvoice() = BillingInvoice(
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
    // SMART PICKUP ("JEMPUT 10 MENIT LAGI") - PARENT SIDE
    // =========================================================================

    suspend fun fetchParentAttendanceRules(
        schoolId: String,
        schoolCode: String,
        teacherUserId: String
    ): Result<AttendanceRulesConfig> = runCatching {
        val local = AttendanceRulesStore.load(pb.appContext, schoolCode, teacherUserId)
        val remote = runCatching {
            val filter = when {
                schoolId.isNotBlank() && teacherUserId.isNotBlank() ->
                    "schoolId='${escapeFilter(schoolId)}' && userId='${escapeFilter(teacherUserId)}'"
                schoolId.isNotBlank() -> "schoolId='${escapeFilter(schoolId)}'"
                teacherUserId.isNotBlank() -> "userId='${escapeFilter(teacherUserId)}'"
                else -> ""
            }
            if (filter.isBlank()) null
            else {
                pb.listRecords(
                    collection = "attendance_rules",
                    filter = filter,
                    perPage = 1
                ).optJSONArray("items")?.optJSONObject(0)?.toAttendanceRulesConfig()
            }
        }.getOrNull()
        if (remote != null) {
            AttendanceRulesStore.save(pb.appContext, schoolCode, teacherUserId, remote)
            remote
        } else {
            local
        }
    }

    suspend fun fetchParentPickupCalls(
        studentId: String,
        schoolId: String,
        teacherUserId: String
    ): Result<List<PickupCall>> = runCatching {
        if (studentId.isBlank()) return@runCatching emptyList()
        val scopeKey = schoolId.ifBlank { studentId }
        val localAll = PickupLocalStore.loadCalls(pb.appContext, scopeKey)
            .filter { it.matchesStudent(studentId) }
        val remoteRes = runCatching {
            val filter = when {
                schoolId.isNotBlank() && teacherUserId.isNotBlank() ->
                    "schoolId='${escapeFilter(schoolId)}' && userId='${escapeFilter(teacherUserId)}'"
                schoolId.isNotBlank() -> "schoolId='${escapeFilter(schoolId)}'"
                teacherUserId.isNotBlank() -> "userId='${escapeFilter(teacherUserId)}'"
                else -> "targetStudentId='all_class' || targetStudentId~'${escapeFilter(studentId)}'"
            }
            pb.listAllRecords(
                collection = "pickup_calls",
                filter = filter,
                sort = "-created"
            ).map { it.toPickupCall() }.filter { it.matchesStudent(studentId) }
        }
        remoteRes.fold(
            onSuccess = { remote ->
                val localOnly = localAll.filter { it.id.startsWith("local_pcall_") }
                val merged = (remote + localOnly).distinctBy { it.id }.sortedByDescending { it.createdAt ?: 0L }
                PickupLocalStore.saveCalls(pb.appContext, scopeKey, merged)
                merged
            },
            onFailure = { localAll }
        )
    }

    suspend fun fetchParentPickupResponses(
        studentId: String,
        schoolId: String
    ): Result<List<PickupResponse>> = runCatching {
        if (studentId.isBlank()) return@runCatching emptyList()
        val scopeKey = schoolId.ifBlank { studentId }
        val localAll = PickupLocalStore.loadResponses(pb.appContext, scopeKey)
            .filter { it.studentId == studentId }
        val remoteRes = runCatching {
            pb.listAllRecords(
                collection = "pickup_responses",
                filter = "studentId='${escapeFilter(studentId)}'",
                sort = "-created"
            ).map { it.toPickupResponse() }
        }
        remoteRes.fold(
            onSuccess = { remote ->
                val localOnly = localAll.filter { it.id.startsWith("local_presp_") }
                val merged = (remote + localOnly).distinctBy { it.id }.sortedByDescending { it.createdAt ?: 0L }
                PickupLocalStore.saveResponses(pb.appContext, scopeKey, merged)
                merged
            },
            onFailure = { localAll }
        )
    }

    suspend fun submitParentPickupResponse(
        call: PickupCall,
        student: Student,
        parentUid: String,
        parentName: String,
        pickerName: String,
        status: PickupResponseStatus,
        etaMinutes: Int,
        note: String = ""
    ): Result<PickupResponse> = runCatching {
        val sid = student.schoolId.ifBlank { call.schoolId }
        val scode = student.schoolCode.ifBlank { call.schoolCode }
        val scopeKey = sid.ifBlank { student.id }
        val cleanPicker = pickerName.trim().ifBlank { parentName.ifBlank { "Orang Tua / Wali" } }.take(120)
        val cleanNote = note.trim().take(300)
        val safeEta = etaMinutes.coerceIn(0, 180)
        val teacherUid = call.userId.ifBlank { student.userId }
        val now = System.currentTimeMillis()

        val payload = JSONObject()
            .put("callId", call.id)
            .put("userId", parentUid)
            .put("teacherUserId", teacherUid)
            .put("schoolId", sid)
            .put("schoolCode", scode)
            .put("studentId", student.id)
            .put("studentName", student.name)
            .put("parentName", parentName.trim().take(120))
            .put("pickerName", cleanPicker)
            .put("status", status.name)
            .put("etaMinutes", safeEta)
            .put("note", cleanNote)

        val remoteAttempt = if (!call.id.startsWith("local_pcall_")) {
            runCatching {
                val existing = pb.listRecords(
                    collection = "pickup_responses",
                    filter = "callId='${escapeFilter(call.id)}' && studentId='${escapeFilter(student.id)}'",
                    perPage = 1
                ).optJSONArray("items")?.optJSONObject(0)
                if (existing != null) {
                    pb.updateRecord("pickup_responses", existing.getString("id"), payload).toPickupResponse()
                } else {
                    pb.createRecord("pickup_responses", payload).toPickupResponse()
                }
            }
        } else {
            Result.failure(PocketBaseException(404, "Local call"))
        }

        val savedResp = if (remoteAttempt.isSuccess) {
            remoteAttempt.getOrThrow()
        } else {
            val err = remoteAttempt.exceptionOrNull()
            if (err !is PocketBaseException || err.statusCode != 404) {
                if (err != null) throw err
            }
            PickupResponse(
                id = "local_presp_${now}_${(1000..9999).random()}",
                callId = call.id,
                userId = parentUid,
                teacherUserId = teacherUid,
                schoolId = sid,
                schoolCode = scode,
                studentId = student.id,
                studentName = student.name,
                parentName = parentName.trim().take(120),
                pickerName = cleanPicker,
                status = status.name,
                etaMinutes = safeEta,
                note = cleanNote,
                createdAt = now
            )
        }
        val currentLocal = PickupLocalStore.loadResponses(pb.appContext, scopeKey)
        val updated = (listOf(savedResp) + currentLocal.filterNot { it.callId == call.id && it.studentId == student.id })
            .sortedByDescending { it.createdAt ?: 0L }
        PickupLocalStore.saveResponses(pb.appContext, scopeKey, updated)
        savedResp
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

    companion object {
        const val SHORT_HANDLE_DOMAIN = "portalsekolah.id"

        private val HONORIFIC_PREFIXES = setOf(
            "ibu", "bapak", "pak", "bu", "ustadz", "ustadzah", "ust",
            "dr", "drs", "dra", "ir", "h", "hj", "kh", "prof", "ny", "tn", "sdr", "sdri"
        )

        private val ACADEMIC_DEGREES = setOf(
            "spd", "spdi", "mpd", "sag", "skom", "ssi", "se", "sh", "msi", "mm", "gr",
            "ssos", "spsi", "skep", "ns", "st", "mt", "ma", "mhum", "mphil", "phd",
            "sp", "mp", "si", "pd", "kom", "sos", "psi", "kep", "hum"
        )

        internal fun extractTeacherShortSlug(displayName: String): Pair<String, String?> {
            // Drop everything after the first comma (e.g., ", S.Pd., M.Pd.")
            val withoutDegrees = displayName.substringBefore(',').trim()
            val rawTokens = withoutDegrees
                .lowercase(Locale.US)
                .split(Regex("[^a-z0-9]+"))
                .filter { it.isNotBlank() }
                .toMutableList()

            while (rawTokens.isNotEmpty() && rawTokens.first() in HONORIFIC_PREFIXES) {
                rawTokens.removeAt(0)
            }
            while (rawTokens.isNotEmpty() && rawTokens.last() in ACADEMIC_DEGREES) {
                rawTokens.removeAt(rawTokens.lastIndex)
            }
            // Also drop trailing single-letter degree prefixes like "s" in "Ratna Wijaya S Pd"
            while (rawTokens.size > 1 && rawTokens.last().length == 1) {
                rawTokens.removeAt(rawTokens.lastIndex)
            }

            val meaningful = rawTokens.filter { it.length >= 2 }.ifEmpty { rawTokens }
            val first = (meaningful.getOrNull(0) ?: "akun").take(12).ifBlank { "akun" }
            val second = meaningful.getOrNull(1)?.take(10)?.takeIf { it.isNotBlank() && it != first }
            return first to second
        }

        internal fun buildTeacherCandidateEmails(
            displayName: String,
            existingEmails: Set<String>
        ): List<String> {
            val (first, second) = extractTeacherShortSlug(displayName)
            val takenHandles = HashSet<String>(existingEmails.size * 2)
            existingEmails.forEach { raw ->
                val clean = raw.trim().lowercase(Locale.US)
                if (clean.isNotBlank()) {
                    takenHandles.add(clean)
                    if (clean.endsWith("@$SHORT_HANDLE_DOMAIN")) {
                        takenHandles.add(clean.substringBefore("@"))
                    }
                }
            }

            val ordered = ArrayList<String>(40)
            fun addIfFree(handle: String) {
                val lowerHandle = handle.lowercase(Locale.US)
                val fullEmail = "$lowerHandle@$SHORT_HANDLE_DOMAIN"
                if (lowerHandle !in takenHandles && fullEmail !in takenHandles) {
                    ordered.add(fullEmail)
                }
            }

            // Priority 1: guru.<nama>.1 .. guru.<nama>.9
            for (n in 1..9) {
                addIfFree("guru.$first.$n")
            }
            // Priority 2: guru.<nama>.<kedua>.1 .. 9 if 1..9 are all taken across schools
            if (!second.isNullOrBlank()) {
                for (n in 1..9) {
                    addIfFree("guru.$first.$second.$n")
                }
            }
            // Priority 3: guru.<nama>.10 .. 99 safety fallback
            for (n in 10..99) {
                addIfFree("guru.$first.$n")
            }
            return ordered
        }

        internal fun generateReadableTeacherPassword(): String {
            val digits = "23456789"
            val rnd = SecureRandom()
            return buildString(8) {
                append("Guru")
                repeat(4) { append(digits[rnd.nextInt(digits.length)]) }
            }
        }

        internal fun normalizeTeacherEmailInput(rawEmail: String): String {
            val clean = rawEmail.trim()
            if (clean.isEmpty()) return ""
            return if (!clean.contains("@") && clean.matches(Regex("^[a-zA-Z0-9][a-zA-Z0-9._-]{1,60}$"))) {
                "${clean.lowercase(Locale.US)}@$SHORT_HANDLE_DOMAIN"
            } else {
                clean
            }
        }

        internal fun isDuplicateEmailError(e: PocketBaseException): Boolean {
            if (e.statusCode != 400) return false
            val msg = e.message.lowercase(Locale.US)
            return msg.contains("email:") ||
                msg.contains("unique") ||
                msg.contains("already") ||
                msg.contains("sudah digunakan")
        }

        internal fun validateCustomResetPasswordOrNull(rawPassword: String): String? {
            val trimmed = rawPassword.trim()
            if (trimmed.isEmpty()) return null
            require(trimmed.length >= 8) { "Kata sandi baru minimal 8 karakter." }
            return trimmed
        }

        internal fun resolveSchoolAdminInfo(
            school: SchoolTenant,
            profiles: List<TeacherProfile>,
            registrations: List<SchoolRegistration> = emptyList()
        ): ResolvedSchoolAdminInfo {
            val ownerProfile = school.ownerId.takeIf { it.isNotBlank() }?.let { ownerUid ->
                profiles.firstOrNull { it.userId == ownerUid }
            }
            val adminRoleProfile = profiles.firstOrNull {
                it.schoolId == school.id &&
                    PortalRole.fromRawOrNull(it.role) == PortalRole.SCHOOL_ADMIN
            }
            val matchedProfile = ownerProfile ?: adminRoleProfile
            val matchedReg = registrations.firstOrNull {
                (it.approvedSchoolId.isNotBlank() && it.approvedSchoolId == school.id) ||
                    (school.schoolCode.isNotBlank() && it.schoolCode.equals(school.schoolCode, ignoreCase = true))
            }

            val resolvedUserId = matchedProfile?.userId?.takeIf { it.isNotBlank() }
                ?: school.ownerId.takeIf { it.isNotBlank() }
                ?: matchedReg?.approvedUserId.orEmpty()
            val resolvedName = matchedProfile?.displayName?.takeIf { it.isNotBlank() }
                ?: matchedReg?.adminName?.takeIf { it.isNotBlank() }
                ?: "Admin ${school.name}"
            val resolvedEmail = matchedProfile?.email?.takeIf { it.isNotBlank() }
                ?: matchedReg?.adminEmail.orEmpty()
            val resolvedPhone = matchedProfile?.phone?.takeIf { it.isNotBlank() }
                ?: matchedReg?.adminPhone.orEmpty()

            return ResolvedSchoolAdminInfo(
                profile = matchedProfile,
                userId = resolvedUserId,
                displayName = resolvedName,
                email = resolvedEmail,
                phone = resolvedPhone,
                mustChangePassword = matchedProfile?.mustChangePassword
            )
        }
    }
}

