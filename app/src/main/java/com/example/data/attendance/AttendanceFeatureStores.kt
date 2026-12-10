package com.example.data.attendance

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import com.example.data.model.AttendanceLeaveRequest
import com.example.data.model.AttendanceRulesConfig
import com.example.data.model.AttendanceStatus
import com.example.data.model.CalendarNote
import com.example.data.model.CalendarNoteCategory
import com.example.data.model.LeaveRequestStatus
import com.example.data.model.LiaisonNote
import com.example.data.model.PickupCall
import com.example.data.model.PickupPresetType
import com.example.data.model.PickupResponse
import com.example.data.model.PickupResponseStatus
import com.example.data.model.Student
import com.example.data.model.StudentBiodataHelper
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.oned.Code128Writer
import com.google.zxing.qrcode.QRCodeWriter
import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar
import java.util.Locale

/**
 * Local persistence for Attendance Cutoff Hours & Effective School Day rules.
 */
object AttendanceRulesStore {
    private const val PREFS_NAME = "portal_attendance_rules_prefs"

    private fun scopeKey(schoolCode: String, userId: String): String {
        val code = schoolCode.trim().uppercase(Locale.US)
        val uid = userId.trim()
        return when {
            code.isNotBlank() && uid.isNotBlank() -> "rules_${code}_$uid"
            uid.isNotBlank() -> "rules_uid_$uid"
            code.isNotBlank() -> "rules_code_$code"
            else -> "rules_default"
        }
    }

    fun load(context: Context, schoolCode: String, userId: String): AttendanceRulesConfig {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(scopeKey(schoolCode, userId), null) ?: return AttendanceRulesConfig()
        val obj = runCatching { JSONObject(raw) }.getOrNull() ?: return AttendanceRulesConfig()
        val daysArr = obj.optJSONArray("activeWeekdays")
        val weekdays = if (daysArr != null && daysArr.length() > 0) {
            buildSet {
                for (i in 0 until daysArr.length()) {
                    val d = daysArr.optInt(i, -1)
                    if (d in 1..7) add(d)
                }
            }.ifEmpty { setOf(1, 2, 3, 4, 5) }
        } else {
            setOf(1, 2, 3, 4, 5)
        }
        return AttendanceRulesConfig(
            entryCutoffHour = obj.optInt("entryCutoffHour", 7).coerceIn(5, 11),
            entryCutoffMinute = obj.optInt("entryCutoffMinute", 15).coerceIn(0, 59),
            graceMinutes = obj.optInt("graceMinutes", 5).coerceIn(0, 60),
            activeWeekdays = weekdays,
            excludeNationalHolidays = obj.optBoolean("excludeNationalHolidays", true),
            excludeSchoolHolidays = obj.optBoolean("excludeSchoolHolidays", true),
            autoDailySessionEnabled = obj.optBoolean("autoDailySessionEnabled", true),
            dismissalHour = obj.optInt("dismissalHour", 11).coerceIn(9, 17),
            dismissalMinute = obj.optInt("dismissalMinute", 30).coerceIn(0, 59),
            autoPickupReminderEnabled = obj.optBoolean("autoPickupReminderEnabled", false)
        )
    }

    fun save(
        context: Context,
        schoolCode: String,
        userId: String,
        config: AttendanceRulesConfig
    ) {
        val arr = JSONArray()
        config.activeWeekdays.sorted().forEach { arr.put(it) }
        val payload = JSONObject()
            .put("entryCutoffHour", config.entryCutoffHour.coerceIn(5, 11))
            .put("entryCutoffMinute", config.entryCutoffMinute.coerceIn(0, 59))
            .put("graceMinutes", config.graceMinutes.coerceIn(0, 60))
            .put("activeWeekdays", arr)
            .put("excludeNationalHolidays", config.excludeNationalHolidays)
            .put("excludeSchoolHolidays", config.excludeSchoolHolidays)
            .put("autoDailySessionEnabled", config.autoDailySessionEnabled)
            .put("dismissalHour", config.dismissalHour.coerceIn(9, 17))
            .put("dismissalMinute", config.dismissalMinute.coerceIn(0, 59))
            .put("autoPickupReminderEnabled", config.autoPickupReminderEnabled)

        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(scopeKey(schoolCode, userId), payload.toString())
            .apply()
    }

