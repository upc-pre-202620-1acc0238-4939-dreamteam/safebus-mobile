package com.dreamteam.safebus.fleet.data

import com.dreamteam.safebus.shared.data.*
import com.dreamteam.safebus.shared.domain.*
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class FleetCatalogRepositoryTest {
    @Test fun loadsUnassignedResourcesAndRejectsMalformedOrUnauthorizedCatalogs() = runBlocking {
        var status = 200
        var body = """{"drivers":[{"id":4,"name":"Mateo","enabled":true}],"buses":[{"id":8,"name":"ABC-123","enabled":false}],"routes":[]}"""
        val api = ApiClient("https://example.com", false, { "session" }, {}, HttpEngine { request ->
            assertEquals("GET", request.method)
            assertEquals("https://example.com/api/v1/fleet/catalog", request.url)
            ApiResponse(status, body.toByteArray(), "application/json")
        })
        val repository = RemoteFleetCatalogRepository(api)
        val catalog = (repository.load() as DomainResult.Success).value
        assertEquals("Mateo", catalog.drivers.single().name)
        assertFalse(catalog.buses.single().enabled)
        assertTrue(catalog.routes.isEmpty())
        body = """{"drivers":[],"buses":[]}"""
        assertEquals(FailureKind.INVALID_RESPONSE, (repository.load() as DomainResult.Error).failure.kind)
        status = 403
        body = "{}"
        assertEquals(FailureKind.FORBIDDEN, (repository.load() as DomainResult.Error).failure.kind)
        assertEquals(4L, catalog.drivers.single().id)
    }
}
