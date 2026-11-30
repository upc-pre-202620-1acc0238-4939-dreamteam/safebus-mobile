package com.dreamteam.safebus.fleet.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.dreamteam.safebus.R
import com.dreamteam.safebus.fleet.domain.FleetBus

@Composable fun FleetBusStatus(bus: FleetBus) {
    Surface(color = if (bus.driverActive) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.surfaceVariant,
        shape = MaterialTheme.shapes.medium) {
        Text(stringResource(if (bus.driverActive) R.string.fleet_driver_active else R.string.fleet_driver_inactive),
            Modifier.padding(dimensionResource(R.dimen.core_small)).testTag("driverStatus:${bus.id}"))
    }
    Surface(color = if (bus.emergencyCount > 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.secondary,
        shape = MaterialTheme.shapes.medium) {
        Text(if (bus.emergencyCount > 0) pluralStringResource(R.plurals.fleet_active_emergencies, bus.emergencyCount, bus.emergencyCount)
            else stringResource(R.string.fleet_no_emergencies),
            Modifier.padding(dimensionResource(R.dimen.core_small)).testTag("emergencyStatus:${bus.id}"))
    }
}