    /**
     * Converts Calendar.DAY_OF_WEEK (SUNDAY=1..SATURDAY=7) into ISO day (1=Senin..7=Minggu).
     */
    fun isoWeekdayOf(dateKey: String): Int {
        val parts = dateKey.split("-")
        val y = parts.getOrNull(0)?.toIntOrNull() ?: return 1
        val m = parts.getOrNull(1)?.toIntOrNull() ?: return 1
        val d = parts.getOrNull(2)?.toIntOrNull() ?: return 1
        val cal = Calendar.getInstance().apply {
            clear()
            set(y, (m - 1).coerceIn(0, 11), d.coerceIn(1, 31))
        }
        return when (cal.get(Calendar.DAY_OF_WEEK)) {
            Calendar.MONDAY -> 1
            Calendar.TUESDAY -> 2
            Calendar.WEDNESDAY -> 3
            Calendar.THURSDAY -> 4
            Calendar.FRIDAY -> 5
            Calendar.SATURDAY -> 6
            Calendar.SUNDAY -> 7
            else -> 1
        }
    }

    fun weekdayLabelId(isoDay: Int): String = when (isoDay) {
        1 -> "Sen"
        2 -> "Sel"
        3 -> "Rab"
        4 -> "Kam"
        5 -> "Jum"
        6 -> "Sab"
        7 -> "Min"
        else -> "-"
    }

    fun resolveDayStatus(
        dateKey: String,
        config: AttendanceRulesConfig,
        nationalHolidayNames: Map<String, String>,
        calendarNotes: List<CalendarNote>
    ): Pair<Boolean, String?> {
        val iso = isoWeekdayOf(dateKey)
        if (iso !in config.activeWeekdays) {
            return false to "Di luar hari sekolah aktif (${weekdayLabelId(iso)})"
        }
        if (config.excludeNationalHolidays) {
            val natName = nationalHolidayNames[dateKey]
            if (!natName.isNullOrBlank()) {
                return false to "Libur Nasional: $natName"
            }
        }
        if (config.excludeSchoolHolidays) {
            val schoolLibur = calendarNotes.firstOrNull {
                it.dateKey == dateKey && it.category == CalendarNoteCategory.LIBUR.name
            }
            if (schoolLibur != null) {
                return false to "Libur Sekolah: ${schoolLibur.title}"
            }
        }
        return true to null
    }

    fun evaluateLateMinutes(
        config: AttendanceRulesConfig,
        nowCal: Calendar = Calendar.getInstance()
    ): Pair<Boolean, Int> {
        val nowMinutes = nowCal.get(Calendar.HOUR_OF_DAY) * 60 + nowCal.get(Calendar.MINUTE)
        val cutoffTotal = config.entryCutoffHour * 60 + config.entryCutoffMinute + config.graceMinutes
        val diff = nowMinutes - cutoffTotal
        return if (diff > 0) true to diff else false to 0
    }
}

/**
 * Persistence and codec helper for Surat Izin Wali (Parent Leave Requests).
 * Supports both remote PocketBase LiaisonNote tagging ([SURAT_IZIN|...]) and local persistent storage.
 */
object AttendanceLeaveStore {
    private const val PREFS_NAME = "portal_leave_requests_prefs"
    private const val TAG_PREFIX = "[SURAT_IZIN|"

    private fun scopeKey(schoolCode: String, userId: String): String {
        val code = schoolCode.trim().uppercase(Locale.US)
        val uid = userId.trim()
        return when {
            code.isNotBlank() && uid.isNotBlank() -> "leave_${code}_$uid"
            uid.isNotBlank() -> "leave_uid_$uid"
            else -> "leave_local"
        }
    }

    fun encodeLiaisonTitle(
        statusType: AttendanceStatus,
        dateKey: String,
        studentName: String,
        reqStatus: LeaveRequestStatus = LeaveRequestStatus.PENDING
    ): String {
        val safeType = if (statusType == AttendanceStatus.SAKIT) AttendanceStatus.SAKIT.name else AttendanceStatus.IZIN.name
        return "${TAG_PREFIX}$safeType|$dateKey|${reqStatus.name}] Permohonan $safeType - $studentName"
    }

