package com.dreamteam.safebus.shared.ui

import androidx.compose.material3.Text
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createComposeRule
import com.dreamteam.safebus.R
import com.dreamteam.safebus.shared.domain.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class BackgroundLoadingTest {
    @get:Rule val compose = createComposeRule()
    @Test fun silentRefreshKeepsContentInPlaceAndDoesNotHideErrorsOrManualLoading() {
        val state = mutableStateOf(ScreenState("confirmed"))
        compose.setContent { CoreTheme {
            CorePage(R.string.core_fleet, state.value.busy, state.value.failure, refresh = {}, showLoading = state.value.showLoading) {
                Text(state.value.value, Modifier.testTag("confirmedContent"))
            }
        } }
        val originalY = compose.onNodeWithTag("confirmedContent").fetchSemanticsNode().positionInRoot.y
        compose.runOnIdle { state.value = state.value.copy(busy = true, backgroundRefresh = true) }
        compose.onNodeWithTag("coreLoading").assertDoesNotExist()
        compose.onNodeWithTag("coreRefresh").assertIsNotEnabled()
        assertEquals(originalY, compose.onNodeWithTag("confirmedContent").fetchSemanticsNode().positionInRoot.y)
        compose.runOnIdle { state.value = ScreenState("confirmed", failure = Failure(FailureKind.NETWORK)) }
        compose.onNodeWithTag("coreError").assertExists()
        compose.onNodeWithTag("confirmedContent").assertTextEquals("confirmed")
        compose.onNodeWithTag("coreLoading").assertDoesNotExist()
        compose.runOnIdle { state.value = ScreenState("confirmed", busy = true) }
        compose.onNodeWithTag("coreLoading").assertExists()
        compose.onNodeWithTag("coreError").assertDoesNotExist()
        assertTrue(compose.onNodeWithTag("confirmedContent").fetchSemanticsNode().positionInRoot.y > originalY)
    }
}
