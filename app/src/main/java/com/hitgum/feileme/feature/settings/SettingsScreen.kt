package com.hitgum.feileme.feature.settings

import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import com.hitgum.feileme.ui.components.LocalHaptics
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.round
import com.hitgum.feileme.R
import com.hitgum.feileme.ui.theme.LocalDisplaySettings
import com.hitgum.feileme.feature.lock.LocalLockControls
import com.hitgum.feileme.feature.lock.LockDelay
import com.hitgum.feileme.feature.lock.UnlockMethod
import com.hitgum.feileme.ui.components.FeilemeSwitch
import com.hitgum.feileme.feature.home.DefaultFillHours
import com.hitgum.feileme.ui.components.FeilemeScreen
import com.hitgum.feileme.ui.theme.FeilemeTheme
import com.hitgum.feileme.ui.theme.PaletteStyle
import com.hitgum.feileme.ui.theme.PaletteSpec
import com.hitgum.feileme.ui.theme.PaletteSettings
import com.hitgum.feileme.ui.theme.ThemeMode

internal val SettingsTopShape = RoundedCornerShape(16.dp, 16.dp, 4.dp, 4.dp)
internal val SettingsBottomShape = RoundedCornerShape(4.dp, 4.dp, 16.dp, 16.dp)

@Composable
fun SettingsScreen(
    fillHours: Int,
    onFillHoursChange: (Int) -> Unit,
    onOpenAbout: () -> Unit,
    themeMode: ThemeMode,
    onThemeModeChange: (ThemeMode) -> Unit,
    predictiveBack: Boolean,
    onPredictiveBackChange: (Boolean) -> Unit,
    palette: PaletteSettings,
    onPaletteChange: (PaletteSettings) -> Unit,
    modifier: Modifier = Modifier,
    onOpenData: () -> Unit = {}
) {
    val display = LocalDisplaySettings.current
    var showAccent by rememberSaveable { mutableStateOf(false) }
    var showFillTime by rememberSaveable { mutableStateOf(false) }


    FeilemeScreen(stringResource(R.string.settings), modifier) {
        item(key = "appearance", contentType = "settings-group") {
            SettingsGroup(stringResource(R.string.appearance)) {
                ChoiceRow(
                    title = stringResource(R.string.theme_mode),
                    summary = stringResource(R.string.theme_summary),
                    icon = { Icon(painterResource(R.drawable.ic_moon), contentDescription = null) },
                    shape = SettingsTopShape,
                    current = themeMode,
                    options = ThemeMode.entries,
                    label = { stringResource(it.label) },
                    onSelect = onThemeModeChange
                )
                SettingsSwitchRow(
                    title = stringResource(R.string.pure_black),
                    summary = stringResource(R.string.pure_black_summary),
                    icon = { Icon(painterResource(R.drawable.ic_black_background), null) },
                    shape = MaterialTheme.shapes.extraSmall,
                    checked = display.pureBlack,
                    onChange = display::changeBlack
                )
                SettingsRow(
                    title = stringResource(R.string.color_scheme),
                    summary = stringResource(R.string.color_scheme_summary),
                    icon = { Icon(painterResource(R.drawable.ic_palette), contentDescription = null) },
                    shape = MaterialTheme.shapes.extraSmall,
                    value = accentName(palette.seed),
                    onClick = { showAccent = true }
                )
                ChoiceRow(
                    title = stringResource(R.string.palette_style),
                    summary = stringResource(palette.style.summary()),
                    icon = { Icon(painterResource(R.drawable.ic_sparkles), contentDescription = null) },
                    shape = MaterialTheme.shapes.extraSmall,
                    current = palette.style,
                    options = PaletteStyle.entries,
                    label = { it.title },
                    onSelect = { onPaletteChange(palette.copy(style = it)) }
                )
                ChoiceRow(
                    title = stringResource(R.string.palette_spec),
                    summary = stringResource(
                        if (palette.style.supports2025) R.string.palette_spec_summary else R.string.palette_classic_only
                    ),
                    icon = { Icon(painterResource(R.drawable.ic_swatches), contentDescription = null) },
                    shape = MaterialTheme.shapes.extraSmall,
                    current = palette.effectiveSpec,
                    options = if (palette.style.supports2025) PaletteSpec.entries else listOf(PaletteSpec.CLASSIC),
                    label = { it.title },
                    onSelect = { onPaletteChange(palette.copy(spec = it)) }
                )
                SettingsSwitchRow(
                    title = stringResource(R.string.predictive_back),
                    summary = stringResource(R.string.predictive_back_summary),
                    icon = { Icon(painterResource(R.drawable.ic_back_gesture), null) },
                    shape = SettingsBottomShape,
                    checked = predictiveBack,
                    onChange = onPredictiveBackChange
                )
            }
        }
        item(key = "water-orb", contentType = "settings-group") {
            SettingsGroup(stringResource(R.string.water_orb)) {
                SettingsRow(
                    title = stringResource(R.string.fill_time),
                    icon = { Icon(painterResource(R.drawable.ic_drop), contentDescription = null) },
                    value = stringResource(R.string.fill_value, fillHours),
                    onClick = { showFillTime = true }
                )
            }
        }
        item(key = "stats-display", contentType = "settings-group") {
            SettingsGroup(stringResource(R.string.stats_display)) {
                SettingsSwitchRow(
                    title = stringResource(R.string.show_level),
                    summary = stringResource(R.string.show_level_summary),
                    icon = { Icon(painterResource(R.drawable.ic_trophy), null) },
                    shape = SettingsTopShape,
                    checked = display.showLevel,
                    onChange = display::changeLevel
                )
                SettingsSwitchRow(
                    title = stringResource(R.string.show_experience),
                    summary = stringResource(R.string.show_experience_summary),
                    icon = { Icon(painterResource(R.drawable.ic_experience), null) },
                    shape = SettingsBottomShape,
                    checked = display.showExperience,
                    onChange = display::changeExperience
                )
            }
        }
        item(key = "haptics", contentType = "settings-group") {
            val haptics = LocalHaptics.current
            SettingsGroup(stringResource(R.string.sound_and_haptics)) {
                SettingsSwitchRow(
                    title = stringResource(R.string.haptic_feedback),
                    summary = stringResource(R.string.haptic_feedback_summary),
                    icon = { Icon(painterResource(R.drawable.ic_haptics), null) },
                    shape = MaterialTheme.shapes.large,
                    checked = haptics.enabled,
                    onChange = haptics::change
                )
            }
        }
        item(key = "privacy", contentType = "settings-group") {
            val (lock, change) = LocalLockControls.current
            SettingsGroup(stringResource(R.string.privacy_security)) {
                SettingsSwitchRow(
                    title = stringResource(R.string.app_lock),
                    summary = stringResource(R.string.app_lock_summary),
                    icon = { Icon(Icons.Rounded.Lock, null) },
                    shape = SettingsTopShape,
                    checked = lock.enabled,
                    onChange = { change(lock.copy(enabled = it)) }
                )
                if (lock.enabled) {
                    ChoiceRow(
                        title = stringResource(R.string.unlock_method),
                        icon = { Icon(painterResource(R.drawable.ic_key), null) },
                        shape = MaterialTheme.shapes.extraSmall,
                        current = lock.method,
                        options = UnlockMethod.entries,
                        label = { stringResource(it.label) },
                        onSelect = { change(lock.copy(method = it)) }
                    )
                    ChoiceRow(
                        title = stringResource(R.string.lock_delay),
                        icon = { Icon(painterResource(R.drawable.ic_clock), null) },
                        shape = MaterialTheme.shapes.extraSmall,
                        current = lock.delay,
                        options = LockDelay.entries,
                        label = { stringResource(it.label) },
                        onSelect = { change(lock.copy(delay = it)) }
                    )
                }
                SettingsRow(
                    title = stringResource(R.string.data_management),
                    summary = stringResource(R.string.data_management_summary),
                    icon = { Icon(painterResource(R.drawable.ic_backup_file), null) },
                    shape = SettingsBottomShape,
                    onClick = onOpenData
                )
            }
        }
        item(key = "app-information", contentType = "settings-group") {
            SettingsGroup(stringResource(R.string.app_information)) {
                SettingsRow(
                    title = stringResource(R.string.about),
                    icon = { Icon(Icons.Rounded.Info, contentDescription = null) },
                    summary = stringResource(R.string.about_summary),
                    onClick = onOpenAbout
                )
            }
        }
    }

    if (showAccent) {
        AccentDialog(palette, onDismiss = { showAccent = false }) {
            onPaletteChange(palette.withSeed(it))
            showAccent = false
        }
    }
    if (showFillTime) {
        FillTimeDialog(fillHours, onDismiss = { showFillTime = false }) {
            onFillHoursChange(it)
            showFillTime = false
        }
    }
}

