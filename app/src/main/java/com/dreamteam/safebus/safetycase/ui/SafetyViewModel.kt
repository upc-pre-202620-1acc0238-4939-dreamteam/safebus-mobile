package com.dreamteam.safebus.safetycase.ui

import com.dreamteam.safebus.safetycase.domain.*
import com.dreamteam.safebus.shared.domain.*
import com.dreamteam.safebus.shared.ui.TaskViewModel
import kotlinx.coroutines.*

data class SafetyState(val driverAlerts: List<Emergency> = emptyList(),
    val queue: ReviewQueue? = null, val evidence: Photo? = null,
    val decisionSaved: Boolean = false, val loaded: Boolean = false)

class SafetyViewModel(private val repository: SafetyRepository, dispatcher: CoroutineDispatcher = Dispatchers.Main.immediate) : TaskViewModel<SafetyState>(SafetyState(), dispatcher) {
    fun alerts() = loadAlerts(false)
    fun alertsInBackground() = loadAlerts(state.value.value.loaded)
    private fun loadAlerts(background: Boolean) = execute(background) { old -> repository.driverAlerts().map { old.copy(driverAlerts = it, loaded = true) } }
    fun review() = loadReview(false)
    fun reviewInBackground() = loadReview(state.value.value.queue != null)
    private fun loadReview(background: Boolean) = execute(background) { old -> repository.queue().map { old.copy(queue = it, loaded = true) } }
    fun evidence(id: String) = execute { old ->
        update(old.copy(evidence = null))
        repository.evidence(id).map { old.copy(evidence = it) }
    }
    fun clearEvidence() { update(state.value.value.copy(evidence = null)) }
    fun approve(id: Long) = decision { repository.approve(id) }
    fun decline(id: Long, reason: String, response: String) = decision { repository.decline(id, reason, response) }
    fun attend(id: String) = decision { repository.attend(id) }
    fun close(id: String, outcome: String, response: String) = decision { repository.close(id, outcome, response) }
    private fun decision(action: suspend () -> DomainResult<Unit>) = execute { old ->
        update(old.copy(decisionSaved = false))
        when (val result = action()) {
            is DomainResult.Error -> result
            is DomainResult.Success -> {
                update(old.copy(decisionSaved = true))
                repository.queue().map { old.copy(queue = it, decisionSaved = true) }
            }
        }
    }
}

class PanicViewModel(private val repository: SafetyRepository, dispatcher: CoroutineDispatcher = Dispatchers.Main.immediate) : TaskViewModel<Receipt?>(null, dispatcher) {
    fun panic(shiftId: Long?) = execute { if (shiftId == null) invalid("SHIFT_REQUIRED") else repository.panic(shiftId) }
}