    fun decodeFromLiaisonNote(note: LiaisonNote): AttendanceLeaveRequest? {
        val title = note.title.trim()
        if (!title.startsWith(TAG_PREFIX)) return null
        val endIdx = title.indexOf(']')
        if (endIdx <= TAG_PREFIX.length) return null
        val metaParts = title.substring(TAG_PREFIX.length, endIdx).split("|")
        val typeRaw = metaParts.getOrNull(0)?.trim().orEmpty()
        val dateKey = metaParts.getOrNull(1)?.trim().orEmpty()
        val statusRaw = metaParts.getOrNull(2)?.trim().orEmpty()
        val reqStatus = when {
            statusRaw.isNotEmpty() -> LeaveRequestStatus.fromRaw(statusRaw)
            note.parentAck -> LeaveRequestStatus.APPROVED
            else -> LeaveRequestStatus.PENDING
        }
        val requestedType = if (typeRaw.equals(AttendanceStatus.SAKIT.name, ignoreCase = true)) {
            AttendanceStatus.SAKIT
        } else {
            AttendanceStatus.IZIN
        }
        return AttendanceLeaveRequest(
            id = "ln_${note.id}",
            studentId = note.studentId,
            studentName = note.studentName,
            parentName = "Wali ${note.studentName}",
            dateKey = dateKey,
            requestedStatus = requestedType,
            reason = note.content,
            status = reqStatus,
            sourceLiaisonNoteId = note.id,
            createdAt = note.createdAt
        )
    }

    fun loadLocal(context: Context, schoolCode: String, userId: String): List<AttendanceLeaveRequest> {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(scopeKey(schoolCode, userId), null) ?: return emptyList()
        val arr = runCatching { JSONArray(raw) }.getOrNull() ?: return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                add(
                    AttendanceLeaveRequest(
                        id = o.optString("id"),
                        studentId = o.optString("studentId"),
                        studentName = o.optString("studentName"),
                        parentName = o.optString("parentName"),
                        dateKey = o.optString("dateKey"),
                        requestedStatus = AttendanceStatus.fromRaw(o.optString("requestedStatus", AttendanceStatus.IZIN.name)),
                        reason = o.optString("reason"),
                        attachmentNote = o.optString("attachmentNote"),
                        status = LeaveRequestStatus.fromRaw(o.optString("status", LeaveRequestStatus.PENDING.name)),
                        teacherNote = o.optString("teacherNote"),
                        sourceLiaisonNoteId = o.optString("sourceLiaisonNoteId"),
                        createdAt = o.optLong("createdAt", 0L).takeIf { it > 0L }
                    )
                )
            }
        }.sortedByDescending { it.createdAt ?: 0L }
    }

    fun saveLocal(
        context: Context,
        schoolCode: String,
        userId: String,
        list: List<AttendanceLeaveRequest>
    ) {
        val arr = JSONArray()
        list.forEach { r ->
            arr.put(
                JSONObject()
                    .put("id", r.id)
                    .put("studentId", r.studentId)
                    .put("studentName", r.studentName)
                    .put("parentName", r.parentName)
                    .put("dateKey", r.dateKey)
                    .put("requestedStatus", r.requestedStatus.name)
                    .put("reason", r.reason)
                    .put("attachmentNote", r.attachmentNote)
                    .put("status", r.status.name)
                    .put("teacherNote", r.teacherNote)
                    .put("sourceLiaisonNoteId", r.sourceLiaisonNoteId)
                    .put("createdAt", r.createdAt ?: 0L)
            )
        }
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(scopeKey(schoolCode, userId), arr.toString())
            .apply()
    }
}

/**
 * Generates and parses Student QR Attendance Cards using ZXing Core.
 */
object StudentQrHelper {

    fun buildQrPayload(schoolCode: String, student: Student): String {
        val code = schoolCode.ifBlank { student.schoolCode }.ifBlank { "PS" }.trim().uppercase(Locale.US)
        val nisPart = student.nis.trim().ifBlank { student.id.take(8) }
        return "PORTAL_QR|$code|$nisPart|${student.id}"
    }

