package com.example

import com.example.data.csv.SchoolCsvHelper
import com.example.data.model.PortalRole
import com.example.data.model.SchoolRegistration
import com.example.data.model.SchoolTenant
import com.example.data.model.TeacherProfile
import com.example.data.pocketbase.PocketBaseClient
import com.example.data.repository.MultiTenantRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {
    @Test
    fun `resolveProfileRole upgrades school admin even if stale role was teacher`() {
        val role = PocketBaseClient.resolveProfileRole(
            rawRole = "teacher",
            className = "Admin Sekolah",
            hasOwnedSchool = false,
            linkedStudentId = ""
        )
        assertEquals(PortalRole.SCHOOL_ADMIN, role)
    }

    @Test
    fun `resolveProfileRole respects superadmin and owned school`() {
        assertEquals(
            PortalRole.SUPERADMIN,
            PocketBaseClient.resolveProfileRole(
                rawRole = "superadmin",
                className = "Superadmin",
                hasOwnedSchool = false,
                linkedStudentId = ""
            )
        )
        assertEquals(
            PortalRole.SCHOOL_ADMIN,
            PocketBaseClient.resolveProfileRole(
                rawRole = "teacher",
                className = "Kelas 5A",
                hasOwnedSchool = true,
                linkedStudentId = ""
            )
        )
    }

    @Test
    fun `resolveProfileRole preserves parent and teacher roles`() {
        assertEquals(
            PortalRole.PARENT,
            PocketBaseClient.resolveProfileRole(
                rawRole = "parent",
                className = "Admin Sekolah",
                hasOwnedSchool = false,
                linkedStudentId = "std_01"
            )
        )
        assertEquals(
            PortalRole.TEACHER,
            PocketBaseClient.resolveProfileRole(
                rawRole = "",
                className = "Kelas 5A",
                hasOwnedSchool = false,
                linkedStudentId = ""
            )
        )
    }

    @Test
    fun `resolveAuthoritativeRole fails closed instead of defaulting to teacher`() {
        // Superadmin alias not in app_superadmins -> NEVER falls back to teacher or school_admin
        assertNull(
            PocketBaseClient.resolveAuthoritativeRole(
                isSuperadminMember = false,
                isSuperadminAlias = true,
                authRecordRole = PortalRole.SUPERADMIN,
                profileRawRole = "teacher",
                profileClassName = "Admin Sekolah",
                hasProfile = true,
                hasOwnedSchool = true,
                linkedStudentId = null,
                hasChildStudent = false
            )
        )

        // Legacy account with blank profile role & no ownership -> null (rejected)
        assertNull(
            PocketBaseClient.resolveAuthoritativeRole(
                isSuperadminMember = false,
                isSuperadminAlias = false,
                authRecordRole = null,
                profileRawRole = "",
                profileClassName = "Kelas 5A",
                hasProfile = true,
                hasOwnedSchool = false,
                linkedStudentId = null,
                hasChildStudent = false
            )
        )

        // Orphaned account with no profile, no school, no student -> null (rejected)
        assertNull(
            PocketBaseClient.resolveAuthoritativeRole(
                isSuperadminMember = false,
                isSuperadminAlias = false,
                authRecordRole = PortalRole.TEACHER,
                profileRawRole = null,
                profileClassName = null,
                hasProfile = false,
                hasOwnedSchool = false,
                linkedStudentId = null,
                hasChildStudent = false
            )
        )
    }

    @Test
    fun `resolveAuthoritativeRole uses server portalRole lock to prevent role swap`() {
        // School admin stays SCHOOL_ADMIN even if teacher_profiles.role was stale "teacher"
        assertEquals(
            PortalRole.SCHOOL_ADMIN,
            PocketBaseClient.resolveAuthoritativeRole(
                isSuperadminMember = false,
                isSuperadminAlias = false,
                authRecordRole = PortalRole.SCHOOL_ADMIN,
                profileRawRole = "teacher",
                profileClassName = "Kelas 5A",
                hasProfile = true,
                hasOwnedSchool = false,
                linkedStudentId = null,
                hasChildStudent = false
            )
        )

        // Parent stays PARENT
        assertEquals(
            PortalRole.PARENT,
            PocketBaseClient.resolveAuthoritativeRole(
                isSuperadminMember = false,
                isSuperadminAlias = false,
                authRecordRole = PortalRole.PARENT,
                profileRawRole = "teacher",
                profileClassName = "Kelas 5A",
                hasProfile = true,
                hasOwnedSchool = false,
                linkedStudentId = "std_9",
                hasChildStudent = true
            )
        )

        // Verified teacher resolves to TEACHER
        assertEquals(
            PortalRole.TEACHER,
            PocketBaseClient.resolveAuthoritativeRole(
                isSuperadminMember = false,
                isSuperadminAlias = false,
                authRecordRole = PortalRole.TEACHER,
                profileRawRole = "teacher",
                profileClassName = "Kelas 5A",
                hasProfile = true,
                hasOwnedSchool = false,
                linkedStudentId = null,
                hasChildStudent = false
            )
        )
    }

    @Test
    fun `extractTeacherShortSlug strips Indonesian honorifics and academic degrees`() {
        assertEquals(
            "ratna" to "wijaya",
            MultiTenantRepository.extractTeacherShortSlug("Ibu Ratna Wijaya, S.Pd.")
        )
        assertEquals(
            "yusuf" to null,
            MultiTenantRepository.extractTeacherShortSlug("H. M. Yusuf, M.Pd.I")
        )
        assertEquals(
            "budi" to "santoso",
            MultiTenantRepository.extractTeacherShortSlug("Bapak Drs. Budi Santoso S.Pd")
        )
    }

    @Test
    fun `buildTeacherCandidateEmails prioritizes guru_nama_1 through 9 and skips taken`() {
        val candidates = MultiTenantRepository.buildTeacherCandidateEmails(
            displayName = "Ibu Ratna Wijaya, S.Pd.",
            existingEmails = setOf(
                "guru.ratna.1@portalsekolah.id",
                "guru.ratna.2"
            )
        )
        assertEquals("guru.ratna.3@portalsekolah.id", candidates.first())
        assertTrue(candidates.contains("guru.ratna.9@portalsekolah.id"))

        val allOneToNineTaken = (1..9).map { "guru.ratna.$it@portalsekolah.id" }.toSet()
        val fallbackCandidates = MultiTenantRepository.buildTeacherCandidateEmails(
            displayName = "Ibu Ratna Wijaya, S.Pd.",
            existingEmails = allOneToNineTaken
        )
        assertEquals("guru.ratna.wijaya.1@portalsekolah.id", fallbackCandidates.first())
    }

    @Test
    fun `readable teacher password and short handle display helpers work properly`() {
        val pw = MultiTenantRepository.generateReadableTeacherPassword()
        assertEquals(8, pw.length)
        assertTrue(pw.startsWith("Guru"))
        assertTrue(pw.drop(4).all { it.isDigit() })

        assertEquals(
            "guru.ratna.1@portalsekolah.id",
            MultiTenantRepository.normalizeTeacherEmailInput("Guru.Ratna.1")
        )
        assertEquals(
            "guru.ratna.1",
            SchoolCsvHelper.formatDisplayLoginHandle("guru.ratna.1@portalsekolah.id")
        )
        assertEquals(
            "ratna@sekolah.sch.id",
            SchoolCsvHelper.formatDisplayLoginHandle("ratna@sekolah.sch.id")
        )
    }

    @Test
    fun `resolveSchoolAdminInfo matches owner profile and registration fallbacks`() {
        val school = SchoolTenant(
            id = "sch_1",
            ownerId = "usr_admin_1",
            schoolCode = "SDN-01",
            name = "SDN 01 Harapan"
        )
        val teacherProfile = TeacherProfile(
            id = "prof_t1",
            userId = "usr_t1",
            schoolId = "sch_1",
            role = "teacher",
            displayName = "Ibu Sari",
            email = "guru.sari.1@portalsekolah.id"
        )
        val reg = SchoolRegistration(
            id = "reg_1",
            approvedSchoolId = "sch_1",
            approvedUserId = "usr_admin_1",
            schoolCode = "SDN-01",
            adminName = "Pak Ahmad",
            adminEmail = "admin@sdn01.sch.id",
            adminPhone = "081234567890"
        )

        // When no admin profile exists yet, falls back to school.ownerId + registration info
        val resolvedFallback = MultiTenantRepository.resolveSchoolAdminInfo(
            school = school,
            profiles = listOf(teacherProfile),
            registrations = listOf(reg)
        )
        assertNull(resolvedFallback.profile)
        assertEquals("usr_admin_1", resolvedFallback.userId)
        assertEquals("Pak Ahmad", resolvedFallback.displayName)
        assertEquals("admin@sdn01.sch.id", resolvedFallback.email)
        assertEquals("081234567890", resolvedFallback.phone)

        // When owner profile exists, prioritizes profile details
        val adminProfile = TeacherProfile(
            id = "prof_a1",
            userId = "usr_admin_1",
            schoolId = "sch_1",
            role = "school_admin",
            displayName = "Kepala SDN 01",
            email = "kepala@sdn01.sch.id",
            phone = "081999888777",
            mustChangePassword = true
        )
        val resolvedProfile = MultiTenantRepository.resolveSchoolAdminInfo(
            school = school,
            profiles = listOf(teacherProfile, adminProfile),
            registrations = listOf(reg)
        )
        assertEquals("prof_a1", resolvedProfile.profile?.id)
        assertEquals("Kepala SDN 01", resolvedProfile.displayName)
        assertEquals("kepala@sdn01.sch.id", resolvedProfile.email)
        assertEquals(true, resolvedProfile.mustChangePassword)
    }

    @Test
    fun `validateCustomResetPasswordOrNull enforces minimum 8 chars when non-empty`() {
        assertNull(MultiTenantRepository.validateCustomResetPasswordOrNull(""))
        assertNull(MultiTenantRepository.validateCustomResetPasswordOrNull("   "))
        assertEquals("Sekolah123", MultiTenantRepository.validateCustomResetPasswordOrNull("  Sekolah123 "))
        assertThrows(IllegalArgumentException::class.java) {
            MultiTenantRepository.validateCustomResetPasswordOrNull("1234567")
        }
    }
}

