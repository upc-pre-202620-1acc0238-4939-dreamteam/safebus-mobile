package com.dreamteam.safebus.fleet.ui

import com.dreamteam.safebus.fleet.domain.DriverProfile
import com.dreamteam.safebus.fleet.domain.DriverProfileRepository
import com.dreamteam.safebus.shared.ui.TaskViewModel
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers

class DriverProfileViewModel(private val repository: DriverProfileRepository, dispatcher: CoroutineDispatcher = Dispatchers.Main.immediate) :
    TaskViewModel<DriverProfile?>(null, dispatcher) {
    fun refresh() {
        if (state.value.busy) return
        update(null)
        execute { repository.load() }
    }
}
