/*
    Pods - AirPods liberated from Apple’s ecosystem
    Copyright (C) 2025 LibrePods contributors

    This program is free software: you can redistribute it and/or modify
    it under the terms of the GNU General Public License as published by
    the Free Software Foundation, either version 3 of the License, or
    any later version.

    This program is distributed in the hope that it will be useful,
    but WITHOUT ANY WARRANTY; without even the implied warranty of
    MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
    GNU General Public License for more details.

    You should have received a copy of the GNU General Public License
    along with this program.  If not, see <https://www.gnu.org/licenses/>.
*/

package com.arsh.pods.presentation.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.arsh.pods.R
import com.arsh.pods.presentation.viewmodel.AirPodsUiState

@Composable
fun AboutCard(state: AirPodsUiState, onRename: (String) -> Unit) {
    val unavailable = "—"
    StyledList {
        if (state.isLocallyConnected) {
            item { _, _ ->
                EditableListRow(stringResource(R.string.name), state.deviceName, onRename)
            }
        } else {
            StyledListItem(name = stringResource(R.string.name), description = state.deviceName.ifBlank { unavailable })
        }
    }
    StyledList {
        StyledListItem(name = stringResource(R.string.model_name),
            description = state.instance?.model?.name ?: state.modelName.ifBlank { unavailable })
        StyledListItem(name = stringResource(R.string.model_number), description = state.actualModel.ifBlank { unavailable })
    }
    StyledList(title = stringResource(R.string.serial_number)) {
        StyledListItem(name = "AirPods", description = state.serialNumbers.getOrNull(0).orEmpty().ifBlank { unavailable })
        state.serialNumbers.getOrNull(1)?.takeIf { it.isNotBlank() }?.let {
            StyledListItem(name = stringResource(R.string.left), description = it)
        }
        state.serialNumbers.getOrNull(2)?.takeIf { it.isNotBlank() }?.let {
            StyledListItem(name = stringResource(R.string.right), description = it)
        }
    }
    StyledList(title = "Firmware") {
        listOf(state.version1, state.version2, state.version3).forEachIndexed { index, value ->
            StyledListItem(name = stringResource(R.string.version) + " " + (index + 1),
                description = value.ifBlank { unavailable })
        }
    }
}
