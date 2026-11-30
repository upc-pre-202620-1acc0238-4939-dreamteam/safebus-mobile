package com.dreamteam.safebus.fleet.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.stringResource
import com.dreamteam.safebus.R
import com.dreamteam.safebus.fleet.domain.CatalogEntry

@Composable fun CatalogField(@StringRes label: Int, value: String?, entries: List<CatalogEntry>,
    onChange: (String) -> Unit, tag: String, enabled: Boolean) {
    var expanded by remember { mutableStateOf(false) }
    val selected = entries.firstOrNull { it.id.toString() == value && it.enabled }
    Box(Modifier.fillMaxWidth()) {
        OutlinedButton({ expanded = true }, enabled = enabled, shape = MaterialTheme.shapes.small,
            modifier = Modifier.fillMaxWidth().heightIn(min = dimensionResource(R.dimen.core_action_height)).testTag(tag)) {
            Column(Modifier.fillMaxWidth()) {
                Text(stringResource(label), style = MaterialTheme.typography.labelLarge)
                Text(selected?.let { stringResource(R.string.catalog_option, it.name, it.id) } ?: stringResource(R.string.catalog_choose))
            }
        }
        DropdownMenu(expanded && enabled, { expanded = false }, modifier = Modifier.heightIn(max = dimensionResource(R.dimen.catalog_list_height))) {
            if (entries.isEmpty()) DropdownMenuItem(text = { Text(stringResource(R.string.catalog_empty)) }, onClick = {}, enabled = false,
                modifier = Modifier.testTag("$tag:empty"))
            entries.forEach { entry ->
                DropdownMenuItem(text = {
                    Column {
                        Text(stringResource(R.string.catalog_option, entry.name, entry.id))
                        if (!entry.enabled) Text(stringResource(R.string.catalog_disabled))
                    }
                }, enabled = entry.enabled, onClick = { onChange(entry.id.toString()); expanded = false },
                    modifier = Modifier.testTag("$tag:option:${entry.id}"))
            }
        }
    }
}
