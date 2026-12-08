package com.example.data.csv

import android.content.Context
import android.net.Uri
import com.example.data.model.GeneratedAccountCredential
import com.example.data.model.PortalRole

data class TeacherCsvRow(
    val rowNumber: Int,
    val displayName: String,
    val email: String,
    val phone: String,
    val className: String
)

data class StudentCsvRow(
    val rowNumber: Int,
    val nis: String,
    val studentName: String,
    val className: String,
    val parentName: String,
    val parentEmail: String,
    val parentPhone: String,
    val initialSavings: Long
)

object SchoolCsvHelper {

    const val TEACHER_CSV_TEMPLATE =
        "Nama Guru;Email;No WA;Kelas\n" +
            "Ibu Ratna Wijaya, S.Pd.;ratna.wijaya@sekolah.id;081234567890;Kelas 5A\n" +
            "Bapak Budi Santoso, S.Pd.;;085611223344;Kelas 5B"

    const val STUDENT_CSV_TEMPLATE =
        "NIS;Nama Siswa;Kelas;Nama Wali;Email Wali;No WA Wali;Tabungan Awal\n" +
            "2026001;Ahmad Fauzan;Kelas 5A;Bapak Hendra;;081298765432;50000\n" +
            "2026002;Siti Aisyah;Kelas 5A;Ibu Dewi;dewi.wali@mail.com;085712345678;25000"

    const val TEACHER_TEMPLATE_FILENAME = "template_guru_portal_sekolah.csv"
    const val STUDENT_TEMPLATE_FILENAME = "template_siswa_wali_portal_sekolah.csv"