    fun resolveBarcodeToken(student: Student): Pair<String, Boolean> {
        val cleanNik = StudentBiodataHelper.sanitizeIdentityDigits(student.nik)
        val isRealNik = cleanNik.length >= 6 && !StudentBiodataHelper.isCorruptedScientificNumber(cleanNik)
        if (isRealNik) return cleanNik to true
        val cleanNisn = StudentBiodataHelper.sanitizeIdentityDigits(student.nisn)
        if (cleanNisn.length >= 4 && !StudentBiodataHelper.isCorruptedScientificNumber(cleanNisn)) {
            return cleanNisn to false
        }
        val cleanNis = student.nis.trim().filter { it.isLetterOrDigit() || it == '-' }
        if (cleanNis.isNotBlank()) return cleanNis to false
        return student.id.take(12).ifBlank { "PS-SISWA" } to false
    }

    fun hasValidNik(student: Student): Boolean {
        val cleanNik = StudentBiodataHelper.sanitizeIdentityDigits(student.nik)
        return cleanNik.length >= 12 && !StudentBiodataHelper.isCorruptedScientificNumber(cleanNik)
    }

    fun maskNikForDisplay(rawToken: String, isNik: Boolean = true): String {
        val clean = rawToken.trim()
        if (!isNik || clean.length < 10) return clean
        val prefix = clean.take(4)
        val suffix = clean.takeLast(4)
        val hiddenCount = (clean.length - 8).coerceIn(4, 10)
        return "$prefix${"•".repeat(hiddenCount)}$suffix"
    }

    fun findStudentByQrOrNis(rawInput: String, students: List<Student>): Student? {
        val clean = rawInput.trim()
        if (clean.isEmpty()) return null

        if (clean.startsWith("PORTAL_QR|", ignoreCase = true) || clean.startsWith("PORTAL_QR:", ignoreCase = true)) {
            val delimiter = if (clean.contains("|")) '|' else ':'
            val parts = clean.split(delimiter)
            val nisToken = parts.getOrNull(2)?.trim().orEmpty()
            val idToken = parts.getOrNull(3)?.trim().orEmpty()
            if (idToken.isNotBlank()) {
                students.firstOrNull { it.id.equals(idToken, ignoreCase = true) }?.let { return it }
            }
            if (nisToken.isNotBlank()) {
                students.firstOrNull { it.nis.equals(nisToken, ignoreCase = true) }?.let { return it }
            }
        }

        val cleanDigits = StudentBiodataHelper.sanitizeIdentityDigits(clean)
        return students.firstOrNull { it.id.equals(clean, ignoreCase = true) }
            ?: students.firstOrNull {
                val stNik = StudentBiodataHelper.sanitizeIdentityDigits(it.nik)
                stNik.isNotBlank() && (stNik.equals(cleanDigits, ignoreCase = true) || it.nik.equals(clean, ignoreCase = true))
            }
            ?: students.firstOrNull { it.nis.equals(clean, ignoreCase = true) }
            ?: students.firstOrNull { it.nisn.isNotBlank() && it.nisn.equals(clean, ignoreCase = true) }
            ?: students.firstOrNull { it.name.equals(clean, ignoreCase = true) }
    }

