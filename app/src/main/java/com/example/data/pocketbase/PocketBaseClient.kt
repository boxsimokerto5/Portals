package com.example.data.pocketbase

import android.content.Context
import android.util.Log
import com.example.data.model.PortalRole
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

data class PocketBaseSession(
    val token: String,
    val userId: String,
    val email: String,
    val displayName: String,
    val role: String = PortalRole.TEACHER.raw,
    val schoolId: String = "",
    val schoolCode: String = "",
    val schoolName: String = "",
    val className: String = "",
    val linkedStudentId: String = "",
    val mustChangePassword: Boolean = false
)

class PocketBaseException(
    val statusCode: Int,
    override val message: String
) : Exception(message)

/**
 * Multi-tenant PocketBase v0.23+ / v0.40+ REST, Auth & Realtime SSE Client
 * connected to https://apiportalsekolah.areksurabaya.my.id.
 */
class PocketBaseClient(
    context: Context,
    val baseUrl: String = DEFAULT_BASE_URL
) {
    val appContext: Context = context.applicationContext
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _session = MutableStateFlow(loadStoredSession())
    val session: StateFlow<PocketBaseSession?> = _session.asStateFlow()

    val currentUserId: String? get() = _session.value?.userId
    val currentToken: String? get() = _session.value?.token

    private fun loadStoredSession(): PocketBaseSession? {
        val token = prefs.getString(KEY_TOKEN, null)?.takeIf { it.isNotBlank() } ?: return null
        val userId = prefs.getString(KEY_USER_ID, null)?.takeIf { it.isNotBlank() } ?: return null
        return PocketBaseSession(
            token = token,
            userId = userId,
            email = prefs.getString(KEY_EMAIL, "") ?: "",
            displayName = prefs.getString(KEY_NAME, "") ?: "",
            role = prefs.getString(KEY_ROLE, PortalRole.TEACHER.raw) ?: PortalRole.TEACHER.raw,
            schoolId = prefs.getString(KEY_SCHOOL_ID, "") ?: "",
            schoolCode = prefs.getString(KEY_SCHOOL_CODE, "") ?: "",
            schoolName = prefs.getString(KEY_SCHOOL_NAME, "") ?: "",
            className = prefs.getString(KEY_CLASS_NAME, "") ?: "",
            linkedStudentId = prefs.getString(KEY_LINKED_STUDENT, "") ?: "",
            mustChangePassword = prefs.getBoolean(KEY_MUST_CHANGE_PASSWORD, false)
        )
    }

    private fun saveSession(session: PocketBaseSession?) {
        if (session == null) {
            prefs.edit().clear().apply()
        } else {
            prefs.edit()
                .putString(KEY_TOKEN, session.token)
                .putString(KEY_USER_ID, session.userId)
                .putString(KEY_EMAIL, session.email)
                .putString(KEY_NAME, session.displayName)
                .putString(KEY_ROLE, session.role)
                .putString(KEY_SCHOOL_ID, session.schoolId)
                .putString(KEY_SCHOOL_CODE, session.schoolCode)
                .putString(KEY_SCHOOL_NAME, session.schoolName)
                .putString(KEY_CLASS_NAME, session.className)
                .putString(KEY_LINKED_STUDENT, session.linkedStudentId)
                .putBoolean(KEY_MUST_CHANGE_PASSWORD, session.mustChangePassword)
                .apply()
        }
        _session.value = session
    }

    fun updateSessionSchool(schoolId: String, schoolCode: String) {
        val current = _session.value ?: return
        if (current.schoolId == schoolId && current.schoolCode == schoolCode) return
        saveSession(current.copy(schoolId = schoolId, schoolCode = schoolCode))
    }

    suspend fun signInWithPassword(identity: String, password: String): Result<PocketBaseSession> =
        withContext(Dispatchers.IO) {
            runCatching {
                val cleanIdentity = identity.trim()
                require(cleanIdentity.isNotEmpty() && password.isNotEmpty()) {
                    "Username/Email dan kata sandi wajib diisi."
                }

                val authRes = authenticateWithIdentityFallback(cleanIdentity, password)
                val token = authRes.getString("token")
                val rec = authRes.getJSONObject("record")
                val userId = rec.getString("id")
                val recEmail = rec.optString("email", cleanIdentity)
                val recName = rec.optString("name", "").ifBlank { cleanIdentity.substringBefore("@") }

                val baseSession = PocketBaseSession(
                    token = token,
                    userId = userId,
                    email = recEmail,
                    displayName = recName
                )
                saveSession(baseSession)

                val hydrated = hydrateRoleAndTenant(baseSession)
                saveSession(hydrated)
                hydrated
            }.onFailure {
                // Ensure broken partial state does not remain if account is inactive
                if (_session.value?.token.isNullOrBlank()) saveSession(null)
            }
        }

    private fun authenticateWithIdentityFallback(identity: String, password: String): JSONObject {
        val primaryBody = JSONObject()
            .put("identity", identity)
            .put("password", password)
        return try {
            requestJson(
                method = "POST",
                path = "/api/collections/users/auth-with-password",
                body = primaryBody,
                includeAuth = false
            )
        } catch (e: PocketBaseException) {
            if (!identity.contains("@") && (e.statusCode == 400 || e.statusCode == 401)) {
                val fallbackIdentity = "${identity.lowercase(Locale.US)}@portalsekolah.id"
                requestJson(
                    method = "POST",
                    path = "/api/collections/users/auth-with-password",
                    body = JSONObject().put("identity", fallbackIdentity).put("password", password),
                    includeAuth = false
                )
            } else {
                throw e
            }
        }
    }

    private suspend fun hydrateRoleAndTenant(base: PocketBaseSession): PocketBaseSession {
        val safeUid = escapeFilter(base.userId)

        // 1. Check Superadmin privilege
        val superadminMatch = runCatching {
            val res = listRecords(
                collection = "app_superadmins",
                filter = "userId='$safeUid'",
                perPage = 1
            )
            (res.optJSONArray("items")?.length() ?: 0) > 0
        }.getOrDefault(false)

        if (superadminMatch) {
            return base.copy(
                role = PortalRole.SUPERADMIN.raw,
                displayName = base.displayName.ifBlank { "Superadmin Nasional" },
                schoolName = "Portal Sekolah Indonesia",
                schoolCode = "NASIONAL",
                className = "Superadmin"
            )
        }

        // 2. Check unified profile (school_admin / teacher / parent)
        val profileObj = runCatching {
            val res = listRecords(
                collection = "teacher_profiles",
                filter = "userId='$safeUid'",
                perPage = 1
            )
            res.optJSONArray("items")?.optJSONObject(0)
        }.getOrNull()

        if (profileObj != null) {
            val isProfileActive = profileObj.optBoolean("active", true)
            if (!isProfileActive) {
                saveSession(null)
                throw PocketBaseException(403, "Akun Anda dinonaktifkan oleh Admin Sekolah.")
            }

            val profileId = profileObj.optString("id", "")
            val rawRole = profileObj.optString("role", "").trim()
            val parsedRole = PortalRole.fromRawOrNull(rawRole)
            val schoolId = profileObj.optString("schoolId", "").trim()
            val schoolCode = profileObj.optString("schoolCode", "").trim()
            val schoolName = profileObj.optString("schoolName", "").trim()
            val className = profileObj.optString("className", "").trim()
            val displayName = profileObj.optString("displayName", base.displayName).ifBlank { base.displayName }
            val linkedStudentId = profileObj.optString("linkedStudentId", "").trim()
            val mustChangePassword = profileObj.optBoolean("mustChangePassword", false)

            // Verify school active state & check if user is the registered school owner
            val schoolObj = if (schoolId.isNotBlank()) {
                runCatching {
                    val sRes = listRecords("schools", filter = "id='${escapeFilter(schoolId)}'", perPage = 1)
                    sRes.optJSONArray("items")?.optJSONObject(0)
                }.getOrNull()
            } else null

            val ownedSchool = if (schoolObj != null && schoolObj.optString("ownerId", "") == base.userId) {
                schoolObj
            } else {
                runCatching {
                    val oRes = listRecords("schools", filter = "ownerId='$safeUid'", perPage = 1)
                    oRes.optJSONArray("items")?.optJSONObject(0)
                }.getOrNull()
            }

            val effectiveSchoolObj = schoolObj ?: ownedSchool
            if (effectiveSchoolObj != null && !effectiveSchoolObj.optBoolean("active", true)) {
                saveSession(null)
                throw PocketBaseException(403, "Sekolah Anda sedang dinonaktifkan oleh Superadmin.")
            }

            val resolvedRole = when {
                parsedRole == PortalRole.SUPERADMIN -> PortalRole.SUPERADMIN
                parsedRole == PortalRole.SCHOOL_ADMIN -> PortalRole.SCHOOL_ADMIN
                ownedSchool != null -> PortalRole.SCHOOL_ADMIN
                parsedRole == null && className.equals("Admin Sekolah", ignoreCase = true) -> PortalRole.SCHOOL_ADMIN
                parsedRole == PortalRole.PARENT || (parsedRole == null && linkedStudentId.isNotBlank()) -> PortalRole.PARENT
                else -> parsedRole ?: PortalRole.TEACHER
            }

            val effectiveSchoolId = schoolId.ifBlank { effectiveSchoolObj?.optString("id", "").orEmpty() }
            val effectiveSchoolCode = schoolCode.ifBlank { effectiveSchoolObj?.optString("schoolCode", "").orEmpty() }
            val effectiveSchoolName = schoolName.ifBlank { effectiveSchoolObj?.optString("name", "").orEmpty() }
            val effectiveClassName = if (resolvedRole == PortalRole.SCHOOL_ADMIN && className.isBlank()) {
                "Admin Sekolah"
            } else {
                className
            }

            // Best-effort self-heal so PocketBase profile stays consistent with resolved role/school
            if (profileId.isNotBlank() && (
                    rawRole != resolvedRole.raw ||
                        (schoolId.isBlank() && effectiveSchoolId.isNotBlank())
                    )
            ) {
                runCatching {
                    val patchBody = JSONObject().put("role", resolvedRole.raw)
                    if (schoolId.isBlank() && effectiveSchoolId.isNotBlank()) {
                        patchBody.put("schoolId", effectiveSchoolId)
                    }
                    if (schoolCode.isBlank() && effectiveSchoolCode.isNotBlank()) {
                        patchBody.put("schoolCode", effectiveSchoolCode)
                    }
                    if (schoolName.isBlank() && effectiveSchoolName.isNotBlank()) {
                        patchBody.put("schoolName", effectiveSchoolName)
                    }
                    updateRecord("teacher_profiles", profileId, patchBody)
                }
            }

            return base.copy(
                role = resolvedRole.raw,
                displayName = displayName,
                schoolId = effectiveSchoolId,
                schoolCode = effectiveSchoolCode,
                schoolName = effectiveSchoolName,
                className = effectiveClassName,
                linkedStudentId = linkedStudentId,
                mustChangePassword = mustChangePassword
            )
        }

        // 3. Fallback: check if user is an owner of any school record
        val ownedSchool = runCatching {
            val res = listRecords("schools", filter = "ownerId='$safeUid'", perPage = 1)
            res.optJSONArray("items")?.optJSONObject(0)
        }.getOrNull()
        if (ownedSchool != null) {
            if (!ownedSchool.optBoolean("active", true)) {
                saveSession(null)
                throw PocketBaseException(403, "Sekolah Anda sedang dinonaktifkan oleh Superadmin.")
            }
            return base.copy(
                role = PortalRole.SCHOOL_ADMIN.raw,
                schoolId = ownedSchool.optString("id", ""),
                schoolCode = ownedSchool.optString("schoolCode", ""),
                schoolName = ownedSchool.optString("name", ""),
                className = "Admin Sekolah"
            )
        }

        // 4. Fallback: check if user is linked as parent on any student record
        val childStudent = runCatching {
            val res = listRecords("students", filter = "parentUserId='$safeUid'", perPage = 1)
            res.optJSONArray("items")?.optJSONObject(0)
        }.getOrNull()
        if (childStudent != null) {
            return base.copy(
                role = PortalRole.PARENT.raw,
                schoolId = childStudent.optString("schoolId", ""),
                schoolCode = childStudent.optString("schoolCode", ""),
                displayName = childStudent.optString("parentName", base.displayName).ifBlank { base.displayName },
                linkedStudentId = childStudent.optString("id", "")
            )
        }

        return base
    }

    /**
     * Registers a new School Admin account + creates the multi-tenant school in `schools`.
     */
    suspend fun registerSchoolAdmin(
        adminName: String,
        email: String,
        password: String,
        schoolName: String,
        schoolCode: String,
        npsn: String = "",
        city: String = "",
        province: String = ""
    ): Result<PocketBaseSession> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanName = adminName.trim().take(100)
            val cleanEmail = email.trim()
            val cleanSchool = schoolName.trim().take(120)
            val normalizedCode = normalizeSchoolCode(schoolCode.ifBlank { cleanSchool })
            val cleanNpsn = npsn.trim().take(20)
            val cleanCity = city.trim().take(80)
            val cleanProvince = province.trim().take(80)

            require(cleanName.isNotEmpty()) { "Nama Admin Sekolah wajib diisi." }
            require(cleanEmail.contains("@") && cleanEmail.contains(".")) { "Masukkan alamat email yang valid." }
            require(password.length >= 8) { "Kata sandi minimal 8 karakter." }
            require(cleanSchool.length >= 3) { "Nama sekolah minimal 3 karakter." }

            // 1. Register user
            val createUserBody = JSONObject()
                .put("email", cleanEmail)
                .put("password", password)
                .put("passwordConfirm", password)
                .put("name", cleanName)
                .put("emailVisibility", true)
            requestJson(
                method = "POST",
                path = "/api/collections/users/records",
                body = createUserBody,
                includeAuth = false
            )

            // 2. Authenticate
            val authRes = requestJson(
                method = "POST",
                path = "/api/collections/users/auth-with-password",
                body = JSONObject().put("identity", cleanEmail).put("password", password),
                includeAuth = false
            )
            val token = authRes.getString("token")
            val userId = authRes.getJSONObject("record").getString("id")

            var sessionObj = PocketBaseSession(
                token = token,
                userId = userId,
                email = cleanEmail,
                displayName = cleanName,
                role = PortalRole.SCHOOL_ADMIN.raw,
                schoolCode = normalizedCode,
                schoolName = cleanSchool,
                className = "Admin Sekolah"
            )
            saveSession(sessionObj)

            // 3. Create unique multi-tenant school record
            val schoolBody = JSONObject()
                .put("ownerId", userId)
                .put("schoolCode", normalizedCode)
                .put("name", cleanSchool)
                .put("active", true)
            if (cleanNpsn.isNotEmpty()) schoolBody.put("npsn", cleanNpsn)
            if (cleanCity.isNotEmpty()) schoolBody.put("city", cleanCity)
            if (cleanProvince.isNotEmpty()) schoolBody.put("province", cleanProvince)

            val createdSchool = createRecord("schools", schoolBody)
            val schoolId = createdSchool.optString("id", "")
            sessionObj = sessionObj.copy(schoolId = schoolId)
            saveSession(sessionObj)

            // 4. Create admin profile in teacher_profiles
            val profileBody = JSONObject()
                .put("userId", userId)
                .put("schoolId", schoolId)
                .put("schoolCode", normalizedCode)
                .put("role", PortalRole.SCHOOL_ADMIN.raw)
                .put("displayName", cleanName)
                .put("schoolName", cleanSchool)
                .put("className", "Admin Sekolah")
                .put("email", cleanEmail)
                .put("createdBy", userId)
                .put("active", true)
                .put("mustChangePassword", false)
            createRecord("teacher_profiles", profileBody)

            sessionObj
        }
    }

    /**
     * Creates a new user account in PocketBase `users` WITHOUT overwriting the currently logged-in
     * School Admin session. Returns the created user's PocketBase ID.
     */
    suspend fun createManagedUserAccount(
        email: String,
        password: String,
        displayName: String
    ): String = withContext(Dispatchers.IO) {
        val cleanEmail = email.trim()
        val cleanName = displayName.trim().take(100)
        require(cleanEmail.contains("@") && cleanEmail.contains(".")) {
            "Masukkan alamat email yang valid untuk akun baru."
        }
        require(password.length >= 8) { "Kata sandi minimal 8 karakter." }
        require(cleanName.isNotEmpty()) { "Nama lengkap wajib diisi." }

        val body = JSONObject()
            .put("email", cleanEmail)
            .put("password", password)
            .put("passwordConfirm", password)
            .put("name", cleanName)
            .put("emailVisibility", true)

        val created = requestJson(
            method = "POST",
            path = "/api/collections/users/records",
            body = body,
            includeAuth = false
        )
        created.getString("id")
    }

    suspend fun ensureSchoolRecord(
        ownerId: String,
        schoolCode: String,
        schoolName: String
    ): String = withContext(Dispatchers.IO) {
        val safeCode = normalizeSchoolCode(schoolCode.ifBlank { schoolName })
        val safeOwner = escapeFilter(ownerId)
        val existing = runCatching {
            listRecords(
                collection = "schools",
                filter = "ownerId='$safeOwner'",
                perPage = 1
            )
        }.getOrNull()

        val first = existing?.optJSONArray("items")?.optJSONObject(0)
        if (first != null) {
            return@withContext first.optString("id", "")
        }

        val cleanName = schoolName.trim().ifBlank { "SDN Nusantara 01" }.take(120)
        val createdPrimary = runCatching {
            val body = JSONObject()
                .put("ownerId", ownerId)
                .put("schoolCode", safeCode)
                .put("name", cleanName)
                .put("active", true)
            createRecord("schools", body)
        }.getOrNull()

        if (createdPrimary != null) {
            return@withContext createdPrimary.optString("id", "")
        }

        // If base schoolCode is already claimed by another tenant, append user-unique suffix
        val suffix = ownerId.takeLast(5).uppercase(Locale.US).ifBlank { "USR" }
        val uniqueCode = "${safeCode.take(33)}-$suffix"
        val createdFallback = runCatching {
            val body = JSONObject()
                .put("ownerId", ownerId)
                .put("schoolCode", uniqueCode)
                .put("name", cleanName)
                .put("active", true)
            createRecord("schools", body)
        }.getOrNull()

        createdFallback?.optString("id", "") ?: ""
    }

    suspend fun refreshSessionIfPresent() = withContext(Dispatchers.IO) {
        val current = _session.value ?: return@withContext
        try {
            val res = requestJson(
                method = "POST",
                path = "/api/collections/users/auth-refresh",
                body = JSONObject(),
                includeAuth = true
            )
            val newToken = res.optString("token", "")
            val rec = res.optJSONObject("record")
            if (newToken.isNotBlank() && rec != null) {
                val refreshed = current.copy(
                    token = newToken,
                    userId = rec.optString("id", current.userId),
                    email = rec.optString("email", current.email),
                    displayName = rec.optString("name", current.displayName)
                )
                saveSession(refreshed)
                val hydrated = hydrateRoleAndTenant(refreshed)
                saveSession(hydrated)
            }
        } catch (e: PocketBaseException) {
            if (e.statusCode == 401 || e.statusCode == 403) {
                saveSession(null)
            }
        } catch (_: Exception) {
            // Keep cached session when offline
        }
    }

    suspend fun changeOwnPassword(
        oldPassword: String,
        newPassword: String
    ): Result<PocketBaseSession> = withContext(Dispatchers.IO) {
        runCatching {
            val current = _session.value
                ?: throw PocketBaseException(401, "Sesi login tidak ditemukan. Silakan masuk kembali.")
            require(oldPassword.isNotEmpty()) { "Kata sandi awal wajib diisi." }
            require(newPassword.length >= 8) { "Kata sandi baru minimal 8 karakter." }
            require(newPassword != oldPassword) {
                "Kata sandi baru tidak boleh sama dengan kata sandi awal."
            }

            // 1. Update password on PocketBase `users` collection (validates oldPassword server-side)
            try {
                updateRecord(
                    collection = "users",
                    id = current.userId,
                    body = JSONObject()
                        .put("oldPassword", oldPassword)
                        .put("password", newPassword)
                        .put("passwordConfirm", newPassword)
                )
            } catch (e: PocketBaseException) {
                if (e.statusCode == 400 && e.message.contains("oldPassword", ignoreCase = true)) {
                    throw PocketBaseException(400, "Kata sandi awal tidak sesuai. Periksa kembali kata sandi Anda.")
                }
                throw e
            }

            // 2. Re-authenticate immediately because PocketBase rotates tokenKey when password changes
            val identity = current.email.ifBlank { current.userId }
            val authRes = authenticateWithIdentityFallback(identity, newPassword)
            val newToken = authRes.getString("token")
            val updatedBase = current.copy(token = newToken)
            saveSession(updatedBase)

            // 3. Clear mustChangePassword flag on unified profile
            val safeUid = escapeFilter(current.userId)
            val profRes = listRecords(
                collection = "teacher_profiles",
                filter = "userId='$safeUid'",
                perPage = 1
            )
            val profId = profRes.optJSONArray("items")?.optJSONObject(0)?.optString("id", "").orEmpty()
            if (profId.isNotBlank()) {
                updateRecord(
                    collection = "teacher_profiles",
                    id = profId,
                    body = JSONObject().put("mustChangePassword", false)
                )
            }

            val hydrated = hydrateRoleAndTenant(updatedBase).copy(mustChangePassword = false)
            saveSession(hydrated)
            hydrated
        }
    }

    suspend fun requestPasswordReset(email: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanEmail = email.trim()
            require(cleanEmail.contains("@") && cleanEmail.contains(".")) {
                "Alamat email akun tidak valid."
            }
            requestJson(
                method = "POST",
                path = "/api/collections/users/request-password-reset",
                body = JSONObject().put("email", cleanEmail),
                includeAuth = false
            )
            Unit
        }
    }

    fun signOut() {
        saveSession(null)
    }

    suspend fun listRecords(
        collection: String,
        filter: String? = null,
        sort: String? = null,
        perPage: Int = 200,
        page: Int = 1,
        includeAuth: Boolean = true,
        rawQuery: String? = null
    ): JSONObject = withContext(Dispatchers.IO) {
        val query = rawQuery ?: buildString {
            append("page=").append(page).append("&perPage=").append(perPage)
            if (!filter.isNullOrBlank()) {
                append("&filter=").append(URLEncoder.encode(filter, "UTF-8"))
            }
            if (!sort.isNullOrBlank()) {
                append("&sort=").append(URLEncoder.encode(sort, "UTF-8"))
            }
        }
        requestJson(
            method = "GET",
            path = "/api/collections/$collection/records?$query",
            body = null,
            includeAuth = includeAuth
        )
    }

    suspend fun listAllRecords(
        collection: String,
        filter: String? = null,
        sort: String? = null,
        perPage: Int = 200,
        includeAuth: Boolean = true,
        maxPages: Int = 25
    ): List<JSONObject> = withContext(Dispatchers.IO) {
        val result = mutableListOf<JSONObject>()
        var page = 1
        while (page <= maxPages) {
            val res = listRecords(
                collection = collection,
                filter = filter,
                sort = sort,
                perPage = perPage,
                page = page,
                includeAuth = includeAuth
            )
            val items = res.optJSONArray("items") ?: break
            for (i in 0 until items.length()) {
                val obj = items.optJSONObject(i) ?: continue
                result.add(obj)
            }
            val totalPages = res.optInt("totalPages", 1)
            if (page >= totalPages || items.length() == 0) break
            page++
        }
        result
    }

    suspend fun createRecord(
        collection: String,
        body: JSONObject,
        includeAuth: Boolean = true
    ): JSONObject =
        withContext(Dispatchers.IO) {
            requestJson(
                method = "POST",
                path = "/api/collections/$collection/records",
                body = body,
                includeAuth = includeAuth
            )
        }

    suspend fun updateRecord(collection: String, id: String, body: JSONObject): JSONObject =
        withContext(Dispatchers.IO) {
            requestJson(
                method = "PATCH",
                path = "/api/collections/$collection/records/$id",
                body = body,
                includeAuth = true
            )
        }

    suspend fun deleteRecord(collection: String, id: String): Unit =
        withContext(Dispatchers.IO) {
            requestJson(
                method = "DELETE",
                path = "/api/collections/$collection/records/$id",
                body = null,
                includeAuth = true
            )
        }

    /**
     * Subscribes to PocketBase Realtime SSE (/api/realtime) for instant updates across
     * multiple devices (superadmin, school admin, teachers, parents).
     */
    suspend fun runRealtimeLoop(
        collections: List<String>,
        onCollectionEvent: suspend (String) -> Unit
    ) = withContext(Dispatchers.IO) {
        var backoffMs = 2000L
        while (isActive) {
            var conn: HttpURLConnection? = null
            try {
                val url = URL("$baseUrl/api/realtime")
                conn = (url.openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 10000
                    readTimeout = 90000
                    setRequestProperty("Accept", "text/event-stream")
                    setRequestProperty("Cache-Control", "no-cache")
                    currentToken?.takeIf { it.isNotBlank() }?.let {
                        setRequestProperty("Authorization", "Bearer $it")
                    }
                }
                if (conn.responseCode in 200..299) {
                    backoffMs = 2000L
                    BufferedReader(InputStreamReader(conn.inputStream)).use { reader ->
                        var currentEvent = ""
                        val dataBuilder = StringBuilder()
                        while (isActive) {
                            val line = reader.readLine() ?: break
                            when {
                                line.startsWith("event:") -> {
                                    currentEvent = line.removePrefix("event:").trim()
                                }
                                line.startsWith("data:") -> {
                                    if (dataBuilder.isNotEmpty()) dataBuilder.append('\n')
                                    dataBuilder.append(line.removePrefix("data:").trim())
                                }
                                line.isEmpty() -> {
                                    val payload = dataBuilder.toString()
                                    dataBuilder.clear()
                                    if (currentEvent == "PB_CONNECT" && payload.isNotBlank()) {
                                        val clientId = runCatching {
                                            JSONObject(payload).optString("clientId", "")
                                        }.getOrDefault("")
                                        if (clientId.isNotBlank()) {
                                            sendRealtimeSubscriptions(clientId, collections)
                                        }
                                    } else if (currentEvent.isNotBlank()) {
                                        val col = currentEvent.substringBefore("/")
                                        onCollectionEvent(col)
                                    }
                                    currentEvent = ""
                                }
                            }
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.d(TAG, "Realtime SSE reconnect: ${e.message}")
            } finally {
                conn?.disconnect()
            }
            delay(backoffMs)
            backoffMs = (backoffMs * 2).coerceAtMost(15000L)
        }
    }

    private fun sendRealtimeSubscriptions(clientId: String, collections: List<String>) {
        val body = JSONObject()
            .put("clientId", clientId)
            .put("subscriptions", JSONArray(collections))
        runCatching {
            requestJson(
                method = "POST",
                path = "/api/realtime",
                body = body,
                includeAuth = currentToken != null
            )
        }
    }

    private fun requestJson(
        method: String,
        path: String,
        body: JSONObject?,
        includeAuth: Boolean
    ): JSONObject {
        var conn: HttpURLConnection? = null
        try {
            val url = URL("$baseUrl$path")
            conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = method
                connectTimeout = 10000
                readTimeout = 15000
                setRequestProperty("Accept", "application/json")
                if (body != null) {
                    setRequestProperty("Content-Type", "application/json; charset=utf-8")
                    doOutput = true
                }
                if (includeAuth) {
                    val token = currentToken
                        ?: throw PocketBaseException(401, "Sesi PocketBase tidak ditemukan. Silakan masuk kembali.")
                    setRequestProperty("Authorization", "Bearer $token")
                }
            }
            if (body != null) {
                conn.outputStream.use { os ->
                    os.write(body.toString().toByteArray(Charsets.UTF_8))
                }
            }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val raw = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (code in 200..299) {
                return if (raw.isBlank()) JSONObject() else JSONObject(raw)
            }

            if (code == 401 && includeAuth) {
                saveSession(null)
            }
            throw PocketBaseException(code, parseErrorMessage(code, raw))
        } finally {
            conn?.disconnect()
        }
    }

    private fun parseErrorMessage(statusCode: Int, raw: String): String {
        val fallback = when (statusCode) {
            400 -> "Data yang dikirim tidak valid atau sudah digunakan."
            401 -> "Username/email atau kata sandi salah, atau sesi telah berakhir."
            403 -> "Akses ditolak oleh aturan keamanan PocketBase."
            404 -> "Data atau koleksi PocketBase tidak ditemukan."
            else -> "Gagal terhubung ke server PocketBase (HTTP $statusCode)."
        }
        return try {
            val obj = JSONObject(raw)
            val msg = obj.optString("message", "").trim()
            val data = obj.optJSONObject("data")
            val fieldErr = if (data != null && data.length() > 0) {
                val firstKey = data.keys().next()
                val detail = data.optJSONObject(firstKey)?.optString("message", "")
                if (!detail.isNullOrBlank()) "$firstKey: $detail" else null
            } else null
            when {
                fieldErr != null -> "$msg ($fieldErr)"
                msg.isNotBlank() -> msg
                else -> fallback
            }
        } catch (_: Exception) {
            fallback
        }
    }

    companion object {
        const val DEFAULT_BASE_URL = "https://apiportalsekolah.areksurabaya.my.id"
        private const val SUPERADMIN_EMAIL_ALIAS = "superadmin@portalsekolah.id"
        private const val TAG = "PocketBaseClient"
        private const val PREFS_NAME = "pb_portal_session"
        private const val KEY_TOKEN = "pb_token"
        private const val KEY_USER_ID = "pb_user_id"
        private const val KEY_EMAIL = "pb_email"
        private const val KEY_NAME = "pb_display_name"
        private const val KEY_ROLE = "pb_role"
        private const val KEY_SCHOOL_ID = "pb_school_id"
        private const val KEY_SCHOOL_CODE = "pb_school_code"
        private const val KEY_SCHOOL_NAME = "pb_school_name"
        private const val KEY_CLASS_NAME = "pb_class_name"
        private const val KEY_LINKED_STUDENT = "pb_linked_student"
        private const val KEY_MUST_CHANGE_PASSWORD = "pb_must_change_password"

        fun escapeFilter(value: String): String =
            value.replace("\\", "\\\\").replace("'", "\\'")

        fun normalizeSchoolCode(input: String): String {
            val upper = input.trim().uppercase(Locale.US)
                .replace(Regex("[^A-Z0-9]+"), "-")
                .trim('-')
            return upper.ifBlank { "SDN-NUSANTARA-01" }.take(40)
        }

        fun parseTimestampMillis(raw: String?): Long {
            if (raw.isNullOrBlank()) return System.currentTimeMillis()
            val patterns = listOf(
                "yyyy-MM-dd HH:mm:ss.SSSX",
                "yyyy-MM-dd HH:mm:ssX",
                "yyyy-MM-dd'T'HH:mm:ss.SSSX",
                "yyyy-MM-dd'T'HH:mm:ssX",
                "yyyy-MM-dd HH:mm:ss"
            )
            for (pattern in patterns) {
                try {
                    val fmt = SimpleDateFormat(pattern, Locale.US).apply {
                        timeZone = TimeZone.getTimeZone("UTC")
                    }
                    val date: Date? = fmt.parse(raw)
                    if (date != null) return date.time
                } catch (_: Exception) {
                }
            }
            return System.currentTimeMillis()
        }
    }
}
