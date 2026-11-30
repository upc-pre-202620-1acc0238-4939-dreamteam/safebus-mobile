package com.dreamteam.safebus

import androidx.test.platform.app.InstrumentationRegistry
import com.dreamteam.safebus.fleet.domain.FleetChange
import com.dreamteam.safebus.shared.data.*
import com.dreamteam.safebus.shared.domain.*
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.time.Instant
import java.util.UUID

class RemainingBackendIntegrationTest {
    private fun <T> value(result: DomainResult<T>): T = when (result) {
        is DomainResult.Success -> result.value
        is DomainResult.Error -> throw AssertionError("Backend failure: ${result.failure.kind}/${result.failure.code}")
    }
    @Test fun staffShiftAndPublicContactRemainConnected() = runBlocking {
        assumeTrue(InstrumentationRegistry.getArguments().getString("backend") == "true")
        val endpoint = "http://10.0.2.2:8080"
        val supervisor = BackendIntegrationTest.Client(endpoint)
        value(supervisor.auth.signIn("sup-001", "Safebus2024!"))
        val suffix = UUID.randomUUID().toString().take(8)
        val bus = value(supervisor.fleet.save(FleetChange.Bus("COUNT-$suffix")))
        val driver = value(supervisor.fleet.save(FleetChange.Driver("Counter driver", "counter-$suffix", "Integration2026!")))
        val route = value(supervisor.fleet.save(FleetChange.Route("Counter route", "A", "B")))
        val assignment = value(supervisor.fleet.save(FleetChange.Assignment(driver.id, bus.id, route.id, Instant.now().minusSeconds(60), Instant.now().plusSeconds(3600))))
        val conductor = BackendIntegrationTest.Client(endpoint)
        value(conductor.auth.signIn("counter-$suffix", "Integration2026!"))
        val shift = value(conductor.trip.activate(assignment.id, requireNotNull(driver.credential)))
        value(conductor.trip.close(shift))

        val public = HttpServiceContact(supervisor.api)
        assertTrue(value(public.health()))
        val contact = ContactSubmission(UUID.randomUUID().toString(), "Test company", "Test contact", "$suffix@example.com", true)
        val contactStore = BackendIntegrationTest.MemoryStore()
        val contacts = DurableContactRepository(public, contactStore, endpoint)
        val receipt = value(contacts.submit(contact)).receipt!!
        assertEquals(receipt, value(public.contact(contact)))
        assertNull(value(contacts.restore()).pending)
        assertTrue(public.contact(contact.copy(consent = false)) is DomainResult.Error)
        assertEquals(receipt, value(contacts.restore()).receipt)
        value(contacts.clear()); assertTrue(contactStore.data.isEmpty())
        value(conductor.auth.signOut()); value(supervisor.auth.signOut())
    }
}
