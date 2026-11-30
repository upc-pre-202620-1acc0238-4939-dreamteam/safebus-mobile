package com.dreamteam.safebus.fleet.ui

import android.content.ActivityNotFoundException
import android.content.ContextWrapper
import android.content.Intent
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createComposeRule
import com.dreamteam.safebus.shared.ui.*
import com.dreamteam.safebus.shared.domain.*
import com.dreamteam.safebus.fleet.domain.*
import com.dreamteam.safebus.trip.domain.Position
import java.time.Instant
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class FleetScreensTest {
    @get:Rule val compose = createComposeRule()
    @androidx.compose.runtime.Composable private fun TestProvisionScreen(state: ScreenState<FleetState>, save: (FleetChange) -> Unit, clear: () -> Unit) {
        val entries = listOf(1L, 2L, 3L, 4L, 8L).map { CatalogEntry(it, "Resource $it", true) }
        ProvisionScreen(state, save, clear, ScreenState(FleetCatalog(entries, entries, entries)))
    }
    private fun select(field: String, id: String) {
        compose.onNodeWithTag("provision:$field").performScrollTo().performClick()
        compose.onNodeWithTag("provision:$field:option:$id").performScrollTo().performClick()
    }
    private fun fillAssignment() {
        listOf("driver" to "4", "bus" to "1", "route" to "1").forEach { (field, value) ->
            select(field, value)
            compose.onNodeWithTag("assignmentNext").performScrollTo().performClick()
        }
        chooseTime("start", 8)
        chooseTime("end", 18)
        compose.onNodeWithTag("assignmentNext").performScrollTo().performClick()
    }
    private fun chooseTime(field: String, hour: Int) {
        compose.onNodeWithTag("provision:$field").performScrollTo().performClick()
        compose.onNodeWithTag("dateConfirm").performClick()
        compose.onNodeWithContentDescription("$hour hours").performClick()
        compose.onNodeWithContentDescription("Select minutes").performClick()
        compose.onNodeWithContentDescription("0 minutes").performClick()
        compose.onNodeWithTag("timeConfirm").performClick()
    }
    @Test fun missingOrReversedDatesShowFeedbackWithoutSubmitting() {
        var writes = 0
        compose.setContent { CoreTheme { TestProvisionScreen(ScreenState(FleetState()), { writes++ }, {}) } }
        listOf("driver", "bus", "route").forEach { field ->
            select(field, "1")
            compose.onNodeWithTag("assignmentNext").performScrollTo().performClick()
        }
        compose.onNodeWithTag("assignmentNext").performScrollTo().performClick()
        compose.onNodeWithTag("assignmentDateError").assertExists()
        assertEquals(0, writes)
        chooseTime("start", 18)
        chooseTime("end", 8)
        compose.onNodeWithTag("assignmentNext").performScrollTo().performClick()
        compose.onNodeWithTag("assignmentDateError").assertExists()
        compose.onNodeWithTag("saveProvision").assertDoesNotExist()
        assertEquals(0, writes)
    }
    @Test fun assignmentSaveShowsProgressThenVisibleReceiptAndPreventsDuplicateSubmit() {
        val state = mutableStateOf(ScreenState(FleetState()))
        var writes = 0
        compose.setContent { CoreTheme { TestProvisionScreen(state.value, { writes++; state.value = ScreenState(FleetState(), busy = true) }, {}) } }
        fillAssignment()
        compose.onNodeWithTag("saveProvision").performScrollTo().performClick()
        compose.onNodeWithTag("provisionFeedback").assertIsDisplayed()
        compose.onNodeWithText("Saving to server").assertIsDisplayed()
        compose.runOnIdle { state.value = ScreenState(FleetState(receipt = ProvisionReceipt(42), saveResult = DomainResult.Success(ProvisionReceipt(42)))) }
        compose.onNodeWithTag("provisionSavedId").assertIsDisplayed().assertTextEquals("Record confirmed. Identifier: 42")
        compose.onNodeWithTag("acknowledgeProvision").performClick()
        compose.onNodeWithTag("saveProvision").performScrollTo().assertIsNotEnabled()
        assertEquals(1, writes)
    }
    @Test fun unstartedSaveShowsFeedbackInsteadOfWaitingIndefinitely() {
        val state = ScreenState(FleetState())
        compose.setContent { CoreTheme { TestProvisionScreen(state, {}, {}) } }
        fillAssignment()
        compose.onNodeWithTag("saveProvision").performScrollTo().performClick()
        compose.onNodeWithTag("provisionSaveError").assertIsDisplayed().assertTextContains("could not start", substring = true)
        compose.onNodeWithTag("provisionSavedId").assertDoesNotExist()
        assertNull(state.value.receipt)
        compose.onNodeWithTag("acknowledgeProvision").performClick()
        compose.onNodeWithTag("saveProvision").performScrollTo().assertIsEnabled()
    }
    @Test fun assignmentRejectionRemainsVisibleAfterRefreshWithoutPersistingInvalidData() {
        val state = mutableStateOf(ScreenState(FleetState()))
        compose.setContent { CoreTheme { TestProvisionScreen(state.value, {
            val failure = Failure.fromStatus(409, "ASSIGNMENT_OVERLAP")
            state.value = ScreenState(FleetState(saveResult = DomainResult.Error(failure)), failure = failure)
        }, {}) } }
        fillAssignment()
        compose.onNodeWithTag("saveProvision").performScrollTo().performClick()
        compose.onNodeWithTag("provisionSaveError").assertIsDisplayed().assertTextContains("overlapping", substring = true)
        compose.runOnIdle { state.value = state.value.copy(failure = null) }
        compose.onNodeWithTag("provisionSaveError").assertIsDisplayed()
        compose.onNodeWithTag("provisionSavedId").assertDoesNotExist()
        assertNull(state.value.value.receipt)
        assertNull(state.value.value.savedChange)
        compose.onNodeWithTag("acknowledgeProvision").performClick()
        compose.onNodeWithTag("assignmentBack").performScrollTo().performClick()
        compose.onNodeWithTag("provision:start").assertTextContains("8:00", substring = true)
    }
    @Test fun searchMatchesDriverAndRouteAndFiltersStaleLocations() {
        val bus = locatedBus().copy(route = "Lima Centro", driver = "Ana Perez", locationStatus = "STALE")
        compose.setContent { CoreTheme { FleetScreen(ScreenState(FleetState(FleetOverview(listOf(bus), Instant.EPOCH))), {}) } }
        compose.onNodeWithTag("fleetSearch").performTextInput("Ana")
        compose.onNodeWithText("ABC-123").assertExists()
        compose.onNodeWithTag("fleetSearch").performTextReplacement("Centro")
        compose.onNodeWithText("ABC-123").assertExists()
        compose.onNodeWithTag("fleetFilter:${com.dreamteam.safebus.R.string.ui_current}").performClick()
        compose.onNodeWithText("ABC-123").assertDoesNotExist()
        compose.onNodeWithTag("fleetFilter:${com.dreamteam.safebus.R.string.ui_stale}").performClick()
        compose.onNodeWithText("ABC-123").assertExists()
        compose.onNodeWithTag("fleetMap:true").performClick()
        compose.onNodeWithTag("fleetMapFallback").assertExists()
    }
    @Test fun assignmentWizardRequiresReviewBeforePersistingAndRetainsBackValues() {
        var saved: FleetChange? = null
        compose.setContent { CoreTheme { TestProvisionScreen(ScreenState(FleetState()), { saved = it }, {}) } }
        listOf("driver" to "1", "bus" to "2", "route" to "3").forEach { (field, value) ->
            select(field, value)
            compose.onNodeWithTag("assignmentNext").performScrollTo().performClick()
        }
        chooseTime("start", 8)
        chooseTime("end", 18)
        compose.onNodeWithTag("assignmentNext").performScrollTo().performClick()
        assertNull(saved)
        compose.onNodeWithTag("assignmentBack").performScrollTo().performClick()
        compose.onNodeWithTag("provision:start").assertTextContains("8:00", substring = true)
        compose.onNodeWithTag("assignmentNext").performScrollTo().performClick()
        compose.onNodeWithTag("saveProvision").performScrollTo().performClick()
        val assignment = saved as FleetChange.Assignment
        assertEquals(2L, assignment.busId)
        val zone = java.time.ZoneId.systemDefault()
        assertEquals(8, assignment.startsAt.atZone(zone).hour)
        assertEquals(18, assignment.endsAt.atZone(zone).hour)
        assertEquals(0, assignment.startsAt.atZone(zone).minute)
        assertEquals(java.time.LocalDate.now(), assignment.startsAt.atZone(zone).toLocalDate())
    }
    @Test fun mapActionPreservesCoordinatesAndViewIntent() {
        val bus = locatedBus()
        var opened: Intent? = null
        compose.setContent {
            val base = LocalContext.current
            val context = object : ContextWrapper(base) {
                override fun startActivity(intent: Intent) { opened = intent }
            }
            CompositionLocalProvider(LocalContext provides context) {
                CoreTheme { FleetScreen(ScreenState(FleetState(FleetOverview(listOf(bus), Instant.EPOCH))), {}) }
            }
        }
        compose.onNodeWithTag("fleetMap:true").performClick()
        compose.onNodeWithTag("map:1").performScrollTo().performClick()
        assertEquals(Intent.ACTION_VIEW, opened?.action)
        assertEquals("geo:-12.0464,-77.0428?q=-12.0464,-77.0428", opened?.data.toString())
    }
    @Test fun missingMapAppShowsFeedbackAndKeepsFleetData() {
        val bus = locatedBus()
        val state = ScreenState(FleetState(FleetOverview(listOf(bus), Instant.EPOCH)))
        compose.setContent {
            val base = LocalContext.current
            val context = object : ContextWrapper(base) {
                override fun startActivity(intent: Intent) { throw ActivityNotFoundException() }
            }
            CompositionLocalProvider(LocalContext provides context) {
                CoreTheme { FleetScreen(state, {}) }
            }
        }
        compose.onNodeWithTag("fleetMap:true").performClick()
        compose.onNodeWithTag("map:1").performScrollTo().performClick()
        compose.onNodeWithTag("mapUnavailable").assertExists()
        compose.onNodeWithText("ABC-123").assertExists()
        assertEquals(listOf(bus), state.value.overview?.buses)
    }
    private fun locatedBus() = FleetBus(1, "ABC-123", true, null, null, null, null, "AVAILABLE",
        Position(-12.0464, -77.0428, 5.0, Instant.EPOCH), "UNAVAILABLE", "NOT_INITIALIZED", null, null, 0, 0)
    @Test fun fleetUsesIndependentPluralsForPassengersEmergenciesAndReviews() {
        val bus = mutableStateOf(FleetBus(1, "ABC-123", true, 1, null, null, null, "UNAVAILABLE", null, "AVAILABLE", null, 1, null, 1, 2))
        compose.setContent { CoreTheme { FleetScreen(ScreenState(FleetState(FleetOverview(listOf(bus.value), Instant.EPOCH))), {}) } }
        compose.onNodeWithTag("busDetails:1").performScrollTo().performClick()
        compose.onNodeWithText("Capacity: 1 passenger").assertExists()
        compose.onNodeWithText("Occupancy: 1 passenger").assertExists()
        compose.onNodeWithText("1 emergency · 2 pending reviews").assertExists()
        compose.runOnIdle { bus.value = bus.value.copy(capacity = 40, count = 0, emergencyCount = 2, pendingGroups = 1) }
        compose.onNodeWithText("Capacity: 40 passengers").assertExists()
        compose.onNodeWithText("Occupancy: 0 passengers").assertExists()
        compose.onNodeWithText("2 emergencies · 1 pending review").assertExists()
    }
    @Test fun invalidAssignmentShowsFeedbackAndDoesNotSubmit() {
        var writes = 0
        compose.setContent { CoreTheme { TestProvisionScreen(ScreenState(FleetState()), { writes++ }, {}) } }
        compose.onNodeWithTag("assignmentNext").performScrollTo().performClick()
        compose.onNodeWithTag("coreError").assertExists()
        assertEquals(0, writes)
    }
    @Test fun unavailableLocationHasNoMapActionAndFleetCanBeSearched() {
        val bus = FleetBus(1, "ABC-123", true, null, null, null, null, "UNAVAILABLE", null, "UNAVAILABLE", "NOT_INITIALIZED", null, null, 0, 0)
        compose.setContent { CoreTheme { FleetScreen(ScreenState(FleetState(FleetOverview(listOf(bus), Instant.EPOCH))), {}) } }
        compose.onNodeWithText("ABC-123").assertExists()
        compose.onNodeWithTag("map:1").assertDoesNotExist()
        compose.onNodeWithTag("fleetSearch").performTextInput("OTHER")
        compose.onNodeWithText("ABC-123").assertDoesNotExist()
    }
}