    fun buildExcelCsvBytes(rawCsv: String): ByteArray {
        val normalized = rawCsv
            .removePrefix("\uFEFF")
            .replace("\r\n", "\n")
            .replace("\r", "\n")
            .replace("\n", "\r\n")
        val bom = byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte())
        return bom + normalized.toByteArray(Charsets.UTF_8)
    }

    fun writeExcelCsvToUri(context: Context, uri: Uri, rawCsv: String): Result<Unit> = runCatching {
        val bytes = buildExcelCsvBytes(rawCsv)
        context.contentResolver.openOutputStream(uri)?.use { out ->
            out.write(bytes)
            out.flush()
        } ?: error("Tidak dapat menyimpan file CSV ke lokasi yang dipilih.")
    }

    fun readTextFromUri(context: Context, uri: Uri): Result<String> = runCatching {
        context.contentResolver.openInputStream(uri)?.use { stream ->
            stream.bufferedReader(Charsets.UTF_8).readText()
        } ?: error("File tidak dapat dibaca.")
    }

    fun parseTeachersCsv(rawText: String): List<TeacherCsvRow> {
        val lines = normalizeLines(rawText)
        if (lines.isEmpty()) return emptyList()

        val delimiter = detectDelimiter(lines.first())
        val firstCols = splitCsvLine(lines.first(), delimiter).map { normalizeHeader(it) }
        val hasHeader = firstCols.any {
            it.contains("nama") || it.contains("guru") || it.contains("email") || it.contains("kelas")
        }

        val idxName = findCol(firstCols, "nama_guru", "nama", "name", "guru") ?: 0
        val idxEmail = findCol(firstCols, "email", "surel") ?: 1
        val idxPhone = findCol(firstCols, "no_wa", "wa", "hp", "no_hp", "telepon", "phone") ?: 2
        val idxClass = findCol(firstCols, "kelas", "class", "rombel") ?: 3

        val dataStart = if (hasHeader) 1 else 0
        val out = mutableListOf<TeacherCsvRow>()
        for (i in dataStart until lines.size) {
            val cols = splitCsvLine(lines[i], delimiter)
            if (cols.all { it.isBlank() }) continue
            val name = cleanCell(cols.getOrNull(idxName).orEmpty())
            val email = cleanCell(cols.getOrNull(idxEmail).orEmpty())
            val phone = cleanCell(cols.getOrNull(idxPhone).orEmpty())
            val cls = cleanCell(cols.getOrNull(idxClass).orEmpty()).ifBlank { "Kelas Umum" }
            if (name.isNotBlank()) {
                out.add(
                    TeacherCsvRow(
                        rowNumber = i + 1,
                        displayName = name,
                        email = email,
                        phone = phone,
                        className = cls
                    )
                )
            }
        }
        return out
    }

    fun parseStudentsCsv(rawText: String): List<StudentCsvRow> {
        val lines = normalizeLines(rawText)
        if (lines.isEmpty()) return emptyList()

        val delimiter = detectDelimiter(lines.first())
        val firstCols = splitCsvLine(lines.first(), delimiter).map { normalizeHeader(it) }
        val hasHeader = firstCols.any {
            it.contains("nis") || it.contains("siswa") || it.contains("nama") || it.contains("wali")
        }

        val idxNis = findCol(firstCols, "nis", "nisn", "id_siswa") ?: 0
        val idxStudent = findCol(firstCols, "nama_siswa", "siswa", "student", "nama") ?: 1
        val idxClass = findCol(firstCols, "kelas", "class", "rombel") ?: 2
        val idxParent = findCol(firstCols, "nama_wali", "wali", "orang_tua", "parent") ?: 3
        val idxParentEmail = findCol(firstCols, "email_wali", "email", "surel") ?: 4
        val idxParentPhone = findCol(firstCols, "no_wa_wali", "wa_wali", "no_wa", "wa", "hp", "telepon", "phone") ?: 5
        val idxSavings = findCol(firstCols, "tabungan_awal", "tabungan", "saldo", "savings") ?: 6

        val dataStart = if (hasHeader) 1 else 0
        val out = mutableListOf<StudentCsvRow>()
        for (i in dataStart until lines.size) {
            val cols = splitCsvLine(lines[i], delimiter)
            if (cols.all { it.isBlank() }) continue
            val nis = cleanCell(cols.getOrNull(idxNis).orEmpty())
            val studentName = cleanCell(cols.getOrNull(idxStudent).orEmpty())
            val cls = cleanCell(cols.getOrNull(idxClass).orEmpty()).ifBlank { "Kelas 1A" }
            val parentName = cleanCell(cols.getOrNull(idxParent).orEmpty()).ifBlank { "Wali $studentName" }
            val parentEmail = cleanCell(cols.getOrNull(idxParentEmail).orEmpty())
            val parentPhone = cleanCell(cols.getOrNull(idxParentPhone).orEmpty())
            val savings = cleanCell(cols.getOrNull(idxSavings).orEmpty()).filter { it.isDigit() }.toLongOrNull() ?: 0L

            if (studentName.isNotBlank() && nis.isNotBlank()) {
                out.add(
                    StudentCsvRow(
                        rowNumber = i + 1,
                        nis = nis,
                        studentName = studentName,
                        className = cls,
                        parentName = parentName,
                        parentEmail = parentEmail,
                        parentPhone = parentPhone,
                        initialSavings = savings
                    )
                )
            }
        }
        return out
    }

    fun formatDisplayLoginHandle(email: String): String {
        val clean = email.trim()
        return if (clean.startsWith("guru.", ignoreCase = true) &&
            clean.endsWith("@portalsekolah.id", ignoreCase = true)
        ) {
            clean.substringBefore("@").lowercase(java.util.Locale.US)
        } else {
            clean
        }
    }

    fun formatCredentialsForShare(
        schoolName: String,
        credentials: List<GeneratedAccountCredential>
    ): String = buildString {
        appendLine("*DAFTAR AKUN PORTAL SEKOLAH*")
        appendLine("Sekolah: $schoolName")
        appendLine("--------------------------------")
        credentials.forEachIndexed { idx, cred ->
            val roleName = if (cred.role == PortalRole.TEACHER) "Guru" else "Wali Murid"
            val loginDisplay = formatDisplayLoginHandle(cred.email)
            val loginLabel = if (loginDisplay != cred.email.trim()) "Username Login" else "Username/Email"
            appendLine("${idx + 1}. [$roleName] ${cred.displayName}")
            if (cred.studentName.isNotBlank()) {
                appendLine("   Siswa: ${cred.studentName} (${cred.className})")
            } else if (cred.className.isNotBlank()) {
                appendLine("   Kelas: ${cred.className}")
            }
            if (cred.schoolCode.isNotBlank()) {
                appendLine("   Kode Sekolah: ${cred.schoolCode}")
            }
            appendLine("   $loginLabel: $loginDisplay")
            appendLine("   Password: ${cred.password}")
            if (cred.phone.isNotBlank()) {
                appendLine("   WA: ${cred.phone}")
            }
            appendLine()
        }
    }.trim()

    fun formatSingleCredentialMessage(
        schoolName: String,
        cred: GeneratedAccountCredential
    ): String = buildString {
        val roleTitle = if (cred.role == PortalRole.TEACHER) "GURU / WALI KELAS" else "ORANG TUA / WALI MURID"
        val loginDisplay = formatDisplayLoginHandle(cred.email)
        val loginLabel = if (loginDisplay != cred.email.trim()) "Username Login" else "Username / Email"
        appendLine("*AKUN PORTAL SEKOLAH ($roleTitle)*")
        appendLine("Sekolah: $schoolName")
        if (cred.schoolCode.isNotBlank()) appendLine("Kode Sekolah: ${cred.schoolCode}")
        appendLine("Nama: ${cred.displayName}")
        if (cred.studentName.isNotBlank()) appendLine("Siswa: ${cred.studentName}")
        if (cred.className.isNotBlank()) appendLine("Kelas: ${cred.className}")
        appendLine("--------------------------------")
        appendLine("$loginLabel: $loginDisplay")
        appendLine("Password: ${cred.password}")
        appendLine("--------------------------------")
        appendLine("Silakan login melalui aplikasi Portal Sekolah Indonesia.")
    }

    private fun normalizeLines(raw: String): List<String> =
        raw.removePrefix("\uFEFF")
            .replace("\r\n", "\n")
            .replace("\r", "\n")
            .split('\n')
            .map { it.trim() }
            .filter { it.isNotEmpty() && !it.matches(Regex("^sep=.$", RegexOption.IGNORE_CASE)) }

    private fun cleanCell(raw: String): String {
        val trimmed = raw.trim()
        val unwrappedFormula = if (trimmed.startsWith("=\"") && trimmed.endsWith("\"") && trimmed.length >= 3) {
            trimmed.substring(2, trimmed.length - 1)
        } else {
            trimmed
        }
        return unwrappedFormula.removePrefix("'").trim()
    }

    private fun detectDelimiter(headerLine: String): Char {
        val semiCount = headerLine.count { it == ';' }
        val commaCount = headerLine.count { it == ',' }
        val tabCount = headerLine.count { it == '\t' }
        return when {
            tabCount > semiCount && tabCount > commaCount -> '\t'
            semiCount >= commaCount && semiCount > 0 -> ';'
            else -> ','
        }
    }

    private fun splitCsvLine(line: String, delimiter: Char): List<String> {
        val result = mutableListOf<String>()
        val current = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < line.length) {
            val ch = line[i]
            when {
                ch == '"' -> {
                    if (inQuotes && i + 1 < line.length && line[i + 1] == '"') {
                        current.append('"')
                        i++
                    } else {
                        inQuotes = !inQuotes
                    }
                }
                ch == delimiter && !inQuotes -> {
                    result.add(current.toString())
                    current.clear()
                }
                else -> current.append(ch)
            }
            i++
        }
        result.add(current.toString())
        return result
    }

    private fun normalizeHeader(raw: String): String =
        raw.trim().lowercase().replace(Regex("[\\s-]+"), "_")

    private fun findCol(headers: List<String>, vararg candidates: String): Int? {
        for (cand in candidates) {
            val exact = headers.indexOfFirst { it == cand }
            if (exact >= 0) return exact
        }
        for (cand in candidates) {
            val partial = headers.indexOfFirst { it.contains(cand) }
            if (partial >= 0) return partial
        }
        return null
    }
}
