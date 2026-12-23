package com.hitgum.feileme

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.DisposableEffect
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.hitgum.feileme.data.ReadFailure
import androidx.compose.ui.graphics.Color
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.navigation.compose.rememberNavController
import com.hitgum.feileme.ui.theme.PaletteSettings
import com.hitgum.feileme.ui.theme.ThemeMode
import com.hitgum.feileme.data.RecordStore
import com.hitgum.feileme.navigation.FeilemeNavHost
import com.hitgum.feileme.navigation.FeilemeTopLevelDestination
import com.hitgum.feileme.ui.components.MediumWindowWidthDp
import com.hitgum.feileme.ui.components.LocalHaptics

private const val MediumWindowHeightDp = 480

@Composable
internal fun FeilemeApp(
    fillHours: Int,
    onFillHoursChange: (Int) -> Unit,
    themeMode: ThemeMode,
    onThemeModeChange: (ThemeMode) -> Unit,
    predictiveBack: Boolean,
    onPredictiveBackChange: (Boolean) -> Unit,
    palette: PaletteSettings,
    onPaletteChange: (PaletteSettings) -> Unit,
    store: RecordStore
) {
    val navController = rememberNavController()
    var selectedTab by rememberSaveable { mutableStateOf(FeilemeTopLevelDestination.Home) }
    val snackbar = remember { SnackbarHostState() }
    val haptics = LocalHaptics.current
    val controller = store.controller
    val records by store.records.collectAsState()
    val error by store.readFailure.collectAsState()
    val saving by controller.saving.collectAsState()
    val feedback by controller.feedback.collectAsState()
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle, controller) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_START) controller.refresh()
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }

    if (records == null || error == ReadFailure.Recovery) {
        Surface(Modifier.fillMaxSize()) {
            Box(Modifier.safeDrawingPadding(), contentAlignment = androidx.compose.ui.Alignment.Center) {
                if (error == null) CircularProgressIndicator()
                else ReadWarning(if (error == ReadFailure.Recovery)
                    "上次恢复未完成，安全副本已保留。写入已暂停，请重试回滚。"
                    else "无法读取本地记录，请重试。", controller::refresh)
            }
        }
        return
    }
    val context = androidx.compose.ui.platform.LocalContext.current
    LaunchedEffect(feedback, error) {
        val result = feedback ?: return@LaunchedEffect
        if (error != null) return@LaunchedEffect
        val label = when {
            result.failed -> "重试"
            result.change != null -> context.getString(R.string.record_undo)
            else -> null
        }
        val message = when {
            result.failed && result.edit == null -> R.string.record_undo_failed
            result.failed -> R.string.record_save_failed
            result.edit == null -> R.string.record_undone
            result.edit.changes == null -> R.string.record_saved
            else -> R.string.record_edited
        }
        when {
            result.failed -> haptics.failure()
            result.edit == null -> haptics.confirm()
            else -> haptics.record()
        }
        val action = snackbar.showSnackbar(context.getString(message), label,
            duration = if (result.failed) SnackbarDuration.Long else SnackbarDuration.Short)
        controller.finish(result, action == SnackbarResult.ActionPerformed)
    }
    Column(Modifier.fillMaxSize()) {
        if (error != null) Box(Modifier.statusBarsPadding()) {
            ReadWarning("读取失败，显示上次结果。已暂停记录写入。", controller::refresh)
        }
        FeilemeNavHost(
            fillHours = fillHours,
            onFillHoursChange = onFillHoursChange,
            navController = navController,
            selectedTab = selectedTab,
            onTabSelected = { selectedTab = it },
            records = records.orEmpty(),
            recordEnabled = error == null && !saving,
            snackbar = snackbar,
            onRecordRequest = controller::save,
            themeMode = themeMode,
            onThemeModeChange = onThemeModeChange,
            predictiveBack = predictiveBack,
            onPredictiveBackChange = onPredictiveBackChange,
            palette = palette,
            onPaletteChange = onPaletteChange
        )
    }
}

@Composable
private fun ReadWarning(message: String, retry: () -> Unit) {
    Surface(color = MaterialTheme.colorScheme.errorContainer) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
            Text(message, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
            TextButton(onClick = retry) { Text("重试") }
        }
    }
}

// The navigation chrome belongs to the main destination, so it remains in
// place beneath sliding detail pages and during cancelled back gestures.
@Composable
internal fun MainScaffold(
    selectedTab: FeilemeTopLevelDestination,
    onTabSelected: (FeilemeTopLevelDestination) -> Unit,
    snackbar: SnackbarHostState,
    content: @Composable () -> Unit
) {
    val configuration = LocalConfiguration.current
    val useRail = configuration.screenWidthDp >= MediumWindowWidthDp &&
        configuration.screenHeightDp >= MediumWindowHeightDp

    Row(Modifier.fillMaxSize()) {
        if (useRail) {
            WideNavigationRail(
                modifier = Modifier.fillMaxHeight(),
                arrangement = Arrangement.Center
            ) {
                FeilemeTopLevelDestination.entries.forEach { destination ->
                    WideNavigationRailItem(
                        railExpanded = false,
                        selected = destination == selectedTab,
                        onClick = { onTabSelected(destination) },
                        icon = { DestinationIcon(destination, selectedTab == destination) },
                        label = { Text(stringResource(destination.labelRes)) }
                    )
                }
            }
        }
        Scaffold(
            modifier = Modifier.weight(1f),
            containerColor = MaterialTheme.colorScheme.surface,
            contentWindowInsets = WindowInsets.safeDrawing.only(
                (if (useRail) WindowInsetsSides.End else WindowInsetsSides.Horizontal) +
                    WindowInsetsSides.Bottom
            ),
            snackbarHost = {
                SnackbarHost(snackbar) { data ->
                    val colors = MaterialTheme.colorScheme
                    val width = Modifier.widthIn(max = 240.dp)
                    val shape = MaterialTheme.shapes.extraLarge
                    if (data.visuals.actionLabel == null && !data.visuals.withDismissAction) {
                        Snackbar(
                            modifier = width.padding(12.dp),
                            shape = shape,
                            containerColor = colors.surfaceContainer,
                            contentColor = colors.onSurface
                        ) {
                            Text(data.visuals.message, Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
                        }
                    } else {
                        Snackbar(
                            snackbarData = data,
                            modifier = width,
                            shape = shape,
                            containerColor = colors.surfaceContainer,
                            contentColor = colors.onSurface,
                            actionColor = colors.primary
                        )
                    }
                }
            },
            bottomBar = {
                if (!useRail) {
                    val surface = MaterialTheme.colorScheme.surface
                    ShortNavigationBar(
                        containerColor = if (surface == Color.Black) surface else ShortNavigationBarDefaults.containerColor
                    ) {
                        FeilemeTopLevelDestination.entries.forEach { destination ->
                            ShortNavigationBarItem(
                                selected = destination == selectedTab,
                                onClick = { onTabSelected(destination) },
                                icon = { DestinationIcon(destination, selectedTab == destination) },
                                label = { Text(stringResource(destination.labelRes)) }
                            )
                        }
                    }
                }
            }
        ) { padding ->
            Box(Modifier.padding(padding).consumeWindowInsets(padding)) {
                content()
            }
        }
    }
}

@Composable
private fun DestinationIcon(destination: FeilemeTopLevelDestination, selected: Boolean) {
    Icon(
        imageVector = if (selected) destination.selectedIcon else destination.icon,
        contentDescription = null
    )
}
