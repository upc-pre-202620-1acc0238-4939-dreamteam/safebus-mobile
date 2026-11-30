package com.dreamteam.safebus.safetycase.ui

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createComposeRule
import com.dreamteam.safebus.safetycase.domain.*
import com.dreamteam.safebus.shared.domain.*
import com.dreamteam.safebus.shared.ui.*
import java.time.Instant
import org.junit.Rule
import org.junit.Test

class SafetyBackgroundRefreshTest {
    @get:Rule val compose = createComposeRule()
    @Test fun alertsEmergenciesAndReviewsKeepBackgroundProgressHiddenAndErrorsVisible() {
        val alert = Emergency("00000000-0000-0000-0000-000000000001", "ACTIVE", "CRITICAL", 1, Instant.EPOCH)
        val data = SafetyState(driverAlerts = listOf(alert), queue = ReviewQueue(listOf(alert), listOf(ReviewGroup(1, "QA-1", 1, 4, emptyList())), Instant.EPOCH), loaded = true)
        val state = mutableStateOf(ScreenState(data))
        val tab = mutableStateOf(SafetyTab.DRIVER_ALERTS)
        compose.setContent { CoreTheme { SafetyListScreen(state.value, tab.value, {}, {}, {}) } }
        for (mode in SafetyTab.entries) {
            compose.runOnIdle { tab.value = mode; state.value = ScreenState(data, busy = true, backgroundRefresh = true) }
            compose.onNodeWithTag("coreLoading").assertDoesNotExist()
            compose.onNodeWithText("Bus 1").assertExists()
            compose.runOnIdle { state.value = ScreenState(data, failure = Failure(FailureKind.NETWORK)) }
            compose.onNodeWithTag("coreError").assertExists()
            compose.onNodeWithTag("coreLoading").assertDoesNotExist()
            compose.onNodeWithText("Bus 1").assertExists()
            compose.runOnIdle { state.value = ScreenState(data, busy = true) }
            compose.onNodeWithTag("coreLoading").assertExists()
        }
    }
}
