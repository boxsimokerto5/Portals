package com.example

import com.example.data.model.PortalRole
import com.example.data.pocketbase.PocketBaseClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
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
}
