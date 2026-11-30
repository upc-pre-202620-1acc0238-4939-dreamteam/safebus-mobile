package com.dreamteam.safebus

import com.dreamteam.safebus.iam.domain.*
import com.dreamteam.safebus.trip.domain.ActiveShift
import com.dreamteam.safebus.shared.data.*
import com.dreamteam.safebus.shared.domain.*
import androidx.test.platform.app.InstrumentationRegistry
import java.time.Instant
import org.junit.Assert.*
import org.junit.Test
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout

class AccountScopeTest {
    @Test fun driverNamesBelongToTheirSessionAndAreNeverPersisted() = runBlocking {
        val store = BackendIntegrationTest.MemoryStore()
        val engine = HttpEngine { request ->
            assertEquals("https://example.com/api/v1/drivers/me", request.url)
            when (request.token) {
                "first" -> ApiResponse(200, """{"fullName":"Mateo"}""".toByteArray())
                "second" -> ApiResponse(200, """{"fullName":"Ana"}""".toByteArray())
                else -> ApiResponse(404, "{}".toByteArray())
            }
        }
        for ((token, name) in listOf("first" to "Mateo", "second" to "Ana", "missing" to null)) {
            val session = Session("45", Role.DRIVER, token, Instant.now().plusSeconds(100), 1)
            val account = withContext(Dispatchers.Main) {
                AccountScope(session, "https://example.com", false, store, engine, { token }, {}).also {
                    assertNull(it.driverProfileModel.state.value.value)
                    it.driverProfileModel.refresh()
                }
            }
            try {
                val state = withTimeout(5000) { account.driverProfileModel.state.first { !it.busy } }
                assertEquals(name, state.value?.fullName)
                if (name == null) assertEquals(FailureKind.NOT_FOUND, state.failure?.kind)
                else assertNull(state.failure)
                assertTrue(store.data.isEmpty())
            } finally { withContext(Dispatchers.Main) { account.dispose() } }
        }
    }

    @Test fun disconnectingAccountStopsTrackingAndKeepsPrivateStateIsolated() {
        val store = object : SecureStore {
            val data = mutableMapOf<String, ByteArray>()
            override fun read(key: String) = data[key]
            override fun write(key: String, value: ByteArray) { data[key] = value }
            override fun remove(key: String) { data.remove(key) }
        }
        val session = Session("1", Role.DRIVER, "private", Instant.now().plusSeconds(100), 1)
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            val account = AccountScope(session, "https://example.com", false, store, HttpEngine { error("No implicit requests") }, { "private" }, {})
            account.setShift(ActiveShift(1, 1, 1, Instant.now()))
            assertNotNull(account.tracker)
            assertThrows(IllegalArgumentException::class.java) { account.countingModel(1) }
            assertThrows(IllegalArgumentException::class.java) { account.counterModel(1, 1, 1) }
            assertThrows(IllegalArgumentException::class.java) {
                AccountScope(session.copy(role = Role.PASSENGER, companyId = null), "https://example.com", false, store, HttpEngine { error("No implicit requests") }, { "private" }, {})
            }
            account.dispose()
            assertNull(account.tracker)
            assertEquals(TrackingStatus.STOPPED, account.tracking.value.status)
            assertTrue(store.data.isEmpty())
        }
    }
}
