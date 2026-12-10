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
    val role: String,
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
        val parsedRole = PortalRole.fromRawOrNull(prefs.getString(KEY_ROLE, null)) ?: return null
        return PocketBaseSession(
            token = token,
            userId = userId,
            email = prefs.getString(KEY_EMAIL, "") ?: "",
            displayName = prefs.getString(KEY_NAME, "") ?: "",
            role = parsedRole.raw,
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

    /**
     * Best-effort sync of the Android FCM registration token to the authenticated PocketBase
     * user record. Returns true if persisted on the server, false if the server schema doesn't
     * define the optional fcmToken field yet.
     */
    suspend fun syncDeviceFcmToken(fcmToken: String): Result<Boolean> = withContext(Dispatchers.IO) {
        runCatching {
            val active = _session.value ?: return@runCatching false
            val cleanToken = fcmToken.trim()
            if (cleanToken.isBlank()) return@runCatching false
            val body = JSONObject()
                .put("fcmToken", cleanToken)
                .put("fcmPlatform", "android")
                .put("fcmUpdatedAt", System.currentTimeMillis())
            try {
                requestJson(
                    method = "PATCH",
                    path = "/api/collections/users/records/${active.userId}",
                    body = body,
                    includeAuth = true,
                    authTokenOverride = active.token
                )
                true
            } catch (e: PocketBaseException) {
                // PocketBase returns 400/403/404 if custom fcmToken field is not added to users schema yet.
                if (e.statusCode in listOf(400, 403, 404)) {
                    Log.d(TAG, "Optional fcmToken sync skipped on server (HTTP ${e.statusCode})")
                    false
                } else {
                    throw e
                }
            }
        }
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
                val authRecordRole = PortalRole.fromRawOrNull(rec.optString("portalRole", ""))

                val baseSession = PocketBaseSession(
                    token = token,
                    userId = userId,
                    email = recEmail,
                    displayName = recName,
                    role = authRecordRole?.raw.orEmpty()
                )

                val hydrated = hydrateRoleAndTenant(
                    base = baseSession,
                    authRecordRole = authRecordRole,
                    isRefresh = false,
                    previousRole = null
                )
                saveSession(hydrated)
                hydrated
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

    private suspend fun hydrateRoleAndTenant(
        base: PocketBaseSession,
        authRecordRole: PortalRole? = null,
        isRefresh: Boolean = false,
        previousRole: String? = null
    ): PocketBaseSession {
        val safeUid = escapeFilter(base.userId)
        val authToken = base.token
        val isSuperadminAlias = base.email.equals(SUPERADMIN_EMAIL_ALIAS, ignoreCase = true)

        // 1. Check Superadmin privilege using base.token directly (never emit unhydrated session first)
        var superadminError: Throwable? = null
        val superadminMatch = try {
            val res = listRecords(
                collection = "app_superadmins",
                filter = "userId='$safeUid'",
                perPage = 1,
                authTokenOverride = authToken
            )
            (res.optJSONArray("items")?.length() ?: 0) > 0
        } catch (e: PocketBaseException) {
            if (e.statusCode == 400) {
                try {
                    val allSa = listRecords(
                        collection = "app_superadmins",
                        perPage = 100,
                        authTokenOverride = authToken
                    )
                    val items = allSa.optJSONArray("items")
                    var matched = false
                    if (items != null) {
                        for (i in 0 until items.length()) {
                            if (items.optJSONObject(i)?.optString("userId", "") == base.userId) {
                                matched = true
                                break
                            }
                        }
                    }
                    matched
                } catch (fallbackErr: Throwable) {
                    superadminError = fallbackErr
                    false
                }
            } else {
                superadminError = e
                false
            }
        } catch (e: Throwable) {
            superadminError = e
            false
        }

        if (superadminMatch) {
            return base.copy(
                role = PortalRole.SUPERADMIN.raw,
                displayName = base.displayName.ifBlank { "Superadmin Nasional" },
                schoolId = "",
                schoolName = "Portal Sekolah Indonesia",
                schoolCode = "NASIONAL",
                className = "Superadmin",
                linkedStudentId = "",
                mustChangePassword = false
            )
        }

        if (isSuperadminAlias || authRecordRole == PortalRole.SUPERADMIN) {
            if (isRefresh && previousRole == PortalRole.SUPERADMIN.raw && superadminError != null) {
                throw superadminError
            }
            val pbErr = superadminError as? PocketBaseException
            val detailMsg = when {
                pbErr != null && pbErr.statusCode in listOf(400, 403, 404) ->
                    "Struktur atau izin tabel 'app_superadmins' di server belum siap (HTTP ${pbErr.statusCode}). Buka menu 'Setup Database' di halaman login untuk menyinkronkan skema tabel terlebih dahulu."
                superadminError != null ->
                    "Gagal memverifikasi hak akses Superadmin: ${superadminError.message}"
                else ->
                    "Akun Superadmin belum tertaut di tabel 'app_superadmins'. Buka 'Setup Database' di halaman login dan centang penautan Superadmin."
            }
            throw PocketBaseException(pbErr?.statusCode ?: 403, detailMsg)
        }

        // 2. Check unified profile (school_admin / teacher / parent)
        var profileError: Throwable? = null
        val profileObj = try {
            val res = listRecords(
                collection = "teacher_profiles",
                filter = "userId='$safeUid'",
                perPage = 1,
                authTokenOverride = authToken
            )
            res.optJSONArray("items")?.optJSONObject(0)
        } catch (e: PocketBaseException) {
            if (e.statusCode == 400) {
                try {
                    val allProf = listRecords(
                        collection = "teacher_profiles",
                        perPage = 200,
                        authTokenOverride = authToken
                    )
                    val items = allProf.optJSONArray("items")
                    var found: JSONObject? = null
                    if (items != null) {
                        for (i in 0 until items.length()) {
                            val obj = items.optJSONObject(i) ?: continue
                            if (obj.optString("userId", "") == base.userId) {
                                found = obj
                                break
                            }
                        }
                    }
                    found
                } catch (fallbackErr: Throwable) {
                    profileError = fallbackErr
                    null
                }
            } else {
                profileError = e
                null
            }
        } catch (e: Throwable) {
            profileError = e
            null
        }

        if (profileObj != null && !profileObj.optBoolean("active", true)) {
            saveSession(null)
            throw PocketBaseException(403, "Akun Anda dinonaktifkan oleh Admin Sekolah.")
        }

        val profileId = profileObj?.optString("id", "").orEmpty()
        val rawRole = profileObj?.optString("role", "")?.trim().orEmpty()
        val schoolId = profileObj?.optString("schoolId", "")?.trim().orEmpty()
        val schoolCode = profileObj?.optString("schoolCode", "")?.trim().orEmpty()
        val schoolName = profileObj?.optString("schoolName", "")?.trim().orEmpty()
        val className = profileObj?.optString("className", "")?.trim().orEmpty()
        val profileDisplayName = profileObj?.optString("displayName", base.displayName)?.ifBlank { base.displayName } ?: base.displayName
        val linkedStudentId = profileObj?.optString("linkedStudentId", "")?.trim().orEmpty()
        val mustChangePassword = profileObj?.optBoolean("mustChangePassword", false) ?: false

        // 3. Verify school record & ownership
        val schoolObj = if (schoolId.isNotBlank()) {
            runCatching {
                val sRes = listRecords(
                    collection = "schools",
                    filter = "id='${escapeFilter(schoolId)}'",
                    perPage = 1,
                    authTokenOverride = authToken
                )
                sRes.optJSONArray("items")?.optJSONObject(0)
            }.getOrNull()
        } else null

        val ownedSchool = if (schoolObj != null && schoolObj.optString("ownerId", "") == base.userId) {
            schoolObj
        } else {
            runCatching {
                val oRes = listRecords(
                    collection = "schools",
                    filter = "ownerId='$safeUid'",
                    perPage = 1,
                    authTokenOverride = authToken
                )
                oRes.optJSONArray("items")?.optJSONObject(0)
            }.getOrNull()
        }

        val effectiveSchoolObj = schoolObj ?: ownedSchool
        if (effectiveSchoolObj != null && !effectiveSchoolObj.optBoolean("active", true)) {
            saveSession(null)
            throw PocketBaseException(403, "Sekolah Anda sedang disuspend / dinonaktifkan oleh Superadmin.")
        }

        // 4. Check linked student (for parent role verification)
        val childStudent = if (authRecordRole == PortalRole.PARENT ||
            PortalRole.fromRawOrNull(rawRole) == PortalRole.PARENT ||
            (profileObj == null && ownedSchool == null)
        ) {
            runCatching {
                val res = listRecords(
                    collection = "students",
                    filter = "parentUserId='$safeUid'",
                    perPage = 1,
                    authTokenOverride = authToken
                )
                res.optJSONArray("items")?.optJSONObject(0)
            }.getOrNull()
        } else null

        val childSchoolObj = if (effectiveSchoolObj == null && childStudent != null) {
            val childSchoolId = childStudent.optString("schoolId", "").trim()
            if (childSchoolId.isNotBlank()) {
                runCatching {
                    val sRes = listRecords(
                        collection = "schools",
                        filter = "id='${escapeFilter(childSchoolId)}'",
                        perPage = 1,
                        authTokenOverride = authToken
                    )
                    sRes.optJSONArray("items")?.optJSONObject(0)
                }.getOrNull()
            } else null
        } else null

        if (childSchoolObj != null && !childSchoolObj.optBoolean("active", true)) {
            saveSession(null)
            throw PocketBaseException(403, "Sekolah Anda sedang disuspend / dinonaktifkan oleh Superadmin.")
        }

        // 5. Strict, fail-closed authoritative resolution (zero default fallback to TEACHER)
        val resolvedRole = resolveAuthoritativeRole(
            isSuperadminMember = false,
            isSuperadminAlias = false,
            authRecordRole = authRecordRole,
            profileRawRole = rawRole,
            profileClassName = className,
            hasProfile = profileObj != null,
            hasOwnedSchool = ownedSchool != null,
            linkedStudentId = linkedStudentId,
            hasChildStudent = childStudent != null
        )

        if (resolvedRole == null) {
            if (isRefresh && !previousRole.isNullOrBlank() && profileError != null) {
                return base.copy(role = previousRole)
            }
            val profPbErr = profileError as? PocketBaseException
            if (profPbErr != null && profPbErr.statusCode in listOf(403, 404)) {
                throw PocketBaseException(
                    profPbErr.statusCode,
                    "Gagal memverifikasi profil & peran akun dari PocketBase (HTTP ${profPbErr.statusCode}). Pastikan skema tabel sudah disinkronkan via 'Setup Database'."
                )
            }
            throw PocketBaseException(
                403,
                "Peran akun Anda tidak terverifikasi atau belum tertaut ke sekolah/siswa (fail-closed). Hubungi Admin Sekolah atau Superadmin."
            )
        }

        val effectiveSchoolId = schoolId
            .ifBlank { effectiveSchoolObj?.optString("id", "").orEmpty() }
            .ifBlank { childStudent?.optString("schoolId", "").orEmpty() }
        val effectiveSchoolCode = schoolCode
            .ifBlank { effectiveSchoolObj?.optString("schoolCode", "").orEmpty() }
            .ifBlank { childStudent?.optString("schoolCode", "").orEmpty() }
        val effectiveSchoolName = schoolName
            .ifBlank { effectiveSchoolObj?.optString("name", "").orEmpty() }
        val effectiveLinkedStudent = linkedStudentId.ifBlank { childStudent?.optString("id", "").orEmpty() }
        val effectiveDisplayName = if (resolvedRole == PortalRole.PARENT && profileObj == null) {
            childStudent?.optString("parentName", base.displayName)?.ifBlank { base.displayName } ?: base.displayName
        } else {
            profileDisplayName
        }
        val effectiveClassName = when {
            resolvedRole == PortalRole.SCHOOL_ADMIN && className.isBlank() -> "Admin Sekolah"
            else -> className
        }

        // Best-effort self-heal so teacher_profiles stays aligned with resolved role/school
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
                updateRecord("teacher_profiles", profileId, patchBody, authTokenOverride = authToken)
            }
        }

        return base.copy(
            role = resolvedRole.raw,
            displayName = effectiveDisplayName,
            schoolId = effectiveSchoolId,
            schoolCode = effectiveSchoolCode,
            schoolName = effectiveSchoolName,
            className = effectiveClassName,
            linkedStudentId = effectiveLinkedStudent,
            mustChangePassword = mustChangePassword
        )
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
                .put("portalRole", PortalRole.SCHOOL_ADMIN.raw)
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
        displayName: String,
        portalRole: PortalRole
    ): String = withContext(Dispatchers.IO) {
        val cleanEmail = email.trim()
        val cleanName = displayName.trim().take(100)
        require(cleanEmail.contains("@") && cleanEmail.contains(".")) {
            "Masukkan alamat email yang valid untuk akun baru."
        }
        require(password.length >= 8) { "Kata sandi minimal 8 karakter." }
        require(cleanName.isNotEmpty()) { "Nama lengkap wajib diisi." }
        require(portalRole != PortalRole.SUPERADMIN) {
            "Akun Superadmin tidak dapat dibuat melalui form sekolah."
        }

        val body = JSONObject()
            .put("email", cleanEmail)
            .put("password", password)
            .put("passwordConfirm", password)
            .put("name", cleanName)
            .put("emailVisibility", true)
            .put("portalRole", portalRole.raw)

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
                val authRecordRole = PortalRole.fromRawOrNull(rec.optString("portalRole", ""))
                val refreshed = current.copy(
                    token = newToken,
                    userId = rec.optString("id", current.userId),
                    email = rec.optString("email", current.email),
                    displayName = rec.optString("name", current.displayName)
                )
                val hydrated = runCatching {
                    hydrateRoleAndTenant(
                        base = refreshed,
                        authRecordRole = authRecordRole,
                        isRefresh = true,
                        previousRole = current.role
                    )
                }.getOrElse { err ->
                    if (err is PocketBaseException && err.statusCode == 403 &&
                        (err.message.contains("dinonaktifkan", ignoreCase = true) ||
                            err.message.contains("belum tertaut", ignoreCase = true) ||
                            err.message.contains("fail-closed", ignoreCase = true))
                    ) {
                        throw err
                    }
                    // Keep refreshed token with previously verified role if backend schema/network temporarily errors
                    refreshed
                }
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
            val authRecordRole = PortalRole.fromRawOrNull(
                authRes.optJSONObject("record")?.optString("portalRole", "")
            ) ?: PortalRole.fromRawOrNull(current.role)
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

            val hydrated = hydrateRoleAndTenant(
                base = updatedBase,
                authRecordRole = authRecordRole,
                isRefresh = true,
                previousRole = current.role
            ).copy(mustChangePassword = false)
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
        rawQuery: String? = null,
        authTokenOverride: String? = null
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
            includeAuth = includeAuth,
            authTokenOverride = authTokenOverride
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

    suspend fun updateRecord(
        collection: String,
        id: String,
        body: JSONObject,
        authTokenOverride: String? = null
    ): JSONObject =
        withContext(Dispatchers.IO) {
            requestJson(
                method = "PATCH",
                path = "/api/collections/$collection/records/$id",
                body = body,
                includeAuth = true,
                authTokenOverride = authTokenOverride
            )
        }

    suspend fun uploadRecordFile(
        collection: String,
        id: String,
        fieldName: String,
        fileName: String,
        mimeType: String,
        bytes: ByteArray,
        authTokenOverride: String? = null
    ): JSONObject = withContext(Dispatchers.IO) {
        val token = authTokenOverride ?: currentToken
            ?: throw PocketBaseException(401, "Sesi PocketBase tidak ditemukan. Silakan masuk kembali.")
        val boundary = "----PortalSekolahBoundary${System.currentTimeMillis()}"
        var conn: HttpURLConnection? = null
        try {
            val url = URL("$baseUrl/api/collections/$collection/records/$id")
            conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "PATCH"
                connectTimeout = 15000
                readTimeout = 30000
                doOutput = true
                setRequestProperty("Accept", "application/json")
                setRequestProperty("Authorization", "Bearer $token")
                setRequestProperty("Content-Type", "multipart/form-data; boundary=$boundary")
            }
            val safeFileName = fileName.replace("\"", "").ifBlank { "student_photo.jpg" }
            val safeMime = mimeType.ifBlank { "image/jpeg" }
            conn.outputStream.use { os ->
                val header = buildString {
                    append("--$boundary\r\n")
                    append("Content-Disposition: form-data; name=\"$fieldName\"; filename=\"$safeFileName\"\r\n")
                    append("Content-Type: $safeMime\r\n\r\n")
                }
                os.write(header.toByteArray(Charsets.UTF_8))
                os.write(bytes)
                os.write("\r\n--$boundary--\r\n".toByteArray(Charsets.UTF_8))
                os.flush()
            }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val raw = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (code in 200..299) {
                return@withContext if (raw.isBlank()) JSONObject() else JSONObject(raw)
            }
            if (code == 401 && authTokenOverride == null) {
                saveSession(null)
            }
            throw PocketBaseException(code, parseErrorMessage(code, raw))
        } finally {
            conn?.disconnect()
        }
    }

    suspend fun uploadRecordFiles(
        collection: String,
        id: String,
        fieldName: String,
        files: List<Triple<String, String, ByteArray>>,
        authTokenOverride: String? = null
    ): JSONObject = withContext(Dispatchers.IO) {
        if (files.isEmpty()) return@withContext JSONObject()
        val token = authTokenOverride ?: currentToken
            ?: throw PocketBaseException(401, "Sesi PocketBase tidak ditemukan. Silakan masuk kembali.")
        val boundary = "----PortalSekolahMultiBoundary${System.currentTimeMillis()}"
        var conn: HttpURLConnection? = null
        try {
            val url = URL("$baseUrl/api/collections/$collection/records/$id")
            conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "PATCH"
                connectTimeout = 20000
                readTimeout = 45000
                doOutput = true
                setRequestProperty("Accept", "application/json")
                setRequestProperty("Authorization", "Bearer $token")
                setRequestProperty("Content-Type", "multipart/form-data; boundary=$boundary")
            }
            conn.outputStream.use { os ->
                files.forEachIndexed { index, (rawName, rawMime, bytes) ->
                    val safeFileName = rawName.replace("\"", "").ifBlank { "media_${index + 1}.jpg" }
                    val safeMime = rawMime.ifBlank { "image/jpeg" }
                    val header = buildString {
                        append("--$boundary\r\n")
                        append("Content-Disposition: form-data; name=\"$fieldName\"; filename=\"$safeFileName\"\r\n")
                        append("Content-Type: $safeMime\r\n\r\n")
                    }
                    os.write(header.toByteArray(Charsets.UTF_8))
                    os.write(bytes)
                    os.write("\r\n".toByteArray(Charsets.UTF_8))
                }
                os.write("--$boundary--\r\n".toByteArray(Charsets.UTF_8))
                os.flush()
            }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val raw = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (code in 200..299) {
                return@withContext if (raw.isBlank()) JSONObject() else JSONObject(raw)
            }
            if (code == 401 && authTokenOverride == null) {
                saveSession(null)
            }
            throw PocketBaseException(code, parseErrorMessage(code, raw))
        } finally {
            conn?.disconnect()
        }
    }

    fun buildFileUrl(
        collection: String,
        recordId: String,
        fileName: String,
        thumb: String? = null
    ): String {
        val cleanBase = baseUrl.trimEnd('/')
        val encodedFile = URLEncoder.encode(fileName.trim(), "UTF-8").replace("+", "%20")
        val baseFileUrl = "$cleanBase/api/files/$collection/$recordId/$encodedFile"
        return if (thumb.isNullOrBlank()) {
            baseFileUrl
        } else {
            "$baseFileUrl?thumb=${URLEncoder.encode(thumb, "UTF-8")}"
        }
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
        includeAuth: Boolean,
        authTokenOverride: String? = null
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
                    val token = authTokenOverride ?: currentToken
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

            if (code == 401 && includeAuth && authTokenOverride == null) {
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
        const val SUPERADMIN_EMAIL_ALIAS = "superadmin@portalsekolah.id"
        private const val TAG = "PocketBaseClient"

        internal fun resolveProfileRole(
            rawRole: String,
            className: String,
            hasOwnedSchool: Boolean,
            linkedStudentId: String
        ): PortalRole {
            val parsedRole = PortalRole.fromRawOrNull(rawRole)
            return when {
                parsedRole == PortalRole.SUPERADMIN -> PortalRole.SUPERADMIN
                parsedRole == PortalRole.SCHOOL_ADMIN -> PortalRole.SCHOOL_ADMIN
                hasOwnedSchool && parsedRole != PortalRole.PARENT -> PortalRole.SCHOOL_ADMIN
                className.equals("Admin Sekolah", ignoreCase = true) && parsedRole != PortalRole.PARENT -> PortalRole.SCHOOL_ADMIN
                parsedRole == PortalRole.PARENT || (parsedRole == null && linkedStudentId.isNotBlank()) -> PortalRole.PARENT
                else -> parsedRole ?: PortalRole.TEACHER
            }
        }

        internal fun resolveAuthoritativeRole(
            isSuperadminMember: Boolean,
            isSuperadminAlias: Boolean,
            authRecordRole: PortalRole?,
            profileRawRole: String?,
            profileClassName: String?,
            hasProfile: Boolean,
            hasOwnedSchool: Boolean,
            linkedStudentId: String?,
            hasChildStudent: Boolean
        ): PortalRole? {
            if (isSuperadminMember) return PortalRole.SUPERADMIN
            if (isSuperadminAlias || authRecordRole == PortalRole.SUPERADMIN) {
                return null
            }

            val parsedProfileRole = PortalRole.fromRawOrNull(profileRawRole)
            val isExplicitAdminClass = profileClassName?.trim().equals("Admin Sekolah", ignoreCase = true)
            val hasParentLink = !linkedStudentId.isNullOrBlank() || hasChildStudent

            if (authRecordRole != null) {
                return when (authRecordRole) {
                    PortalRole.SCHOOL_ADMIN -> {
                        if (hasProfile || hasOwnedSchool) PortalRole.SCHOOL_ADMIN else null
                    }
                    PortalRole.PARENT -> {
                        if (hasParentLink || hasProfile) PortalRole.PARENT else null
                    }
                    PortalRole.TEACHER -> {
                        when {
                            hasOwnedSchool -> PortalRole.SCHOOL_ADMIN
                            parsedProfileRole == PortalRole.SCHOOL_ADMIN || isExplicitAdminClass -> PortalRole.SCHOOL_ADMIN
                            hasProfile -> PortalRole.TEACHER
                            else -> null
                        }
                    }
                    PortalRole.SUPERADMIN -> null
                }
            }

            // Legacy accounts without users.portalRole: strictly fail-closed (never default to TEACHER)
            return when {
                parsedProfileRole == PortalRole.SUPERADMIN -> null
                hasOwnedSchool && parsedProfileRole != PortalRole.PARENT -> PortalRole.SCHOOL_ADMIN
                parsedProfileRole == PortalRole.SCHOOL_ADMIN -> PortalRole.SCHOOL_ADMIN
                isExplicitAdminClass && parsedProfileRole != PortalRole.PARENT -> PortalRole.SCHOOL_ADMIN
                parsedProfileRole == PortalRole.PARENT || hasParentLink -> PortalRole.PARENT
                hasProfile && parsedProfileRole == PortalRole.TEACHER -> PortalRole.TEACHER
                else -> null
            }
        }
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
