package com.dreamteam.safebus.fleet.domain

import com.dreamteam.safebus.shared.domain.DomainResult

data class DriverProfile(val fullName: String) {
    init { require(fullName.isNotBlank()) }
}

fun interface DriverProfileRepository {
    suspend fun load(): DomainResult<DriverProfile>
}
