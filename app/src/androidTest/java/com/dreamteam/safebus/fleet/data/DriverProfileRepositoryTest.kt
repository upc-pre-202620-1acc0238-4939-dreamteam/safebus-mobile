package com.dreamteam.safebus.fleet.data

import com.dreamteam.safebus.shared.data.*
import com.dreamteam.safebus.shared.domain.*
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import java.io.IOException

class DriverProfileRepositoryTest {
    @Test fun loadsOwnNameAndRejectsInvalidResponsesWithoutPersistingProfiles() = runBlocking {
        var status = 200
        var body = """{"fullName":"Mateo Pérez"}"""
        var disconnected = false
        var token: String? = "driver-session"
        val api = ApiClient("https://example.com", false, { token }, { token = null }, HttpEngine { request ->
            assertEquals("GET", request.method)
            assertEquals("https://example.com/api/v1/drivers/me", request.url)
            assertEquals("driver-session", request.token)
            assertNull(request.body)
            if (disconnected) throw IOException()
            ApiResponse(status, body.toByteArray())
        })
        val repository = RemoteDriverProfileRepository(api)
        assertEquals("Mateo Pérez", (repository.load() as DomainResult.Success).value.fullName)
        for (invalid in listOf("{}", """{"fullName":null}""", """{"fullName":45}""", """{"fullName":"  "}""")) {
            body = invalid
            assertEquals(FailureKind.INVALID_RESPONSE, (repository.load() as DomainResult.Error).failure.kind)
        }
        body = "{}"
        for ((code, kind) in listOf(403 to FailureKind.FORBIDDEN, 404 to FailureKind.NOT_FOUND, 500 to FailureKind.SERVER)) {
            status = code
            assertEquals(kind, (repository.load() as DomainResult.Error).failure.kind)
        }
        disconnected = true
        assertEquals(FailureKind.NETWORK, (repository.load() as DomainResult.Error).failure.kind)
        disconnected = false
        status = 401
        assertEquals(FailureKind.UNAUTHORIZED, (repository.load() as DomainResult.Error).failure.kind)
        assertNull(token)
    }
}
