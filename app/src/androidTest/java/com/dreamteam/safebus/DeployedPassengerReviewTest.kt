package com.dreamteam.safebus

import android.graphics.Bitmap
import android.os.Bundle
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import com.dreamteam.safebus.fleet.domain.FleetChange
import com.dreamteam.safebus.iam.data.HttpAuthService
import com.dreamteam.safebus.iam.domain.Role
import com.dreamteam.safebus.shared.data.*
import com.dreamteam.safebus.shared.domain.*
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.io.File
import java.time.Instant
import java.util.UUID

class DeployedPassengerReviewTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()
    private fun <T> value(result: DomainResult<T>): T = when (result) {
        is DomainResult.Success -> result.value
        is DomainResult.Error -> throw AssertionError("Railway failure: ${result.failure.kind}/${result.failure.code}")
    }
    private fun click(tag: String) {
        compose.waitUntil(30_000) {
            compose.onAllNodes(hasTestTag(tag) and isEnabled()).fetchSemanticsNodes(atLeastOneRootRequired = false).isNotEmpty()
        }
        compose.onNodeWithTag(tag).performClick()
    }
    private fun report(message: String) {
        InstrumentationRegistry.getInstrumentation().sendStatus(2, Bundle().apply { putString("stream", "\n$message\n") })
    }
    private fun capture(name: String) {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        File(context.getExternalFilesDir(null), "qa-passengers-$name.png").outputStream().use {
            compose.onRoot().captureToImage().asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it)
        }
    }
    private fun visibleCount(account: AccountScope, busId: Long, count: Int) {
        compose.waitUntil(30_000) {
            account.fleetModel.state.value.value.overview?.buses?.singleOrNull { it.id == busId }?.registeredPassengerCount == count
        }
        assertNull(account.fleetModel.state.value.failure)
        compose.onNodeWithTag("passengerCount:$busId").performScrollTo().assertTextContains("$count ", substring = true)
        report("QA bus=$busId automatic fleet count=$count")
    }
    private fun freshReview(account: AccountScope) {
        val previous = account.safetyModel.state.value.value.queue?.updatedAt
        click("nav:REVIEWS")
        compose.waitUntil(30_000) {
            val state = account.safetyModel.state.value
            state.value.queue != null && (previous == null || state.value.queue.updatedAt.isAfter(previous))
        }
        assertNull(account.safetyModel.state.value.failure)
    }
    @Test fun railwayJourneysRefreshFleetAndOnlyFourthPassengerEntersReview() {
        assumeTrue("Requires an explicitly authorized Railway run and a manually signed-in supervisor",
            InstrumentationRegistry.getArguments().getString("deployedPassengerReview") == "true")
        val application = compose.activity.application as SafeBusApplication
        assertEquals("https://safebus-api-production-cb4d.up.railway.app", application.endpoint.trimEnd('/'))
        compose.waitUntil(30_000) { application.container.value?.account != null }
        val supervisor = requireNotNull(application.container.value?.account)
        assertEquals(Role.SUPERVISOR, supervisor.session.role)
        val initial = runBlocking { value(supervisor.fleet.overview()) }
        assertTrue("Read-only deployment check requires an existing company bus", initial.buses.isNotEmpty())
        assertTrue("Railway does not return registeredPassengerCount; stop before creating QA data",
            initial.buses.all { it.registeredPassengerCount != null })
        report("Railway runtime exposes registeredPassengerCount on ${initial.buses.size} company buses")
        val suffix = UUID.randomUUID().toString().take(8)
        val plate = "QA-P-$suffix"
        val password = UUID.randomUUID().toString()
        val bus = runBlocking { value(supervisor.fleet.save(FleetChange.Bus(plate))) }
        val driver = runBlocking { value(supervisor.fleet.save(FleetChange.Driver("QA passengers $suffix", "qa-p-$suffix", password))) }
        val route = runBlocking { value(supervisor.fleet.save(FleetChange.Route("QA passengers $suffix", "QA start", "QA finish"))) }
        val assignment = runBlocking { value(supervisor.fleet.save(FleetChange.Assignment(driver.id, bus.id, route.id,
            Instant.now().minusSeconds(60), Instant.now().plusSeconds(3600)))) }
        val conductor = BackendIntegrationTest.Client(application.endpoint)
        runBlocking { value(conductor.auth.signIn("qa-p-$suffix", password)) }
        val shift = runBlocking { value(conductor.trip.activate(assignment.id, requireNotNull(driver.credential))) }
        report("QA created bus=${bus.id} plate=$plate driver=${driver.id} route=${route.id} shift=${shift.id}")
        val journeys = mutableListOf<Pair<ApiClient, Long>>()
        var originalFailure: Throwable? = null
        try {
            click("nav:FLEET")
            compose.onNodeWithTag("fleetSearch").performTextReplacement(plate)
            visibleCount(supervisor, bus.id, 0)
            val bitmap = Bitmap.createBitmap(16, 16, Bitmap.Config.ARGB_8888).apply { eraseColor(android.graphics.Color.BLUE) }
            val output = ByteArrayOutputStream()
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, output)
            bitmap.recycle()
            val image = output.toByteArray()
            val requestIds = mutableListOf<String>()
            repeat(4) { index ->
                var token: String? = null
                val passenger = ApiClient(application.endpoint, false, { token }, {}, HttpEngine { request ->
                    val response = UrlConnectionEngine().execute(request)
                    if (response.status !in 200..299) report("QA HTTP ${request.method} ${java.net.URI(request.url).path}: ${response.status}, code=${runCatching { response.json().optString("code") }.getOrDefault("unavailable")}")
                    response
                })
                val dni = kotlin.random.Random.nextInt(10_000_000, 99_999_999).toString()
                val registration = multipart(mapOf("dni" to dni, "password" to password, "termsAccepted" to "true", "termsVersion" to "2026-10"), "facePhoto", image, "image/png")
                runBlocking {
                    value(passenger.call("POST", "/api/v1/passengers", registration.bytes, registration.contentType, authenticated = false) {})
                    token = value(HttpAuthService(passenger).signIn(dni, password)).accessToken
                }
                val journey = runBlocking { value(passenger.call("POST", "/api/v1/journeys", jsonBody("busQrCode" to bus.credential), "application/json") { it.json().getLong("journeyId") }) }
                journeys.add(passenger to journey)
                visibleCount(supervisor, bus.id, index + 1)
                if (index == 3) capture("count-four")
                val requestId = UUID.randomUUID().toString()
                requestIds.add(requestId)
                val form = multipart(mapOf("id" to requestId, "journeyId" to journey.toString(), "message" to "QA automated validation $suffix - no real emergency", "activatedAt" to Instant.now().toString()), "photo", image, "image/png")
                val response = runBlocking { value(passenger.call("POST", "/api/v1/passenger-requests", form.bytes, form.contentType) { it.json() }) }
                assertEquals(index + 1, response.getInt("contributorCount"))
                assertEquals(if (index == 3) "AWAITING_APPROVAL" else "COLLECTING", response.getString("groupStatus"))
                freshReview(supervisor)
                val group = supervisor.safetyModel.state.value.value.queue!!.groups.singleOrNull { it.busId == bus.id }
                if (index < 3) {
                    assertNull("A group must not appear before four passengers", group)
                    compose.onNodeWithText(compose.activity.getString(R.string.core_bus_reference, bus.id)).assertDoesNotExist()
                    assertTrue(runBlocking { value(supervisor.safety.queue()) }.groups.none { it.busId == bus.id })
                    report("QA report=${index + 1}: COLLECTING, no review item")
                    click("nav:FLEET")
                    compose.onNodeWithTag("fleetSearch").performTextReplacement(plate)
                } else {
                    val ready = requireNotNull(group)
                    assertEquals(4, ready.contributors)
                    assertEquals(requestIds.toSet(), ready.requests.map { it.id }.toSet())
                    compose.onNodeWithTag("reviewGroup:${ready.id}").performScrollTo().performClick()
                    compose.onNodeWithTag("approve:${ready.id}").performScrollTo().assertIsDisplayed()
                    capture("review-four")
                    report("QA report=4: AWAITING_APPROVAL, visible review group=${ready.id}, contributors=4")
                }
            }
            click("nav:FLEET")
            compose.onNodeWithTag("fleetSearch").performTextReplacement(plate)
            journeys.forEachIndexed { index, (client, journeyId) ->
                runBlocking { value(client.call("POST", "/api/v1/journeys/$journeyId/end", jsonBody("reason" to "MANUAL"), "application/json") {}) }
                visibleCount(supervisor, bus.id, 3 - index)
            }
        } catch (failure: Throwable) {
            originalFailure = failure
            report("QA primary failure: ${failure.message}")
            throw failure
        } finally {
            val cleanupFailures = mutableListOf<String>()
            runBlocking {
                journeys.forEach { (client, id) ->
                    if (client.call("POST", "/api/v1/journeys/$id/end", jsonBody("reason" to "MANUAL"), "application/json") {} is DomainResult.Error) cleanupFailures.add("journey=$id")
                }
                when (val result = supervisor.safety.queue()) {
                    is DomainResult.Error -> cleanupFailures.add("review queue")
                    is DomainResult.Success -> result.value.groups.filter { it.busId == bus.id }.forEach {
                        if (supervisor.safety.decline(it.id, "QA validation completed; no real emergency", "Automated test completed") is DomainResult.Error) cleanupFailures.add("group=${it.id}")
                    }
                }
                if (conductor.trip.close(shift) is DomainResult.Error) cleanupFailures.add("shift=${shift.id}")
                value(conductor.auth.signOut())
            }
            report("QA cleanup: ${if (cleanupFailures.isEmpty()) "journeys ended, test review declined, test shift closed" else cleanupFailures.joinToString()}")
            if (cleanupFailures.isNotEmpty()) {
                val cleanupError = AssertionError("QA cleanup requires attention: $cleanupFailures")
                if (originalFailure != null) originalFailure.addSuppressed(cleanupError) else throw cleanupError
            }
        }
        click("nav:FLEET")
        compose.onNodeWithTag("fleetSearch").performTextReplacement(plate)
        compose.waitUntil(30_000) { supervisor.fleetModel.state.value.value.overview?.buses?.singleOrNull { it.id == bus.id }?.driverActive == false }
        visibleCount(supervisor, bus.id, 0)
        assertEquals(supervisor, application.container.value?.account)
        report("Railway passenger count and four-report threshold verified; supervisor session preserved")
    }
}