@Composable
internal fun SettingsGroup(title: String, content: @Composable () -> Unit) {
    Column {
        Text(
            text = title,
            modifier = Modifier.padding(start = 16.dp, bottom = 12.dp).semantics { heading() },
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary
        )
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) { content() }
    }
}

@Composable
internal fun SettingsRow(
    title: String,
    icon: @Composable () -> Unit,
    shape: Shape = MaterialTheme.shapes.large,
    summary: String? = null,
    value: String? = null,
    onClick: (() -> Unit)? = null
) {
    if (value == null) {
        SettingsListItem(title, icon, shape, summary, null, onClick, stackValue = false)
        return
    }
    BoxWithConstraints {
        val measurer = rememberTextMeasurer()
        val typography = MaterialTheme.typography
        fun width(text: String, style: TextStyle) =
            measurer.measure(text, style, softWrap = false).size.width

        // Material 3 ListItem: two outer insets, two slot gaps and a leading icon.
        val spacing = with(LocalDensity.current) { 4 * 16.dp.roundToPx() + 24.dp.roundToPx() }
        val labelWidth = maxOf(
            width(title, typography.bodyLarge),
            summary?.let { width(it, typography.bodyMedium) } ?: 0
        )
        val stackValue = labelWidth + width(value, typography.labelLarge) + spacing > constraints.maxWidth
        SettingsListItem(title, icon, shape, summary, value, onClick, stackValue)
    }
}

