package com.example

import com.example.auth.validateOwnPasswordChange
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class ChangePasswordValidationTest {

    @Test
    fun `validateOwnPasswordChange rejects empty, short, identical, and mismatched inputs`() {
        assertNotNull(validateOwnPasswordChange("", "NewPass123", "NewPass123"))
        assertNotNull(validateOwnPasswordChange("OldPass123", "short", "short"))
        assertNotNull(validateOwnPasswordChange("SamePass123", "SamePass123", "SamePass123"))
        assertNotNull(validateOwnPasswordChange("OldPass123", "NewPass123", "Different123"))
    }

    @Test
    fun `validateOwnPasswordChange accepts valid 8+ char distinct password with matching confirmation`() {
        assertNull(validateOwnPasswordChange("OldPass123", "NewStrongPass1", "NewStrongPass1"))
    }
}
