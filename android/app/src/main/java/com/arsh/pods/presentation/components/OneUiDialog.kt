package com.arsh.pods.presentation.components

import android.view.Gravity
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.LocalTextSelectionColors
import androidx.compose.foundation.text.selection.TextSelectionColors
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider

@Composable
internal fun OneUiDialog(
    title: String,
    close: () -> Unit,
    action: String = "Done",
    enabled: Boolean = true,
    confirm: () -> Unit = close,
    secondary: String? = null,
    dismiss: () -> Unit = close,
    content: @Composable () -> Unit
) {
    Dialog(onDismissRequest = close, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        val window = (LocalView.current.parent as? DialogWindowProvider)?.window
        LaunchedEffect(window) {
            window?.setGravity(Gravity.BOTTOM)
        }
        val dark = isSystemInDarkTheme()
        val ink = if (dark) Color.White else Color(0xFF171719)
        val body = MaterialTheme.typography.bodyLarge.copy(fontSize = 17.sp, lineHeight = 26.sp)
        val emphasis = body.copy(fontWeight = FontWeight.SemiBold, lineHeight = 23.sp)
        val buttons = ButtonDefaults.textButtonColors(contentColor = ink, disabledContentColor = ink.copy(alpha = .38f))
        Surface(
            modifier = Modifier.padding(PhoneBarMargin).widthIn(max = 560.dp).fillMaxWidth(),
            shape = RoundedCornerShape(26.dp),
            color = if (dark) Color(0xFF393939) else Color.White,
            contentColor = ink
        ) {
            Column(Modifier.padding(start = 24.dp, end = 24.dp, top = 24.dp, bottom = 14.dp)) {
                Text(title, style = emphasis)
                Box(Modifier.weight(1f, fill = false).fillMaxWidth().padding(top = 12.dp, bottom = 10.dp)) {
                    CompositionLocalProvider(LocalContentColor provides ink.copy(alpha = .89f)) {
                        ProvideTextStyle(body, content)
                    }
                }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    if (secondary != null) {
                        TextButton(onClick = dismiss, modifier = Modifier.weight(1f), colors = buttons) {
                            Text(secondary, style = emphasis)
                        }
                        VerticalDivider(Modifier.height(16.dp), color = ink.copy(alpha = .16f))
                    }
                    TextButton(onClick = confirm, enabled = enabled, modifier = Modifier.weight(1f), colors = buttons) {
                        Text(action, style = emphasis)
                    }
                }
            }
        }
    }
}

@Composable
internal fun DialogField(
    value: String,
    change: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    error: Boolean = false,
    showLabel: Boolean = true,
    selectOnOpen: Boolean = false,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    done: (() -> Unit)? = null
) {
    val focus = remember { FocusRequester() }
    var active by remember { mutableStateOf(false) }
    var draft by remember { mutableStateOf(TextFieldValue(value,
        if (selectOnOpen) TextRange(0, value.length) else TextRange(value.length))) }
    val field = if (value == draft.text) draft else TextFieldValue(value, TextRange(value.length))
    val ink = MaterialTheme.colorScheme.onSurface
    val line = when {
        error -> MaterialTheme.colorScheme.error
        active -> ink
        else -> ink.copy(alpha = .48f)
    }
    val selection = TextSelectionColors(MaterialTheme.colorScheme.primary, Color(0x993486D3))
    Column(modifier) {
        if (showLabel) Text(label, style = MaterialTheme.typography.bodyMedium,
            color = if (error) line else ink.copy(alpha = .78f))
        CompositionLocalProvider(LocalTextSelectionColors provides selection) {
            BasicTextField(
                value = field,
                onValueChange = { draft = it; if (it.text != value) change(it.text) },
                modifier = Modifier.fillMaxWidth().focusRequester(focus).onFocusChanged { active = it.isFocused }
                    .semantics { contentDescription = label },
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyLarge.copy(color = ink, fontSize = 17.sp),
                cursorBrush = SolidColor(ink),
                keyboardOptions = if (done == null) keyboardOptions else keyboardOptions.copy(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = done?.let { submit -> { submit() } }),
                decorationBox = { inner ->
                    Box(Modifier.heightIn(min = 48.dp), contentAlignment = Alignment.CenterStart) {
                        inner()
                        Spacer(Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(bottom = 5.dp)
                            .height(if (active || error) 2.dp else 1.dp).background(line))
                    }
                }
            )
        }
    }
    LaunchedEffect(Unit) { if (selectOnOpen) focus.requestFocus() }
}