@Composable
private fun SettingsListItem(
    title: String,
    icon: @Composable () -> Unit,
    shape: Shape,
    summary: String?,
    value: String?,
    onClick: (() -> Unit)?,
    stackValue: Boolean
) {
    val colors = MaterialTheme.colorScheme
    val valueContent: (@Composable () -> Unit)? = value?.let {
        { Text(it, style = MaterialTheme.typography.labelLarge, color = colors.primary) }
    }
    ListItem(
        modifier = Modifier.clip(shape).then(
            if (onClick == null) Modifier else Modifier.clickable(role = Role.Button, onClick = onClick)
        ),
        colors = ListItemDefaults.colors(
            containerColor = colors.surfaceContainer,
            leadingIconColor = colors.onSurfaceVariant,
            trailingIconColor = colors.onSurfaceVariant
        ),
        leadingContent = icon,
        headlineContent = { Text(title) },
        supportingContent = when {
            stackValue && valueContent != null -> {
                {
                    Column {
                        valueContent()
                        if (summary != null) Text(summary)
                    }
                }
            }
            summary != null -> { { Text(summary) } }
            else -> null
        },
        trailingContent = when {
            !stackValue && valueContent != null -> valueContent
            value == null && onClick != null -> {
                { Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null) }
            }
            else -> null
        }
    )
}

@Composable
private fun SettingsSwitchRow(
    title: String,
    summary: String,
    icon: @Composable () -> Unit,
    shape: Shape,
    checked: Boolean,
    onChange: (Boolean) -> Unit
) {
    val haptics = LocalHaptics.current
    ListItem(
        modifier = Modifier.clip(shape).toggleable(checked, role = Role.Switch) {
            onChange(it)
            haptics.tick()
        },
        colors = ListItemDefaults.colors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            leadingIconColor = MaterialTheme.colorScheme.onSurfaceVariant
        ),
        leadingContent = icon,
        headlineContent = { Text(title) },
        supportingContent = { Text(summary) },
        trailingContent = { FeilemeSwitch(checked = checked) }
    )
}

