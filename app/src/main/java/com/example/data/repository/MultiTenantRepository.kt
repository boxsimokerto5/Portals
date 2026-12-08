package com.example.data.repository

import com.example.data.model.ApprovedSchoolCredentials
import com.example.data.model.AttendanceRecord
import com.example.data.model.AttendanceStatus
import com.example.data.model.CalendarNote
import com.example.data.model.CalendarNoteCategory
import com.example.data.model.ChatMessage
import com.example.data.model.ChatSenderRole
import com.example.data.model.ChatThread
import com.example.data.model.GradeRecord
import com.example.data.model.LiaisonCategory
import com.example.data.model.LiaisonNote
import com.example.data.model.PortalRole
import com.example.data.model.RegistrationStatus
import com.example.data.model.SavingsTransaction
import com.example.data.model.SavingsTxType
import com.example.data.model.SchoolInfoBanner
import com.example.data.model.SchoolRegistration
import com.example.data.model.SchoolTenant
import com.example.data.model.Student
import com.example.data.model.TeacherProfile
import com.example.data.pocketbase.PocketBaseClient
import com.example.data.pocketbase.PocketBaseClient.Companion.escapeFilter
import com.example.data.pocketbase.PocketBaseClient.Companion.parseTimestampMillis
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
        val res = pb.listRecords("schools", sort = "-created", perPage = 200)
        res.optItems { it.toSchoolTenant() }
    }

    suspend fun fetchAllProfiles(): Result<List<TeacherProfile>> = runCatching {
        val res = pb.listRecords("teacher_profiles", sort = "-created", perPage = 200)
        res.optItems { it.toAccountProfile() }
    }

    suspend fun fetchAllStudentsCount(): Int = runCatching {
        val res = pb.listRecords("students", perPage = 1)
        res.optInt("totalItems", 0)
    }.getOrDefault(0)

    suspend fun toggleSchoolActive(schoolId: String, active: Boolean): Result<Unit> = runCatching {
        pb.updateRecord("schools", schoolId, JSONObject().put("active", active))
    }

    suspend fun fetchAllInfoBanners(schoolCodeFilter: String? = null): Result<List<SchoolInfoBanner>> = runCatching {
        val filter = schoolCodeFilter?.takeIf { it.isNotBlank() }?.let {
            "schoolCode='${escapeFilter(it)}' || schoolCode=''"
        }
        val res = pb.listRecords(
            collection = "info_banners",
            filter = filter,
            sort = "sortOrder",
            perPage = 100
        )
        res.optItems { it.toBanner() }
    }

    suspend fun createInfoBanner(
        schoolCode: String,
        badge: String,
        title: String,
        subtitle: String,
        dateLabel: String,
        themeStyle: String,
        sortOrder: Int = 10
    ): Result<Unit> = runCatching {
        val cleanTitle = title.trim().take(100)
        val cleanBadge = badge.trim().ifBlank { "PENGUMUMAN" }.take(40)
        require(cleanTitle.isNotEmpty()) { "Judul pengumuman wajib diisi." }

        val body = JSONObject()
            .put("schoolCode", schoolCode.trim())
            .put("badge", cleanBadge)
            .put("title", cleanTitle)
            .put("subtitle", subtitle.trim().take(300))
            .put("dateLabel", dateLabel.trim().ifBlank { "Info Resmi" }.take(40))
            .put("themeStyle", themeStyle.ifBlank { "EMERALD" })
            .put("isActive", true)
            .put("sortOrder", sortOrder.coerceIn(0, 999))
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
        val res = pb.listRecords("school_registrations", sort = "-created", perPage = 200)
        res.optItems { it.toSchoolRegistration() }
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
            displayName = reg.adminName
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
        province: String
    ): Result<Unit> = runCatching {
        val cleanName = name.trim().take(120)
        require(cleanName.length >= 3) { "Nama sekolah minimal 3 karakter." }
        pb.updateRecord(
            "schools",
            schoolId,
            JSONObject()
                .put("name", cleanName)
                .put("npsn", npsn.trim().take(20))
                .put("city", city.trim().take(80))
                .put("province", province.trim().take(80))
        )
    }

    suspend fun fetchSchoolProfiles(schoolId: String): Result<List<TeacherProfile>> = runCatching {
        val res = pb.listRecords(
            collection = "teacher_profiles",
            filter = "schoolId='${escapeFilter(schoolId)}'",
            sort = "-created",
            perPage = 200
        )
        res.optItems { it.toAccountProfile() }
    }

    suspend fun fetchSchoolStudents(schoolId: String): Result<List<Student>> = runCatching {
        val res = pb.listRecords(
            collection = "students",
            filter = "schoolId='${escapeFilter(schoolId)}'",
            sort = "name",
            perPage = 200
        )
        res.optItems { it.toStudent() }
    }

    suspend fun createTeacherBySchoolAdmin(
        adminUid: String,
        school: SchoolTenant,
        displayName: String,
        email: String,
        password: String,
        className: String
    ): Result<Unit> = runCatching {
        val cleanName = displayName.trim().take(100)
        val cleanClass = className.trim().take(50)
        require(cleanName.isNotEmpty() && cleanClass.isNotEmpty()) {
            "Nama guru dan kelas binaan wajib diisi."
        }
        val newUserId = pb.createManagedUserAccount(email = email, password = password, displayName = cleanName)

        val profileBody = JSONObject()
            .put("userId", newUserId)
            .put("schoolId", school.id)
            .put("schoolCode", school.schoolCode)
            .put("role", PortalRole.TEACHER.raw)
            .put("displayName", cleanName)
            .put("schoolName", school.name)
            .put("className", cleanClass)
            .put("email", email.trim())
            .put("createdBy", adminUid)
            .put("active", true)
        pb.createRecord("teacher_profiles", profileBody)
    }

    suspend fun createStudentBySchoolAdmin(
        school: SchoolTenant,
        teacherUserId: String,
        studentName: String,
        nis: String,
        className: String,
        parentName: String,
        initialSavings: Long = 0L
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

        val created = pb.createRecord("students", body).toStudent()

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

    suspend fun createParentAccountAndLinkStudent(
        adminUid: String,
        school: SchoolTenant,
        parentName: String,
        email: String,
        password: String,
        targetStudent: Student
    ): Result<Unit> = runCatching {
        val cleanParent = parentName.trim().take(100)
        require(cleanParent.isNotEmpty()) { "Nama orang tua / wali wajib diisi." }

        val parentUserId = pb.createManagedUserAccount(
            email = email,
            password = password,
            displayName = cleanParent
        )

        val profileBody = JSONObject()
            .put("userId", parentUserId)
            .put("schoolId", school.id)
            .put("schoolCode", school.schoolCode)
            .put("role", PortalRole.PARENT.raw)
            .put("displayName", cleanParent)
            .put("schoolName", school.name)
            .put("className", targetStudent.className.ifBlank { "Wali Murid" })
            .put("email", email.trim())
            .put("linkedStudentId", targetStudent.id)
            .put("createdBy", adminUid)
            .put("active", true)
        pb.createRecord("teacher_profiles", profileBody)

        pb.updateRecord(
            "students",
            targetStudent.id,
            JSONObject()
                .put("parentUserId", parentUserId)
                .put("parentName", cleanParent)
        )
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

    // =========================================================================
    // PARENT / WALI MURID OPERATIONS
    // =========================================================================

    suspend fun fetchParentChildren(parentUid: String): Result<List<Student>> = runCatching {
        val res = pb.listRecords(
            collection = "students",
            filter = "parentUserId='${escapeFilter(parentUid)}'",
            sort = "name",
            perPage = 50
        )
        res.optItems { it.toStudent() }
    }

    suspend fun fetchChildAttendance(studentId: String): Result<List<AttendanceRecord>> = runCatching {
        val res = pb.listRecords(
            collection = "attendance",
            filter = "studentId='${escapeFilter(studentId)}'",
            sort = "-dateKey",
            perPage = 60
        )
        res.optItems { it.toAttendanceRecord() }
    }

    suspend fun fetchChildGrades(studentId: String): Result<List<GradeRecord>> = runCatching {
        val res = pb.listRecords(
            collection = "grades",
            filter = "studentId='${escapeFilter(studentId)}'",
            sort = "-created",
            perPage = 100
        )
        res.optItems { it.toGradeRecord() }
    }

    suspend fun fetchChildSavings(studentId: String): Result<List<SavingsTransaction>> = runCatching {
        val res = pb.listRecords(
            collection = "savings",
            filter = "studentId='${escapeFilter(studentId)}'",
            sort = "-created",
            perPage = 100
        )
        res.optItems { it.toSavingsTransaction() }
    }

    suspend fun fetchParentLiaisonNotes(studentId: String, schoolId: String): Result<List<LiaisonNote>> = runCatching {
        val safeSid = escapeFilter(studentId)
        val filter = if (schoolId.isNotBlank()) {
            "schoolId='${escapeFilter(schoolId)}' && (studentId='$safeSid' || studentId='all_class')"
        } else {
            "studentId='$safeSid'"
        }
        val res = pb.listRecords(
            collection = "liaison_notes",
            filter = filter,
            sort = "-created",
            perPage = 100
        )
        res.optItems { it.toLiaisonNote() }
    }

    suspend fun acknowledgeLiaisonNote(noteId: String): Result<Unit> = runCatching {
        pb.updateRecord("liaison_notes", noteId, JSONObject().put("parentAck", true))
    }

    suspend fun fetchParentCalendarNotes(schoolId: String): Result<List<CalendarNote>> = runCatching {
        if (schoolId.isBlank()) return@runCatching emptyList()
        val res = pb.listRecords(
            collection = "calendar_notes",
            filter = "schoolId='${escapeFilter(schoolId)}'",
            sort = "dateKey",
            perPage = 200
        )
        res.optItems { it.toCalendarNote() }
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
        val res = pb.listRecords(
            collection = "chat_messages",
            filter = "threadId='${escapeFilter(threadId)}'",
            sort = "created",
            perPage = 200
        )
        res.optItems { it.toChatMessage() }
    }

    suspend fun sendParentChatMessage(
        thread: ChatThread,
        schoolId: String,
        parentName: String,
        text: String
    ): Result<Unit> = runCatching {
        val cleanText = text.trim().take(1200)
        require(cleanText.isNotEmpty()) { "Pesan tidak boleh kosong." }

        val msgBody = JSONObject()
            .put("userId", thread.userId)
            .put("threadId", thread.id)
            .put("senderRole", ChatSenderRole.PARENT.name)
            .put("senderName", parentName.ifBlank { "Orang Tua" }.take(100))
            .put("text", cleanText)
        if (schoolId.isNotBlank()) msgBody.put("schoolId", schoolId)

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

    private inline fun <T> JSONObject.optItems(mapper: (JSONObject) -> T): List<T> {
        val arr = optJSONArray("items") ?: JSONArray()
        return buildList(arr.length()) {
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                add(mapper(obj))
            }
        }
    }

    private fun JSONObject.toSchoolTenant() = SchoolTenant(
        id = optString("id"),
        ownerId = optString("ownerId"),
        schoolCode = optString("schoolCode"),
        name = optString("name"),
        npsn = optString("npsn"),
        city = optString("city"),
        province = optString("province"),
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
        linkedStudentId = optString("linkedStudentId"),
        createdBy = optString("createdBy"),
        active = optBoolean("active", true),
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

    private fun JSONObject.toLiaisonNote() = LiaisonNote(
        id = optString("id"),
        userId = optString("userId"),
        studentId = optString("studentId"),
        studentName = optString("studentName"),
        category = optString("category", LiaisonCategory.UMUM.name),
        title = optString("title"),
        content = optString("content"),
        parentAck = optBoolean("parentAck", false),
        createdAt = parseTimestampMillis(optString("created")),
        updatedAt = parseTimestampMillis(optString("updated"))
    )

    private fun JSONObject.toCalendarNote() = CalendarNote(
        id = optString("id"),
        userId = optString("userId"),
        dateKey = optString("dateKey"),
        category = optString("category", CalendarNoteCategory.AGENDA.name),
        title = optString("title"),
        description = optString("description").takeIf { it.isNotBlank() },
        done = optBoolean("done", false),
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
}
