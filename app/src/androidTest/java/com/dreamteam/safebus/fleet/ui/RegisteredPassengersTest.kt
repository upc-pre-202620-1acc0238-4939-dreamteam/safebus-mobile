package com.dreamteam.safebus.fleet.ui

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createComposeRule
import com.dreamteam.safebus.fleet.domain.*
import com.dreamteam.safebus.shared.ui.*
import java.time.Instant
import org.junit.Rule
import org.junit.Test

class RegisteredPassengersTest {
    @get:Rule val compose = createComposeRule()
    @Test fun displaysRemoteCountsWithoutAnyCounterControlsAndDoesNotInventZero() {
        val bus = mutableStateOf(FleetBus(23, "AHF-706", true, 30, 7, "Route", "Carlos", "CURRENT", null, 0, 0))
        compose.setContent { CoreTheme { FleetScreen(ScreenState(FleetState(FleetOverview(listOf(bus.value), Instant.now()))), {}) } }
        compose.onNodeWithTag("passengerCount:23").assertTextEquals("Registered passenger count unavailable")
        compose.runOnIdle { bus.value = bus.value.copy(registeredPassengerCount = 0) }
        compose.onNodeWithTag("passengerCount:23").assertTextEquals("0 passengers with active journeys")
        compose.runOnIdle { bus.value = bus.value.copy(registeredPassengerCount = 1) }
        compose.onNodeWithTag("passengerCount:23").assertTextEquals("1 passenger with an active journey")
        compose.runOnIdle { bus.value = bus.value.copy(registeredPassengerCount = 4) }
        compose.onNodeWithTag("passengerCount:23").assertTextEquals("4 passengers with active journeys")
        compose.onNodeWithTag("countEntry").assertDoesNotExist()
        compose.onNodeWithTag("openCounter").assertDoesNotExist()
    }
}
