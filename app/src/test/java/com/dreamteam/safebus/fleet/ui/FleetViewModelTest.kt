package com.dreamteam.safebus.fleet.ui

import com.dreamteam.safebus.fleet.domain.*
import com.dreamteam.safebus.shared.domain.*
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import java.time.Instant
import org.junit.Assert.*
import org.junit.Test

class FleetViewModelTest {
    @Test fun automaticUpdatesAreSilentAfterInitialLoadAndManualRefreshShowsProgress() = runBlocking {
        val first = FleetOverview(listOf(FleetBus(1, "QA-1", true, 30, 7, "Route", "Driver", "CURRENT", null, 0, 0,
            registeredPassengerCount = 0)), Instant.EPOCH)
        var response = CompletableDeferred<DomainResult<FleetOverview>>()
        var writes = 0
        val model = FleetViewModel(object : FleetRepository {
            override suspend fun overview() = response.await()
            override suspend fun save(change: FleetChange): DomainResult<ProvisionReceipt> {
                writes++
                return DomainResult.Success(ProvisionReceipt(1))
            }
        }, Dispatchers.Unconfined)
        model.refreshInBackground()
        assertTrue(model.state.value.showLoading)
        response.complete(DomainResult.Success(first))
        response = CompletableDeferred()
        model.refreshInBackground()
        assertTrue(model.state.value.busy)
        assertFalse(model.state.value.showLoading)
        assertEquals(first, model.state.value.value.overview)
        val updated = first.copy(buses = listOf(first.buses.single().copy(registeredPassengerCount = 4)))
        response.complete(DomainResult.Success(updated))
        assertEquals(4, model.state.value.value.overview!!.buses.single().registeredPassengerCount)
        response = CompletableDeferred()
        model.refresh()
        assertTrue(model.state.value.showLoading)
        response.complete(DomainResult.Success(updated))
        response = CompletableDeferred()
        model.refreshInBackground()
        response.complete(DomainResult.Error(Failure(FailureKind.NETWORK)))
        assertFalse(model.state.value.showLoading)
        assertFalse(model.state.value.busy)
        assertNull(model.state.value.value.overview)
        assertEquals(FailureKind.NETWORK, model.state.value.failure?.kind)
        assertEquals(0, writes)
    }
    @Test fun updatesActiveShiftAndEmergenciesAndClearsStaleInformationOnFailure() {
        val bus = FleetBus(23, "AHF-706", true, 30, 7, "Route", "Carlos", "CURRENT", null, 1, 0)
        var result: DomainResult<FleetOverview> = DomainResult.Success(FleetOverview(listOf(bus), Instant.EPOCH))
        var writes = 0
        val model = FleetViewModel(object : FleetRepository {
            override suspend fun overview() = result
            override suspend fun save(change: FleetChange): DomainResult<ProvisionReceipt> { writes++; return DomainResult.Success(ProvisionReceipt(1)) }
        }, Dispatchers.Unconfined)
        model.refresh()
        assertTrue(model.state.value.value.overview!!.buses.single().driverActive)
        result = DomainResult.Success(FleetOverview(listOf(bus.copy(shiftId = null, emergencyCount = 0)), Instant.now()))
        model.refresh()
        assertFalse(model.state.value.value.overview!!.buses.single().driverActive)
        assertEquals(0, model.state.value.value.overview!!.buses.single().emergencyCount)
        result = DomainResult.Error(Failure(FailureKind.NETWORK))
        model.refresh()
        assertNull(model.state.value.value.overview)
        assertEquals(FailureKind.NETWORK, model.state.value.failure?.kind)
        assertEquals(0, writes)
        result = DomainResult.Success(FleetOverview(listOf(bus), Instant.now()))
        model.refresh()
        assertNull(model.state.value.failure)
        assertEquals(bus, model.state.value.value.overview!!.buses.single())
    }
    @Test fun refreshDoesNotEraseSaveOutcomeBeforeUserAcknowledgesIt() {
        var writes = 0
        var reject = true
        val failure = Failure.fromStatus(409, "ASSIGNMENT_OVERLAP")
        val repository = object : FleetRepository {
            override suspend fun overview() = DomainResult.Success(FleetOverview(emptyList(), Instant.EPOCH))
            override suspend fun save(change: FleetChange): DomainResult<ProvisionReceipt> =
                if (reject) DomainResult.Error(failure) else DomainResult.Success(ProvisionReceipt(9)).also { writes++ }
        }
        val model = FleetViewModel(repository, Dispatchers.Unconfined)
        val assignment = FleetChange.Assignment(4, 1, 1, Instant.EPOCH, Instant.EPOCH.plusSeconds(60))
        model.save(assignment)
        model.refresh()
        assertEquals(DomainResult.Error(failure), model.state.value.value.saveResult)
        assertNull(model.state.value.value.receipt)
        assertNull(model.state.value.value.savedChange)
        assertEquals(0, writes)
        model.clearReceipt()
        assertNull(model.state.value.value.saveResult)
        reject = false
        model.save(assignment)
        model.refresh()
        assertEquals(DomainResult.Success(ProvisionReceipt(9)), model.state.value.value.saveResult)
        assertEquals(1, writes)
    }
    @Test fun failedCapacityAndAssignmentNeverReplaceConfirmedFleetOrReceipt() {
        val overview = FleetOverview(emptyList(), Instant.EPOCH)
        var writes = 0
        var reject = true
        val repo = object : FleetRepository {
            override suspend fun overview() = DomainResult.Success(overview)
            override suspend fun save(change: FleetChange): DomainResult<ProvisionReceipt> =
                if (reject) DomainResult.Error(Failure.fromStatus(409)) else DomainResult.Success(ProvisionReceipt(8)).also { writes++ }
        }
        val model = FleetViewModel(repo, Dispatchers.Unconfined)
        model.refresh()
        model.save(FleetChange.Capacity(1, 20, "reference"))
        assertEquals(FailureKind.CONFLICT, model.state.value.failure?.kind)
        assertEquals(overview, model.state.value.value.overview); assertNull(model.state.value.value.receipt); assertEquals(0, writes)
        model.save(FleetChange.Capacity(1, 0, "reference"))
        assertEquals(FailureKind.VALIDATION, model.state.value.failure?.kind)
        assertEquals(overview, model.state.value.value.overview); assertNull(model.state.value.value.receipt); assertEquals(0, writes)
        reject = false
        model.save(FleetChange.Driver("Name", "login", "private-password"))
        assertEquals(8L, model.state.value.value.receipt?.id)
        assertEquals("", (model.state.value.value.savedChange as FleetChange.Driver).password)
        assertEquals(1, writes)
    }
}
