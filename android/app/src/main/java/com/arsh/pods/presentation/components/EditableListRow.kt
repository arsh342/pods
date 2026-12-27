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

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp

@Composable
fun EditableListRow(label: String, value: String, onCommit: (String) -> Unit) {
    var editing by rememberSaveable(value) { mutableStateOf(false) }
    StyledListItem(name = label, description = value, onClick = { editing = true })
    if (!editing) return

    var draft by rememberSaveable(value) { mutableStateOf(value) }
    val name = draft.trim()
    val valid = name.isNotEmpty() && name.toByteArray().size <= 255
    val save = {
        if (valid) {
            editing = false
            if (name != value.trim()) onCommit(name)
        }
    }
    OneUiDialog("AirPods name", close = { editing = false }, secondary = "Cancel",
        enabled = valid, confirm = save) {
        Column(Modifier.verticalScroll(rememberScrollState())) {
            Text("This name will appear when you connect your AirPods to other devices.")
            Spacer(Modifier.height(10.dp))
            DialogField(draft, { draft = it }, label, showLabel = false, selectOnOpen = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                error = name.isNotEmpty() && !valid, done = save)
            if (name.isNotEmpty() && !valid) Text("Choose a shorter name.")
        }
    }
}
