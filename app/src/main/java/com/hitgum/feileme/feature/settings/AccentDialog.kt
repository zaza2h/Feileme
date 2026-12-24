package com.hitgum.feileme.feature.settings

import com.hitgum.feileme.ui.components.FeilemeAlertDialog
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.selection.toggleable
import com.hitgum.feileme.ui.components.LocalHaptics
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.hitgum.feileme.R
import com.hitgum.feileme.ui.components.FeilemeSwitch
import com.hitgum.feileme.ui.theme.*

private val seeds = listOf(FeilemeSeed, 0x008990, 0x318453, 0xDC8D12, 0xE55F43, 0xC44178, 0x9350C0, 0x534DBB)

internal fun PaletteStyle.summary() = when (this) {
    PaletteStyle.TONAL_SPOT -> R.string.style_tonal
    PaletteStyle.NEUTRAL -> R.string.style_neutral
    PaletteStyle.VIBRANT -> R.string.style_vibrant
    PaletteStyle.EXPRESSIVE -> R.string.style_expressive
    PaletteStyle.RAINBOW -> R.string.style_rainbow
    PaletteStyle.FRUIT_SALAD -> R.string.style_fruit_salad
    PaletteStyle.MONOCHROME -> R.string.style_monochrome
    PaletteStyle.FIDELITY -> R.string.style_fidelity
    PaletteStyle.CONTENT -> R.string.style_content
}

private fun Int.hex() = "%06X".format(this)

@Composable
internal fun accentName(seed: Int?): String = when (seed) {
    null -> stringResource(R.string.color_scheme_system)
    in seeds -> stringArrayResource(R.array.accent_names)[seeds.indexOf(seed)]
    else -> "#" + seed.hex()
}

@Composable
internal fun AccentDialog(palette: PaletteSettings, onDismiss: () -> Unit, onApply: (Int?) -> Unit) {
    val haptics = LocalHaptics.current
    val accent = colorResource(android.R.color.system_accent1_500).toArgb()
    val initial = palette.seed ?: palette.recent.firstOrNull() ?: (accent and 0xFFFFFF)
    var system by rememberSaveable { mutableStateOf(palette.seed == null) }
    var advanced by rememberSaveable { mutableStateOf(false) }
    var hex by rememberSaveable { mutableStateOf(initial.hex()) }
    val saver = remember {
        listSaver<Hsv, Float>(save = { listOf(it.h, it.s, it.v) }, restore = { Hsv(it[0], it[1], it[2]) })
    }
    var hsv by rememberSaveable(stateSaver = saver) { mutableStateOf(Hsv.from(initial)) }
    val seed = if (system) null else hsv.rgb
    val valid = system || hex.length == 6
    val dark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val preview = remember(palette, seed, accent, dark) {
        palette.copy(seed = seed).generateScheme(accent, dark)
    }
    fun choose(value: Hsv) {
        hsv = value
        hex = value.rgb.hex()
    }

    FeilemeAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.color_scheme)) },
        text = {
            val focus = LocalFocusManager.current
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
                AccentPreview(preview)
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 56.dp)
                        .clip(MaterialTheme.shapes.medium)
                        .toggleable(system, role = Role.Switch) {
                            haptics.tick()
                            focus.clearFocus()
                            system = it
                            hex = hsv.rgb.hex()
                        }.padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(stringResource(R.string.use_dynamic_color), Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurface,
                        style = MaterialTheme.typography.bodyLarge)
                    FeilemeSwitch(checked = system)
                }
                if (!system) {
                    ColorPicker(hsv) { choose(it) }
                    Swatches(stringResource(R.string.accent_presets), seeds, seed) { choose(Hsv.from(it)) }
                    if (palette.recent.isNotEmpty()) {
                        Swatches(stringResource(R.string.accent_recent), palette.recent, seed) { choose(Hsv.from(it)) }
                    }
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 48.dp).clip(MaterialTheme.shapes.medium)
                            .clickable(role = Role.Button) {
                                focus.clearFocus()
                                advanced = !advanced
                                hex = hsv.rgb.hex()
                            }.padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(stringResource(R.string.accent_advanced), Modifier.weight(1f),
                            style = MaterialTheme.typography.labelLarge)
                        Box(Modifier.size(18.dp).clip(CircleShape).background(Color.hsv(hsv.h, hsv.s, hsv.v))
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape))
                        Icon(if (advanced) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown, null)
                    }
                    if (advanced) {
                        OutlinedTextField(
                            value = hex,
                            onValueChange = { raw ->
                                val next = raw.trim().removePrefix("#")
                                if (next.length <= 6 && next.all { it.digitToIntOrNull(16) != null }) {
                                    hex = next.uppercase()
                                    if (hex.length == 6) hsv = Hsv.from(hex.toInt(16))
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text(stringResource(R.string.accent_custom)) },
                            prefix = { Text("#") },
                            placeholder = { Text("RRGGBB") },
                            singleLine = true,
                            isError = !valid,
                            supportingText = if (!valid) { { Text(stringResource(R.string.accent_invalid)) } } else null
                        )
                    }
                }
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
        confirmButton = {
            Button(enabled = valid && seed != palette.seed, onClick = { onApply(seed) }) {
                Text(stringResource(R.string.accent_apply))
            }
        }
    )
}

@Composable
private fun AccentPreview(scheme: ColorScheme) {
    val label = stringResource(R.string.accent_preview)
    MaterialTheme(colorScheme = scheme) {
        FlowRow(
            Modifier.fillMaxWidth().clip(MaterialTheme.shapes.large).background(scheme.surfaceContainerHighest)
                .clearAndSetSemantics { contentDescription = label }.padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            itemVerticalAlignment = Alignment.CenterVertically
        ) {
            Surface(shape = CircleShape, color = scheme.primary) {
                Text(stringResource(R.string.accent_sample), Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
                    style = MaterialTheme.typography.labelLarge)
            }
            FeilemeSwitch(checked = true)
            Surface(shape = MaterialTheme.shapes.small, color = scheme.secondaryContainer) {
                Row(Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Check, null, Modifier.size(16.dp))
                    Text(stringResource(R.string.accent_selected), Modifier.padding(start = 4.dp),
                        style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

@Composable
private fun Swatches(title: String, colors: List<Int>, seed: Int?, onSelect: (Int) -> Unit) {
    val haptics = LocalHaptics.current
    Text(title, style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(top = 4.dp))
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).selectableGroup()) {
        for (rgb in colors) {
            val selected = rgb == seed
            val name = accentName(rgb)
            val color = Color(rgb or 0xFF000000.toInt())
            Box(
                Modifier.size(48.dp).clip(CircleShape).semantics { contentDescription = name }
                    .selectable(selected, role = Role.RadioButton) {
                        if (!selected) haptics.tick()
                        onSelect(rgb)
                    }
                    .padding(4.dp)
                    .border(2.dp, if (selected) MaterialTheme.colorScheme.primary else Color.Transparent, CircleShape)
                    .padding(4.dp).background(color, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                if (selected) Icon(Icons.Rounded.Check, null, Modifier.size(20.dp),
                    tint = if (color.luminance() > 0.18f) Color.Black else Color.White)
            }
        }
    }
}
