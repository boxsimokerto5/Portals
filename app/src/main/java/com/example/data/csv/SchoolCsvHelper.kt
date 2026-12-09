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
    val initialSavings: Long,
    val jenjang: String = "",
    val gender: String = "",
    val nik: String = "",
    val noKk: String = "",
    val nisn: String = "",
    val birthPlace: String = "",
    val birthDate: String = "",
    val motherName: String = "",
    val address: String = "",
    val district: String = "",
    val warnings: List<String> = emptyList()
)

object SchoolCsvHelper {

    const val TEACHER_CSV_TEMPLATE =
        "Nama Guru;Email;No WA;Kelas\n" +
            "Ibu Ratna Wijaya, S.Pd.;ratna.wijaya@sekolah.id;081234567890;Kelas 5A\n" +
            "Bapak Budi Santoso, S.Pd.;;085611223344;Kelas 5B"

    const val STUDENT_CSV_TEMPLATE =
        "NIS;Nama Siswa;Kelas;Jenjang;Jenis Kelamin;NIK;NO KK;Tempat Lahir;Tanggal Lahir;Nama Ibu;NISN;Alamat;Kecamatan;Nama Wali;Email Wali;No WA Wali;Tabungan Awal\n" +
            "2026001;Ahmad Fauzan;Kelas 5A;SD;L;3506220102140001;3506220102140099;Kediri;14-02-2015;Siti Aminah;0154321890;Jl. Merdeka No. 12;Kepung;Bapak Hendra;;081298765432;50000\n" +
            "2026002;Siti Aisyah;Kelas 5A;SD;P;3506224508150002;3506220102140088;Kediri;05-08-2015;Dewi Sartika;0159876543;Dusun Krajan RT 02;Pare;Ibu Dewi;dewi.wali@mail.com;085712345678;25000"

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
            if (cols.all { cleanCell(it).isBlank() }) continue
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

        val headerIndex = findStudentHeaderLineIndex(lines)
        val hasHeader = headerIndex != null
        val refLine = lines[headerIndex ?: 0]
        val delimiter = detectDelimiter(refLine)
        val headerCols = splitCsvLine(refLine, delimiter).map { normalizeHeader(it) }

        val idxNo = if (hasHeader) findColExactFirst(headerCols, "no", "nomor", "urut") else null
        val idxNis = if (hasHeader) findColExactFirst(headerCols, "nis", "id_siswa") else 0
        val idxNisn = if (hasHeader) findColExactFirst(headerCols, "nisn") else null
        val idxStudent = if (hasHeader) {
            findColExactFirst(headerCols, "nama_siswa", "student_name", "nama", "siswa", "student")
        } else 1
        val idxClass = if (hasHeader) {
            findColExactFirst(headerCols, "kelas", "class", "rombel")
        } else 2
        val idxJenjang = if (hasHeader) findColExactFirst(headerCols, "jenjang", "tingkat", "level") else null
        val idxAddress = if (hasHeader) findColExactFirst(headerCols, "alamat", "alamat_lengkap", "address") else null
        val idxGender = if (hasHeader) findColExactFirst(headerCols, "jenis_kelamin", "kelamin", "gender", "jk", "lp", "l_p") else null
        val idxNik = if (hasHeader) findColExactFirst(headerCols, "nik", "no_nik") else null
        val idxNoKk = if (hasHeader) findColExactFirst(headerCols, "no_kk", "nokk", "kk", "nomor_kk") else null
        val idxBirthPlace = if (hasHeader) findColExactFirst(headerCols, "tempat_lahir", "tmp_lahir", "birth_place") else null
        val idxBirthDate = if (hasHeader) findColExactFirst(headerCols, "tanggal_lahir", "tgl_lahir", "birth_date", "ttl") else null
        val idxMother = if (hasHeader) findColExactFirst(headerCols, "nama_ibu", "nama_ibu_kandung", "ibu_kandung", "ibu", "mother_name", "mother") else null
        val idxDistrict = if (hasHeader) {
            findColExactFirst(headerCols, "kecamatan", "kec", "district")
                ?: idxNisn?.let { nisnCol ->
                    val nextIdx = nisnCol + 1
                    if (nextIdx < headerCols.size && headerCols[nextIdx].isBlank()) nextIdx else null
                }
        } else null
        val idxParent = if (hasHeader) {
            findColExactFirst(headerCols, "nama_wali", "wali_murid", "wali", "orang_tua", "parent_name", "parent")
        } else 3
        val idxParentEmail = if (hasHeader) {
            findColExactFirst(headerCols, "email_wali", "email_akun_wali", "email", "surel")
        } else 4
        val idxParentPhone = if (hasHeader) {
            findColExactFirst(headerCols, "no_wa_wali", "wa_wali", "no_wa", "wa", "hp", "no_hp", "telepon", "phone")
        } else 5
        val idxSavings = if (hasHeader) {
            findColExactFirst(headerCols, "tabungan_awal", "saldo_tabungan", "tabungan", "saldo", "savings")
        } else 6

