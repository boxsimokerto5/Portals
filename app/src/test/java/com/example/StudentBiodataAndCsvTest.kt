package com.example

import com.example.data.csv.SchoolCsvHelper
import com.example.data.model.Student
import com.example.data.model.StudentBiodataHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.util.Calendar
import java.util.TimeZone

class StudentBiodataAndCsvTest {

    @Test
    fun `stripInvisibleNoise cleans ZWNJ BOM and mojibake bytes`() {
        val dirty = "Ã¯Â»Â¿Ã¢Â€ÂŒ3506220507100002\u200C\uFEFF "
        assertEquals("3506220507100002", StudentBiodataHelper.stripInvisibleNoise(dirty))
    }

    @Test
    fun `scientific notation detection identifies corrupted Excel NIK and KK`() {
        assertTrue(StudentBiodataHelper.isCorruptedScientificNumber("3.51E+15"))
        assertTrue(StudentBiodataHelper.isCorruptedScientificNumber("3.506e+15"))
        assertFalse(StudentBiodataHelper.isCorruptedScientificNumber("3506220507100002"))
        assertEquals("3.51E+15", StudentBiodataHelper.sanitizeIdentityDigits("3.51E+15"))
        assertEquals("1028662220", StudentBiodataHelper.sanitizeIdentityDigits("102866222'0"))
        assertEquals("3105420177", StudentBiodataHelper.sanitizeIdentityDigits("3105 420177"))
    }

    @Test
    fun `gender and jenjang helpers normalize varied labels`() {
        assertEquals("L", StudentBiodataHelper.normalizeGender("Laki-laki"))
        assertEquals("L", StudentBiodataHelper.normalizeGender("Putra"))
        assertEquals("P", StudentBiodataHelper.normalizeGender("Perempuan"))
        assertEquals("P", StudentBiodataHelper.normalizeGender("Putri (P)"))
        assertEquals("Putra (L)", StudentBiodataHelper.formatGenderPill("L"))
        assertEquals("Putri (P)", StudentBiodataHelper.formatGenderPill("Perempuan"))

        assertEquals("SD", StudentBiodataHelper.inferJenjangFromClass("SD 1-2"))
        assertEquals("SMP", StudentBiodataHelper.inferJenjangFromClass("VII-1"))
        assertEquals("SMA", StudentBiodataHelper.inferJenjangFromClass("XI-2 (IPS)"))
        assertEquals("SMA X", StudentBiodataHelper.inferJenjangFromClass("X-4", "SMA X"))
    }

