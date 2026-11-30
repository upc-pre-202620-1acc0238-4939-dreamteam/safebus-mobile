package com.dreamteam.safebus.fleet.ui

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createComposeRule
import com.dreamteam.safebus.R
import com.dreamteam.safebus.fleet.domain.*
import com.dreamteam.safebus.shared.domain.*
import com.dreamteam.safebus.shared.ui.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class CatalogFieldTest {
    @get:Rule val compose = createComposeRule()

    @Test fun showsNamesAndIdsWithoutEditableIdentifierAndDisablesInactiveResources() {
        val value = mutableStateOf<String?>(null)
        compose.setContent { CoreTheme {
            CatalogField(R.string.core_driver_id, value.value, listOf(CatalogEntry(4, "Mateo", true), CatalogEntry(9, "Mateo", false)),
                { value.value = it }, "driver", true)
        } }
        compose.onNode(hasSetTextAction()).assertDoesNotExist()
        compose.onNodeWithTag("driver").performClick()
        compose.onNodeWithText("Mateo · ID 4").assertExists()
        compose.onNodeWithTag("driver:option:9").assertIsNotEnabled().performClick()
        assertNull(value.value)
        compose.onNodeWithTag("driver:option:4").performClick()
        assertEquals("4", value.value)
        compose.onNodeWithTag("driver").assertTextContains("Mateo · ID 4")
    }

    @Test fun emptyListExplainsMissingResourcesWithoutAcceptingManualIds() {
        var writes = 0
        compose.setContent { CoreTheme { CatalogField(R.string.core_bus_id, null, emptyList(), { writes++ }, "bus", true) } }
        compose.onNodeWithTag("bus").performClick()
        compose.onNodeWithTag("bus:empty").assertExists().assertIsNotEnabled()
        compose.onNode(hasSetTextAction()).assertDoesNotExist()
        assertEquals(0, writes)
    }

    @Test fun catalogFailureShowsRetryAndCannotSubmitAnAssignment() {
        var writes = 0
        var retries = 0
        compose.setContent { CoreTheme {
            ProvisionScreen(ScreenState(FleetState()), { writes++ }, {}, ScreenState(null, failure = Failure(FailureKind.NETWORK)), { retries++ })
        } }
        compose.onNodeWithTag("catalogError").assertExists()
        compose.onNodeWithTag("provision:driver").performScrollTo().assertIsNotEnabled()
        compose.onNodeWithTag("assignmentNext").performScrollTo().performClick()
        compose.onNodeWithTag("saveProvision").assertDoesNotExist()
        assertEquals(0, writes)
        val before = retries
        compose.onNodeWithTag("catalogRefresh").performScrollTo().performClick()
        assertEquals(before + 1, retries)
    }

    @Test fun capacityUsesSelectedBusIdAndRevalidationRejectsRemovedResources() {
        val catalog = mutableStateOf<FleetCatalog?>(FleetCatalog(emptyList(), listOf(CatalogEntry(8, "ABC-123", true)), emptyList()))
        var saved: FleetChange? = null
        compose.setContent { CoreTheme { ProvisionScreen(ScreenState(FleetState()), { saved = it }, {}, ScreenState(catalog.value)) } }
        compose.onNode(hasText("Register capacity") and hasClickAction()).performScrollTo().performClick()
        compose.onNodeWithTag("provision:bus").performScrollTo().performClick()
        compose.onNodeWithTag("provision:bus:option:8").performClick()
        compose.onNodeWithTag("provision:capacity").performScrollTo().performTextInput("40")
        compose.onNodeWithTag("provision:reference").performScrollTo().performTextInput("TEST")
        compose.runOnIdle { catalog.value = FleetCatalog(emptyList(), emptyList(), emptyList()) }
        compose.onNodeWithTag("saveProvision").performScrollTo().performClick()
        compose.onNodeWithTag("coreError").assertExists()
        assertNull(saved)
        compose.runOnIdle { catalog.value = FleetCatalog(emptyList(), listOf(CatalogEntry(8, "ABC-123", true)), emptyList()) }
        compose.onNodeWithTag("saveProvision").performScrollTo().performClick()
        assertEquals(FleetChange.Capacity(8, 40, "TEST"), saved)
    }
}
