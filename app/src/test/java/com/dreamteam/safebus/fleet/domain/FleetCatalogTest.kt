package com.dreamteam.safebus.fleet.domain

import org.junit.Assert.*
import org.junit.Test

class FleetCatalogTest {
    @Test fun rejectsAmbiguousIdentifiersAndKeepsDistinctResourcesWithMatchingNames() {
        val first = CatalogEntry(1, "Mateo", true)
        val second = CatalogEntry(2, "Mateo", false)
        assertEquals(listOf(first, second), FleetCatalog(listOf(first, second), emptyList(), emptyList()).drivers)
        assertThrows(IllegalArgumentException::class.java) { FleetCatalog(listOf(first, first), emptyList(), emptyList()) }
        assertThrows(IllegalArgumentException::class.java) { CatalogEntry(0, "Bus", true) }
        assertThrows(IllegalArgumentException::class.java) { CatalogEntry(1, " ", true) }
        assertTrue(FleetCatalog(emptyList(), emptyList(), emptyList()).buses.isEmpty())
    }
}
