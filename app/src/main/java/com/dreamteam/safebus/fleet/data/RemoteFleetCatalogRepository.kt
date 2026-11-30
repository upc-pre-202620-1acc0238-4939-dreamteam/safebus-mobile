package com.dreamteam.safebus.fleet.data

import com.dreamteam.safebus.fleet.domain.*
import com.dreamteam.safebus.shared.data.*

data class CatalogEntryDto(val id: Long, val name: String, val enabled: Boolean) {
    fun toDomain() = CatalogEntry(id, name, enabled)
}

class RemoteFleetCatalogRepository(private val api: ApiClient) : FleetCatalogRepository {
    override suspend fun load() = api.call("GET", "/api/v1/fleet/catalog") { response ->
        val json = response.json()
        fun entries(key: String) = json.objects(key).map { item ->
            CatalogEntryDto(item.getLong("id"), item.getString("name"), item.getBoolean("enabled")).toDomain()
        }
        FleetCatalog(entries("drivers"), entries("buses"), entries("routes"))
    }
}
