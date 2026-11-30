package com.dreamteam.safebus.fleet.data

import com.dreamteam.safebus.fleet.domain.DriverProfile
import com.dreamteam.safebus.fleet.domain.DriverProfileRepository
import com.dreamteam.safebus.shared.data.ApiClient
import com.dreamteam.safebus.shared.data.json

data class DriverProfileDto(val fullName: String) {
    fun toDomain() = DriverProfile(fullName)
}

class RemoteDriverProfileRepository(private val api: ApiClient) : DriverProfileRepository {
    override suspend fun load() = api.call("GET", "/api/v1/drivers/me") { response ->
        val name = response.json().get("fullName")
        require(name is String)
        DriverProfileDto(name).toDomain()
    }
}
