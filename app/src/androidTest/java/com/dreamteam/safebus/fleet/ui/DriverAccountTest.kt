package com.dreamteam.safebus.fleet.ui

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createComposeRule
import com.dreamteam.safebus.fleet.domain.DriverProfile
import com.dreamteam.safebus.iam.domain.Role
import com.dreamteam.safebus.shared.domain.*
import com.dreamteam.safebus.shared.ui.*
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class DriverAccountTest {
    @get:Rule val compose = createComposeRule()

    @Test fun displaysRegisteredNameInsteadOfAccountIdAndAllowsRetryAfterFailures() {
        val profile = mutableStateOf(ScreenState<DriverProfile?>(null, busy = true))
        var retries = 0
        compose.setContent { CoreTheme {
            AccountScreen(Role.DRIVER, "45", sync = ScreenState(0), retry = {}, signOut = {}, language = "en", onLanguage = {},
                profile = profile.value, retryProfile = { retries++ })
        } }
        compose.onNodeWithTag("driverProfileLoading").assertExists()
        compose.onNodeWithText("Account 45").assertDoesNotExist()
        compose.runOnIdle { profile.value = ScreenState(DriverProfile("Mateo Pérez")) }
        compose.onNodeWithTag("driverProfileName").assertTextEquals("Mateo Pérez")
        compose.onNodeWithText("Account 45").assertDoesNotExist()
        for (kind in listOf(FailureKind.NETWORK, FailureKind.NOT_FOUND, FailureKind.UNAUTHORIZED, FailureKind.INVALID_RESPONSE)) {
            compose.runOnIdle { profile.value = ScreenState(null, failure = Failure(kind)) }
            compose.onNodeWithTag("driverProfileUnavailable").assertExists()
            compose.onNodeWithTag("coreError").assertExists()
            compose.onNodeWithTag("driverProfileName").assertDoesNotExist()
            compose.onNodeWithText("Account 45").assertDoesNotExist()
            compose.onNodeWithTag("retryDriverProfile").performClick()
        }
        assertEquals(4, retries)
        compose.runOnIdle { profile.value = ScreenState(DriverProfile("Ana Torres")) }
        compose.onNodeWithTag("driverProfileName").assertTextEquals("Ana Torres")
        compose.onNodeWithText("Mateo Pérez").assertDoesNotExist()
        compose.onNodeWithTag("coreError").assertDoesNotExist()
    }

    @Test fun supervisorRetainsExistingAccountPresentation() {
        compose.setContent { CoreTheme {
            AccountScreen(Role.SUPERVISOR, "45", sync = ScreenState(0), retry = {}, signOut = {}, language = "en", onLanguage = {})
        } }
        compose.onNodeWithText("Account 45").assertExists()
        compose.onNodeWithTag("driverProfileName").assertDoesNotExist()
        compose.onNodeWithTag("retryDriverProfile").assertDoesNotExist()
    }
}
