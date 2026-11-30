package com.dreamteam.safebus.fleet.ui

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createComposeRule
import com.dreamteam.safebus.fleet.domain.*
import com.dreamteam.safebus.shared.domain.*
import com.dreamteam.safebus.shared.ui.*
import java.time.Instant
import org.junit.Rule
import org.junit.Test

class FleetLiveStatusTest {
    @get:Rule val compose = createComposeRule()
    @Test fun shiftAndEmergencyUpdatesAreIndependentAndCounterIsAbsent() {
        val bus = FleetBus(23, "AHF-706", true, 30, null, null, null, "UNAVAILABLE", null, 0, 0)
        val state = mutableStateOf(ScreenState(FleetState(FleetOverview(listOf(bus), Instant.EPOCH))))
        compose.setContent { CoreTheme { FleetScreen(state.value, {}) } }
        compose.onNodeWithTag("driverStatus:23").assertTextEquals("No active driver shift")
        compose.onNodeWithTag("emergencyStatus:23").assertTextEquals("No active emergencies")
        compose.runOnIdle { state.value = ScreenState(FleetState(FleetOverview(listOf(bus.copy(shiftId = 7, driver = "Carlos", emergencyCount = 2)), Instant.now()))) }
        compose.onNodeWithTag("driverStatus:23").assertTextEquals("Driver on active shift")
        compose.onNodeWithTag("emergencyStatus:23").assertTextEquals("2 active emergencies")
        compose.onNodeWithTag("busDetails:23").performScrollTo().performClick()
        compose.onNodeWithTag("sources:23").assertDoesNotExist()
        compose.onNodeWithText("Occupancy", substring = true).assertDoesNotExist()
        compose.runOnIdle { state.value = ScreenState(FleetState(FleetOverview(listOf(bus.copy(emergencyCount = 1)), Instant.now()))) }
        compose.onNodeWithTag("driverStatus:23").assertTextEquals("No active driver shift")
        compose.onNodeWithTag("emergencyStatus:23").assertTextEquals("1 active emergency")
        compose.runOnIdle { state.value = ScreenState(FleetState(), failure = Failure(FailureKind.NETWORK)) }
        compose.onNodeWithTag("coreError").assertExists()
        compose.onNodeWithTag("driverStatus:23").assertDoesNotExist()
        compose.onNodeWithTag("emergencyStatus:23").assertDoesNotExist()
    }
}
