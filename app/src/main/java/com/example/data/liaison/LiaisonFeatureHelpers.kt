package com.example.data.liaison

import android.content.Context
import com.example.data.model.ChatSenderRole
import com.example.data.model.LiaisonAckRecord
import com.example.data.model.LiaisonCategory
import com.example.data.model.LiaisonNote
import com.example.data.model.LiaisonReply
import com.example.data.model.LiaisonTemplate
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

object LiaisonFeatureHelpers {

    val DEFAULT_TEMPLATES: List<LiaisonTemplate> = listOf(
        LiaisonTemplate(
            id = "tpl_supplies",
            label = "Bawa Perlengkapan",
            category = LiaisonCategory.TUGAS,
            defaultTitle = "Perlengkapan Belajar Besok",
            defaultContent = "Mohon ayah/bunda membantu menyiapkan perlengkapan berikut agar besok ananda dapat mengikuti praktik kelas dengan lancar.",
            defaultChecklist = listOf("Buku Gambar A4", "Lem Kertas", "Gunting Tumpul", "Pensil Warna"),
            defaultShowPopup = true,
            targetAllClass = true
        ),
        LiaisonTemplate(
            id = "tpl_homework",
            label = "Pengingat PR",
            category = LiaisonCategory.TUGAS,
            defaultTitle = "Tugas / PR Harian Siswa",
            defaultContent = "Mohon pendampingan orang tua di rumah untuk mengecek tugas harian ananda sebelum dikumpulkan sesuai tenggat waktu.",
            defaultChecklist = listOf("Mengerjakan soal latihan", "Memeriksa kerapian tulisan", "Paraf orang tua di buku tugas"),
            defaultShowPopup = false,
            targetAllClass = true
        ),
        LiaisonTemplate(
            id = "tpl_achievement",
            label = "Apresiasi Sikap",
            category = LiaisonCategory.PRESTASI,
            defaultTitle = "Apresiasi Sikap & Keaktifan Positif",
            defaultContent = "Alhamdulillah, hari ini ananda menunjukkan semangat belajar, kerja sama, dan kedisiplinan yang sangat baik di kelas. Terima kasih atas dukungan orang tua di rumah.",
            defaultChecklist = emptyList(),
            defaultShowPopup = false,
            targetAllClass = false
        ),
        LiaisonTemplate(
            id = "tpl_attention",
            label = "Perlu Perhatian",
            category = LiaisonCategory.PERHATIAN,
            defaultTitle = "Catatan Pendampingan Belajar / Perilaku",
            defaultContent = "Mohon kerja sama orang tua untuk mendampingi ananda mengulas kembali materi hari ini di rumah agar pemahaman semakin mantap.",
            defaultChecklist = listOf("Ulas materi 15 menit di rumah"),
            defaultShowPopup = true,
            targetAllClass = false
        ),
        LiaisonTemplate(
            id = "tpl_early_home",
            label = "Pulang Lebih Awal",
            category = LiaisonCategory.UMUM,
            defaultTitle = "Informasi Penjemputan / Pulang Lebih Awal",
            defaultContent = "Diberitahukan kepada seluruh wali murid bahwa kegiatan belajar mengajar besok selesai lebih awal pukul 10.30 WIB. Mohon penjemputan tepat waktu.",
            defaultChecklist = emptyList(),
            defaultShowPopup = true,
            targetAllClass = true
        )
    )

    val PARENT_QUICK_REPLIES: List<String> = listOf(
        "Siap, Terima Kasih",
        "Sudah Dikerjakan",
        "Perlengkapan Sudah Disiapkan",
        "Perlu Diskusi dengan Guru"
    )

    val QUICK_CHECKLIST_PRESETS: List<String> = listOf(
        "Buku Paket",
        "Buku Gambar",
        "Seragam Olahraga",
        "Lem & Gunting",
        "Bekal Sehat",
        "Alat Tulis Lengkap"
    )

    fun decodeStringListJson(raw: String?): List<String> {
        val clean = raw?.trim().orEmpty()
        if (clean.isEmpty()) return emptyList()
        return runCatching {
            val arr = JSONArray(clean)
            buildList {
                for (i in 0 until arr.length()) {
                    val item = arr.optString(i, "").trim()
                    if (item.isNotEmpty()) add(item)
                }
            }
        }.getOrElse {
            clean.split('\n', ';')
                .map { it.trim() }
                .filter { it.isNotEmpty() }
        }
    }

