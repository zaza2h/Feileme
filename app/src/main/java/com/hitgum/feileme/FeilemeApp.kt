package com.hitgum.feileme

import android.widget.Toast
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
import android.app.AlertDialog as SystemAlertDialog
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.saveable.rememberSaveable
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
    store: RecordStore,
    launchRequest: LaunchRequest? = null,
    consumeLaunchRequest: () -> Unit = {}
) {
    var selectedTab by rememberSaveable { mutableStateOf(FeilemeTopLevelDestination.Home) }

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
    val recorded = remember(context) {
        lazy { Toast.makeText(context.applicationContext, R.string.record_saved, Toast.LENGTH_SHORT) }
    }
    val edited = remember(context) {
        lazy { Toast.makeText(context.applicationContext, R.string.record_edited, Toast.LENGTH_SHORT) }
    }
    feedback?.takeIf { error == null }?.let { result ->
        if (result.failed) {
            DisposableEffect(context, result) {
                haptics.failure()
                val dialog = SystemAlertDialog.Builder(context)
                    .setMessage(R.string.record_save_failed)
                    .setNegativeButton(R.string.cancel) { _, _ -> controller.finish(result) }
                    .setPositiveButton("重试") { _, _ -> controller.finish(result, retry = true) }
                    .setOnCancelListener { controller.finish(result) }
                    .show()
                onDispose { dialog.dismiss() }
            }
        } else {
            LaunchedEffect(result) {
                haptics.record()
                val toast = if (result.edit.changes == null) recorded else edited
                toast.value.show()
                controller.finish(result)
            }
        }
    }
    Column(Modifier.fillMaxSize()) {
        if (error != null) Box(Modifier.statusBarsPadding()) {
            ReadWarning("读取失败，显示上次结果。已暂停记录写入。", controller::refresh)
        }
        FeilemeNavHost(
            store = store,
            launchRequest = launchRequest,
            consumeLaunchRequest = consumeLaunchRequest,
            fillHours = fillHours,
            onFillHoursChange = onFillHoursChange,
            selectedTab = selectedTab,
            onTabSelected = { selectedTab = it },
            records = records.orEmpty(),
            recordsAvailable = error == null,
            saving = saving,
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