    fun generateQrBitmap(
        payload: String,
        sizePx: Int = 360,
        darkColor: Int = Color.rgb(6, 78, 59)
    ): Bitmap {
        val hints = mapOf(EncodeHintType.MARGIN to 1)
        val bitMatrix = QRCodeWriter().encode(payload, BarcodeFormat.QR_CODE, sizePx, sizePx, hints)
        val w = bitMatrix.width
        val h = bitMatrix.height
        val pixels = IntArray(w * h)
        val light = Color.WHITE
        for (y in 0 until h) {
            val offset = y * w
            for (x in 0 until w) {
                pixels[offset + x] = if (bitMatrix[x, y]) darkColor else light
            }
        }
        return Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).apply {
            setPixels(pixels, 0, w, 0, 0, w, h)
        }
    }

    fun generateBarcode128Bitmap(
        payload: String,
        widthPx: Int = 560,
        heightPx: Int = 130,
        barColor: Int = Color.rgb(15, 23, 42)
    ): Bitmap {
        val safePayload = payload.trim().ifBlank { "000000" }.take(48)
        val hints = mapOf(EncodeHintType.MARGIN to 4)
        val bitMatrix = Code128Writer().encode(safePayload, BarcodeFormat.CODE_128, widthPx, heightPx, hints)
        val w = bitMatrix.width
        val h = bitMatrix.height
        val pixels = IntArray(w * h)
        val light = Color.WHITE
        for (y in 0 until h) {
            val offset = y * w
            for (x in 0 until w) {
                pixels[offset + x] = if (bitMatrix[x, y]) barColor else light
            }
        }
        return Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).apply {
            setPixels(pixels, 0, w, 0, 0, w, h)
        }
    }
}

/**
 * Local fallback & notification deduplication store for School Pickup ("Jemput 10 Menit Lagi").
 */
object PickupLocalStore {
    private const val PREFS_NAME = "portal_pickup_prefs"

    private fun callsKey(scope: String) = "pickup_calls_${scope.ifBlank { "default" }}"
    private fun responsesKey(scope: String) = "pickup_responses_${scope.ifBlank { "default" }}"
    private fun notifiedCallsKey(scope: String) = "notified_pickup_calls_${scope.ifBlank { "default" }}"
    private fun notifiedDoneKey(scope: String) = "notified_pickup_done_${scope.ifBlank { "default" }}"

