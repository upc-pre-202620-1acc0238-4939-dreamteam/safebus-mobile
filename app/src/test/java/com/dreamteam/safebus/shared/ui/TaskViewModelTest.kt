package com.dreamteam.safebus.shared.ui

import com.dreamteam.safebus.shared.domain.*
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Test

class TaskViewModelTest {
    private class Model : TaskViewModel<List<String>>(emptyList(), Dispatchers.Unconfined) {
        fun refresh(action: suspend (List<String>) -> DomainResult<List<String>>) = execute(true, action)
        fun perform(action: suspend (List<String>) -> DomainResult<List<String>>) = execute(action)
    }
    @Test fun backgroundRefreshKeepsConfirmedDataWithoutLoadingAndReportsFailures() = runBlocking {
        val model = Model()
        model.perform { DomainResult.Success(listOf("confirmed")) }
        val response = CompletableDeferred<DomainResult<List<String>>>()
        model.refresh { response.await() }
        assertTrue(model.state.value.busy)
        assertTrue(model.state.value.backgroundRefresh)
        assertFalse(model.state.value.showLoading)
        assertEquals(listOf("confirmed"), model.state.value.value)
        model.refresh { fail("Duplicate background request"); DomainResult.Success(emptyList()) }
        response.complete(DomainResult.Error(Failure(FailureKind.NETWORK)))
        assertFalse(model.state.value.busy)
        assertFalse(model.state.value.backgroundRefresh)
        assertFalse(model.state.value.showLoading)
        assertEquals(FailureKind.NETWORK, model.state.value.failure?.kind)
        assertEquals(listOf("confirmed"), model.state.value.value)
        val retry = CompletableDeferred<DomainResult<List<String>>>()
        model.perform { retry.await() }
        assertTrue(model.state.value.showLoading)
        retry.complete(DomainResult.Success(listOf("updated")))
        assertFalse(model.state.value.showLoading)
        assertNull(model.state.value.failure)
        assertEquals(listOf("updated"), model.state.value.value)
    }
    @Test fun failureRemovesLoadingAndPreservesOnlyAcknowledgedData() {
        val model = Model()
        model.perform { DomainResult.Success(listOf("acknowledged")) }
        for (kind in FailureKind.entries) {
            model.perform { DomainResult.Error(Failure(kind)) }
            assertFalse(model.state.value.busy)
            assertEquals(kind, model.state.value.failure?.kind)
            assertEquals(listOf("acknowledged"), model.state.value.value)
        }
    }
    @Test fun ignoresDuplicateActionsWhileInFlightAndClearsErrorOnRetry() = runBlocking {
        val model = Model()
        val response = CompletableDeferred<DomainResult<List<String>>>()
        model.perform { response.await() }
        assertTrue(model.state.value.busy)
        model.perform { fail("Duplicate request"); DomainResult.Success(emptyList()) }
        response.complete(DomainResult.Error(Failure(FailureKind.NETWORK)))
        assertEquals(FailureKind.NETWORK, model.state.value.failure?.kind)
        assertTrue(model.state.value.value.isEmpty())
        model.perform { DomainResult.Success(listOf("retry")) }
        assertNull(model.state.value.failure)
        assertEquals(listOf("retry"), model.state.value.value)
    }
}
