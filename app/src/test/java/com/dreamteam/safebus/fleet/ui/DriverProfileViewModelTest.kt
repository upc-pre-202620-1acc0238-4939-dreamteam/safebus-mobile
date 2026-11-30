package com.dreamteam.safebus.fleet.ui

import com.dreamteam.safebus.fleet.domain.*
import com.dreamteam.safebus.shared.domain.*
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.*
import org.junit.Test

class DriverProfileViewModelTest {
    @Test fun loadingErrorAndRetryNeverRetainStaleNames() {
        var reply = CompletableDeferred<DomainResult<DriverProfile>>()
        var requests = 0
        val model = DriverProfileViewModel(DriverProfileRepository { requests++; reply.await() }, Dispatchers.Unconfined)
        model.refresh()
        assertTrue(model.state.value.busy)
        assertNull(model.state.value.value)
        model.refresh()
        assertEquals(1, requests)
        reply.complete(DomainResult.Success(DriverProfile("Mateo Pérez")))
        assertEquals("Mateo Pérez", model.state.value.value?.fullName)
        for (kind in listOf(FailureKind.NETWORK, FailureKind.NOT_FOUND, FailureKind.UNAUTHORIZED, FailureKind.INVALID_RESPONSE)) {
            reply = CompletableDeferred()
            model.refresh()
            assertNull(model.state.value.value)
            reply.complete(DomainResult.Error(Failure(kind)))
            assertNull(model.state.value.value)
            assertFalse(model.state.value.busy)
            assertEquals(kind, model.state.value.failure?.kind)
        }
        reply = CompletableDeferred()
        model.refresh()
        reply.complete(DomainResult.Success(DriverProfile("Mateo Pérez")))
        assertNull(model.state.value.failure)
        assertEquals("Mateo Pérez", model.state.value.value?.fullName)
    }

    @Test fun aNewAccountStartsWithoutThePreviousDriversName() {
        val first = DriverProfileViewModel(DriverProfileRepository { DomainResult.Success(DriverProfile("Mateo")) }, Dispatchers.Unconfined)
        first.refresh()
        val second = DriverProfileViewModel(DriverProfileRepository { DomainResult.Success(DriverProfile("Ana")) }, Dispatchers.Unconfined)
        assertNull(second.state.value.value)
        second.refresh()
        assertEquals("Ana", second.state.value.value?.fullName)
        assertEquals("Mateo", first.state.value.value?.fullName)
    }
}