    fun encodeStringListJson(items: List<String>): String {
        val cleaned = items.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        if (cleaned.isEmpty()) return ""
        return JSONArray(cleaned).toString()
    }

    fun dateKeyDaysFromToday(daysOffset: Int): String {
        val cal = Calendar.getInstance()
        cal.add(Calendar.DAY_OF_MONTH, daysOffset)
        return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(cal.time)
    }

    fun nextFridayDateKey(): String {
        val cal = Calendar.getInstance()
        var added = 0
        do {
            cal.add(Calendar.DAY_OF_MONTH, 1)
            added++
        } while (cal.get(Calendar.DAY_OF_WEEK) != Calendar.FRIDAY && added < 7)
        return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(cal.time)
    }

    fun todayDateKey(): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Calendar.getInstance().time)

    fun formatDueDateLabel(dueDateKey: String): String {
        val clean = dueDateKey.trim()
        if (clean.isEmpty()) return ""
        return runCatching {
            val inFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { isLenient = false }
            val date = inFmt.parse(clean) ?: return clean
            SimpleDateFormat("EEE, d MMM yyyy", Locale.forLanguageTag("id-ID")).format(date)
        }.getOrDefault(clean)
    }

    /**
     * Returns pair: (statusLabel, urgencyLevel: 0=normal, 1=today/soon, 2=overdue)
     */
    fun evaluateDeadlineStatus(dueDateKey: String): Pair<String, Int>? {
        val clean = dueDateKey.trim()
        if (clean.isEmpty()) return null
        val today = todayDateKey()
        val tomorrow = dateKeyDaysFromToday(1)
        return when {
            clean < today -> "Lewat Tenggat (${formatDueDateLabel(clean)})" to 2
            clean == today -> "Hari Ini (${formatDueDateLabel(clean)})" to 2
            clean == tomorrow -> "Besok (${formatDueDateLabel(clean)})" to 1
            else -> "Tenggat: ${formatDueDateLabel(clean)}" to 0
        }
    }

    fun buildWhatsAppReminderText(
        note: LiaisonNote,
        unreadStudentNames: List<String>
    ): String {
        val catLabel = LiaisonCategory.fromRaw(note.category).label
        val dueLine = note.dueDateKey.takeIf { it.isNotBlank() }?.let {
            "\nTenggat: ${formatDueDateLabel(it)}"
        }.orEmpty()
        val checklistLine = if (note.checklistItems.isNotEmpty()) {
            "\nPerlengkapan / Tugas:\n" + note.checklistItems.joinToString("\n") { "- $it" }
        } else ""
        val unreadSection = if (unreadStudentNames.isNotEmpty()) {
            "\n\nMohon konfirmasi \"Sudah Dibaca\" di aplikasi Portal Sekolah untuk ananda:\n" +
                unreadStudentNames.mapIndexed { i, name -> "${i + 1}. $name" }.joinToString("\n")
        } else {
            "\n\nTerima kasih kepada seluruh Ayah/Bunda yang telah mengonfirmasi di aplikasi Portal Sekolah."
        }
        return buildString {
            append("*[BUKU PENGHUBUNG - ${catLabel.uppercase(Locale.forLanguageTag("id-ID"))}]*\n")
            append("*${note.title}*\n")
            append(note.content)
            append(dueLine)
            append(checklistLine)
            append(unreadSection)
        }
    }
}

/**
 * Local persistent fallback & preview-mode store for liaison replies and per-student acknowledgements.
 * Keeps offline / demo mode 100% functional even before PocketBase syncs new collections.
 */
object LiaisonLocalEnhancementsStore {
    private const val PREFS_NAME = "portal_liaison_enhancements_prefs"

