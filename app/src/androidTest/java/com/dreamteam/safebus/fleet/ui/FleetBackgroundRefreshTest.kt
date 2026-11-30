package com.dreamteam.safebus.fleet.ui

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createComposeRule
import com.dreamteam.safebus.fleet.domain.*
import com.dreamteam.safebus.shared.ui.*
import java.time.Instant
import org.junit.Rule
import org.junit.Test

class FleetBackgroundRefreshTest {
    @get:Rule val compose = createComposeRule()
    @Test fun fleetUpdatesCountsWithoutShowingTheLoadingBarForBackgroundRequests() {
        val bus = FleetBus(1, "QA-001", true, 30, 7, "Route", "Driver", "CURRENT", null, 0, 0, registeredPassengerCount = 3)
        val state = mutableStateOf(ScreenState(FleetState(FleetOverview(listOf(bus), Instant.EPOCH))))
        compose.setContent { CoreTheme { FleetScreen(state.value, {}) } }
        compose.runOnIdle { state.value = state.value.copy(busy = true, backgroundRefresh = true) }
        compose.onNodeWithTag("coreLoading").assertDoesNotExist()
        compose.onNodeWithTag("passengerCount:1").assertTextEquals("3 passengers with active journeys")
        compose.runOnIdle { state.value = ScreenState(FleetState(FleetOverview(listOf(bus.copy(registeredPassengerCount = 4)), Instant.now()))) }
        compose.onNodeWithTag("passengerCount:1").assertTextEquals("4 passengers with active journeys")
        compose.runOnIdle { state.value = state.value.copy(busy = true) }
        compose.onNodeWithTag("coreLoading").assertExists()
    }
    @Test fun backgroundFleetPollingDoesNotInsertLoadingIntoAssignmentForms() {
        val state = mutableStateOf(ScreenState(FleetState(), busy = true, backgroundRefresh = true))
        compose.setContent { CoreTheme { ProvisionScreen(state.value, {}, {}) } }
        compose.onNodeWithTag("coreLoading").assertDoesNotExist()
        compose.runOnIdle { state.value = state.value.copy(backgroundRefresh = false) }
        compose.onNodeWithTag("coreLoading").assertExists()
    }
}
