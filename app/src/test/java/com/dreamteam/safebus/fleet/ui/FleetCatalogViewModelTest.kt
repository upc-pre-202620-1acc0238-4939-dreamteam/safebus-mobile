package com.dreamteam.safebus.fleet.ui

import com.dreamteam.safebus.fleet.domain.*
import com.dreamteam.safebus.shared.domain.*
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.*
import org.junit.Test

class FleetCatalogViewModelTest {
    @Test fun failedRefreshRemovesStaleChoicesAndRetryLoadsNewResources() {
        val initial = FleetCatalog(listOf(CatalogEntry(4, "Mateo", true)), emptyList(), emptyList())
        var result: DomainResult<FleetCatalog> = DomainResult.Success(initial)
        val model = FleetCatalogViewModel(object : FleetCatalogRepository {
            override suspend fun load() = result
        }, Dispatchers.Unconfined)
        model.refresh()
        assertEquals(initial, model.state.value.value)
        result = DomainResult.Error(Failure(FailureKind.NETWORK))
        model.refresh()
        assertNull(model.state.value.value)
        assertEquals(FailureKind.NETWORK, model.state.value.failure?.kind)
        assertFalse(model.state.value.busy)
        val updated = initial.copy(drivers = initial.drivers + CatalogEntry(5, "Ana", true))
        result = DomainResult.Success(updated)
        model.refresh()
        assertNull(model.state.value.failure)
        assertEquals(2, model.state.value.value?.drivers?.size)
    }
}