    fun loadReplies(context: Context, scopeKey: String): Map<String, List<LiaisonReply>> {
        val raw = context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString("replies_$scopeKey", null)
            ?.takeIf { it.isNotBlank() } ?: return emptyMap()
        return runCatching {
            val arr = JSONArray(raw)
            val list = buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    add(
                        LiaisonReply(
                            id = o.optString("id"),
                            noteId = o.optString("noteId"),
                            userId = o.optString("userId"),
                            teacherUserId = o.optString("teacherUserId"),
                            schoolId = o.optString("schoolId"),
                            studentId = o.optString("studentId"),
                            studentName = o.optString("studentName"),
                            senderRole = o.optString("senderRole", ChatSenderRole.PARENT.name),
                            senderName = o.optString("senderName"),
                            message = o.optString("message"),
                            attachment = o.optString("attachment"),
                            attachmentUrl = o.optString("attachmentUrl"),
                            createdAt = o.optLong("createdAt", System.currentTimeMillis()),
                            updatedAt = o.optLong("updatedAt", System.currentTimeMillis())
                        )
                    )
                }
            }
            list.groupBy { it.noteId }
        }.getOrDefault(emptyMap())
    }

    fun saveReply(context: Context, scopeKey: String, reply: LiaisonReply): Map<String, List<LiaisonReply>> {
        val current = loadReplies(context, scopeKey).toMutableMap()
        val existingList = current[reply.noteId].orEmpty().filterNot { it.id == reply.id }
        current[reply.noteId] = (existingList + reply).sortedBy { it.createdAt ?: 0L }
        persistReplies(context, scopeKey, current)
        return current
    }

    private fun persistReplies(context: Context, scopeKey: String, map: Map<String, List<LiaisonReply>>) {
        val arr = JSONArray()
        map.values.flatten().takeLast(300).forEach { r ->
            arr.put(
                JSONObject()
                    .put("id", r.id)
                    .put("noteId", r.noteId)
                    .put("userId", r.userId)
                    .put("teacherUserId", r.teacherUserId)
                    .put("schoolId", r.schoolId)
                    .put("studentId", r.studentId)
                    .put("studentName", r.studentName)
                    .put("senderRole", r.senderRole)
                    .put("senderName", r.senderName)
                    .put("message", r.message)
                    .put("attachment", r.attachment)
                    .put("attachmentUrl", r.attachmentUrl)
                    .put("createdAt", r.createdAt ?: System.currentTimeMillis())
                    .put("updatedAt", r.updatedAt ?: System.currentTimeMillis())
            )
        }
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString("replies_$scopeKey", arr.toString())
            .apply()
    }

    fun loadAcks(context: Context, scopeKey: String): Map<String, List<LiaisonAckRecord>> {
        val raw = context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString("acks_$scopeKey", null)
            ?.takeIf { it.isNotBlank() } ?: return emptyMap()
        return runCatching {
            val arr = JSONArray(raw)
            val list = buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    add(
                        LiaisonAckRecord(
                            id = o.optString("id"),
                            noteId = o.optString("noteId"),
                            schoolId = o.optString("schoolId"),
                            teacherUserId = o.optString("teacherUserId"),
                            studentId = o.optString("studentId"),
                            studentName = o.optString("studentName"),
                            parentUserId = o.optString("parentUserId"),
                            parentName = o.optString("parentName"),
                            acknowledged = o.optBoolean("acknowledged", false),
                            checkedItems = LiaisonFeatureHelpers.decodeStringListJson(o.optString("checkedItemsJson")),
                            quickResponse = o.optString("quickResponse"),
                            createdAt = o.optLong("createdAt", System.currentTimeMillis()),
                            updatedAt = o.optLong("updatedAt", System.currentTimeMillis())
                        )
                    )
                }
            }
            list.groupBy { it.noteId }
        }.getOrDefault(emptyMap())
    }

    fun upsertAck(context: Context, scopeKey: String, ack: LiaisonAckRecord): Map<String, List<LiaisonAckRecord>> {
        val current = loadAcks(context, scopeKey).toMutableMap()
        val existingList = current[ack.noteId].orEmpty()
            .filterNot { it.studentId == ack.studentId }
        current[ack.noteId] = existingList + ack
        val arr = JSONArray()
        current.values.flatten().takeLast(500).forEach { a ->
            arr.put(
                JSONObject()
                    .put("id", a.id)
                    .put("noteId", a.noteId)
                    .put("schoolId", a.schoolId)
                    .put("teacherUserId", a.teacherUserId)
                    .put("studentId", a.studentId)
                    .put("studentName", a.studentName)
                    .put("parentUserId", a.parentUserId)
                    .put("parentName", a.parentName)
                    .put("acknowledged", a.acknowledged)
                    .put("checkedItemsJson", LiaisonFeatureHelpers.encodeStringListJson(a.checkedItems))
                    .put("quickResponse", a.quickResponse)
                    .put("createdAt", a.createdAt ?: System.currentTimeMillis())
                    .put("updatedAt", a.updatedAt ?: System.currentTimeMillis())
            )
        }
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString("acks_$scopeKey", arr.toString())
            .apply()
        return current
    }
}
