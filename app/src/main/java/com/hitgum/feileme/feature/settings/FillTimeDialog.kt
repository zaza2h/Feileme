package com.hitgum.feileme.feature.settings

import com.hitgum.feileme.ui.components.FeilemeAlertDialog
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.SolidColor
import com.hitgum.feileme.ui.components.LocalHaptics
import com.hitgum.feileme.ui.components.StepNumber
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.hitgum.feileme.R
import com.hitgum.feileme.feature.home.DefaultFillHours
import com.hitgum.feileme.ui.components.StepButton

@Composable
internal fun FillTimeDialog(hours: Int, onDismiss: () -> Unit, onSave: (Int) -> Unit) {
    var input by rememberSaveable(hours, stateSaver = TextFieldValue.Saver) {
        mutableStateOf(TextFieldValue(hours.toString()))
    }
    val value = input.text.toIntOrNull()?.takeIf { it > 0 }
    val haptics = LocalHaptics.current
    val colors = MaterialTheme.colorScheme
    val type = MaterialTheme.typography
    FeilemeAlertDialog(
        onDismissRequest = onDismiss,
        text = {
            val focus = LocalFocusManager.current
            fun choose(hours: Int) {
                focus.clearFocus()
                if (hours != value) haptics.tick()
                input = TextFieldValue(hours.toString())
            }

            Column(
                Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    Modifier.size(40.dp).background(colors.primaryContainer, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(painterResource(R.drawable.ic_drop), null, tint = colors.onPrimaryContainer)
                }
                Spacer(Modifier.height(12.dp))
                Text(
                    stringResource(R.string.fill_time), Modifier.semantics { heading() },
                    style = type.headlineSmall, color = colors.onSurface, textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(4.dp))
                Text(stringResource(R.string.fill_hint), style = type.bodyMedium, textAlign = TextAlign.Center)
                Spacer(Modifier.height(20.dp))
                Row(
                    Modifier.widthIn(max = 248.dp).fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    StepButton(false, value != null && value > 1, stringResource(R.string.fill_decrease)) {
                        if (value != null && value > 1) choose(value - 1)
                    }
                    Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                        val label = stringResource(R.string.fill_label)
                        val numberStyle = when (input.text.length) {
                            in 0..5 -> type.displaySmall
                            in 6..8 -> type.headlineSmall
                            else -> type.titleMedium
                        }
                        val interactions = remember { MutableInteractionSource() }
                        val focused by interactions.collectIsFocusedAsState()
                        LaunchedEffect(focused) {
                            if (focused) input = input.copy(selection = TextRange(0, input.text.length))
                        }
                        BasicTextField(
                            interactionSource = interactions,
                            value = input,
                            onValueChange = { next ->
                                if (next.text.all { it in '0'..'9' }) input = next
                            },
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                                .semantics {
                                    contentDescription = label
                                    liveRegion = LiveRegionMode.Polite
                                },
                            textStyle = numberStyle.copy(color = colors.onSurface, textAlign = TextAlign.Center),
                            cursorBrush = SolidColor(colors.primary),
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(onDone = { focus.clearFocus() }),
                            decorationBox = { field ->
                                Box(contentAlignment = Alignment.Center) {
                                    // Keep a single editable field and expose only its semantics.
                                    Box(Modifier.alpha(if (focused || value == null) 1f else 0f)) { field() }
                                    if (value != null) {
                                        StepNumber(value, Modifier.fillMaxWidth()
                                            .alpha(if (focused) 0f else 1f)
                                            .clearAndSetSemantics {})
                                    }
                                }
                            }
                        )
                    }
                    StepButton(true, value != null && value < Int.MAX_VALUE, stringResource(R.string.fill_increase)) {
                        if (value != null && value < Int.MAX_VALUE) choose(value + 1)
                    }
                }
                Text(stringResource(R.string.fill_unit), style = type.bodyMedium)
                if (value == null) {
                    Text(
                        stringResource(R.string.fill_invalid), Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                        color = colors.error, style = type.bodySmall
                    )
                }
                Spacer(Modifier.height(12.dp))
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
                ) {
                    for (preset in listOf(24, 48, DefaultFillHours)) {
                        FilterChip(
                            selected = value == preset,
                            onClick = { choose(preset) },
                            label = { Text(stringResource(R.string.fill_value, preset)) }
                        )
                    }
                }
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
        confirmButton = {
            Button(enabled = value != null && value != hours, onClick = { value?.let(onSave) }) {
                Text(stringResource(R.string.fill_save))
            }
        }
    )
}
