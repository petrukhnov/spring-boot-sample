package com.petrukhnov.interview.security

import java.util.UUID

class InventoryAccessPolicy {
    fun canRead(subject: UUID, owner: UUID): Boolean = subject == owner
}