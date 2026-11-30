package com.dreamteam.safebus.fleet.ui

import com.dreamteam.safebus.fleet.domain.*
import com.dreamteam.safebus.shared.ui.TaskViewModel
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers

class FleetCatalogViewModel(private val repository: FleetCatalogRepository, dispatcher: CoroutineDispatcher = Dispatchers.Main.immediate) :
    TaskViewModel<FleetCatalog?>(null, dispatcher) {
    fun refresh() {
        if (state.value.busy) return
        update(null)
        execute { repository.load() }
    }
}
