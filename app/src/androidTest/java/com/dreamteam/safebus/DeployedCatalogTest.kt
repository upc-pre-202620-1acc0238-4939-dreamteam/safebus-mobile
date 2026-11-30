package com.dreamteam.safebus

import android.os.Bundle
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import com.dreamteam.safebus.fleet.domain.CatalogEntry
import com.dreamteam.safebus.iam.domain.Role
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test

class DeployedCatalogTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    private fun click(tag: String, scroll: Boolean = false) {
        compose.waitUntil(30_000) {
            compose.onAllNodes(hasTestTag(tag) and isEnabled()).fetchSemanticsNodes().isNotEmpty()
        }
        val node = compose.onNodeWithTag(tag)
        if (scroll) node.performScrollTo()
        node.performClick()
    }

    private fun select(field: String, entries: List<CatalogEntry>) {
        assertTrue("Expected existing resources for $field", entries.isNotEmpty())
        click("provision:$field", true)
        entries.forEach { entry ->
            val option = compose.onNodeWithTag("provision:$field:option:${entry.id}")
            option.assertExists().assertTextContains("${entry.name} · ID ${entry.id}")
            if (entry.enabled) option.assertIsEnabled() else option.assertIsNotEnabled()
        }
        val selected = requireNotNull(entries.firstOrNull { it.enabled })
        click("provision:$field:option:${selected.id}", true)
        compose.onNodeWithTag("provision:$field").assertTextContains("${selected.name} · ID ${selected.id}")
    }

    @Test fun deployedCompanyCatalogPopulatesAllResourceSelectorsWithoutSaving() {
        assumeTrue(InstrumentationRegistry.getArguments().getString("deployedCatalog") == "true")
        val application = compose.activity.application as SafeBusApplication
        assertEquals("https://safebus-api-production-cb4d.up.railway.app", application.endpoint.trimEnd('/'))
        click("nav:ACCOUNT")
        val account = requireNotNull(application.container.value?.account)
        assertEquals(Role.SUPERVISOR, account.session.role)
        val language = application.getSharedPreferences("presentation", 0).getString("language", "en") ?: "en"
        click("language:en", true)
        click("nav:ASSIGNMENTS")
        compose.waitUntil(30_000) {
            val state = account.catalogModel.state.value
            !state.busy && (state.value != null || state.failure != null)
        }
        assertNull(account.catalogModel.state.value.failure)
        val catalog = requireNotNull(account.catalogModel.state.value.value)
        select("driver", catalog.drivers)
        click("assignmentNext", true)
        select("bus", catalog.buses)
        click("assignmentNext", true)
        select("route", catalog.routes)
        click("assignmentNext", true)
        compose.onNodeWithTag("provision:start").assertExists()
        compose.onNodeWithTag("provision:end").assertExists()
        assertNull(account.fleetModel.state.value.value.receipt)
        compose.onNode(hasText("Register capacity") and hasClickAction()).performScrollTo().performClick()
        select("bus", catalog.buses)
        assertNull(account.fleetModel.state.value.value.receipt)
        InstrumentationRegistry.getInstrumentation().sendStatus(2, Bundle().apply {
            putString("stream", "\nRailway catalogs verified: drivers=${catalog.drivers.size}, buses=${catalog.buses.size}, routes=${catalog.routes.size}; no resources saved\n")
        })
        click("nav:ACCOUNT")
        click("language:$language", true)
        click("nav:FLEET")
    }
}
