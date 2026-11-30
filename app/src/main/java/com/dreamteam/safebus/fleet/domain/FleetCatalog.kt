package com.dreamteam.safebus.fleet.domain

import com.dreamteam.safebus.shared.domain.DomainResult

data class CatalogEntry(val id: Long, val name: String, val enabled: Boolean) {
    init { require(id > 0 && name.isNotBlank()) }
}

data class FleetCatalog(val drivers: List<CatalogEntry>, val buses: List<CatalogEntry>, val routes: List<CatalogEntry>) {
    init {
        listOf(drivers, buses, routes).forEach { entries -> require(entries.map { it.id }.distinct().size == entries.size) }
    }
}

interface FleetCatalogRepository {
    suspend fun load(): DomainResult<FleetCatalog>
}
