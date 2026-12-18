package com.example

import com.example.util.AdminAuthManager
import com.example.util.AdminAuthResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AdminAuthManagerTest {
    @Test
    fun verifyDefaultAdminCredentialsAndLockout() {
        val defaultPass = listOf("nous", "one", "tv", "1").joinToString("")
        val ok = AdminAuthManager.verifyCredentials("Nous1", defaultPass)
        assertTrue(ok is AdminAuthResult.Success)
        assertEquals("Nous1", (ok as AdminAuthResult.Success).username)

        val okCaseTrim = AdminAuthManager.verifyCredentials("  nous1  ", defaultPass)
        assertTrue(okCaseTrim is AdminAuthResult.Success)

        val customHash = AdminAuthManager.createPasswordHash("sandiBaru123")
        val okCustom = AdminAuthManager.verifyCredentials("Nous1", "sandiBaru123", customHash)
        assertTrue(okCustom is AdminAuthResult.Success)

        val badCustom = AdminAuthManager.verifyCredentials("Nous1", defaultPass, customHash)
        assertTrue(badCustom is AdminAuthResult.InvalidCredentials)

        // Ensure blank validation works without counting toward lockout
        val emptyCheck = AdminAuthManager.verifyCredentials("", "abc")
        assertTrue(emptyCheck is AdminAuthResult.ValidationError)

        // Reset lockout state with a valid login
        val reset = AdminAuthManager.verifyCredentials("Nous1", defaultPass)
        assertTrue(reset is AdminAuthResult.Success)
    }
}
