package com.dreamteam.safebus

import android.os.Bundle
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import com.dreamteam.safebus.iam.domain.Role
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test

class DeployedFleetStatusTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()
    @Test fun railwayFleetShowsShiftAndEmergencyStateAndRefreshesAutomatically() {
        assumeTrue(InstrumentationRegistry.getArguments().getString("deployedFleetStatus") == "true")
        val app = compose.activity.application as SafeBusApplication
        assertEquals("https://safebus-api-production-cb4d.up.railway.app", app.endpoint.trimEnd('/'))
        compose.waitUntil(20000) { app.container.value?.account != null }
        val account = requireNotNull(app.container.value?.account)
        assertEquals(Role.SUPERVISOR, account.session.role)
        compose.onNodeWithTag("nav:FLEET").performClick()
        compose.waitUntil(20000) { account.fleetModel.state.value.value.overview != null }
        assertNull(account.fleetModel.state.value.failure)
        val first = requireNotNull(account.fleetModel.state.value.value.overview)
        val bus = first.buses.first { it.id == 23L }
        compose.onNodeWithTag("driverStatus:23").performScrollTo().assertExists()
        compose.onNodeWithTag("emergencyStatus:23").performScrollTo().assertExists()
        compose.onNodeWithTag("busDetails:23").performScrollTo().performClick()
        compose.onNodeWithTag("sources:23").assertDoesNotExist()
        compose.waitUntil(20000) {
            account.fleetModel.state.value.value.overview?.updatedAt?.isAfter(first.updatedAt) == true
        }
        assertNull(account.fleetModel.state.value.failure)
        InstrumentationRegistry.getInstrumentation().sendStatus(2, Bundle().apply {
            putString("stream", "Railway bus 23: activeDriver=${bus.driverActive}, openEmergencies=${bus.emergencyCount}; automatic refresh verified")
        })
    }
}
