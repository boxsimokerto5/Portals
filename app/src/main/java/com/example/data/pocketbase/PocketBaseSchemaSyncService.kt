package com.example.data.pocketbase

import android.content.Context
import com.example.data.model.PortalRole
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class SchemaCollectionPreview(
    val name: String,
    val fieldCount: Int,
    val alreadyExists: Boolean
)

data class SuperuserDbSession(
    val serverUrl: String,
    val email: String,
    val token: String,
    val existingCollectionNames: Set<String>,
    val schemaPreviews: List<SchemaCollectionPreview>
)

data class SchemaSyncReport(
    val serverUrl: String,
    val createdCollections: List<String>,
    val updatedCollections: List<String>,
    val superadminAccountNote: String,
    val repairedProfilesNote: String = ""
)

/**
 * Ephemeral PocketBase Superuser (_superusers) authentication and schema import service.
 * Credentials and tokens are kept strictly in memory while the Codebase sync sheet is open.
 */
class PocketBaseSchemaSyncService {

    suspend fun loadSchemaCollectionNames(context: Context): List<Pair<String, Int>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val arr = readBundledSchemaArray(context)
                buildList {
                    for (i in 0 until arr.length()) {
                        val obj = arr.getJSONObject(i)
                        add(obj.getString("name") to (obj.optJSONArray("fields")?.length() ?: 0))
                    }
                }
            }.getOrDefault(emptyList())
        }

    suspend fun authenticateSuperuser(
        context: Context,
        rawServerUrl: String,
        email: String,
        password: String
    ): Result<SuperuserDbSession> = withContext(Dispatchers.IO) {
        runCatching {
            val serverUrl = normalizeServerUrl(rawServerUrl)
            val cleanEmail = email.trim()
            require(cleanEmail.isNotEmpty() && password.isNotEmpty()) {
                "Email dan kata sandi Superuser PocketBase wajib diisi."
            }

            val authBody = JSONObject()
                .put("identity", cleanEmail)
                .put("password", password)

            val authRes = try {
                requestJson(
                    serverUrl = serverUrl,
                    method = "POST",
                    path = "/api/collections/_superusers/auth-with-password",
                    body = authBody,
                    token = null
                )
            } catch (e: PocketBaseException) {
                if (e.statusCode == 404) {
                    requestJson(
                        serverUrl = serverUrl,
                        method = "POST",
                        path = "/api/admins/auth-with-password",
                        body = authBody,
                        token = null
                    )
                } else {
                    throw e
                }
            }

            val token = authRes.getString("token")
            val adminEmail = authRes.optJSONObject("record")?.optString("email", cleanEmail)
                ?: authRes.optJSONObject("admin")?.optString("email", cleanEmail)
                ?: cleanEmail

            val existing = fetchServerCollectionsMap(serverUrl, token)
            val bundled = readBundledSchemaArray(context)
            val previews = buildList {
                for (i in 0 until bundled.length()) {
                    val col = bundled.getJSONObject(i)
                    val name = col.getString("name")
                    add(
                        SchemaCollectionPreview(
                            name = name,
                            fieldCount = col.optJSONArray("fields")?.length() ?: 0,
                            alreadyExists = existing.containsKey(name)
                        )
                    )
                }
            }

            SuperuserDbSession(
                serverUrl = serverUrl,
                email = adminEmail,
                token = token,
                existingCollectionNames = existing.keys,
                schemaPreviews = previews
            )
        }
    }

    suspend fun syncSchemaToDatabase(
        context: Context,
        superuser: SuperuserDbSession,
        linkOrCreateAppSuperadmin: Boolean,
        appSuperadminPassword: String?
    ): Result<SchemaSyncReport> = withContext(Dispatchers.IO) {
        runCatching {
            val serverUrl = superuser.serverUrl
            val token = superuser.token
            val existingByName = fetchServerCollectionsMap(serverUrl, token)
            val bundled = readBundledSchemaArray(context)

            val schemaIdToServerId = mutableMapOf<String, String>()
            val existingUsersId = existingByName["users"]?.optString("id", "").orEmpty()
            if (existingUsersId.isNotBlank()) {
                schemaIdToServerId["_pb_users_auth_"] = existingUsersId
            }

            val createdNames = mutableListOf<String>()
            val updatedNames = mutableListOf<String>()

            for (i in 0 until bundled.length()) {
                val col = bundled.getJSONObject(i)
                val schemaId = col.getString("id")
                val name = col.getString("name")
                val existing = existingByName[name]
                if (existing != null) {
                    schemaIdToServerId[schemaId] = existing.getString("id")
                    updatedNames.add(name)
                } else {
                    schemaIdToServerId[schemaId] = schemaId
                    createdNames.add(name)
                }
            }

            val preparedCollections = JSONArray()
            for (i in 0 until bundled.length()) {
                val rawCol = JSONObject(bundled.getJSONObject(i).toString())
                val name = rawCol.getString("name")
                val existing = existingByName[name]
                if (existing != null) {
                    rawCol.put("id", existing.getString("id"))
                }

                // Preserve existing field IDs when field name & type match, and remap relation collectionIds
                val existingFieldIds = mutableMapOf<String, Pair<String, String>>()
                val exFields = existing?.optJSONArray("fields") ?: existing?.optJSONArray("schema")
                if (exFields != null) {
                    for (f in 0 until exFields.length()) {
                        val fObj = exFields.getJSONObject(f)
                        val fName = fObj.optString("name", "")
                        val fId = fObj.optString("id", "")
                        val fType = fObj.optString("type", "")
                        if (fName.isNotBlank() && fId.isNotBlank()) {
                            existingFieldIds[fName] = fId to fType
                        }
                    }
                }

                val fields = rawCol.optJSONArray("fields")
                if (fields != null) {
                    for (f in 0 until fields.length()) {
                        val fieldObj = fields.getJSONObject(f)
                        val fName = fieldObj.getString("name")
                        val fType = fieldObj.optString("type", "")
                        existingFieldIds[fName]?.let { (exId, exType) ->
                            if (exType.isBlank() || exType == fType) {
                                fieldObj.put("id", exId)
                            }
                        }

                        if (fType == "relation") {
                            val refId = fieldObj.optString("collectionId")
                            val mappedId = schemaIdToServerId[refId]
                            if (!mappedId.isNullOrBlank()) {
                                fieldObj.put("collectionId", mappedId)
                            }
                        }
                    }
                }

                preparedCollections.put(rawCol)
            }

            // Import collections safely with deleteMissing = false so existing users/system tables remain intact
            val importBody = JSONObject()
                .put("collections", preparedCollections)
                .put("deleteMissing", false)

            requestJson(
                serverUrl = serverUrl,
                method = "PUT",
                path = "/api/collections/import",
                body = importBody,
                token = token
            )

            val verifyNote = verifyAndPatchCriticalCollections(
                serverUrl = serverUrl,
                token = token,
                preparedCollections = preparedCollections
            )

            val usersRoleFieldNote = ensureUsersPortalRoleField(
                serverUrl = serverUrl,
                token = token,
                usersCollection = existingByName["users"]
            )

            val manageRuleNote = configureUsersManageRule(
                serverUrl = serverUrl,
                token = token,
                usersId = existingUsersId
            )

            val saNote = if (linkOrCreateAppSuperadmin) {
                ensureAppSuperadminRecord(
                    serverUrl = serverUrl,
                    token = token,
                    usersCollection = existingByName["users"],
                    appSuperadminPassword = appSuperadminPassword
                )
            } else {
                "Sinkronisasi tabel selesai tanpa mengubah akun login aplikasi."
            }

            val repairedNote = listOf(
                verifyNote,
                usersRoleFieldNote,
                reconcileExistingProfiles(serverUrl = serverUrl, token = token),
                manageRuleNote
            ).filter { it.isNotBlank() }.joinToString("\n")

            SchemaSyncReport(
                serverUrl = serverUrl,
                createdCollections = createdNames,
                updatedCollections = updatedNames,
                superadminAccountNote = saNote,
                repairedProfilesNote = repairedNote
            )
        }
    }

    private fun verifyAndPatchCriticalCollections(
        serverUrl: String,
        token: String,
        preparedCollections: JSONArray
    ): String {
        val liveByName = fetchServerCollectionsMap(serverUrl, token)
        val required = listOf("app_superadmins", "schools", "teacher_profiles")
        for (reqName in required) {
            if (!liveByName.containsKey(reqName)) {
                throw PocketBaseException(
                    500,
                    "Tabel '$reqName' belum muncul di PocketBase setelah impor skema. Periksa versi PocketBase atau jalankan ulang sinkronisasi."
                )
            }
        }

        val criticalNames = setOf(
            "app_superadmins",
            "schools",
            "teacher_profiles",
            "school_subjects",
            "attendance_rules",
            "pickup_calls",
            "pickup_responses",
            "students",
            "attendance",
            "grades",
            "savings",
            "school_billing_configs",
            "billing_invoices",
            "billing_payments",
            "liaison_notes",
            "liaison_replies",
            "liaison_acks",
            "calendar_notes",
            "chat_threads",
            "chat_messages"
        )
        val ruleKeys = listOf("listRule", "viewRule", "createRule", "updateRule", "deleteRule")
        var patchedCount = 0

        for (i in 0 until preparedCollections.length()) {
            val expected = preparedCollections.getJSONObject(i)
            val name = expected.getString("name")
            if (name !in criticalNames) continue
            val live = liveByName[name] ?: continue
            val liveId = live.getString("id")

            var needsPatch = false
            val patchBody = JSONObject()
            for (rk in ruleKeys) {
                val expectedVal = if (expected.isNull(rk)) JSONObject.NULL else expected.optString(rk, "")
                val liveVal = if (live.isNull(rk)) JSONObject.NULL else live.optString(rk, "")
                if (expectedVal != liveVal) {
                    patchBody.put(rk, expectedVal)
                    needsPatch = true
                }
            }

            val expectedFields = expected.optJSONArray("fields")
            val liveFields = live.optJSONArray("fields") ?: live.optJSONArray("schema")
            if (expectedFields != null && liveFields != null) {
                val liveFieldNames = buildSet {
                    for (f in 0 until liveFields.length()) {
                        add(liveFields.getJSONObject(f).optString("name", ""))
                    }
                }
                for (f in 0 until expectedFields.length()) {
                    val fName = expectedFields.getJSONObject(f).optString("name", "")
                    if (fName.isNotBlank() && fName !in liveFieldNames) {
                        patchBody.put("fields", expectedFields)
                        needsPatch = true
                        break
                    }
                }
            }

            if (needsPatch) {
                requestJson(
                    serverUrl = serverUrl,
                    method = "PATCH",
                    path = "/api/collections/$liveId",
                    body = patchBody,
                    token = token
                )
                patchedCount++
            }
        }

        return if (patchedCount > 0) {
            "$patchedCount tabel inti diperkuat aturan akses & field-nya (app_superadmins, teacher_profiles, schools)."
        } else {
            "Verifikasi skema & aturan akses tabel inti (app_superadmins, schools, teacher_profiles) valid."
        }
    }

    private fun ensureUsersPortalRoleField(
        serverUrl: String,
        token: String,
        usersCollection: JSONObject?
    ): String {
        val col = usersCollection ?: return ""
        val usersId = col.optString("id", "").trim()
        if (usersId.isBlank()) return ""

        val usesFieldsKey = col.has("fields")
        val arrayKey = if (usesFieldsKey) "fields" else "schema"
        val currentFields = col.optJSONArray(arrayKey) ?: JSONArray()
        val expectedValues = listOf("superadmin", "school_admin", "teacher", "parent")

        var existingIndex = -1
        var existingId = "sel_users_portal_role"
        var alreadyValid = false

        for (i in 0 until currentFields.length()) {
            val f = currentFields.getJSONObject(i)
            if (f.optString("name") == "portalRole") {
                existingIndex = i
                existingId = f.optString("id", existingId).ifBlank { existingId }
                val fType = f.optString("type", "")
                val valsArr = if (usesFieldsKey) {
                    f.optJSONArray("values")
                } else {
                    f.optJSONObject("options")?.optJSONArray("values")
                }
                val existingVals = buildSet {
                    if (valsArr != null) {
                        for (v in 0 until valsArr.length()) add(valsArr.optString(v, ""))
                    }
                }
                alreadyValid = fType == "select" && expectedValues.all { it in existingVals }
                break
            }
        }

        if (alreadyValid) {
            return "Kolom peran baku 'users.portalRole' aktif."
        }

        val updatedArray = JSONArray()
        for (i in 0 until currentFields.length()) {
            if (i != existingIndex) {
                updatedArray.put(currentFields.getJSONObject(i))
            }
        }

        val valuesJson = JSONArray(expectedValues)
        val portalRoleField = if (usesFieldsKey) {
            JSONObject()
                .put("id", existingId)
                .put("name", "portalRole")
                .put("type", "select")
                .put("hidden", false)
                .put("presentable", false)
                .put("required", false)
                .put("system", false)
                .put("maxSelect", 1)
                .put("values", valuesJson)
        } else {
            JSONObject()
                .put("id", existingId)
                .put("name", "portalRole")
                .put("type", "select")
                .put("required", false)
                .put("system", false)
                .put(
                    "options",
                    JSONObject()
                        .put("maxSelect", 1)
                        .put("values", valuesJson)
                )
        }
        updatedArray.put(portalRoleField)

        return runCatching {
            requestJson(
                serverUrl = serverUrl,
                method = "PATCH",
                path = "/api/collections/$usersId",
                body = JSONObject().put(arrayKey, updatedArray),
                token = token
            )
            "Kolom peran baku 'users.portalRole' (superadmin/school_admin/teacher/parent) ditambahkan ke tabel users."
        }.getOrElse { err ->
            "Peringatan users.portalRole: ${err.message}"
        }
    }

    private fun configureUsersManageRule(
        serverUrl: String,
        token: String,
        usersId: String
    ): String {
        if (usersId.isBlank()) return ""
        val manageRule = "@request.auth.id != \"\" && (" +
            "teacher_profiles_via_userId.schoolId.ownerId ?= @request.auth.id || " +
            "@collection.app_superadmins.userId ?= @request.auth.id" +
            ")"
        return runCatching {
            requestJson(
                serverUrl = serverUrl,
                method = "PATCH",
                path = "/api/collections/$usersId",
                body = JSONObject().put("manageRule", manageRule),
                token = token
            )
            "Aturan reset sandi Admin Sekolah (users.manageRule) aktif."
        }.getOrElse { err ->
            "Peringatan users.manageRule: ${err.message}"
        }
    }

    private fun ensureAppSuperadminRecord(
        serverUrl: String,
        token: String,
        usersCollection: JSONObject?,
        appSuperadminPassword: String?
    ): String {
        val superadminEmail = PocketBaseClient.SUPERADMIN_EMAIL_ALIAS
        val userFields = usersCollection?.optJSONArray("fields") ?: usersCollection?.optJSONArray("schema")
        val hasUsernameField = userFields?.let { fields ->
            (0 until fields.length()).any { fields.getJSONObject(it).optString("name") == "username" }
        } == true

        val filterQuery = if (hasUsernameField) {
            "email='${PocketBaseClient.escapeFilter(superadminEmail)}' || username='superadmin'"
        } else {
            "email='${PocketBaseClient.escapeFilter(superadminEmail)}'"
        }
        val filter = java.net.URLEncoder.encode(filterQuery, "UTF-8")
        val foundRes = requestJson(
            serverUrl = serverUrl,
            method = "GET",
            path = "/api/collections/users/records?perPage=1&filter=$filter",
            body = null,
            token = token
        )
        val existingUser = foundRes.optJSONArray("items")?.optJSONObject(0)
        var passwordUpdated = false

        val userId = if (existingUser != null) {
            val existingId = existingUser.getString("id")
            val needsMetaUpdate = !existingUser.optBoolean("verified", false) ||
                !existingUser.optBoolean("emailVisibility", false) ||
                existingUser.optString("name", "").isBlank() ||
                existingUser.optString("portalRole", "") != PortalRole.SUPERADMIN.raw
            val hasPasswordChange = !appSuperadminPassword.isNullOrBlank() && appSuperadminPassword.length >= 8

            if (hasPasswordChange || needsMetaUpdate) {
                val patchBody = JSONObject()
                    .put("verified", true)
                    .put("emailVisibility", true)
                    .put("portalRole", PortalRole.SUPERADMIN.raw)
                if (existingUser.optString("name", "").isBlank()) {
                    patchBody.put("name", "Superadmin Nasional")
                }
                if (hasPasswordChange) {
                    patchBody
                        .put("password", appSuperadminPassword)
                        .put("passwordConfirm", appSuperadminPassword)
                    passwordUpdated = true
                }
                if (hasUsernameField && existingUser.optString("username", "").isBlank()) {
                    patchBody.put("username", "superadmin")
                }
                requestJson(
                    serverUrl = serverUrl,
                    method = "PATCH",
                    path = "/api/collections/users/records/$existingId",
                    body = patchBody,
                    token = token
                )
            }
            existingId
        } else if (!appSuperadminPassword.isNullOrBlank() && appSuperadminPassword.length >= 8) {
            val payload = JSONObject()
                .put("email", superadminEmail)
                .put("emailVisibility", true)
                .put("verified", true)
                .put("portalRole", PortalRole.SUPERADMIN.raw)
                .put("password", appSuperadminPassword)
                .put("passwordConfirm", appSuperadminPassword)
                .put("name", "Superadmin Nasional")

            if (hasUsernameField) {
                payload.put("username", "superadmin")
            }

            val createdUser = requestJson(
                serverUrl = serverUrl,
                method = "POST",
                path = "/api/collections/users/records",
                body = payload,
                token = token
            )
            createdUser.getString("id")
        } else {
            return "Tabel sukses dibuat. Akun login '$superadminEmail' belum ada di users (buat manual di menu users atau isi sandi saat sinkron)."
        }

        // Verify & link to app_superadmins explicitly (never swallow failure)
        val saFilter = java.net.URLEncoder.encode("userId='${PocketBaseClient.escapeFilter(userId)}'", "UTF-8")
        val alreadyLinked = try {
            val saCheck = requestJson(
                serverUrl = serverUrl,
                method = "GET",
                path = "/api/collections/app_superadmins/records?perPage=1&filter=$saFilter",
                body = null,
                token = token
            )
            (saCheck.optJSONArray("items")?.length() ?: 0) > 0
        } catch (e: PocketBaseException) {
            if (e.statusCode == 400) {
                listAllRecords(serverUrl, token, "app_superadmins")
                    .any { it.optString("userId", "") == userId }
            } else {
                throw e
            }
        }

        if (!alreadyLinked) {
            requestJson(
                serverUrl = serverUrl,
                method = "POST",
                path = "/api/collections/app_superadmins/records",
                body = JSONObject()
                    .put("userId", userId)
                    .put("label", "Superadmin Nasional"),
                token = token
            )
        }

        return when {
            existingUser != null && passwordUpdated ->
                "Sandi akun 'superadmin' ($superadminEmail) berhasil diperbarui & ditautkan ke app_superadmins."
            existingUser != null ->
                "Akun '$superadminEmail' ditemukan & tertaut ke app_superadmins."
            else ->
                "Akun login 'superadmin' ($superadminEmail) berhasil dibuat & ditautkan ke app_superadmins."
        }
    }

    private fun reconcileExistingProfiles(serverUrl: String, token: String): String {
        return runCatching {
            val superadmins = runCatching { listAllRecords(serverUrl, token, "app_superadmins") }.getOrDefault(emptyList())
            val superadminUserIds = superadmins.mapNotNull {
                it.optString("userId", "").trim().takeIf { uid -> uid.isNotBlank() }
            }.toMutableSet()

            runCatching {
                val saFilter = java.net.URLEncoder.encode(
                    "email='${PocketBaseClient.escapeFilter(PocketBaseClient.SUPERADMIN_EMAIL_ALIAS)}'",
                    "UTF-8"
                )
                val res = requestJson(
                    serverUrl = serverUrl,
                    method = "GET",
                    path = "/api/collections/users/records?perPage=1&filter=$saFilter",
                    body = null,
                    token = token
                )
                val uid = res.optJSONArray("items")?.optJSONObject(0)?.optString("id", "").orEmpty().trim()
                if (uid.isNotBlank()) superadminUserIds.add(uid)
            }

            val schools = listAllRecords(serverUrl, token, "schools")
            val profiles = listAllRecords(serverUrl, token, "teacher_profiles")
            val usersById = runCatching {
                listAllRecords(serverUrl, token, "users").associateBy { it.optString("id", "").trim() }
            }.getOrDefault(emptyMap())
            val authoritativeRoleByUser = mutableMapOf<String, String>()
            for (saUid in superadminUserIds) {
                authoritativeRoleByUser[saUid] = PortalRole.SUPERADMIN.raw
            }

            val schoolsByOwner = mutableMapOf<String, JSONObject>()
            val schoolIdByCode = mutableMapOf<String, String>()
            for (school in schools) {
                val sid = school.optString("id", "").trim()
                val ownerId = school.optString("ownerId", "").trim()
                val sCode = school.optString("schoolCode", "").trim().uppercase()
                if (ownerId.isNotBlank() && ownerId !in superadminUserIds && !schoolsByOwner.containsKey(ownerId)) {
                    schoolsByOwner[ownerId] = school
                }
                if (sCode.isNotBlank() && sid.isNotBlank()) {
                    schoolIdByCode[sCode] = sid
                }
            }

            val profileUserIds = mutableSetOf<String>()
            val schoolIdByUser = mutableMapOf<String, String>()
            val schoolCodeByUser = mutableMapOf<String, String>()
            val referencedSchoolIds = mutableSetOf<String>()
            var updatedCount = 0
            var createdCount = 0
            var removedSuperadminProfiles = 0
            var removedDummySchools = 0
            var syncedUsersRoleCount = 0

            for (profile in profiles) {
                val profileId = profile.optString("id", "").trim()
                val userId = profile.optString("userId", "").trim()
                val profileEmail = profile.optString("email", "").trim()
                if (profileId.isBlank()) continue

                // Superadmin must live only in app_superadmins — remove any stray teacher_profiles record
                if (userId in superadminUserIds ||
                    profileEmail.equals(PocketBaseClient.SUPERADMIN_EMAIL_ALIAS, ignoreCase = true)
                ) {
                    if (userId.isNotBlank()) {
                        authoritativeRoleByUser[userId] = PortalRole.SUPERADMIN.raw
                    }
                    val deleted = runCatching {
                        requestJson(
                            serverUrl = serverUrl,
                            method = "DELETE",
                            path = "/api/collections/teacher_profiles/records/$profileId",
                            body = null,
                            token = token
                        )
                        true
                    }.getOrDefault(false)
                    if (deleted) {
                        removedSuperadminProfiles++
                    } else {
                        runCatching {
                            requestJson(
                                serverUrl = serverUrl,
                                method = "PATCH",
                                path = "/api/collections/teacher_profiles/records/$profileId",
                                body = JSONObject().put("role", PortalRole.SUPERADMIN.raw),
                                token = token
                            )
                            updatedCount++
                        }
                    }
                    continue
                }

                if (userId.isNotBlank()) profileUserIds.add(userId)

                val rawRole = profile.optString("role", "").trim()
                val className = profile.optString("className", "").trim()
                val schoolId = profile.optString("schoolId", "").trim()
                val schoolCode = profile.optString("schoolCode", "").trim()
                val schoolName = profile.optString("schoolName", "").trim()
                val linkedStudentId = profile.optString("linkedStudentId", "").trim()
                val ownedSchool = schoolsByOwner[userId]

                val targetRole = PocketBaseClient.resolveProfileRole(
                    rawRole = rawRole,
                    className = className,
                    hasOwnedSchool = ownedSchool != null,
                    linkedStudentId = linkedStudentId
                ).raw

                if (userId.isNotBlank()) {
                    authoritativeRoleByUser[userId] = targetRole
                }

                val targetSchoolId = schoolId
                    .ifBlank { ownedSchool?.optString("id", "").orEmpty() }
                    .ifBlank { schoolIdByCode[schoolCode.uppercase()].orEmpty() }
                val targetSchoolCode = schoolCode.ifBlank { ownedSchool?.optString("schoolCode", "").orEmpty() }
                val targetSchoolName = schoolName.ifBlank { ownedSchool?.optString("name", "").orEmpty() }

                if (targetSchoolId.isNotBlank()) referencedSchoolIds.add(targetSchoolId)
                if (userId.isNotBlank() && targetSchoolId.isNotBlank()) {
                    schoolIdByUser[userId] = targetSchoolId
                    if (targetSchoolCode.isNotBlank()) {
                        schoolCodeByUser[userId] = targetSchoolCode
                    }
                }

                val needsPatch = rawRole != targetRole ||
                    (schoolId.isBlank() && targetSchoolId.isNotBlank()) ||
                    (schoolCode.isBlank() && targetSchoolCode.isNotBlank()) ||
                    (schoolName.isBlank() && targetSchoolName.isNotBlank())

                if (needsPatch) {
                    val patch = JSONObject().put("role", targetRole)
                    if (schoolId.isBlank() && targetSchoolId.isNotBlank()) patch.put("schoolId", targetSchoolId)
                    if (schoolCode.isBlank() && targetSchoolCode.isNotBlank()) patch.put("schoolCode", targetSchoolCode)
                    if (schoolName.isBlank() && targetSchoolName.isNotBlank()) patch.put("schoolName", targetSchoolName)
                    runCatching {
                        requestJson(
                            serverUrl = serverUrl,
                            method = "PATCH",
                            path = "/api/collections/teacher_profiles/records/$profileId",
                            body = patch,
                            token = token
                        )
                        updatedCount++
                    }
                }
            }

            // Clean up any accidental "Portal Sekolah Indonesia" dummy school created under superadmin ownerId
            for (school in schools) {
                val sid = school.optString("id", "").trim()
                val ownerId = school.optString("ownerId", "").trim()
                val sName = school.optString("name", "").trim()
                if (sid.isBlank() || ownerId !in superadminUserIds) continue
                if (!sName.equals("Portal Sekolah Indonesia", ignoreCase = true)) continue
                if (sid in referencedSchoolIds) continue

                val hasStudents = runCatching {
                    val encoded = java.net.URLEncoder.encode("schoolId='${PocketBaseClient.escapeFilter(sid)}'", "UTF-8")
                    val res = requestJson(
                        serverUrl = serverUrl,
                        method = "GET",
                        path = "/api/collections/students/records?perPage=1&filter=$encoded",
                        body = null,
                        token = token
                    )
                    (res.optJSONArray("items")?.length() ?: 0) > 0
                }.getOrDefault(true)
                if (!hasStudents) {
                    runCatching {
                        requestJson(
                            serverUrl = serverUrl,
                            method = "DELETE",
                            path = "/api/collections/schools/records/$sid",
                            body = null,
                            token = token
                        )
                        removedDummySchools++
                    }
                }
            }

            // Ensure every school owner has a teacher_profiles entry with role=school_admin
            for ((ownerId, school) in schoolsByOwner) {
                authoritativeRoleByUser[ownerId] = PortalRole.SCHOOL_ADMIN.raw
                val sid = school.optString("id", "").trim()
                val sCode = school.optString("schoolCode", "").trim()
                if (sid.isNotBlank() && !schoolIdByUser.containsKey(ownerId)) {
                    schoolIdByUser[ownerId] = sid
                    if (sCode.isNotBlank()) schoolCodeByUser[ownerId] = sCode
                }
                if (ownerId in profileUserIds) continue
                runCatching {
                    val userRec = requestJson(
                        serverUrl = serverUrl,
                        method = "GET",
                        path = "/api/collections/users/records/$ownerId",
                        body = null,
                        token = token
                    )
                    val email = userRec.optString("email", "").trim()
                    val displayName = userRec.optString("name", "").trim()
                        .ifBlank { email.substringBefore("@").ifBlank { "Admin Sekolah" } }
                    val schoolName = school.optString("name", "").trim().ifBlank { "Sekolah Terdaftar" }

                    val createBody = JSONObject()
                        .put("userId", ownerId)
                        .put("schoolId", sid)
                        .put("schoolCode", sCode)
                        .put("role", PortalRole.SCHOOL_ADMIN.raw)
                        .put("displayName", displayName)
                        .put("schoolName", schoolName)
                        .put("className", "Admin Sekolah")
                        .put("email", email)
                        .put("createdBy", ownerId)
                        .put("active", true)

                    requestJson(
                        serverUrl = serverUrl,
                        method = "POST",
                        path = "/api/collections/teacher_profiles/records",
                        body = createBody,
                        token = token
                    )
                    createdCount++
                }
            }

            // Also record linked parentUserIds from students so users.portalRole is backfilled for parents too
            runCatching {
                val linkedParents = listAllRecords(serverUrl, token, "students", filter = "parentUserId!=''")
                for (st in linkedParents) {
                    val pUid = st.optString("parentUserId", "").trim()
                    if (pUid.isNotBlank() && !authoritativeRoleByUser.containsKey(pUid)) {
                        authoritativeRoleByUser[pUid] = PortalRole.PARENT.raw
                    }
                }
            }

            // Backfill users.portalRole on every known account so login auth responses carry the exact role
            for ((uid, targetRole) in authoritativeRoleByUser) {
                val currentUserRec = usersById[uid]
                val currentPortalRole = currentUserRec?.optString("portalRole", "")?.trim().orEmpty()
                if (currentPortalRole == targetRole) continue
                runCatching {
                    requestJson(
                        serverUrl = serverUrl,
                        method = "PATCH",
                        path = "/api/collections/users/records/$uid",
                        body = JSONObject().put("portalRole", targetRole),
                        token = token
                    )
                    syncedUsersRoleCount++
                }
            }

            // Backfill missing schoolId on legacy tenant records so strict multi-tenant rules pass
            var backfilledRecords = 0
            val tenantCollections = listOf(
                "students",
                "attendance",
                "grades",
                "savings",
                "school_billing_configs",
                "billing_invoices",
                "billing_payments",
                "attendance_rules",
                "pickup_calls",
                "pickup_responses",
                "liaison_notes",
                "calendar_notes",
                "chat_threads",
                "chat_messages"
            )
            for (col in tenantCollections) {
                runCatching {
                    val orphans = listAllRecords(serverUrl, token, col, filter = "schoolId=''")
                    for (rec in orphans) {
                        val recId = rec.optString("id", "").trim()
                        val uid = rec.optString("userId", "").trim()
                        val sCode = rec.optString("schoolCode", "").trim().uppercase()
                        val targetSid = schoolIdByUser[uid].orEmpty()
                            .ifBlank { schoolIdByCode[sCode].orEmpty() }
                        if (recId.isBlank() || targetSid.isBlank()) continue
                        val patch = JSONObject().put("schoolId", targetSid)
                        if (col == "students" && sCode.isBlank()) {
                            schoolCodeByUser[uid]?.takeIf { it.isNotBlank() }?.let {
                                patch.put("schoolCode", it)
                            }
                        }
                        runCatching {
                            requestJson(
                                serverUrl = serverUrl,
                                method = "PATCH",
                                path = "/api/collections/$col/records/$recId",
                                body = patch,
                                token = token
                            )
                            backfilledRecords++
                        }
                    }
                }
            }

            // Backfill schoolId on school-specific info_banners
            runCatching {
                val orphanBanners = listAllRecords(serverUrl, token, "info_banners", filter = "schoolId='' && schoolCode!=''")
                for (ban in orphanBanners) {
                    val banId = ban.optString("id", "").trim()
                    val code = ban.optString("schoolCode", "").trim().uppercase()
                    val targetSid = schoolIdByCode[code].orEmpty()
                    if (banId.isBlank() || targetSid.isBlank()) continue
                    runCatching {
                        requestJson(
                            serverUrl = serverUrl,
                            method = "PATCH",
                            path = "/api/collections/info_banners/records/$banId",
                            body = JSONObject().put("schoolId", targetSid),
                            token = token
                        )
                        backfilledRecords++
                    }
                }
            }

            buildString {
                if (removedSuperadminProfiles > 0) {
                    append("$removedSuperadminProfiles profil nyasar Superadmin di teacher_profiles dibersihkan. ")
                }
                if (removedDummySchools > 0) {
                    append("$removedDummySchools data sekolah dummy Superadmin dibersihkan. ")
                }
                if (syncedUsersRoleCount > 0) {
                    append("$syncedUsersRoleCount akun users dikunci peran bakunya (portalRole). ")
                }
                when {
                    updatedCount > 0 && createdCount > 0 ->
                        append("Peran akun diperbaiki: $updatedCount profil diperbarui, $createdCount profil Admin Sekolah dibuat.")
                    updatedCount > 0 ->
                        append("Peran akun diperbaiki: $updatedCount profil disinkronkan ke role yang tepat.")
                    createdCount > 0 ->
                        append("$createdCount profil Admin Sekolah baru berhasil dilengkapi.")
                    removedSuperadminProfiles == 0 && syncedUsersRoleCount == 0 ->
                        append("Semua peran akun (role) di users & teacher_profiles sudah sinkron.")
                }
                if (backfilledRecords > 0) {
                    append(" $backfilledRecords data lama ditautkan ke schoolId masing-masing.")
                }
            }.trim()
        }.getOrDefault("")
    }

    private fun listAllRecords(
        serverUrl: String,
        token: String,
        collection: String,
        filter: String? = null
    ): List<JSONObject> {
        val result = mutableListOf<JSONObject>()
        var page = 1
        while (page <= 25) {
            val encodedFilter = filter?.takeIf { it.isNotBlank() }?.let {
                "&filter=${java.net.URLEncoder.encode(it, "UTF-8")}"
            }.orEmpty()
            val res = requestJson(
                serverUrl = serverUrl,
                method = "GET",
                path = "/api/collections/$collection/records?page=$page&perPage=200$encodedFilter",
                body = null,
                token = token
            )
            val items = res.optJSONArray("items") ?: break
            for (i in 0 until items.length()) {
                result.add(items.getJSONObject(i))
            }
            val totalPages = res.optInt("totalPages", 1)
            if (page >= totalPages || items.length() == 0) break
            page++
        }
        return result
    }

    private fun fetchServerCollectionsMap(serverUrl: String, token: String): Map<String, JSONObject> {
        val res = requestJson(
            serverUrl = serverUrl,
            method = "GET",
            path = "/api/collections?perPage=200",
            body = null,
            token = token
        )
        val items = res.optJSONArray("items") ?: JSONArray()
        val map = mutableMapOf<String, JSONObject>()
        for (i in 0 until items.length()) {
            val item = items.getJSONObject(i)
            map[item.getString("name")] = item
        }
        return map
    }

    private fun readBundledSchemaArray(context: Context): JSONArray {
        val raw = context.assets.open("pb_schema.json").bufferedReader().use { it.readText() }
        return JSONArray(raw)
    }

    private fun normalizeServerUrl(raw: String): String {
        val trimmed = raw.trim().trimEnd('/')
        require(trimmed.startsWith("https://") || trimmed.startsWith("http://")) {
            "Alamat server PocketBase harus diawali https:// atau http://"
        }
        return trimmed
    }

    private fun requestJson(
        serverUrl: String,
        method: String,
        path: String,
        body: JSONObject?,
        token: String?
    ): JSONObject {
        var conn: HttpURLConnection? = null
        try {
            val url = URL("$serverUrl$path")
            conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = method
                connectTimeout = 12000
                readTimeout = 20000
                setRequestProperty("Accept", "application/json")
                if (body != null) {
                    setRequestProperty("Content-Type", "application/json; charset=utf-8")
                    doOutput = true
                }
                if (!token.isNullOrBlank()) {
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
            throw PocketBaseException(code, parsePbError(code, raw))
        } finally {
            conn?.disconnect()
        }
    }

    private fun parsePbError(statusCode: Int, raw: String): String {
        val fallback = when (statusCode) {
            400 -> "Permintaan ditolak oleh PocketBase (HTTP 400)."
            401 -> "Email atau kata sandi Superuser PocketBase salah."
            403 -> "Hanya Superuser PocketBase yang diizinkan mengimpor koleksi."
            404 -> "Endpoint PocketBase tidak ditemukan."
            else -> "Gagal menghubungi server PocketBase (HTTP $statusCode)."
        }
        return try {
            val obj = JSONObject(raw)
            val msg = obj.optString("message", "").trim()
            val data = obj.optJSONObject("data")
            val detail = if (data != null && data.length() > 0) {
                val firstKey = data.keys().next()
                data.optJSONObject(firstKey)?.optString("message", "") ?: data.optString(firstKey, "")
            } else ""
            when {
                msg.isNotBlank() && detail.isNotBlank() -> "$msg ($detail)"
                msg.isNotBlank() -> msg
                else -> fallback
            }
        } catch (_: Exception) {
            fallback
        }
    }
}
