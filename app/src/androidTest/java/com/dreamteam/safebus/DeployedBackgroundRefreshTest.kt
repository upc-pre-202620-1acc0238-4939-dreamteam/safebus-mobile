package com.dreamteam.safebus

import android.os.Bundle
import android.os.SystemClock
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import com.dreamteam.safebus.iam.domain.Role
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test

class DeployedBackgroundRefreshTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()
    @Test fun railwayPollingKeepsLoadedSupervisorScreensFreeOfLoadingBars() {
        assumeTrue("Requires a manually signed-in supervisor and an explicit read-only Railway run",
            InstrumentationRegistry.getArguments().getString("deployedBackgroundRefresh") == "true")
        val application = compose.activity.application as SafeBusApplication
        assertEquals("https://safebus-api-production-cb4d.up.railway.app", application.endpoint.trimEnd('/'))
        compose.waitUntil(30_000) { application.container.value?.account != null }
        val account = requireNotNull(application.container.value?.account)
        assertEquals(Role.SUPERVISOR, account.session.role)
        for (tab in listOf("FLEET", "EMERGENCIES", "REVIEWS", "ASSIGNMENTS")) {
            compose.waitUntil(20_000) { compose.onAllNodesWithTag("nav:$tab").fetchSemanticsNodes(atLeastOneRootRequired = false).isNotEmpty() }
            compose.onNodeWithTag("nav:$tab").performClick()
            compose.waitForIdle()
            val fleet = tab in setOf("FLEET", "ASSIGNMENTS")
            compose.waitUntil(30_000) {
                val loaded = if (fleet) account.fleetModel.state.value.let { !it.busy && it.value.overview != null }
                else account.safetyModel.state.value.let { !it.busy && it.value.queue != null }
                loaded && compose.onAllNodesWithTag("coreLoading").fetchSemanticsNodes().isEmpty()
            }
            var updatedAt = if (fleet) account.fleetModel.state.value.value.overview!!.updatedAt else account.safetyModel.state.value.value.queue!!.updatedAt
            var updates = 0
            val began = SystemClock.elapsedRealtime()
            compose.waitUntil(30_000) {
                val state = if (fleet) account.fleetModel.state.value else account.safetyModel.state.value
                assertNull(state.failure)
                if (state.busy) assertTrue("Automatic request must remain in the background on $tab", state.backgroundRefresh)
                assertFalse(state.showLoading)
                compose.onNodeWithTag("coreLoading").assertDoesNotExist()
                val current = if (fleet) account.fleetModel.state.value.value.overview!!.updatedAt else account.safetyModel.state.value.value.queue!!.updatedAt
                if (current.isAfter(updatedAt)) { updatedAt = current; updates++ }
                updates >= 2 && SystemClock.elapsedRealtime() - began >= 10_000
            }
            InstrumentationRegistry.getInstrumentation().sendStatus(2, Bundle().apply {
                putString("stream", "\nRailway $tab: $updates automatic updates; no loading bar\n")
            })
        }
        compose.onNodeWithTag("nav:FLEET").performClick()
    }
}