@Composable
private fun <T> ChoiceRow(
    title: String,
    summary: String? = null,
    icon: @Composable () -> Unit,
    shape: Shape,
    current: T,
    options: List<T>,
    label: @Composable (T) -> String,
    onSelect: (T) -> Unit
) {
    val haptics = LocalHaptics.current
    if (options.size == 1) {
        SettingsRow(title = title, summary = summary, icon = icon, shape = shape, value = label(current))
        return
    }
    var expanded by remember { mutableStateOf(false) }
    val colors = MaterialTheme.colorScheme
    var release by remember { mutableStateOf<IntOffset?>(null) }
    var anchor by remember { mutableStateOf<IntOffset?>(null) }
    Box(
        Modifier.pointerInput(Unit) {
            // Observe only. The row's clickable still handles scrolling, focus and activation.
            awaitPointerEventScope {
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    if (event.type == PointerEventType.Release) {
                        release = event.changes.first().position.round()
                        awaitPointerEvent(PointerEventPass.Final)
                        release = null
                    }
                }
            }
        }
    ) {
        SettingsRow(
            title = title, summary = summary, icon = icon, shape = shape,
            value = label(current),
            onClick = {
                anchor = release
                expanded = true
            }
        )
        // A point anchor lets Material choose the side that fits the window.
        val point = anchor
        val placement = if (point == null) {
            Modifier.align(Alignment.BottomEnd).padding(end = 16.dp, bottom = 8.dp)
        } else {
            Modifier.align(AbsoluteAlignment.TopLeft).absoluteOffset { point }
        }
        Box(placement) {
            DropdownMenu(
                offset = if (point == null) DpOffset.Zero else DpOffset(0.dp, 12.dp),
                modifier = Modifier.widthIn(min = 160.dp),
                expanded = expanded,
                onDismissRequest = { expanded = false },
                shape = MaterialTheme.shapes.large,
                containerColor = colors.surfaceContainerLow
            ) {
                options.forEach { option ->
                    val active = option == current
                    val tint = if (active) colors.onPrimaryContainer else colors.onSurface
                    DropdownMenuItem(
                        modifier = Modifier.padding(horizontal = 6.dp)
                            .clip(MaterialTheme.shapes.medium)
                            .then(if (active) Modifier.background(colors.primaryContainer) else Modifier)
                            .semantics { selected = active },
                        text = { Text(label(option), color = tint, style = MaterialTheme.typography.bodyLarge) },
                        leadingIcon = if (active) {
                            { Icon(Icons.Rounded.Check, contentDescription = null, tint = tint) }
                        } else null,
                        onClick = {
                            expanded = false
                            if (!active) {
                                haptics.tick()
                                onSelect(option)
                            }
                        }
                    )
                }
            }
        }
    }
}

@Preview(name = "设置 · 浅色", group = "常规", widthDp = 360, heightDp = 800, showBackground = true)
@Preview(
    name = "设置 · 深色", group = "常规", widthDp = 360, heightDp = 800,
    uiMode = Configuration.UI_MODE_NIGHT_YES, showBackground = true
)
@Preview(
    name = "设置 · 大字号 200%", group = "无障碍", widthDp = 360, heightDp = 800, fontScale = 2f,
    uiMode = Configuration.UI_MODE_NIGHT_YES, showBackground = true
)
@Composable
private fun SettingsPreview() {
    FeilemeTheme(dynamicColor = false) {
        SettingsScreen(
            fillHours = DefaultFillHours, onFillHoursChange = {},
            themeMode = ThemeMode.SYSTEM, onThemeModeChange = {},
            predictiveBack = true, onPredictiveBackChange = {},
            onOpenAbout = {}, palette = PaletteSettings(), onPaletteChange = {}
        )
    }
}