        val dataStart = if (hasHeader) (headerIndex!! + 1) else 0
        val out = mutableListOf<StudentCsvRow>()
        for (i in dataStart until lines.size) {
            val cols = splitCsvLine(lines[i], delimiter)
            if (cols.all { cleanCell(it).isBlank() }) continue

            val studentName = cleanCell(cols.getOrNull(idxStudent ?: -1).orEmpty())
            if (studentName.isBlank()) continue

            val rawNo = cleanCell(cols.getOrNull(idxNo ?: -1).orEmpty())
            val rawNis = cleanCell(cols.getOrNull(idxNis ?: -1).orEmpty())
            val rawNisn = cleanCell(cols.getOrNull(idxNisn ?: -1).orEmpty())
            val rawNik = cleanCell(cols.getOrNull(idxNik ?: -1).orEmpty())
            val rawNoKk = cleanCell(cols.getOrNull(idxNoKk ?: -1).orEmpty())

            val nik = com.example.data.model.StudentBiodataHelper.sanitizeIdentityDigits(rawNik)
            val noKk = com.example.data.model.StudentBiodataHelper.sanitizeIdentityDigits(rawNoKk)
            val nisn = com.example.data.model.StudentBiodataHelper.sanitizeIdentityDigits(rawNisn)
            val nis = com.example.data.model.StudentBiodataHelper.sanitizeIdentityDigits(rawNis)
                .ifBlank { nisn }
                .ifBlank { rawNo.filter { it.isLetterOrDigit() } }
                .ifBlank { nik.takeLast(8) }

            if (nis.isBlank()) continue

            val cls = cleanCell(cols.getOrNull(idxClass ?: -1).orEmpty()).ifBlank { "Kelas 1A" }
            val jenjang = com.example.data.model.StudentBiodataHelper.inferJenjangFromClass(
                className = cls,
                explicitJenjang = cleanCell(cols.getOrNull(idxJenjang ?: -1).orEmpty())
            )
            val gender = com.example.data.model.StudentBiodataHelper.normalizeGender(
                cleanCell(cols.getOrNull(idxGender ?: -1).orEmpty())
            )
            val birthPlace = cleanCell(cols.getOrNull(idxBirthPlace ?: -1).orEmpty())
            val birthDate = com.example.data.model.StudentBiodataHelper.normalizeBirthDate(
                cleanCell(cols.getOrNull(idxBirthDate ?: -1).orEmpty())
            )
            val motherName = cleanCell(cols.getOrNull(idxMother ?: -1).orEmpty())
            val address = cleanCell(cols.getOrNull(idxAddress ?: -1).orEmpty())
            val district = cleanCell(cols.getOrNull(idxDistrict ?: -1).orEmpty())

            val parentName = cleanCell(cols.getOrNull(idxParent ?: -1).orEmpty())
                .ifBlank { motherName }
                .ifBlank { "Wali $studentName" }
            val parentEmail = cleanCell(cols.getOrNull(idxParentEmail ?: -1).orEmpty())
            val parentPhone = cleanCell(cols.getOrNull(idxParentPhone ?: -1).orEmpty())
            val savings = cleanCell(cols.getOrNull(idxSavings ?: -1).orEmpty())
                .filter { it.isDigit() }
                .toLongOrNull() ?: 0L

            val warnings = mutableListOf<String>()
            if (com.example.data.model.StudentBiodataHelper.isCorruptedScientificNumber(rawNik)) {
                warnings.add("NIK berformat ilmiah Excel ($rawNik)")
            }
            if (com.example.data.model.StudentBiodataHelper.isCorruptedScientificNumber(rawNoKk)) {
                warnings.add("No. KK berformat ilmiah Excel ($rawNoKk)")
            }

            out.add(
                StudentCsvRow(
                    rowNumber = i + 1,
                    nis = nis,
                    studentName = studentName,
                    className = cls,
                    parentName = parentName,
                    parentEmail = parentEmail,
                    parentPhone = parentPhone,
                    initialSavings = savings,
                    jenjang = jenjang,
                    gender = gender,
                    nik = nik,
                    noKk = noKk,
                    nisn = nisn,
                    birthPlace = birthPlace,
                    birthDate = birthDate,
                    motherName = motherName,
                    address = address,
                    district = district,
                    warnings = warnings
                )
            )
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

    private fun findStudentHeaderLineIndex(lines: List<String>): Int? {
        val knownHeaders = setOf(
            "no", "nomor", "nis", "nisn", "id_siswa",
            "nama", "nama_siswa", "siswa", "student",
            "kelas", "class", "rombel",
            "jenjang", "tingkat",
            "alamat", "address",
            "jenis_kelamin", "kelamin", "gender", "jk",
            "nik", "no_kk", "kk",
            "tempat_lahir", "tanggal_lahir", "tgl_lahir", "ttl",
            "nama_ibu", "ibu", "mother",
            "kecamatan", "district",
            "nama_wali", "wali", "email_wali", "no_wa_wali", "tabungan_awal"
        )
        val limit = minOf(lines.size, 10)
        for (i in 0 until limit) {
            val delim = detectDelimiter(lines[i])
            val cols = splitCsvLine(lines[i], delim).map { normalizeHeader(it) }
            val nonBlankCols = cols.count { it.isNotBlank() }
            if (nonBlankCols < 2) continue
            val hitCount = cols.count { col ->
                col in knownHeaders ||
                    col.startsWith("nama_") ||
                    col.contains("kelamin") ||
                    col.contains("lahir") ||
                    col.contains("wali")
            }
            if (hitCount >= 2) return i
        }
        return null
    }

    private fun normalizeLines(raw: String): List<String> =
        com.example.data.model.StudentBiodataHelper.stripInvisibleNoise(raw)
            .replace("\r\n", "\n")
            .replace("\r", "\n")
            .split('\n')
            .map { it.trim() }
            .filter { it.isNotEmpty() && !it.matches(Regex("^sep=.$", RegexOption.IGNORE_CASE)) }

    private fun cleanCell(raw: String): String {
        val cleaned = com.example.data.model.StudentBiodataHelper.stripInvisibleNoise(raw)
        val unwrappedFormula = if (cleaned.startsWith("=\"") && cleaned.endsWith("\"") && cleaned.length >= 3) {
            cleaned.substring(2, cleaned.length - 1)
        } else {
            cleaned
        }
        return com.example.data.model.StudentBiodataHelper.stripInvisibleNoise(unwrappedFormula)
            .removePrefix("'")
            .trim()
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
        com.example.data.model.StudentBiodataHelper.stripInvisibleNoise(raw)
            .lowercase()
            .replace(Regex("[.:]+"), "_")
            .replace(Regex("[\\s-]+"), "_")
            .trim('_')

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

    private fun findColExactFirst(headers: List<String>, vararg candidates: String): Int? {
        for (cand in candidates) {
            val exact = headers.indexOfFirst { it == cand }
            if (exact >= 0) return exact
        }
        for (cand in candidates) {
            if (cand.length <= 3) continue // avoid partial matches for short tokens like "no", "nis", "kk", "wa", "jk", "ibu"
            val partial = headers.indexOfFirst { it.contains(cand) }
            if (partial >= 0) return partial
        }
        return null
    }
}
