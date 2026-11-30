package com.dreamteam.safebus.fleet.ui

import com.dreamteam.safebus.fleet.domain.*
import com.dreamteam.safebus.shared.domain.*
import com.dreamteam.safebus.shared.ui.TaskViewModel
import kotlinx.coroutines.*

data class FleetState(val overview: FleetOverview? = null, val receipt: ProvisionReceipt? = null, val savedChange: FleetChange? = null,
    val saveResult: DomainResult<ProvisionReceipt>? = null)

class FleetViewModel(private val repository: FleetRepository, dispatcher: CoroutineDispatcher = Dispatchers.Main.immediate) : TaskViewModel<FleetState>(FleetState(), dispatcher) {
    fun refresh() = load(false)
    fun refreshInBackground() = load(state.value.value.overview != null)
    private fun load(background: Boolean) = execute(background) { old ->
        when (val result = repository.overview()) {
            is DomainResult.Success -> DomainResult.Success(old.copy(overview = result.value))
            is DomainResult.Error -> { update(old.copy(overview = null)); result }
        }
    }
    fun save(change: FleetChange) = execute { old ->
        when (val result = SaveFleetResource(repository)(change)) {
            is DomainResult.Success -> DomainResult.Success(old.copy(receipt = result.value, saveResult = result,
                savedChange = if (change is FleetChange.Driver) change.copy(password = "") else change))
            is DomainResult.Error -> { update(old.copy(saveResult = result)); result }
        }
    }
    fun clearReceipt() { update(state.value.value.copy(receipt = null, savedChange = null, saveResult = null)) }
}
