package com.petrukhnov.interview

import com.petrukhnov.interview.security.InventoryAccessPolicy
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.util.UUID

class InventoryAccessPolicyTests {
    private val policy = InventoryAccessPolicy()
    private val owner = UUID.fromString("00000000-0000-4000-8000-000000000001")
    private val otherAccount = UUID.fromString("00000000-0000-4000-8000-000000000002")

    @Test
    fun `only owner can read resource`() {
        assertTrue(policy.canRead(owner, owner))
        assertFalse(policy.canRead(otherAccount, owner))
    }
}