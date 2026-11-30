package com.dreamteam.safebus.fleet.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class DriverProfileTest {
    @Test fun preservesRegisteredName() {
        assertEquals("Mateo Pérez", DriverProfile("Mateo Pérez").fullName)
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsBlankName() { DriverProfile("  ") }
}