    fun loadCalls(context: Context, scope: String): List<PickupCall> {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(callsKey(scope), null) ?: return emptyList()
        val arr = runCatching { JSONArray(raw) }.getOrNull() ?: return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                add(
                    PickupCall(
                        id = o.optString("id"),
                        userId = o.optString("userId"),
                        schoolId = o.optString("schoolId"),
                        schoolCode = o.optString("schoolCode"),
                        className = o.optString("className"),
                        teacherName = o.optString("teacherName"),
                        targetStudentId = o.optString("targetStudentId", "all_class"),
                        targetStudentName = o.optString("targetStudentName", "Seluruh Kelas"),
                        presetType = o.optString("presetType", PickupPresetType.TEN_MINUTES.name),
                        minutesUntilPickup = o.optInt("minutesUntilPickup", 10),
                        targetTimeMillis = o.optLong("targetTimeMillis", 0L),
                        pickupLocation = o.optString("pickupLocation", "Gerbang Depan Sekolah"),
                        note = o.optString("note"),
                        isActive = o.optBoolean("isActive", true),
                        closedAtMillis = o.optLong("closedAtMillis", 0L),
                        createdAt = o.optLong("createdAt", 0L).takeIf { it > 0L }
                    )
                )
            }
        }.sortedByDescending { it.createdAt ?: 0L }
    }

    fun saveCalls(context: Context, scope: String, list: List<PickupCall>) {
        val arr = JSONArray()
        list.take(60).forEach { c ->
            arr.put(
                JSONObject()
                    .put("id", c.id)
                    .put("userId", c.userId)
                    .put("schoolId", c.schoolId)
                    .put("schoolCode", c.schoolCode)
                    .put("className", c.className)
                    .put("teacherName", c.teacherName)
                    .put("targetStudentId", c.targetStudentId)
                    .put("targetStudentName", c.targetStudentName)
                    .put("presetType", c.presetType)
                    .put("minutesUntilPickup", c.minutesUntilPickup)
                    .put("targetTimeMillis", c.targetTimeMillis)
                    .put("pickupLocation", c.pickupLocation)
                    .put("note", c.note)
                    .put("isActive", c.isActive)
                    .put("closedAtMillis", c.closedAtMillis)
                    .put("createdAt", c.createdAt ?: 0L)
            )
        }
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(callsKey(scope), arr.toString())
            .apply()
    }

    fun loadResponses(context: Context, scope: String): List<PickupResponse> {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(responsesKey(scope), null) ?: return emptyList()
        val arr = runCatching { JSONArray(raw) }.getOrNull() ?: return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                add(
                    PickupResponse(
                        id = o.optString("id"),
                        callId = o.optString("callId"),
                        userId = o.optString("userId"),
                        teacherUserId = o.optString("teacherUserId"),
                        schoolId = o.optString("schoolId"),
                        schoolCode = o.optString("schoolCode"),
                        studentId = o.optString("studentId"),
                        studentName = o.optString("studentName"),
                        parentName = o.optString("parentName"),
                        pickerName = o.optString("pickerName"),
                        status = o.optString("status", PickupResponseStatus.OTW.name),
                        etaMinutes = o.optInt("etaMinutes", 10),
                        note = o.optString("note"),
                        pickedUpAtMillis = o.optLong("pickedUpAtMillis", 0L),
                        verifiedByTeacher = o.optString("verifiedByTeacher"),
                        createdAt = o.optLong("createdAt", 0L).takeIf { it > 0L }
                    )
                )
            }
        }.sortedByDescending { it.createdAt ?: 0L }
    }

    fun saveResponses(context: Context, scope: String, list: List<PickupResponse>) {
        val arr = JSONArray()
        list.take(200).forEach { r ->
            arr.put(
                JSONObject()
                    .put("id", r.id)
                    .put("callId", r.callId)
                    .put("userId", r.userId)
                    .put("teacherUserId", r.teacherUserId)
                    .put("schoolId", r.schoolId)
                    .put("schoolCode", r.schoolCode)
                    .put("studentId", r.studentId)
                    .put("studentName", r.studentName)
                    .put("parentName", r.parentName)
                    .put("pickerName", r.pickerName)
                    .put("status", r.status)
                    .put("etaMinutes", r.etaMinutes)
                    .put("note", r.note)
                    .put("pickedUpAtMillis", r.pickedUpAtMillis)
                    .put("verifiedByTeacher", r.verifiedByTeacher)
                    .put("createdAt", r.createdAt ?: 0L)
            )
        }
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(responsesKey(scope), arr.toString())
            .apply()
    }

    fun hasNotifiedCall(context: Context, scope: String, callId: String): Boolean {
        val set = context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getStringSet(notifiedCallsKey(scope), emptySet())
            .orEmpty()
        return callId in set
    }

    fun markCallNotified(context: Context, scope: String, callId: String) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val current = prefs.getStringSet(notifiedCallsKey(scope), emptySet()).orEmpty().toMutableSet()
        current.add(callId)
        val trimmed = if (current.size > 80) current.toList().takeLast(60).toSet() else current
        prefs.edit().putStringSet(notifiedCallsKey(scope), trimmed).apply()
    }

    fun hasNotifiedDone(context: Context, scope: String, responseKey: String): Boolean {
        val set = context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getStringSet(notifiedDoneKey(scope), emptySet())
            .orEmpty()
        return responseKey in set
    }

    fun markDoneNotified(context: Context, scope: String, responseKey: String) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val current = prefs.getStringSet(notifiedDoneKey(scope), emptySet()).orEmpty().toMutableSet()
        current.add(responseKey)
        val trimmed = if (current.size > 80) current.toList().takeLast(60).toSet() else current
        prefs.edit().putStringSet(notifiedDoneKey(scope), trimmed).apply()
    }

    fun saveScheduledReminderMeta(
        context: Context,
        schoolName: String,
        childName: String,
        rules: AttendanceRulesConfig
    ) {
        val daysArr = JSONArray()
        rules.activeWeekdays.sorted().forEach { daysArr.put(it) }
        val payload = JSONObject()
            .put("schoolName", schoolName)
            .put("childName", childName)
            .put("dismissalHour", rules.dismissalHour)
            .put("dismissalMinute", rules.dismissalMinute)
            .put("activeWeekdays", daysArr)
            .put("enabled", rules.autoPickupReminderEnabled)
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString("scheduled_dismissal_meta", payload.toString())
            .apply()
    }

    fun loadScheduledReminderMeta(context: Context): JSONObject? {
        val raw = context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString("scheduled_dismissal_meta", null) ?: return null
        return runCatching { JSONObject(raw) }.getOrNull()
    }
}