    @Test
    fun `age calculation handles birthdates accurately`() {
        val refCal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            set(2026, Calendar.DECEMBER, 9, 0, 0, 0)
        }
        assertEquals(16, StudentBiodataHelper.calculateAgeYears("05-07-2010", refCal.timeInMillis))
        assertEquals("16 Tahun", StudentBiodataHelper.formatAgeLabel("2010-07-05", refCal.timeInMillis))
        assertEquals("15 Tahun", StudentBiodataHelper.formatAgeLabel("20-12-2010", refCal.timeInMillis))
        assertEquals("-", StudentBiodataHelper.formatAgeLabel(""))
    }

    @Test
    fun `buildStudentPhotoUrl returns expected PocketBase file endpoint`() {
        val empty = Student(id = "st1", photo = "")
        assertNull(StudentBiodataHelper.buildStudentPhotoUrl(empty))

        val withPhoto = Student(id = "st123", photo = "avatar_abc.jpg")
        assertEquals(
            "https://api.example.com/api/files/students/st123/avatar_abc.jpg?thumb=200x200",
            StudentBiodataHelper.buildStudentPhotoUrl(withPhoto, baseUrl = "https://api.example.com/", thumb = "200x200")
        )
    }

    @Test
    fun `parseStudentsCsv preserves classic semicolon format`() {
        val rows = SchoolCsvHelper.parseStudentsCsv(SchoolCsvHelper.STUDENT_CSV_TEMPLATE)
        assertEquals(2, rows.size)
        assertEquals("2026001", rows[0].nis)
        assertEquals("Ahmad Fauzan", rows[0].studentName)
        assertEquals("Kelas 5A", rows[0].className)
        assertEquals("SD", rows[0].jenjang)
        assertEquals("L", rows[0].gender)
        assertEquals("3506220102140001", rows[0].nik)
        assertEquals("0154321890", rows[0].nisn)
        assertEquals("Kepung", rows[0].district)
        assertEquals("Bapak Hendra", rows[0].parentName)
        assertEquals(50000L, rows[0].initialSavings)
        assertTrue(rows[0].warnings.isEmpty())
    }

    @Test
    fun `parseStudentsCsv handles extended DATA SISWA format with banner blank lines mojibake and unlabeled district`() {
        val csv = """
            Ã¯Â»Â¿DATA SISWA SRT 1 KABUPATEN KEDIRI,,,,,,,,,,,,
            ,,,,,,,,,,,,
            No,Nama,Kelas,Jenjang,Alamat,Jenis Kelamin,NIK,NO KK,TEMPAT LAHIR,TANGGAL LAHIR,NAMA IBU,NISN,
            1,ABIMANYU SATRIA PAMUNGKAS,X-4,SMA X,"Krenceng, Kepung, Kab. Kediri",L,Ã¢Â€ÂŒ3508220907180002,3506220301180009,KEDIRI,05-07-2010,ARI SUSMIATI,108346824,Kepung
            2,SITI NURHALIZA,VII-1,SMP,"Dusun Krajan RT 02",Perempuan,3.51E+15,3506220102140088,Kediri,14/02/2012,DEWI SARTIKA,3105 420177,Pare
        """.trimIndent()

        val rows = SchoolCsvHelper.parseStudentsCsv(csv)
        assertEquals(2, rows.size)

        val first = rows[0]
        assertEquals("ABIMANYU SATRIA PAMUNGKAS", first.studentName)
        assertEquals("X-4", first.className)
        assertEquals("SMA X", first.jenjang)
        assertEquals("L", first.gender)
        assertEquals("3508220907180002", first.nik)
        assertEquals("3506220301180009", first.noKk)
        assertEquals("108346824", first.nisn)
        assertEquals("108346824", first.nis)
        assertEquals("KEDIRI", first.birthPlace)
        assertEquals("05-07-2010", first.birthDate)
        assertEquals("ARI SUSMIATI", first.motherName)
        assertEquals("ARI SUSMIATI", first.parentName)
        assertEquals("Krenceng, Kepung, Kab. Kediri", first.address)
        assertEquals("Kepung", first.district)
        assertTrue(first.warnings.isEmpty())

        val second = rows[1]
        assertEquals("SITI NURHALIZA", second.studentName)
        assertEquals("P", second.gender)
        assertEquals("3.51E+15", second.nik)
        assertEquals("3105420177", second.nisn)
        assertEquals("14-02-2012", second.birthDate)
        assertEquals("Pare", second.district)
        assertTrue(second.warnings.isNotEmpty())
    }

    @Test
    fun `parseStudentsCsv parses full attached CSV file cleanly when present`() {
        val candidatePaths = listOf(
            File("public/assets/aistudio/database_siswa_2026_139993aa.csv"),
            File("../public/assets/aistudio/database_siswa_2026_139993aa.csv")
        )
        val csvFile = candidatePaths.firstOrNull { it.exists() } ?: return
        val rows = SchoolCsvHelper.parseStudentsCsv(csvFile.readText(Charsets.UTF_8))
        assertTrue("Expected >300 students parsed from attached CSV, got ${rows.size}", rows.size >= 340)
        val withDistrict = rows.count { it.district.isNotBlank() }
        assertTrue("Expected district column parsed cleanly", withDistrict > 300)
        assertNotNull(rows.firstOrNull { it.motherName.isNotBlank() })
    }
}
