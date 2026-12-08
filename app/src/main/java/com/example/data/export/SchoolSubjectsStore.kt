package com.example.data.export

import android.content.Context
import com.example.data.model.SchoolSubject
import org.json.JSONArray
import org.json.JSONObject

data class SubjectPresetItem(
    val name: String,
    val code: String,
    val kkm: Int,
    val sortOrder: Int
)

/**
 * Local persistent mirror and default preset provider for Master Mata Pelajaran & KKM Sekolah.
 * Keeps subjects and KKM working smoothly even before a PocketBase schema sync on the server.
 */
object SchoolSubjectsStore {
    private const val PREFS_NAME = "portal_school_subjects_prefs"

    val defaultPresets: List<SubjectPresetItem> = listOf(
        SubjectPresetItem("Matematika", "MTK", 75, 1),
        SubjectPresetItem("B. Indonesia", "BIN", 75, 2),
        SubjectPresetItem("IPA", "IPA", 75, 3),
        SubjectPresetItem("IPS", "IPS", 75, 4),
        SubjectPresetItem("Pancasila", "PPKN", 75, 5),
        SubjectPresetItem("B. Inggris", "BIG", 75, 6),
        SubjectPresetItem("Pendidikan Agama", "PAI", 75, 7),
        SubjectPresetItem("PJOK", "PJOK", 75, 8),
        SubjectPresetItem("Seni Budaya", "SBDP", 75, 9),
        SubjectPresetItem("Informatika", "INF", 75, 10)
    )

    fun fallbackDefaultSubjects(
        schoolId: String = "",
        schoolCode: String = ""
    ): List<SchoolSubject> = defaultPresets.take(6).mapIndexed { index, item ->
        SchoolSubject(
            id = "default_subj_${index + 1}",
            schoolId = schoolId,
            schoolCode = schoolCode,
            name = item.name,
            code = item.code,
            kkm = item.kkm,
            sortOrder = item.sortOrder,
            active = true
        )
    }

    fun resolveKkm(
        subjects: List<SchoolSubject>,
        subjectName: String,
        defaultKkm: Int = 75
    ): Int {
        val clean = subjectName.trim()
        if (clean.isEmpty()) return defaultKkm
        return subjects.firstOrNull { it.name.trim().equals(clean, ignoreCase = true) }?.kkm
            ?: defaultKkm
    }

    private fun storageKey(schoolId: String, schoolCode: String): String {
        val sid = schoolId.trim()
        if (sid.isNotBlank()) return "subj_id_$sid"
        val code = schoolCode.trim().uppercase()
        if (code.isNotBlank()) return "subj_code_$code"
        return "subj_default"
    }

    fun saveLocal(
        context: Context,
        schoolId: String,
        schoolCode: String,
        subjects: List<SchoolSubject>
    ) {
        val key = storageKey(schoolId, schoolCode)
        val arr = JSONArray()
        subjects.forEach { s ->
            arr.put(
                JSONObject()
                    .put("id", s.id)
                    .put("schoolId", s.schoolId)
                    .put("schoolCode", s.schoolCode)
                    .put("name", s.name)
                    .put("code", s.code)
                    .put("kkm", s.kkm.coerceIn(0, 100))
                    .put("sortOrder", s.sortOrder)
                    .put("active", s.active)
                    .put("createdAt", s.createdAt ?: 0L)
                    .put("updatedAt", s.updatedAt ?: 0L)
            )
        }
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(key, arr.toString())
            .apply()
    }

    fun loadLocal(
        context: Context,
        schoolId: String,
        schoolCode: String = ""
    ): List<SchoolSubject> {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(storageKey(schoolId, schoolCode), null)
            ?: if (schoolCode.isNotBlank()) prefs.getString(storageKey("", schoolCode), null) else null
            ?: return emptyList()
        val arr = runCatching { JSONArray(raw) }.getOrNull() ?: return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val name = obj.optString("name", "").trim()
                if (name.isEmpty()) continue
                add(
                    SchoolSubject(
                        id = obj.optString("id"),
                        schoolId = obj.optString("schoolId"),
                        schoolCode = obj.optString("schoolCode"),
                        name = name,
                        code = obj.optString("code"),
                        kkm = obj.optInt("kkm", 75).coerceIn(0, 100),
                        sortOrder = obj.optInt("sortOrder", i + 1),
                        active = obj.optBoolean("active", true),
                        createdAt = obj.optLong("createdAt", 0L).takeIf { it > 0L },
                        updatedAt = obj.optLong("updatedAt", 0L).takeIf { it > 0L }
                    )
                )
            }
        }.sortedWith(compareBy<SchoolSubject> { it.sortOrder }.thenBy { it.name.lowercase() })
    }
}
